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
FSR_BASE = "https://raw.githubusercontent.com/GPUOpen-LibrariesAndSDKs/FidelityFX-SDK/v2.4.0/Kits/FidelityFX/"
FSR_ARTIFACTS = (
    ("signedbin/amd_fidelityfx_loader_vk.dll", "lib/fsr/windows-x86_64/amd_fidelityfx_loader_vk.dll", "38a56a01fb3565c0757d9f5c1e4e69de4b65e5f2e5769b323b200dc1f142bab9"),
    ("signedbin/amd_fidelityfx_upscaler_vk.dll", "lib/fsr/windows-x86_64/amd_fidelityfx_upscaler_vk.dll", "4a7e895af6e0b615d40a84d59eb8c2b1054ad91cdd0c739567940270d51bdab7"),
    ("docs/license.md", "third-party-licenses/AMD-FSR-2.4.0-LICENSE.md", "32357259b965d6a8001e9e508ba60eda6034027c5923a7d226ffbaff813c2bfb"),
)


def fetch_fsr():
    manifest = []
    for upstream, relative, digest in FSR_ARTIFACTS:
        path = ROOT / relative
        url = FSR_BASE + upstream
        data = path.read_bytes() if path.exists() else urllib.request.urlopen(url, timeout=120).read()
        if hashlib.sha256(data).hexdigest() != digest:
            raise RuntimeError("Pinned AMD FSR checksum mismatch: " + relative)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        manifest.append({"coordinate": "amd:fsr-sdk:2.4.0:" + Path(relative).name,
                         "path": relative, "url": url, "sha1": hashlib.sha1(data).hexdigest(),
                         "sha256": digest, "bytes": len(data),
                         "license_files": ["third-party-licenses/AMD-FSR-2.4.0-LICENSE.md"]})
    return manifest

# Shaderc 2023.6 is the compiler bundled by LWJGL 3.3.3 (see its release notes).
# Compiler dependency revisions come from google/shaderc v2023.6 DEPS.
VULKAN_NOTICES = (
    ("MoltenVK-1.2.5-LICENSE.txt", "KhronosGroup/MoltenVK/v1.2.5/LICENSE", "cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30"),
    ("shaderc-2023.6-LICENSE.txt", "google/shaderc/v2023.6/LICENSE", "c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4"),
    ("glslang-shaderc-2023.6-LICENSE.txt", "KhronosGroup/glslang/76b52ebf77833908dc4c0dd6c70a9c357ac720bd/LICENSE.txt", "adb783e734e906d1f46db5df29991dbde84bdb0ceab502ac2febb44fe3c2b5f4"),
    ("spirv-tools-shaderc-2023.6-LICENSE.txt", "KhronosGroup/SPIRV-Tools/e553b884c7c9febaa4e52334f683641fb5f196a0/LICENSE", "cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30"),
    ("spirv-headers-shaderc-2023.6-LICENSE.txt", "KhronosGroup/SPIRV-Headers/124a9665e464ef98b8b718d572d5f329311061eb/LICENSE", "9b243f6f0bf44e295ff411a0f7b7642d1d0dff7cdc42507e9f7206f439e51b5a"),
)

def fetch_vulkan_notices():
    for filename, upstream, digest in VULKAN_NOTICES:
        path = NOTICES / filename
        data = path.read_bytes() if path.exists() else urllib.request.urlopen(
            "https://raw.githubusercontent.com/" + upstream, timeout=30).read()
        if hashlib.sha256(data).hexdigest() != digest:
            raise RuntimeError("Pinned notice checksum mismatch: " + filename)
        path.write_bytes(data)

def coordinates():
    yield ("com.badlogicgames.gdx", "gdx", "1.14.2", "")
    yield ("com.badlogicgames.gdx", "gdx-backend-lwjgl3", "1.14.2", "")
    yield ("com.badlogicgames.gdx", "gdx-platform", "1.14.2", "natives-desktop")
    yield ("com.badlogicgames.gdx", "gdx-jnigen-loader", "2.5.2", "")
    for module in ("lwjgl", "lwjgl-glfw", "lwjgl-jemalloc", "lwjgl-openal", "lwjgl-stb"):
        for platform in ("", "natives-linux", "natives-windows", "natives-macos", "natives-macos-arm64"):
            yield ("org.lwjgl", module, "3.3.3", platform)
    # Windows/Linux use the system Vulkan loader. macOS classifiers bundle MoltenVK.
    for platform in ("", "natives-macos", "natives-macos-arm64"):
        yield ("org.lwjgl", "lwjgl-vulkan", "3.3.3", platform)
    for platform in ("", "natives-linux", "natives-windows", "natives-macos", "natives-macos-arm64"):
        yield ("org.lwjgl", "lwjgl-shaderc", "3.3.3", platform)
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
    if artifact in ("lwjgl-vulkan", "lwjgl-shaderc"):
        licenses.append("third-party-licenses/lwjgl-LICENSE.md")
    if artifact == "lwjgl-shaderc":
        licenses.extend("third-party-licenses/" + filename for filename, _, _ in VULKAN_NOTICES if not filename.startswith("MoltenVK"))
    if artifact == "lwjgl-vulkan" and classifier.startswith("natives-macos"):
        licenses.append("third-party-licenses/MoltenVK-1.2.5-LICENSE.txt")
    print("Verified " + filename, flush=True)
    return {"coordinate": ":".join(coordinate), "path": destination.relative_to(ROOT).as_posix(),
            "url": url, "sha1": actual, "sha256": hashlib.sha256(data).hexdigest(),
            "bytes": len(data), "license_files": licenses}

def main():
    for directory in (LIB, SOURCES, NOTICES):
        directory.mkdir(parents=True, exist_ok=True)
    fetch_vulkan_notices()
    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        manifest = list(pool.map(download, coordinates()))
    manifest.extend(fetch_fsr())
    (ROOT / "DEPENDENCIES.json").write_text(json.dumps(manifest, indent=2) + "\n")
    print("Complete: %d verified artifacts, %.1f MiB" % (len(manifest), sum(x["bytes"] for x in manifest) / 1048576))

if __name__ == "__main__":
    main()
