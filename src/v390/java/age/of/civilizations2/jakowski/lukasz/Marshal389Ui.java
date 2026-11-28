package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** 群级菜单复用陆军操作台的地图画线与确认。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Marshal389Ui {
    private Marshal389Ui() {}

    private static final Color LINE = new Color(0.94f, 0.72f, 0.28f, 1f);
    private static volatile Edit edit;

    private static final class GroupMenu {
        final Game game = CFG.game;
        final int turn = Game_Calendar.TURN_ID;
        final int civ = FrontRoster.country();
        final DivisionModel$State st;
        final Command375$State commands;
        final Command375$Group group;
        final String marshal;

        GroupMenu(DivisionModel$State st, Command375$State commands, Command375$Group group) {
            this.st = st;
            this.commands = commands;
            this.group = group;
            marshal = group.marshal;
        }

        boolean current() {
            return game != null && game == CFG.game && turn == Game_Calendar.TURN_ID && civ > 0
                    && civ == FrontRoster.country() && Army379.state() == st && st.command375 == commands
                    && commands.groups != null && commands.groups.contains(group)
                    && st.battlePlans != null && Objects.equals(marshal, group.marshal);
        }
    }

    private static final class Edit {
        final GroupMenu menu;
        final DivisionUi$Panel panel;
        final Map<Long, List<DivisionModel$Division>> roster;

        Edit(GroupMenu menu, DivisionUi$Panel panel, Map<Long, List<DivisionModel$Division>> roster) {
            this.menu = menu;
            this.panel = panel;
            this.roster = roster;
        }
    }

    static void append(DivisionModel$State st, Command375$State commands, Command375$Group group,
                       List<String> labels, List<Runnable> actions) {
        final GroupMenu menu = new GroupMenu(st, commands, group);
        List<Integer> saved = group.marshalLine389;
        if (Marshal389.appointed(group)) {
            labels.add(saved == null ? "绘制元帅线 ›" : "重画元帅线 ›\n"
                    + (saved.size() > 1 ? (saved.size() - 1) + " 个省份 · 直属集团军分段驻守" : "原前线已失效，请重画"));
            actions.add(new Runnable() {
                public void run() {
                    begin(menu);
                }
            });
        }
        if (saved != null) {
            labels.add("撤除元帅线 ›");
            actions.add(new Runnable() {
                public void run() {
                    confirmRemove(menu);
                }
            });
        }
    }

    /** 群指挥页原有的军名后列出分段状态，玩家可直接对应下方名册。 */
    static String armyRow(DivisionModel$State st, Command375$Group group, long slot) {
        String name = Command375.armyName(st, slot);
        if (group.marshalLine389 == null || !Marshal389.appointed(group)) return name;
        for (Object o : st.battlePlans) {
            if (!(o instanceof BattlePlans$Plan)) continue;
            BattlePlans$Plan p = (BattlePlans$Plan) o;
            if (p.marshalGroup389 == group.id && p.armySlot == slot)
                return name + " · 驻守 " + p.front.size() + " 省";
        }
        if (group.marshalLine389.size() < 2) return name + " · 待命，等待边界恢复";
        List<DivisionModel$Division> army = Marshal389.roster(st, Collections.singleton(slot)).get(slot);
        if (army.isEmpty()) return name + " · 待命，无可用师团";
        Set<Long> reserved = Marshal389.reserved(st, group.id);
        for (DivisionModel$Division d : army)
            if (!reserved.contains(d.id)) return name + " · 待命，现有防区已分配";
        return name + " · 待命，师团已有其他命令";
    }

    private static void begin(GroupMenu menu) {
        synchronized (PhaseSettlement.class) {
            synchronized (menu.commands) {
                if (!menu.current() || !Marshal389.appointed(menu.group)) {
                    FieldTouch.note("集团军群、国家或回合已变化，请重新打开指挥页");
                    return;
                }
                Set<Long> armies = Marshal389.armies(menu.st, menu.commands, menu.group);
                Map<Long, List<DivisionModel$Division>> roster = Marshal389.roster(menu.st, armies);
                long slot = 0;
                int province = -1;
                for (Map.Entry<Long, List<DivisionModel$Division>> entry : roster.entrySet()) {
                    if (entry.getValue().isEmpty()) continue;
                    slot = entry.getKey();
                    province = entry.getValue().get(0).province;
                    break;
                }
                if (slot == 0) {
                    FieldTouch.note("直属集团军没有可用师团");
                    Command375Ui.group(menu.group.id);
                    return;
                }
                DivisionUi$Panel panel = ArmyDesk.panel;
                if (panel == null || ArmyDesk.s != menu.st || !ArmyDesk.active()) {
                    panel = DivisionUi.open(13, menu.civ, province);
                    ArmyDesk.open(panel);
                }
                if (ArmyDesk.panel != panel || ArmyDesk.s != menu.st || !ArmyDesk.active()) {
                    FieldTouch.note("无法打开地图画线");
                    return;
                }
                ArmyDesk.select(slot, null);
                ArmyDesk.start(ArmyDesk.FRONT);
                if (ArmyDesk.mode != ArmyDesk.FRONT) return;
                edit = new Edit(menu, panel, Marshal389.roster(menu.st, armies));
                ArmyDesk.note("元帅线 · 点选边境两端或沿边境拖画，确认后分段驻守");
                CFG.setRender_3(true);
            }
        }
    }

    static boolean commitDraft() {
        Edit current = edit;
        if (current == null) return false;
        GroupMenu menu = current.menu;
        synchronized (PhaseSettlement.class) {
            synchronized (menu.commands) {
                if (edit != current) return true;
                if (!menu.current() || !Marshal389.appointed(menu.group) || ArmyDesk.panel != current.panel
                        || ArmyDesk.s != menu.st || ArmyDesk.mode != ArmyDesk.FRONT
                        || !current.roster.equals(Marshal389.roster(menu.st, Marshal389.armies(menu.st, menu.commands, menu.group)))) {
                    ArmyDesk.clearMode();
                    ArmyDesk.note("集团军群、直属师团或回合已变化，请重新画线");
                    return true;
                }
                int enemy = ArmyDesk.foe;
                List<Integer> path = Marshal389.legalPath(menu.civ, enemy, ArmyDesk.draft, true);
                if (path.isEmpty()) {
                    ArmyDesk.note("请画一条相连的本国陆地前线");
                    return true;
                }
                int assigned = Marshal389.apply(menu.civ, menu.st, menu.commands, menu.group, enemy, path, true);
                Marshal389.save(menu.group, enemy, path);
                ArmyDesk.clearMode();
                int standby = Marshal389.armies(menu.st, menu.commands, menu.group).size() - assigned;
                ArmyDesk.note(assigned > 0 ? "元帅线已设立 · " + assigned + " 个集团军分段驻守"
                        + (standby > 0 ? " · " + standby + " 个待命，详见群指挥页" : "")
                        : "元帅线已设立 · 等待直属集团军有可用师团");
                CFG.setRender_3(true);
                return true;
            }
        }
    }

    static void clearDraft() {
        edit = null;
    }

    private static void confirmRemove(final GroupMenu menu) {
        List<String> labels = new ArrayList<String>();
        labels.add("确认撤除元帅线");
        OrderMenu.show(menu.group.name, labels, new OrderMenu$Pick() {
            public void choose(int index) {
                if (index != 0) return;
                synchronized (PhaseSettlement.class) {
                    synchronized (menu.commands) {
                        if (!menu.current()) {
                            FieldTouch.note("集团军群、国家或回合已变化，请重新打开指挥页");
                            return;
                        }
                        Marshal389.apply(menu.civ, menu.st, menu.commands, menu.group, 0,
                                Collections.<Integer>emptyList(), false);
                        menu.group.marshalLine389 = null;
                        menu.group.marshalRoute390 = null;
                    }
                }
                FieldTouch.note("已撤除元帅线");
                Command375Ui.group(menu.group.id);
            }
        }, new Runnable() {
            public void run() {
                Command375Ui.group(menu.group.id);
            }
        });
    }

    static boolean managed(BattlePlans$Plan plan) {
        if (plan == null || plan.marshalGroup389 == 0) return false;
        ArmyDesk.note("请在集团军群指挥页调整元帅线");
        return true;
    }

    static boolean managedMode(int mode, BattlePlans$Plan plan) {
        return (mode == ArmyDesk.ATTACK || mode == ArmyDesk.STAGE || mode == ArmyDesk.EDIT) && managed(plan);
    }

    static void draw(SpriteBatch batch, float scale, DivisionModel$State st) {
        Command375$State commands = Marshal389.commands(st);
        if (commands == null) return;
        List<Command375$Group> groups;
        synchronized (commands) {
            if (commands.groups == null || commands.groups.isEmpty()) return;
            groups = new ArrayList<Command375$Group>(commands.groups);
        }
        Color color = batch.getColor();
        float r = color.r, g = color.g, b = color.b, a = color.a;
        try {
            for (Command375$Group group : groups) {
                if (group == null || !Marshal389.appointed(group)) continue;
                List<Integer> saved = group.marshalLine389;
                if (saved == null || saved.size() < 2) continue;
                ArmyDesk$BorderPaint paint = ArmyDesk.paintBorder(batch, saved.subList(1, saved.size()), saved.get(0),
                        scale, LINE, 8, false);
                if (paint.drew) {
                    FrontRoster.label(paint.labelX, paint.labelY);
                    UiLayout.label(batch, group.name + " · 元帅线", paint.labelX, paint.labelY, LINE, 0.80f);
                }
            }
        } finally {
            batch.setColor(r, g, b, a);
        }
    }
}
