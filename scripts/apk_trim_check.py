#!/usr/bin/env python3
"""APK 无用资源（A 类）精简清单的核对与本地精简验证。

用法：
  python3 -B scripts/apk_trim_check.py APK                      只统计清单中有哪些在 APK 里、合计字节，并核对引用
  python3 -B scripts/apk_trim_check.py APK --apply 输出.apk      另外输出精简后的 APK（仅本地核验，不签名、不发布）

核对内容：
  (a) 清单文件在 APK 里的数量与未压缩字节；
  (b) 清单文件名不得出现在任何 DEX 字符串里（含作为路径尾部或被拼接的完整文件名）；
  (c) 精简结果：*.assets.tsv 列出的文件全部存在且字节数、CRC32 一致；
      游戏实际选用的地图瓦片目录（AoC2_4x，layout 与 DEX 常量一致）的瓦片网格完整；
      DEX 中全部以 assets 路径形式出现的字符串常量，精简前存在的，精简后仍存在。
"""
import argparse
import re
import struct
import sys
import zlib
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_LIST = ROOT / "data" / "apk_trim_v1.txt"
BG = "assets/map/backgrounds/"
TILE = re.compile(r"^(\d+)_(\d+)_(\d+)\.jpg$")
# 已人工核实的 DEX 引用：这些路径只出现在不会读取 APK 内置副本的代码里
EXEMPT = {
    "assets/ZetvlUniverse/interface/colorful_Example.json": "InterfaceManager 只用 Files.local 检查，缺失时由代码写出示例，不读 APK 内置副本",
    "assets/ZetvlUniverse/interface/main_Example.json": "同上",
    "assets/ZetvlUniverse/interface/textures_Example.json": "同上",
    "assets/frontline/opening_resource_regions.json": "只有无任何调用者的死类 RegionalResources279（v399s6j 起已不在 DEX 里）",
}
# 游戏会枚举目录（FileHandle.list）或按国家标签/文件名整体读取的目录：删除清单不得含其下任何文件。
# 来源：ScenarioStudioExport.SHARED_MEDIA 导出制作台时枚举整个目录；CFG_Zetvl.loadBG 枚举 UI/bg；
# Focuses_Image 枚举 gfx/goals；Menu_ProvinceBuffIcons 枚举 UI/events；TerrainTypesManager 枚举 game/terrain_types；
# game/civilizations_informations 按国家标签读取（标签 o 真实存在，文件 o 不能删）；ScenarioGeneration399s 枚举 map/*/scenarios。
ENUMERATED_DIRS = (
    "game/leaders/", "game/leadersIMG/", "gfx/events/", "UI/events/", "frontline/focuses/", "frontline/focus392/",
    "UI/bg/", "gfx/goals/", "game/terrain_types/", "game/civilizations_informations/", "game/civilizations/",
    "music/", "map/Earth/scenarios/", "sounds/",
)
# 游戏代码用这些顶层目录名拼接资源路径，据此识别“assets 路径形式”的字符串
ASSET_EXT = (".png", ".jpg", ".json", ".tsv", ".txt", ".ogg", ".mp3", ".wav", ".ttf", ".otf", ".properties",
             ".atlas", ".glsl", ".bin", ".dat", ".idx", ".ico", ".html", ".csv", ".fnt", ".rl", ".vert", ".frag")


def read_list(path):
    rows = []
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            rows.append(line)
    return rows


def mutf8(raw):
    try:
        return raw.decode("utf-8")
    except UnicodeDecodeError:
        return raw.decode("utf-8", "replace")


def dex_strings(data):
    """解析 DEX 的 string_ids，返回全部字符串。"""
    size, off = struct.unpack_from("<II", data, 0x38)
    out = []
    for i in range(size):
        (pos,) = struct.unpack_from("<I", data, off + 4 * i)
        while data[pos] & 0x80:  # 跳过 uleb128 的 utf16 长度
            pos += 1
        pos += 1
        end = data.index(b"\0", pos)
        out.append(mutf8(data[pos:end]))
    return out


