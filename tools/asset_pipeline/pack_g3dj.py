#!/usr/bin/env python3
"""Write compact G3DB from an exported G3DJ without changing runtime mesh data."""
import argparse
from array import array
import json
from pathlib import Path

from village_export import ub_write


def pack(source, destination):
    with source.open(encoding='utf-8') as stream:
        model = json.load(stream)
    for mesh in model['meshes']:
        mesh['vertices'] = array('f', mesh['vertices'])
        for part in mesh['parts']:
            indices = part['indices']
            if any(type(index) is not int or not -32768 <= index <= 65535 for index in indices):
                raise ValueError(f"Invalid 16-bit indices in {part['id']}")
            part['indices'] = array('H', (index & 0xffff for index in indices))
    with destination.open('xb') as stream:
        ub_write(stream, model)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('input', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    pack(args.input, args.output)


if __name__ == '__main__':
    main()
