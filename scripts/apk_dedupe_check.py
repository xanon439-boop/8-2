#!/usr/bin/env python3
"""APK 重复资源（B 类）精简清单 v1 的生成、核对与本地精简验证。

背景：游戏用不同路径读取内容完全相同的文件（UI/H、XH、XXH、XXXH、XXXXH 五套密度图，UI/events/nuclear_event 与
gfx/events/nuclear_event，UI/menumain.png 与 UI/bg/load_1.png）。v399s6l 在 DefaultAndroidFiles 的 internal/getFileHandle
入口按别名表把“被删路径”改写成“规范路径”（见 src/v399s6l-alias），所以重复副本可以从 APK 删除，只留规范副本。

用法：
  python3 -B scripts/apk_dedupe_check.py APK --generate          按 APK 实算重复文件，写 data/apk_dedupe_v1.tsv 与 data/apk_dedupe_v1.txt
  python3 -B scripts/apk_dedupe_check.py APK                     核对清单（不改任何文件）
  python3 -B scripts/apk_dedupe_check.py APK --apply 输出.apk     另外输出精简后的 APK（先去掉 apk_trim_v1，再去掉本清单；仅本地核验，不签名、不发布）
  --dex classes.dex   用指定 DEX（如 release/v399s6l/classes.dex）代替 APK 内的 classes*.dex 取路径常量，并核对其中的别名表与清单一致

核对内容：
  (a) 清单每一对：被删路径与规范路径都在 APK 内，CRC32、大小一致且逐字节相同；
  (b) 规范路径不在任何删除清单（本清单的被删路径与 apk_trim_v1）里，也不是别的被删路径（不允许链式别名）；
  (c) 精简结果：原 APK 中不在 apk_trim_v1 里的每个文件，经别名改写后都能解析到仍存在的文件；
      DEX 中全部资源路径常量（精简前存在的）经别名改写后仍存在；每个被删路径经别名表都解析到存在的文件；
  (d) 若给出 DEX：其中的别名表解码后与清单逐项相同。
"""
import argparse
import re
import sys
import zlib
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(Path(__file__).resolve().parent))
import apk_trim_check as T  # noqa: E402

DEFAULT_TSV = ROOT / "data" / "apk_dedupe_v1.tsv"
DEFAULT_LIST = ROOT / "data" / "apk_dedupe_v1.txt"
DEFAULT_TRIM = ROOT / "data" / "apk_trim_v1.txt"
DENSITY = ("H", "XH", "XXH", "XXXH", "XXXXH")
A = "assets/"
# 精简后整个目录消失、但代码只把它当文件名前缀的 DEX 目录常量（已人工核实：Hoi4Hud 只拼出完整文件路径再 internal(...)，从不对目录本身 list/isDirectory/exists）。
# 这些目录下原有的文件都在别名表里，经改写后全部可读。
PREFIX_ONLY_DIRS = {
    "UI/XH/icons/": "Hoi4Hud 图标候选路径前缀（UI/<密度>/icons/ + 文件名）",
    "UI/XXXH/icons/": "同上",
}
# 别名表在 DEX 里的字符串记录（与 AssetAlias400s6l 的紧凑格式一致，由 gen_asset_alias.py 生成 Java 源）
UI_EVENTS_NUKE = A + "UI/events/nuclear_event/"
GFX_EVENTS_NUKE = A + "gfx/events/nuclear_event/"


def same_bytes(zf, a, b):
    ia, ib = zf.getinfo(a), zf.getinfo(b)
    return ia.file_size == ib.file_size and ia.CRC == ib.CRC and zf.read(a) == zf.read(b)


