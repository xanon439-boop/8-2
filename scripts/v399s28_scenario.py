"""Reduce the user's 1936 archive to the playable starting state and industrial catalog."""
from hashlib import sha256
from io import BytesIO
import json
from pathlib import Path
import re
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
SOURCE_SHA = "77093d1a8d8932c6e5540913093a6a7892c0e10c7faacd67838339d885b56c3f"
TAG = "kaissreich"
DEST = "assets/map/Earth/scenarios/"
BACKUP = TAG + "_OWNER_RECOVERY.json"
SCIENCE = TAG + "_RESEARCH.json"
EMPTY = "events/" + TAG + "_E"
INFO, RULES, COMPAT = (TAG + key + ".json" for key in ("_INFO", "_RULES", "_COMPAT"))
KEEP = {TAG + suffix for suffix in ("", "_A", "_C", "_D", "_HRE", "_PD", "_W", "_Zetvl",
                                    "_BOOKMARK.json", "_COMMANDERS.json", "_ECONOMY.json",
                                    "_NAVY.json", "_RAIL.json")}
KEEP.update({EMPTY, "preview.png", BACKUP, SCIENCE, INFO, RULES, COMPAT})
SECTIONS = {
    RULES: ("calendarOrigin", "catalogs", "ideologySuffixes", "canonicalTags", "countryAliases",
            "regions", "stateRights"),
    COMPAT: ("planningEnd", "retiredResearch", "legacyResearchFingerprints"),
}


def encoded(doc):
    return (json.dumps(doc, ensure_ascii=False, indent=2) + "\n").encode("utf-8")


def zip_bytes(entries):
    buffer = BytesIO()
    with ZipFile(buffer, "w") as z:
        for path, raw in entries.items():
            info = ZipInfo(path)
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            z.writestr(info, raw, compress_type=ZIP_DEFLATED, compresslevel=9)
    return buffer.getvalue()


def clean(raw):
    if sha256(raw).hexdigest() != SOURCE_SHA:
        raise ValueError("Expected the original 1936 kaissreich.zip")
    with ZipFile(BytesIO(raw)) as z:
        if z.testzip() is not None:
            raise ValueError("Corrupt original")
        data = {k: z.read(TAG + "/" + k) for k in sorted(KEEP)}
    # The native file contains zero events. Its presence replaces any previously
    # loaded native list during an import. Keep its original serialization.
    data[INFO], n = re.subn(rb'("iEventSize"\s*:\s*)76\b', rb'\g<1>0', data[INFO])
    if n != 1:
        raise ValueError("Unexpected event count")
    for path, keys in SECTIONS.items():
        doc = json.loads(data[path])
        data[path] = encoded({key: doc[key] for key in keys})
    data[SCIENCE] = (ROOT / DEST / TAG / SCIENCE).read_bytes()
    owner = json.loads(data[BACKUP])
    owner["donorSha256"] = {k: sha256(v).hexdigest() for k, v in data.items() if k != BACKUP}
    data[BACKUP] = encoded(owner)
    return zip_bytes({TAG + "/" + k: v for k, v in data.items()})


SCENARIO = "kaissreich.zip"
CLEAN_SHA = "d8229c261d82f7bb960c91a37b465b0908b05d42865dd63b3059222379aae161"


def contents(raw):
    if sha256(raw).hexdigest() != CLEAN_SHA:
        raise ValueError("Wrong 1936 scenario checksum")
    with ZipFile(BytesIO(raw)) as z:
        if z.namelist() != [TAG + "/" + name for name in sorted(KEEP)]:
            raise ValueError("Unexpected scenario file list")
        data = {name: z.read(TAG + "/" + name) for name in sorted(KEEP)}
    owner = json.loads(data[BACKUP])
    if owner["donorSha256"] != {k: sha256(v).hexdigest() for k, v in data.items() if k != BACKUP}:
        raise ValueError("Scenario recovery checksum mismatch")
    if json.loads(data[INFO])["Data_Scenario_Info"][0]["iEventSize"] != 0:
        raise ValueError("Nonzero event count")
    for name, keys in SECTIONS.items():
        if list(json.loads(data[name])) != list(keys):
            raise ValueError("Unexpected script in " + name)
    return {DEST + TAG + "/" + name: b for name, b in data.items()}


def main():
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="Original user archive")
    parser.add_argument("--output", type=Path, required=True, help="New clean ZIP path")
    args = parser.parse_args()
    raw = clean(args.source.read_bytes())
    contents(raw)
    with args.output.open("xb") as f:
        f.write(raw)


if __name__ == "__main__":
    main()
