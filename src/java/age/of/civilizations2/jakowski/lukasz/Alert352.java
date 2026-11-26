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
    /** 旧提醒条的条目：每回合（或有变化时）只在下令阶段算一次，平时用缓存。 */
    private static List<Item> legacyCache = new ArrayList<Item>();
    private static Object legacyGame;
    private static int legacyCiv = -1;
    private static int legacyTurn = -1;

    static boolean orders() {
        try {
            return CFG.gameAction != null && CFG.gameAction.getActiveTurnState() == Game_Action$TurnStates.INPUT_ORDERS;
        } catch (RuntimeException ex) {
            return false;
        }
    }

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
        Alert352 head = (Alert352) menu.getMenuElement(first);
        int x = head.start;
        int step = head.getWidth() + CFG.PADDING;
        int room = Math.max(1, (menu.getWidth() - head.start + CFG.PADDING) / Math.max(1, step));
        room = Math.min(room, SLOTS);
        List<Item> shown = items;
        if (items.size() > room) {
            shown = new ArrayList<Item>(items.subList(0, room - 1));
            shown.add(more(items.subList(room - 1, items.size())));
        }
        boolean moved = false;
        for (int i = 0; i < SLOTS; i++) {
            Alert352 b = (Alert352) menu.getMenuElement(first + i);
            Item it = i < shown.size() ? shown.get(i) : null;
            boolean show = it != null;
            if (b.getVisible() != show) {
                b.setVisible(show);
                moved = true;
            }
            if (!show) {
                b.item = null;
                continue;
            }
            b.iImageID = it.image;
            b.iBGImageID = it.bg;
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

    /** 放不下时最后一格折成“更多 N 项”，点开列出剩下的提醒，逐条可点。 */
    private static Item more(final List<Item> rest) {
        final List<Item> copy = new ArrayList<Item>(rest);
        Item m = new Item("更多提醒", Images.diplo_trade, Images.messages);
        m.count = copy.size();
        for (Item it : copy) m.lines.add(title(it));
        m.action = new Runnable() {
            public void run() {
                List<String> rows = new ArrayList<String>();
                for (Item it : copy) {
                    String mark = it.bg == Images.messages_r ? Hi341.WARN : it.bg == Images.messages_g ? Hi341.GOOD : "";
                    rows.add(mark + title(it) + (it.lines.isEmpty() ? "" : " · " + it.lines.get(0)) + (it.action != null ? " ›" : ""));
                }
                OrderMenu.show("更多提醒", rows, new OrderMenu$Pick() {
                    public void choose(int i) {
                        if (i < 0 || i >= copy.size() || copy.get(i).action == null) return;
                        try {
                            copy.get(i).action.run();
                        } catch (RuntimeException ex) {
                            FieldTouch.note("无法打开对应界面");
                        }
                    }
                }, null);
            }
        };
        return m;
    }

    static boolean click(SliderMenu menu, int index) {
        if (index < 0 || index >= menu.getMenuElementsSize()) return false;
        MenuElement e = menu.getMenuElement(index);
        if (!(e instanceof Alert352)) return false;
        Alert352 b = (Alert352) e;
        if (!b.getVisible() || b.item == null || b.item.action == null) return true;
        if (game != CFG.game || civ <= 0 || civ != FrontRoster.country() || !orders()) return true;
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
            if (s == null || s.isEmpty()) continue;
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
            final int me = civ;
            int n = Core357.list(civ, false).size();
            if (n > 0) {
                Item it = put(map, "可整合领土", Images.editor_city, Images.messages_g);
                it.count = n;
                it.lines.add(n + " 个非核心省份顺从度已达 80%，可花政治点数整合为核心（每省 " + Core357.COST + " PP，" + Core357.DAYS + " 天）");
                it.action = new Runnable() { public void run() { Core357.open(me); } };
            }
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            news(map);
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            danger(map, civ);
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
        int free = ResearchUi.free(civ);
        if (free > 0) {
            Research$State st = Research.state(civ);
            boolean any = false;
            for (Object p : Research.catalog.values()) {
                if (Research.eligible(st, (Research$Project) p)) {
                    any = true;
                    break;
                }
            }
            if (!any) free = 0;
        }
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
        long floor = Math.max(100L, ManpowerSupport.mobilized(c) / 100L);
        if (missing - Math.max(0L, have) < floor) return;
        Item it = put(map, "人力不足", Images.diplo_popstability, Images.messages_r);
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

    /** v356：世界新闻（换届、内战、傀儡化）。未读的计数；点开看最近 15 条并标为已读。 */
    private static void news(Map<String, Item> map) {
        final List<Politics356.News> all = Politics356.NEWS;
        int unread = all.size() - Politics356.seen;
        if (unread <= 0) return;
        Item it = put(map, "世界新闻", Images.transfer_control, Images.messages);
        it.count = unread;
        for (int i = all.size() - 1; i >= Politics356.seen && i >= all.size() - 5; i--) it.lines.add(all.get(i).text);
        it.action = new Runnable() {
            public void run() {
                final List<Politics356.News> list = new ArrayList<Politics356.News>();
                for (int i = all.size() - 1; i >= 0 && list.size() < 15; i--) list.add(all.get(i));
                Politics356.seen = all.size();
                sampled = 0;
                List<String> rows = new ArrayList<String>();
                for (Politics356.News n : list) rows.add("第 " + n.turn + " 回合 · " + n.text + " ›");
                OrderMenu.show("世界新闻", rows, new OrderMenu$Pick() {
                    public void choose(int i) {
                        if (i < 0 || i >= list.size()) return;
                        try {
                            int cap = CFG.game.getCiv(list.get(i).civ).getCapitalProvinceID();
                            if (cap >= 0) Danger354.focus(cap);
                        } catch (RuntimeException ex) {
                            // 忽略
                        }
                    }
                }, null);
            }
        };
    }

    /** v354：包围 / 濒临包围 / 弱势战线（Danger354 每回合算一次）。 */
    private static void danger(Map<String, Item> map, int civ) {
        Danger354.refresh(civ);
        List<Danger354.Spot> spots = Danger354.spots(civ);
        if (spots.isEmpty()) return;
        String[] keys = {"部队被包围", "濒临包围", "战线薄弱"};
        int[] icons = {Images.skull, Images.provinces, Images.diplo_plunder};
        for (int kind = 0; kind < 3; kind++) {
            final List<Danger354.Spot> list = new ArrayList<Danger354.Spot>();
            for (Danger354.Spot s : spots) if (s.kind == kind) list.add(s);
            if (list.isEmpty()) continue;
            Item it = put(map, keys[kind], icons[kind], Images.messages_r);
            int div = 0;
            for (Danger354.Spot s : list) div += s.divisions;
            it.count = kind == 2 ? list.size() : div;
            if (kind == 0) it.lines.add(div + " 个师在 " + list.size() + " 个省连不回首都，补给和补员会中断");
            if (kind == 1) it.lines.add(div + " 个师所在的省只剩一条友方通路");
            if (kind == 2) it.lines.add(list.size() + " 个边境省份的敌方进攻优势达到 1.3 以上");
            for (int i = 0; i < list.size() && i < 5; i++) it.lines.add(row(list.get(i)));
            if (list.size() > 5) it.lines.add("……共 " + list.size() + " 处");
            final String title = keys[kind];
            it.action = new Runnable() {
                public void run() {
                    if (list.size() == 1) {
                        Danger354.focus(list.get(0).province);
                        return;
                    }
                    List<String> rows = new ArrayList<String>();
                    for (Danger354.Spot s : list) rows.add(row(s) + " ›");
                    OrderMenu.show(title, rows, new OrderMenu$Pick() {
                        public void choose(int i) {
                            if (i >= 0 && i < list.size()) Danger354.focus(list.get(i).province);
                        }
                    }, null);
                }
            };
        }
    }

    private static String row(Danger354.Spot s) {
        StringBuilder sb = new StringBuilder(Danger354.name(s.province));
        if (s.kind == 2) {
            String e;
            try {
                e = CFG.game.getCiv(s.enemy).getCivName();
            } catch (RuntimeException ex) {
                e = "敌方";
            }
            sb.append(" · ").append(e).append(" 优势 ").append(String.format(java.util.Locale.ROOT, "%.1f", s.ratio));
            sb.append(" · 我方 ").append(s.divisions).append(" 师");
        } else {
            sb.append(" · ").append(s.divisions).append(" 师");
        }
        return sb.toString();
    }

    /** 原来右下角文字提醒条的条目，按名称合并，图标对应原版消息图标。 */
    private static void legacy(Map<String, Item> map, int civ) {
        boolean stale = legacyGame != CFG.game || legacyCiv != civ || legacyTurn != Game_Calendar.TURN_ID || Hoi4Hud.alertsDirty;
        if (stale && orders()) {
            List<Item> fresh = new ArrayList<Item>();
            Map<String, Item> m = new LinkedHashMap<String, Item>();
            List list = Hoi4Hud.collectAlerts(civ);
            if (list != null) for (Object o : list) {
                Hoi4Hud$AlertItem a = (Hoi4Hud$AlertItem) o;
                if (a == null || a.label == null) continue;
                String key = a.label;
                if (key.contains("科研")) continue; // 与“科研空位”重复，且那条要求真有可研究项目
                int bg = a.tone == IndustryUi$StockCard.DANGER ? Images.messages_r
                        : a.tone == IndustryUi$StockCard.GOOD ? Images.messages_g : Images.messages;
                Item it = put(m, key, icon(key), bg);
                it.count++;
                if (it.action == null) it.action = a.action;
                if (it.lines.isEmpty()) it.lines.add(hint(key));
            }
            fresh.addAll(m.values());
            legacyCache = fresh;
            legacyGame = CFG.game;
            legacyCiv = civ;
            legacyTurn = Game_Calendar.TURN_ID;
            Hoi4Hud.alertsDirty = false;
        } else if (legacyCiv != civ || legacyGame != CFG.game) {
            legacyCache = new ArrayList<Item>();
        }
        for (Item it : legacyCache) if (!map.containsKey(it.key)) map.put(it.key, it);
    }

    /** 只用原版消息栏本来就在用的图标，尺寸和底框一致。 */
    private static int icon(String key) {
        if (key.contains("民工")) return Images.b_workshop;
        if (key.contains("军工")) return Images.b_armoury;
        if (key.contains("国策")) return Images.top_diplomacy_points;
        if (key.contains("缺装")) return Images.development_down;
        if (key.contains("断补")) return Images.difficulty_hell;
        if (key.contains("超编")) return Images.diplo_war;
        if (key.contains("宣称")) return Images.diplo_war_preparations;
        if (key.contains("封锁")) return Images.diplo_rivals;
        if (key.contains("决议")) return Images.diplo_guarantee_gives;
        if (key.contains("顾问")) return Images.diplo_lord;
        if (key.contains("舰船") || key.contains("舰队")) return Images.b_port;
        if (key.contains("师团")) return Images.b_tower;
        return Images.diplo_trade;
    }

    private static String hint(String key) {
        if (key.contains("民工")) return "有民用工厂产能没有用上（没有分配建设或贸易）";
        if (key.contains("军工")) return "有军工厂没有分配生产线";
        if (key.contains("国策")) return "当前没有进行中的国策";
        if (key.contains("缺装")) return "有师的装备齐备率低于 85%";
        if (key.contains("断补")) return "有师处于补给不足状态，战力会下降";
        if (key.contains("超编")) return "有作战计划的师数超过将领可指挥上限（" + Generals.maxDivisions + " 个师）";
        if (key.contains("宣称")) return "有已经制造完成的宣称，可以据此宣战";
        if (key.contains("封锁")) return "有沿海海域敌方占优或袭扰压力过高";
        if (key.contains("决议")) return "有满足条件、可以执行的决议";
        if (key.contains("顾问")) return "有可以任命的顾问";
        if (key.contains("舰船")) return "本土预备队里有舰船还没编入舰队";
        if (key.contains("舰队")) return "有舰队停在港内或没有任务";
        if (key.contains("师团")) return "有师既没有在移动，也没有编入作战计划";
        return "";
    }
}
