#!/usr/bin/env python3
"""从固定版 Natural Earth 和 ETOPO10 制作底图输入。源码包已附制作好的输入。"""
import argparse
from concurrent.futures import ThreadPoolExecutor
import gzip
import hashlib
from pathlib import Path
import shutil
import subprocess
import urllib.request

RASTER = "https://raw.githubusercontent.com/nvkelso/natural-earth-raster/f04832c819e7a203d159dffe93cd9245332d6b33/10m_rasters/"
VECTOR = "https://raw.githubusercontent.com/nvkelso/natural-earth-vector/f1890d9f152c896d250a77557a5751a93d494776/geojson/"
ETOPO = "https://raw.githubusercontent.com/g2e/etopo10/983b031cd3e01ff0dd1a7933a4213efc718da662/"
SOURCES = {
    "NE2_HR_LC_SR.tif": (RASTER + "NE2_HR_LC_SR/NE2_HR_LC_SR.tif", 699968572, "10086dc26eefa4311212064cad4db6853d171b570c9b84d5786955cfe61aea01"),
    "GRAY_HR_SR_OB.tif": (RASTER + "GRAY_HR_SR_OB/GRAY_HR_SR_OB.tif", 233410024, "020b935ef3aabadf661a08f344b1bb6b56fdc8d36953a2f27b88f32380b5a847"),
    "ne_10m_land.geojson": (VECTOR + "ne_10m_land.geojson", 10157965, "1ac90796408bc6ad6911d69448485d3c4dbf2190370080368a09976e1c9f7416"),
    "ne_10m_lakes.geojson": (VECTOR + "ne_10m_lakes.geojson", 5043554, "2d036f53dedec578001c5c30c2959ee7d4eebc1306900fa4367c49929ec8f2d9"),
    "ne_10m_rivers_lake_centerlines.geojson": (VECTOR + "ne_10m_rivers_lake_centerlines.geojson", 7307743, "bb854a900ecbd3b408df46d5e16e3e0f974ba55993f9d8b5c26e855273c0905a"),
    "etopo10_ice_g_i2.bin": (ETOPO + "etopo10_ice_g_i2.bin", 4672082, "9b761686567304a29a1a8a363c0b62ba2e2a0f9e49fa75c282a0dd604e1af24e"),
    "etopo10_ice_g_i2.hdr": (ETOPO + "etopo10_ice_g_i2.hdr", 262, "fbac24b4e7b6bf48802610081f530aa0b4768b32f3e6c71ae3efffdc365e5e76"),
    "ETOPO10-LICENSE.txt": (ETOPO + "LICENSE", 1070, "607ecc4e30d94fbd60f38eac926ba753e862c41c6745461b10c78cd8aedb7781"),
}
CHUNK = 8 * 1024 * 1024


def sha(path):
    with path.open("rb") as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def fetch(target, url, size, expected):
    if target.is_file() and sha(target) == expected:
        return
    partial = target.with_suffix(target.suffix + ".part")
    if size < CHUNK * 2:
        with urllib.request.urlopen(url, timeout=90) as remote, partial.open("wb") as f:
            shutil.copyfileobj(remote, f)
    else:
        with partial.open("wb") as f:
            f.truncate(size)
        def block(start):
            stop = min(start + CHUNK, size)
            req = urllib.request.Request(url + "?part=" + str(start), headers={"Range": f"bytes={start}-{stop-1}"})
            for attempt in range(3):
                try:
                    with urllib.request.urlopen(req, timeout=90) as response:
                        if response.status != 206 or response.headers.get("Content-Range") != f"bytes {start}-{stop-1}/{size}":
                            raise IOError("远端分块范围不符")
                        data = response.read(stop-start+1)
                    if len(data) != stop - start:
                        raise IOError("分块下载不完整")
                    with partial.open("r+b") as f:
                        f.seek(start)
                        f.write(data)
                    return
                except OSError:
                    if attempt == 2:
                        raise
        with ThreadPoolExecutor(max_workers=4) as executor:
            list(executor.map(block, range(0, size, CHUNK)))
    if partial.stat().st_size != size or sha(partial) != expected:
        raise ValueError("来源校验失败：" + target.name)
    partial.replace(target)


def prepare(raw, target):
    raw.mkdir(parents=True, exist_ok=True)
    target.mkdir(parents=True, exist_ok=True)
    for name, values in SOURCES.items():
        path = raw / name
        fetch(path, *values)
        if name.endswith(".tif"):
            out = target / ("land.jpg" if name.startswith("NE2") else "relief.jpg")
            subprocess.run(["gdal_translate", "-q", "-of", "JPEG", "-co", "QUALITY=96", path, out], check=True)
            out.with_suffix(".jpg.aux.xml").unlink(missing_ok=True)
        elif name.endswith(".geojson"):
            (target / (name + ".gz")).write_bytes(gzip.compress(path.read_bytes(), compresslevel=9, mtime=0))
        else:
            shutil.copyfile(path, target / name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("raw", type=Path, help="保留官方文件用于校验的目录")
    parser.add_argument("target", type=Path, help="传给 mapart393.py 的 --inputs")
    arguments = parser.parse_args()
    prepare(arguments.raw, arguments.target)
