package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.List;

/** 仅存在于剧本编辑器当前会话。沿用原版撤销表和按笔淘汰，快照与记录同生共灭。 */
final class AssignStroke399s9b extends Undo_AssignProvinceCiv {
    private static final class Garrison {
        final int defensive, trueOwner;
        final int[] civ, men;
        final Units_Equipment[] gear;

        Garrison(Province p) {
            Save_Provinces_GameData data = p.saveProvinceData;
            defensive = data.iDefensivePosition;
            trueOwner = data.iTrueOwnerOfProvince;
            int count = data.lArmies.size();
            civ = new int[count];
            men = new int[count];
            gear = new Units_Equipment[count];
            for (int i = 0; i < count; i++) {
                Province_Army row = data.lArmies.get(i);
                civ[i] = row.getCivID();
                men[i] = row.getArmy();
                gear[i] = copy(row.getEquipment());
            }
        }

        // 历史剧本可无装备记录。撤销后仍能改装备，不能复用快照内的对象。
        static Units_Equipment copy(Units_Equipment src) {
            if (src == null) return null;
            Units_Equipment out = new Units_Equipment();
            out.name = src.name;
            out.MadeOfCivID = src.MadeOfCivID;
            out.iNum = src.iNum;
            out.AttackBonus = src.AttackBonus;
            out.DefenceBonus = src.DefenceBonus;
            return out;
        }

        boolean matches(Province p) {
            Save_Provinces_GameData data = p.saveProvinceData;
            if (data.iDefensivePosition != defensive || data.iTrueOwnerOfProvince != trueOwner
                    || data.iCivsSize != civ.length || data.lArmies.size() != civ.length) return false;
            for (int i = 0; i < civ.length; i++) {
                Province_Army row = data.lArmies.get(i);
                if (row.getCivID() != civ[i] || row.getArmy() != men[i]) return false;
                Units_Equipment a = row.getEquipment(), b = gear[i];
                if (a == b) continue;
                if (a == null || b == null || a.iNum != b.iNum || a.MadeOfCivID != b.MadeOfCivID
                        || Float.compare(a.AttackBonus, b.AttackBonus) != 0
                        || Float.compare(a.DefenceBonus, b.DefenceBonus) != 0
                        || !(a.name == b.name || a.name != null && a.name.equals(b.name))) return false;
            }
            return true;
        }

        void restore(Province p, int pid, int[] debit) {
            // 当前状态已核对为改色后的零驻军。只回补本省的增量，不覆盖其他省的编辑。
            p.setCivID(civ[0], false, false);
            Save_Provinces_GameData data = p.saveProvinceData;
            data.lArmies.clear();
            for (int i = 0; i < civ.length; i++) {
                data.lArmies.add(new Province_Army(civ[i], men[i], pid, copy(gear[i])));
                Civilization country = CFG.game.getCiv(civ[i]);
                country.setNumOfUnits(country.getNumOfUnits() + debit[i]);
            }
            data.iCivsSize = civ.length;
            data.iDefensivePosition = defensive;
            data.iTrueOwnerOfProvince = trueOwner;
            p.uiEnsureCoreContainer();
            SupplyRules.invalidate();
            p.updateDrawArmy();
        }
    }

    final Garrison before, after;
    final int[] debit;
    private static int conflict;

    private AssignStroke399s9b(int pid, Province p, int owner) {
        super(pid, p.getCivID());
        before = new Garrison(p);
        debit = new int[before.civ.length];
        assign(p, owner);
        after = new Garrison(p);
    }

    private void assign(Province p, int owner) {
        // setNumOfUnits 有零下限。旧剧本总数若低于驻军数，撤销只能回补实际扣除的兵额。
        for (int i = 0; i < debit.length; i++) {
            int available = CFG.game.getCiv(before.civ[i]).getNumOfUnits();
            for (int j = 0; j < i; j++) {
                if (before.civ[j] == before.civ[i]) available -= debit[j];
            }
            debit[i] = Math.min(available, before.men[i]);
        }
        // 必须在改属前扣除原驻军，否则首行的兵力会扣在新属主头上。
        p.resetArmies(-1);
        p.setCivID(owner, false, false);
        p.uiEnsureCoreContainer();
    }

    static void paint(int pid, int owner) {
        Province p = CFG.game.getProvince(pid);
        if (owner == p.getCivID()) return;
        AssignTools400.beforePaint();
        CFG.lCreateScenario_UndoAssignProvincesCivID.add(new AssignStroke399s9b(pid, p, owner));
        CFG.menuManager.setCreate_Scenario_Assign_UndoButton(true);
    }

    /** 整笔先核对后写入。重复经过同一省时只核对回放方向上遇到的首条。 */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static int replay(boolean redo) {
        conflict = -1;
        List<Undo_AssignProvinceCiv> undo = CFG.lCreateScenario_UndoAssignProvincesCivID;
        List<AssignStroke399s9b[]> groups = (List) AssignTools400.redoStack;
        List<Integer> strokes = AssignTools400.strokes;
        AssignStroke399s9b[] group;
        if (redo) {
            if (groups.isEmpty()) return -1;
            group = groups.get(groups.size() - 1);
        } else {
            if (strokes.isEmpty()) return -1;
            int n = strokes.get(strokes.size() - 1);
            group = new AssignStroke399s9b[n];
            for (int i = 0; i < n; i++) group[i] = (AssignStroke399s9b) undo.get(undo.size() - n + i);
        }
        HashSet<Integer> checked = new HashSet<Integer>();
        for (int i = 0; i < group.length; i++) {
            AssignStroke399s9b change = group[redo ? i : group.length - 1 - i];
            int pid = change.getProvinceID();
            if (checked.add(pid) && !(redo ? change.before : change.after).matches(CFG.game.getProvince(pid))) {
                conflict = pid;
                return -1;
            }
        }
        if (redo) {
            for (AssignStroke399s9b change : group) {
                change.assign(CFG.game.getProvince(change.getProvinceID()), change.after.civ[0]);
                undo.add(change);
            }
            CFG.menuManager.setCreate_Scenario_Assign_UndoButton(true);
            groups.remove(groups.size() - 1);
            strokes.add(group.length);
            return group[group.length - 1].getProvinceID();
        }
        for (int i = group.length - 1; i >= 0; i--) {
            int pid = group[i].getProvinceID();
            group[i].before.restore(CFG.game.getProvince(pid), pid, group[i].debit);
            CFG.removeUndoAssignProvinces();
        }
        strokes.remove(strokes.size() - 1);
        groups.add(group);
        return group[0].getProvinceID();
    }

    static boolean showConflict() {
        if (conflict < 0) return false;
        AssignTools400.note("省份 " + conflict + " 的归属或驻军已修改，整笔操作已取消");
        return true;
    }
}
