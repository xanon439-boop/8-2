#!/usr/bin/env python3
"""Package or verify the v399s18 overlay and its 3 MiB parts."""
import argparse
import hashlib
import json
from pathlib import Path
import struct
import sys
from tempfile import TemporaryDirectory
from zipfile import ZipFile
import zlib

from package_kr_file_authority import split_patch, write_zip

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from dex import Dex, uleb

PATCH = "AoC2_v399s18.zip"
MANIFEST = "SHA256SUMS.txt"
PART_SIZE = 3 * 1024 * 1024

# Preserve the v399s15 manifest's asset order, using current source bytes.
ASSETS = (
    "assets/UI/v399s9_panel/hoi4_startup_crest.png",
    "assets/UI/v399s9_panel/hoi4_menu_panel.png",
    "assets/UI/v399s9_panel/hoi4_dispatch_paper.png",
    "assets/UI/v399s9_panel/hoi4_loading_bar.png",
    "assets/UI/v399s16_visual/hoi4_hud_steel_bar.png",
    "assets/UI/v399s16_visual/hoi4_hud_nav_btn.png",
    "assets/UI/v399s16_visual/hoi4_hud_army_card.png",
    "assets/UI/v399s16_visual/hoi4_hud_turn_btn.png",
    "assets/UI/v399s10_startup/startup_config.json",
    "assets/UI/v399s10_startup/loading_quotes.json",
    "assets/UI/v399s10_startup/opening_dispatch.json",
    "assets/UI/v399s11_ai/ai_warfare_config.json",
    "assets/UI/v399s12_combat/combat_night_config.json",
    "assets/UI/v399s13_supply_ai/ai_supply_config.json",
    "assets/UI/v399s14_warfare/warfare_naval_config.json",
    "assets/UI/v399s15_complete/hoi4_complete_config.json",
    "assets/UI/v399s15_complete/ui_theme_config.json",
    "assets/UI/v399s16_visual/visual_overhaul_config.json",
    "assets/UI/v399s17_mapstyle/map_style_config.json",
    "assets/UI/v399s18_visual/counters.json",
    "assets/UI/v399s18_visual/labels.json",
    "assets/UI/v399s18_visual/panel.json",
)


class VisualDex(Dex):
    """Read class definitions and only the direct methods needed for the HUD check."""

    version = "v399s18"
    required_classes = ("CounterStyle399s18", "MapLabels399s18", "Panel399s18", "Visual399s16")

    def _load_classes(self):
        dex = self.b
        if (dex[:8] != b"dex\n035\0"
                or struct.unpack_from("<III", dex, 32) != (len(dex), 112, 0x12345678)
                or dex[12:32] != hashlib.sha1(dex[32:]).digest()
                or struct.unpack_from("<I", dex, 8)[0] != zlib.adler32(dex[12:])):
            raise ValueError("Invalid classes.dex header, signature or checksum")
        # A type or method ID alone can be an unresolved reference.
        prefix = "Lage/of/civilizations2/jakowski/lukasz/"
        required = {prefix + name + ";" for name in self.required_classes}
        self.definitions = {}
        for index in range(self.cds):
            type_id, data = struct.unpack_from("<I20xI", self.b, self.coff + 32 * index)
            name = self.type(type_id)
            if name in required and 0 < data < len(dex):
                self.definitions[name] = data
        missing = required - self.definitions.keys()
        if missing:
            raise ValueError(f"Missing {self.version} class definitions: {sorted(missing)}")
        owner = prefix + "Visual399s16;"
        proto = "(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIILcom/badlogic/gdx/graphics/Color;)Z"
        if not self.has_static_method(owner, "drawArmyCardPlate", proto):
            raise ValueError("Missing accessible static Visual399s16.drawArmyCardPlate" + proto)

    def has_static_method(self, owner, name, proto):
        pos = self.definitions[owner]
        static_fields, pos = uleb(self.b, pos)
        instance_fields, pos = uleb(self.b, pos)
        direct_methods, pos = uleb(self.b, pos)
        _, pos = uleb(self.b, pos)  # virtual_methods_size
        for _ in range(2 * (static_fields + instance_fields)):
            _, pos = uleb(self.b, pos)  # field_idx_diff, access_flags
        index = 0
        for _ in range(direct_methods):
            delta, pos = uleb(self.b, pos)
            flags, pos = uleb(self.b, pos)
            code, pos = uleb(self.b, pos)
            index += delta
            if self.method(index) == (owner, name, proto):
                return 0 < code <= len(self.b) - 16 and flags & 0xA == 0x8  # static, non-private
        return False