def generate(zf):
    """返回 [(组, 被删路径, 规范路径, 字节数)]，按 (组, 被删路径) 排序。"""
    infos = {i.filename: i for i in zf.infolist() if not i.filename.endswith("/")}
    rows = []
    # B1：五套密度图。每个相对路径下按内容分组，组内按 H、XH、XXH、XXXH、XXXXH 顺序取第一个存在的为规范副本。
    rels = {}
    for name in infos:
        parts = name.split("/", 3)
        if len(parts) == 4 and parts[0] == "assets" and parts[1] == "UI" and parts[2] in DENSITY:
            rels.setdefault(parts[3], []).append(parts[2])
    for rel in sorted(rels):
        groups = []  # [规范密度, 成员列表]
        for d in sorted(rels[rel], key=DENSITY.index):
            path = A + "UI/" + d + "/" + rel
            for g in groups:
                if same_bytes(zf, A + "UI/" + g[0] + "/" + rel, path):
                    g.append(d)
                    break
            else:
                groups.append([d])
        for g in groups:
            canon = A + "UI/" + g[0] + "/" + rel
            for d in g[1:]:
                path = A + "UI/" + d + "/" + rel
                rows.append(("B1", path, canon, infos[path].file_size))
    # B2：UI/events/nuclear_event 与 gfx/events/nuclear_event 同名同内容
    for name in sorted(infos):
        if name.startswith(UI_EVENTS_NUKE) and "/" not in name[len(UI_EVENTS_NUKE):]:
            canon = GFX_EVENTS_NUKE + name[len(UI_EVENTS_NUKE):]
            if canon in infos and same_bytes(zf, name, canon):
                rows.append(("B2", name, canon, infos[name].file_size))
    # B3：加载页第一张图与主菜单背景同内容
    if A + "UI/menumain.png" in infos and A + "UI/bg/load_1.png" in infos \
            and same_bytes(zf, A + "UI/menumain.png", A + "UI/bg/load_1.png"):
        rows.append(("B3", A + "UI/menumain.png", A + "UI/bg/load_1.png", infos[A + "UI/menumain.png"].file_size))
    return sorted(rows, key=lambda r: (r[0], r[1]))


def read_tsv(path):
    pairs = []
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            a, b = line.split("\t")
            pairs.append((a, b))
    return pairs


def group_of(pair):
    a = pair[0]
    if a.startswith(A + "UI/events/nuclear_event/"):
        return "B2"
    if a == A + "UI/menumain.png":
        return "B3"
    return "B1"


def write_outputs(rows, tsv_path, list_path):
    n = {g: [r for r in rows if r[0] == g] for g in ("B1", "B2", "B3")}
    size = {g: sum(r[3] for r in v) for g, v in n.items()}
    total = sum(size.values())
    tsv = ["# APK 重复资源别名清单 v1：被删路径<TAB>规范路径（APK 内完整路径，按 B1/B2/B3 分组、组内按路径排序）",
           "# 两者内容逐字节相同（CRC32、大小、逐字节比较均已核对）；规范路径始终保留，v399s6l 起游戏在读取入口把被删路径改写为规范路径。",
           "# 本文件即别名表的权威来源：src/v399s6l-alias/AssetAlias400s6l.java 由 scripts/gen_asset_alias.py 据此生成。"]
    tsv += [f"{r[1]}\t{r[2]}" for r in rows]
    tsv_path.write_text("\n".join(tsv) + "\n", encoding="utf-8")
    txt = ["# APK 重复资源删除清单 v1（B 类：内容相同、按不同路径被读取的文件）",
           f"# 每行一个 APK 内完整路径，按 B1/B2/B3 分组、组内按路径排序；共 {len(rows)} 个文件，未压缩 {total:,} 字节（{total / 1048576:.2f} MiB）。",
           "# 必须与 v399s6l 或更新的 DEX 配套使用：游戏在 DefaultAndroidFiles 读取入口把这些路径改写到规范副本（对应关系见 apk_dedupe_v1.tsv）。",
           "# 不得与旧版 DEX（v399s6k 及以前）配套，否则这些路径读不到文件。可与 apk_trim_v1.txt 叠加使用，两份清单互不重叠。",
           f"# 分组（文件数 / 未压缩字节）：",
           f"#  B1 五套密度图 {len(n['B1'])} / {size['B1']:,}：UI/{{XH,XXH,XXXH,XXXXH}} 下与 UI/H（或组内第一个存在的密度）内容相同的 png 与 sr 索引；",
           f"#     UI/XXH 多数与其它密度不同，只删确实相同的；各密度并非处处齐全，按实际存在与内容分组。",
           f"#  B2 核爆事件图 {len(n['B2'])} / {size['B2']:,}：UI/events/nuclear_event/{{nuclearExplosion1-5,secret}}.png，规范副本在 gfx/events/nuclear_event；",
           f"#     UI/events/nuclear_event/news_event_nuke.png 只在 UI/events 里，保留。",
           f"#  B3 主菜单背景 {len(n['B3'])} / {size['B3']:,}：UI/menumain.png，规范副本 UI/bg/load_1.png。"]
    txt += [r[1] for r in rows]
    list_path.write_text("\n".join(txt) + "\n", encoding="utf-8")
    print("已写入 %s、%s：B1 %d 个 %d 字节，B2 %d 个 %d 字节，B3 %d 个 %d 字节，合计 %d 个 %d 字节"
          % (tsv_path, list_path, len(n["B1"]), size["B1"], len(n["B2"]), size["B2"], len(n["B3"]), size["B3"],
             len(rows), total))


