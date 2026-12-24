#!/usr/bin/env python3
"""由 data/apk_dedupe_v1.tsv 生成 src/v399s6l-alias/AssetAlias400s6l.java（资源路径别名表）。

用法：
  python3 -B scripts/gen_asset_alias.py            重新生成 Java 源
  python3 -B scripts/gen_asset_alias.py --check    只核对已提交的 Java 源与清单一致（不一致返回 1）

别名表以紧凑字符串常量编进 DEX（格式见 apk_dedupe_check.encode_table）：
  D<相对路径>\\t<规范密度序号><被删密度序号…>   表示 UI/<密度>/<相对路径> 改写为 UI/<规范密度>/<相对路径>（密度序号 0..4 = H、XH、XXH、XXXH、XXXXH）
  P<被删路径>\\t<规范路径>                       绝对路径记录
记录之间用换行分隔，每个字符串常量只放整行并控制在约 30000 个字符内（远小于 javac 的 65535 字节常量上限）。
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import apk_dedupe_check as D  # noqa: E402

OUT = D.ROOT / "src" / "v399s6l-alias" / "AssetAlias400s6l.java"
CHUNK = 30000

TEMPLATE = '''package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;

/**
 * v399s6l：资源路径别名表。游戏按多个路径读取内容完全相同的文件（UI/H、XH、XXH、XXXH、XXXXH 五套密度图中内容相同的图，
 * UI/events/nuclear_event 与 gfx/events/nuclear_event 的核爆图，UI/menumain.png 与 UI/bg/load_1.png），
 * 重复副本可以从 APK 删除，只保留规范路径。com.badlogic.gdx.backends.android.DefaultAndroidFiles 的 internal(String) 与
 * getFileHandle(String, FileType)（仅 Internal 类型）在最前面调用 {@link #map(String)}：请求路径在表里就改成规范路径，
 * 不在表里（含 null、空串、任何其它路径）原样返回，所以未删除重复文件的 APK 也一样能读到同样内容（规范路径始终保留）。
 *
 * 本文件由 scripts/gen_asset_alias.py 依据 data/apk_dedupe_v1.tsv 生成，请勿手改。共 @COUNT@ 项。
 * 全部状态都是本类的静态只读表（首次使用时随类初始化解析为 HashMap，只读，线程安全），不新增任何存档字段，不可序列化。
 * 解析对格式错误的记录一律跳过，绝不抛异常（类初始化失败会让所有资源读取失败）。
 */
public final class AssetAlias400s6l {
    private AssetAlias400s6l() {}

    /** 密度目录，序号 0..4 对应表里 D 记录的数字。 */
    private static final String[] DENSITY = {"H", "XH", "XXH", "XXXH", "XXXXH"};

    /**
     * 紧凑别名表：每个元素是若干整行记录，行以换行分隔。
     * D 记录 = "D" + 相对路径 + "\\t" + 规范密度序号 + 被删密度序号…，表示 UI/&lt;密度&gt;/&lt;相对路径&gt; 改写到 UI/&lt;规范密度&gt;/&lt;相对路径&gt;；
     * P 记录 = "P" + 被删路径 + "\\t" + 规范路径。
     */
    private static final String[] TABLE = {
@TABLE@
    };

    private static final HashMap<String, String> MAP = parse(TABLE);

    /** 请求路径在表中则返回规范路径，否则（含 null、空串）原样返回。O(1)。 */
    public static String map(String path) {
        if (path == null) {
            return null;
        }
        String to = MAP.get(path);
        return to == null ? path : to;
    }

    /** 表项数（供测试与日志核对）。 */
    static int size() {
        return MAP.size();
    }

    /** 解析紧凑表；格式错误的记录跳过，永不抛异常。包内可见，供 JVM 测试直接使用。 */
    static HashMap<String, String> parse(String[] chunks) {
        HashMap<String, String> out = new HashMap<String, String>(2048);
        if (chunks == null) {
            return out;
        }
        for (String chunk : chunks) {
            if (chunk == null) {
                continue;
            }
            int from = 0;
            int length = chunk.length();
            while (from < length) {
                int end = chunk.indexOf('\\n', from);
                if (end < 0) {
                    end = length;
                }
                try {
                    record(out, chunk, from, end);
                } catch (RuntimeException ignored) {
                    // 坏记录跳过
                }
                from = end + 1;
            }
        }
        return out;
    }

    private static void record(HashMap<String, String> out, String text, int from, int end) {
        int tab = text.indexOf('\\t', from);
        if (end - from < 4 || tab < 0 || tab >= end) {
            return;
        }
        char kind = text.charAt(from);
        String left = text.substring(from + 1, tab);
        String right = text.substring(tab + 1, end);
        if (left.length() == 0 || right.length() == 0) {
            return;
        }
        if (kind == 'P') {
            out.put(left, right);
        } else if (kind == 'D') {
            int canon = right.charAt(0) - '0';
            if (canon < 0 || canon >= DENSITY.length) {
                return;
            }
            String target = "UI/" + DENSITY[canon] + "/" + left;
            for (int i = 1; i < right.length(); i++) {
                int d = right.charAt(i) - '0';
                if (d >= 0 && d < DENSITY.length && d != canon) {
                    out.put("UI/" + DENSITY[d] + "/" + left, target);
                }
            }
        }
    }
}
'''


def java_literal(text):
    out = []
    for ch in text:
        if ch == "\n":
            out.append("\\n")
        elif ch == "\t":
            out.append("\\t")
        elif ch == '"':
            out.append('\\"')
        elif ch == "\\":
            out.append("\\\\")
        elif 0x20 <= ord(ch) < 0x7F:
            out.append(ch)
        else:
            out.append("\\u%04x" % ord(ch))
    return '"' + "".join(out) + '"'


def render():
    pairs = D.read_tsv(D.DEFAULT_TSV)
    recs = D.encode_table(pairs)
    chunks, cur = [], ""
    for rec in recs:
        if cur and len(cur) + len(rec) + 1 > CHUNK:
            chunks.append(cur)
            cur = ""
        cur += rec + "\n"
    if cur:
        chunks.append(cur)
    body = ",\n".join("        " + java_literal(c) for c in chunks)
    return TEMPLATE.replace("@COUNT@", str(len(pairs))).replace("@TABLE@", body)


def main():
    text = render()
    if "--check" in sys.argv:
        if not OUT.is_file() or OUT.read_text(encoding="utf-8") != text:
            print("失败：%s 与 data/apk_dedupe_v1.tsv 不一致，请运行 scripts/gen_asset_alias.py" % OUT)
            return 1
        print("别名表源码与清单一致")
        return 0
    OUT.write_text(text, encoding="utf-8")
    print("已生成", OUT)
    return 0


if __name__ == "__main__":
    sys.exit(main())
