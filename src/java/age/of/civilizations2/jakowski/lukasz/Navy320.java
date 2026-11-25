package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** v321b：KR 剧本开局船坞和舰船与 KR 一致。v320：按国家标签配置新开局海军，旧存档和没有配置的国家沿用原逻辑。 */
final class Navy320 {
    private Navy320() {}

    private static boolean loaded;
    private static final Map<String, JsonValue> COUNTRIES = new HashMap<String, JsonValue>();

    private static String readFile() {
        try {
            if (Gdx.files == null) return null;
            FileHandle f = Gdx.files.external("AoC2_Frontline/opening_navy.json");
            if (f != null && f.exists()) return f.readString("UTF-8");
        } catch (RuntimeException ex) {
            // 继续尝试安装包
        }
        try {
            if (Gdx.files == null) return null;
            FileHandle f = Gdx.files.internal("frontline/opening_navy.json");
            if (f != null && f.exists()) return f.readString("UTF-8");
        } catch (RuntimeException ex) {
            // 沿用原有开局
        }
        return null;
    }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            String text = readFile();
            if (text == null) return;
            JsonValue root = new JsonReader().parse(text);
            JsonValue list = root == null ? null : root.get("countries");
            if (list == null || !list.isObject()) return;
            for (JsonValue c = list.child(); c != null; c = c.next()) {
                if (c.name() != null && c.isObject()) COUNTRIES.put(c.name().toUpperCase(Locale.ROOT), c);
            }
        } catch (RuntimeException ex) {
            COUNTRIES.clear();
        }
    }

    private static boolean kaiserreich() {
        try {
            return "kaissreich".equals(CFG.game.getGameScenarios().getScenarioTag(CFG.game.getScenarioID()));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    static void opening(int civ, NavalRules$SavedState s) {
        try {
            load();
            if (s == null || CFG.game == null) return;
            String tag = CFG.game.getCiv(civ).getCivTag();
            int suffix = tag.indexOf('_');
            if (suffix >= 0) tag = tag.substring(0, suffix);
            tag = tag.toUpperCase(Locale.ROOT);
            JsonValue c = COUNTRIES.get(tag);
            if (s.reserve == null || s.reserve.length < 4 || s.lines == null || s.lines.length < 4) return;
            if (c == null) {
                // v321b：KR 剧本里表中没有的国家，KR 原版就没有海军和船坞，清零默认海军。
                if (kaiserreich()) {
                    Arrays.fill(s.reserve, 0);
                    Arrays.fill(s.lines, 0);
                    s.dockyards = 0;
                }
                return;
            }
            // v321b：开局船坞完全按 KR 数值，不再按港口数×4 截断；无港口国家仍为 0。
            int dockyards = NavalRules.countPorts(civ) > 0 ? Math.max(0, Math.min(60, c.getInt("dockyards", 0))) : 0;
            if (s.reserve == null || s.reserve.length < 4 || s.lines == null || s.lines.length < 4) return;
            JsonValue ships = c.get("ships");
            if (ships == null || !ships.isArray() || ships.size != 4) return;
            int[] reserve = new int[4];
            for (int k = 0; k < 4; k++) reserve[k] = Math.max(0, Math.min(200, ships.getInt(k)));
            int[] lines = new int[4];
            JsonValue requested = c.get("lines");
            if (dockyards > 0 && requested != null) {
                if (!requested.isArray() || requested.size != 4) return;
                long total = 0;
                for (int k = 0; k < 4; k++) {
                    lines[k] = Math.max(0, requested.getInt(k));
                    total += lines[k];
                }
                if (total > dockyards) {
                    for (int k = 0; k < 4; k++) lines[k] = (int) Math.floor(lines[k] * ((double) dockyards / total));
                }
                long used = 0;
                for (int n : lines) used += n;
                for (int k = 3; k >= 0 && used > dockyards; k--) {
                    while (lines[k] > 0 && used > dockyards) {
                        lines[k]--;
                        used--;
                    }
                }
            } else if (dockyards > 0) {
                lines[0] = Math.max(1, dockyards / 2);
                lines[3] = dockyards - lines[0];
            }
            long total = 0;
            boolean valid = true;
            for (int n : lines) {
                if (n < 0) valid = false;
                total += n;
            }
            if (!valid || total > dockyards) {
                Arrays.fill(lines, 0);
                try {
                    SystemEvents.log("开局海军生产线无效：" + tag + "，原始配置 " + c.toString() + "，已清空生产线");
                } catch (RuntimeException ignored) {
                    // 日志失败不影响开局
                }
            }
            // 全部解析和校验完成后再提交，读取中途异常不改变原状态。
            System.arraycopy(reserve, 0, s.reserve, 0, 4);
            System.arraycopy(lines, 0, s.lines, 0, 4);
            s.dockyards = dockyards;
        } catch (RuntimeException ex) {
            // 配置失败时保留原有开局
        }
    }
}
