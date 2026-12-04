#!/usr/bin/env python3
"""生成 v399s6 游戏覆盖、KR 剧本、制作台、源码和可校验整包。"""
import argparse
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from check_kr_scenario import Report, action_references, check as check_scenario, check_release_dependencies, items, json_data, serial_data
from check_v399s4_dex import check as check_dex
from package_kr_file_authority import files_under
from package_kr_studio_editors import full_code, verify_apk, verify_dex
from package_v399s4_screen import HD_MANIFEST, ROOT, git_paths, publish, sha256, split_patch, write_zip
from package_v399s4_screen2 import certificate, output
from package_v399s5 import LANGUAGES

BASE = "fda1e7241483bccf0e9577ee5e2cbd96d66d0983"
VERSION = "v399s6"
RELEASE = Path("release") / VERSION
NOTES = RELEASE / "安装与验收.md"
DEPENDENCIES = RELEASE / "剧本与依赖说明.md"
BASE_DEX = ROOT / "release/v399s5/classes.dex"
BASE_APK = ROOT / "release/v399s5/KR-Studio-1.16.apk"
APK = "KR-Studio-1.17.apk"
GAME = "AoC2-v399s6-Game.zip"
RUNTIME = "AoC2-v399s6-Runtime.zip"
SOURCE = "AoC2-v399s6-Source.zip"
FULL = "AoC2-v399s6-Full.zip"
SCENARIO = "kaissreich.zip"
STUDIO_SCENARIO = "kaissreich-Studio.zip"
CODE = "完整改动代码.md"
SUMS = "SHA256SUMS.txt"
TAG = "kaissreich"
SCENARIO_ROOT = f"assets/map/Earth/scenarios/{TAG}/"
FRONTLINE = "assets/frontline/"
ATLAS = FRONTLINE + "focus392/"
CATALOGS = {"generals": "generals", "advisors": "advisors", "admirals": "admirals",
            "parties": "parties", "politicalRules": "political_rules"}
STUDIO_JSON = {FRONTLINE + name + ".json" for name in ("parties", "political_rules", "focuses")}
TEXT_SOURCES = {".py", ".js", ".java", ".xml", ".sh", ".css", ".html", ".smali",
                ".md", ".properties", ".tsv", ".json"}


def scenario_payload():
    members = files_under(ROOT / SCENARIO_ROOT)
    with ZipFile(ROOT / "release/v399s5" / SCENARIO) as baseline:
        expected = {member.removeprefix(TAG + "/") for member in baseline.namelist()}
    if members.keys() != expected:
        raise ValueError("KR 原生剧本须保留正式基底的 27 个成员名")
    rules = json_data(members[TAG + "_RULES.json"])
    focuses = json_data(members[TAG + "_FOCUSES.json"], True)
    events = serial_data(members[f"events/{TAG}_E"]).fields
    tags = items(serial_data(members[TAG]).fields["lCivsTags"])
    known = {r.fields["sEventTag"]: r.fields["iCivID_Recipient"] for r in items(events["lEvents"])}
    authored = json_data(members[f"events/{TAG}_equivalent_events.json"])["events"]
    for event in authored:
        if known.get(event["id"]) != tags.index(event["country"]) + 1:
            raise ValueError("事件源与原生编号或接收国不一致 · " + event["id"])
    for source in (rules, focuses):
        if missing := set(action_references(source)) - known.keys():
            raise ValueError("剧本调用缺少的原生事件 · " + "、".join(sorted(missing)))
    binding_keys = set(tags)
    for tag in tags:
        head, _, suffix = tag.rpartition("_")
        base = head if suffix in rules["ideologySuffixes"] else tag
        aliases = rules["canonicalTags"]
        binding_keys.add(aliases.get(tag, aliases.get(base, base)))
    for key, bindings in rules["focusTrees"].items():
        if key not in binding_keys or any(binding["tree"] not in focuses["trees"] for binding in bindings):
            raise ValueError("开局国家无法匹配剧本国策绑定 · " + key)
    return {TAG + "/" + name: data for name, data in members.items()}, rules, focuses


