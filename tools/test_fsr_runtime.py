"""Pinned AMD binary provenance and download failure behavior, entirely offline."""
from pathlib import Path
import hashlib
import importlib.util
import json
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("fetch_dependencies", ROOT / "tools/fetch-dependencies.py")
fetch = importlib.util.module_from_spec(spec)
spec.loader.exec_module(fetch)


class FsrRuntimeTests(unittest.TestCase):
    def test_pinned_runtime_is_packaged_with_its_binary_license(self):
        manifest = {entry["path"]: entry for entry in json.loads((ROOT / "DEPENDENCIES.json").read_text())}
        for upstream, relative, digest in fetch.FSR_ARTIFACTS:
            with self.subTest(path=relative):
                self.assertEqual(hashlib.sha256((ROOT / relative).read_bytes()).hexdigest(), digest)
                self.assertEqual(manifest[relative]["sha256"], digest)
                self.assertEqual(manifest[relative]["url"], fetch.FSR_BASE + upstream)
                self.assertTrue(all((ROOT / path).is_file() for path in manifest[relative]["license_files"]))

    def test_corrupt_existing_runtime_is_rejected_without_loading_or_replacing_it(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            path = root / fetch.FSR_ARTIFACTS[0][1]
            path.parent.mkdir(parents=True)
            path.write_bytes(b"corrupt")
            with patch.object(fetch, "ROOT", root), patch.object(fetch.urllib.request, "urlopen") as network:
                with self.assertRaisesRegex(RuntimeError, "checksum mismatch"):
                    fetch.fetch_fsr()
                network.assert_not_called()
            self.assertEqual(path.read_bytes(), b"corrupt")


if __name__ == "__main__":
    unittest.main()
