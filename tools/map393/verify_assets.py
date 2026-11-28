#!/usr/bin/env python3
"""检查交付地图所有切片的实际像素，包括左右半图、经度环绕和上下相邻片的重叠。"""
import argparse
import hashlib
from pathlib import Path
import struct
import zlib

import numpy as np
from PIL import Image


def decoded(path, size):
    with Image.open(path) as image:
        if image.format != "JPEG" or image.mode != "RGB" or image.size != size:
            raise ValueError("图片尺寸或编码错误：" + str(path))
        return np.array(image)


def digest(pixels):
    return hashlib.sha256(pixels.tobytes()).digest()


def verify(root):
    expected = {"layout.txt", "elevation.bin"}
    if (root/"layout.txt").read_text().strip() != "26640 15600 112 8":
        raise ValueError("地图布局错误")
    total, seams = 0, 0
    for span, density in ((112, 6), (336, 2)):
        columns = (2220 + span - 1) // span
        rows = (2600 + span - 1) // span
        edges = {}
        for side, letter in enumerate("LR"):
            for row in range(rows):
                for col in range(columns):
                    name = f"{side}_{row}_{col}.jpg" if density == 6 else f"mid_{letter}_{col}_{row}.jpg"
                    expected.add(name)
                    width = min(span, 2220 - col*span)*density + 16
                    height = min(span, 2600 - row*span)*density + 16
                    tile = decoded(root/name, (width, height))
                    edges[side*columns+col,row] = (digest(tile[:, :16]), digest(tile[:, -16:]),
                                                    digest(tile[:16]), digest(tile[-16:]))
                    total += 1
        for (col, row), edge in edges.items():
            if edge[1] != edges[(col+1) % (columns*2),row][0]:
                raise ValueError(f"{density} 倍图层出现竖缝：{col}, {row}")
            seams += 1
            if row+1 < rows:
                if edge[3] != edges[col,row+1][2]:
                    raise ValueError(f"{density} 倍图层出现横缝：{col}, {row}")
                seams += 1
    for letter in "LR":
        for suffix, size in (("", (2220,2600)), ("_2048", (1748,2048)), ("_1024", (874,1024))):
            name = "overview_"+letter+suffix+".jpg"
            expected.add(name)
            decoded(root/name, size)
    compressed = zlib.decompressobj()
    dem = compressed.decompress((root/"elevation.bin").read_bytes())
    if (not compressed.eof or compressed.unused_data or len(dem) != 8+2220*1300*2
            or struct.unpack(">4sHH", dem[:8]) != (b"TM34",2220,1300)):
        raise ValueError("3D 高程网格损坏")
    elevation = np.frombuffer(dem, dtype=">u2", offset=8).reshape(1300,2220)
    if elevation.max() != 18 * 256 or np.count_nonzero(elevation) < 400000:
        raise ValueError("高程范围错误")
    if {p.name for p in root.iterdir()} != expected:
        raise ValueError("地图文件清单不符")
    print(f"{total} 张切片、6 张概览、{seams} 条相邻接缝逐像素一致；高程网格正常")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("root",type=Path)
    verify(cli.parse_args().root)
