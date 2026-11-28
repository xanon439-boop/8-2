#!/usr/bin/env python3
"""生成 Earth 底图的 6 倍、2 倍、全图概览及与点选共用的高程网格。"""
import argparse
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import zlib

import cv2
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools/map393"))
from geography import (HEIGHT, SOURCE_H, SOURCE_W, WIDTH, Projection, distance_to_land,
                       extend_land, field_value, game_mask, natural_masks, read_polygons,
                       register_coasts, remap, shore_distance, smooth)

DENSITY = 6
STRIP = WIDTH // 2
GUTTER = 8
Image.MAX_IMAGE_PIXELS = SOURCE_W * SOURCE_H + 1


def geometry(archive, scratch, jdk):
    folder = scratch / "classes"
    folder.mkdir(exist_ok=True)
    java = Path(jdk) / "bin" if jdk else None
    def program(name):
        return str(java / name) if java else name
    sources = sorted((ROOT / "tools/terrain").glob("Province_*.java"))
    subprocess.run([program("javac"), "-d", folder, *sources, ROOT / "tools/map393/ExportTerrain393.java"], check=True)
    output = scratch / "geometry.bin"
    subprocess.run([program("java"), "-cp", folder, "age.of.civilizations2.jakowski.lukasz.ExportTerrain393",
                    archive, output], check=True)
    return read_polygons(output)


def grid(x, y):
    return np.meshgrid(np.asarray(x, dtype=np.float32), np.asarray(y, dtype=np.float32))


def read_image(directory, name, mode):
    with Image.open(directory / name) as im:
        if im.size != (SOURCE_W, SOURCE_H) or im.mode != mode:
            raise ValueError("地理输入尺寸或通道不符：" + name)
        return np.array(im)


