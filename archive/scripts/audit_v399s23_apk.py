#!/usr/bin/env python3
"""Read-only local APK inventory. No extraction, signing, SDK or runtime checks.

python -B scripts/audit_v399s23_apk.py --apk game.apk --output /tmp/report.json
Exit 0 for checked baseline, 1 for errors or differences needing review, 2 for CLI errors.
"""
import argparse
from collections import Counter
from hashlib import sha1, sha256
import json
from pathlib import Path
import re
import struct
from zipfile import BadZipFile, ZipFile
import zlib

from package_v399s18 import ASSETS, ROOT

EARTH = "assets/map/Earth/"
PROVINCES = EARTH + "data/provinces/"
INDEX = EARTH + "scenarios/Age_of_Civilizations"
SCENARIO_DIR = EARTH + "scenarios/kaissreich/"
SCENARIO = SCENARIO_DIR + "kaissreich"
# Present in the 1.0.1 package. Other editions may supply their own scenario data.
SCENARIO_FILES = {
    SCENARIO + "_PD", SCENARIO + "_W", SCENARIO_DIR + "events/kaissreich_E",
    SCENARIO + "_RAIL.json", SCENARIO + "_BOOKMARK.json",
}
INFO, OWNER = SCENARIO + "_INFO.json", SCENARIO + "_OWNER_RECOVERY.json"
CONFIGS = {n for n in ASSETS if re.search(r"/v399s1[678]_.+\.json$", n)}
METADATA = CONFIGS | {INDEX, INFO, OWNER}
REQUIRED = {
    "AndroidManifest.xml", "resources.arsc", "classes.dex", "classes2.dex",
    EARTH + "config.json", EARTH + "data/Earth_6596.dat", EARTH + "data/Earth_6596.idx",
    SCENARIO, INDEX, INFO, OWNER, "assets/game/languages/Bundle.properties",
    "assets/frontline/kr_resources.json", EARTH + "data/resource-pairs.tsv",
    # AssetAlias400s6l resolves XH, XXXH and XXXXH buttons/menu.png to H.
    "assets/UI/H/buttons/menu.png", "assets/UI/XXH/buttons/menu.png", *ASSETS,
}
LIBS = {"libgdx.so", "libgdx-freetype.so", "libgdx-miniaudio.so"}
ELF = {"arm64-v8a": (2, 183), "armeabi-v7a": (1, 40), "x86": (1, 3), "x86_64": (2, 62)}
CLASSES = ("AndroidLauncher", "Game", "CFG", "SaveManager", "Menu_Games", "StartupScenario399s10",
           "AssetAlias400s6l", "MapSupplyOpt399s14", "MapStyle399s17", "Spectator399s21")
# Recorded classes2.dex digest from the 1.0.1 APK manifest. A difference needs review.
SECONDARY = "1400d62d343fbba5d0f5e9aeebb8a62a6ed128b270a1324fc95bf48a624ab004"
ARCHIVE_ERRORS = (BadZipFile, OSError, RuntimeError, ValueError, EOFError, zlib.error, struct.error)


def digest(stream):
    h = sha256()
    while block := stream.read(1 << 20):
        h.update(block)
    return h.hexdigest()


def dex_references():
    refs = {"classes.dex": {}, "classes2.dex": {"1.0.1": SECONDARY}}
    for release in ("v399s22", "v399s23"):
        path = ROOT / "release" / release / "classes.dex"
        if path.is_file():
            with path.open("rb") as source:
                refs["classes.dex"][release] = digest(source)
    return refs


def definitions(data):
    """Resolve class_defs via type and string IDs. Unused strings are not definitions."""
    sn, so, tn, to = struct.unpack_from("<4I", data, 56)
    cn, co = struct.unpack_from("<2I", data, 96)
    for count, offset, width in ((sn, so, 4), (tn, to, 4), (cn, co, 32)):
        if not count or offset < 112 or offset + width * count > len(data):
            raise ValueError
    names = set()
    for i in range(cn):
        t = struct.unpack_from("<I", data, co + i * 32)[0]
        if t >= tn:
            raise ValueError
        s = struct.unpack_from("<I", data, to + 4 * t)[0]
        if s >= sn:
            raise ValueError
        pos = struct.unpack_from("<I", data, so + 4 * s)[0]
        for _ in range(5):  # skip ULEB128 length
            pos += 1
            if data[pos - 1] < 128:
                break
        else:
            raise ValueError
        name = bytes(data[pos:data.index(0, pos, pos + 4096)])
        if not name.startswith(b"L") or not name.endswith(b";") or name in names:
            raise ValueError
        names.add(name)
    return names


