package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * v358d：右上角世界紧张度改成钢铁雄心4式的圆形仪表。
 *  - 外圈金属边框，中间一圈进度环：从正上方顺时针按紧张度填充，颜色由绿 → 金 → 红渐变；
 *  - 环内是深蓝色地球（经纬线），中间用大号字写百分比，下方小字“紧张度”；
 *  - 圆盘图案用 Pixmap 生成纹理，只在百分比整数变化时重画。
 */
final class Tension358 {
    private Tension358() {}

    private static final int SIZE = 160;
    private static Texture tex;
    private static int texPct = -1;

    private static final Color SHADOW = new Color(0f, 0f, 0f, 0.85f);
    private static final Color CAPTION = new Color(0.80f, 0.84f, 0.88f, 1f);

    /** 替换 Hoi4Hud.drawTensionInTop：在 (x, y, w, h) 内居中画一个圆形仪表。 */
    static void draw(SpriteBatch b, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        float t = 0f;
        try {
            t = WorldTension.get();
        } catch (RuntimeException ex) {
            t = 0f;
        }
        int pct = Math.max(0, Math.min(100, Math.round(t)));
        Color old = b.getColor().cpy();
        try {
            int d = Math.min(w, h);
            int cx = x + (w - d) / 2;
            int cy = y + (h - d) / 2;
            Texture tx = texture(pct);
            if (tx != null) {
                b.setColor(Color.WHITE);
                b.draw(tx, cx, -(cy + d), d, d, 0, 0, SIZE, SIZE, false, false);
            }
            // 百分比：放大字号，带阴影；数字中心放在 42% 高度，“紧张度”放在数字下方留足间距
            String s = pct + "%";
            float scale = Math.max(0.8f, Math.min(1.5f, d * 0.24f / Math.max(1, CFG.TEXT_HEIGHT)));
            int tw = Math.round(CFG.frontTextWidth(s) * scale);
            int th = Math.round(CFG.TEXT_HEIGHT * scale);
            int tx0 = cx + (d - tw) / 2;
            int ty0 = cy + Math.round(d * 0.42f) - th / 2;
            Color c = tone(pct / 100f);
            UiLayout.label(b, s, tx0 + 1, ty0 + 1, SHADOW, scale);
            UiLayout.label(b, s, tx0, ty0, mix(Color.WHITE, c, 0.35f), scale);
            String cap = "紧张度";
            float cs = Math.max(0.5f, Math.min(0.75f, d * 0.12f / Math.max(1, CFG.TEXT_HEIGHT)));
            int cw = Math.round(CFG.frontTextWidth(cap) * cs);
            int ch = Math.round(CFG.TEXT_HEIGHT * cs);
            int capY = ty0 + Math.round(th * 1.35f);
            if (capY + ch <= cy + Math.round(d * 0.80f)) {
                UiLayout.label(b, cap, cx + (d - cw) / 2 + 1, capY + 1, SHADOW, cs);
                UiLayout.label(b, cap, cx + (d - cw) / 2, capY, CAPTION, cs);
            }
        } finally {
            b.setColor(old);
        }
    }

    private static Texture texture(int pct) {
        if (tex != null && texPct == pct) return tex;
        Pixmap pm = null;
        try {
            pm = new Pixmap(SIZE, SIZE, com.badlogic.gdx.graphics.Pixmap$Format.RGBA8888);
            pm.setBlending(com.badlogic.gdx.graphics.Pixmap$Blending.None);
            paint(pm, pct / 100f);
            Texture n = new Texture(pm);
            n.setFilter(com.badlogic.gdx.graphics.Texture$TextureFilter.Linear, com.badlogic.gdx.graphics.Texture$TextureFilter.Linear);
            if (tex != null) tex.dispose();
            tex = n;
            texPct = pct;
        } catch (RuntimeException ex) {
            // 生成失败就沿用旧纹理
        } finally {
            if (pm != null) pm.dispose();
        }
        return tex;
    }