# ---------------------------------------------------------------- 别名表紧凑格式（与 Java 端一致）
def encode_table(pairs):
    """pairs 为 [(被删路径, 规范路径)]（带 assets/ 前缀）→ 记录列表（无 assets/ 前缀）。
    D 记录：D<相对路径>\t<规范密度序号><被删密度序号…>，表示 UI/<密度>/<相对路径> 的改写；其余为 P<被删>\t<规范> 绝对记录。"""
    dens = {}
    other = []
    for a, b in pairs:
        pa, pb = a[len(A):], b[len(A):]
        ma = re.fullmatch(r"UI/(H|XH|XXH|XXXH|XXXXH)/(.+)", pa)
        mb = re.fullmatch(r"UI/(H|XH|XXH|XXXH|XXXXH)/(.+)", pb)
        if ma and mb and ma.group(2) == mb.group(2):
            dens.setdefault((mb.group(2), DENSITY.index(mb.group(1))), []).append(DENSITY.index(ma.group(1)))
        else:
            other.append((pa, pb))
    recs = []
    for (rel, c), ds in sorted(dens.items()):
        recs.append("D" + rel + "\t" + str(c) + "".join(str(d) for d in sorted(ds)))
    for pa, pb in sorted(other):
        recs.append("P" + pa + "\t" + pb)
    return recs


def decode_table(text):
    """与 Java 端 parse 相同的解码，返回 {被删路径(无前缀): 规范路径(无前缀)}。"""
    out = {}
    for rec in text.split("\n"):
        if not rec or "\t" not in rec:
            continue
        head, body = rec[0], rec[1:]
        left, right = body.split("\t", 1)
        if head == "P":
            out[left] = right
        elif head == "D" and right:
            canon = "UI/" + DENSITY[int(right[0])] + "/" + left
            for ch in right[1:]:
                out["UI/" + DENSITY[int(ch)] + "/" + left] = canon
    return out