def check_dex(name, data, references, seen, report):
    h = sha256(data).hexdigest()
    matches = [key for key, expected in references.items() if h == expected]
    result = report["dex"][name] = {"sha256": h, "bytes": len(data), "matches": matches}
    if not matches:
        report["review"].append("Unrecognized " + name)
    checks = result["checks"] = {
        "header": len(data) >= 112 and re.fullmatch(rb"dex\n0(35|37|38|39|40)\0", data[:8]) is not None
                  and struct.unpack_from("<II", data, 36) == (112, 0x12345678),
        "file_size": data[32:36] == struct.pack("<I", len(data)),
        "sha1": data[12:32] == sha1(memoryview(data)[32:]).digest(),
        "adler32": data[8:12] == struct.pack("<I", zlib.adler32(memoryview(data)[12:])),
    }
    if not all(checks.values()):
        report["errors"].append("Invalid DEX header or checksum: " + name)
        return
    try:
        classes = definitions(data)
    except (ValueError, IndexError, struct.error):
        report["errors"].append("Invalid class definitions: " + name)
        return
    result["class_count"] = len(classes)
    if seen & classes:
        report["errors"].append("Overlapping DEX classes")
    seen.update(classes)
    if name == "classes.dex":
        result["missing_classes"] = [
            c for c in CLASSES if f"Lage/of/civilizations2/jakowski/lukasz/{c};".encode() not in classes
        ]
        if result["missing_classes"]:
            report["errors"].append("Missing core game classes")


def check_assets(files, cached, report):
    errors = report["errors"]
    report["missing_or_empty"] = sorted(REQUIRED - files)
    report["resources"] = {prefix: sum(n.startswith(prefix) for n in files)
                           for prefix in ("res/", "assets/", "assets/UI/", "assets/game/", EARTH)}
    if report["missing_or_empty"] or not report["resources"]["res/"]:
        errors.append("Missing or empty resources")
    ids = {n[len(PROVINCES):] for n in files if n.startswith(PROVINCES)}
    gaps = [i for i in range(6596) if str(i) not in ids]
    report["provinces"] = {"count": len(ids), "missing_count": len(gaps), "first_missing": gaps[:20]}
    if gaps or len(ids) != 6596:
        errors.append("Expected Earth provinces 0..6595")

    indexed = b"kaissreich" in re.split(rb"[;\s]+", cached.get(INDEX, b"").removeprefix(b"\xef\xbb\xbf"))
    missing = sorted(SCENARIO_FILES - files)
    report["scenario"] = {"indexed": indexed, "missing_or_empty": missing}
    if missing:
        report["review"].append("Missing or empty 1.0.1 scenario files")
    if not indexed:
        errors.append("kaissreich missing from index")
    report["ui_enabled"] = {}
    for name in sorted(CONFIGS | {INFO, OWNER}):
        try:
            obj = json.loads(cached[name].decode("utf-8-sig"))
            if name == INFO:
                info = obj["Data_Scenario_Info"][0]
                date = [info[k] for k in ("Year", "Month", "Day")]
                if not all(type(x) is int for x in date):
                    raise ValueError
                report["scenario"]["date"] = date
                if date != [1936, 1, 1]:
                    report["review"].append("Opening date differs")
            elif name == OWNER:
                layout = obj["targetLayout"]
                if not re.fullmatch(r"Earth:\d+:shape-[0-9a-f]{1,32}", layout):
                    raise ValueError
                report["scenario"]["targetLayout"] = layout
                if layout != "Earth:6596:shape-afe27708bf02fd6":
                    report["review"].append("Earth layout differs")
            else:
                if type(obj["enabled"]) is not bool:
                    raise ValueError
                report["ui_enabled"][name] = obj["enabled"]
        except (ValueError, TypeError, IndexError, KeyError, RecursionError):
            errors.append("Missing or invalid configuration: " + name)


