#!/usr/bin/env python3
"""Install the Earth6596e kaissreich scenario or repair its missing owners."""

import argparse
import hashlib
import os
from pathlib import Path, PurePosixPath
import shutil
import stat
import struct
import sys
import tempfile
import zipfile

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from jser import Obj, Reader

TAG = "kaissreich"
INDEX = "Age_of_Civilizations"
OWNER_FILE = TAG + "_PD"
GAME_PACKAGE = "age.of.civilizations2.jakowski.lukasz."
SCENARIO_CLASS = GAME_PACKAGE + "Scenario_GameData"
OWNER_CLASS = GAME_PACKAGE + "Scenario_GameData_Province2"
LEGACY_COUNT = 4397
PROVINCE_COUNT = 6596
LAND_GAP = 1822
EARTH_KEY = "Earth:6596:shape-afe27708bf02fd6"
LEGACY_EARTH_KEY = "Earth:4397:shape-334f2fdc239896c8"
CORE_FILES = (TAG, OWNER_FILE, TAG + "_A", TAG + "_C", TAG + "_D",
              TAG + "_INFO.json", TAG + "_W")
# Same-tag overlays are selected from these four files by the v399s3 index.
LOCAL_FILES = (TAG, OWNER_FILE, TAG + "_INFO.json", TAG + "_W")
# Exactly the government tag variants at the same slots in the two known rosters.
GOVERNMENT_VARIANTS = {
    frozenset(("BEL_威", "BEL_保")),
    frozenset(("ROM_国", "ROM_威")),
    frozenset(("BHU_家", "BHU_保")),
    frozenset(("DEHGV_保", "DEHGV_家")),
    frozenset(("SHXKMT_威", "SHXKMT_自")),
}


def read_object(data, class_name, label):
    try:
        reader = Reader(data)
        root = reader.read()
        if not isinstance(root, Obj) or root.cls != class_name or reader.o != len(data):
            raise ValueError("序列化对象类型或长度不符")
        return root
    except (AssertionError, IndexError, KeyError, RecursionError, TypeError,
            struct.error, ValueError) as exc:
        raise ValueError(f"{label} 无法读取 Java 序列化对象") from exc


def array_list(root, field_name, label):
    collection = root.fields.get(field_name)
    if not isinstance(collection, Obj) or collection.cls != "java.util.ArrayList":
        raise ValueError(f"{label} 缺少 {field_name} 列表")
    size = collection.fields.get("size")
    items = collection.fields.get("_list")
    if items is None or len(items) != size or collection.extra != [
        ("java.util.ArrayList", [("block", struct.pack(">i", size)), *items])
    ]:
        raise ValueError(f"{label} 的 {field_name} 序列化计数不一致")
    return items


def scenario_roster(data, label):
    root = read_object(data, SCENARIO_CLASS, label)
    tags = array_list(root, "lCivsTags", label)
    if not tags or any(not isinstance(tag, str) or not tag or "\ufffd" in tag for tag in tags):
        raise ValueError(f"{label} 的国家标签无效")
    if len(set(tags)) != len(tags):
        raise ValueError(f"{label} 有重复国家标签")
    key = root.fields.get("depositsMapKey")
    if key is not None and not isinstance(key, str):
        raise ValueError(f"{label} 的地图标识无效")
    return tags, key.partition("|")[0] if key else ""


def read_owners(data, tag_count, label):
    return owner_values(read_object(data, OWNER_CLASS, label), tag_count, label)


def owner_values(root, tag_count, label):
    items = array_list(root, "lProvinceOwners", label)
    if len(items) not in (LEGACY_COUNT, PROVINCE_COUNT):
        raise ValueError(f"{label} 有 {len(items)} 个归属，须为 {LEGACY_COUNT} 或 {PROVINCE_COUNT}")
    result = []
    for province, item in enumerate(items):
        value = item.fields.get("value") if isinstance(item, Obj) and item.cls == "java.lang.Integer" else None
        if type(value) is not int or not 0 <= value <= tag_count:
            raise ValueError(f"{label} 的地块 {province} 国家槽位无效")
        result.append(value)
    return result