class EarthArt:
    def __init__(self, directory, polygons, calibration):
        self.proj = Projection(calibration)
        self.rgb = read_image(directory, "land.jpg", "RGB")
        self.gray = read_image(directory, "relief.jpg", "L")
        self.terrain = np.fromfile(directory / "etopo10_ice_g_i2.bin", dtype="<i2").reshape(1081, 2161)
        self.small_gray = cv2.resize(self.gray, (SOURCE_W // 8, SOURCE_H // 8), interpolation=cv2.INTER_AREA)
        self.coast, self.hydro = natural_masks(directory)
        native_land = game_mask(polygons[0], 1) > 0
        native_water = game_mask(polygons[1], 1) > 0
        gx, gy = grid(np.arange(WIDTH) + .5, np.arange(HEIGHT) + .5)
        u, v = self.proj.source(gx, gy)
        natural = remap(self.coast, u, v) > 127
        # 原陆海多边形之间有细小空隙。用地理海岸补齐缝隙，防止内陆出现深蓝裂纹。
        land = native_land | (~native_water & natural)
        self.ocean_distance = distance_to_land(land)
        self.flow = register_coasts(land, natural)
        self.natural_distance = shore_distance(self.coast, 32)
        native_distance = shore_distance(land, 32).astype(np.float32) / 8.
        padded = np.pad(native_distance, ((0, 0), (4, 4)), mode="wrap")
        self.shore = cv2.GaussianBlur(padded, (7, 7), 1.05)[:, 4:-4].copy()
        # 小岛即使被游戏放大，也要留下可与其陆地省份对应的岛核。
        _, labels, stats, _ = cv2.connectedComponentsWithStats(land.astype(np.uint8))
        small = stats[:, cv2.CC_STAT_AREA] < 160
        small[0] = False
        self.islets = np.where(small[labels], np.maximum(.14, native_distance * .63 - .36), -8.).astype(np.float32)
        self.fringe, self.fringe_gray = extend_land(remap(self.rgb, u, v), remap(self.gray, u, v), natural)

    def coordinates(self, x, y):
        dx, dy = (field_value(field, x - .5, y - .5) for field in self.flow)
        wx = np.remainder(x + dx, WIDTH)
        wy = np.clip(y + dy, 0., HEIGHT - .001)
        return wx, wy, *self.proj.source(wx, wy)

    def height(self, u, v):
        return remap(self.terrain, (u + .5) / 10., (v + .5) / 10.).astype(np.float32)

    def coastline(self, x, y, u, v):
        # 在原游戏岸线两侧最多 3.6 个逻辑像素内用地理岸线刻画海湾与半岛。
        native = remap(self.shore, x-.5, y-.5)
        geographic = remap(self.natural_distance, u, v).astype(np.float32) / 32.
        influence = 1. - smooth((np.abs(native) - 3.) / 5.)
        distance = native + np.clip(geographic - native, -3.6, 3.6) * influence
        distance = np.maximum(distance, remap(self.islets, x-.5, y-.5))
        return smooth(distance * DENSITY + .5), geographic

    def elevation(self):
        x, y = grid(np.arange(WIDTH // 2) * 2 + 1, np.arange(HEIGHT // 2) * 2 + 1)
        _, _, u, v = self.coordinates(x, y)
        # 旧网格格式以 1/256 逻辑像素记录高度；海面为零，山峰限制在 18 像素。
        height = np.clip(self.height(u, v) / 300., 0., 18.)
        coverage, _ = self.coastline(x, y, u, v)
        height *= coverage
        payload = np.rint(height * 256).astype(">u2").tobytes()
        return zlib.compress(struct.pack(">4sHH", b"TM34", WIDTH // 2, HEIGHT // 2) + payload, level=9)

    def paint(self, x, y):
        wx, wy, u, v = self.coordinates(x, y)
        native_x, native_y = x - .5, y - .5
        alpha, geographic = self.coastline(x, y, u, v)
        coast = remap(self.coast, u, v).astype(np.float32) / 255.
        pigment = remap(self.rgb, u, v).astype(np.float32)
        scalar = remap(self.gray, u, v).astype(np.float32)
        local_mean = remap(self.small_gray, (u + .5) / 8. - .5, (v + .5) / 8. - .5).astype(np.float32)
        # 原始陆色 TIFF 的海面接近白色。把海色排除于游戏海岸以内。
        near_white = smooth((pigment.min(axis=2) - 239.) / 12.)
        replace = np.maximum(1. - coast, near_white * (1. - smooth(geographic / 3.)))
        fringe = remap(self.fringe, wx - .5, wy - .5).astype(np.float32)
        pigment += (fringe - pigment) * replace[..., None]
        rim_gray = remap(self.fringe_gray, wx - .5, wy - .5).astype(np.float32)
        gray = scalar + (rim_gray - scalar) * replace
        ridge = np.clip((gray - local_mean) * .77, -27., 24.) * (1. - replace)
        lum = pigment @ np.array([.28, .55, .17], np.float32)
        land = pigment * np.float32(.78) + lum[..., None] * np.float32(.22)
        land *= np.array([.96, .925, .88], np.float32)
        land += np.array([6., 5., 5.], np.float32) + ridge[..., None]
        streams = remap(self.hydro, u, v).astype(np.float32) / 255.
        streams *= coast * .83
        land += (np.array([66., 106., 120.], np.float32) - land) * streams[..., None]

        dist = remap(self.ocean_distance, native_x, native_y)
        depth = np.maximum(-self.height(u, v), 0.)
        shelf = smooth(dist / 13.)
        depth = (.14 + .83 * (1. - np.exp(-depth / 2275.))) * shelf
        water = (np.array([48., 77., 87.], np.float32)
                 + depth[..., None] * np.array([-28., -33., -30.], np.float32))
        sea_relief = np.clip((scalar - 100.) * .19 + (scalar - local_mean) * .16, -11., 10.)
        water += (sea_relief * (1. - coast) * (.30 + .70 * shelf))[..., None]
        result = water + (land - water) * alpha[..., None]
        return np.clip(result + .5, 0, 255).astype(np.uint8)

    def render(self, scratch):
        h, w = HEIGHT * DENSITY, WIDTH * DENSITY
        master = np.memmap(scratch / "earth.rgb", mode="w+", shape=(h, w, 3), dtype=np.uint8)
        xx = (np.arange(w, dtype=np.float32) + .5) / DENSITY
        for row in range(0, h, 56):
            end = min(h, row + 56)
            x, y = grid(xx, (np.arange(row, end, dtype=np.float32) + .5) / DENSITY)
            master[row:end] = self.paint(x, y)
        master.flush()
        return master


def tile_pixels(image, origin_x, origin_y, width, height):
    xx = np.arange(origin_x - GUTTER, origin_x + width + GUTTER) % image.shape[1]
    yy = np.clip(np.arange(origin_y - GUTTER, origin_y + height + GUTTER), 0, image.shape[0] - 1)
    return image[np.ix_(yy, xx)]


def tile_set(image, out, density, span):
    for side, letter in enumerate("LR"):
        for row, y in enumerate(range(0, HEIGHT, span)):
            for col, x in enumerate(range(0, STRIP, span)):
                rect = tile_pixels(image, (side*STRIP + x)*density, y*density,
                                   min(span, STRIP-x)*density, min(span, HEIGHT-y)*density)
                name = (f"{side}_{row}_{col}.jpg" if density == DENSITY else f"mid_{letter}_{col}_{row}.jpg")
                Image.fromarray(rect).save(out / name, quality=90, subsampling=0, optimize=True)


def cut_map(master, target):
    middle = cv2.resize(master, (WIDTH*2, HEIGHT*2), interpolation=cv2.INTER_AREA)
    tile_set(master, target, DENSITY, 112)
    tile_set(middle, target, 2, 336)
    for side, letter in enumerate("LR"):
        half = Image.fromarray(middle[:, side*STRIP*2:(side+1)*STRIP*2])
        for size, suffix in (((2220, 2600), ""), ((1748, 2048), "_2048"), ((874, 1024), "_1024")):
            half.resize(size, Image.Resampling.LANCZOS).save(target / ("overview_" + letter + suffix + ".jpg"),
                                                            quality=90, subsampling=0, optimize=True)


def generate(args, scratch):
    cv2.setNumThreads(2)
    polygons = geometry(args.provinces, scratch, args.jdk)
    print("已读取 4,116 个陆地省份，开始海岸配准", flush=True)
    art = EarthArt(args.inputs, polygons, ROOT / "data/proj.json")
    args.output.mkdir(parents=True, exist_ok=True)
    dem = art.elevation()
    print("海岸和高程已就绪，开始分带渲染", flush=True)
    master = art.render(scratch)
    print("已渲染 26640×15600，开始写入分块与概览", flush=True)
    cut_map(master, args.output)
    (args.output / "elevation.bin").write_bytes(dem)
    (args.output / "layout.txt").write_text("26640 15600 112 8\n", encoding="ascii")
    print("已生成 960 张近景切片、112 张中景切片、6 张概览及高程网格", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--inputs", type=Path, default=ROOT / "inputs/map393")
    parser.add_argument("--provinces", type=Path, default=ROOT / "release/provinces_terrain.zip")
    parser.add_argument("--output", type=Path, default=ROOT / "assets/map/backgrounds/AoC2_6x")
    parser.add_argument("--jdk", type=Path)
    parser.add_argument("--scratch", type=Path, help="保留母图的空工作目录，默认在完成后清理")
    args = parser.parse_args()
    if args.scratch:
        args.scratch.mkdir(parents=True, exist_ok=True)
        generate(args, args.scratch)
    else:
        with tempfile.TemporaryDirectory(prefix="aoc2-earth393-") as tmp:
            generate(args, Path(tmp))