def all_dex_strings(zf):
    strings = set()
    for name in zf.namelist():
        if re.fullmatch(r"classes\d*\.dex", name):
            strings.update(dex_strings(zf.read(name)))
    return strings


def asset_like(s):
    if not s or len(s) > 200 or "\n" in s or " " in s or s.startswith(("L", "(")) and ";" in s:
        return False
    if "%" in s or s.startswith(("/", ".")) or "://" in s:
        return False
    return "/" in s and (s.endswith(ASSET_EXT) or s.endswith("/")) or (s.endswith(ASSET_EXT) and "/" not in s and len(s) > 4)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("apk")
    ap.add_argument("--list", default=str(DEFAULT_LIST), help="删除清单，默认 data/apk_trim_v1.txt")
    ap.add_argument("--apply", metavar="OUT", help="输出精简后的 APK（仅本地核验，不签名、不发布）")
    args = ap.parse_args()

    trim = read_list(args.list)
    problems = []

    def fail(msg):
        problems.append(msg)
        print("失败：" + msg)

    with ZipFile(args.apk) as zf:
        infos = {i.filename: i for i in zf.infolist()}
        present = [p for p in trim if p in infos]
        absent = [p for p in trim if p not in infos]
        total = sum(infos[p].file_size for p in present)
        comp = sum(infos[p].compress_size for p in present)
        print("(a) 清单 %d 项，APK 内存在 %d 项，未压缩合计 %d 字节（%.2f MiB），压缩后 %d 字节；不在 APK 内 %d 项"
              % (len(trim), len(present), total, total / 1048576, comp, len(absent)))
        for p in absent[:10]:
            print("    不在 APK：" + p)

        for p in trim:
            for d in ENUMERATED_DIRS:
                if p.startswith("assets/" + d):
                    fail("清单文件位于会被枚举或按标签读取的目录 %s：%s" % (d, p))
        print("(b0) 清单不含任何被枚举目录（%d 个）下的文件：%s" % (len(ENUMERATED_DIRS), "通过" if not problems else "有失败"))

        strings = all_dex_strings(zf)
        print("(b) DEX 字符串 %d 条" % len(strings))
        exempt = 0
        for p in present:
            base = p.rsplit("/", 1)[-1]
            rel = p[len("assets/"):]
            if TILE.match(base) or len(base) < 4:  # 短名只认完整相对路径或 “/名” 结尾，避免误报
                hits = [s for s in strings if rel in s or s.endswith("/" + base)]
            else:  # 文件名前后不能紧挨字母数字下划线，避免 clausewitz_logo.png 误撞 logo.png
                pattern = re.compile(r"(?<![A-Za-z0-9_])" + re.escape(base) + r"(?![A-Za-z0-9])")
                hits = [s for s in strings if len(s) < 300 and (rel in s or pattern.search(s))]
            if hits and p in EXEMPT:
                exempt += 1
                print("    已核实的豁免：%s（%s）" % (p, EXEMPT[p]))
            elif hits:
                fail("清单文件仍被 DEX 字符串引用：%s <- %r" % (p, hits[0]))
        print("    清单文件名引用检查：%s（豁免 %d 项）" % ("通过" if not problems else "有失败", exempt))

        # 精简前后的文件集合
        kept = {n: i for n, i in infos.items() if n not in set(trim)}
        before_dirs = {n.rsplit("/", 1)[0] + "/" for n in infos if "/" in n}
        after_dirs = {n.rsplit("/", 1)[0] + "/" for n in kept if "/" in n}

        # (c1) assets.tsv 清单
        tsv_count = 0
        for name in sorted(kept):
            if name.startswith(BG) and name.endswith(".assets.tsv"):
                base = name[: name.rindex("/") + 1]
                lines = zf.read(name).decode("utf-8").splitlines()
                if lines[0].split("\t") != ["path", "bytes", "crc32"]:
                    fail("清单表头异常：" + name)
                    continue
                for line in lines[1:]:
                    rel, size, crc = line.split("\t")
                    member = base + rel
                    tsv_count += 1
                    if member not in kept:
                        fail("%s 列出的文件缺失：%s" % (name, member))
                        continue
                    info = kept[member]
                    if info.file_size != int(size) or "%08x" % info.CRC != crc.lower():
                        fail("%s 列出的文件字节或 CRC32 不符：%s" % (name, member))
        print("(c1) assets.tsv 清单共 %d 项，核对存在、字节、CRC32" % tsv_count)

        # (c2) 游戏实际选用的瓦片目录
        constants = {s for s in strings if re.fullmatch(r"\d+ \d+ \d+ \d+", s)}
        chosen = None
        for d, layout_const in (("AoC2_4x", "17760 10400 168 8"), ("AoC2_3D", "13320 7800 224 8"), ("AoC2_HD", "8880 5200 320 8")):
            lay = BG + d + "/layout.txt"
            if lay in kept and zf.read(lay).decode("utf-8").strip() == layout_const:
                if layout_const not in constants:
                    fail("DEX 里没有布局常量 " + layout_const)
                chosen = (d, lay)
                break
        if chosen is None:
            fail("没有任何 layout.txt 与 DEX 布局常量匹配，地图瓦片无从读取")
        else:
            d = chosen[0]
            tiles = [tuple(map(int, m.groups())) for n in kept if n.startswith(BG + d + "/")
                     for m in [TILE.match(n.rsplit("/", 1)[-1])] if m]
            sides = {t[0] for t in tiles}
            mx = max(t[1] for t in tiles) if tiles else -1
            my = max(t[2] for t in tiles) if tiles else -1
            want = {(s, x, y) for s in range(2) for x in range(mx + 1) for y in range(my + 1)}
            if set(tiles) != want or sides != {0, 1}:
                fail("%s 瓦片网格不完整：现有 %d，应有 %d" % (d, len(set(tiles)), len(want)))
            print("(c2) 地图选用 %s（优先级最高且布局匹配）：瓦片 %d 个，网格 2x%dx%d 完整" % (d, len(tiles), mx + 1, my + 1))
            others = [x for x in ("AoC2_4x", "AoC2_3D", "AoC2_HD") if x != d and BG + x + "/layout.txt" in kept]
            for x in others:
                n = sum(1 for k in kept if k.startswith(BG + x + "/") and TILE.match(k.rsplit("/", 1)[-1]))
                print("     %s/layout.txt 保留，瓦片 %d 个（%s）" % (x, n, "不会被读取：优先级低于 " + d if x != "AoC2_4x" else "优先级更高"))
                if x == "AoC2_4x":
                    fail("存在优先级更高的 AoC2_4x，但已按其校验失败")

        # (c3) DEX 的 assets 路径常量
        checked = lost = 0
        for s in sorted(strings):
            if not asset_like(s):
                continue
            member = "assets/" + s
            if s.endswith("/"):
                existed = member in before_dirs
                exists_now = member in after_dirs
            else:
                existed = member in infos
                exists_now = member in kept
            if existed and member in EXEMPT:
                continue
            if existed:
                checked += 1
                if not exists_now:
                    lost += 1
                    fail("DEX 路径常量精简后消失：" + s)
        print("(c3) DEX 路径形式常量中精简前存在的 %d 条，精简后消失 %d 条" % (checked, lost))

        if args.apply:
            out = Path(args.apply)
            drop = set(trim)
            with ZipFile(out, "w") as zo:
                for info in zf.infolist():
                    if info.filename in drop:
                        continue
                    zo.writestr(info, zf.read(info.filename), compress_type=info.compress_type)
            print("已输出精简 APK（未签名，仅供本地核验）：%s，%d 字节" % (out, out.stat().st_size))

    if problems:
        print("结论：核验未通过，%d 项问题" % len(problems))
        return 1
    print("结论：核验通过")
    return 0


if __name__ == "__main__":
    sys.exit(main())