def shared_payload(rules, focuses):
    shared = {FRONTLINE + name: data for name, data in files_under(ROOT / FRONTLINE).items()}
    required = {FRONTLINE + CATALOGS[key] + ".json" for key, choice in rules["catalogs"].items()
                if choice is True}
    required.update(STUDIO_JSON)
    catalog = json_data(shared[ATLAS + "catalog.json"])
    atlas_names = set()
    for rows in focuses["trees"].values():
        for node in rows:
            image = node.get("image", "")
            if not image.startswith("focus392/"):
                continue
            page, sep, tile = image.partition("#")
            if catalog.get(node["id"], {}).get("image") != image or not sep or not 0 <= int(tile) < 64:
                raise ValueError("国策图集目录与剧本不符 · " + node["id"])
            atlas_names.add(FRONTLINE + page)
    required.update(atlas_names)
    if missing := required - shared.keys():
        raise ValueError("共享发行资料缺失 · " + "、".join(sorted(missing)))
    studio_paths = STUDIO_JSON | atlas_names | {ATLAS + "catalog.json"}
    return shared, {name: shared[name] for name in studio_paths}


def check_archive(path, expected):
    with ZipFile(path) as archive:
        names = archive.namelist()
        if len(names) != len(expected) or set(names) != expected.keys():
            raise ValueError("发布包成员不符 · " + path.name)
        for name in names:
            if archive.read(name) != expected[name]:
                raise ValueError("发布包内容与原件不一致 · " + name)


def check_kr(path, flavor=None):
    report = Report()
    if flavor != "runtime":
        check_scenario(report, path, None)
    if flavor:
        check_release_dependencies(report, path, flavor)
    if report.findings:
        raise ValueError("KR 剧本校验失败 · " + path.name + "\n" + "\n".join(
            "\t".join(row) for row in report.findings))


def studio_app(apk, html, java, build_tools):
    verify_apk(apk)
    if certificate(apk, java, build_tools) != certificate(BASE_APK, java, build_tools):
        raise ValueError("制作台签名证书与正式 1.16 不同")
    badging = output(build_tools / "aapt2", "dump", "badging", apk)
    if "package: name='studio.scenario.krstudio' versionCode='19' versionName='1.17'" not in badging:
        raise ValueError("制作台版本或包名错误")
    with ZipFile(apk) as archive:
        if archive.read("assets/studio.html") != html.read_bytes():
            raise ValueError("制作台 APK 内页与验收页面不同")


def source_archive(path):
    scopes = ("assets", "scripts", "src", "tests", "tools")
    paths = git_paths("diff", "--name-only", "--no-renames", "-z", BASE, "--", *scopes)
    paths |= git_paths("ls-files", "--others", "--exclude-standard", "-z", "--", *scopes)
    paths |= {"README.md", NOTES.as_posix(), DEPENDENCIES.as_posix()}
    required = {"scripts/build_v399s6.py", "scripts/package_v399s6.py",
                "tools/studio-parity/AndroidManifest.xml", "tools/studio-parity/package.py",
                SCENARIO_ROOT + TAG + "_RULES.json", SCENARIO_ROOT + f"events/{TAG}_E"}
    if missing := required - paths:
        raise ValueError("源码包缺少改动文件 · " + "、".join(sorted(missing)))
    members, executable, code, removed = {}, set(), {}, []
    for name in sorted(paths):
        source = ROOT / name
        if source.is_symlink() or not source.resolve().is_relative_to(ROOT):
            raise ValueError("源码包成员无效 · " + name)
        if not source.is_file():
            removed.append(name)
            continue
        key = "repo/" + name
        members[key] = source.read_bytes()
        if source.stat().st_mode & 0o111:
            executable.add(key)
        if source.suffix in TEXT_SOURCES:
            code[name] = members[key]
    details = f"补丁基线为 `{BASE}`。解压后把 `repo/` 下的完整文件覆盖到该基线。\n"
    if removed:
        details += "\n覆盖后删除从该基线移除的文件。\n\n" + "".join(f"- `{name}`\n" for name in removed)
    members["构建与复验.md"] = (details + "\n").encode("utf-8") + members["repo/" + NOTES.as_posix()]
    members[CODE] = full_code(code)
    write_zip(path, members, executable=executable)
    return members[CODE]


