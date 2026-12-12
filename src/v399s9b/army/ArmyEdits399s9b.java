package age.of.civilizations2.jakowski.lukasz;

import java.util.Map;
import java.util.Set;

/** 指挥权不包含改变派遣国兵员和装备归属的权限。 */
final class ArmyEdits399s9b {
    static void requireOwn(DivisionModel.Division d) {
        if (d.volunteerFrom340 > 0 || d.volunteerTransit343 > 0) {
            throw new IllegalArgumentException("志愿军须由派遣国召回后才能解散或合并");
        }
    }

    static void checkMerge(DivisionModel.State state, DivisionModel.Division keep, DivisionModel.Division other) {
        requireOwn(keep);
        requireOwn(other);
        // 未启用集团军的剧本没有成员表，两师均未编组。
        if (state.armyMembers != null && Army400.armyOf(state, keep.id) != Army400.armyOf(state, other.id)) {
            Set<Long> locked = Army378Ops.transferLocks(state);
            if (locked.contains(keep.id) || locked.contains(other.id)) {
                throw new IllegalArgumentException("跨军合并前请先暂停两师正在执行的计划");
            }
        }
    }

    /** 预览已排除不合格的师。确认时若名单有变，整批重新选择，不能只执行前半批。 */
    static boolean unchanged(DivisionModel.State state, DivisionModel.Resources world,
                             Map<Long, DivisionModel.Division> batch) {
        for (Map.Entry<Long, DivisionModel.Division> row : batch.entrySet()) {
            DivisionModel.Division d = DivisionModel.find(state, row.getKey());
            if (d != row.getValue() || !DivisionModel.canDisband275(d, world)) {
                FieldTouch.note("待解散部队状态已变化，请重新选择");
                return false;
            }
        }
        return true;
    }
}