def inspect_archive(archive, report):
    infos = archive.infolist()
    counts = Counter(i.filename for i in infos)
    stats = report["zip"] = {
        "entries": len(infos), "crc_checked": 0, "read_or_crc_errors": 0,
        "duplicate_names": sum(v > 1 for v in counts.values()),
        "case_collision_groups": sum(v > 1 for v in Counter(n.casefold() for n in counts).values()),
    }
    if stats["duplicate_names"]:
        report["errors"].append("Duplicate ZIP names")
    refs = dex_references()
    files, cached, seen = set(), {}, set()
    native = report["native"] = {}
    for info in infos:
        name = info.filename
        dex = re.fullmatch(r"classes[0-9]*\.dex", name)
        lib = re.fullmatch(r"lib/([^/]+)/([^/]+\.so)", name)
        if name.endswith(".dex") and "/" not in name and not dex:
            report["review"].append("Unexpected root DEX")
        limit = 20 if lib else 0
        if dex:
            limit = 64 << 20
        elif name in METADATA:
            limit = 1 << 20
        data = bytearray()
        size = 0
        nonblank = False
        try:
            # ZipInfo addresses each duplicate individually. ZipExtFile checks CRC at EOF.
            with archive.open(info) as stream:
                while block := stream.read(128 << 10):
                    if not nonblank:
                        content = block if size else block.removeprefix(b"\xef\xbb\xbf")
                        nonblank = bool(content.strip())
                    size += len(block)
                    if len(data) < limit:
                        data.extend(block[:limit - len(data)])
            if size != info.file_size:
                raise BadZipFile
        except ARCHIVE_ERRORS:
            stats["read_or_crc_errors"] += 1
            continue
        stats["crc_checked"] += 1
        if nonblank and not info.is_dir():
            files.add(name)
        elif not info.is_dir() and name.startswith(("res/", "assets/UI/", EARTH)):
            stats["blank_resource_entries"] = stats.get("blank_resource_entries", 0) + 1
        if lib:
            abi, filename = lib.groups()
            if abi not in ELF:
                report["review"].append("Unexpected native ABI")
                continue
            libs = native.setdefault(abi, [])
            if (len(data) != 20 or data[:4] != b"\x7fELF" or data[5] != 1 or
                    (data[4], int.from_bytes(data[18:20], "little")) != ELF[abi]):
                report["errors"].append("Invalid ELF header for " + abi)
            elif filename in LIBS:
                libs.append(filename)
        elif limit and size > limit:
            report["errors"].append("Oversize DEX or configuration")
        elif dex:
            check_dex(name, data, refs.get(name, {}), seen, report)
        elif limit:
            cached[name] = data
    if stats.get("blank_resource_entries"):
        report["review"].append("Empty entries in res, UI or Earth")
    if stats["read_or_crc_errors"]:
        report["errors"].append("ZIP read or CRC failures")
    if not native or any(set(libs) != LIBS for libs in native.values()):
        report["errors"].append("Missing native libraries")
    check_assets(files, cached, report)


def audit(apk):
    report = {"errors": [], "review": [], "dex": {}}
    try:
        with apk.open("rb") as source:
            report["sha256"] = digest(source)
            report["bytes"] = source.tell()
            with ZipFile(source) as archive:
                inspect_archive(archive, report)
    except ARCHIVE_ERRORS:
        report["errors"].append("Unreadable APK, ZIP directory or reference")
    report["status"] = "error" if report["errors"] else "review" if report["review"] else "baseline"
    return report


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args(argv)
    output = args.output.resolve()
    if output.suffix.lower() != ".json" or ROOT in output.parents or output == args.apk.resolve():
        parser.error("Choose a new .json file outside the repository")
    report = audit(args.apk)
    try:
        with args.output.open("x", encoding="utf-8") as stream:
            json.dump(report, stream, indent=2, sort_keys=True)
            stream.write("\n")
    except OSError:
        parser.error("Cannot create output file. Choose a new .json file in a writable directory")
    print(report["status"])
    return int(report["status"] != "baseline")


if __name__ == "__main__":
    raise SystemExit(main())