def assemble(stage, dex, apk, html, java, build_tools):
    data = dex.read_bytes()
    verify_dex(data)
    check_dex(dex)
    if data == BASE_DEX.read_bytes():
        raise ValueError("成品 DEX 仍为 v399s5")
    studio_app(apk, html, java, build_tools)
    scenario, rules, focuses = scenario_payload()
    shared, studio_dependency = shared_payload(rules, focuses)
    runtime = {"classes.dex": data, **shared}
    runtime.update({name: (ROOT / name).read_bytes() for name in (*LANGUAGES, HD_MANIFEST)})
    earth_data = "assets/map/Earth/data/"
    runtime.update({earth_data + name: value for name, value in files_under(ROOT / earth_data).items()})
    recovery = "assets/map/Earth/scenarios/Age_of_Civilizations.owner-recovery"
    runtime[recovery] = (ROOT / recovery).read_bytes()
    game = {**runtime, **{"assets/map/Earth/scenarios/" + key: value for key, value in scenario.items()}}
    archives = {GAME: game, RUNTIME: runtime, SCENARIO: scenario,
                STUDIO_SCENARIO: {**scenario, **studio_dependency}}
    flavors = {GAME: "game", RUNTIME: "runtime", STUDIO_SCENARIO: "studio"}
    for name, expected in archives.items():
        current = stage / name
        write_zip(current, expected)
        check_archive(current, expected)
        check_kr(current, flavors.get(name))
    files = {"classes.dex": data, APK: apk.read_bytes(), NOTES.name: (ROOT / NOTES).read_bytes(),
             DEPENDENCIES.name: (ROOT / DEPENDENCIES).read_bytes(), CODE: source_archive(stage / SOURCE)}
    for name, content in files.items():
        (stage / name).write_bytes(content)
    bundle_names = (GAME, RUNTIME, SCENARIO, STUDIO_SCENARIO, SOURCE, *files.keys())
    bundle = {name: (stage / name).read_bytes() for name in bundle_names}
    bundle[SUMS] = "".join(f"{sha256(value)}  {name}\n" for name, value in sorted(bundle.items())).encode("utf-8")
    write_zip(stage / FULL, bundle)
    for name in (GAME, FULL):
        split_patch(stage / name, 3 * 1024 * 1024)
    outgoing = {p.relative_to(stage): p for p in sorted(stage.rglob("*")) if p.is_file()}
    hashes = "".join(f"{sha256(path.read_bytes())}  {name.as_posix()}\n" for name, path in outgoing.items())
    (stage / SUMS).write_text(hashes, encoding="utf-8")
    outgoing[Path(SUMS)] = stage / SUMS
    return outgoing, hashes


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("dex", "apk", "studio-html", "build-tools", "output"):
        parser.add_argument("--" + name, required=True, type=Path)
    parser.add_argument("--java", default="java")
    parser.add_argument("--mirror", type=Path)
    args = parser.parse_args()
    with TemporaryDirectory(prefix="aoc2-v399s6-package-") as directory:
        out, hashes = assemble(Path(directory), args.dex, args.apk, args.studio_html, args.java, args.build_tools)
        publish(out, [args.output, args.mirror] if args.mirror else [args.output])
    print(hashes, end="")


if __name__ == "__main__":
    main()
