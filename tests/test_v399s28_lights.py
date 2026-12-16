"""Replay both Light397 passes on the same Earth cities and export a night-layer comparison."""

import argparse
import csv
import json
import math
import os
from collections import defaultdict
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE

UI = HERE.parent / "assets/UI"
CONFIG = Path("UI/v399s17_mapstyle/map_style_config.json")
PROBE = HERE / "v399s28"

# No native GL initialization. Capture calls just before GPU submission.
BATCH = """
package com.badlogic.gdx.graphics.g2d;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;

public class SpriteBatch {
    private final Color color = new Color(Color.WHITE);
    private float packed = color.toFloatBits();
    public Color getColor() { return color; }
    public float getPackedColor() { return packed; }
    public void setColor(float r, float g, float b, float a) {
        packed = color.set(r, g, b, a).toFloatBits();
    }
    public void setPackedColor(float p) {
        packed = p;
        Color.abgr8888ToColor(color, p);
    }
    public void draw(Texture tex, float x, float y, float w, float h) {}
}
"""


def fixture(folder):
    atlas = json.loads((UI / "v399s28/urban1936.json").read_text(encoding="utf-8"))
    cities = json.loads((UI / "v399s28/city_levels.json").read_text(encoding="utf-8"))["levels"]
    ranks = {(x, y): w for x, y, w, *_ in atlas["cities"]}
    if len(cities) != 3947 or len(ranks) != 3941 or ranks.keys() != {(x, y) for x, y, _ in cities}:
        raise AssertionError("City lists and atlas differ")
    with (folder / "cities.csv").open("w", encoding="utf-8", newline="") as out:
        csv.writer(out).writerows((x, y, level, ranks[x, y]) for x, y, level in cities)
    (folder / CONFIG).parent.mkdir(parents=True)
    (folder / "SpriteBatch.java").write_text(BATCH, encoding="utf-8")


def report(path):
    # Radius includes the halo and offset sprites. Light output integrates
    # textured RGB before display clipping, normalized to screen pixels.
    groups = defaultdict(dict)
    with path.open(encoding="utf-8") as stream:
        for zoom, index, rank, x, y, size, r, g, b, light in csv.reader(stream):
            zoom, rank = float(zoom), int(rank)
            for group in ("all", "7-10" if rank >= 7 else "0-2" if rank <= 2 else "3-6"):
                row = groups[zoom, group].setdefault(index, [0, 0, 0])
                row[0] = max(row[0], zoom * (math.hypot(float(x), float(y)) + float(size) / 2))
                row[1] += float(light) * zoom ** 2
                row[2] += 1
    stats = {}
    for key, records in groups.items():
        n = len(records)
        radius, light, draws = map(sum, zip(*records.values()))
        stats[key] = n, radius / n, light / n, draws
    return stats


def compare(old, new):
    print("zoom  rank   sites (s27 -> s28)   mean radius px   mean light px   sprites")
    for z in (.35, 1.2, 2.05):
        for group in ("all", "7-10", "3-6", "0-2"):
            a, b = old[z, group], new[z, group]
            print(f"{z:4.2f}  {group:5}  {a[0]:5} -> {b[0]:4}       {a[1]:5.2f} -> {b[1]:5.2f}"
                  f"     {a[2]:5.2f} -> {b[2]:5.2f}    {a[3]:5} -> {b[3]:5}")
        if not all(new[z, "7-10"][i] > old[z, "7-10"][i] and
                   new[z, "0-2"][i] < old[z, "0-2"][i] for i in (1, 2)):
            raise AssertionError(f"Historical cities or dim towns changed in the wrong direction at {z}")
        if not all(new[z, "7-10"][i] > new[z, "3-6"][i] > new[z, "0-2"][i] for i in (1, 2)):
            raise AssertionError(f"No urban brightness and radius gradient at {z}")
    if not new[.35, "all"][0] < new[1.2, "all"][0] < new[2.05, "all"][0]:
        raise AssertionError("Zoom did not reveal more towns")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    args = parser.parse_args()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory() as tmp:
        folder = Path(tmp)
        fixture(folder)

        def cp(jar):
            return os.pathsep.join(map(str, (folder, jar.resolve(), args.gdx.resolve())))

        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp(args.jar),
                        "-d", folder, folder / "SpriteBatch.java", PROBE / "light_host.java",
                        PROBE / "LightProbe.java"], check=True)
        config = json.loads((UI.parent / CONFIG).read_text(encoding="utf-8"))
        config.update(enabled=True, light_density_far=.2, light_density_mid=.42,
                      light_density_near=.68, light_size_mul=.48, light_halo_alpha_mul=.35)
        for enabled in (False, True):
            config["city_lights"] = enabled
            (folder / CONFIG).write_text(json.dumps(config), encoding="utf-8")
            for version, jar in (("27", args.baseline_jar), ("28", args.jar)):
                subprocess.run([JAVA, "-ea", "-Xverify:all", "-Djava.awt.headless=true",
                                "-Dfile.encoding=UTF-8", "-cp", cp(jar), PACKAGE + "LightProbe",
                                version, str(enabled), args.output.resolve()], cwd=folder,
                               check=True, timeout=90)
            old, new = folder / "27.csv", folder / "28.csv"
            if enabled:
                if (folder / "27-other.csv").read_bytes() != (folder / "28-other.csv").read_bytes():
                    raise AssertionError("Non-Earth draw stream differs from s27")
                compare(report(old), report(new))
            elif not old.stat().st_size or old.read_bytes() != new.read_bytes():
                raise AssertionError("Disabled s28 draw stream differs from s27")
        if not args.output.read_bytes().startswith(b"\x89PNG\r\n\x1a\n"):
            raise AssertionError("Missing PNG")


if __name__ == "__main__":
    main()
