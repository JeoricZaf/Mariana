"""Check exported G3DJ triangle meshes for overlapping, nearly coplanar surfaces."""
import argparse
from collections import defaultdict
from dataclasses import dataclass
import json
import math
from pathlib import Path
import sys


DEFAULT_DISTANCE = 0.0001  # 0.1 mm
DEFAULT_AREA = 0.000001    # 1 mm²
DEFAULT_NORMAL_DOT = 0.9999
CONTACT_DISTANCE = 0.000002  # Exported coordinates have six decimal places.
# AshoreScene switches between these TV feeds; both never draw in the same frame.
EXCLUSIVE_NODES = {"barangay-house": {frozenset(("TV_News", "TV_Weather"))}}


def subtract(a, b):
    return a[0] - b[0], a[1] - b[1], a[2] - b[2]


def dot(a, b):
    return a[0]*b[0] + a[1]*b[1] + a[2]*b[2]


def cross(a, b):
    return a[1]*b[2] - a[2]*b[1], a[2]*b[0] - a[0]*b[2], a[0]*b[1] - a[1]*b[0]


def position_layout(attributes):
    widths = {"POSITION": 3, "NORMAL": 3, "TANGENT": 3, "BINORMAL": 3,
              "COLOR": 4, "COLORPACKED": 1}
    offset = None
    stride = 0
    for attribute in attributes:
        if attribute == "POSITION":
            offset = stride
        stride += 2 if attribute.startswith(("TEXCOORD", "BLENDWEIGHT")) else widths[attribute]
    if offset is None:
        raise ValueError("Mesh is missing POSITION")
    return offset, stride


def transform(node, parent):
    """Compose the G3DJ node's translation, XYZW quaternion and scale."""
    x, y, z, w = node.get("rotation", (0, 0, 0, 1))
    sx, sy, sz = node.get("scale", (1, 1, 1))
    tx, ty, tz = node.get("translation", (0, 0, 0))
    local = (
        ((1-2*(y*y+z*z))*sx, 2*(x*y-z*w)*sy, 2*(x*z+y*w)*sz, tx),
        (2*(x*y+z*w)*sx, (1-2*(x*x+z*z))*sy, 2*(y*z-x*w)*sz, ty),
        (2*(x*z-y*w)*sx, 2*(y*z+x*w)*sy, (1-2*(x*x+y*y))*sz, tz),
    )
    if parent is None:
        return local
    return tuple(
        tuple(sum(row[k] * local[k][j] for k in range(3)) for j in range(3))
        + (sum(row[k] * local[k][3] for k in range(3)) + row[3],)
        for row in parent
    )


@dataclass(slots=True)
class Triangle:
    vertices: tuple
    normal: tuple
    low: tuple
    high: tuple
    area: float
    axes: tuple
    label: tuple


def triangles(model, min_area):
    parts = {}
    for mesh in model["meshes"]:
        offset, stride = position_layout(mesh["attributes"])
        values = mesh["vertices"]
        positions = [tuple(values[i:i+3]) for i in range(offset, len(values), stride)]
        for part in mesh["parts"]:
            if part["type"] == "TRIANGLES":
                parts[part["id"]] = mesh.get("id") or part["id"], positions, part["indices"]

    def visit(nodes, parent=None):
        for node in nodes:
            world = transform(node, parent)
            prefix = tuple(row[:3] for row in world)
            for part in node.get("parts", ()):
                part_id = part["meshpartid"]
                if part_id not in parts:
                    continue
                mesh, positions, indices = parts[part_id]
                # LibGDX applies skinning in model space, with identity bind-pose matrices.
                points = positions if part.get("bones") else [
                    tuple(dot(row, p) + affine[3] for row, affine in zip(prefix, world))
                    for p in positions
                ]
                for i in range(0, len(indices), 3):
                    a, b, c = (points[indices[i+j]] for j in range(3))
                    normal = cross(subtract(b, a), subtract(c, a))
                    twice_area = math.sqrt(dot(normal, normal))
                    if twice_area <= 2 * min_area:
                        continue
                    normal = tuple(v / twice_area for v in normal)
                    axis = max(range(3), key=lambda k: abs(normal[k]))
                    axes = tuple(k for k in range(3) if k != axis)
                    yield Triangle((a, b, c), normal, tuple(map(min, zip(a, b, c))),
                                   tuple(map(max, zip(a, b, c))), twice_area / 2, axes,
                                   (node["id"], mesh))
            yield from visit(node.get("children", ()), world)

    return list(visit(model["nodes"]))


