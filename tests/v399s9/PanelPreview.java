import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * 国家信息面板（钢铁雄心4政治界面风格重排）的 Java2D 示意。
 * 字体、旗帜、头像、饼图均为占位；图标素材运行时从目录读取，不进仓库。
 * 用法：PanelPreview 输出目录 图标目录 [用户截图 对比图输出路径]
 */
public final class PanelPreview {
    static final double DP = 2.7;
    static final int SCREEN_H = 1220, PAD = 10, TH = 30;
    static final Color BG = new Color(23, 28, 38), CARD = new Color(31, 39, 53), GOLD = new Color(200, 165, 90);
    static final Color TXT = new Color(225, 228, 232), DIM = new Color(150, 158, 170), RED = new Color(222, 80, 70);
    static File iconDir;
    static String fontName = "Dialog";

    static int dp(double v) { return (int) Math.round(v * DP); }
    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    static Font font(float px) { return new Font(fontName, Font.PLAIN, 1).deriveFont(px); }

    static BufferedImage icon(String n) throws Exception { return ImageIO.read(new File(iconDir, n + ".png")); }

    static String ell(Graphics2D g, String s, int maxW) {
        FontMetrics m = g.getFontMetrics();
        if (m.stringWidth(s) <= maxW) return s;
        while (s.length() > 1 && m.stringWidth(s + "…") > maxW) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    /** 在 [y, y+h) 的行内垂直居中画单行文字，过长加省略号。 */
    static void text(Graphics2D g, String s, int x, int y, int h, int maxW, Color c, float px) {
        g.setFont(font(px));
        g.setColor(c);
        FontMetrics m = g.getFontMetrics();
        g.drawString(ell(g, s, maxW), x, y + (h - (m.getAscent() + m.getDescent())) / 2 + m.getAscent());
    }

    static void textR(Graphics2D g, String s, int xr, int y, int h, Color c, float px) {
        g.setFont(font(px));
        text(g, s, xr - g.getFontMetrics().stringWidth(s), y, h, 9999, c, px);
    }

    static void line(Graphics2D g, int x, int y, int w) { g.setColor(GOLD); g.fillRect(x, y, w, 1); }

    static void icon(Graphics2D g, BufferedImage im, int cx, int cy, double maxSide, double maxScale) {
        double s = Math.min(maxScale, maxSide / Math.max(im.getWidth(), im.getHeight()));
        int w = (int) Math.round(im.getWidth() * s), h = (int) Math.round(im.getHeight() * s);
        Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(im, cx - w / 2, cy - h / 2, w, h, null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old == null ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : old);
    }

    static Graphics2D gfx(BufferedImage im) {
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return g;
    }

    // ---------- 精神栏几何 ----------
    static final class Grid {
        int w, g, c, T, rem, rows;
        Grid(int W, int count) {
            int inset = PAD;
            w = W - 2 * inset;
            g = Math.max(inset, dp(3));
            c = clamp((w - g) / (dp(34) + g), 5, 8);
            T = clamp((w - (c + 1) * g) / c, dp(30), dp(44));
            rem = w - c * T - (c + 1) * g;
            rows = Math.min(2, (count + c - 1) / c);
        }
        int height(int count) { return TH + rows * T + (rows + 1) * g; }
        int x(int col, int inset) { return inset + rem / 2 + g + col * (T + g); }
    }

    static final String[] CATS = {"economy", "military", "research", "population_growth", "supply", "war_support", "happiness"};

    static void tileImage(Graphics2D g, int x, int y, int T, BufferedImage im, Color bg) {
        g.setPaint(new GradientPaint(0, y, bg.brighter(), 0, y + T, bg.darker()));
        g.fillRect(x, y, T, T);
        icon(g, im, x + T / 2, y + T / 2, T * 0.8, 99);
        g.setColor(new Color(0.72f, 0.60f, 0.36f, 0.6f));
        g.drawRect(x, y, T - 1, T - 1);
    }

    static void tileBadge(Graphics2D g, int x, int y, int T, BufferedImage im) {
        Color top = new Color(0.30f, 0.22f, 0.12f), bot = new Color(0.12f, 0.09f, 0.05f);
        int n = 5;
        for (int i = 0; i < n; i++) {
            float t = i / (float) (n - 1);
            g.setColor(new Color(top.getRed() + Math.round((bot.getRed() - top.getRed()) * t),
                    top.getGreen() + Math.round((bot.getGreen() - top.getGreen()) * t),
                    top.getBlue() + Math.round((bot.getBlue() - top.getBlue()) * t)));
            g.fillRect(x, y + T * i / n, T, T * (i + 1) / n - T * i / n);
        }
        g.setColor(new Color(0.72f, 0.60f, 0.36f));
        g.fillRect(x, y, T, 2); g.fillRect(x, y + T - 2, T, 2); g.fillRect(x, y, 2, T); g.fillRect(x + T - 2, y, 2, T);
        icon(g, im, x + T / 2, y + T / 2, T * 0.55, 2.5);
    }

    /** 画精神栏，返回高度。 */
    static int spirits(Graphics2D g, int W, int y0) throws Exception {
        Grid gr = new Grid(W, 9);
        g.setColor(CARD);
        g.fillRect(PAD, y0, gr.w, gr.height(9));
        text(g, "民族精神 9", PAD + gr.g, y0, TH, gr.w, GOLD, 24);
        BufferedImage[] ic = new BufferedImage[7];
        for (int i = 0; i < 7; i++) ic[i] = icon(CATS[i]);
        for (int i = 0; i < 9; i++) {
            int r = i / gr.c, col = i % gr.c;
            int x = gr.x(col, PAD), y = y0 + TH + gr.g + r * (gr.T + gr.g);
            if (i < 2) tileImage(g, x, y, gr.T, i == 0 ? icon("goldenage") : icon("feather"),
                    i == 0 ? new Color(70, 90, 60) : new Color(60, 70, 100));
            else tileBadge(g, x, y, gr.T, ic[i - 2]);
            if (i == 4) { // 剩余 120 天角标
                g.setFont(font(16));
                String s = "120天";
                int bw = g.getFontMetrics().stringWidth(s) + 8, bh = 22;
                g.setColor(new Color(0, 0, 0, 200));
                g.fillRect(x + gr.T - bw - 2, y + gr.T - bh - 2, bw, bh);
                text(g, s, x + gr.T - bw + 2, y + gr.T - bh - 2, bh, bw, TXT, 16);
            }
            if (i == 6) { // 未生效
                g.setColor(new Color(0, 0, 0, 128));
                g.fillRect(x, y, gr.T, gr.T);
            }
        }
        return gr.height(9);
    }

    // ---------- 整块面板 ----------
    static final class Info { int W, H, content, c, T, rem, hHead, hCard, hSpirit, hD, hE, pie, rowE, mid, right; }

    static Info draw(BufferedImage[] out, int W) throws Exception {
        Info in = new Info();
        in.W = W;
        int g0 = Math.max(PAD, dp(3));
        in.hCard = clamp(Math.max(dp(80), 2 * TH + 4 * g0 + dp(16)), dp(80), (int) (0.22 * SCREEN_H));
        in.hHead = 3 * TH + 2 * PAD;
        Grid gr = new Grid(W, 9);
        in.c = gr.c; in.T = gr.T; in.rem = gr.rem;
        in.hSpirit = gr.height(9);
        in.hD = 2 * TH + 3 * PAD;
        in.rowE = Math.max(dp(28), TH + PAD);
        in.hE = 5 * in.rowE + 5;
        int gap = PAD;
        in.content = in.hHead + gap + in.hCard + gap + in.hSpirit + gap + in.hD + gap + in.hE + gap;
        in.H = SCREEN_H;
        BufferedImage im = new BufferedImage(W, in.H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = gfx(im);
        g.setColor(BG);
        g.fillRect(0, 0, W, in.H);
        int y = 0;

        // A 头部
        g.setColor(CARD); g.fillRect(PAD, PAD, W - 2 * PAD, in.hHead - PAD);
        int fh = in.hHead - 2 * PAD - 4, fw = fh * 3 / 2, fx = PAD + 10, fy = PAD + 12 - 0;
        fy = PAD + (in.hHead - PAD - fh) / 2;
        g.setColor(new Color(20, 20, 20)); g.fillRect(fx, fy, fw, fh / 3);
        g.setColor(new Color(190, 40, 40)); g.fillRect(fx, fy + fh / 3, fw, fh / 3);
        g.setColor(new Color(235, 200, 60)); g.fillRect(fx, fy + 2 * fh / 3, fw, fh - 2 * (fh / 3) - fh / 3 + fh / 3);
        g.setColor(GOLD); g.drawRect(fx - 1, fy - 1, fw + 1, fh + 1);
        int tx = fx + fw + 14, tw = W - PAD - 10 - tx;
        int ty = PAD + 2;
        text(g, "德意志帝国", tx, ty, TH + 6, tw, TXT, 32);
        text(g, "领袖：库尔特·冯·施莱歇尔", tx, ty + TH + 6, TH, tw, GOLD, 22);
        text(g, "地区：勃兰登堡 · 柏林", tx, ty + 2 * TH + 6, TH, tw, DIM, 22);
        y = in.hHead;
        line(g, PAD, y - 1, W - 2 * PAD);
        y += gap();

        // B 政治卡
        int hc = in.hCard, cx = PAD, cw = W - 2 * PAD;
        g.setColor(CARD); g.fillRect(cx, y, cw, hc);
        int ay = y + g0, ah = hc - 2 * g0, aw = ah * 3 / 4, ax = cx + g0;
        g.setColor(new Color(60, 66, 76)); g.fillRect(ax, ay, aw, ah);
        g.setClip(ax, ay, aw, ah);
        g.setColor(new Color(110, 117, 128));
        g.fillOval(ax + aw / 2 - aw / 5, ay + ah / 5, 2 * aw / 5, 2 * aw / 5);
        g.fillArc(ax + aw / 2 - aw * 2 / 5, ay + ah / 2 + 4, aw * 4 / 5, ah, 0, 180);
        g.setClip(null);
        g.setColor(GOLD); g.drawRect(ax, ay, aw, ah);
        in.pie = Math.min(Math.min(dp(56), (int) (0.6 * (hc - 2 * g0))), (int) (0.22 * W));
        int statW = W < 700 ? 92 : 110;
        in.right = in.pie + 8 + statW;
        int mx = ax + aw + g0 + 4;
        int rx = cx + cw - g0 - in.right;
        int fullW = cx + cw - g0 - mx;
        in.mid = rx - g0 - mx;
        int ry0 = ay + TH + 4; // 右栏从党名行下方开始
        text(g, "三月联盟·迪尔克森内阁", mx, ay, TH, fullW, GOLD, 24);
        text(g, "民族民主主义", mx, ay + TH + 4, TH, in.mid, TXT, 22);
        int fb = dp(40);
        int fy2 = ay + ah - fb;
        g.setColor(new Color(20, 25, 34)); g.fillRect(mx, fy2, in.mid, fb);
        g.setColor(GOLD); g.drawRect(mx, fy2, in.mid - 1, fb - 1);
        text(g, "未选择国策", mx + 12, fy2, fb, in.mid - 24, DIM, 24);
        double[] pv = {45, 25, 20, 10};
        String[] pn = {"民族", "保守", "军国", "其他"};
        Color[] pc = {new Color(190, 70, 50), new Color(70, 110, 170), new Color(120, 120, 60), new Color(110, 110, 120)};
        double a0 = 90;
        for (int i = 0; i < 4; i++) {
            double ext = -pv[i] * 3.6;
            g.setColor(pc[i]);
            g.fill(new Arc2D.Double(rx, ry0, in.pie, in.pie, a0, ext, Arc2D.PIE));
            a0 += ext;
        }
        g.setColor(CARD); g.setStroke(new BasicStroke(2f)); g.drawOval(rx, ry0, in.pie, in.pie);
        // 图例：饼图下方两列小字
        float lfs = W < 700 ? 15 : 16;
        int ly = ry0 + in.pie + 3, lrh = 18, lcw = in.right / 2;
        for (int i = 0; i < 4; i++) {
            int lx = rx + (i % 2) * lcw, lyy = ly + (i / 2) * lrh;
            g.setColor(pc[i]); g.fillRect(lx, lyy + lrh / 2 - 5, 10, 10);
            text(g, pn[i] + " " + (int) pv[i] + "%", lx + 14, lyy, lrh, lcw - 14, TXT, lfs);
        }
        // 小数据：饼图右侧，两格（图标+数值 / 小字标签）
        String[] sl = {"稳定度", "战争支持度"}, sv = {"72%", "35%"}, si = {"happiness", "war_support"};
        int sx = rx + in.pie + 8, sh = in.pie / 2;
        for (int i = 0; i < 2; i++) {
            int sy = ry0 + i * sh;
            icon(g, icon(si[i]), sx + 10, sy + 16, 20, 99);
            text(g, sv[i], sx + 26, sy, 32, statW - 26, TXT, 21);
            text(g, sl[i], sx, sy + 30, sh - 30, statW, DIM, 15);
        }
        y += hc + gap();

        // C 精神栏
        spirits(g, W, y);
        y += in.hSpirit + gap();

        // D 国情概览
        g.setColor(CARD); g.fillRect(PAD, y, W - 2 * PAD, in.hD);
        String[] dn = {"人力", "工厂总数", "陆军人数", "可用船坞"};
        String[] dv = {"4,820万", "312", "95万", "14"};
        String[] di = {"population_growth", "economy", "military", "supply"};
        int cw4 = (W - 2 * PAD) / 4;
        for (int i = 0; i < 4; i++) {
            int x0 = PAD + i * cw4;
            int ih = 28, vh = 34, lbh = 22, tot = vh + lbh, top = y + (in.hD - tot) / 2;
            g.setFont(font(24));
            int vw = g.getFontMetrics().stringWidth(dv[i]);
            int rowW = ih + 6 + Math.min(vw, cw4 - ih - 14), rx0 = x0 + (cw4 - rowW) / 2;
            icon(g, icon(di[i]), rx0 + ih / 2, top + vh / 2, ih, 1.0);
            text(g, dv[i], rx0 + ih + 6, top, vh, cw4 - ih - 14, TXT, 24);
            g.setFont(font(16));
            int lw = g.getFontMetrics().stringWidth(dn[i]);
            text(g, dn[i], x0 + (cw4 - Math.min(lw, cw4 - 8)) / 2, top + vh, lbh, cw4 - 8, DIM, 16);
            if (i > 0) { g.setColor(new Color(200, 165, 90, 90)); g.fillRect(x0, y + PAD, 1, in.hD - 2 * PAD); }
        }
        y += in.hD + gap();

        // E 国家管理
        String[] en = {"离开阵营", "附庸/傀儡", "领土管理·解除附属关系", "外交行动", "迁都"};
        String[] ei = {"alliance", "vassal", "provinces", "relations", "stats"};
        g.setColor(CARD); g.fillRect(PAD, y, W - 2 * PAD, in.hE);
        for (int i = 0; i < 5; i++) {
            int ry = y + i * (in.rowE + 1);
            icon(g, icon(ei[i]), PAD + 14 + 15, ry + in.rowE / 2, 30, 1.0);
            text(g, en[i], PAD + 14 + 40, ry, in.rowE, W - 2 * PAD - 120, i == 4 ? RED : TXT, 24);
            if (i == 3) { // 字体无 › 字形，用折线代替
                g.setColor(GOLD); g.setStroke(new BasicStroke(3f));
                int ax2 = W - PAD - 24, ay2 = ry + in.rowE / 2;
                g.drawLine(ax2 - 6, ay2 - 11, ax2 + 5, ay2); g.drawLine(ax2 + 5, ay2, ax2 - 6, ay2 + 11);
            }
            if (i < 4) line(g, PAD, ry + in.rowE, W - 2 * PAD);
        }
        // 小地图保留区（约 110px）
        g.setColor(new Color(12, 15, 21)); g.fillRect(0, SCREEN_H - 110, W, 110);
        g.setColor(DIM);
        text(g, "（底部小地图区，约 110px）", PAD, SCREEN_H - 110, 110, W - 2 * PAD, DIM, 18);
        g.dispose();
        out[0] = im;
        return in;
    }

    static int gap() { return PAD; }

    static void hover(File f) throws Exception {
        String name = "军队的愤怒", eff = "政治支持 -6%", src = "来源：事件";
        BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        Graphics2D m = gfx(tmp);
        m.setFont(font(26));
        int nw = m.getFontMetrics().stringWidth(name);
        m.setFont(font(22));
        int w = Math.max(m.getFontMetrics().stringWidth(eff), m.getFontMetrics().stringWidth(src));
        m.dispose();
        int pw = Math.max(nw + 76 + 24, w + 48) + 8, ph = 28 + 40 + 2 + 36 + 36 + 28;
        BufferedImage im = new BufferedImage(pw + 40, ph + 40, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = gfx(im);
        g.setColor(BG); g.fillRect(0, 0, im.getWidth(), im.getHeight());
        g.translate(20, 20);
        g.setColor(new Color(18, 22, 30)); g.fillRect(0, 0, pw, ph);
        g.setColor(GOLD); g.drawRect(0, 0, pw - 1, ph - 1);
        int y = 14;
        icon(g, icon("military"), 24 + 16, y + 20, 40, 99);
        text(g, name, 24 + 52, y, 40, pw - 76 - 24, GOLD, 26);
        y += 40 + 8;
        line(g, 14, y, pw - 28);
        y += 6;
        text(g, eff, 24, y, 36, pw - 48, RED, 22);
        text(g, src, 24, y + 36, 36, pw - 48, DIM, 22);
        g.dispose();
        ImageIO.write(im, "png", f);
    }

    static void save(BufferedImage im, File f) throws Exception { ImageIO.write(im, "png", f); }

    static String fmt(Info i) {
        return "W=" + i.W + " H=" + i.H + " 内容高=" + i.content + (i.content <= SCREEN_H - 110 ? "(<=1110 OK)" : "(超出!)") + " c=" + i.c + " T=" + i.T + " 余数=" + i.rem
                + " A头部=" + i.hHead + " B政治卡=" + i.hCard + "(饼=" + i.pie + ",中栏宽=" + i.mid + ",右栏宽=" + i.right + ")"
                + " C精神栏=" + i.hSpirit + " D国情=" + i.hD + " E管理=" + i.hE + "(行高" + i.rowE + ")";
    }

    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        iconDir = new File(a[1]);
        out.mkdirs();
        for (String n : new String[] {"WenQuanYi Zen Hei", "Noto Sans CJK SC", "Unifont"}) {
            if (new Font(n, Font.PLAIN, 12).getFamily().equals(n)) { fontName = n; break; }
        }
        System.out.println("字体=" + fontName);
        BufferedImage[] o = new BufferedImage[1];
        Info wide = draw(o, 847);
        BufferedImage full = o[0];
        save(full, new File(out, "panel_full.png"));
        System.out.println("宽屏 " + fmt(wide));
        Info nar = draw(o, 560);
        save(o[0], new File(out, "panel_narrow.png"));
        System.out.println("窄屏 " + fmt(nar));
        // 精神栏 2 倍
        Grid gr = new Grid(847, 9);
        BufferedImage cl = new BufferedImage(847 * 2, (gr.height(9) + 2 * PAD) * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = gfx(cl);
        g.setColor(BG); g.fillRect(0, 0, cl.getWidth(), cl.getHeight());
        g.scale(2, 2);
        g.translate(0, PAD);
        spirits(g, 847, 0);
        g.dispose();
        save(cl, new File(out, "spirit_row_closeup.png"));
        hover(new File(out, "spirit_hover.png"));
        if (a.length >= 4) {
            BufferedImage shot = ImageIO.read(new File(a[2]));
            int sw = Math.min(860, shot.getWidth());
            BufferedImage left = shot.getSubimage(0, 0, sw, shot.getHeight());
            int h = Math.max(left.getHeight(), full.getHeight());
            BufferedImage ba = new BufferedImage(sw + 20 + full.getWidth(), h, BufferedImage.TYPE_INT_RGB);
            Graphics2D b = gfx(ba);
            b.setColor(new Color(60, 60, 60)); b.fillRect(0, 0, ba.getWidth(), h);
            b.drawImage(left, 0, 0, null);
            b.drawImage(full, sw + 20, 0, null);
            b.dispose();
            File f = new File(a[3]);
            f.getParentFile().mkdirs();
            save(ba, f);
        }
    }
}
