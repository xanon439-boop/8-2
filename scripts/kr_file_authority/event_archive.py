"""Extract the verified DEX event archives into the matching scenario directory."""

import argparse
import gzip
import hashlib
import json
from pathlib import Path
import struct
import sys
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools"))
from dex import Dex
from jser import Reader

BASE_SHA = "4aaeb7d0a7084b5560d257af348d0de20792b44f45fb04662d0a0826fdf80155"
PAYLOADS = {
    "Recovered399f": "11338b3c691a27fe4ecfa7bfdad7eb8172b624b4795d4750a3b10ff4c0f97739",
    "Recovered399g": "5603cbd6ec9e5a438a6de0923c3d85c094c6dbba15c3fa506123776c19bbb427",
}
PACKAGE = "Lage/of/civilizations2/jakowski/lukasz/"
BASE_SCENARIO = ROOT / "release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
HOOKS_FILE = "kaissreich_KR_event_hooks.json"


def require_baseline(path):
    if hashlib.sha256(path.read_bytes()).hexdigest() != BASE_SHA:
        raise ValueError("需要 d9e1ad1 发布的 classes.dex")


def decode(dex, name):
    ((_, method),) = dex.find(PACKAGE + name + ";", "bytes", "()[Ljava/lang/String;")
    offset, instructions = dex.insns(method)
    parts = []
    for pc, opcode, _ in instructions:
        if opcode in (0x1A, 0x1B):
            size = "<H" if opcode == 0x1A else "<I"
            index = struct.unpack_from(size, dex.b, offset + 2 * (pc + 1))[0]
            parts.append(dex.string(index))
    raw = gzip.decompress(bytes.fromhex("".join(parts)))
    if hashlib.sha256(raw).hexdigest() != PAYLOADS[name]:
        raise ValueError(f"{name}.bytes() 数据不匹配")
    return json.loads(raw)


def write_json(path, data):
    with path.open("w", encoding="utf-8", newline="\n") as stream:
        json.dump(data, stream, indent=2, ensure_ascii=False)
        stream.write("\n")


def event_references(value):
    if isinstance(value, list):
        if len(value) > 1 and value[0] == "event" and isinstance(value[1], str):
            yield value[1]
        for child in value:
            yield from event_references(child)
    elif isinstance(value, dict):
        for child in value.values():
            yield from event_references(child)


def export(dex_path, scenario, overlay):
    require_baseline(dex_path)
    dex = Dex(dex_path)
    revisions_f, specs_f, formula_f = decode(dex, "Recovered399f")
    revisions_g, specs_g, supplemental_g, tables_g = decode(dex, "Recovered399g")
    with ZipFile(scenario) as archive:
        fragment = archive.read("kaissreich/events/kaissreich_E")
        metadata = archive.read("kaissreich/kaissreich_INFO.json")
    reader = Reader(fragment)
    fields = reader.read().fields
    if reader.o != len(fragment):
        raise ValueError("剧本事件流有额外数据")
    actual = len(fields["lEvents"].fields["_list"])
    declared = json.loads(metadata)["Data_Scenario_Info"][0]["iEventSize"]
    output = overlay / "kaissreich/events"
    output.mkdir(parents=True, exist_ok=True)
    write_json(output / "kaissreich_KR399f.json", [revisions_f, specs_f, formula_f])
    write_json(output / "kaissreich_KR399g.json", [revisions_g, specs_g, supplemental_g, tables_g])
    write_json(output / HOOKS_FILE, {
        "missionCompletion399g": {
            "RUS_land_reform_in_progress": [
                [["ideology", "国"], "russia_events.256"],
                [["always", True], "russia_democratic_events.21"],
            ],
        },
        "leaderPartyBindings399h": {
            "GBR_*": "社自贸保威家",
            "GER_wilhelm_*": "社自贸保威家国",
            "RUS_vasily_maklakov": "贸",
        },
    })
    complete = supplemental_g["addedEvents399g"]
    write_json(output / "kaissreich_KR_event_archive.json", {
        "sourceCommit": "d9e1ad1",
        "sourceDexSha256": BASE_SHA,
        "payloadSha256": PAYLOADS,
        "scenarioFragmentSha256": hashlib.sha256(fragment).hexdigest(),
        "scenarioMetadataSha256": hashlib.sha256(metadata).hexdigest(),
        "scenarioMetadataEventCount": declared,
        "scenarioFragmentEventCount": actual,
        "scenarioHasKrContent398j": fields.get("krContent398j") is not None,
        "archiveIsAppliedOnLoad": False,
        "resultRevisions399f": len(revisions_f),
        "formulaRevisions399f": len(formula_f),
        "specs399f": len(specs_f),
        "guardRevisions399g": len(revisions_g),
        "tableRevisions399g": len(tables_g),
        "specs399g": len(specs_g),
        "revisionTargetCount": len({row[0][0] for row in revisions_f + formula_f + revisions_g}),
        "completeSupplementalEventCount": len(complete),
        "supplementalReferencesWithoutCompleteRecord": sorted(set(event_references(complete)) - complete.keys()),
        "hooksSourceMethods": ["Flow399g.tick(I)V", "Leaders399h.remember(ILjava/lang/String;)V"],
    })
    print(f"实际事件 {actual}，元数据 {declared}，档案输出至 {output}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline-dex", required=True, type=Path)
    parser.add_argument("--scenario", default=BASE_SCENARIO, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    export(args.baseline_dex, args.scenario, args.output)


if __name__ == "__main__":
    main()
