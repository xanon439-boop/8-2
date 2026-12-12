package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/** 编辑器批量核心操作。快照仅在当前编辑会话持有，不改变剧本序列化格式。 */
final class CoreBatch400 {
    private static List<CoreBatch400> last = new ArrayList<CoreBatch400>();

    private final int pid;
    private final int[] civs;
    private final int[] turns;
    private final Province_CoreType[] types;
    private final int[] ownership;
    private final Province_Cores_Provinces_GameData row;
    private final ArrayList<Province_Cores_Civs_GameData> saved = new ArrayList<Province_Cores_Civs_GameData>();

    private static Province_Cores_Provinces_GameData findRow(int pid) {
        for (Object item : CFG.province_Cores_GameData.lProvinces) {
            Province_Cores_Provinces_GameData row = (Province_Cores_Provinces_GameData) item;
            if (row.iProvinceID == pid) return row;
        }
        return null;
    }

    /** 读入剧本时，buildProvinceCore 已预建属主核心，显式类型优先。 */
    static void loadCore(Province_Core core, int civ, int turn, Province_CoreType type) {
        int index = core.getCivIndex(civ);
        if (index < 0) core.addNewCore(civ, turn, type);
        else core.setCoreType(index, type);
    }

    /** 单省与刷子共用。所点核心的文明不一定是属主，不经人口百分比换算。 */
    static void setType(int pid, int index, Province_CoreType type) {
        Province_Core core = CFG.game.getProvince(pid).getCore();
        int civ = core.getCivID(index);
        resetHistory();
        core.setCoreType(index, type);
        Province_Cores_Provinces_GameData row = findRow(pid);
        if (row != null) {
            for (Object item : row.lCores) {
                Province_Cores_Civs_GameData c = (Province_Cores_Civs_GameData) item;
                if (c.iCivID == civ) {
                    c.Type = type;
                    return;
                }
            }
        }
        // 仅有默认属主核心时，剧本可以没有显式记录。
        CFG.province_Cores_GameData.addCore(pid, civ, type);
    }

    static void resetHistory() {
        last.clear();
    }

    /** 数据层增删核心会重分配其他文明占比，必须同时保存整省两份有序状态。 */
    private CoreBatch400(int pid, Province_Core core) {
        this.pid = pid;
        int n = core.getCivsSize();
        civs = new int[n];
        turns = new int[n];
        types = new Province_CoreType[n];
        for (int i = 0; i < n; i++) {
            civs[i] = core.getCivID(i);
            turns[i] = core.getSinceTurnID(i);
            types[i] = core.getCoreType(i);
        }
        // removeCore 同时删除归属计时，完整快照也要包含此表。
        ownership = new int[core.getOwnership_CivsSize() * 2];
        for (int i = 0; i < ownership.length; i += 2) {
            ownership[i] = core.getOwnership_CivID(i / 2);
            ownership[i + 1] = core.getOwnership_NumOfTurns(i / 2);
        }
        row = findRow(pid);
        if (row != null) {
            for (Object item : row.lCores) {
                Province_Cores_Civs_GameData c = (Province_Cores_Civs_GameData) item;
                Province_Cores_Civs_GameData copy = new Province_Cores_Civs_GameData(c.iCivID, 0, c.Type);
                copy.fPercPop = c.fPercPop;
                saved.add(copy);
            }
        }
    }

    private void restore() {
        Province_Core core = CFG.game.getProvince(pid).getCore();
        core.clearData();
        for (int i = 0; i < civs.length; i++) {
            core.addNewCore(civs[i], turns[i], types[i]);
        }
        for (int i = 0; i < ownership.length; i += 2) {
            for (int j = 0; j < ownership[i + 1]; j++) core.increaseOwnership(ownership[i], pid);
        }
        if (row == null) {
            CFG.province_Cores_GameData.clearCoresData(pid);
        } else {
            row.lCores = saved;
        }
    }

    /** 为当前领土添加核心。 */
    static int claimAll(int civ) {
        if (civ < 1 || civ >= CFG.game.getCivsSize()) {
            AssignTools400.note("请先选择国家");
            return 0;
        }
        Civilization c = CFG.game.getCiv(civ);
        ArrayList<CoreBatch400> changed = new ArrayList<CoreBatch400>();
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            int pid = c.getProvinceID(i);
            Province p = CFG.game.getProvince(pid);
            if (p.getSeaProvince()) continue;
            p.uiEnsureCoreContainer();
            Province_Core core = p.getCore();
            if (core.getHaveACore(civ)) continue;
            changed.add(new CoreBatch400(pid, core));
            core.addNewCore(civ, Game_Calendar.TURN_ID, Province_CoreType.CoreArea);
            CFG.province_Cores_GameData.addCore(pid, civ, Province_CoreType.CoreArea);
        }
        if (!changed.isEmpty()) last = changed;
        AssignTools400.note("已为 " + changed.size() + " 个省添加核心");
        AssignTools400.redraw();
        return changed.size();
    }

    /** 移除失地核心，并按原版规则重算剩余核心的人口占比。 */
    static int dropLost(int civ) {
        if (civ < 1 || civ >= CFG.game.getCivsSize()) {
            AssignTools400.note("请先选择国家");
            return 0;
        }
        ArrayList<CoreBatch400> changed = new ArrayList<CoreBatch400>();
        for (int pid = 0; pid < CFG.game.getProvincesSize(); pid++) {
            Province p = CFG.game.getProvince(pid);
            if (p.getSeaProvince() || p.getCivID() == civ) continue;
            Province_Core core = p.getCore();
            if (core == null || !core.getHaveACore(civ)) continue;
            changed.add(new CoreBatch400(pid, core));
            core.removeCore(civ);
            CFG.province_Cores_GameData.removeCore(pid, civ);
            if (core.getCivsSize() > 0) {
                int firstCiv = core.getCivID(0);
                int perc = (int) (CFG.province_Cores_GameData.getPercOfPop(pid, firstCiv) * 100f);
                CFG.province_Cores_GameData.updatePercOfPopulation(pid, firstCiv, perc, core.getCoreType(0));
            }
        }
        if (!changed.isEmpty()) last = changed;
        AssignTools400.note("已移除 " + changed.size() + " 个失地核心");
        AssignTools400.redraw();
        return changed.size();
    }

    static boolean undoLast() {
        if (last.isEmpty()) {
            AssignTools400.note("没有可撤销的批量核心操作");
            return false;
        }
        int count = last.size();
        for (int i = count - 1; i >= 0; i--) last.get(i).restore();
        resetHistory();
        AssignTools400.note("已撤销上次批量核心（" + count + " 个省）");
        AssignTools400.redraw();
        return true;
    }
}
