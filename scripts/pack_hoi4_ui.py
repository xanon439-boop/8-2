"""Convert supplied UI artwork arranged by output category at native resolution."""

import argparse
import json
from pathlib import Path

from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
CATEGORIES = ("cmd", "top", "clock", "army", "drawer", "map")


def extract_frame(image: Image.Image, frames: int = 1, index: int = 0, *,
                  trim: bool = False, size=None) -> Image.Image:
    """Return one zero-based frame from a horizontal strip as RGBA."""
    if not isinstance(frames, int) or frames <= 0 or image.width % frames:
        raise ValueError("Frame count must be positive and divide the strip width")
    if not isinstance(index, int) or not 0 <= index < frames:
        raise ValueError("Frame index outside strip")
    width = image.width // frames
    left = index * width
    frame = image.crop((left, 0, left + width, image.height)).convert("RGBA")
    if trim:
        bounds = frame.getchannel("A").getbbox()
        if bounds is not None:
            frame = frame.crop(bounds)
    if size is not None and size != frame.size:
        frame = frame.resize(size, Image.Resampling.LANCZOS)
    return frame


def checked_path(path: Path) -> Path:
    resolved = path.resolve()
    if ROOT == resolved or ROOT in resolved.parents:
        raise ValueError(f"Output inside repository: {path}")
    if path != resolved:
        raise ValueError(f"Redirected output path: {path}")
    if resolved.is_file() and resolved.stat().st_nlink > 1:
        raise ValueError(f"Hard-linked output: {path}")
    return resolved


def pack(source: Path, out: Path) -> None:
    source = source.resolve(strict=True)
    out = checked_path(out.resolve())
    if not source.is_dir():
        raise ValueError(f"Expected a source directory: {source}")
    manifest = {}
    jobs = []
    for category in CATEGORIES:
        for path in sorted((source / category).glob("*")):
            if path.is_file() and path.suffix.lower() == ".dds":
                name = f"{category}/{path.stem}.png"
                jobs.append((path, name, checked_path(out / name)))
    if not jobs:
        raise ValueError("No supplied DDS artwork in " + ", ".join(CATEGORIES))
    if len({target for _, _, target in jobs}) != len(jobs):
        raise ValueError("Duplicate PNG destinations")
    record = checked_path(out / "manifest.json")
    for path, name, target in jobs:
        with Image.open(path, formats=["DDS"]) as image:
            count = 1
            if (name.startswith("map/mapmode_buttons_")
                    and image.width % image.height == 0):
                count = image.width // image.height
            frame = extract_frame(image, count)
        alpha = frame.getchannel("A")
        pixels = frame.width * frame.height
        coverage = (pixels - alpha.histogram()[0]) / pixels
        target.parent.mkdir(parents=True, exist_ok=True)
        frame.save(target, format="PNG")
        manifest[name] = {
            "source": path.relative_to(source).as_posix(),
            "width": frame.width, "height": frame.height,
            "frame": 0, "frames": count, "nontransparent_ratio": coverage,
        }
        print(f"{name} {frame.width}x{frame.height} alpha>0 {coverage:.2%}")
    record.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
                      encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--hoi4-gfx", type=Path, required=True,
                        help="Prepared DDS folders: " + ", ".join(CATEGORIES))
    parser.add_argument("--out", type=Path, required=True,
                        help="Output directory outside the repository")
    args = parser.parse_args()
    try:
        pack(args.hoi4_gfx, args.out)
    except (OSError, ValueError, NotImplementedError) as error:
        parser.error(str(error))


if __name__ == "__main__":
    main()
