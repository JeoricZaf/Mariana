#!/usr/bin/env python
"""Offline Blender -> static LibGDX G3DJ bundles. Python standard library only."""
import argparse
import fnmatch
import hashlib
import json
import math
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import zipfile
import zlib

from check_zfight import check_file, check_model, format_findings

HERE = Path(__file__).resolve().parent
SCHEMA = 1
ATTRIBUTES = ["POSITION", "NORMAL", "TEXCOORD0"]
RESERVED = {"con", "prn", "aux", "nul", *(f"com{i}" for i in range(10)), *(f"lpt{i}" for i in range(10))}


class AssetError(ValueError):
    """Invalid input, unsupported content or failed external tool."""


def require(condition, message):
    if not condition:
        raise AssetError(message)


def sha256(path):
    digest = hashlib.sha256()
    with Path(path).open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def write_json(path, value):
    Path(path).write_text(json.dumps(value, sort_keys=True, indent=2, ensure_ascii=True, allow_nan=False) + "\n", encoding="utf-8")


def read_json(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            require(key not in result, f"Duplicate JSON key: {key}")
            result[key] = value
        return result
    try:
        return json.loads(Path(path).read_text(encoding="utf-8"), object_pairs_hook=unique,
                          parse_constant=lambda value: (_ for _ in ()).throw(AssetError(f"Non-finite JSON: {value}")))
    except (OSError, ValueError) as error:
        raise AssetError(f"Cannot read JSON {path}: {error}") from error


def check_asset_id(value):
    require(isinstance(value, str) and re.fullmatch(r"[a-z][a-z0-9-]{0,63}", value) is not None
            and value in {value.rstrip(". ")} and value not in RESERVED,
            f"Invalid asset ID: {value!r}; use lowercase ASCII letters, digits and '-', not Windows device names")
    return value


def safe_path(root, relative):
    require(isinstance(relative, str) and relative and "\\" not in relative and ":" not in relative,
            f"Unsafe relative path: {relative!r}")
    p = PurePosixPath(relative)
    require(not p.is_absolute() and str(p) == relative and all(part not in {".", ".."} and
            part.split(".")[0].lower() not in RESERVED and part == part.rstrip(". ") for part in p.parts),
            f"Unsafe relative path: {relative!r}")
    root = Path(root).resolve()
    path = root.joinpath(*p.parts)
    require(path.resolve().is_relative_to(root), f"Escaping path: {relative}")
    for parent in [path, *path.parents]:
        if parent == root.parent:
            break
        require(not parent.is_symlink() and not parent.is_junction(), f"Symlink/junction not allowed: {parent}")
    return path


def finite(value):
    return type(value) in (float, int) and math.isfinite(value)


def canonical_uv(value):
    require(finite(value), "Non-finite UV")
    return round(value * 4096) / 4096


def vector(value, size, label):
    require(isinstance(value, list) and len(value) == size and all(finite(x) for x in value), f"Invalid {label}")
    return value


def bounds(points):
    points = list(points)
    require(bool(points), "Empty geometry bounds")
    lo = [round(min(p[i] for p in points), 7) for i in range(3)]
    hi = [round(max(p[i] for p in points), 7) for i in range(3)]
    return {"min": lo, "max": hi, "size": [round(hi[i] - lo[i], 7) for i in range(3)]}


def png_info(path):
    """Check complete PNG chunk framing, CRCs and dimensions; Java probe also decodes pixels."""
    try:
        data = Path(path).read_bytes()
        require(data[:8] == b"\x89PNG\r\n\x1a\n", f"Not a PNG: {path}")
        offset, kinds, dimensions = 8, [], None
        while offset < len(data):
            require(offset + 12 <= len(data), f"Truncated PNG: {path}")
            size = struct.unpack_from(">I", data, offset)[0]
            kind = data[offset + 4:offset + 8]
            end = offset + 8 + size
            require(end + 4 <= len(data), f"Truncated PNG chunk: {path}")
            expected = struct.unpack_from(">I", data, end)[0]
            require(zlib.crc32(data[offset + 4:end]) & 0xffffffff == expected, f"PNG CRC mismatch: {path}")
            if not kinds:
                require(kind == b"IHDR" and size == 13, f"Missing PNG IHDR: {path}")
                dimensions = struct.unpack_from(">II", data, offset + 8)
                require(all(0 < x <= 32768 for x in dimensions), f"Invalid PNG dimensions: {path}")
            kinds.append(kind)
            offset = end + 4
            if kind == b"IEND":
                require(size == 0 and offset == len(data), f"Invalid PNG end: {path}")
                break
        require(kinds and kinds[-1] == b"IEND" and b"IDAT" in kinds, f"Incomplete PNG: {path}")
        return list(dimensions)
    except OSError as error:
        raise AssetError(f"Missing PNG {path}: {error}") from error


def indexed(items, label):
    require(isinstance(items, list) and bool(items), f"Empty/invalid {label}")
    result = {}
    for item in items:
        require(isinstance(item, dict) and isinstance(item.get("id"), str) and bool(item["id"]), f"Invalid {label} ID")
        require(item["id"] not in result, f"Duplicate {label} ID: {item['id']}")
        result[item["id"]] = item
    return result


def validate_model(model, runtime_dir):
    """Validate the deliberately narrow static G3DJ subset emitted by this exporter."""
    require(isinstance(model, dict) and model.get("version") == [0, 1], "Expected G3DJ version 0.1")
    require(not model.get("animations"), "Animations unsupported")
    meshes = indexed(model.get("meshes"), "meshes")
    materials = indexed(model.get("materials"), "materials")
    nodes = indexed(model.get("nodes"), "nodes")
    parts, mesh_used, part_used, material_used, textures = {}, set(), set(), set(), set()
    points, vertices, triangles = [], 0, 0
    for mesh_id, mesh in meshes.items():
        require(mesh.get("attributes") == ATTRIBUTES, "Expected POSITION/NORMAL/TEXCOORD0 attributes")
        data = mesh.get("vertices")
        require(isinstance(data, list) and data and len(data) % 8 == 0, "Invalid vertex stride (expected 8)")
        require(all(finite(v) for v in data), "Non-finite/non-numeric vertex")
        count = len(data) // 8
        require(count <= 65535, "Mesh exceeds 65535 vertices; split into chunks")
        vertices += count
        positions = [data[i:i + 3] for i in range(0, len(data), 8)]
        points.extend(positions)
        for i in range(0, len(data), 8):
            require(abs(sum(v * v for v in data[i + 3:i + 6]) - 1) < 0.002, "Invalid unit normal")
        for part_id, part in indexed(mesh.get("parts"), "mesh parts").items():
            require(part_id not in parts, f"Duplicate global mesh part: {part_id}")
            parts[part_id] = mesh_id
            indices = part.get("indices")
            require(part.get("type") == "TRIANGLES" and isinstance(indices, list) and indices and len(indices) % 3 == 0,
                    "Expected nonempty triangle indices")
            require(all(type(i) is int and 0 <= i < count for i in indices), "Invalid vertex index")
            for start in range(0, len(indices), 3):
                a, b, c = [positions[i] for i in indices[start:start + 3]]
                u, v = [b[i] - a[i] for i in range(3)], [c[i] - a[i] for i in range(3)]
                cross = [u[1]*v[2]-u[2]*v[1], u[2]*v[0]-u[0]*v[2], u[0]*v[1]-u[1]*v[0]]
                require(sum(x*x for x in cross) > 1e-24, "Degenerate triangle")
            triangles += len(indices) // 3
    for material in materials.values():
        diffuse = vector(material.get("diffuse"), 3, "diffuse color")
        require(all(0 <= c <= 1 for c in diffuse), "Diffuse color outside 0..1")
        require(finite(material.get("opacity", 1)) and material.get("opacity", 1) == 1,
                "Only numeric opacity=1 supported")
        for key in ["specular", "emissive"]:
            if key in material:
                vector(material[key], 3, key)
        if "shininess" in material:
            require(finite(material["shininess"]) and material["shininess"] >= 0, "Invalid shininess")
        tex_ids = set()
        for texture in material.get("textures", []):
            require(isinstance(texture, dict) and texture.get("type") == "DIFFUSE", "Only diffuse PNG textures supported")
            require(texture.get("id") and texture["id"] not in tex_ids, "Duplicate/invalid texture ID")
            tex_ids.add(texture["id"])
            filename = texture.get("filename")
            path = safe_path(runtime_dir, filename)
            require(path.suffix == ".png", "Only PNG textures supported")
            png_info(path)
            textures.add(filename)
    for node in nodes.values():
        require(not any(key in node for key in ["translation", "rotation", "scale", "children"]),
                "Node transforms/hierarchies unsupported: vertices must be world-baked")
        mesh_id = node.get("mesh")
        require(mesh_id in meshes, "Unknown node mesh")
        mesh_used.add(mesh_id)
        require(isinstance(node.get("parts"), list) and node["parts"], "Node has no parts")
        for part in node["parts"]:
            require(isinstance(part, dict), "Invalid node part")
            pid, mid = part.get("meshpartid"), part.get("materialid")
            require(pid in parts and parts[pid] == mesh_id, "Unknown/mismatched node mesh part")
            require(mid in materials, "Unknown node material")
            require(pid not in part_used, "Mesh parts must be referenced exactly once")
            part_used.add(pid)
            material_used.add(mid)
    require(mesh_used == set(meshes) and part_used == set(parts) and material_used == set(materials),
            "Unreferenced mesh/part/material")
    return {"meshes": len(meshes), "nodes": len(nodes), "materials": len(materials), "textures": len(textures),
            "vertices": vertices, "triangles": triangles, "bounds_m": bounds(points)}


def inventory(root):
    result = {}
    for path in sorted(Path(root).rglob("*")):
        relative = path.relative_to(root).as_posix()
        safe_path(root, relative)
        if path.is_file() and relative != "manifest.json":
            result[relative] = sha256(path)
    return result


def validate_bundle(root):
    try:
        return _validate_bundle(root)
    except (KeyError, TypeError, IndexError, AttributeError, OverflowError) as error:
        raise AssetError(f"Malformed bundle metadata: {error}") from error


def misnamed_source_folders(tracked, source_root):
    """Return tracked <kind>/<slug> folders under source_root that are not lowercase a-z0-9-."""
    prefix = source_root.rstrip("/") + "/"
    bad = set()
    for path in tracked:
        if not path.startswith(prefix):
            continue
        parts = path[len(prefix):].split("/")
        for folder in parts[:min(2, len(parts) - 1)]:
            if re.fullmatch(r"[a-z0-9-]+", folder) is None:
                bad.add(folder)
    return sorted(bad)


def source_recipe_coverage(repo_root=None):
    """Audit every shipped model/texture against an editable source recipe or named legacy blocker."""
    repo_root = Path(repo_root or HERE.parents[1]).resolve()
    audit_path = repo_root / "tools/asset_pipeline/asset-recipes.json"
    audit = read_json(audit_path)
    require(audit.get("schema") == 1, "Unsupported source recipe audit schema")
    runtime_root = safe_path(repo_root, audit["runtime_root"])
    source_root = safe_path(repo_root, audit["source_root"])
    mappings = audit.get("mappings")
    require(isinstance(mappings, list) and mappings, "Missing source recipe mappings")
    assets = sorted(p for p in runtime_root.rglob("*") if p.is_file() and p.suffix.lower() in audit["extensions"])
    tracked = set(subprocess.check_output(
        ["git", "ls-files", "-z", "--", audit["source_root"]], cwd=repo_root
    ).decode("utf-8").split("\0"))
    misnamed = misnamed_source_folders(tracked, audit["source_root"])
    require(not misnamed, "Source <kind>/<slug> folders must be lowercase a-z0-9-: " + ", ".join(misnamed))
    entries, unmatched, missing = [], [], []
    for path in assets:
        rel = path.relative_to(runtime_root).as_posix()
        matches = []
        for mapping in mappings:
            pattern = mapping["runtime"]
            if fnmatch.fnmatchcase(rel, pattern) and rel in mapping.get("legacy_files", [rel]):
                matches.append(mapping)
        if matches:
            matches.sort(key=lambda item: len(item["runtime"].replace("*", "")), reverse=True)
            if len(matches) > 1 and len(matches[0]["runtime"].replace("*", "")) == len(matches[1]["runtime"].replace("*", "")):
                unmatched.append({"runtime": rel, "reason": "ambiguous mapping"})
                continue
        if len(matches) == 0:
            unmatched.append({"runtime": rel, "reason": "unmapped"})
            continue
        mapping = matches[0]
        source = safe_path(source_root, mapping["source"])
        exists = source.is_file()
        source_path = source.relative_to(repo_root).as_posix()
        entry = {"runtime": rel, "status": mapping["status"], "source": source_path,
                 "source_exists": exists, "note": mapping["note"]}
        entries.append(entry)
        if mapping["status"] == "recipe" and (not exists or source_path not in tracked):
            missing.append(entry)
    blocker_groups = []
    for mapping in mappings:
        affected = [x["runtime"] for x in entries if x["status"] == "legacy-blocker" and
                    x["note"] == mapping["note"]]
        if affected:
            blocker_groups.append({"runtime_pattern": mapping["runtime"], "asset_count": len(affected),
                                   "note": mapping["note"]})
    result = {"runtime_assets": len(assets), "covered": len(entries),
              "recipe_assets": sum(x["status"] == "recipe" for x in entries),
              "legacy_blockers": sum(x["status"] == "legacy-blocker" for x in entries),
              "unmapped": unmatched, "missing_recipe_sources": missing,
              "legacy_blocker_groups": blocker_groups}
    require(not unmatched, "Source recipe coverage has unmapped runtime assets: " + ", ".join(x["runtime"] for x in unmatched))
    require(not missing, "Source recipe inputs are missing or untracked: " + ", ".join(
        sorted({x["source"] for x in missing})))
    return result


def _validate_bundle(root):
    root = Path(root)
    require(root.is_dir() and not root.is_symlink() and not root.is_junction(), "Bundle must be a real directory")
    manifest = read_json(root / "manifest.json")
    require(isinstance(manifest, dict) and manifest.get("schema") == SCHEMA, "Unsupported bundle schema")
    asset_id = check_asset_id(manifest.get("asset_id"))
    require(manifest.get("runtime_model") == f"runtime/{asset_id}.g3dj", "Unexpected runtime model path")
    files = manifest.get("files")
    require(isinstance(files, dict) and files, "Missing file inventory")
    for relative, digest in files.items():
        path = safe_path(root, relative)
        require(isinstance(digest, str) and re.fullmatch(r"[0-9a-f]{64}", digest), f"Invalid SHA-256: {relative}")
        require(path.is_file() and sha256(path) == digest, f"Missing/modified asset: {relative}")
    require(inventory(root) == files, "Unlisted/missing files in bundle")
    require("source/asset.blend" in files and manifest.get("source_sha256") == files["source/asset.blend"],
            "Missing/modified editable source")
    require(manifest.get("license_status") == "unverified" and isinstance(manifest.get("license_note"), str)
            and manifest["license_note"].strip(), "Provenance/license review required")
    require(manifest.get("coordinates", {}).get("mapping") == ["y", "z", "x"] and
            finite(manifest["coordinates"].get("metres_per_blender_unit")) and
            manifest["coordinates"]["metres_per_blender_unit"] > 0, "Invalid coordinate contract")
    model_path = root / manifest["runtime_model"]
    model = read_json(model_path)
    statistics = validate_model(model, root / "runtime")
    violations = format_findings(model_path, check_model(model))
    require(not violations, "Z-fighting:\n" + "\n".join(violations))
    require(statistics == manifest.get("statistics"), "Statistics/bounds mismatch")
    metadata_materials = indexed(manifest.get("materials"), "material metadata")
    require(set(metadata_materials) == {m["id"] for m in model["materials"]}, "Material metadata mismatch")
    for material in metadata_materials.values():
        require(isinstance(material.get("name"), str) and material["name"], "Missing source material name")
        for property_name in ["roughness", "metallic"]:
            value = material.get(property_name)
            require(finite(value) and 0 <= value <= 1, f"Invalid material {property_name}")
    objects = manifest.get("objects")
    require(isinstance(objects, list) and objects and manifest.get("selection", {}).get("mesh_objects") == len(objects),
            "Object inventory mismatch")
    require(len({o["name"] for o in objects}) == len(objects), "Duplicate object names")
    node_ids = [node for obj in objects for node in obj["nodes"]]
    require(len(node_ids) == len(set(node_ids)) and set(node_ids) == {n["id"] for n in model["nodes"]},
            "Object/node inventory mismatch")
    meshes = {m["id"]: m for m in model["meshes"]}
    nodes = {n["id"]: n for n in model["nodes"]}
    for obj in objects:
        obj_meshes = [meshes[nodes[node]["mesh"]] for node in obj["nodes"]]
        obj_points = [mesh["vertices"][i:i+3] for mesh in obj_meshes for i in range(0,len(mesh["vertices"]),8)]
        require(bounds(obj_points) == obj.get("runtime_bounds_m"), "Object bounds mismatch")
        require(sum(len(p["indices"])//3 for m in obj_meshes for p in m["parts"]) == obj.get("triangles"),
                "Object triangle count mismatch")
    referenced = {t["filename"] for m in model["materials"] for t in m.get("textures", [])}
    require(referenced == {t["runtime_path"].removeprefix("runtime/") for t in manifest.get("textures", [])},
            "Texture inventory mismatch")
    for texture in manifest["textures"]:
        require(files.get(texture["runtime_path"]) == files.get(texture["source_path"]) == texture["sha256"],
                "Original texture bytes were not preserved")
    source_bounds = manifest.get("source_bounds_m")
    require(isinstance(source_bounds, dict), "Missing source bounds")
    for key in ["min", "max", "size"]:
        vector(source_bounds.get(key), 3, "source bounds")
        require(all(abs(statistics["bounds_m"][key][i] - source_bounds[key][axis]) < 2e-6
                    for i, axis in enumerate([1, 2, 0])), "Source/runtime axis bounds mismatch")
    return manifest


def no_links(path):
    for part in [Path(path), *Path(path).parents]:
        require(not part.is_symlink() and not part.is_junction(), f"Symlink/junction not allowed: {part}")


def run_tool(command, cwd, timeout=300):
    try:
        result = subprocess.run([str(x) for x in command], cwd=cwd, capture_output=True, text=True,
                                encoding="utf-8", errors="replace", timeout=timeout,
                                env={**os.environ, "PYTHONDONTWRITEBYTECODE": "1"})
    except (OSError, subprocess.TimeoutExpired) as error:
        raise AssetError(f"Tool failed: {error}") from error
    require(result.returncode == 0, f"Tool exited {result.returncode}:\n{result.stdout[-5000:]}\n{result.stderr[-3000:]}")
    return result.stdout


def export_bundle(*, blender, source, output, asset_id, collections, readme=None,
                  license_note="No redistribution license supplied; review the source provenance before redistribution.", frame=1):
    check_asset_id(asset_id)
    source, output = Path(source).absolute(), Path(output).absolute()
    no_links(source)
    no_links(output)
    blender = Path(blender)
    require(blender.is_file(), f"Blender executable not found: {blender}")
    blender = blender.resolve()
    require(source.is_file() and source.suffix.lower() == ".blend", f"Missing .blend source: {source}")
    require(not output.exists(), f"Output already exists (no overwrite): {output}")
    require(not output.resolve().is_relative_to(source.parent.resolve()) and
            not source.resolve().is_relative_to(output.resolve()), "Output must be outside the source directory")
    require(isinstance(collections, list) and collections and all(isinstance(c, str) and c.strip() for c in collections)
            and len(set(collections)) == len(collections), "Specify unique explicit collection names")
    require(type(frame) is int and isinstance(license_note, str) and license_note.strip(), "Invalid frame/license note")
    if readme:
        readme = Path(readme)
        no_links(readme)
        require(readme.is_file(), f"Missing provenance README: {readme}")
    source_hash = sha256(source)
    output.parent.mkdir(parents=True, exist_ok=True)
    stage = Path(tempfile.mkdtemp(prefix=f".{asset_id}-export-", dir=output.parent))
    try:
        (stage / "source").mkdir()
        shutil.copyfile(source, stage / "source/asset.blend")
        if readme:
            shutil.copyfile(readme, stage / "source/README.md")
        for relative_dir in ("textures", "originals/textures"):
            texture_dir = source.parent / relative_dir
            if texture_dir.exists():
                no_links(texture_dir)
                for file in sorted(texture_dir.rglob("*")):
                    no_links(file)
                    if file.is_file():
                        target = safe_path(stage / "source" / relative_dir, file.relative_to(texture_dir).as_posix())
                        target.parent.mkdir(parents=True, exist_ok=True)
                        shutil.copyfile(file, target)
        request = {"asset_id": asset_id, "collections": sorted(collections), "frame": frame}
        write_json(stage / "request.json", request)
        run_tool([blender, "--background", "--factory-startup", "--disable-autoexec", "--threads", "1",
                  "--python-exit-code", "2", "--python", HERE / "blender_export.py", "--", stage], cwd=stage)
        metadata = read_json(stage / "export.json")
        (stage / "request.json").unlink()
        (stage / "export.json").unlink()
        require(sha256(source) == source_hash and sha256(stage / "source/asset.blend") == source_hash,
                "Source changed during export")
        manifest = {"schema": SCHEMA, "asset_id": asset_id, "runtime_model": f"runtime/{asset_id}.g3dj",
                    "source_sha256": source_hash, "license_status": "unverified", "license_note": license_note,
                    "pipeline_sha256": {name: sha256(HERE / name) for name in
                                        ["pipeline.py", "blender_export.py", "G3djProbe.java"]},
                    **metadata}
        manifest["statistics"] = validate_model(read_json(stage / manifest["runtime_model"]), stage / "runtime")
        manifest["files"] = inventory(stage)
        write_json(stage / "manifest.json", manifest)
        validate_bundle(stage)
        stage.rename(output)
        return validate_bundle(output)
    except Exception:
        shutil.rmtree(stage, ignore_errors=True)
        raise


def package_bundle(root, output, *, allow_unverified_license=False):
    root, output = Path(root).resolve(), Path(output).absolute()
    validate_bundle(root)
    require(allow_unverified_license, "License unverified: review provenance; explicit --allow-unverified-license needed for a review-only archive")
    no_links(output)
    require(not output.exists() and not output.resolve().is_relative_to(root), "Archive must be new and outside the bundle")
    output.parent.mkdir(parents=True, exist_ok=True)
    names = sorted(["manifest.json", *inventory(root)])
    try:
        with zipfile.ZipFile(output, "x", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
            for name in names:
                info = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                info.create_system = 3
                info.external_attr = 0o100644 << 16
                archive.writestr(info, (root / name).read_bytes(), compresslevel=9)
        with zipfile.ZipFile(output) as archive:
            require(archive.testzip() is None and archive.namelist() == names, "Archive integrity failed")
            for name in names:
                require(hashlib.sha256(archive.read(name)).hexdigest() == sha256(root / name), f"Archive mismatch: {name}")
        return {"archive": str(output), "sha256": sha256(output), "files": len(names), "license_status": "unverified"}
    except Exception:
        output.unlink(missing_ok=True)
        raise


def probe_libgdx(root, *, jar, work_dir, java="java", javac="javac"):
    manifest = validate_bundle(root)
    jar, work_dir = Path(jar).resolve(), Path(work_dir).absolute()
    require(jar.is_file(), f"Missing LibGDX jar: {jar}")
    no_links(work_dir)
    require(not work_dir.exists(), "Probe work directory must be new")
    require(not work_dir.resolve().is_relative_to(Path(root).resolve()), "Probe work must be outside the asset bundle")
    work_dir.mkdir(parents=True)
    run_tool([javac, "--release", "17", "-cp", jar, "-d", work_dir, HERE / "G3djProbe.java"], cwd=work_dir)
    stdout = run_tool([java, "-Djava.awt.headless=true", "-cp", str(work_dir) + os.pathsep + str(jar), "G3djProbe",
                       Path(root).resolve() / manifest["runtime_model"]], cwd=work_dir)
    try:
        result = json.loads(stdout.strip())
    except ValueError as error:
        raise AssetError(f"Invalid LibGDX probe output: {stdout}") from error
    for field in ["meshes", "nodes", "materials", "vertices", "triangles", "textures"]:
        require(result[field] == manifest["statistics"][field], f"LibGDX parser disagrees: {field}")
    result["gdx_jar_sha256"] = sha256(jar)
    return result


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    subs = parser.add_subparsers(dest="command", required=True)
    export = subs.add_parser("export", help="Copy editable source and export selected collections; never overwrite")
    export.add_argument("--blender", required=True)
    export.add_argument("--source", required=True)
    export.add_argument("--output", required=True)
    export.add_argument("--asset-id", required=True)
    export.add_argument("--collection", action="append", dest="collections", required=True)
    export.add_argument("--readme")
    export.add_argument("--frame", type=int, default=1)
    export.add_argument("--license-note", default="No redistribution license supplied; review the source provenance before redistribution.")
    validate = subs.add_parser("validate", help="Validate dependency hashes, PNGs, geometry, references and inventory")
    validate.add_argument("bundle", nargs="?", help="Bundle directory; omit to audit project recipes and scan the shipped house models")
    package = subs.add_parser("package", help="Deterministic standalone review bundle; not the game package")
    package.add_argument("bundle")
    package.add_argument("--output", required=True)
    package.add_argument("--allow-unverified-license", action="store_true")
    probe = subs.add_parser("probe-libgdx", help="Compile/run read-only G3DJ ModelData + PNG decode probe; no OpenGL")
    probe.add_argument("bundle")
    probe.add_argument("--jar", required=True)
    probe.add_argument("--work-dir", required=True)
    probe.add_argument("--java", default="java")
    probe.add_argument("--javac", default="javac")
    args = vars(parser.parse_args(argv))
    command = args.pop("command")
    try:
        if command == "export":
            result = export_bundle(**args)
        elif command == "validate":
            if args["bundle"] is None:
                result = source_recipe_coverage()
                # House recipes enforce this check. Other shipped models still need a geometry cleanup.
                models = sorted((HERE.parents[1] / "src/main/resources/models/houses").rglob("*.g3dj"))
                require(models, "No shipped house G3DJ models found")
                violations = [message for model in models for message in check_file(model)]
                require(not violations, "Z-fighting:\n" + "\n".join(violations))
                result["zfight_models_checked"] = len(models)
            else:
                result = validate_bundle(args["bundle"])
        elif command == "package":
            result = package_bundle(args.pop("bundle"), **args)
        else:
            result = probe_libgdx(args.pop("bundle"), **args)
        print(json.dumps(result, indent=2, sort_keys=True, allow_nan=False))
        return 0
    except (AssetError, OSError, KeyError, TypeError) as error:
        print(f"Asset pipeline error: {error}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
