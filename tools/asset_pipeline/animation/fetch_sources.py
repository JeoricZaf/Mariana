"""Fetch pinned source clips listed in a sources.json into a pool folder and check SHA-256.

Run: python fetch_sources.py --sources examples/augustin-idle-dock/sources.json --pool build/animation/pool

Files already in the pool with the right hash are not downloaded again.
A wrong hash is an error; the file is never overwritten.
"""
import argparse
import hashlib
import json
import urllib.request
from pathlib import Path


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--sources", type=Path, required=True)
    parser.add_argument("--pool", type=Path, required=True)
    args = parser.parse_args()
    args.pool.mkdir(parents=True, exist_ok=True)
    for record in json.loads(args.sources.read_text(encoding="utf-8-sig")):
        path = args.pool / record["file"]
        if not path.exists():
            with urllib.request.urlopen(record["raw_url"]) as response:
                data = response.read()
            if hashlib.sha256(data).hexdigest() != record["sha256"]:
                raise SystemExit(f"Hash mismatch from {record['raw_url']}")
            path.write_bytes(data)
            print("fetched", path)
        elif digest(path) != record["sha256"]:
            raise SystemExit(f"{path} exists with a different hash; move it aside")
        else:
            print("ok", path)


if __name__ == "__main__":
    main()
