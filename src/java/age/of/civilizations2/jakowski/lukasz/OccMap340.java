package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.List;

/**
 * v341：“占领区”地图模式。
 *  占领区按抵抗度上色：绿（0）→ 黄（50）→ 红（100）；本国非占领领土浅灰，其他国家深灰。
 *  点省份显示：占领者、法理拥有者、抵抗、顺从、产出系数、驻军师数。
 *  入口：地图模式菜单里的“占领区抵抗”，或 大纲 → 占领区 → “在地图上显示”。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class OccMap340 extends View_Type {
    static int view = -1;
    private static ViewsManager installed;
    private static int previous = -1;

    private static final Color OWN = new Color(0.45f, 0.50f, 0.55f, 0.9f);
    private static final Color OTHER = new Color(0.27f, 0.29f, 0.31f, 0.9f);
    private static final Color TINT = new Color();

    static void install(ViewsManager vm) {
        try {
            installed = vm;
            previous = -1;
            view = vm.registerResourceView(new OccMap340(), new Game_Render$Renderer() {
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

    /** 加到地图模式菜单底部（同 NavalPressureMap.addMode）。 */
    static void addMode(List list, int h) {
        if (view < 0) return;
        int y = 0;
        for (Object o : list) {
            MenuElement e = (MenuElement) o;
            y = Math.max(y, e.getPosY() + e.getHeight());
        }
        int x = CFG.PADDING * 2;
        list.add(new CampaignWindow$PageButton("占领区抵抗", x, y, CFG.BUTTON_WIDTH - x * 2, h, false, false,
                new Runnable() { public void run() { toggle(); } }));
    }

    private static Color color(Province p, int me) {
        if (Occ340.occupied(p)) {
            float r = Math.max(0f, Math.min(100f, Occ340.resist(p))) / 100f;
            if (r < 0.5f) {
                float t = r / 0.5f;
                TINT.set(0.20f + 0.75f * t, 0.70f + 0.10f * t, 0.25f - 0.05f * t, 0.92f);
            } else {
                float t = (r - 0.5f) / 0.5f;
                TINT.set(0.95f - 0.10f * t, 0.80f - 0.65f * t, 0.20f - 0.10f * t, 0.92f);
            }
            return TINT;
        }
        return p.getCivID() == me && me > 0 ? OWN : OTHER;
    }

    static void land(SpriteBatch b) {
        Game g = CFG.game;
        if (g == null) return;
        Color keep = b.getColor();
        float r = keep.r, gg = keep.g, bb = keep.b, a = keep.a;
        int me = FrontRoster.country();
        for (int i = 0; i < CFG.NUM_OF_PROVINCES_IN_VIEW; i++) {
            Province p = g.getProvince(g.getProvinceInViewID(i));
            if (p == null || p.getSeaProvince() || p.getWasteland() >= 0) continue;
            b.setColor(color(p, me));
            p.drawLandProvince(b);
        }
        b.setColor(r, gg, bb, a);
    }

    private static String civ(int id) {
        try {
            return CFG.game.getCiv(id).getCivName();
        } catch (RuntimeException ex) {
            return "—";
        }
    }

    protected MenuElement_Hover getProvinceInformations() {
        try {
            Province p = CFG.game.getProvince(CFG.game.getActiveProvinceID());
            if (p == null) return null;
            StringBuilder sb = new StringBuilder(p.getName());
            if (!Occ340.occupied(p)) {
                sb.append("\n").append(civ(p.getCivID())).append(" 本土 · 不是占领区");
            } else {
                int occ = p.getCivID();
                int garrison = 0;
                try {
                    for (Object o : DivisionRuntime.state(occ).divisions) {
                        DivisionModel$Division d = (DivisionModel$Division) o;
                        if (d != null && d.men > 0 && d.province == p.getProvinceID()) garrison++;
                    }
                } catch (RuntimeException ex) {
                    garrison = 0;
                }
                sb.append("\n").append(Occ340.warOccupied(p) ? "占领者 " : "拥有者 ").append(civ(occ))
                        .append(" · 法理属于 ").append(civ(p.getTrueOwnerOfProvince()));
                float rs = Occ340.resist(p);
                String rt = "抵抗 " + Math.round(rs) + "%";
                sb.append("\n").append(rs >= 50 ? Hi341.c(Hi341.RED, rt) : rs < 25 ? Hi341.c(Hi341.GREEN, rt) : rt)
                        .append(" · 顺从 ").append(Math.round(Occ340.comply(p))).append("% · ")
                        .append(Hi341.c(Hi341.GOLD, "产出 " + Math.round(Occ340.factor(p, occ) * 100) + "%"));
                String gt = "自动驻军 " + Occ340.garrison(p) + " / " + Occ340.need(p, occ) + " 人";
                sb.append("\n").append(Occ340.fill(p, occ) < 0.5 ? Hi341.c(Hi341.RED, gt + "（不足）") : gt)
                        .append(" · 省内 ").append(garrison).append(" 个师 · ").append(Hi341.c(Hi341.GOLD, Law341.OCC[Law341.occ(occ)]));
                if (Occ340.sabotage(p) > 0) sb.append("\n").append(Hi341.c(Hi341.RED, "遭到破坏：产出减半，还剩 " + Occ340.sabotage(p) + " 回合"));
                if (!Occ340.warOccupied(p)) sb.append("\n").append(Hi341.c(Hi341.GREEN, "非核心领土 · 顺从达到 80% 时获得核心"));
                else if (Occ340.resist(p) >= 60) sb.append("\n").append(Hi341.c(Hi341.RED, "抵抗很高：驻军不足 1/4 且没有部队时会起义"));
            }
            return SupplyView.wrap(sb.toString());
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
