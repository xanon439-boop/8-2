package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v399s6g：剧本编辑器“省份归属”页批量核心操作（全部领土设为核心、清除失地核心、撤销上次批量核心）。
 *
 * 同时维护 Province.getCore()（运行期核心容器）与 CFG.province_Cores_GameData（剧本保存核心容器），
 * 与原版核心编辑页 Menu_CreateScenario_Cores_SetUp 的增删顺序一致。
 * 所有字段与方法均为 static，不改动存档类字段，不实现序列化。
 */
final class CoreBatch400 {
    private static final int OP_NONE = 0;
    private static final int OP_CLAIM = 1;
    private static final int OP_DROP = 2;

    /** 上次批量核心操作的撤销快照：目标国家、操作类型、受影响省号列表。 */
    private static int lastCiv = -1;
    private static int lastOp = OP_NONE;
    private static int[] lastProvs;

    private CoreBatch400() {}

    /** 为单个省添加 civ 核心（同步写入 Province_Core 与 CFG.province_Cores_GameData）。 */
    private static boolean addCore(int pid, Province p, int civ) {
        p.uiEnsureCoreContainer();
        Province_Core core = p.getCore();
        if (core == null || core.getHaveACore(civ)) return false;
        core.addNewCore(civ, Game_Calendar.TURN_ID);
        if (CFG.province_Cores_GameData != null) {
            CFG.province_Cores_GameData.addCore(pid, civ, Province_CoreType.CoreArea);
        }
        return true;
    }

    /** 移除单个省上的 civ 核心（照原版核心页顺序同步更新 Province_Core 与 CFG.province_Cores_GameData）。 */
    private static boolean removeCore(int pid, Province p, int civ) {
        Province_Core core = p.getCore();
        if (core == null || !core.getHaveACore(civ)) return false;
        core.removeCore(civ);
        if (CFG.province_Cores_GameData != null) {
            CFG.province_Cores_GameData.removeCore(pid, civ);
            if (core.getCivsSize() > 0) {
                int firstCiv = core.getCivID(0);
                int perc = (int) (CFG.province_Cores_GameData.getPercOfPop(pid, firstCiv) * 100f);
                Province_CoreType firstType = core.getCoreType(0);
                CFG.province_Cores_GameData.updatePercOfPopulation(pid, firstCiv, perc, firstType);
            }
        }
        return true;
    }

    private static int[] toIntArray(List<Integer> list) {
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i).intValue();
        }
        return out;
    }

    /** 将 civ 当前拥有的每个陆地省设为核心；记录撤销快照并提示新增数。 */
    static int claimAll(int civ) {
        try {
            if (CFG.game == null || civ < 1 || civ >= CFG.game.getCivsSize()) {
                AssignTools400.note("请先选择国家");
                return 0;
            }
            Civilization c = CFG.game.getCiv(civ);
            if (c == null) {
                AssignTools400.note("请先选择国家");
                return 0;
            }
            int provSize = CFG.game.getProvincesSize();
            int num = c.getNumOfProvinces();
            ArrayList<Integer> changed = new ArrayList<Integer>();
            for (int i = 0; i < num; i++) {
                int pid = c.getProvinceID(i);
                if (pid < 0 || pid >= provSize) continue;
                Province p = CFG.game.getProvince(pid);
                if (p == null || p.getSeaProvince()) continue;
                if (addCore(pid, p, civ)) {
                    changed.add(Integer.valueOf(pid));
                }
            }
            int count = changed.size();
            if (count > 0) {
                lastCiv = civ;
                lastOp = OP_CLAIM;
                lastProvs = toIntArray(changed);
            }
            AssignTools400.note("已为 " + count + " 个省添加核心");
            AssignTools400.redraw();
            return count;
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
            return 0;
        }
    }

    /** 遍历所有陆地省，清除归属不是 civ 但仍带有 civ 核心的省核心；记录撤销快照并提示移除数。 */
    static int dropLost(int civ) {
        try {
            if (CFG.game == null || civ < 1 || civ >= CFG.game.getCivsSize()) {
                AssignTools400.note("请先选择国家");
                return 0;
            }
            int provSize = CFG.game.getProvincesSize();
            ArrayList<Integer> changed = new ArrayList<Integer>();
            for (int pid = 0; pid < provSize; pid++) {
                Province p = CFG.game.getProvince(pid);
                if (p == null || p.getSeaProvince()) continue;
                if (p.getCivID() == civ) continue;
                if (removeCore(pid, p, civ)) {
                    changed.add(Integer.valueOf(pid));
                }
            }
            int count = changed.size();
            if (count > 0) {
                lastCiv = civ;
                lastOp = OP_DROP;
                lastProvs = toIntArray(changed);
            }
            AssignTools400.note("已移除 " + count + " 个失地核心");
            AssignTools400.redraw();
            return count;
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
            return 0;
        }
    }

    /** 撤销最近一次批量核心操作（加回被清除的核心或删掉刚添加的核心）。 */
    static boolean undoLast() {
        try {
            if (CFG.game == null || lastProvs == null || lastProvs.length == 0
                    || lastCiv < 1 || lastOp == OP_NONE) {
                AssignTools400.note("没有可撤销的批量核心操作");
                return false;
            }
            int[] provs = lastProvs;
            int civ = lastCiv;
            int op = lastOp;
            lastProvs = null;
            lastCiv = -1;
            lastOp = OP_NONE;

            int provSize = CFG.game.getProvincesSize();
            int restored = 0;
            for (int i = 0; i < provs.length; i++) {
                int pid = provs[i];
                if (pid < 0 || pid >= provSize) continue;
                Province p = CFG.game.getProvince(pid);
                if (p == null || p.getSeaProvince()) continue;
                boolean ok = (op == OP_CLAIM) ? removeCore(pid, p, civ) : addCore(pid, p, civ);
                if (ok) restored++;
            }
            AssignTools400.note("已撤销上次批量核心（" + restored + " 个省）");
            AssignTools400.redraw();
            return true;
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
            return false;
        }
    }
}