    private static void paint(Pixmap pm, float frac) {
        float c = SIZE / 2f;
        float rOut = c - 1f;            // 外边框外沿
        float rBezel = rOut * 0.90f;    // 边框内沿 / 进度环外沿
        float rRing = rOut * 0.74f;     // 进度环内沿 / 地球外沿
        float sweep = frac * 360f;
        for (int py = 0; py < SIZE; py++) {
            for (int px = 0; px < SIZE; px++) {
                float dx = px + 0.5f - c;
                float dy = py + 0.5f - c;
                float r = (float) Math.sqrt(dx * dx + dy * dy);
                if (r > rOut + 0.5f) {
                    pm.drawPixel(px, py, 0);
                    continue;
                }
                float R, G, B, A = 1f;
                if (r >= rBezel) {
                    // 金属边框：上亮下暗
                    float k = 0.5f - dy / (2f * rOut);
                    float edge = Math.min(r - rBezel, rOut - r) / Math.max(1f, rOut - rBezel);
                    float v = 0.22f + 0.30f * k + 0.18f * edge;
                    R = v * 0.95f; G = v * 0.97f; B = v;
                } else if (r >= rRing) {
                    // 进度环：从正上方顺时针
                    double ang = Math.toDegrees(Math.atan2(dx, -dy));
                    if (ang < 0) ang += 360;
                    if (ang <= sweep && frac > 0f) {
                        Color tc = tone((float) (ang / 360.0));
                        float mid = 1f - Math.abs((r - (rRing + rBezel) / 2f) / ((rBezel - rRing) / 2f));
                        float lum = 0.78f + 0.22f * mid;
                        R = tc.r * lum; G = tc.g * lum; B = tc.b * lum;
                    } else {
                        R = 0.10f; G = 0.11f; B = 0.13f;
                    }
                    // 环与边框之间的细线
                    if (r - rRing < 1.2f || rBezel - r < 1.2f) {
                        R *= 0.45f; G *= 0.45f; B *= 0.45f;
                    }
                } else {
                    // 地球：深蓝，左上高光，经纬线
                    float nx = dx / rRing, ny = dy / rRing;
                    float light = 0.55f + 0.45f * Math.max(0f, 1f - (float) Math.sqrt((nx + 0.35f) * (nx + 0.35f) + (ny + 0.35f) * (ny + 0.35f)));
                    R = 0.06f * light; G = 0.16f * light; B = 0.30f * light;
                    float z = (float) Math.sqrt(Math.max(0f, 1f - nx * nx - ny * ny));
                    double lat = Math.toDegrees(Math.asin(Math.max(-1f, Math.min(1f, ny))));
                    double lon = Math.toDegrees(Math.atan2(nx, z));
                    boolean grid = Math.abs(lat - Math.round(lat / 30.0) * 30.0) < 1.6
                            || Math.abs(lon - Math.round(lon / 30.0) * 30.0) < 1.6 * Math.max(1.0, 1.0 / Math.max(0.2, Math.cos(Math.toRadians(lat))));
                    if (grid) {
                        R += 0.06f; G += 0.10f; B += 0.14f;
                    }
                    // 地球边缘暗化
                    float rim = r / rRing;
                    float dark = rim > 0.82f ? 1f - (rim - 0.82f) * 1.6f : 1f;
                    R *= dark; G *= dark; B *= dark;
                }
                // 外沿抗锯齿
                if (r > rOut - 0.5f) A = Math.max(0f, rOut + 0.5f - r);
                pm.drawPixel(px, py, Color.rgba8888(clamp(R), clamp(G), clamp(B), clamp(A)));
            }
        }
    }

    /** 0 → 绿，0.5 → 金，1 → 红。 */
    private static Color tone(float f) {
        Color g = new Color(0.36f, 0.78f, 0.38f, 1f);
        Color y = new Color(0.98f, 0.78f, 0.22f, 1f);
        Color r = new Color(0.92f, 0.22f, 0.18f, 1f);
        f = Math.max(0f, Math.min(1f, f));
        return f < 0.5f ? mix(g, y, f * 2f) : mix(y, r, (f - 0.5f) * 2f);
    }

    private static Color mix(Color a, Color b, float k) {
        return new Color(a.r + (b.r - a.r) * k, a.g + (b.g - a.g) * k, a.b + (b.b - a.b) * k, 1f);
    }

    private static float clamp(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}