def inputs(output, dex_type=VisualDex):
    try:
        dex = bytes(dex_type(output / "classes.dex").b)
    except (struct.error, IndexError) as error:
        raise ValueError("Malformed classes.dex") from error
    members = {"classes.dex": dex}
    for name in ASSETS:
        data = (ROOT / name).read_bytes()
        if name.endswith(".json"):
            json.loads(data.decode("utf-8"))
        elif not data.startswith(b"\x89PNG\r\n\x1a\n"):
            raise ValueError(f"Invalid PNG: {name}")
        members[name] = data
    return members


def manifest(output, members, patch=PATCH):
    package = (output / patch).read_bytes()
    files = {"classes.dex": members["classes.dex"], patch: package}
    for index, start in enumerate(range(0, len(package), PART_SIZE), 1):
        name = f"分卷/{patch}.{index:03d}"
        files[name] = package[start:start + PART_SIZE]
    files.update((name, members[name]) for name in ASSETS)
    return "".join(f"{hashlib.sha256(data).hexdigest()}  {name}\n"
                   for name, data in files.items()).encode("utf-8")


def parts(output, patch=PATCH):
    return sorted((output / "分卷").glob(patch + ".*"))


def verify(output, members, patch=PATCH):
    with ZipFile(output / patch) as archive:
        if archive.namelist() != sorted(members):
            raise ValueError("Unexpected ZIP member list")
        for entry in archive.infolist():
            # Reading the complete entry also validates its CRC.
            data = members[entry.filename]
            if entry.file_size != len(data) or archive.read(entry) != data:
                raise ValueError(f"ZIP content mismatch: {entry.filename}")
    with (output / patch).open("rb") as archive:
        for index, part in enumerate(parts(output, patch), 1):
            chunk = archive.read(PART_SIZE)
            if not chunk or part.name != f"{patch}.{index:03d}" or part.read_bytes() != chunk:
                raise ValueError(f"Unexpected or corrupt part: {part.name}")
        if archive.read(1):
            raise ValueError("Missing ZIP parts")
    if (output / MANIFEST).read_bytes() != manifest(output, members, patch):
        raise ValueError(f"{MANIFEST} mismatch")


def package(output, members, patch=PATCH):
    with TemporaryDirectory(dir=output) as temp:
        stage = Path(temp)
        write_zip(stage / patch, members)
        pieces = split_patch(stage / patch, PART_SIZE)
        (stage / MANIFEST).write_bytes(manifest(stage, members, patch))
        verify(stage, members, patch)
        if any(not (stage / part.relative_to(output)).exists() for part in parts(output, patch)):
            raise ValueError("Extra ZIP parts found, use a clean output directory")
        (output / "分卷").mkdir(exist_ok=True)
        for path in [stage / patch, *pieces, stage / MANIFEST]:
            path.replace(output / path.relative_to(stage))


def main(dex_type=VisualDex, description=__doc__):
    version = dex_type.version
    patch = f"AoC2_{version}.zip"
    parser = argparse.ArgumentParser(description=description)
    parser.add_argument("--output", type=Path, default=ROOT / "release" / version,
                        help="Release directory containing classes.dex")
    parser.add_argument("--verify", action="store_true", help="Verify existing files without writing")
    args = parser.parse_args()
    output = args.output.resolve()
    release = (ROOT / "release").resolve()
    if output.is_relative_to(release) and output != release / version:
        parser.error("Refusing a different release directory")
    for name in ("classes.dex", "分卷", patch, MANIFEST):
        path = output / name
        if path.resolve() != path:
            parser.error(f"Refusing linked path: {path}")
    members = inputs(output, dex_type)
    if not args.verify:
        package(output, members, patch)
    verify(output, members, patch)
    print(f"Verified {output / patch} ({len(members)} entries, {len(parts(output, patch))} parts)")


if __name__ == "__main__":
    main()
