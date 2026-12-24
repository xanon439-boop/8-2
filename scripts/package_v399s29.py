#!/usr/bin/env python3
"""Package or verify the deterministic v399s29 complete phone patch and standalone 1936 scenario."""
import argparse
from hashlib import sha256
from io import BytesIO
from pathlib import Path
import struct
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZipFile
import zlib

from v399s28_scenario import SCENARIO, contents, zip_bytes
from build_v399s29 import ADDED, CALLS, P, TARGETS, base
from package_v399s28 import GameplayDex as PreviousDex, DEX, MANIFEST

PATCH = "AoC2_v399s29_PATCH.zip"
ASSETS = ("assets/frontline/research.json",
          "assets/map/Earth/scenarios/kaissreich/kaissreich_RESEARCH.json")
ENTRIES = (DEX, *ASSETS, SCENARIO)


class GameplayDex(PreviousDex):
    version = "v399s29"

    @property
    def required_classes(self):
        required = super().required_classes
        required.update(ADDED)
        required.update(TARGETS)
        required.update(owner for owner, _, _ in set(CALLS).union(*CALLS.values()))
        for index in range(self.tids):
            name = self.type(index).lstrip("[")
            if name.startswith(P) and "399s29" in name:
                required.add(name[len(P):-1])
        return required

    def _load_classes(self):
        super()._load_classes()
        for caller, expected in CALLS.items():
            for target, count in expected.items():
                self.check_static_calls(caller, target, count)


def checked_path(root, name):
    path = root / name
    if path.resolve() != path:
        raise ValueError(f"Refusing linked path: {path}")
    if path.exists() and not path.is_file():
        raise ValueError(f"Expected a file: {path}")
    return path


def expand(files):
    shared, research = ASSETS
    scenario = contents(files[SCENARIO])
    if scenario[research] != files[research]:
        raise ValueError("Scenario research differs from the shipped research source")
    return {DEX: files[DEX], shared: files[shared], **scenario}


def archive_bytes(files):
    return zip_bytes(expand(files))


def manifest(files, archive, patch_name=PATCH):
    blobs = {**files, patch_name: archive}
    return "".join(f"{sha256(blobs[name]).hexdigest()}  {name}\n"
                   for name in (*ENTRIES, patch_name)).encode("ascii")


def verify(directory, files, expected, patch_name=PATCH):
    for name in ENTRIES:
        if checked_path(directory, name).read_bytes() != files[name]:
            raise ValueError(f"File mismatch: {name}")
    raw = checked_path(directory, patch_name).read_bytes()
    expanded = expand(files)
    with ZipFile(BytesIO(raw)) as archive:
        if archive.namelist() != list(expanded):
            raise ValueError("Unexpected ZIP entries or order")
        for info in archive.infolist():
            data = expanded[info.filename]
            if info.file_size != len(data) or archive.read(info) != data:
                raise ValueError(f"ZIP content mismatch: {info.filename}")
    if raw != expected:
        raise ValueError("Noncanonical ZIP bytes")
    if checked_path(directory, MANIFEST).read_bytes() != manifest(files, raw, patch_name):
        raise ValueError(f"{MANIFEST} mismatch")


def main(*, dex_type=GameplayDex, patch_name=PATCH, description=__doc__):
    parser = argparse.ArgumentParser(description=description)
    parser.add_argument("--output", type=Path, default=base.ROOT / "release" / dex_type.version,
                        help="Release directory containing classes.dex")
    parser.add_argument("--verify", action="store_true", help="Check existing files without writing")
    args = parser.parse_args()
    try:
        output = args.output.resolve()
        release = (base.ROOT / "release").resolve()
        if output.is_relative_to(release) and output != release / dex_type.version:
            parser.error("Refusing a different release directory")
        if args.output.is_symlink() or output == base.ROOT:
            parser.error("Refusing a linked output or the source directory")
        targets = {name: checked_path(output, name) for name in (*ENTRIES, patch_name, MANIFEST)}
        files = {DEX: bytes(dex_type(targets[DEX]).b)}
        for name in ASSETS:
            files[name] = checked_path(base.ROOT, name).read_bytes()
        files[SCENARIO] = checked_path(release / "v399s28", SCENARIO).read_bytes()
        archive = archive_bytes(files)
        if not args.verify:
            with TemporaryDirectory(dir=output) as temp:
                stage = Path(temp)
                for name, data in files.items():
                    (stage / name).parent.mkdir(parents=True, exist_ok=True)
                    (stage / name).write_bytes(data)
                (stage / patch_name).write_bytes(archive)
                (stage / MANIFEST).write_bytes(manifest(files, archive, patch_name))
                verify(stage, files, archive, patch_name)
                for name in (*ASSETS, SCENARIO, patch_name, MANIFEST):
                    targets[name].parent.mkdir(parents=True, exist_ok=True)
                    (stage / name).replace(targets[name])
        verify(output, files, archive, patch_name)
    except (OSError, ValueError, IndexError, struct.error, BadZipFile, zlib.error, RuntimeError) as error:
        parser.error(str(error))
    print(f"Verified {output / patch_name} (classes.dex, shared research, full 1936 scenario)")


if __name__ == "__main__":
    main()