def owner_stream(owners):
    # ObjectOutputStream descriptors for the game's DTO, ArrayList and Integer.
    def utf(value):
        data = value.encode("ascii")
        return struct.pack(">H", len(data)) + data

    def descriptor(name, uid, flags, fields):
        header = b"\x72" + utf(name) + struct.pack(">QBH", uid, flags, len(fields))
        return header + b"".join(fields) + b"\x78"

    root = descriptor(OWNER_CLASS, 0, 2, [b"L" + utf("lProvinceOwners") + b"\x74" + utf("Ljava/util/List;")])
    array = descriptor("java.util.ArrayList", 0x7881D21D99C7619D, 3, [b"I" + utf("size")])
    integer = descriptor("java.lang.Integer", 0x12E2A0A4F7818738, 2, [b"I" + utf("value")])
    number = descriptor("java.lang.Number", 0x86AC951D0B94E08B, 2, [])
    size = struct.pack(">i", len(owners))
    data = bytearray(b"\xac\xed\x00\x05\x73" + root + b"\x70\x73" + array + b"\x70" + size + b"\x77\x04" + size)
    for index, owner in enumerate(owners):
        # The first Integer descriptor has stream handle 0x7e0005.
        data.extend(b"\x73" + integer + number + b"\x70" if index == 0 else b"\x73\x71\x00\x7e\x00\x05")
        data.extend(struct.pack(">i", owner))
    data.append(0x78)
    return bytes(data)


def zip_members(archive):
    members = {}
    paths = set()
    for member in archive.infolist():
        path = member.filename
        parts = PurePosixPath(path).parts
        mode = stat.S_IFMT(member.external_attr >> 16)
        if (not parts or path != "/".join(parts) + ("/" if member.is_dir() else "")
                or any(part in (".", "..") or "\\" in part or ":" in part for part in parts)
                or mode not in (0, stat.S_IFDIR if member.is_dir() else stat.S_IFREG)):
            raise ValueError(f"ZIP 内路径无效：{path!r}")
        if parts[0] != TAG:
            continue
        relative = PurePosixPath(*parts[1:])
        key = str(relative).casefold()
        if key in paths:
            raise ValueError(f"ZIP 内路径重复：{path!r}")
        paths.add(key)
        if not member.is_dir():
            if not relative.parts:
                raise ValueError(f"ZIP 内 {TAG} 必须是剧本目录")
            members[relative] = member
    missing = [name for name in CORE_FILES if PurePosixPath(name) not in members]
    if missing:
        raise ValueError("ZIP 缺少剧本分片 " + "、".join(missing))
    return members


def owner_source(archive, members):
    main = archive.read(members[PurePosixPath(TAG)])
    tags, map_key = scenario_roster(main, "ZIP 剧本主文件")
    if map_key != EARTH_KEY:
        raise ValueError(f"ZIP 剧本应使用 {EARTH_KEY}，当前为 {map_key!r}")
    data = archive.read(members[PurePosixPath(OWNER_FILE)])
    owners = read_owners(data, len(tags), "ZIP 归属表")
    if len(owners) != PROVINCE_COUNT or not all(owners[LEGACY_COUNT:]) or owners[LAND_GAP] != 1:
        raise ValueError("请使用补齐新增地块、且 1822 已交给德国的成品剧本 ZIP")
    return tags, owners, data


def donor_slots(installed, expected, path):
    if len(installed) != len(expected):
        raise ValueError(f"{path} 的国家槽位数量与 ZIP 不同")
    variants = {tag: min(group) for group in GOVERNMENT_VARIANTS for tag in group}
    current = {}
    for slot, tag in enumerate(installed, 1):
        key = variants.get(tag, tag)
        if key in current:
            raise ValueError(f"{path} 的国家槽位有重复标签 {tag}")
        current[key] = slot
    mapping = [0]
    for tag in expected:
        key = variants.get(tag, tag)
        if key not in current:
            raise ValueError(f"{path} 的国家槽位缺少 ZIP 标签 {tag}")
        mapping.append(current[key])
    if len(set(mapping)) != len(mapping):
        raise ValueError(f"{path} 的国家槽位无法一一对应")
    return mapping


