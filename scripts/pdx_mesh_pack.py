"""Pack five PdxMesh models and four textures, optionally adding bunker and factory pairs. Requires Pillow."""

import argparse
import math
import struct
from io import BytesIO
from pathlib import Path

from PIL import Image, ImageEnhance


def meshes(data):
    """Track the object path so nested material properties stay separate."""
    stream = BytesIO(data)

    def take(size):
        if size < 0 or size > len(data) - stream.tell():
            raise ValueError(f"invalid field length at byte {stream.tell()}")
        return stream.read(size)

    def count():
        value, = struct.unpack("<i", take(4))
        if value < 0:
            raise ValueError("negative count")
        return value

    if take(4) != b"@@b@":
        raise ValueError("expected @@b@ header")
    stack = [None]
    parts = []
    while stream.tell() < len(data):
        marker = take(1)
        if marker == b"[":
            depth = 1
            while data.startswith(b"[", stream.tell()):
                take(1)
                depth += 1
            if depth > len(stack):
                raise ValueError("skipped object level")
            del stack[depth:]
            end = data.index(b"\0", stream.tell())
            name = take(end - stream.tell() + 1)[:-1].decode("ascii")
            node = {} if name == "mesh" else None
            stack.append(node)
            if node is not None:
                parts.append(node)
            continue
        if marker != b"!":
            raise ValueError(f"unexpected marker at byte {stream.tell() - 1}")
        key = take(take(1)[0]).decode("ascii")
        kind = take(1)
        size = count()
        if kind == b"s":
            for _ in range(size):
                if not take(count()).endswith(b"\0"):
                    raise ValueError("unterminated string")
        elif kind in (b"i", b"f"):
            raw = take(size * 4)
            if stack[-1] is not None and key in ("p", "n", "u0", "tri"):
                if kind != (b"i" if key == "tri" else b"f"):
                    raise ValueError(f"wrong type for {key}")
                stack[-1][key] = struct.unpack(f"<{size}{kind.decode()}", raw)
        else:
            raise ValueError(f"unknown property type {kind!r}")
    return parts


def cross(a, b, c):
    x, y, z = (v - u for u, v in zip(a, b))
    i, j, k = (v - u for u, v in zip(a, c))
    return y*k - z*j, z*i - x*k, x*j - y*i


def tile_box(tile, columns):
    row, col = divmod(tile, columns)
    left = col * 512 // columns
    right = (col + 1) * 512 // columns
    return (left + 2, row * 256 + 2), (right - left - 4, 252)


