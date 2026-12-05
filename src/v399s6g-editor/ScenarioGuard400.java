package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v399s6g：剧本保存前体检（空剧本名、零省国家、缺首都、首都归属错位）。
 *
 * issues() 为离线纯函数，不依赖任何游戏类；show() / beforeSave() 使用 OrderMenu 展示结果，
 * 任何运行时异常均捕获记日志并回落原版保存流程。所有成员均为 static，不改动存档类字段。
 */
final class ScenarioGuard400 {
    static final int MAX_ISSUES = 30;

    private ScenarioGuard400() {}

    /**
     * 纯函数体检：逐项检查剧本名与各国家（i >= 1）的省份数、首都编号及首都所在省归属。
     * 最多返回 MAX_ISSUES（30）条问题，超出时追加一行“……另有 N 项”。
     */
    static List<String> issues(
            int civCount,
            int[] provinceCount,
            int[] capital,
            int[] capitalOwner,
            String scenarioName) {
        ArrayList<String> out = new ArrayList<String>();
        int overflow = 0;

        if (scenarioName == null || scenarioName.trim().isEmpty()) {
            out.add("剧本名称为空");
        }

        int n = Math.max(0, civCount);
        for (int i = 1; i < n; i++) {
            int pCount = (provinceCount != null && i < provinceCount.length) ? provinceCount[i] : 0;
            int cap = (capital != null && i < capital.length) ? capital[i] : -1;
            int owner = (capitalOwner != null && i < capitalOwner.length) ? capitalOwner[i] : -1;

            String msg = null;
            if (pCount <= 0) {
                msg = "#" + i + " 没有任何省份";
            } else if (cap < 0) {
                msg = "#" + i + " 没有首都";
            } else if (owner != i) {
                msg = "#" + i + " 的首都不在本国领土内";
            }

            if (msg != null) {
                if (out.size() < MAX_ISSUES) {
                    out.add(msg);
                } else {
                    overflow++;
                }
            }
        }

        if (overflow > 0) {
            out.add("……另有 " + overflow + " 项");
        }
        return out;
    }

    /** 从“#编号 ...”格式的问题文本中解析国家编号，无法解析返回 -1。 */
    private static int parseCivId(String line) {
        if (line == null || line.length() < 2 || line.charAt(0) != '#') return -1;
        int end = 1;
        while (end < line.length()) {
            char ch = line.charAt(end);
            if (ch < '0' || ch > '9') break;
            end++;
        }
        if (end <= 1) return -1;
        try {
            return Integer.parseInt(line.substring(1, end));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /** 将地图居中到指定国家的首都（无有效首都时取第一省）。 */
    private static void centerToCiv(int civ) {
        try {
            if (CFG.game == null || CFG.map == null || civ < 1 || civ >= CFG.game.getCivsSize()) {
                return;
            }
            Civilization c = CFG.game.getCiv(civ);
            if (c == null) return;
            int provSize = CFG.game.getProvincesSize();
            int target = c.getCapitalProvinceID();
            if (target < 0 || target >= provSize) {
                target = c.getNumOfProvinces() > 0 ? c.getProvinceID(0) : -1;
            }
            if (target >= 0 && target < provSize) {
                CFG.map.getMapCoordinates().centerToProvinceID(target);
                AssignTools400.redraw();
            }
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
        }
    }

    /**
     * 执行剧本体检并用 OrderMenu 列出问题。
     * 无问题时提示“体检通过”并执行 onSave（可为 null）；
     * 有问题时顶部提供“仍然保存”（若 onSave 非空）与“返回修改”，点击问题行可定位到对应国家。
     */
    static void show(final Runnable onSave) {
        try {
            if (CFG.game == null) {
                if (onSave != null) onSave.run();
                return;
            }
            int civCount = CFG.game.getCivsSize();
            int provSize = CFG.game.getProvincesSize();
            int[] pCount = new int[civCount];
            int[] cap = new int[civCount];
            int[] capOwner = new int[civCount];
            String[] names = new String[civCount];

            for (int i = 1; i < civCount; i++) {
                Civilization c = CFG.game.getCiv(i);
                if (c == null) {
                    cap[i] = -1;
                    capOwner[i] = -1;
                    names[i] = "#" + i;
                    continue;
                }
                pCount[i] = c.getNumOfProvinces();
                int cp = c.getCapitalProvinceID();
                cap[i] = cp;
                if (cp >= 0 && cp < provSize) {
                    Province p = CFG.game.getProvince(cp);
                    capOwner[i] = p != null ? p.getCivID() : -1;
                } else {
                    capOwner[i] = -1;
                }
                String n = c.getCivName();
                names[i] = (n != null && !n.isEmpty()) ? ("国家 " + n + "/#" + i) : ("国家 #" + i);
            }

            List<String> raw = issues(civCount, pCount, cap, capOwner, CFG.CREATE_SCENARIO_NAME);
            if (raw.isEmpty()) {
                AssignTools400.note("体检通过");
                if (onSave != null) onSave.run();
                return;
            }

            final ArrayList<String> rows = new ArrayList<String>();
            final ArrayList<Integer> rowCivs = new ArrayList<Integer>();
            final int saveRow;
            if (onSave != null) {
                saveRow = rows.size();
                rows.add("仍然保存");
                rowCivs.add(Integer.valueOf(-1));
            } else {
                saveRow = -1;
            }
            final int backRow = rows.size();
            rows.add("返回修改");
            rowCivs.add(Integer.valueOf(-1));

            for (int i = 0; i < raw.size(); i++) {
                String line = raw.get(i);
                int cid = parseCivId(line);
                if (cid >= 1 && cid < civCount) {
                    String prefix = "#" + cid;
                    rows.add(names[cid] + line.substring(prefix.length()));
                    rowCivs.add(Integer.valueOf(cid));
                } else {
                    rows.add(line);
                    rowCivs.add(Integer.valueOf(-1));
                }
            }

            OrderMenu.show("剧本体检", rows, new OrderMenu$Pick() {
                public void choose(int idx) {
                    try {
                        if (idx == saveRow && onSave != null) {
                            onSave.run();
                            return;
                        }
                        if (idx == backRow) {
                            return;
                        }
                        if (idx >= 0 && idx < rowCivs.size()) {
                            int cid = rowCivs.get(idx).intValue();
                            if (cid >= 1) {
                                centerToCiv(cid);
                            }
                        }
                    } catch (RuntimeException ex) {
                        AssignTools400.log(ex);
                    }
                }
            }, null);
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
            if (onSave != null) onSave.run();
        }
    }

    /**
     * 供 Menu_CreateScenario_Settings_Top.actionElement 保存分支调用。
     * 返回 true 表示已由体检接管保存流程；异常时返回 false 以回落原版保存弹窗。
     */
    static boolean beforeSave() {
        try {
            show(new Runnable() {
                public void run() {
                    CFG.setDialogType(Dialog.SAVE_SCENARIO);
                }
            });
            return true;
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
            return false;
        }
    }
}
