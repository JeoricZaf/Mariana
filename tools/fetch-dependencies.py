#!/usr/bin/env python3
"""Fetch pinned, publisher-checksummed runtime libraries from Maven Central.

The finished download includes these libraries already; this is only for
rebuilding a source-only checkout. No administrator permissions are required.
"""
from pathlib import Path
import concurrent.futures
import hashlib
import json
import urllib.request
import urllib.error
import zipfile

ROOT = Path(__file__).resolve().parents[1]
BASE = "https://repo.maven.apache.org/maven2"
LIB = ROOT / "lib"
SOURCES = ROOT / "third-party-sources"
NOTICES = ROOT / "third-party-licenses"

def coordinates():
    yield ("com.badlogicgames.gdx", "gdx", "1.14.2", "")
    yield ("com.badlogicgames.gdx", "gdx-backend-lwjgl3", "1.14.2", "")
    yield ("com.badlogicgames.gdx", "gdx-platform", "1.14.2", "natives-desktop")
    yield ("com.badlogicgames.gdx", "gdx-jnigen-loader", "2.5.2", "")
    for module in ("lwjgl", "lwjgl-glfw", "lwjgl-jemalloc", "lwjgl-openal", "lwjgl-opengl", "lwjgl-stb"):
        for platform in ("", "natives-linux", "natives-windows", "natives-macos", "natives-macos-arm64"):
            yield ("org.lwjgl", module, "3.3.3", platform)
    yield ("com.badlogicgames.jlayer", "jlayer", "1.0.1-gdx", "")
    yield ("org.jcraft", "jorbis", "0.0.17", "")
    # Corresponding sources for the two small LGPL audio decoders.
    yield ("com.badlogicgames.jlayer", "jlayer", "1.0.1-gdx", "sources")
    yield ("org.jcraft", "jorbis", "0.0.17", "sources")

def download(coordinate):
    group, artifact, version, classifier = coordinate
    filename = artifact + "-" + version + ("-" + classifier if classifier else "") + ".jar"
    url = BASE + "/" + group.replace(".", "/") + "/" + artifact + "/" + version + "/" + filename
    destination = (SOURCES if classifier == "sources" else LIB) / filename
    if destination.exists():
        data = destination.read_bytes()
    else:
        with urllib.request.urlopen(url, timeout=45) as response:
            data = response.read()
    # Central's legacy SHA-1 files remain available for every pinned artifact.
    with urllib.request.urlopen(url + ".sha1", timeout=30) as response:
        expected = response.read().decode("ascii").strip().split()[0].lower()
    actual = hashlib.sha1(data).hexdigest()
    if expected != actual:
        raise RuntimeError("Publisher checksum mismatch: " + filename)
    destination.write_bytes(data)
    licenses = []
    with zipfile.ZipFile(destination) as jar:
        for entry in jar.namelist():
            base = Path(entry).name.lower()
            if not entry.endswith("/") and (base.startswith("license") or base.startswith("copying") or base.startswith("notice")):
                target = NOTICES / filename.removesuffix(".jar") / entry.replace("..", "_")
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(jar.read(entry))
                licenses.append(str(target.relative_to(ROOT)))
    print("Verified " + filename, flush=True)
    return {"coordinate": ":".join(coordinate), "path": str(destination.relative_to(ROOT)),
            "url": url, "sha1": actual, "sha256": hashlib.sha256(data).hexdigest(),
            "bytes": len(data), "license_files": licenses}

def main():
    for directory in (LIB, SOURCES, NOTICES):
        directory.mkdir(parents=True, exist_ok=True)
    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        manifest = list(pool.map(download, coordinates()))
    (ROOT / "DEPENDENCIES.json").write_text(json.dumps(manifest, indent=2) + "\n")
    print("Complete: %d verified artifacts, %.1f MiB" % (len(manifest), sum(x["bytes"] for x in manifest) / 1048576))

if __name__ == "__main__":
    main()
