#!/usr/bin/env python3
"""Package or verify the deterministic v399s26 single-DEX patch."""
import argparse
from hashlib import sha256
from io import BytesIO
from pathlib import Path
import struct
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZipFile
import zlib

from build_v399s26 import ADDED, P, base, declarations, modules
from package_v399s25 import DEX, MANIFEST, GameplayDex as PreviousDex, archive_bytes
from dex import uleb

PATCH = "AoC2_v399s26_DEX.zip"


class GameplayDex(PreviousDex):
    version = "v399s26"

    @property
    def required_classes(self):
        required = super().required_classes
        required.update(ADDED)
        required.update(self.targets)
        required.update(owner for owner, _, _ in set(self.calls).union(*self.calls.values()))
        for index in range(self.tids):
            descriptor = self.type(index).lstrip("[")
            if descriptor.startswith(P) and "399s26" in descriptor:
                required.add(descriptor[len(P):-1])
        return required

    def _load_classes(self):
        self.targets, self.calls = declarations(modules())
        super()._load_classes()
        for caller, expected in self.calls.items():
            for target, count in expected.items():
                method = (P + target[0] + ";", *target[1:])
                flags, _ = uleb(self.b, self.direct_flags_offset(method))
                if flags & 0x500:  # Native and abstract methods cannot implement a hook.
                    raise ValueError(f"Missing static implementation for {method}")
                self.check_static_calls(caller, target, count)


def manifest(data, archive):
    return (f"{sha256(data).hexdigest()}  {DEX}\n"
            f"{sha256(archive).hexdigest()}  {PATCH}\n").encode("ascii")


def verify(directory, data, expected):
    raw = (directory / PATCH).read_bytes()
    with ZipFile(BytesIO(raw)) as archive:
        if archive.namelist() != [DEX]:
            raise ValueError("Expected only classes.dex at the ZIP root")
        info = archive.getinfo(DEX)
        if info.file_size != len(data) or archive.read(info) != data:
            raise ValueError("ZIP content mismatch")
    if raw != expected:
        raise ValueError("Noncanonical ZIP bytes")
    if (directory / MANIFEST).read_bytes() != manifest(data, raw):
        raise ValueError(f"{MANIFEST} mismatch")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=base.ROOT / "release" / GameplayDex.version,
                        help="Release directory containing classes.dex")
    parser.add_argument("--verify", action="store_true", help="Check existing files without writing")
    args = parser.parse_args()
    output = args.output.resolve()
    release = (base.ROOT / "release").resolve()
    if output.is_relative_to(release) and output != release / GameplayDex.version:
        parser.error("Refusing a different release directory")
    for name in (DEX, PATCH, MANIFEST):
        if (output / name).resolve() != output / name:
            parser.error(f"Refusing linked path: {output / name}")
    try:
        data = bytes(GameplayDex(output / DEX).b)
        archive = archive_bytes(data)
        if not args.verify:
            with TemporaryDirectory(dir=output) as temp:
                stage = Path(temp)
                (stage / PATCH).write_bytes(archive)
                (stage / MANIFEST).write_bytes(manifest(data, archive))
                verify(stage, data, archive)
                for name in (PATCH, MANIFEST):
                    (stage / name).replace(output / name)
        verify(output, data, archive)
    except (OSError, ValueError, IndexError, struct.error, BadZipFile, zlib.error, RuntimeError) as error:
        parser.error(str(error))
    print(f"Verified {output / PATCH} (classes.dex only)")


if __name__ == "__main__":
    main()
