#!/usr/bin/env python3
"""Package or verify the deterministic v399s25 single-DEX patch."""
import argparse
from hashlib import sha256
from io import BytesIO
from pathlib import Path
import struct
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZipFile
import zlib

from audit_v399s19 import argument_widths, header, invoke_regs
from build_v399s25 import ADDED, CALLS, P, base
from package_v399s24 import DEX, MANIFEST, GameplayDex as PreviousDex, archive_bytes
from dex import uleb

PATCH = "AoC2_v399s25_DEX.zip"


class GameplayDex(PreviousDex):
    version = "v399s25"

    @property
    def required_classes(self):
        required = super().required_classes
        required.update(ADDED)
        required.update(owner for owner, _, _ in set(CALLS).union(*CALLS.values()))
        for index in range(self.tids):
            descriptor = self.type(index).lstrip("[")
            if descriptor.startswith(P) and "399s25" in descriptor:
                required.add(descriptor[len(P):-1])
        return required

    def _load_classes(self):
        header(self.b)
        super()._load_classes()
        for caller, expected in CALLS.items():
            for target, count in expected.items():
                self.check_static_calls(caller, target, count)

    def direct_flags_offset(self, method):
        """Locate access_flags for the exact encoded direct method and code item."""
        pos = self.definitions[method[0]]
        static_fields, pos = uleb(self.b, pos)
        instance_fields, pos = uleb(self.b, pos)
        direct_methods, pos = uleb(self.b, pos)
        _, pos = uleb(self.b, pos)  # virtual_methods_size
        for _ in range(2 * (static_fields + instance_fields)):
            _, pos = uleb(self.b, pos)
        index = 0
        for _ in range(direct_methods):
            delta, flags_at = uleb(self.b, pos)
            _, pos = uleb(self.b, flags_at)
            code, pos = uleb(self.b, pos)
            index += delta
            if self.method(index) == method and code == self.methods.get(method):
                return flags_at
        raise ValueError(f"Missing direct implementation for {method}")

    def check_static_calls(self, caller, target, expected):
        owner, name, proto = target
        method = (P + owner + ";", name, proto)
        code = self.methods.get(method)
        widths = argument_widths(proto)
        # Internal AI helpers are private static. External hooks must also be
        # accessible from the original caller in the same package.
        if caller[0] == owner:
            flags, _ = uleb(self.b, self.direct_flags_offset(method))
            valid_static = flags & 0x508 == 0x008  # static, neither native nor abstract
        else:
            valid_static = self.has_static_method(*method)
        if not valid_static or not code or self.code(code)["ins"] != sum(widths) or not self.code(code)["n"]:
            raise ValueError(f"Missing static implementation for {method}")

        caller_code = self.methods.get((P + caller[0] + ";", *caller[1:]))
        if not caller_code:
            raise ValueError(f"Missing caller {caller}")
        frame = self.code(caller_code)
        actual = 0
        for at, op in self.instructions(caller):
            if op not in (0x71, 0x77) or self.method(struct.unpack_from("<H", self.b, at + 2)[0]) != method:
                continue
            regs = invoke_regs(self.b, at)
            if (len(regs) != sum(widths) or len(regs) > frame["outs"]
                    or any(reg >= frame["regs"] for reg in regs)):
                raise ValueError(f"Bad invoke registers for {method}")
            word = 0
            for width in widths:
                if width == 2 and regs[word + 1] != regs[word] + 1:
                    raise ValueError(f"Invalid wide argument for {method}")
                word += width
            actual += 1
        if actual != expected:
            raise ValueError(f"{caller}: expected {expected} calls to {target}, found {actual}")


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
