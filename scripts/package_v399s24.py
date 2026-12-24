#!/usr/bin/env python3
"""Package or verify the deterministic v399s24 single-DEX patch."""
import argparse
from hashlib import sha256
from io import BytesIO
from pathlib import Path
import struct
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZIP_DEFLATED, ZipFile, ZipInfo
import zlib

from audit_v399s19 import invoke_regs
from build_v399s24 import ADDED, CITIES, ENTRY_POINTS, MANPOWER, P, REPLACED, SAVE, WIDTH, base
from package_v399s18 import MANIFEST
from package_v399s23 import GameplayDex as PreviousDex
from dex import Dex

PATCH = "AoC2_v399s24_DEX.zip"
DEX = "classes.dex"
WAVE = REPLACED + "$Wave"
RESOURCES = f"({P}DivisionModel$State;{P}DivisionModel$Resources;)V"
# The three AI calls are compiled Java. The remaining callers are pinned smali.
# For each caller, name the target and count actual calls in its code_item.
CALLS = {
    ("ManpowerSupport", "mobilized0", f"({P}Civilization;)I"): (MANPOWER, "core", f"({P}Civilization;)J", 1),
    ("MaintenanceSteps", "replenish", RESOURCES): (MANPOWER, "replenish", RESOURCES, 1),
    ("ArmyAutomation", "lambda$0", "(I)V"): (MANPOWER, "turn", "(I)V", 1),
    ("ArmyAutomation", "orderCountry", "(II)V"): (MANPOWER, "turn", "(I)V", 1),
    ("Vol343", "call", "(III)I"): (MANPOWER, "refit0", "(I)I", 1),
    ("CombatWidth", "potentialWidth", "(III)I"): (WIDTH, "potentialWidth", "(III)I", 1),
    ("Turn_NewTurn", "doAction", "()V"): (CITIES, "update", f"({P}Game_NextTurnUpdate;)V", 1),
    ("Game_NextTurnUpdate", "updateCities", "(I)V"): (CITIES, "value", f"({P}Game;I)I", 3),
    ("TurnWork370", "selectCities", f"({P}Game;Ljava/util/List;I)V"): (CITIES, "value", f"({P}Game;I)I", 1),
    ("Game", "updateValueSort", "()V"): (CITIES, "value", f"({P}Game;I)I", 1),
    ("SaveManager", "saveBody399s", "()V"): (SAVE, "serialize", "(Ljava/lang/Object;)[B", 17),
    ("PBSaveData", "save", "()V"): (SAVE, "serialize", "(Ljava/lang/Object;)[B", 1),
    (REPLACED, "evaluate", f"(IILjava/util/Set;{P}DivisionRuntime$World;DD){P}{WAVE};"):
        (WIDTH, "<init>", "(IIID)V", 1),
    (WAVE, "<init>", f"(IID{P}{WIDTH};)V"):
        (WIDTH, "copyQueued", "()Ljava/util/List;", 1),
    (WAVE, "include", f"({P}DivisionRuntime$World;{P}{REPLACED}$Origin;I{P}{WIDTH};I)V"):
        (WIDTH, "width", "(II)I", 1),
}
RELATIONS = ("Game_Action", "updateRelations", "()V")
OCCUPATION = ("Turn_NewTurn", "checkOccupiedProvincesIfAreAtWar", "()V")
PERIODIC_CALLS = {
    RELATIONS: {
        ("Game", "getCivRelation_OfCivB", "(II)F"): 2,
        ("Game", "getCivsAtWar", "(II)Z"): 2,
        ("Game", "setCivRelation_OfCivB", "(IIF)V"): 4,
    },
    OCCUPATION: {
        ("Game", "getProvince", f"(I){P}Province;"): 22,
        ("Province", "getSeaProvince", "()Z"): 1,
        ("Province", "getWasteland", "()I"): 1,
        ("Province", "isOccupied", "()Z"): 1,
        ("Game", "getCivsAtWar", "(II)Z"): 1,
    },
}