def safe_file(path):
    if path.is_symlink() or not path.is_file():
        raise ValueError(f"缺少常规文件 {path}")


def index_with_tag(root, original):
    # Validate UTF-8 and edit the bytes so unrelated labels and line endings survive.
    text = original.decode("utf-8")
    tag = TAG.encode("ascii")
    java_whitespace = "".join(map(chr, range(33)))
    for entry in text.split(";"):
        if entry == TAG:
            return original
        if entry.strip(java_whitespace) == TAG and not os.path.lexists(root / entry):
            return original
    body = original.rstrip(b" \t\r\n")
    tail = original[len(body):]
    delimiter = b";" if body and not body.endswith(b";") else b""
    return body + delimiter + tag + b";" + tail


def plan_install(root, tags, donor, donor_bytes, extend_short=False, repair_neutral=()):
    scenario = root / TAG
    index = root / INDEX
    if index.exists() or index.is_symlink():
        safe_file(index)
        old_index = index.read_bytes()
    else:
        old_index = None
    new_index = index_with_tag(root, old_index or b"")
    if not scenario.exists() and not scenario.is_symlink():
        return old_index, new_index, None, None, 0
    if scenario.is_symlink() or not scenario.is_dir():
        raise ValueError(f"{scenario} 不是常规剧本目录")
    for name in LOCAL_FILES:
        if name != OWNER_FILE:
            safe_file(scenario / name)
    main = scenario / TAG
    installed, map_key = scenario_roster(main.read_bytes(), main)
    if map_key == LEGACY_EARTH_KEY:
        raise ValueError(f"{main} 使用 Earth 4397。请将旧归属表复制到独立的 Earth 6596 剧本目录进行迁移")
    if map_key not in ("", EARTH_KEY):
        raise ValueError(f"{main} 使用另一张地图（{map_key}）")
    slots = donor_slots(installed, tags, main)
    if slots != list(range(len(slots))):
        donor = [slots[slot] for slot in donor]
        donor_bytes = owner_stream(donor)
    path = scenario / OWNER_FILE
    if not os.path.lexists(path):
        return old_index, new_index, None, donor_bytes, len(donor)
    safe_file(path)
    before = path.read_bytes()
    table = read_object(before, OWNER_CLASS, path)
    owners = owner_values(table, len(tags), path)
    if len(owners) == LEGACY_COUNT:
        if not extend_short:
            raise ValueError(f"{path} 有 {LEGACY_COUNT} 个归属。确认主档已使用 Earth 6596 后，加 --extend-short 追加新地块")
        if map_key != EARTH_KEY:
            raise ValueError(f"{main} 未声明 Earth 6596 几何指纹，无法迁移短表")
    merged = owners + donor[len(owners):]
    for province in repair_neutral:
        if merged[province] == 0:
            merged[province] = donor[province]
    count = sum(left != right for left, right in zip(owners, merged)) + len(merged) - len(owners)
    if not count:
        updated = before
    elif merged == donor:
        updated = donor_bytes
    else:
        updated = owner_stream(merged)
    return old_index, new_index, before, updated, count


def atomic_write(path, data):
    fd, name = tempfile.mkstemp(dir=path.parent, prefix=f".{path.name}.")
    try:
        with os.fdopen(fd, "wb") as output:
            output.write(data)
            output.flush()
            os.fsync(output.fileno())
        if path.exists():
            os.chmod(name, stat.S_IMODE(path.stat().st_mode))
        else:
            os.chmod(name, 0o644)
        os.replace(name, path)
    finally:
        Path(name).unlink(missing_ok=True)


