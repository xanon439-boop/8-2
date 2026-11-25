package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.Map;
import java.util.Set;

/**
 * v332：海军图标改成和陆军师团图标同一套规则。
 *  - 尺寸：与陆军相同（文字高 + 15，远景 + 10，限 23–35）；
 *  - 外形：长方形牌子，上半部舰种图，下半部左国旗、右舰船数，右侧竖排绿条（组织度）黄条（耐久）；
 *  - 排列：同一海格的本国 / 盟国 / 敌国牌子横排，以海格中心居中（陆军同省多个牌子也是横排居中）；
 *  - 港内舰队：牌子放在港口下方，并画一条连线；
 *  - 状态：不再挂一串彩色小方块，只在缺油或航线受阻时在牌子右上角标红色“!”。
 */
final class Navy332 {
    private Navy332() {}

    private static final Color TINT = new Color();
    private static final Color LOWER = new Color();
    private static final Color SHADOW = new Color(0f, 0f, 0f, 0.55f);
    private static final Color EDGE = new Color(0.10f, 0.11f, 0.12f, 1f);
    private static final Color PICKED = new Color(1f, 0.86f, 0.25f, 1f);
    private static final Color PANEL = new Color(0.08f, 0.09f, 0.10f, 1f);
    private static final Color GREEN = new Color(0.25f, 0.95f, 0.35f, 1f);
    private static final Color YELLOW = new Color(1f, 0.86f, 0.12f, 1f);
    private static final Color ALERT = new Color(0.86f, 0.16f, 0.12f, 1f);

    /** 与 DivisionCounters 相同的牌子高度。 */
    static int height(float scale) {
        int h = CFG.TEXT_HEIGHT + (scale < 0.35f ? 10 : 15);
        return Math.max(23, Math.min(35, h));
    }

    private static int digitW(int h) {
        return Math.max(5, h / 5);
    }

    static int bodyWidth(int h, int count) {
        int digits = Integer.toString(Math.max(0, count)).length();
        int num = digits * digitW(h) + 3;
        return Math.max(h, (h / 2 - 1) + num + 5);
    }

    static int totalWidth(int h, int count, boolean meters) {
        return bodyWidth(h, count) + (meters ? Ui331.panelW(h) + 1 : 0);
    }

    /** 取代 FleetBadges.normal。 */
    static void normal(SpriteBatch batch, float scale, Map map) {
        Color keep = batch.getColor();
        float r = keep.r, g = keep.g, b = keep.b, a = keep.a;
        try {
            int h = height(scale);
            int gap = Math.max(3, CFG.PADDING / 2) + 3;
            for (Object o : map.entrySet()) {
                Map.Entry e = (Map.Entry) o;
                int cell = ((Integer) e.getKey()).intValue();
                int[] counts = (int[]) e.getValue();
                Province p = FrontlineRules.province(cell);
                if (p == null || counts == null) continue;
                int cx = SeaMap.x(p, scale);
                int cy = SeaMap.y(p, scale);
                boolean port = !p.getSeaProvince();

                int[] status = new int[3];
                boolean[] meters = new boolean[3];
                int[] widths = new int[3];
                int total = 0;
                int n = 0;
                for (int k = 0; k < 3 && k < counts.length; k++) {
                    if (counts[k] <= 0) continue;
                    long key = (long) cell * 3L + k;
                    int st = 1;
                    if (k == 0) {
                        Object v = FleetBadges.VOYAGE_STATUS.get(Long.valueOf(key));
                        st = v instanceof Integer ? ((Integer) v).intValue() : 1 << (port ? 2 : 1);
                    }
                    status[k] = st;
                    meters[k] = st != 0x80;
                    widths[k] = totalWidth(h, counts[k], meters[k]);
                    total += widths[k];
                    n++;
                }
                if (n == 0) continue;
                total += (n - 1) * gap;
                int x = cx - total / 2;
                int y = port ? cy + h / 2 + 4 : cy - h / 2;
                for (int k = 0; k < 3 && k < counts.length; k++) {
                    if (counts[k] <= 0) continue;
                    int w = widths[k];
                    if (FleetBadges.inside(x, y, w, h)) {
                        long key = (long) cell * 3L + k;
                        Set flags = (Set) MapCounters.NAVAL_FLAGS.get(Long.valueOf(key));
                        int civ = FleetBadges.primaryFlag(key, flags);
                        int[] grp = (int[]) SeaBattle.groups.get(Long.valueOf(key));
                        int type = grp == null ? 0 : SeaBattle.type(grp);
                        double green = grp == null || grp.length < 6 ? 0.0 : grp[5] / (counts[k] * 100.0);
                        double yellow = grp == null || grp.length < 7 ? 0.0 : grp[6] / (counts[k] * 100.0);
                        if (port) BattlePlans.segment(batch, cx, cy, x + w / 2, y, 2, EDGE);
                        FleetOverlay.box(cell, k, x, y, w, h);
                        counter(batch, x, y, h, civ, counts[k], type, green, yellow, status[k], meters[k], false);
                    }
                    x += w + gap;
                }
            }
        } finally {
            batch.setColor(r, g, b, a);
        }
    }

    /** 一个牌子，画法同陆军师团牌子。 */
    static void counter(SpriteBatch batch, int x, int y, int h, int civ, int count, int type,
                        double green, double yellow, int status, boolean meters, boolean selected) {
        int w = bodyWidth(h, count);
        if (civ > 0) DivisionCounters.paintCountry(civ, TINT);
        else TINT.set(0.20f, 0.30f, 0.45f, 1f);
        LOWER.set(TINT.r * 0.79f, TINT.g * 0.79f, TINT.b * 0.79f, 1f);
        int lower = Math.max(9, h / 3 + 1);
        int iconH = h - lower;

        AdaptiveUi$Theme.rect(batch, x + 2, y + 2, w, h, SHADOW);
        AdaptiveUi$Theme.rect(batch, x, y, w, h, selected ? PICKED : EDGE);
        AdaptiveUi$Theme.rect(batch, x + 1, y + 1, w - 2, h - 2, TINT);
        int iw = Math.max(1, iconH - 2);
        FleetBadges.icon(batch, type, x + (w - iw) / 2, y + 2, iw, Math.max(1, iconH - 3));
        AdaptiveUi$Theme.rect(batch, x + 1, y + iconH, w - 2, 1, LOWER);

        int fy = y + iconH + 1;
        int fh = Math.max(1, lower - 2);
        if (civ > 0) MapCounters.flag(batch, civ, x + 2, fy, h / 2 - 1, fh);
        String num = Integer.toString(count);
        int nw = num.length() * digitW(h) + 3;
        UiLayout.text(batch, num, x + w - nw - 2, fy, nw, fh, DivisionCounters.numberColor(TINT), true);

        if ((status & ((1 << 5) | (1 << 6))) != 0) {
            int s = Math.max(7, h / 3);
            AdaptiveUi$Theme.rect(batch, x + w - s - 1, y + 1, s, s, ALERT);
            UiLayout.text(batch, "!", x + w - s - 1, y + 1, s, s, Color.WHITE, true);
        }

        if (meters) {
            int bw = Ui331.barW(h);
            int px = x + w + 1;
            AdaptiveUi$Theme.rect(batch, px, y, Ui331.panelW(h), h, PANEL);
            DivisionCounters.drawMeter(batch, px + 1, y + 1, bw, h - 2, green, GREEN);
            DivisionCounters.drawMeter(batch, px + 2 + bw, y + 1, bw, h - 2, yellow, YELLOW);
        }
    }
}