class GameplayDex(PreviousDex):
    version = "v399s24"

    @property
    def required_classes(self):
        required = super().required_classes
        required.update(ADDED)
        required.update(owner for owner, _, _ in CALLS)
        required.update(owner for owner, _, _ in PERIODIC_CALLS)
        required.add("ArmyStrategy")
        for index in range(self.tids):
            descriptor = self.type(index).lstrip("[")
            if descriptor.startswith(P) and "399s24" in descriptor:
                required.add(descriptor[len(P):-1])
        return required

    def _load_classes(self):
        super()._load_classes()
        for owner, name, proto in ENTRY_POINTS:
            if not self.has_static_method(P + owner + ";", name, proto):
                raise ValueError(f"Missing accessible static {owner}.{name}{proto}")
        Dex._load_classes(self)
        self.check_calls()
        self.check_periodic_calls()
        self.check_coverage()

    def check_calls(self):
        for caller, (owner, name, proto, expected) in CALLS.items():
            target = (P + owner + ";", name, proto)
            if not self.methods.get(target):
                raise ValueError(f"Missing implementation for {target}")
            if name == "<init>":
                opcodes = (0x70, 0x76)
            elif name in ("width", "copyQueued"):
                opcodes = (0x6e, 0x74)
            else:
                opcodes = (0x71, 0x77)
            actual = sum(self.method(struct.unpack_from("<H", self.b, at + 2)[0]) == target
                         for at, op in self.instructions(caller) if op in opcodes)
            if actual != expected:
                raise ValueError(f"{caller}: expected {expected} calls to {target}, found {actual}")

    def check_periodic_calls(self):
        # These two native loops reuse values without calling a new helper.
        for caller, expected in PERIODIC_CALLS.items():
            calls = {}
            for at, op in self.instructions(caller):
                if op in (0x6e, 0x74):
                    method = self.method(struct.unpack_from("<H", self.b, at + 2)[0])
                    calls.setdefault(method, []).append(tuple(invoke_regs(self.b, at)))
            for (owner, name, proto), count in expected.items():
                target = (P + owner + ";", name, proto)
                sites = calls.get(target, [])
                if not self.methods.get(target) or len(sites) != count:
                    raise ValueError(f"{caller}: expected {count} calls to {target}, found {len(sites)}")
                if name == "getCivRelation_OfCivB" and sites != [(5, 2, 4), (5, 4, 2)]:
                    raise ValueError("Expected both directions in updateRelations")
                if owner == "Province" and sites != [(2,)]:
                    raise ValueError(f"Expected shared province receiver for {name}")

    def check_coverage(self):
        # The sparse army snapshot has no new helper. Verify the branch that
        # skips Map.put for nonpositive values but still reaches holding().
        plan = P + "ArmyStrategy$Plan;"
        caller = ("ArmyStrategy", "coverage", f"(I{plan})V")
        holding = (P + "ArmyStrategy;", "holding", f"(II{plan})I")
        insns = dict(self.instructions(caller))
        for at, op in insns.items():
            if op == 0x3d and self.b[at + 1] == 4:  # if-lez v4
                target = at + 2 * struct.unpack_from("<h", self.b, at + 2)[0]
                if (target > at and insns.get(target) == 0x71
                        and self.method(struct.unpack_from("<H", self.b, target + 2)[0]) == holding):
                    return
        raise ValueError("Missing sparse ArmyStrategy.coverage branch")

    def instructions(self, caller):
        owner, name, proto = caller
        code = self.methods.get((P + owner + ";", name, proto))
        if not code:
            raise ValueError(f"Missing caller {caller}")
        start, insns = self.insns(code)
        for pc, op, _ in insns:
            yield start + 2 * pc, op


def archive_bytes(data):
    buf = BytesIO()
    with ZipFile(buf, "w") as archive:
        info = ZipInfo(DEX)
        info.create_system = 3
        info.external_attr = 0o100644 << 16
        archive.writestr(info, data, compress_type=ZIP_DEFLATED, compresslevel=9)
    return buf.getvalue()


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
