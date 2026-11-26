package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.List;

/**
 * v354：“外交态势”地图模式（参照钢铁雄心4的外交地图）。以玩家国家为中心给各国上色：
 *  本国 深蓝 · 交战 红 · 盟友 蓝 · 本国傀儡 / 宗主 青 · 有通行权 青绿 · 禁运 紫 ·
 *  其余按关系：友好（≥50）绿、冷淡（≤−50）橙、中立 灰。
 *  点省份显示：国家、态势、关系值、对本国的威胁分（电脑往边境放兵用的同一套）、宣称、师数。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Stance354 extends View_Type {
    static int view = -1;
    private static ViewsManager installed;
    private static int previous = -1;

    private static final Color SELF = new Color(0.16f, 0.28f, 0.55f, 0.92f);
    private static final Color WAR = new Color(0.82f, 0.18f, 0.16f, 0.92f);
    private static final Color ALLY = new Color(0.25f, 0.50f, 0.90f, 0.92f);
    private static final Color PUPPET = new Color(0.20f, 0.70f, 0.80f, 0.92f);
    private static final Color ACCESS = new Color(0.25f, 0.70f, 0.55f, 0.92f);
    private static final Color EMBARGO = new Color(0.58f, 0.32f, 0.72f, 0.92f);
    private static final Color FRIEND = new Color(0.40f, 0.68f, 0.30f, 0.92f);
    private static final Color COLD = new Color(0.90f, 0.55f, 0.18f, 0.92f);
    private static final Color NEUTRAL = new Color(0.45f, 0.47f, 0.50f, 0.92f);
    private static final Color NONE = new Color(0.27f, 0.29f, 0.31f, 0.92f);

    static void install(ViewsManager vm) {
        try {
            installed = vm;
            previous = -1;
            view = vm.registerResourceView(new Stance354(), new Game_Render$Renderer() {
                public void draw(SpriteBatch b) {
                    if (CFG.game == null || CFG.map == null) return;
                    Game_Render_Province.drawResourceProvinces(b);
                    Game_Render_Province.drawProvincesBorder_Only_CivilizationBorder_InGame(b);
                    CFG.game.drawActiveProvinceBorder(b);
                }

                public void drawMapDetails(SpriteBatch b) {
                }

                public void drawWithoutScale(SpriteBatch b) {
                    try {
                        CFG.game.drawCities_FogOfWarDiscovery(b, CFG.map.getMapScale().getCurrentScale());
                    } catch (RuntimeException ex) {
                        // 忽略
                    }
                }
            }, new Game_Render_Province$DrawProvinces() {
                public void draw(SpriteBatch b) {
                    land(b);
                }
            });
        } catch (RuntimeException ex) {
            view = -1;
        }
    }

    static boolean active() {
        return view >= 0 && CFG.viewsManager != null && installed == CFG.viewsManager
                && CFG.viewsManager.getActiveViewID() == view;
    }

    static void toggle() {
        if (view < 0 || CFG.viewsManager == null || CFG.menuManager == null) return;
        int to;
        if (active()) {
            to = previous >= 0 ? previous : 0;
        } else {
            previous = CFG.viewsManager.getActiveViewID();
            to = view;
        }
        CFG.viewsManager.setActiveViewID(to, false);
        CFG.menuManager.setVisible_InGame_MapModes(false);
        CFG.setRender_3(true);
    }

    /** 地图模式菜单：加在最后。 */
    static void rows(SliderMenu menu, List list, int h) {
        if (view < 0) return;
        int y = 0;
        for (Object o : list) {
            MenuElement e = (MenuElement) o;
            y = Math.max(y, e.getPosY() + e.getHeight());
        }
        list.add(new Mode(menu, y, h));
    }

    static boolean modeAction(SliderMenu menu, int i) {
        if (i < 0 || i >= menu.getMenuElementsSize()) return false;
        if (!(menu.getMenuElement(i) instanceof Mode)) return false;
        toggle();
        return true;
    }

    static final class Mode extends Button_Options_NS_MapModes {
        final SliderMenu menu;

        Mode(SliderMenu menu, int y, int h) {
            super(-2, "外交态势", -1, CFG.PADDING * 2, y, CFG.BUTTON_WIDTH, h, true, true);
            this.menu = menu;
        }

        protected boolean getCheckboxState() {
            return active();
        }

        protected int getWidth() {
            return menu == null ? CFG.BUTTON_WIDTH : menu.getWidth() - CFG.PADDING * 4;
        }
    }

    // ------------------------------------------------------------------ 上色

    static int kind(int me, int t) {
        Game g = CFG.game;
        if (t <= 0) return -1;
        if (t == me) return 0;
        if (me <= 0) return 8;
        try {
            if (g.getCivsAtWar(me, t)) return 1;
            if (g.isAlly(me, t)) return 2;
            Civilization ct = g.getCiv(t), cm = g.getCiv(me);
            if (ct.getPuppetOfCivID() == me || cm.getPuppetOfCivID() == t) return 3;
            if (g.getMilitaryAccess(me, t) > 0 || g.getMilitaryAccess(t, me) > 0) return 4;
            if (Dip345.embargoed(me, t) || Dip345.embargoed(t, me)) return 5;
            float r = g.getCivRelation_OfCivB(me, t);
            if (r >= 50) return 6;
            if (r <= -50) return 7;
        } catch (RuntimeException ex) {
            // 中立
        }
        return 8;
    }

    private static final String[] NAMES = {"本国", "交战", "盟友", "宗主 / 傀儡", "通行权", "禁运", "友好", "冷淡", "中立"};
    private static final Color[] COLORS = {SELF, WAR, ALLY, PUPPET, ACCESS, EMBARGO, FRIEND, COLD, NEUTRAL};

    static void land(SpriteBatch b) {
        Game g = CFG.game;
        if (g == null) return;
        Color keep = b.getColor();
        float r = keep.r, gg = keep.g, bb = keep.b, a = keep.a;
        int me = FrontRoster.country();
        for (int i = 0; i < CFG.NUM_OF_PROVINCES_IN_VIEW; i++) {
            Province p = g.getProvince(g.getProvinceInViewID(i));
            if (p == null || p.getSeaProvince() || p.getWasteland() >= 0) continue;
            int k = kind(me, p.getCivID());
            b.setColor(k < 0 ? NONE : COLORS[k]);
            p.drawLandProvince(b);
        }
        b.setColor(r, gg, bb, a);
    }

    protected MenuElement_Hover getProvinceInformations() {
        try {
            Game g = CFG.game;
            Province p = g.getProvince(g.getActiveProvinceID());
            if (p == null || p.getSeaProvince()) return null;
            int t = p.getCivID();
            int me = FrontRoster.country();
            if (t <= 0) return SupplyView.wrap(p.getName() + "\n无主地区");
            Civilization c = g.getCiv(t);
            StringBuilder sb = new StringBuilder(c.getCivName());
            int k = kind(me, t);
            sb.append(" · ").append(k >= 0 ? NAMES[k] : "—");
            if (k != 0 && me > 0) {
                sb.append("\n关系 ").append(Math.round(g.getCivRelation_OfCivB(me, t)));
                if (k != 1) {
                    double th = Border353.threat(me, t);
                    String s = "对本国威胁 " + String.format(java.util.Locale.ROOT, "%.1f", th);
                    sb.append(" · ").append(th >= 4 ? Hi341.c(Hi341.RED, s) : th >= 2.5 ? Hi341.c(Hi341.GOLD, s) : s);
                }
                try {
                    if (WarDiplomacyRules.claimThreatsOn(me).contains(t)) sb.append("\n").append(Hi341.c(Hi341.RED, "对本国有宣称"));
                    if (WarDiplomacyRules.claimThreatsOn(t).contains(me)) sb.append("\n").append(Hi341.c(Hi341.GOLD, "本国对其有宣称"));
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
            try {
                if (DivisionRuntime.active(t)) {
                    DivisionModel$State st = DivisionRuntime.state(t);
                    sb.append("\n师 ").append(st == null || st.divisions == null ? 0 : st.divisions.size());
                }
            } catch (RuntimeException ex) {
                // 忽略
            }
            if (c.isAtWar()) sb.append(" · 正在打仗");
            String ps = Politics356.summary(t);
            if (ps != null) sb.append("\n").append(ps);
            sb.append("\n").append(Hi341.c(Hi341.GOLD, "图例：红 交战 · 蓝 盟友 · 青 宗主/傀儡 · 青绿 通行权 · 紫 禁运 · 绿 友好 · 橙 冷淡 · 灰 中立"));
            return SupplyView.wrap(sb.toString());
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
