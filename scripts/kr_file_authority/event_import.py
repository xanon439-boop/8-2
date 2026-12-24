"""Apply the editable event archive to one explicitly chosen scenario copy."""

import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kr_file_authority.event_archive import HOOKS_FILE, Reader, require_baseline, write_json
from kr_file_authority.events import GAME, method
from build_kr_ideas import effect_ids, event_ideas_report

PACKAGE = Path("age/of/civilizations2/jakowski/lukasz")
SOURCES = Path(__file__).resolve().with_name("event_tools")
CLASS = PACKAGE.as_posix().replace("/", ".") + ".EventArchiveImport"


def run(*args):
    subprocess.run(args, check=True)


def convert(args, work, input_fragment, output_fragment, archives):
    java = args.jdk / "bin/java"
    javac = args.jdk / "bin/javac"
    jars = args.tools / "jars/*"
    smali = work / "original"
    overlay = work / "offline" / PACKAGE
    overlay.mkdir(parents=True)
    run(java, "-cp", jars, "com.android.tools.smali.baksmali.Main", "disassemble",
        args.baseline_dex, "-o", smali)
    for version in ("399f", "399g"):
        name = "Source" + version + ".smali"
        original = (smali / PACKAGE / name).read_text(encoding="utf-8")
        body = f""".method static changes()Ljava/util/List;
    .locals 1

    sget-object v0, {GAME}EventArchiveImport;->revisions{version}:Ljava/util/List;

    return-object v0
.end method"""
        (overlay / name).write_text(method(original, "changes()Ljava/util/List;", lambda _: body),
                                    encoding="utf-8")
    offline_dex = work / "offline.dex"
    run(java, "-cp", jars, "com.android.tools.smali.smali.Main", "assemble",
        work / "offline", "-o", offline_dex)
    baseline_jar = work / "baseline.jar"
    offline_jar = work / "offline.jar"
    for dex, jar in ((args.baseline_dex, baseline_jar), (offline_dex, offline_jar)):
        run(java, "-cp", args.dex2jar.resolve() / "*", "com.googlecode.dex2jar.tools.Dex2jarCmd",
            "--force", "-o", jar, dex)
    classes = work / "classes"
    classes.mkdir()
    run(javac, "-encoding", "UTF-8", "-cp", baseline_jar, "-d", classes,
        SOURCES / "CFG.java", SOURCES / "EventArchiveImport.java")
    classpath = os.pathsep.join(map(str, (classes, offline_jar, baseline_jar)))
    run(java, "-cp", classpath, CLASS, input_fragment, output_fragment,
        archives / "kaissreich_KR399f.json", archives / "kaissreich_KR399g.json",
        archives / HOOKS_FILE, args.author_root if args.author_root else "",
        str(args.include_complete_recovery).lower())


def check_ideas(scenario, archive_dir):
    """事件里所有 add（["idea", id, 天数]）的 id 必须在剧本 <tag>_CONTENT.json 的 ideas 定义表中，否则列出（只警告，不中断导入）。"""
    content = scenario / (scenario.name + "_CONTENT.json")
    table = json.loads(content.read_text(encoding="utf-8")).get("ideas", {}) if content.is_file() else {}
    adds, _ = effect_ids(archive_dir)
    missing = event_ideas_report(table, adds)
    if missing:
        print("警告：事件添加的 %d 个民族精神 id 不在定义表（%s 的 ideas）中，事件执行时会跳过并写日志：%s"
              % (len(missing), content.name, "、".join(missing)), file=sys.stderr)
    return missing


def import_scenario(args):
    require_baseline(args.baseline_dex)
    scenario = args.scenario.resolve()
    output = args.output.resolve()
    if not scenario.is_dir() or output.exists() or output.is_relative_to(scenario):
        raise ValueError("需要已有剧本目录与独立且尚未创建的输出目录")
    tag = scenario.name
    metadata_name = tag + "_INFO.json"
    fragment_name = Path("events") / (tag + "_E")
    archive_dir = args.archives or scenario / "events"
    metadata = json.loads((scenario / metadata_name).read_text(encoding="utf-8"))
    if len(metadata["Data_Scenario_Info"]) != 1:
        raise ValueError("剧本元数据中必须恰有一条记录")
    check_ideas(scenario, archive_dir)
    output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix="event-import-", dir=output.parent) as tmp:
        work = Path(tmp)
        merged = work / "scenario"
        shutil.copytree(scenario, merged)
        fragment = merged / fragment_name
        convert(args, work, scenario / fragment_name, fragment, archive_dir)
        # Keep the catalogue metadata consistent with the serialized editor list in the copy.
        raw = fragment.read_bytes()
        reader = Reader(raw)
        fields = reader.read().fields
        if reader.o != len(raw) or fields["iEventsSize"] != len(fields["lEvents"].fields["_list"]):
            raise ValueError("导入的事件分片计数或格式无效")
        metadata["Data_Scenario_Info"][0]["iEventSize"] = fields["iEventsSize"]
        write_json(merged / metadata_name, metadata)
        merged.rename(output)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline-dex", type=Path, required=True)
    parser.add_argument("--scenario", type=Path, required=True, help="选中的已解压剧本目录")
    parser.add_argument("--output", type=Path, required=True, help="导入结果的新目录，须使用原剧本目录名")
    parser.add_argument("--archives", type=Path, help="KR399f/g JSON 所在目录，默认所选剧本的 events/")
    parser.add_argument("--author-root", type=Path, help="已核验的作者 krContent398j JSON，供缺少内嵌配置的剧本")
    parser.add_argument("--include-complete-recovery", action="store_true", help="明确导入 32 项已恢复的独立事件定义")
    parser.add_argument("--dex2jar", type=Path, required=True, help="dex2jar 的 lib 目录")
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    args = parser.parse_args()
    args.jdk = args.jdk or args.tools / "temurin-21.0.11+10"
    if args.output.name != args.scenario.resolve().name:
        parser.error("输出目录的末级名称必须与剧本目录相同")
    import_scenario(args)


if __name__ == "__main__":
    main()