@dataclass(slots=True)
class Region:
    low: tuple
    high: tuple
    items: tuple
    children: tuple


def partition(mesh, ids):
    low = tuple(min(mesh[i].low[k] for i in ids) for k in range(3))
    high = tuple(max(mesh[i].high[k] for i in ids) for k in range(3))
    if len(ids) <= 12:
        return Region(low, high, tuple(ids), ())
    axis = max(range(3), key=lambda k: high[k] - low[k])
    ids.sort(key=lambda i: mesh[i].low[axis] + mesh[i].high[axis])
    mid = len(ids) // 2
    return Region(low, high, (), (partition(mesh, ids[:mid]), partition(mesh, ids[mid:])))


def nearby(region, tri, margin, start):
    a, b, c = tri.low
    x, y, z = tri.high
    stack = [region]
    while stack:
        r = stack.pop()
        if (r.high[0]+margin < a or r.high[1]+margin < b or r.high[2]+margin < c
                or r.low[0]-margin > x or r.low[1]-margin > y or r.low[2]-margin > z):
            continue
        for i in r.items:
            if i >= start:
                yield i
        stack.extend(r.children)


def signed_area(polygon):
    if len(polygon) < 3:
        return 0.0
    ox, oy = polygon[0]
    return sum((a[0]-ox)*(b[1]-oy) - (a[1]-oy)*(b[0]-ox)
               for a, b in zip(polygon[1:], polygon[2:])) / 2


def split_polygon(polygon, a, b):
    """Split a convex polygon at a directed line, returning the left and right sides."""
    ax, ay = a
    dx, dy = b[0] - ax, b[1] - ay
    previous = polygon[-1]
    last = dx * (previous[1] - ay) - dy * (previous[0] - ax)
    left, right = [], []
    for point in polygon:
        distance = dx * (point[1] - ay) - dy * (point[0] - ax)
        if (distance >= 0) != (last >= 0):
            t = last / (last - distance)
            crossing = tuple(a + t * (b - a) for a, b in zip(previous, point))
            left.append(crossing)
            right.append(crossing)
        (left if distance >= 0 else right).append(point)
        previous, last = point, distance
    return left, right


def clip_triangle(subject, clip):
    """Sutherland-Hodgman intersection of projected triangles."""
    if signed_area(clip) < 0:
        clip = clip[::-1]
    for a, b in zip(clip, clip[1:] + clip[:1]):
        subject, _ = split_polygon(subject, a, b)
        if len(subject) < 3:
            return []
    return subject


def subtract_cover(subject, cover):
    """Return disjoint polygon fragments outside a convex contact patch."""
    if signed_area(cover) < 0:
        cover = cover[::-1]
    fragments = []
    for a, b in zip(cover, cover[1:] + cover[:1]):
        subject, outside = split_polygon(subject, a, b)
        if abs(signed_area(outside)) > 1e-12:
            fragments.append(outside)
        if len(subject) < 3:
            break
    return fragments


def overlap(a, b, distance, min_area):
    u, v = a.axes
    if any(min(a.high[k], b.high[k]) + distance < max(a.low[k], b.low[k]) for k in range(3)):
        return None
    width = min(a.high[u], b.high[u]) - max(a.low[u], b.low[u])
    height = min(a.high[v], b.high[v]) - max(a.low[v], b.low[v])
    w = 3 - u - v
    projected = abs(a.normal[w])
    if width <= 0 or height <= 0 or width * height <= min_area * projected:
        return None
    # Compare all vertices in both directions, so a crossing plane cannot masquerade as parallel.
    separation = max(abs(dot(ref.normal, subtract(p, ref.vertices[0])))
                     for ref, other in ((a, b), (b, a)) for p in other.vertices)
    if separation > distance:
        return None
    polygon = clip_triangle([(p[u], p[v]) for p in a.vertices], [(p[u], p[v]) for p in b.vertices])
    area = abs(signed_area(polygon)) / projected
    return (area, separation, polygon) if area > min_area else None


