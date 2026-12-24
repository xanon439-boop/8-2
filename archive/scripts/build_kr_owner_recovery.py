#!/usr/bin/env python3
"""从已发布的 e0 DEX 构建需单独选装的剧本归属恢复覆盖包。"""

import argparse
import hashlib
import json
import os
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile, is_zipfile

from build388 import assemble
from install_kaissreich_owners import (
    EARTH_KEY, GOVERNMENT_VARIANTS, LEGACY_COUNT, LEGACY_EARTH_KEY, TAG, owner_source, zip_members,
)
from patch388 import P, PKG, method, once

ROOT = Path(__file__).resolve().parents[1]
RELEASE = ROOT / "release/v399s3-file-authority"
BASE = RELEASE / "AoC2_v399s3_安卓启动修复_仅DEX.zip"
BASE_SHA = "e0f917d6b319c3436938446b10a63b35cff0e11670bde5efc78ea75f64928ebe"
DONOR = RELEASE / "kaissreich_6596_文件化完整剧本.zip"
DONOR_SHA = "1065f42140427457d7f547f57bbbc34a6138b42b618fc999da97df5644f80c20"
GAME = P + "Game;"
FILE = "Lcom/badlogic/gdx/files/FileHandle;"
SCENARIO = P + "Scenario_GameData;"
MAP_FILES = P + "ScenarioMapFiles;"
LIST = "Ljava/util/List;"
READ_ARGS = GAME + FILE + SCENARIO
PROVINCE = f"loadProvinceFile({READ_ARGS}){LIST}"
DIRECTORY_SYNC = ROOT / "src/v399s3-critical/scenario/DirectorySync399s.java"


def edit(path, transform):
    path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")


def patch(tree):
    root = tree / PKG

    def load_province(body):
        body = once(body, PROVINCE, f"loadProvinceFile({READ_ARGS}Z){LIST}")
        body = once(body, "    .registers 6\n", "    .registers 7\n")
        body = once(body, f'            "{SCENARIO}",\n', f'            "{SCENARIO}",\n            "Z",\n')
        return once(body, f"    invoke-static {{p1}}, {MAP_FILES}->decode({FILE})Ljava/lang/Object;",
                    f"    invoke-static {{p0, p1, p2, p3}}, {P}OwnerRecovery399s;->read({READ_ARGS}Z)Ljava/lang/Object;")

    def load_selected(body):
        return once(body, f"    invoke-static {{p0, v6, v7}}, {MAP_FILES}->{PROVINCE}",
                    f"    invoke-static {{p0, v6, v7, p2}}, {MAP_FILES}->loadProvinceFile({READ_ARGS}Z){LIST}")

    edit(root / "ScenarioMapFiles.smali", lambda source: method(
        method(source, PROVINCE, load_province),
        f"loadSelected({GAME}{P}Game_Scenarios;Z){P}ScenarioMapFiles$FillData;", load_selected,
    ))
    def index(source):
        source = once(source, ".method private static bundledTags(Ljava/lang/String;)Ljava/util/Set;",
                      ".method private static bundledTagsNative(Ljava/lang/String;)Ljava/util/Set;")
        return source.rstrip() + f"""

.method static bundledTags(Ljava/lang/String;)Ljava/util/Set;
    .registers 2

    invoke-static {{p0}}, {P}ScenarioIndex399s;->bundledTagsNative(Ljava/lang/String;)Ljava/util/Set;

    move-result-object v0

    invoke-static {{p0, v0}}, {P}OwnerRecovery399s;->bundledTags(Ljava/lang/String;Ljava/util/Set;)Ljava/util/Set;

    move-result-object v0

    return-object v0
.end method
"""

    edit(root / "ScenarioIndex399s.smali", index)


def recovery_assets(donor):
    if hashlib.sha256(donor.read_bytes()).hexdigest() != DONOR_SHA:
        raise ValueError("供体 ZIP 与已核对的发行剧本不同")
    with ZipFile(donor) as archive:
        members = zip_members(archive)
        owner_source(archive, members)
        files = {str(path): archive.read(entry) for path, entry in members.items()}
    manifest = {
        "version": 1,
        "tag": TAG,
        "sourceCount": LEGACY_COUNT,
        "targetLayout": EARTH_KEY,
        "legacyLayout": LEGACY_EARTH_KEY,
        "archiveUnmarked": True,
        "aliases": sorted(sorted(pair) for pair in GOVERNMENT_VARIANTS),
        "donorSha256": {name: hashlib.sha256(data).hexdigest() for name, data in sorted(files.items())},
    }
    files[TAG + "_OWNER_RECOVERY.json"] = (json.dumps(manifest, ensure_ascii=False, indent=2) + "\n").encode("utf-8")
    return files


