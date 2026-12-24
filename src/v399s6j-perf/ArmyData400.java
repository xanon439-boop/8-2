package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v400：军队调拨面板的数据层。把集团军、未编师池、师行、将领候选整理成纯数据（字符串与数字），绘制和命中检测从不再碰游戏对象：
 * 省份名、模板名、将领名都在重建时取好。重建只在缓存键变化或写入之后发生，键不变就复用。
 * 只读游戏数据，不写任何东西；遇到并发修改（ConcurrentModificationException）时放弃这次重建，下一帧重试。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class ArmyData400 {
    /** 左栏条目种类。 */
    static final int ENTRY_GROUP = 0;
    static final int ENTRY_ARMY = 1;
    static final int ENTRY_POOL = 2;
    static final int ENTRY_NEW = 3;

    /** 右栏行种类。 */
    static final int ROW_DIV = 0;
    static final int ROW_GENERAL = 1;
    static final int ROW_NOTE = 2;

    /** 按钮代码（行动条与底部操作条）。 */
    static final int ACT_APPOINT = 1;
    static final int ACT_DISBAND = 2;
    static final int ACT_BACK = 3;
    static final int ACT_UNAPPOINT = 4;
    static final int OP_TARGET = 10;
    static final int OP_MOVE = 11;
    static final int OP_ALL = 12;
    static final int OP_OVER = 13;
    static final int OP_OUT = 14;
    static final int OP_SELECT = 15;
    static final int OP_APPOINT = 16;

    /** 调入已选、调到目标会超编时按钮不可用的原因（超编要走“超编调入”的二次确认）。 */
    static final String OVER_REASON = "调入后超编，请用超编调入";
    /** 目标按钮按“第 99 集团军”估算固定宽度（集团军名的格式是“第 N 集团军”）。 */
    static final String TARGET_WIDEST = "目标：第 99 集团军 ›";

    static final int TONE_NORMAL = 0;
    static final int TONE_GOOD = 1;
    static final int TONE_BAD = 2;
    static final int TONE_DIM = 3;

    private ArmyData400() {}

    /** 缓存键：键不变不重建。 */
    static final class Key {
        Object game;
        int turn;
        int civ;
        Object st;
        int revision;
        int divisions;
        int slots;
        int plans;
        /** 计划状态摘要：每个计划的启用、已发动、师数，以及被计划锁定的师数；锁定显示因此随计划状态及时刷新。 */
        int planState;
        int locks;
        long readiness;

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Key)) return false;
            Key k = (Key) o;
            return game == k.game && turn == k.turn && civ == k.civ && st == k.st && revision == k.revision
                    && divisions == k.divisions && slots == k.slots && plans == k.plans && planState == k.planState
                    && locks == k.locks && readiness == k.readiness;
        }

        @Override
        public int hashCode() {
            return ((turn * 31 + civ) * 31 + revision) * 31 + divisions;
        }
    }

    /** 一个师的展示数据。 */
    static final class Div {
        long id;
        String name = "";
        String template = "";
        String province = "";
        int men;
        int max;
        int org;
        int equip;
        boolean moving;
        boolean locked;
        boolean usable;
    }

    /** 一个集团军的展示数据。 */
    static final class Army {
        long slot;
        String name = "";
        String general = "";
        int count;
        String status = "";
        String command = "";
        boolean landing;
        String group = "";
    }

    /** 左栏的一个条目。 */
    static final class Entry {
        int kind;
        long slot;
        String line1 = "";
        String line2 = "";
        int badge;
        int tone;
    }

    /** 右栏的一行：师行、将领候选行或说明行。 */
    static final class Row {
        int kind;
        String key = "";
        long id;
        String name = "";
        String sub = "";
        String c1 = "";
        String c2 = "";
        String c3 = "";
        String status = "";
        boolean usable = true;
        int tone;
        Object data;
    }

    /** 一个按钮。confirm 不为空表示需要二次确认（内容是动作说明），cost 是代价（免费为 null）。 */
    static final class Op {
        final int code;
        final String label;
        final boolean enabled;
        final String reason;
        final String confirm;
        String cost;
        String after;

        Op(int code, String label, boolean enabled, String reason, String confirm) {
            this.code = code;
            this.label = label;
            this.enabled = enabled;
            this.reason = reason;
            this.confirm = confirm;
        }

        Op ask(String cost, String after) {
            this.cost = cost;
            this.after = after == null || after.isEmpty() ? null : after;
            return this;
        }
    }

    /** 一次完整快照。 */
    static final class Snap {
        Key key;
        int civ;
        DivisionModel$State st;
        int limit;
        int total;
        final List<Army> armies = new ArrayList<Army>();
        final Map<Long, Army> bySlot = new HashMap<Long, Army>();
        final Map<Long, List<Div>> members = new HashMap<Long, List<Div>>();
        final List<Div> pool = new ArrayList<Div>();
        final List<Entry> entries = new ArrayList<Entry>();

        List<Div> divisions(long slot) {
            if (slot == Army400.POOL) return pool;
            List<Div> list = members.get(Long.valueOf(slot));
            return list == null ? new ArrayList<Div>() : list;
        }
    }

    // ------------------------------------------------------------------ 缓存键

    /** 当前状态的缓存键：取不到数据返回 null。只读，不新建任何部队数据。 */
    static Key key(int civ) {
        DivisionModel$State st = Army400.state(civ);
        if (st == null) return null;
        Key k = new Key();
        k.game = CFG.game;
        k.turn = Game_Calendar.TURN_ID;
        k.civ = civ;
        k.st = st;
        k.revision = Army400.revision(st);
        k.divisions = st.divisions.size();
        k.readiness = readiness(st, k.divisions);
        k.slots = st.armySlots.hashCode();
        k.plans = st.battlePlans == null ? 0 : st.battlePlans.size();
        int summary = 0;
        if (st.battlePlans != null) {
            for (Object o : st.battlePlans) {
                if (!(o instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan p = (BattlePlans$Plan) o;
                summary = summary * 31 + (p.enabled ? 1 : 0) + (p.launched ? 2 : 0) + (p.units == null ? 0 : p.units.size() * 4);
            }
        }
        k.planState = summary;
        k.locks = Army400.lockCount(st);
        return k;
    }

    // 按师混合各项，避免两个师之间的等量调拨抵消。装备种类数固定。
    private static long readiness(DivisionModel$State st, int count) {
        long hash = 1;
        for (int i = 0; i < count; i++) {
            Object o;
            try {
                o = st.divisions.get(i);
            } catch (IndexOutOfBoundsException ex) {
                throw new ConcurrentModificationException(ex);
            }
            if (!(o instanceof DivisionModel$Division)) continue;
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d.id <= 0) continue;
            hash = hash * 1000003 + d.id;
            hash = hash * 1000003 + d.men;
            hash = hash * 1000003 + (int) d.stability;
            hash = hash * 1000003 + Double.doubleToLongBits(d.stability);
            hash = hash * 1000003 + (d.moving ? 1 : 0);
            double[] equipment = d.equipment;
            if (equipment != null) {
                for (int j = 0; j < equipment.length; j++)
                    hash = hash * 1000003 + Double.doubleToLongBits(equipment[j]);
            }
        }
        return hash;
    }

    // 节流期间仍检查师状态，跳过计划和成员表的完整比对。
    static boolean quickSame(Key k, int civ) {
        if (k == null) return false;
        DivisionModel$State st = Army400.state(civ);
        try {
            return st != null && k.game == CFG.game && k.turn == Game_Calendar.TURN_ID && k.civ == civ && k.st == st
                    && k.revision == Army400.revision(st) && k.divisions == st.divisions.size()
                    && k.readiness == readiness(st, k.divisions);
        } catch (ConcurrentModificationException ex) {
            return false;
        }
    }

    // ------------------------------------------------------------------ 快照

    /** 重建快照。遇到并发修改返回 null（调用方保留旧快照，下一帧重试）。 */
    static Snap build(int civ) {
        DivisionModel$State st = Army400.state(civ);
        if (st == null) return null;
        try {
            Snap s = new Snap();
            s.key = key(civ);
            s.civ = civ;
            s.st = st;
            s.limit = Army400.limit();
            Game game = CFG.game;
            Set<Long> locks = Army400.locks(st);
            List<Long> pool = Army400.pool(civ);
            Set<Long> inPool = new HashSet<Long>(pool);
            Map<Long, Div> byId = new HashMap<Long, Div>();
            Map<Long, Integer> sourceOf = new HashMap<Long, Integer>();
            List<Long> slots = Army400.armies(st);
            for (Long slot : slots) s.members.put(slot, new ArrayList<Div>());
            for (Object o : new ArrayList(st.divisions)) {
                if (!(o instanceof DivisionModel$Division)) continue;
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d.id <= 0) continue;
                Long id = Long.valueOf(d.id);
                long slot = Army400.armyOf(st, id);
                boolean member = slot != 0 && s.members.containsKey(Long.valueOf(slot));
                if (!member && !inPool.contains(id)) continue;
                Div row = div(game, civ, d, locks.contains(id));
                byId.put(id, row);
                if (member) s.members.get(Long.valueOf(slot)).add(row);
                s.total++;
            }
            for (Long id : pool) {
                Div row = byId.get(id);
                if (row != null) s.pool.add(row);
            }
            for (Long slot : slots) {
                Army a = new Army();
                a.slot = slot.longValue();
                a.name = Army400.name(st, a.slot);
                a.general = Army400.generalName(st, a.slot);
                a.count = Army400.count(st, a.slot);
                a.status = Army400.status(a.count);
                a.command = Army400.commandState(st, a.slot);
                a.landing = ArmyGroups.locked(st, a.slot);
                Command375$Group g = Army400.group(st, a.slot);
                a.group = g == null ? "" : groupName(g);
                s.armies.add(a);
                s.bySlot.put(slot, a);
            }
            entries(s);
            return s;
        } catch (ConcurrentModificationException ex) {
            return null;
        }
    }

    private static String groupName(Command375$Group g) {
        return g.name == null || g.name.isEmpty() ? "集团军群" : g.name;
    }

    private static int percent(double v) {
        if (Double.isNaN(v) || v < 0) return 0;
        return (int) Math.round(Math.min(1.0, v) * 100.0);
    }

    private static Div div(Game game, int civ, DivisionModel$Division d, boolean locked) {
        Div r = new Div();
        r.id = d.id;
        r.name = d.name == null || d.name.isEmpty() ? "师 #" + d.id : d.name;
        r.template = d.template == null || d.template.name == null ? "" : d.template.name;
        r.men = d.men;
        r.moving = d.moving;
        r.locked = locked;
        r.usable = Army378Ops.fieldUnit(d, civ, civ);
        try {
            r.max = d.template == null ? 0 : d.maximum();
            double cap = d.template == null ? 0 : d.cap();
            r.org = cap > 0 ? percent(d.stability / cap) : 0;
            r.equip = d.template == null ? 0 : percent(d.equipped());
        } catch (RuntimeException ex) {
            // 模板数据缺失时只显示已有的部分
        }
        r.province = provinceName(game, d.province);
        return r;
    }

    private static String provinceName(Game game, int id) {
        try {
            if (game == null || id < 0 || id >= game.getProvincesSize()) return "";
            Province p = game.getProvince(id);
            String n = p == null ? null : p.getName();
            return n == null ? "" : n;
        } catch (RuntimeException ex) {
            return "";
        }
    }

    // ------------------------------------------------------------------ 左栏

    private static String armyLine(Army a, int limit) {
        StringBuilder sb = new StringBuilder(a.general.isEmpty() ? "将领空缺" : a.general);
        sb.append(" · ").append(a.count).append("/").append(limit);
        if (!a.status.isEmpty()) sb.append(" · ").append(a.status);
        sb.append(" · ").append(a.command);
        return sb.toString();
    }

    private static void entries(Snap s) {
        Set<Long> placed = new HashSet<Long>();
        DivisionModel$State st = s.st;
        Object c = st.command375;
        if (c instanceof Command375$State && ((Command375$State) c).groups != null) {
            for (Object o : new ArrayList(((Command375$State) c).groups)) {
                if (!(o instanceof Command375$Group)) continue;
                Command375$Group g = (Command375$Group) o;
                List<Army> inside = new ArrayList<Army>();
                if (g.armies != null) {
                    for (Object slot : new ArrayList(g.armies)) {
                        Army a = slot instanceof Long ? s.bySlot.get(slot) : null;
                        if (a != null && placed.add((Long) slot)) inside.add(a);
                    }
                }
                Entry h = new Entry();
                h.kind = ENTRY_GROUP;
                h.line1 = "集团军群 · " + groupName(g) + " · " + inside.size() + " 个集团军";
                String marshal = g.marshal == null || g.marshal.isEmpty() ? "" : Command375.generalName(g.marshal);
                h.line2 = marshal.isEmpty() ? "元帅空缺（只读）" : "元帅 " + marshal + "（只读）";
                h.tone = TONE_DIM;
                s.entries.add(h);
                for (Army a : inside) s.entries.add(armyEntry(s, a));
            }
        }
        boolean header = !s.entries.isEmpty();
        for (Army a : s.armies) {
            if (placed.contains(Long.valueOf(a.slot))) continue;
            if (header) {
                Entry h = new Entry();
                h.kind = ENTRY_GROUP;
                h.line1 = "未入群的集团军";
                h.line2 = "";
                h.tone = TONE_DIM;
                s.entries.add(h);
                header = false;
            }
            s.entries.add(armyEntry(s, a));
        }
    }

    private static Entry armyEntry(Snap s, Army a) {
        Entry e = new Entry();
        e.kind = ENTRY_ARMY;
        e.slot = a.slot;
        e.line1 = a.name;
        e.line2 = armyLine(a, s.limit);
        e.badge = a.count;
        e.tone = a.count > s.limit ? TONE_BAD : TONE_NORMAL;
        return e;
    }

    /** 固定在左栏底部的“未编师”行。 */
    static Entry poolEntry(Snap s) {
        Entry e = new Entry();
        e.kind = ENTRY_POOL;
        e.slot = Army400.POOL;
        e.line1 = "未编师 " + s.pool.size();
        e.line2 = s.pool.isEmpty() ? "现役师都已编入集团军" : "点此把未编师调入集团军";
        e.badge = s.pool.size();
        e.tone = s.pool.isEmpty() ? TONE_DIM : TONE_GOOD;
        return e;
    }

    /** 固定在左栏底部的“新建集团军”行。 */
    static Entry newEntry() {
        Entry e = new Entry();
        e.kind = ENTRY_NEW;
        e.line1 = "+ 新建集团军";
        e.line2 = "免费，建好后再调入师";
        e.tone = TONE_GOOD;
        return e;
    }

    // ------------------------------------------------------------------ 右栏

    static String info(Snap s, long slot, boolean generals) {
        if (slot == Army400.POOL) {
            return "未编入集团军的师 " + s.pool.size() + " 个 · 调入后即时生效，没有代价 · 长按左栏集团军可设为调入目标";
        }
        Army a = s.bySlot.get(Long.valueOf(slot));
        if (a == null) return "";
        String head = a.name + " · " + (a.general.isEmpty() ? "将领空缺" : "将领 " + a.general) + " · " + a.count + "/"
                + s.limit + (a.status.isEmpty() ? "" : " · " + a.status);
        if (!a.group.isEmpty()) head += " · " + a.group;
        return generals ? "选择要任命的将领，首次聘用要扣政治点，连点两次确认 · " + head : head;
    }

    /** 师行（某个集团军或未编池里的师）。 */
    static List<Row> divisionRows(Snap s, long slot) {
        List<Row> out = new ArrayList<Row>();
        for (Div d : s.divisions(slot)) {
            Row r = new Row();
            r.kind = ROW_DIV;
            r.key = "d" + d.id;
            r.id = d.id;
            r.name = d.name;
            r.sub = d.template;
            r.c1 = d.men + "/" + d.max;
            r.c2 = "组织 " + d.org + "%";
            r.c3 = "装备 " + d.equip + "%";
            r.status = d.locked ? "正在执行计划，不能调入、调出" : !d.usable ? "不受本国指挥或无兵力，不能调入、调出"
                    : d.moving ? "行军中" : "驻守";
            r.usable = d.usable && !d.locked;
            r.tone = d.locked || !d.usable ? TONE_BAD : TONE_NORMAL;
            r.data = d;
            if (!d.province.isEmpty()) r.sub = (r.sub.isEmpty() ? "" : r.sub + " · ") + d.province;
            out.add(r);
        }
        if (out.isEmpty()) {
            Row r = new Row();
            r.kind = ROW_NOTE;
            r.key = "empty";
            r.name = slot == Army400.POOL ? "现役师都已编入集团军" : "这个集团军还没有师";
            r.sub = slot == Army400.POOL ? "" : "先在左栏选“未编师”，勾选后调入";
            r.usable = false;
            r.tone = TONE_DIM;
            out.add(r);
        }
        return out;
    }

    /** 将领候选行：首行是“卸任”以外的候选，已聘用写“已聘用”，未聘用写点数。 */
    static List<Row> generalRows(Snap s, long slot) {
        List<Row> out = new ArrayList<Row>();
        String current = Army400.generalId(s.st, slot);
        Map<String, Long> posts = new LinkedHashMap<String, Long>();
        for (Object o : s.st.armySlots.entrySet()) {
            Map.Entry e = (Map.Entry) o;
            if (e.getValue() instanceof String && !((String) e.getValue()).isEmpty()) {
                posts.put((String) e.getValue(), (Long) e.getKey());
            }
        }
        for (Generals$General g : Army400.candidates(s.civ)) {
            Row r = new Row();
            r.kind = ROW_GENERAL;
            r.key = "g" + g.id;
            r.name = g.name == null ? String.valueOf(g.id) : g.name;
            r.sub = g.trait == null || g.trait.isEmpty() ? "无特质" : g.trait;
            int price = Army400.appointPrice(s.civ, g);
            r.c1 = Generals.isHired(s.civ, g.id) ? "已聘用" : g.costPP + " PP";
            r.c2 = "进攻 " + num(g.attack);
            r.c3 = "防御 " + num(g.defense);
            Long at = posts.get(g.id);
            if (g.id.equals(current)) {
                r.status = "现任";
                r.tone = TONE_GOOD;
            } else if (at != null) {
                r.status = "已在" + Army400.name(s.st, at.longValue()) + "任职";
                r.tone = TONE_DIM;
            } else {
                r.status = price > 0 ? "首次聘用要 " + Army400.pp(price) : "可任命";
            }
            r.usable = !g.id.equals(current) && at == null;
            r.data = g;
            out.add(r);
        }
        if (out.isEmpty()) {
            Row r = new Row();
            r.kind = ROW_NOTE;
            r.key = "none";
            r.name = "当前没有可任命的将领";
            r.usable = false;
            r.tone = TONE_DIM;
            out.add(r);
        }
        return out;
    }

    private static String num(double v) {
        return String.valueOf(Math.round(v * 10.0) / 10.0);
    }

    // ------------------------------------------------------------------ 按钮

    /** 行动条（右栏上方）：选中集团军时是“任命将领 / 解散”，将领名单里是“返回 / 卸任”，未编池没有。 */
    static List<Op> actions(Snap s, long slot, boolean generals, String block) {
        List<Op> out = new ArrayList<Op>();
        if (slot == Army400.POOL) return out;
        Army a = s.bySlot.get(Long.valueOf(slot));
        if (a == null) return out;
        if (generals) {
            out.add(new Op(ACT_BACK, "返回师列表", true, null, null));
            out.add(new Op(ACT_UNAPPOINT, "卸任将领", block == null && !a.general.isEmpty(),
                    block != null ? block : "这个集团军没有将领", null));
            return out;
        }
        out.add(new Op(ACT_APPOINT, a.general.isEmpty() ? "任命将领" : "更换将领", block == null, block, null));
        boolean can = block == null && !a.landing;
        out.add(new Op(ACT_DISBAND, "解散", can, block != null ? block : a.landing ? "这个集团军有正在执行的登陆任务" : null,
                "解散" + a.name + " · 师团回到未编池").ask(null, a.count > 0 ? a.count + " 个师解除编组" : "没有师"));
        return out;
    }

    private static String targetName(Snap s, long target) {
        Army t = s.bySlot.get(Long.valueOf(target));
        return t == null ? "" : t.name;
    }

    /**
     * 底部操作条。k 是已勾选的可调师数，target 是已校验的目标集团军（0 为没有）。
     * 池里：目标、调入已选、全部调入（到上限）、超编调入（两次确认）、全选；集团军里：目标、调出到未编池、调到目标、全选。
     */
    static List<Op> operations(Snap s, long slot, long target, int checked, int usableRows, String block,
                               boolean generals, Generals$General pick, long pickSlot) {
        List<Op> out = new ArrayList<Op>();
        if (generals) {
            Army a = s.bySlot.get(Long.valueOf(slot));
            if (pick == null) {
                out.add(new Op(OP_APPOINT, "任命：先点选将领", false, "先在上方点选要任命的将领", null));
            } else {
                int price = Army400.appointPrice(s.civ, pick);
                String label = "任命 " + pick.name;
                String why = block != null ? block : a == null ? "集团军已变化" : null;
                Op op = new Op(OP_APPOINT, label, why == null, why, price > 0 ? "任命 " + pick.name + " 为" + (a == null ? "" : a.name) + "将领" : null);
                if (price > 0) op.ask(Army400.pp(price), "首次聘用扣点，再次任命免费");
                out.add(op);
            }
            return out;
        }
        boolean pool = slot == Army400.POOL;
        String tn = target == 0 ? "" : targetName(s, target);
        boolean haveTarget = target != 0;
        int count = haveTarget && s.bySlot.get(Long.valueOf(target)) != null ? s.bySlot.get(Long.valueOf(target)).count : 0;
        String noTarget = s.armies.isEmpty() || (!pool && s.armies.size() < 2) ? "没有可调入的集团军，先新建一个" : "先选目标集团军";
        out.add(new Op(OP_TARGET, haveTarget ? "目标：" + tn + " ›" : "目标：未选 ›", haveTarget || !(s.armies.isEmpty() || (!pool && s.armies.size() < 2)),
                haveTarget ? null : noTarget, null));
        if (pool) {
            String why = block != null ? block : !haveTarget ? noTarget : checked == 0 ? "先在右侧点选要调入的师"
                    : count + checked > s.limit ? OVER_REASON : null;
            out.add(new Op(OP_MOVE, "调入已选" + (checked > 0 ? " " + checked : ""), why == null, why, null));
            int room = haveTarget ? s.limit - count : 0;
            int fill = Math.min(room, usableRows);
            String whyAll = block != null ? block : !haveTarget ? noTarget : usableRows == 0 ? "没有可调入的师"
                    : room <= 0 ? tn + " 已满编（" + count + "/" + s.limit + "），要继续调入请用“超编调入”" : null;
            out.add(new Op(OP_ALL, "全部调入（到上限）", whyAll == null, whyAll, null));
            int incoming = checked > 0 ? checked : usableRows;
            String whyOver = block != null ? block : !haveTarget ? noTarget : incoming == 0 ? "没有可调入的师"
                    : count + incoming <= s.limit ? "调入后不超编，请用“调入已选”或“全部调入”" : null;
            Op over = new Op(OP_OVER, "超编调入", whyOver == null, whyOver,
                    "超编调入 " + incoming + " 个师到" + tn);
            over.ask(null, Army400.overPreview(count, incoming) + "（编制 " + s.limit + "）");
            out.add(over);
        } else {
            String whyOut = block != null ? block : checked == 0 ? "先在下方点选要调出的师" : null;
            out.add(new Op(OP_OUT, "调出到未编池" + (checked > 0 ? " " + checked : ""), whyOut == null, whyOut, null));
            String whyMove = block != null ? block : !haveTarget ? noTarget : checked == 0 ? "先在下方点选要调到目标的师"
                    : count + checked > s.limit ? OVER_REASON + "：先调出到未编池，再回“未编师”超编调入" : null;
            out.add(new Op(OP_MOVE, "调到" + (haveTarget ? tn : "目标") + (checked > 0 ? " " + checked : ""), whyMove == null,
                    whyMove, null));
        }
        out.add(new Op(OP_SELECT, checked > 0 && checked >= usableRows ? "清除选择" : "全选", usableRows > 0,
                usableRows > 0 ? null : "没有可选的师", null));
        return out;
    }

    /**
     * 目标按钮的文字按宽度截短：数字永远保留，超出的部分从集团军名（“第 N ”之后的“集团军”）末尾截掉，再放不下才整体截断。
     * label 形如“目标：第 10 集团军 ›”。
     */
    static String fitTarget(String label, int width) {
        if (label == null || width <= 0 || CFG.frontTextWidth(label) <= width) return label == null ? "" : label;
        String tail = label.endsWith(" ›") ? " ›" : "";
        String body = label.substring(0, label.length() - tail.length());
        int head = body.indexOf('第');
        int keep = head < 0 ? 0 : head + 1;
        while (keep < body.length() && (Character.isDigit(body.charAt(keep)) || body.charAt(keep) == ' ')) keep++;
        for (int n = body.length(); n >= keep && keep > 0; n--) {
            String cut = body.substring(0, n) + (n < body.length() ? "…" : "") + tail;
            if (CFG.frontTextWidth(cut) <= width) return cut;
        }
        return DipView400.fit(label, width);
    }

    /**
     * 把“目标”“全选”两个视图级按钮从操作条挪到顶栏（和任命、解散同在 acts 里），操作条只留真正写入的按钮。
     * outActs 先放目标、全选，再放行动按钮；outOps 是剩下的。
     */
    static void controls(List<Op> acts, List<Op> ops, List<Op> outActs, List<Op> outOps) {
        outActs.clear();
        outOps.clear();
        for (Op o : ops) if (o.code == OP_TARGET) outActs.add(o);
        for (Op o : ops) if (o.code == OP_SELECT) outActs.add(o);
        outActs.addAll(acts);
        for (Op o : ops) if (o.code != OP_TARGET && o.code != OP_SELECT) outOps.add(o);
    }
}
