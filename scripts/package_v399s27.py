#!/usr/bin/env python3
"""Package or verify the deterministic v399s27 single-DEX patch."""
import argparse
from hashlib import sha256
from io import BytesIO
from pathlib import Path
import struct
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZipFile
import zlib

from audit_v399s19 import argument_widths, invoke_regs
from build_v399s27 import (INSTANCE_CALLS, MARKER, MENU, NEW_CLASSES, OPEN, P, REMOVED, TAP,
                           base, declarations, final_calls, modules, s26)
from package_v399s25 import DEX, MANIFEST, GameplayDex as PreviousDex, archive_bytes
from dex import uleb

PATCH = "AoC2_v399s27_DEX.zip"


def descriptor(key):
    return (P + key[0] + ";", *key[1:])


class GameplayDex(PreviousDex):
    version = "v399s27"

    @property
    def required_classes(self):
        required = super().required_classes
        required.update(NEW_CLASSES + s26.ADDED)
        required.update(self.targets)
        required.add(MENU[0])
        required.update(owner for owner, _, _ in set(self.calls).union(*self.calls.values(), INSTANCE_CALLS))
        for index in range(self.tids):
            name = self.type(index).lstrip("[")
            if name.startswith(P) and ("399s26" in name or "399s27" in name):
                required.add(name[len(P):-1])
        return required

    def _load_classes(self):
        self.targets = s26.declarations(s26.modules())[0] | declarations(modules())[0]
        self.calls = final_calls()
        super()._load_classes()
        for caller, expected in self.calls.items():
            for target, count in expected.items():
                method = descriptor(target)
                flags, _ = uleb(self.b, self.direct_flags_offset(method))
                if flags & 0x500:
                    raise ValueError(f"Missing static implementation for {method}")
                self.check_static_calls(caller, target, count)
        self.check_viewer()

    def marker_methods(self):
        """Resolve direct and virtual definitions, including their access flags."""
        pos = self.definitions[P + MARKER + ";"]
        fields, pos = uleb(self.b, pos)
        instances, pos = uleb(self.b, pos)
        direct, pos = uleb(self.b, pos)
        virtual, pos = uleb(self.b, pos)
        for _ in range(2 * (fields + instances)):
            _, pos = uleb(self.b, pos)
        for kind, count in (("direct", direct), ("virtual", virtual)):
            index = 0
            for _ in range(count):
                delta, pos = uleb(self.b, pos)
                flags, pos = uleb(self.b, pos)
                code, pos = uleb(self.b, pos)
                index += delta
                if code and not flags & 0x50a:  # non-private instance implementation
                    yield self.method(index), (kind, self.code(code))

    def check_viewer(self):
        if any(owner == descriptor(TAP)[0] and name in REMOVED for owner, name, _ in self.methods):
            raise ValueError("Obsolete spectator method")
        expected = {descriptor(key): kind for key, kind in INSTANCE_CALLS.items()}
        implementations = dict(self.marker_methods())
        frame = self.code(self.methods[descriptor(OPEN)])
        seen = []
        receiver = None
        for caller in (TAP, OPEN):
            for at, op in self.instructions(caller):
                if op not in range(0x6e, 0x73) and op not in range(0x74, 0x79):
                    continue
                method = self.method(struct.unpack_from("<H", self.b, at + 2)[0])
                if (method[:2] == descriptor(MENU)[:2]
                        or method[0] == descriptor(TAP)[0] and method[1] in REMOVED):
                    raise ValueError(f"Obsolete spectator popup in {caller}")
                if caller != OPEN or method not in expected:
                    continue
                kind, target = implementations.get(method, (None, None))
                ops = (0x70, 0x76) if kind == "direct" else (0x6e, 0x74)
                words = 1 + sum(argument_widths(method[2]))
                if kind != expected[method] or op not in ops or target["ins"] != words or not target["n"]:
                    raise ValueError(f"Missing {expected[method]} call or implementation for {method}")
                regs = invoke_regs(self.b, at)
                if (len(regs) != words or words > frame["outs"] or max(regs) >= frame["regs"]
                        or receiver is not None and regs[0] != receiver):
                    raise ValueError(f"Bad marker registers for {method}")
                receiver = regs[0]
                seen.append(method)
        if seen != list(expected):
            raise ValueError("Expected one native marker construction, validation and open in order")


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