def recovery_directory_sync(work):
    source = DIRECTORY_SYNC.read_text(encoding="utf-8")
    source = once(source, 'syncWithOs(androidOs, "android.system.OsConstants", null, directory);',
                  'syncWithOs(androidOs, "android.system.OsConstants", null, directory, true);')
    source = once(source, 'libcore.getField("os").get(null), directory);',
                  'libcore.getField("os").get(null), directory, false);')
    source = once(source, """Object receiver, File directory)
            throws ReflectiveOperationException {
        Class<?> constants = Class.forName(constantsName);
        int flags = constants.getField("O_RDONLY").getInt(null) | constants.getField("O_DIRECTORY").getInt(null);""",
                  """Object receiver, File directory,
            boolean publicAndroid) throws ReflectiveOperationException, IOException {
        Class<?> constants = Class.forName(constantsName);
        int flags = constants.getField("O_RDONLY").getInt(null);
        if (!publicAndroid) flags |= constants.getField("O_DIRECTORY").getInt(null);""")
    source = once(source, """        try {
            sync.invoke(receiver, fd);
        } finally {
            close.invoke(receiver, fd);
        }
""", """        Throwable primary = null;
        try {
            if (publicAndroid) {
                // Android does not expose O_DIRECTORY on every API level.
                Object stat = os.getMethod("fstat", FileDescriptor.class).invoke(receiver, fd);
                int mode = stat.getClass().getField("st_mode").getInt(stat);
                if (!(Boolean) constants.getMethod("S_ISDIR", int.class).invoke(null, mode)) {
                    throw new IOException("无法同步目录 " + directory + " · 该文件描述符不是目录");
                }
            }
            sync.invoke(receiver, fd);
        } catch (ReflectiveOperationException | IOException | RuntimeException | Error failure) {
            primary = failure instanceof InvocationTargetException ? failure.getCause() : failure;
            throw failure;
        } finally {
            try {
                close.invoke(receiver, fd);
            } catch (ReflectiveOperationException | RuntimeException | Error failure) {
                if (primary == null) throw failure;
                primary.addSuppressed(failure);
            }
        }
""")
    java = work / DIRECTORY_SYNC.name
    java.write_text(source, encoding="utf-8")
    return java


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True, help="恢复覆盖包的 classes.dex 路径")
    parser.add_argument("--assets-output", type=Path, required=True, help="覆盖包的 assets 根目录")
    parser.add_argument("--base", type=Path, default=BASE, help="固定 e0 DEX 或该版本的仅 DEX ZIP")
    parser.add_argument("--donor", type=Path, default=DONOR, help="已核验的完整发行剧本 ZIP")
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    args = parser.parse_args()
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            dex = archive.read("classes.dex")
    else:
        dex = args.base.read_bytes()
    if hashlib.sha256(dex).hexdigest() != BASE_SHA:
        raise ValueError("基础 DEX 与已核验的 e0 发行版不同")
    assets = {f"{TAG}/{name}": data for name, data in recovery_assets(args.donor).items()}
    assets["Age_of_Civilizations.owner-recovery"] = (TAG + ";\n").encode("utf-8")
    scenario = args.assets_output / "map/Earth/scenarios"
    for name, data in assets.items():
        path = scenario / name
        if path.exists() and path.read_bytes() != data:
            raise ValueError(f"输出已存在不同文件，请使用空目录 {path}")
    sources = sorted((ROOT / "src/v399s3-owner-recovery").glob("*.java"))
    with TemporaryDirectory(prefix="aoc2-owner-recovery-") as work:
        work = Path(work)
        assemble(args, work, dex, patch, sources + [recovery_directory_sync(work)], [])
    for name, data in sorted(assets.items()):
        path = scenario / name
        path.parent.mkdir(parents=True, exist_ok=True)
        if not path.exists():
            with path.open("xb") as output:
                output.write(data)


if __name__ == "__main__":
    main()