def backup_owners(path, data):
    fingerprint = hashlib.sha256(data).hexdigest()[:16]
    backup = path.with_name(f"{path.name}.before-owners-{fingerprint}.bak")
    try:
        output = backup.open("xb")
    except FileExistsError:
        safe_file(backup)
        if backup.read_bytes() != data:
            raise ValueError(f"现有备份内容不符：{backup}")
    else:
        try:
            with output:
                output.write(data)
                output.flush()
                os.fsync(output.fileno())
        except OSError:
            backup.unlink()
            raise
    return backup


def put_new_scenario(root, archive, members):
    with tempfile.TemporaryDirectory(dir=root, prefix=f".{TAG}.") as work:
        stage = Path(work) / TAG
        stage.mkdir()
        for name, member in members.items():
            target = stage.joinpath(*name.parts)
            target.parent.mkdir(parents=True, exist_ok=True)
            with archive.open(member) as source, target.open("xb") as output:
                shutil.copyfileobj(source, output)
        target = root / TAG
        if target.exists() or target.is_symlink():
            raise ValueError(f"{target} 在安装期间已出现，请重试")
        stage.rename(target)


def apply_install(root, archive, members, plan):
    old_index, new_index, before, updated, count = plan
    index = root / INDEX
    if index.exists() or index.is_symlink():
        safe_file(index)
        current_index = index.read_bytes()
    else:
        current_index = None
    if current_index != old_index:
        raise ValueError(f"{index} 在安装期间发生变化，请重试")

    if updated is None:
        put_new_scenario(root, archive, members)
        print(f"{root / TAG}：已安装完整剧本")
    elif before is None:
        owners = root / TAG / OWNER_FILE
        if os.path.lexists(owners):
            raise ValueError(f"{owners} 在安装期间已出现，请重试")
        atomic_write(owners, updated)
        print(f"{owners}：已恢复整份 {count} 项归属表")
    else:
        owners = root / TAG / OWNER_FILE
        safe_file(owners)
        if owners.read_bytes() != before:
            raise ValueError(f"{owners} 在安装期间发生变化，请重试")
        if count:
            backup = backup_owners(owners, before)
            atomic_write(owners, updated)
            print(f"{owners}：已补齐 {count} 个归属，原归属表备份为 {backup.name}")
        else:
            print(f"{owners}：归属已补齐")
    if old_index != new_index:
        atomic_write(index, new_index)
        print(f"{index}：已添加 {TAG}")


def main():
    parser = argparse.ArgumentParser(
        description="在 Earth6596e 地图的实际剧本目录安装或补齐 kaissreich 国家归属。")
    parser.add_argument("--source", type=Path, required=True, help="修好的完整 kaissreich 剧本 ZIP")
    parser.add_argument("--scenarios", type=Path, action="append", required=True,
                        help="实际 map/Earth/scenarios 目录，可重复传入本地和 APK assets 路径")
    parser.add_argument("--extend-short", action="store_true", help="为匹配的 Earth 6596 主档追加短归属表缺少的地块")
    parser.add_argument("--repair-neutral", type=int, action="append", default=[], metavar="PROVINCE",
                        help="显式使用作者归属修复指定的中立地块，可重复传入")
    args = parser.parse_args()
    try:
        if any(province < 0 or province >= PROVINCE_COUNT for province in args.repair_neutral):
            raise ValueError(f"地块编号须介于 0 至 {PROVINCE_COUNT - 1}")
        roots = []
        for directory in args.scenarios:
            root = directory.resolve(strict=True)
            if not root.is_dir() or root.parts[-3:] != ("map", "Earth", "scenarios"):
                raise ValueError(f"不是 map/Earth/scenarios 目录：{directory}")
            if root not in roots:
                roots.append(root)
        with zipfile.ZipFile(args.source) as archive:
            members = zip_members(archive)
            tags, donors, donor_bytes = owner_source(archive, members)
            plans = [plan_install(root, tags, donors, donor_bytes, args.extend_short, args.repair_neutral)
                     for root in roots]
            for root, plan in zip(roots, plans):
                apply_install(root, archive, members, plan)
    except (OSError, ValueError, zipfile.BadZipFile) as exc:
        parser.exit(1, f"安装失败：{exc}\n")


if __name__ == "__main__":
    main()