def check_model(model, *, distance=DEFAULT_DISTANCE, min_area=DEFAULT_AREA, normal_dot=DEFAULT_NORMAL_DOT):
    """Return grouped findings in runtime world coordinates at the exported rest pose."""
    mesh = triangles(model, min_area)
    if not mesh:
        return []
    tree = partition(mesh, list(range(len(mesh))))
    exclusive = EXCLUSIVE_NODES.get(model.get("id"), ())
    backed = {}
    results = defaultdict(lambda: [0, 0.0, math.inf, 0.0, None])

    def hidden(i):
        if i not in backed:
            a = mesh[i]
            # Opposite-facing, flush surfaces cover internal solid-to-solid contacts.
            u, v = a.axes
            uncovered = [[(p[u], p[v]) for p in a.vertices]]
            for j in nearby(tree, a, CONTACT_DISTANCE, 0):
                b = mesh[j]
                if dot(a.normal, b.normal) > -DEFAULT_NORMAL_DOT:
                    continue
                contact = overlap(a, b, CONTACT_DISTANCE, 1e-12)
                if contact:
                    uncovered = [fragment for piece in uncovered for fragment in subtract_cover(piece, contact[2])]
                    if not uncovered:
                        break
            backed[i] = not uncovered
        return backed[i]

    for i, a in enumerate(mesh):
        for j in nearby(tree, a, distance, i + 1):
            b = mesh[j]
            if dot(a.normal, b.normal) < normal_dot:
                continue
            hit = overlap(a, b, distance, min_area)
            if not hit or frozenset((a.label[0], b.label[0])) in exclusive or hidden(i) or hidden(j):
                continue
            area, separation, polygon = hit
            u, v = a.axes
            w = 3 - u - v
            point = list(a.vertices[0])
            point[u] = sum(p[0] for p in polygon) / len(polygon)
            point[v] = sum(p[1] for p in polygon) / len(polygon)
            point[w] -= dot(a.normal, subtract(point, a.vertices[0])) / a.normal[w]
            row = results[tuple(sorted((a.label, b.label)))]
            row[0] += 1
            row[1] += area
            row[2] = min(row[2], separation)
            row[3] = max(row[3], separation)
            if row[4] is None:
                row[4] = point
    return sorted(results.items())


def check_file(path, **thresholds):
    with path.open(encoding="utf-8") as handle:
        findings = check_model(json.load(handle), **thresholds)
    return format_findings(path, findings)


def format_findings(path, findings):
    messages = []
    for (a, b), (count, area, nearest, farthest, point) in findings:
        xyz = ", ".join(f"{value:.6f}" for value in point)
        messages.append(f"{path}: {a[0]} [{a[1]}] / {b[0]} [{b[1]}]: {count} triangle pairs, "
                        f"overlap {area:.8f} m^2, plane distance {nearest:.7f} to {farthest:.7f} m, "
                        f"world (X, Y, Z) = ({xyz}) m")
    return messages


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("models", nargs="+", type=Path, help="G3DJ files or directories to scan recursively")
    parser.add_argument("--distance", type=float, default=DEFAULT_DISTANCE, help="Maximum plane distance in metres")
    parser.add_argument("--min-area", type=float, default=DEFAULT_AREA, help="Minimum overlap in square metres")
    parser.add_argument("--normal-dot", type=float, default=DEFAULT_NORMAL_DOT, help="Minimum same-facing normal dot")
    args = parser.parse_args(argv)
    if not (math.isfinite(args.distance) and args.distance >= 0
            and math.isfinite(args.min_area) and args.min_area > 0 and 0 < args.normal_dot <= 1):
        parser.error("Expected finite positive thresholds and a normal dot in (0, 1]")
    paths = sorted({p for word in args.models for p in
                    (word.rglob("*.g3dj") if word.is_dir() else (word,))})
    if not paths:
        parser.error("No G3DJ files found")
    failed = False
    for path in paths:
        try:
            messages = check_file(path, distance=args.distance, min_area=args.min_area, normal_dot=args.normal_dot)
        except (OSError, ValueError, KeyError, IndexError) as error:
            print(f"{path}: cannot check geometry: {error}", file=sys.stderr)
            failed = True
            continue
        if messages:
            failed = True
            print("\n".join(messages), file=sys.stderr)
    if not failed:
        print(f"Z-fighting check passed for {len(paths)} G3DJ model(s)")
    return int(failed)


if __name__ == "__main__":
    sys.exit(main())
