package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * v400：钢4式“军队调拨”整屏面板（ArmyDesk400）的规则层。注意：ArmyDesk 是原来的命令台，不是这个面板。
 *
 * 全部写入都复刻 smali 里 Army378Ops.commit、ArmyGroups、ArmySlots、Create379a 的执行序列（旧 commit 依赖 FieldTouch / ArmyDesk 的静态选择，
 * 不能直接委托）：调入调出在 PhaseSettlement 锁内逐项复刻，解散、新建、任命分别委托 ArmyGroups.remove、Create379a.empty、ArmySlots.appoint，
 * 玩家与旧界面、旧框选编入共用同一套规则与存档字段。AI 类（DivisionAi、FrontlineAi、AI_*）不经过这里，方法体不变。
 *
 * 面板不读写 FieldTouch.units、ArmyDesk.picks、Army378Ops.saved、Army379.page；调拨即时生效，没有代价，不限省份或战区。
 * 全部方法只读写已有字段，不新增任何存档字段。返回 String 的写入方法：null 为成功，否则是给玩家看的原因。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Army400 {
    private Army400() {}

    /** 未编师池在面板里的“集团军编号”。 */
    static final long POOL = 0L;

    /** 最近一次写入成功后的提示文字（只用于提示）。 */
    static String done = "";

    // ------------------------------------------------------------------ 基础判断

    /** 本国：下令阶段的当前国家；不满足返回 -1。 */
    static int me() {
        try {
            int c = FrontRoster.country();
            return c > 0 ? c : -1;
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    /** 读取现存的部队数据，不新建（绘制和已失效菜单里不能触发新建）。 */
    static DivisionModel$State state(int civ) {
        try {
            Game g = CFG.game;
            if (g == null || civ <= 0 || civ >= g.getCivsSize()) return null;
            Civilization c = g.getCiv(civ);
            DivisionModel$State st = c == null || c.civGameData == null ? null : c.civGameData.divisionState;
            return st == null || st.armySlots == null || st.armyMembers == null || st.divisions == null ? null : st;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    static boolean live(int civ) {
        try {
            return civ > 0 && civ == FrontRoster.country() && DivisionRuntime.active(civ) && state(civ) != null;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** 写操作前置条件：下令阶段、非观战、非志愿军视角、国家一致。null 为可以写。 */
    static String writeBlock(int civ) {
        try {
            if (CFG.SPECTATOR_MODE || !Alert352.orders()) return "现在不是下令阶段，不能调整部队";
            if (Vol343.active()) return "志愿军视角不能调整本国部队";
            if (civ <= 0 || civ != FrontRoster.country()) return "国家已变化，请重新打开面板";
            return null;
        } catch (RuntimeException ex) {
            return "现在不能调整部队";
        }
    }

    static int limit() {
        return Math.max(1, CatalogFilesAuthority.armyLimit());
    }

    static String pp(int tenths) {
        return PoliticalPower.fmt(tenths) + " PP";
    }

    // ------------------------------------------------------------------ 读取

    /** 未编师池：与提醒条“未编入集团军的师”的数字同源。 */
    static List<Long> pool(int civ) {
        return new ArrayList<Long>(Unassigned391.roster(civ));
    }

    static List<Long> armies(DivisionModel$State st) {
        return Command375.armies(st);
    }

    static String name(DivisionModel$State st, long slot) {
        return Command375.armyName(st, slot);
    }

    static int count(DivisionModel$State st, long slot) {
        return Command375.armyDivisions(st, slot);
    }

    /** 将领编号，空缺为 ""。 */
    static String generalId(DivisionModel$State st, long slot) {
        Object g = st.armySlots.get(Long.valueOf(slot));
        return g instanceof String ? (String) g : "";
    }

    static String generalName(DivisionModel$State st, long slot) {
        String id = generalId(st, slot);
        if (id.isEmpty()) return "";
        String n = Command375.generalName(id);
        return n == null || n.isEmpty() ? id : n;
    }

    /** 师所在集团军（0 为不在任何集团军）。 */
    static long armyOf(DivisionModel$State st, Long id) {
        Object a = st.armyMembers.get(id);
        return a instanceof Long ? ((Long) a).longValue() : 0L;
    }

    /** 成员表的版本号：只能用来做缓存键（Members 会被 ArmySlots.sync 替换，不要缓存引用）。 */
    static int revision(DivisionModel$State st) {
        Object m = st.armyMembers;
        return m instanceof CommandStrength376a$Members ? ((CommandStrength376a$Members) m).revision378a : -1;
    }

    /** 超编状态文字（去掉前导分隔）：编制内为空串。 */
    static String status(int count) {
        String s = ArmyLimit389.status(count);
        return s.startsWith(" · ") ? s.substring(3) : s;
    }

    /**
     * 超编调入的确认文案：调入后的将领加成保留比例与超编数。来自 ArmyLimit389.preview，
     * 但去掉它末尾与按钮文案重复的“ · 编入 N 师”（师数写在确认句的动作里），后果因此排在确认句最前面、不会被截断。
     */
    static String overPreview(int current, int incoming) {
        String text = ArmyLimit389.preview(current, incoming, incoming, "");
        String tail = " · 编入 " + incoming + " 师";
        return text.endsWith(tail) ? text.substring(0, text.length() - tail.length()) : text;
    }

    /** 集团军所属的集团军群名称与元帅（只读，不新建 Command375 状态）；不在任何群里返回 null。 */
    static Command375$Group group(DivisionModel$State st, long slot) {
        Object c = st.command375;
        if (!(c instanceof Command375$State)) return null;
        return Command375.groupOfArmy((Command375$State) c, slot);
    }

    /** 命令状态：执行中 / 已拟订 / 待命。 */
    static String commandState(DivisionModel$State st, long slot) {
        boolean any = false;
        List plans = st.battlePlans;
        if (plans == null) return "待命";
        for (Object o : plans) {
            if (!(o instanceof BattlePlans$Plan)) continue;
            BattlePlans$Plan p = (BattlePlans$Plan) o;
            if (p.armySlot != slot) continue;
            any = true;
            if (p.enabled) return "命令执行中";
        }
        return any ? "命令待发" : "待命";
    }

    /** 正被计划锁定的师（执行中的陆军计划或仍锁定的登陆计划），与旧详情页同源。 */
    static Set<Long> locks(DivisionModel$State st) {
        return Army378Ops.transferLocks(st);
    }

    /**
     * v399s6j：被锁定师的数量，等同 locks(st).size()（去重后的数量）。缓存键每次比对都要它：
     * 没有任何计划把师锁定时（最常见）直接返回 0，不再新建 LinkedHashSet；只要有计划锁定，就按原实现去重计数，保持语义。
     * 条件与 Army378Ops.transferLocks 一致：计划有 units，且已启用，或已发动且登陆尚未结束。
     */
    static int lockCount(DivisionModel$State st) {
        if (st == null || st.battlePlans == null) return 0;
        boolean any = false;
        for (Object o : st.battlePlans) {
            if (!(o instanceof BattlePlans$Plan)) continue;
            BattlePlans$Plan p = (BattlePlans$Plan) o;
            if (p.units == null) continue;
            if (p.enabled || (p.launched && !Army378Ops.endedLanding(p))) {
                any = true;
                break;
            }
        }
        return any ? Army378Ops.transferLocks(st).size() : 0;
    }

    // ------------------------------------------------------------------ 调入、调出

    /**
     * 把 ids 里的师调到 target（0 为移出到未编池），逐项复刻 Army378Ops.commit：
     * PhaseSettlement 锁内 → 校验名册 → 过滤（同源、已变化、不可调动）→ 去掉被计划锁定的师 → 从其他计划里摘除相关师 → 改成员表 →
     * 取消由旧计划签发的命令 → 同步集团军 → 刷新提醒 → 提示。提示文字与旧版逐字相同。
     * moved[0] 回填实际调动的师数；null 为成功。
     */
    static String doAssign(int civ, DivisionModel$State st, long target, Collection ids, int[] moved) {
        if (moved != null && moved.length > 0) moved[0] = 0;
        synchronized (PhaseSettlement.class) {
            if (st == null || st.armyMembers == null || st.battlePlans == null || st.orders == null
                    || st.armySlots == null || ids == null
                    || (target != 0 && !st.armySlots.containsKey(Long.valueOf(target)))) {
                return "部队或集团军已变化，请重新选择";
            }
            Set<Long> want = new LinkedHashSet<Long>();
            for (Object o : ids) {
                if (!(o instanceof Long)) continue;
                Long id = (Long) o;
                DivisionModel$Division d = DivisionModel.find(st, id.longValue());
                if (d == null || !Army378Ops.fieldUnit(d, civ, civ)) continue;
                long source = armyOf(st, id);
                if (source == target) continue;
                if (source != 0 && !st.armySlots.containsKey(Long.valueOf(source))) continue;
                want.add(id);
            }
            if (want.isEmpty()) return "没有可调动的师";
            int requested = want.size();
            want.removeAll(Army378Ops.transferLocks(st));
            int blocked = requested - want.size();
            if (want.isEmpty()) return "所选师正在执行计划，请先暂停计划";
            for (Object o : st.battlePlans) {
                if (!(o instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan p = (BattlePlans$Plan) o;
                if ((target != 0 && p.armySlot == target) || p.units == null
                        || Collections.disjoint(p.units, want)) continue;
                if (Army378Ops.endedLanding(p)) {
                    p.launched = false;
                    p.planningCarry376 = 0;
                    p.prepared = 0;
                }
                List rest = new ArrayList(p.units);
                rest.removeAll(want);
                p.units = new CopyOnWriteArrayList(rest);
                if (p.relief != null) p.relief.keySet().removeAll(want);
                if (p.blockedReasons != null) p.blockedReasons.keySet().removeAll(want);
                if (p.pausedUnits != null) p.pausedUnits.removeAll(want);
                if (rest.isEmpty()) {
                    p.planningCarry376 = 0;
                    p.prepared = 0;
                    p.enabled = false;
                    p.status = "未分配师团";
                }
            }
            for (Long id : want) {
                if (target == 0) st.armyMembers.remove(id);
                else st.armyMembers.put(id, Long.valueOf(target));
            }
            PlanOrders.cancelTransferred(st, want);
            ArmySlots.changed(st);
            Hoi4Hud.invalidateAlerts();
            int n = want.size();
            Army382.transferNote(st, target, n, blocked);
            done = assignText(st, target, n, blocked);
            if (moved != null && moved.length > 0) moved[0] = n;
            return null;
        }
    }

    /** 与 Army382.transferNote 同样的提示文字（面板自己的提示条用）。 */
    static String assignText(DivisionModel$State st, long target, int count, int blocked) {
        String msg = target == 0 ? "已移出 " + count + " 个师" : "已编入 " + name(st, target) + " " + count + " 个师";
        if (blocked > 0) msg += "，" + blocked + " 个师正在执行计划";
        if (target != 0) msg += ArmyLimit389.status(count(st, target));
        return msg;
    }

    // ------------------------------------------------------------------ 解散、新建

    static boolean canDisband(DivisionModel$State st, long slot) {
        return st != null && st.armySlots != null && st.armySlots.containsKey(Long.valueOf(slot))
                && !ArmyGroups.locked(st, slot);
    }

    /** 解散集团军：所属师回到未编池。与旧 ArmyGroups.disband 一致：有登陆任务时拒绝；成功后刷新提醒。 */
    static String doDisband(int civ, DivisionModel$State st, long slot) {
        if (st == null || st.armySlots == null || !st.armySlots.containsKey(Long.valueOf(slot))) {
            return "集团军已变化，请重新选择";
        }
        if (ArmyGroups.locked(st, slot)) return "这个集团军有正在执行的登陆任务";
        String label = name(st, slot);
        if (!ArmyGroups.remove(st, slot)) return "解散失败，请重新选择";
        Hoi4Hud.invalidateAlerts();
        done = "已解散" + label + "，师团可重新编组";
        return null;
    }

    /**
     * 新建空集团军：委托 Create379a.empty（编号分配与存档字段都在那里）。
     * 它的 commit 只在待编入的 units 非空时才改 ArmyDesk.first / pickArmy；这里传入的是空集合，所以不会碰命令台的选择，
     * 只会在 ArmyDesk.s == st 时把 ArmyDesk.dirty 置真，并刷新提醒条。失败返回 0。
     */
    static long doCreate(int civ, DivisionModel$State st) {
        if (st == null || civ <= 0 || civ != FrontRoster.country()) return 0L;
        long slot = Create379a.empty(st);
        if (slot != 0L) {
            done = "已新建 " + name(st, slot) + "，可在右栏调入师团";
            // Create379a.empty 自带的提示是“框选师后点它的卡片编入”（给地图框选用的），面板里用自己的提示覆盖它。
            FieldTouch.note(done);
        }
        return slot;
    }

    // ------------------------------------------------------------------ 将领

    static List<Generals$General> candidates(int civ) {
        List all = Generals.availableFor(civ);
        List<Generals$General> out = new ArrayList<Generals$General>();
        if (all == null) return out;
        for (Object o : all) if (o instanceof Generals$General) out.add((Generals$General) o);
        return out;
    }

    /** 首次聘用要扣的点数（十分位）：已聘用或卸任为 0。 */
    static int appointPrice(int civ, Generals$General g) {
        if (g == null || g.id == null || g.id.isEmpty() || Generals.isHired(civ, g.id)) return 0;
        return Math.max(0, g.costPP) * 10;
    }

    /** 候选行用本次列表的任职索引，点选与提交时重新核对实时职务、聘用费用。 */
    static String appointBlock(int civ, DivisionModel$State st, long slot, Generals$General g, int price, Map<String, Long> posts) {
        if (Command375Ui.actingMarshal(civ, g.id)) return "请先卸任集团军群元帅";
        Long at = null;
        if (posts != null) {
            at = posts.get(g.id);
        } else {
            for (Object o : st.armySlots.entrySet()) {
                Map.Entry e = (Map.Entry) o;
                if (g.id.equals(e.getValue())) {
                    at = (Long) e.getKey();
                    break;
                }
            }
        }
        if (at != null) return at.longValue() == slot ? "现任" : "该将领已在" + name(st, at.longValue()) + "任职";
        if (price > 0) {
            int available = PoliticalPower.get(civ);
            if (available < price) return "任命需要 " + pp(price) + "，当前有 " + pp(available);
        }
        return null;
    }

    /**
     * 任命或卸任（id 为 "" 卸任）：检查与旧将领名单一致（代理元帅、已在别处任职、首次聘用的点数），
     * 然后委托 ArmySlots.appoint（内部走 Generals.assignOriginal 扣点）。成功返回 null。
     */
    static String doAppoint(int civ, DivisionModel$State st, long slot, String id) {
        if (st == null || st.armySlots == null || !st.armySlots.containsKey(Long.valueOf(slot))) {
            return "集团军已变化，请重新选择";
        }
        String gid = id == null ? "" : id;
        Generals$General g = gid.isEmpty() ? null : Generals.get(gid);
        if (!gid.isEmpty()) {
            if (g == null) return "任命失败，请重新打开将领名单";
            // 执行前复核：将领必须仍在本国可任命名单（Generals.availableFor）里，名单在面板打开后可能已变化。
            boolean listed = false;
            for (Generals$General c : candidates(civ)) {
                if (gid.equals(c.id)) {
                    listed = true;
                    break;
                }
            }
            if (!listed) return "该将领已不在可任命名单中，请重新打开将领名单";
            String why = appointBlock(civ, st, slot, g, appointPrice(civ, g), null);
            if (why != null) return why;
        }
        if (!ArmySlots.appoint(civ, st, slot, gid)) return "任命失败，请重新打开将领名单";
        done = g == null ? "将领已卸任" : g.name + " 已就任" + name(st, slot);
        return null;
    }
}