def dex_alias_table(dex_bytes):
    """从 DEX 字符串里找出别名表记录块（以 'D' 或 'P' 开头且含制表符与换行的长字符串）。"""
    out = {}
    for s in T.dex_strings(dex_bytes):
        if "\t" in s and "\n" in s and s[:1] in "DP" and len(s) > 40:
            out.update(decode_table(s))
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("apk")
    ap.add_argument("--list", default=str(DEFAULT_TSV), help="别名清单，默认 data/apk_dedupe_v1.tsv")
    ap.add_argument("--trim", default=str(DEFAULT_TRIM), help="已发布的精简清单，默认 data/apk_trim_v1.txt（--apply 时先套用）")
    ap.add_argument("--dex", help="用该 classes.dex 代替 APK 内的 DEX 取路径常量，并核对别名表")
    ap.add_argument("--generate", action="store_true", help="按 APK 实算并写出 data/apk_dedupe_v1.tsv 与 .txt")
    ap.add_argument("--apply", metavar="OUT", help="输出精简后的 APK（仅本地核验）")
    args = ap.parse_args()

    if args.generate:
        with ZipFile(args.apk) as zf:
            write_outputs(generate(zf), DEFAULT_TSV, DEFAULT_LIST)
        return 0

    pairs = read_tsv(args.list)
    trim = set(T.read_list(args.trim))
    problems = []

    def fail(msg):
        problems.append(msg)
        print("失败：" + msg)

    deleted = {a for a, _ in pairs}
    amap = dict(pairs)
    with ZipFile(args.apk) as zf:
        infos = {i.filename: i for i in zf.infolist()}
        # (a)
        total = 0
        bad = 0
        for a, b in pairs:
            if a not in infos or b not in infos:
                fail("清单路径不在 APK 内：%s -> %s" % (a, b))
                bad += 1
                continue
            if not same_bytes(zf, a, b):
                fail("清单两端内容不同：%s -> %s" % (a, b))
                bad += 1
            total += infos[a].file_size
        print("(a) 清单 %d 对，逐字节相同 %d 对，被删文件未压缩合计 %d 字节（%.2f MiB）"
              % (len(pairs), len(pairs) - bad, total, total / 1048576))
        if len(deleted) != len(pairs):
            fail("被删路径有重复")
        # (b)
        for a, b in pairs:
            if b in deleted:
                fail("规范路径本身也被删（链式别名）：" + b)
            if b in trim:
                fail("规范路径在 apk_trim_v1 删除清单里：" + b)
            if a in trim:
                fail("被删路径已在 apk_trim_v1 删除清单里（重复删除）：" + a)
        print("(b) 规范路径不在任何删除清单内、无链式别名：%s" % ("通过" if not problems else "有失败"))

        # (c) 精简结果
        gone = deleted | trim
        kept = {n for n in infos if n not in gone}

        def resolve(member):
            return amap.get(member, member)

        lost = 0
        for n in infos:
            if n in trim or n.endswith("/"):
                continue
            if resolve(n) not in kept:
                lost += 1
                fail("原 APK 文件精简后无法解析：%s -> %s" % (n, resolve(n)))
        print("(c1) 原 APK 中（扣除 apk_trim_v1）%d 个文件，改写后都解析到存在的文件：%s"
              % (sum(1 for n in infos if n not in trim and not n.endswith("/")), "通过" if lost == 0 else "有失败"))
        for a, b in pairs:
            if resolve(a) not in kept:
                fail("被删路径解析不到存在的文件：" + a)

        dex_data = Path(args.dex).read_bytes() if args.dex else None
        strings = set()
        if dex_data is not None:
            strings = set(T.dex_strings(dex_data))
            for name in zf.namelist():
                if re.fullmatch(r"classes([2-9]\d*)\.dex", name):
                    strings.update(T.dex_strings(zf.read(name)))
        else:
            strings = T.all_dex_strings(zf)
        dirs_after = {n.rsplit("/", 1)[0] + "/" for n in kept if "/" in n}
        dirs_before = {n.rsplit("/", 1)[0] + "/" for n in infos if "/" in n}
        checked = 0
        for s in sorted(strings):
            if not T.asset_like(s):
                continue
            member = A + s
            if s.endswith("/"):
                existed, now = member in dirs_before, member in dirs_after
                if existed and not now and s in PREFIX_ONLY_DIRS:
                    under = [n for n in infos if n.startswith(member) and not n.endswith("/") and n not in trim]
                    if all(resolve(n) in kept for n in under):
                        print("    目录前缀常量 %s 精简后目录本身消失，其下 %d 个文件都经别名改写可读（%s）"
                              % (s, len(under), PREFIX_ONLY_DIRS[s]))
                        now = True
            else:
                existed, now = member in infos, resolve(member) in kept
            if existed and member not in trim:
                checked += 1
                if not now:
                    fail("DEX 路径常量精简后消失：" + s)
        print("(c2) DEX 路径形式常量中精简前存在的 %d 条，改写后全部仍存在：%s" % (checked, "通过" if not problems else "有失败"))

        # (d)
        if dex_data is not None:
            table = dex_alias_table(dex_data)
            want = {a[len(A):]: b[len(A):] for a, b in pairs}
            if table != want:
                extra = sorted(set(table.items()) - set(want.items()))[:3]
                miss = sorted(set(want.items()) - set(table.items()))[:3]
                fail("DEX 别名表与清单不一致：DEX %d 项，清单 %d 项；多 %r，缺 %r" % (len(table), len(want), extra, miss))
            else:
                print("(d) DEX 别名表 %d 项与清单逐项一致" % len(table))

        if args.apply:
            out = Path(args.apply)
            with ZipFile(out, "w") as zo:
                for info in zf.infolist():
                    if info.filename in gone:
                        continue
                    zo.writestr(info, zf.read(info.filename), compress_type=info.compress_type)
            print("已输出精简 APK（先去 apk_trim_v1，再去本清单；未签名，仅供本地核验）：%s，%d 字节"
                  % (out, out.stat().st_size))

    if problems:
        print("结论：核验未通过，%d 项问题" % len(problems))
        return 1
    print("结论：核验通过")
    return 0


if __name__ == "__main__":
    sys.exit(main())
