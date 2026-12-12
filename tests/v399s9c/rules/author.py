"""在剧本副本上回归事件所有权、科研合法性、恢复清单和选项引用。"""
import hashlib
import json
from pathlib import Path
import os
import shutil
import subprocess
import sys
import tempfile
from zipfile import ZipFile, ZIP_DEFLATED

root = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(root / "scripts"))
from check_kr_scenario import Report, check, items, serial_data
from build_kr_equivalent_events import build
from sync_owner_recovery import build_manifest

jar = Path(os.environ["REL"]) / "game.jar"
jdk = Path(os.environ["JAVA_HOME"])
base = root / "assets/map/Earth/scenarios/kaissreich"


def tree(path):
    return {p.relative_to(path): hashlib.sha256(p.read_bytes()).hexdigest()
            for p in path.rglob("*") if p.is_file()}


def verify(source, error=None):
    package = source.parent / "test.zip"
    with ZipFile(package, "w", ZIP_DEFLATED) as out:
        for p in source.rglob("*"):
            if p.is_file():
                out.write(p, p.relative_to(source.parent))
    r = Report()
    check(r, package, None, local_assets=True)
    if error is not None:
        assert any(error in str(f) and f[0].startswith("Error") for f in r.findings), r.findings
    else:
        assert not r.findings, r.findings
    print("PASS", error or r.counts, flush=True)


def events(source):
    obj = serial_data((source / "events/kaissreich_E").read_bytes())
    return [event.fields["sEventTag"] for event in items(obj.fields["lEvents"])]


def compile_source(source, expect_error=False):
    old = tree(source)
    try:
        build(source, jar, jdk)
    except subprocess.CalledProcessError:
        if not expect_error:
            raise
        assert tree(source) == old
        print("PASS rejected without modifying output", flush=True)
        return
    assert not expect_error
    path, data = build_manifest(source)
    assert path.read_bytes() == data


with tempfile.TemporaryDirectory() as directory:
    folder = Path(directory) / base.name
    shutil.copytree(base, folder)
    verify(folder)
    focus = folder / "kaissreich_FOCUSES.json"
    research = folder / "kaissreich_RESEARCH.json"
    source = folder / "events/kaissreich_equivalent_events.json"
    index = folder / "events/kaissreich_equivalent_index.tsv"
    text = focus.read_text()
    focus.write_text(text.replace("kr_ger_lvp_negotiation_0", "kr_ger_lvp_negotiation_9"))
    verify(folder, "不存在这个选项")
    focus.write_text(text.replace('"kr_usa_civil_war_confirmed_0","USA"', '"kr_usa_civil_war_confirmed_0","GER"'))
    verify(folder, "接收国与选项条件不符")
    rules = folder / "kaissreich_RULES.json"
    original = rules.read_text()
    config = json.loads(original)
    config["canonicalTags"]["USX_自"] = "usa"
    rules.write_text(json.dumps(config, ensure_ascii=False))
    focus.write_text(text.replace('"kr_usa_civil_war_confirmed_0","USA"', '"kr_usa_civil_war_confirmed_0","USX_自"'))
    verify(folder)
    rules.write_text(original)
    focus.write_text(text)
    raw = research.read_text()
    research.write_text(raw.replace('"turns": 23', '"turns": 0', 1))
    verify(folder, "/turns")
    research.write_text(raw.replace('"reactor_engineering"', '"invalid id"', 1))
    verify(folder, "/legacyReactorProjects")
    research.write_text(raw.replace('"marines_2": "marines_1"', '"marines_2": "bad id"', 1))
    verify(folder, "/legacyResearchPrerequisites")
    research.write_text(raw)
    compile_source(folder)
    assert tree(folder) == tree(base)
    event_text = source.read_text()
    index.unlink()
    source.write_text(event_text.replace('"kr_ger_opening"', '"kr_ger_opening_new"'))
    compile_source(folder, True)
    source.write_text(event_text)
    compile_source(folder)
    assert tree(folder) == tree(base)
    print("PASS old source migration without overwriting untracked records", flush=True)
    source.write_text(event_text.replace('"kr_ger_opening"', '"kr_ger_opening_new"'))
    compile_source(folder)
    ids = events(folder)
    assert len(ids) == 19 and ids.count("kr_ger_opening_new") == 1 and "kr_ger_opening" not in ids
    print("PASS rename", flush=True)
    once = tree(folder)
    compile_source(folder)
    assert once == tree(folder)
    # 将一个同名事件标为手工维护，先验证冲突，再从自动源移除它。
    index.write_text(''.join(v for v in index.read_text().splitlines(True) if not v.startswith("kr_fra_opening\t")))
    compile_source(folder, True)
    data = json.loads(source.read_text())
    data["events"] = [x for x in data["events"] if x["id"] not in ("kr_ger_opening_new", "kr_fra_opening")]
    source.write_text(json.dumps(data, ensure_ascii=False))
    compile_source(folder)
    assert len(events(folder)) == 18 and events(folder).count("kr_fra_opening") == 1
    print("PASS removed generated event, kept manually owned event", flush=True)
    shutil.copytree(base, folder, dirs_exist_ok=True)
    for key, amount, rejected in (("research.boost_industry1", 6, False), ("tech.rifle1", 1, False),
                                  ("studying.rifle1", 1, True), ("research.boost_unknown", 6, True)):
        source.write_text(event_text.replace('"move.points", 80', '"%s", %d' % (key, amount), 1))
        compile_source(folder, rejected)
        print("PASS", key, flush=True)
