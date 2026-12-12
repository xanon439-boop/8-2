#!/usr/bin/env python3
"""将选定剧本中的 AoC2 等效事件源编译为原生分片，并同步其元数据。"""
import argparse
from pathlib import Path
import os
import re
import subprocess
from tempfile import TemporaryDirectory

from check_kr_scenario import items, json_data, serial_data
from sync_owner_recovery import build_manifest

ROOT = Path(__file__).resolve().parents[1]
COMPILER = "age.of.civilizations2.jakowski.lukasz.CompileEvents"


def build(scenario, game_jar, jdk, *, keep_untracked=False):
    tag = scenario.name
    relative_fragment = Path("events", tag + "_E")
    metadata = scenario / (tag + "_INFO.json")
    raw_metadata = metadata.read_bytes()
    info, = json_data(raw_metadata)["Data_Scenario_Info"]
    event_count = re.compile(rb'("iEventSize"\s*:\s*)\d+')
    if info["iEventSize"] < 0 or len(event_count.findall(raw_metadata)) != 1:
        raise ValueError("剧本元数据必须恰有一个有效事件数")

    with TemporaryDirectory(prefix="kr-events-", dir=scenario.parent) as path:
        output = Path(path)
        classes = output / "classes"
        classes.mkdir()
        subprocess.run([jdk / "bin/javac", "--release", "11", "-encoding", "UTF-8",
                        "-cp", game_jar, "-d", classes,
                        ROOT / "scripts/kr_file_authority/event_tools/CFG.java",
                        ROOT / "scripts/v399s4_scenario/CompileEvents.java"], check=True)
        subprocess.run([jdk / "bin/java", "-cp", os.pathsep.join((str(classes), str(game_jar))),
                        COMPILER, scenario, output] + (["--keep-untracked"] if keep_untracked else []), check=True)
        events = serial_data((output / relative_fragment).read_bytes()).fields
        count = len(items(events["lEvents"]))
        if count != events["iEventsSize"]:
            raise ValueError("原生事件计数与列表不符")
        updated = event_count.sub(lambda match: match[1] + str(count).encode("ascii"), raw_metadata)
        if (json_data(updated)["Data_Scenario_Info"][0]["iEventSize"]) != count:
            raise ValueError("事件计数无法写入剧本元数据")

        next_metadata = output / metadata.name
        next_metadata.write_bytes(updated)
        outputs = [Path(tag), relative_fragment, Path(metadata.name),
                   Path("events", tag + "_equivalent_index.tsv")]
        if (scenario / (tag + "_OWNER_RECOVERY.json")).is_file():
            path, manifest = build_manifest(scenario, output)
            (output / path.name).write_bytes(manifest)
            outputs.append(Path(path.name))
        for relative in outputs:
            staged = output / relative
            current = scenario / relative
            if not current.exists() or staged.read_bytes() != current.read_bytes():
                staged.replace(current)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scenario", type=Path)
    parser.add_argument("--game-jar", type=Path, required=True, help="发行游戏 DEX 转换出的同版本 JAR")
    parser.add_argument("--jdk", type=Path, default=Path(os.environ.get(
        "JAVA_HOME", "/workspace/aoc2-toolchain/temurin-21.0.11+10")))
    parser.add_argument("--keep-untracked", action="store_true",
                        help="首次接入旧工程时，明确保留与源文件无对应关系的手工事件")
    args = parser.parse_args()
    build(args.scenario.resolve(), args.game_jar.resolve(), args.jdk.resolve(), keep_untracked=args.keep_untracked)


if __name__ == "__main__":
    main()
