"""Earth 地图的投影、海岸对齐与水系栅格。"""
import gzip
import json
import math
from pathlib import Path
import struct

import cv2
import numpy as np
from scipy import ndimage
from scipy.spatial import cKDTree

WIDTH, HEIGHT = 4440, 2600
SOURCE_W, SOURCE_H = 21600, 10800
SHIFT = 4


def remap(image, x, y, interpolation=cv2.INTER_LINEAR):
    return cv2.remap(image, np.ascontiguousarray(x, dtype=np.float32), np.ascontiguousarray(np.clip(y, 0, image.shape[0]-1), dtype=np.float32),
                     interpolation, borderMode=cv2.BORDER_WRAP)


def smooth(value):
    value = np.clip(value, 0., 1.)
    return value * value * (3. - 2. * value)


class Projection:
    def __init__(self, path):
        coefficients = json.loads(Path(path).read_text(encoding="utf-8"))
        self.pixels_per_degree, self.origin = coefficients["cx"]
        latitudes = np.linspace(89, -85, 50000)
        self.y_index = np.polyval(coefficients["cy"], latitudes)
        self.latitudes = latitudes
        if not np.all(np.diff(self.y_index) > 0):
            raise ValueError("纬度校准必须自北向南单调递增")

    def source(self, x, y):
        # 在太平洋补齐拟合经度与整周之间的余量，画布两侧都指向同一条经线。
        x = np.remainder(x, WIDTH)
        excess = WIDTH / self.pixels_per_degree - 360.
        lon = (x - self.origin) / self.pixels_per_degree - excess * smooth((x - 3760.) / 620.)
        lat = np.interp(y, self.y_index, self.latitudes).astype(np.float32)
        u = np.remainder((lon + 180.) * (SOURCE_W / 360.), SOURCE_W) - 0.5
        v = (90. - lat) * (SOURCE_H / 180.) - 0.5
        return u.astype(np.float32), v.astype(np.float32)


def read_polygons(path):
    data = memoryview(Path(path).read_bytes())
    total, = struct.unpack_from(">I", data)
    offset = 4
    land, sea = [], []
    for _ in range(total):
        _, water, count = struct.unpack_from(">i?i", data, offset)
        offset += 9
        coords = np.frombuffer(data, dtype=">i4", count=count * 2, offset=offset).reshape(count, 2)
        offset += count * 8
        (sea if water else land).append(coords.astype(np.int32))
    if (len(land), len(sea), offset) != (4116, 281, len(data)):
        raise ValueError("省份几何与本版 Earth 地图不符")
    return land, sea


def game_mask(polygons, factor):
    output = np.zeros((HEIGHT * factor, WIDTH * factor), dtype=np.uint8)
    for coords in polygons:
        line = (coords * (factor << SHIFT) - (1 << (SHIFT - 1))).astype(np.int32)
        cv2.fillPoly(output, [line], 255, shift=SHIFT)
        for edge, offset in ((line[:, 0].min() < 0, WIDTH), (line[:, 0].max() >= (WIDTH * factor << SHIFT), -WIDTH)):
            if edge:
                moved = line.copy()
                moved[:, 0] += (offset * factor) << SHIFT
                cv2.fillPoly(output, [moved], 255, shift=SHIFT)
    return output


def features(directory, name):
    with gzip.open(Path(directory) / ("ne_10m_" + name + ".geojson.gz"), "rt", encoding="utf-8") as f:
        return json.load(f)["features"]


def project_line(coords, width):
    ll = np.asarray(coords, dtype=np.float64)
    lon = np.rad2deg(np.unwrap(np.deg2rad(ll[:, 0])))
    xy = np.column_stack(((lon + 180.) * (width / 360.) - 0.5,
                          (90. - ll[:, 1]) * (width / 360.) - 0.5))
    return np.rint(xy * (1 << SHIFT)).astype(np.int32)


def copies(points, width):
    lo, hi = int(points[:, 0].min()), int(points[:, 0].max())
    period = width << SHIFT
    for k in range(math.ceil(-hi / period), math.floor((period - 1 - lo) / period) + 1):
        if k == 0:
            yield points
        else:
            shifted = points.copy()
            shifted[:, 0] += k * period
            yield shifted


def paint_polygons(mask, feature, colour, antialias):
    geom = feature["geometry"]
    ringsets = [geom["coordinates"]] if geom["type"] == "Polygon" else geom["coordinates"]
    for rings in ringsets:
        for i, ring in enumerate(rings):
            pts = project_line(ring, mask.shape[1])
            for shape in copies(pts, mask.shape[1]):
                cv2.fillPoly(mask, [shape], colour if i == 0 else 0, lineType=antialias, shift=SHIFT)


