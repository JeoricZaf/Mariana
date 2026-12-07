"""Read node and animation metadata from the character packer's libGDX UBJSON."""
import struct


class Reader:
    # libGDX's legacy dialect uses 16-bit 'i' and 32-bit 'I'.
    NUMBERS = {b"B": ">B", b"U": ">B", b"i": ">h", b"I": ">i",
               b"l": ">i", b"L": ">q", b"d": ">f", b"D": ">d"}

    def __init__(self, stream):
        self.stream = stream

    def read(self, size):
        data = self.stream.read(size)
        if size < 0 or len(data) != size:
            raise ValueError("Invalid or truncated G3DB")
        return data

    def number(self, fmt):
        return struct.unpack(fmt, self.read(struct.calcsize(fmt)))[0]

    def string(self, tag):
        length = self.number(self.NUMBERS[tag]) if tag in self.NUMBERS else self.number(">I")
        return self.read(length).decode("utf8")

    def value(self, tag, keep=True):
        if tag == b"{":
            return dict(self.fields(keep=keep))
        if tag == b"[":
            first = self.read(1)
            if first == b"$":
                kind = self.read(1)
                if self.read(1) != b"#":
                    raise ValueError("Expected a counted G3DB array")
                count = self.number(self.NUMBERS[self.read(1)])
                if count < 0:
                    raise ValueError("Invalid G3DB array count")
                if not keep and kind in self.NUMBERS:
                    self.stream.seek(count * struct.calcsize(self.NUMBERS[kind]), 1)
                    return None
                return [self.value(kind, keep) for _ in range(count)]
            items = []
            while first != b"]":
                value = self.value(first, keep)
                if keep:
                    items.append(value)
                first = self.read(1)
            return items
        if tag in self.NUMBERS:
            return self.number(self.NUMBERS[tag])
        if tag in (b"S", b"s"):
            return self.string(self.read(1)) if tag == b"S" else self.read(self.number(">B")).decode("utf8")
        if tag in (b"T", b"F", b"Z"):
            return {b"T": True, b"F": False, b"Z": None}[tag]
        raise ValueError(f"Unsupported G3DB tag {tag!r}")

    def fields(self, wanted=None, keep=True):
        tag = self.read(1)
        while tag != b"}":
            name = self.string(tag)
            retain = keep and (wanted is None or name in wanted)
            value = self.value(self.read(1), retain)
            if retain:
                yield name, value
            tag = self.read(1)


def read_animation_model(path):
    with path.open("rb") as stream:
        reader = Reader(stream)
        if reader.read(1) != b"{":
            raise ValueError("Expected a G3DB object")
        model = dict(reader.fields({"nodes", "animations"}))
        if stream.read(1):
            raise ValueError("Unexpected bytes after G3DB model")
        return model
