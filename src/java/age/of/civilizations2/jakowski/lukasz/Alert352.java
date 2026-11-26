package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v352：所有提醒统一放进原版消息栏，外观和原版消息完全一样（底框、图标、国旗、动画），
 * 同类事项只占一格，左下角显示数量；点按直接打开对应界面，长按/悬停看说明。
 *
 * 来源：
 *  - 原来 GPT 加的：科研空位、空闲船坞、停工船坞、燃油（不足 / 耗尽 / 满仓）
 *  - 原来右下角文字提醒条的全部条目（闲置民工、空闲国策、缺装预警、部队断补、战线超编、宣称就绪、
 *    海域封锁、可执行决议、可任命顾问、预备舰船），那条文字提醒条不再显示，避免重复
 *  - 新增：资源短缺、人力不足、占领区抵抗高涨
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Alert352 extends Button_Message {
    static final int SLOTS = 18;

    private static final class Item {
        final String key;
        final int image;
        final int bg;
        int count;
        final List<String> lines = new ArrayList<String>();
        Runnable action;

        Item(String key, int image, int bg) {
            this.key = key;
            this.image = image;
            this.bg = bg;
        }
    }

    private final int start;
    private Item item;
    private String badge = "";

    private Alert352(int x) {
        super(x, 0, -1, 0, Images.messages, Images.messages);
        start = x;
        setVisible(false);
    }

    // ------------------------------------------------------------------ 消息栏接口

    static void add(List list, int x) {
        for (int i = 0; i < SLOTS; i++) list.add(new Alert352(x));
    }

    private static Object game;
    private static int civ = -1;
    private static int turn = -1;
    private static long sampled;
    private static List<Item> items = new ArrayList<Item>();

    static void update(SliderMenu menu) {
        int n = menu.getMenuElementsSize();
        int first = n - SLOTS;
        if (first < 0 || !(menu.getMenuElement(first) instanceof Alert352)) return;
        int who = CFG.SPECTATOR_MODE ? -1 : FrontRoster.country();
        if (who <= 0 || CFG.game == null || who >= CFG.game.getCivsSize()) {
            civ = -1;
            items = new ArrayList<Item>();
        } else {
            long now = System.nanoTime();
            if (game != CFG.game || civ != who || turn != Game_Calendar.TURN_ID || now - sampled > 2000000000L) {
                game = CFG.game;
                civ = who;
                turn = Game_Calendar.TURN_ID;
                sampled = now;
                items = collect(who);
            }
        }
        boolean moved = false;
        int x = ((Alert352) menu.getMenuElement(first)).start;
        for (int i = 0; i < SLOTS; i++) {
            Alert352 b = (Alert352) menu.getMenuElement(first + i);
            Item it = i < items.size() ? items.get(i) : null;
            boolean show = it != null;
            if (b.getVisible() != show) {
                b.setVisible(show);
                moved = true;
            }
            if (!show) {
                b.item = null;
                continue;
            }
            if (b.item == null || !b.item.key.equals(it.key)) {
                b.iImageID = it.image;
                b.iBGImageID = it.bg;
            }
            b.item = it;
            b.iFromCivID = civ;
            b.badge = it.count > 1 ? String.valueOf(it.count) : "";
            if (b.getPosX() != x) {
                b.setPosX(x);
                moved = true;
            }
            x += b.getWidth() + CFG.PADDING;
        }
        if (moved) menu.updateMenuElements_IsInView_XY();
    }

    static boolean click(SliderMenu menu, int index) {
        if (index < 0 || index >= menu.getMenuElementsSize()) return false;
        MenuElement e = menu.getMenuElement(index);
        if (!(e instanceof Alert352)) return false;
        Alert352 b = (Alert352) e;
        if (!b.getVisible() || b.item == null || b.item.action == null) return true;
        if (game != CFG.game || civ <= 0 || civ != FrontRoster.country()) return true;
        try {
            b.item.action.run();
        } catch (RuntimeException ex) {
            FieldTouch.note("无法打开对应界面");
        }
        sampled = 0;
        return true;
    }

    // ------------------------------------------------------------------ 外观

    @Override
    protected void drawText(SpriteBatch batch, int iTranslateX, int iTranslateY, boolean isActive) {
        super.drawText(batch, iTranslateX, iTranslateY, isActive);
        if (badge.isEmpty()) return;
        int x = getPosX() + CFG.PADDING + iTranslateX;
        int y = getPosY() + getHeight() - CFG.TEXT_HEIGHT - Math.max(1, CFG.PADDING / 2) + iTranslateY;
        CFG.drawTextWithShadow(batch, badge, x, y, Color.WHITE);
    }

    @Override
    protected void buildElementHover() {
        if (item == null) {
            menuElementHover = null;
            return;
        }
        List rows = new ArrayList();
        List line = new ArrayList();
        line.add(new MenuElement_Hover_v2_Element_Type_Image(item.image, CFG.PADDING, 0));
        line.add(new MenuElement_Hover_v2_Element_Type_Text(title(item), CFG.COLOR_BUTTON_GAME_TEXT_ACTIVE));
        rows.add(new MenuElement_Hover_v2_Element2(line));
        for (String s : item.lines) {
            List l = new ArrayList();
            l.add(new MenuElement_Hover_v2_Element_Type_Text(s));
            rows.add(new MenuElement_Hover_v2_Element2(l));
        }
        if (item.action != null) {
            List l = new ArrayList();
            l.add(new MenuElement_Hover_v2_Element_Type_Text("点按打开", CFG.COLOR_TEXT_MODIFIER_NEUTRAL));
            rows.add(new MenuElement_Hover_v2_Element2(l));
        }
        menuElementHover = new MenuElement_Hover_v2(rows);
    }

    private static String title(Item it) {
        return it.count > 1 ? it.key + " ×" + it.count : it.key;
    }

    // ------------------------------------------------------------------ 收集

    private static List<Item> collect(int civ) {
        Map<String, Item> map = new LinkedHashMap<String, Item>();
        try {
            research(map, civ);
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            docks(map, civ);
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            fuel(map);
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            resources(map, civ);
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            manpower(map, civ);
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            resistance(map, civ);
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            legacy(map, civ);
        } catch (RuntimeException ex) {
            // 跳过
        }
        List<Item> out = new ArrayList<Item>();
        // 红色（要马上处理）排前，其次原版蓝，最后绿色（可以做的好事）
        for (int pass = 0; pass < 3; pass++) {
            for (Item it : map.values()) {
                int rank = it.bg == Images.messages_r ? 0 : it.bg == Images.messages_g ? 2 : 1;
                if (rank == pass) out.add(it);
            }
        }
        while (out.size() > SLOTS) out.remove(out.size() - 1);
        return out;
    }

    private static Item put(Map<String, Item> map, String key, int image, int bg) {
        Item it = map.get(key);
        if (it == null) {
            it = new Item(key, image, bg);
            map.put(key, it);
        }
        return it;
    }

    private static void research(Map<String, Item> map, int civ) {
        int free = DeskNotice.research(civ);
        if (free <= 0) return;
        Item it = put(map, "科研空位", Images.research, Images.messages);
        it.count = free;
        it.lines.add("有 " + free + " 个研究槽空着，且有可研究的项目");
        it.action = new Runnable() { public void run() { TechView.open(); } };
    }

    private static void docks(Map<String, Item> map, int civ) {
        NavalRules$SavedState s = NavalDockWorks.saved(civ);
        if (s == null || s.dockyards <= 0) return;
        int ops = NavalIndustry.operationalDocks(civ, s);
        int idle = CapacityReadout.freeDockyards(s, ops);
        int stalled = Math.max(0, s.dockyards - ops);
        Runnable open = new Runnable() { public void run() { ProductionDesk.openShips(); } };
        if (idle > 0) {
            Item it = put(map, "空闲船坞", Images.b_port, Images.messages);
            it.count = idle;
            it.lines.add(idle + " 座船坞可以运作但没有分配工单");
            it.action = open;
        }
        if (stalled > 0) {
            Item it = put(map, "停工船坞", Images.b_port, Images.messages_r);
            it.count = stalled;
            it.lines.add(stalled + " 座船坞因缺料或其他原因无法运作");
            it.action = open;
        }
    }

    private static void fuel(Map<String, Item> map) {
        FuelHud$Reading r = FuelHud.read(false);
        if (r == null || r.status == 0) return;
        String key = r.notice();
        int bg = r.status == 1 || r.status == 2 ? Images.messages_r : Images.messages;
        Item it = put(map, key, Images.b_supply, bg);
        it.lines.add(String.format(java.util.Locale.ROOT, "库存 %.1f / %.1f · 每日净变化 %+.2f", r.stock, r.capacity, r.daily));
        if (r.daily < -1e-6) {
            it.lines.add("按当前收支可维持 " + r.days + " 天");
            it.count = 0;
        }
        it.action = new Runnable() { public void run() { FuelHud.details(); } };
    }

    private static void resources(Map<String, Item> map, int civ) {
        CampaignTrade$Result r = CampaignTrade.current323(civ);
        if (r == null) return;
        List<String> lines = new ArrayList<String>();
        for (int m = 0; m < Res322.N; m++) {
            int b = r.balance(m);
            if (b < 0) lines.add((m < ResourceUi.SHORT.length ? ResourceUi.SHORT[m] : "#" + m) + " 缺 " + (-b));
        }
        if (lines.isEmpty()) return;
        Item it = put(map, "资源短缺", Images.economy, Images.messages_r);
        it.count = lines.size();
        it.lines.addAll(lines);
        it.lines.add("缺料会拖慢工厂产出，可以进口或调整贸易法");
        it.action = new Runnable() { public void run() { IndustryUi.open(false, null); } };
    }

    private static void manpower(Map<String, Item> map, int civ) {
        DivisionModel$State st = DivisionRuntime.state(civ);
        if (st == null || st.divisions == null) return;
        long missing = 0;
        for (Object o : st.divisions.toArray()) {
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d == null || d.template == null) continue;
            missing += Math.max(0, d.template.manpower() - d.men);
        }
        if (missing <= 0) return;
        Civilization c = CFG.game.getCiv(civ);
        long have = ManpowerSupport.available(c);
        if (have >= missing) return;
        Item it = put(map, "人力不足", Images.population, Images.messages_r);
        it.lines.add("部队缺员 " + ManpowerSupport.fmt(missing) + "，可用人力只有 " + ManpowerSupport.fmt(Math.max(0, have)));
        it.lines.add("可以提高征兵法案，或减少新招部队");
        it.action = new Runnable() { public void run() { IndustryUi.open(false, null); } };
    }

    private static void resistance(Map<String, Item> map, int civ) {
        Civilization c = CFG.game.getCiv(civ);
        int high = 0;
        int revolt = 0;
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            Province p = CFG.game.getProvince(c.getProvinceID(i));
            if (p == null || !Occ340.occupied(p)) continue;
            float r = Occ340.resist(p);
            if (r >= 50f) high++;
            if (r >= 60f) revolt++;
        }
        if (high <= 0) return;
        Item it = put(map, "抵抗高涨", Images.diplo_revolution, Images.messages_r);
        it.count = high;
        it.lines.add(high + " 个占领省抵抗度在 50 以上，可能出现破坏和损失");
        if (revolt > 0) it.lines.add(revolt + " 个省达到 60，驻军不足时会起义");
        it.lines.add("打开占领地图查看驻军和占领法");
        it.action = new Runnable() {
            public void run() {
                if (!OccMap340.active()) OccMap340.toggle();
            }
        };
    }

    /** 原来右下角文字提醒条的条目，按名称合并，图标对应原版消息图标。 */
    private static void legacy(Map<String, Item> map, int civ) {
        List list = Hoi4Hud.collectAlerts(civ);
        if (list == null) return;
        for (Object o : list) {
            Hoi4Hud$AlertItem a = (Hoi4Hud$AlertItem) o;
            if (a == null || a.label == null) continue;
            String key = a.label;
            int bg = a.tone == IndustryUi$StockCard.DANGER ? Images.messages_r
                    : a.tone == IndustryUi$StockCard.GOOD ? Images.messages_g : Images.messages;
            Item it = put(map, key, icon(key), bg);
            it.count++;
            if (it.action == null) it.action = a.action;
            if (it.lines.isEmpty()) it.lines.add(hint(key));
        }
    }

    private static int icon(String key) {
        if (key.contains("民工")) return Images.b_workshop;
        if (key.contains("国策")) return Images.goal_unknown;
        if (key.contains("缺装")) return Images.armoury_ico;
        if (key.contains("断补")) return Images.difficulty_hell;
        if (key.contains("超编")) return Images.diplo_army;
        if (key.contains("宣称")) return Images.diplo_war_preparations;
        if (key.contains("封锁")) return Images.port_ico;
        if (key.contains("决议")) return Images.diplo_message;
        if (key.contains("顾问")) return Images.editor_leaders;
        if (key.contains("舰船")) return Images.army_sea;
        return Images.diplo_message;
    }

    private static String hint(String key) {
        if (key.contains("民工")) return "有民用工厂没有分配建设或贸易";
        if (key.contains("国策")) return "当前没有进行中的国策";
        if (key.contains("缺装")) return "有部队的装备齐备率偏低";
        if (key.contains("断补")) return "有部队补给不足，战力会下降";
        if (key.contains("超编")) return "战线上的师数超过将领能指挥的上限";
        if (key.contains("宣称")) return "宣称已经制造完成，可以据此宣战";
        if (key.contains("封锁")) return "有沿海海域被敌方封锁或袭扰";
        if (key.contains("决议")) return "有满足条件的决议可以执行";
        if (key.contains("顾问")) return "有可以任命的顾问";
        if (key.contains("舰船")) return "有已建成但未编入舰队的舰船";
        return "";
    }
}