def natural_masks(directory):
    coast = np.zeros((SOURCE_H, SOURCE_W), dtype=np.uint8)
    for feature in features(directory, "land"):
        if feature["properties"].get("featurecla") != "Null island":
            paint_polygons(coast, feature, 255, cv2.LINE_8)
    hydro = np.zeros((SOURCE_H, SOURCE_W), dtype=np.uint8)
    for feature in features(directory, "lakes"):
        properties = feature["properties"]
        if properties.get("featurecla") == "Reservoir":
            try:
                if not 0 < int(properties.get("year", 0)) <= 1936:
                    continue
            except (TypeError, ValueError):
                continue
        paint_polygons(hydro, feature, 218, cv2.LINE_AA)
    rivers = features(directory, "rivers_lake_centerlines")
    for feature in sorted(rivers, key=lambda f: -f["properties"]["scalerank"]):
        p = feature["properties"]
        rank = p["scalerank"]
        if p["featurecla"] != "River" or rank > 8:
            continue
        geom = feature["geometry"]
        lines = [geom["coordinates"]] if geom["type"] == "LineString" else geom["coordinates"]
        ink = int(max(64, 175 - 13 * rank))
        for coords in lines:
            for line in copies(project_line(coords, SOURCE_W), SOURCE_W):
                cv2.polylines(hydro, [line], False, ink, 2 if rank <= 3 else 1, cv2.LINE_AA, SHIFT)
    return coast, hydro


def shore_points(mask):
    edge = mask & ~ndimage.binary_erosion(mask, border_value=0)
    edge[:1] = False
    edge[-1:] = False
    y, x = np.nonzero(edge)
    return np.column_stack((x, y))


def register_coasts(game, natural):
    # 在海岸附近平滑地移动地理采样点，内陆沿用项目原有的投影。
    source = shore_points(natural)
    margin = 45
    west = source[source[:, 0] < margin] + [WIDTH, 0]
    east = source[source[:, 0] > WIDTH - margin] - [WIDTH, 0]
    source = np.vstack((source, west, east))
    target = shore_points(game)[::2]
    distance, index = cKDTree(source).query(target, distance_upper_bound=26.)
    keep = np.isfinite(distance)
    target = target[keep]
    delta = source[index[keep]] - target
    scale = 4
    shape = (HEIGHT // scale, WIDTH // scale)
    position = (target[:, 1] // scale, target[:, 0] // scale)
    weight = np.zeros(shape, dtype=np.float32)
    np.add.at(weight, position, 1.)
    def blur(a, sigma):
        return ndimage.gaussian_filter(a, sigma, mode=("nearest", "wrap"))
    short, wide = blur(weight, 2.0), blur(weight, 7.5)
    fields = []
    for component in delta.T:
        sums = np.zeros(shape, dtype=np.float32)
        np.add.at(sums, position, component)
        wide_shift = blur(sums, 7.5) / (wide + .035)
        fields.append((blur(sums, 2.0) + .18 * wide_shift) / (short + .18))
    return fields


def field_value(field, x, y):
    u, v = (x + .5) / 4. - .5, (y + .5) / 4. - .5
    return cv2.remap(field, u, np.maximum(0, np.minimum(v, field.shape[0] - 1)),
                     cv2.INTER_LINEAR, borderMode=cv2.BORDER_WRAP)


def distance_to_land(land):
    pad = 96
    water = np.pad(~land, ((0, 0), (pad, pad)), mode="wrap")
    return np.minimum(ndimage.distance_transform_edt(water)[:, pad:-pad], 80.).astype(np.float32)


def extend_land(rgb, gray, natural):
    # 岸线两侧有少量配准误差。用最近的真实陆地颜色补齐岸缘，避免把原图的白色海面印到岸上。
    radius = 40
    valid = ndimage.binary_erosion(natural, iterations=1) & (np.min(rgb, axis=2) < 245)
    invalid = np.pad(~valid, ((0, 0), (radius, radius)), mode="wrap")
    pos = ndimage.distance_transform_edt(invalid, return_distances=False, return_indices=True)
    yy = pos[0, :, radius:-radius]
    xx = (pos[1, :, radius:-radius] - radius) % WIDTH
    return rgb[yy, xx], gray[yy, xx]


def shore_distance(mask, limit):
    """带符号距离用 1/8 像素记录。分带计算保留东西环绕，避免全世界的浮点中间图。"""
    height, width = mask.shape
    result = np.empty((height, width), np.int16)
    edge = limit + 3
    for y in range(0, height, 256):
        end = min(height, y + 256)
        lo, hi = max(0, y-edge), min(height, end+edge)
        band = np.pad(mask[lo:hi] > 0, ((0, 0), (edge, edge)), mode="wrap").astype(np.uint8)
        inner = cv2.distanceTransform(band, cv2.DIST_L2, 5)
        outer = cv2.distanceTransform(1-band, cv2.DIST_L2, 5)
        distance = np.clip(inner - outer, -limit, limit)
        distance -= np.sign(distance) * .5
        result[y:end] = np.rint(distance[y-lo:end-lo, edge:edge+width]*8.).astype(np.int16)
    return result