def model(data, tile, columns=2):
    origin, extent = tile_box(tile, columns)
    points, normals, uv, faces = [], [], [], []
    for part in meshes(data):
        p, n, t, indices = (part.get(key, ()) for key in ("p", "n", "u0", "tri"))
        size = len(p) // 3
        if not size or len(p) % 3 or len(t) != size * 2 or not indices or len(indices) % 3:
            raise ValueError("invalid mesh position, UV or triangle counts")
        if min(indices) < 0 or max(indices) >= size:
            raise ValueError("triangle index outside submesh")
        if not all(math.isfinite(v) for values in (p, n, t) for v in values):
            raise ValueError("non-finite vertex attribute")
        base = len(points)
        for i in range(size):
            x, y, z = p[3*i:3*i+3]
            points.append((x, z, y))
            uv.append(t[2*i:2*i+2])
            if len(n) >= len(p):
                x, y, z = n[3*i:3*i+3]
                normals.append((x, z, y))
            else:
                normals.append(None)
        # Swapping Y and Z reverses handedness.
        for a, b, c in zip(*[iter(indices)] * 3):
            faces.append((base+a, base+c, base+b))

    if not faces:
        raise ValueError("no mesh triangles")
    sums = [[0.0] * 3 for _ in points]
    areas = []
    for face in faces:
        vector = cross(*(points[i] for i in face))
        areas.append(math.hypot(*vector))
        for i in face:
            for axis in range(3):
                sums[i][axis] += vector[axis]

    limit = 200 if len(faces) > 220 else len(faces)
    if len(faces) > 220 or len({i for face in faces for i in face}) > 400:
        faces = [faces[i] for i in sorted(range(len(faces)), key=areas.__getitem__, reverse=True)]
    remap, indices = {}, []
    for face in faces:
        if len(remap) + len(set(face).difference(remap)) > 400:
            continue
        indices.extend(remap.setdefault(i, len(remap)) for i in face)
        if len(indices) == limit * 3:
            break

    xs, ys, zs = zip(*(points[i] for i in remap))
    scale = max(max(xs) - min(xs), max(ys) - min(ys))
    if not scale:
        raise ValueError("zero horizontal span")
    offset = ((min(xs)+max(xs))/2, (min(ys)+max(ys))/2, min(zs))
    vertices = []
    for i in remap:
        position = [(v-o)/scale for v, o in zip(points[i], offset)]
        normal = normals[i]
        if normal is None or not any(normal):
            length = math.hypot(*sums[i])
            normal = [v/length for v in sums[i]] if length else (0, 0, 1)
        mapped = [(o + (v % 1.0)*span)/512 for v, o, span in zip(uv[i], origin, extent)]
        vertices.append((*position, *normal, *mapped))

    visible = []
    for face in zip(*[iter(indices)] * 3):
        triangle = [vertices[i] for i in face]
        if sum(v[5] for v in triangle) / 3 < -0.75 and max(v[2] for v in triangle) < 0.02:
            continue
        cy = sum(v[1] for v in triangle) / 3
        cz = sum(v[2] for v in triangle) / 3
        visible.append((cy + cz * 0.35, face))
    if visible:
        visible.sort(key=lambda item: item[0])
        indices = [i for _, face in visible for i in face]
    out = bytearray(struct.pack(">ii", len(vertices), len(indices)))
    for vertex in vertices:
        out.extend(struct.pack(">8f", *vertex))
    out.extend(struct.pack(f">{len(indices)}H", *indices))
    return out


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for prefix, count in (("mesh", 5), ("tex", 4)):
        for i in range(count):
            parser.add_argument(f"--{prefix}{i}", required=True, type=Path)
    parser.add_argument("--mesh5", type=Path)
    parser.add_argument("--tex4", type=Path)
    parser.add_argument("--mesh6", type=Path)
    parser.add_argument("--tex5", type=Path)
    parser.add_argument("--out-dir", required=True, type=Path)
    args = parser.parse_args()
    if (args.mesh5 is None) != (args.tex4 is None):
        parser.error("--mesh5 and --tex4 must be supplied together")
    if (args.mesh6 is None) != (args.tex5 is None):
        parser.error("--mesh6 and --tex5 must be supplied together")
    if args.mesh6 and not args.mesh5:
        parser.error("--mesh6 requires --mesh5 and --tex4")
    columns = 3 if args.mesh5 else 2
    tiles = (0, 0, 1, 2, 3)
    if args.mesh5:
        tiles += (4,)
    if args.mesh6:
        tiles += (5,)
    packed = bytearray(struct.pack(">ii", 0x48334431, len(tiles)))
    atlas = Image.new("RGBA", (512, 512))
    try:
        for i, tile in enumerate(tiles):
            path = getattr(args, f"mesh{i}")
            packed.extend(model(path.read_bytes(), tile, columns))
        for i in range(len(tiles) - 1):
            path = getattr(args, f"tex{i}")
            with Image.open(path) as image:
                origin, extent = tile_box(i, columns)
                tile = image.convert("RGBA").resize(extent, Image.LANCZOS)
                rgb = ImageEnhance.Color(tile.convert("RGB")).enhance(0.85)
                rgb = ImageEnhance.Contrast(rgb).enhance(0.92)
                if i in (2, 3):
                    rgb = ImageEnhance.Brightness(rgb).enhance(1.10)
                rgb.putalpha(tile.getchannel("A"))
                atlas.paste(rgb, origin)
        path = args.out_dir
        path.mkdir(parents=True, exist_ok=True)
        atlas.save(path / "atlas.png")
        (path / "models.bin").write_bytes(packed)
    except (OSError, ValueError, OverflowError, struct.error) as exc:
        parser.error(f"{path}: {exc}")


if __name__ == "__main__":
    main()
