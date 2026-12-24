package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** The two command strips share a skin. None of the input rectangles are recomputed here. */
final class CommandBar399s25 {
    private static final int FRONT = 1, ATTACK = 2, ADVANCE = 3, PLAY = 4, PAUSE = 5,
            UNDO = 6, CANCEL = 7, OFFICER = 8, TROOPS = 9, PLAN = 10, MAP = 11,
            TUNE = 12, BACK = 13, CONFIRM = 14, SELECT = 15, MORE = 16, DETAIL = 17;

    private static final Color IVORY = new Color(0xfff6dcff);
    private static final Color SHADOW = new Color(0x071015ed);
    private static final Color SAVED_BATCH = new Color();
    private static final Color SAVED_FONT = new Color();
    private static final Color SAVED_MAIN = new Color();
    private static boolean haveMain;
    private static float savedPacked, savedX, savedY;

    // One shared white-pixel mesh per key. SpriteBatch copies it before returning.
    private static final float[] MESH = new float[48 * 20];
    private static int used;
    private static float left, top, unit, ink;

    private CommandBar399s25() {}

    // Bracket the original draw try/finally, including the hint and detail card.
    static void begin(SpriteBatch batch) {
        SAVED_BATCH.set(batch.getColor());
        savedPacked = batch.getPackedColor();
        BitmapFont font = CFG.fontMain;
        haveMain = font != null && font.getColor() != null && font.getData() != null;
        if (haveMain) {
            SAVED_MAIN.set(font.getColor());
            savedX = font.getData().scaleX;
            savedY = font.getData().scaleY;
        }
    }

    static void end(SpriteBatch batch) {
        batch.setPackedColor(savedPacked);
        batch.getColor().set(SAVED_BATCH);
        BitmapFont font = CFG.fontMain;
        if (haveMain && font != null && font.getData() != null && font.getColor() != null) {
            font.getData().setScale(savedX, savedY);
            font.setColor(SAVED_MAIN);
        }
    }

    static void button(SpriteBatch batch, int i, boolean lit, String label) {
        paint(batch, Army378.bx[i], Army378.by[i], Army378.bw[i], Army378.bh,
                label, lit, Army378.pressed == i);
    }

    static void box(SpriteBatch batch, int x, int y, int w, int h, Color base, String label) {
        paint(batch, x, y, w - 1, h - 1, label, base == ArmyDesk.bar, false);
    }

    private static int symbol(String s) {
        if (s.startsWith("撤销")) return UNDO;
        if (s.startsWith("取消") || s.startsWith("解散") || s.startsWith("清空")) return CANCEL;
        if (s.contains("暂停")) return PAUSE;
        if (s.contains("执行")) return PLAY;
        if (s.equals("追加阶段") || s.equals("全军进攻")) return ADVANCE;
        if (s.contains("进攻")) return ATTACK;
        if (s.equals("选战线") || s.equals("选目标战线") || s.equals("预览整段")) return SELECT;
        if (s.startsWith("保存") || s.equals("完成")) return CONFIRM;
        if (s.contains("前线") || s.contains("重画") || s.contains("划线") || s.equals("自动布防"))
            return FRONT;
        if (s.equals("将领")) return OFFICER;
        if (s.equals("详情")) return DETAIL;
        if (s.equals("本线计划")) return PLAN;
        if (s.equals("调整")) return TUNE;
        if (s.startsWith("返回") || s.equals("退出")) return BACK;
        if (s.equals("移动地图")) return MAP;
        if (s.equals("更多")) return MORE;
        return TROOPS;
    }

    private static void paint(SpriteBatch batch, int x, int y, int w, int h,
                              String label, boolean lit, boolean down) {
        if (w <= 0 || h <= 0) return;
        boolean text = label != null && !label.isEmpty();
        int kind = text ? symbol(label) : 0;
        used = 0;
        panel(x, y, w, h, kind, lit, down);
        BitmapFont font = CFG.fontMain;
        if (!text || font == null || font.getData() == null || font.getColor() == null) {
            emit(batch);
            return;
        }
        float sx = font.getData().scaleX, sy = font.getData().scaleY;
        SAVED_FONT.set(font.getColor());
        try {
            font.getData().setScale(1f);
            int tw = Math.max(1, CFG.frontTextWidth(label) + 1);
            int th = Math.max(1, CFG.TEXT_HEIGHT);
            int pad = Math.max(5, Math.min(w, h) / 9);
            int room = Math.max(1, w - 2 * pad);
            int high = Math.max(1, h - 2 * Math.max(6, h / 9) - 1);
            int gap = Math.max(3, h / 12);
            float scale = Math.min(1f, Math.min((float) room / tw, (float) high / th));
            float stacked = Math.min(scale, (high - gap) / (2f * th));
            int size = Math.min(room, high - Math.round(th * stacked) - gap);
            int tx = x + w / 2, cy = y + h / 2 + (down ? 1 : 0);
            int ty = cy;
            // A tall touch target has room for a centered insignia over the caption.
            // On shallow keys take only spare horizontal space, then drop the icon
            // if it would cost more than a fifth of the native type size.
            if (size >= 13 && stacked >= .83f * scale) {
                scale = stacked;
                size = Math.min(size, h / 2);
                ty += (size + gap) / 2;
                badge(kind, tx, cy - (Math.round(th * scale) + gap) / 2, size);
            } else {
                size = Math.min(high, Math.min(h * 3 / 5, room - gap - Math.round(tw * .81f)));
                if (size >= 12) {
                    scale = Math.min(scale, (float) (room - size - gap) / tw);
                    badge(kind, tx - (Math.round(tw * scale) + gap) / 2, cy, size);
                    tx += (size + gap) / 2;
                }
            }
            emit(batch);
            font.getData().setScale(scale);
            tx = Math.max(x, tx - Math.round(tw * scale / 2));
            ty = Math.max(y, Math.min(y + h - 2, ty - Math.round(th * scale / 2)));
            if (h > 1) {
                font.setColor(SHADOW);
                font.draw(batch, label, tx, -ty - 1);
            }
            font.setColor(IVORY);
            font.draw(batch, label, tx, -ty);
        } finally {
            font.getData().setScale(sx, sy);
            font.setColor(SAVED_FONT);
        }
    }

    private static void emit(SpriteBatch batch) {
        batch.draw(ImageManager.getImage(Images.pix255_255_255).getTexture(), MESH, 0, used);
    }

    private static float rgb(int value) {
        return Color.toFloatBits(value >> 16, value >> 8 & 255, value & 255, 255);
    }

    private static void point(float x, float y, float c) {
        MESH[used++] = x;
        MESH[used++] = -y;
        MESH[used++] = c;
        MESH[used++] = .5f;
        MESH[used++] = .5f;
    }

    private static void band(int x1, int x2, int y, int h, int inset, float a, float b) {
        point(x1, y, a);
        point(x1 + inset, y + h, b);
        point(x2 - inset, y + h, b);
        point(x2, y, a);
    }

    private static void plate(int x, int y, int w, int h, int cut, int upper, int lower) {
        float a = rgb(upper), b = rgb(lower);
        if (cut > 0) {
            band(x + cut, x + w - cut, y, cut, -cut, a, a);
            band(x, x + w, y + h - cut, cut, cut, b, b);
        }
        band(x, x + w, y + cut, h - 2 * cut, 0, a, b);
    }

    private static void panel(int x, int y, int w, int h, int kind, boolean lit, boolean down) {
        int span = Math.min(w, h);
        if (span < 14) {
            plate(x, y, w, h, 0, 0x394a50, 0x142329);
            return;
        }
        int cut = Math.max(3, span / 9);
        boolean danger = kind == CANCEL;
        int crown = danger ? 0x743e39 : lit ? (kind == PAUSE ? 0x79572c : 0x316d65) : 0x40545c;
        int foot = danger ? 0x391c20 : lit ? (kind == PAUSE ? 0x392919 : 0x153839) : 0x17252c;
        int rim = danger ? 0xeb9b78 : lit ? 0xffdc8e : 0xc8ae7c;
        int heel = danger ? 0x84463e : lit ? 0xbc8740 : 0x746044;
        plate(x, y, w, h, cut, 0x0a1216, 0x050a0d);
        plate(x + 1, y + 1, w - 2, h - 3, cut - 1, down ? heel : rim, down ? rim : heel);
        plate(x + 2, y + 2, w - 4, h - 5, cut - 2, 0x0f1b20, 0x101b1f);
        plate(x + 3, y + 3, w - 6, h - 7, cut - 2,
                down ? 0x10191e : crown, down ? crown : foot);
        int edge = down ? y + h - 5 : y + 3;
        float light = rgb(danger ? 0xb66e5f : lit ? (kind == PAUSE ? 0xc29754 : 0x87b4a1) : 0x72858a);
        band(x + cut + 1, x + w - cut - 1, edge, 1, 0, light, light);
        if (lit || down) {
            // Inset brass tabs make the primary state visible in monochrome.
            int tab = Math.min(span / 4, w / 5);
            float bright = rgb(down ? 0xffffff : 0xffe3a2);
            band(x + w / 2 - tab, x + w / 2 + tab, y + 1, 3, 2, bright, rgb(rim));
            band(x + w / 2 - tab, x + w / 2 + tab, y + h - 5, 3, -2, rgb(rim), bright);
        }
    }

    private static void badge(int kind, int cx, int cy, int size) {
        left = cx - size * .5f;
        top = cy - size * .5f + 1;
        unit = size / 20f;
        ink = rgb(0x071418);
        icon(kind);
        top -= 1;
        // A single-pixel lip catches the same light as the top bevel. Omit
        // the additional pass on small symbols to keep the counters open.
        if (size >= 20) {
            top -= 1;
            ink = rgb(0xfff2cf);
            icon(kind);
            top += 1;
        }
        int color = 0xedd19d;
        if (kind == FRONT || kind == SELECT || kind == MAP) color = 0xa4e4ef;
        if (kind == PLAY || kind == CONFIRM) color = 0x96f7af;
        if (kind == PAUSE) color = 0xffcd67;
        if (kind == ATTACK || kind == ADVANCE) color = 0xffac7b;
        if (kind == CANCEL) color = 0xff9786;
        ink = rgb(color);
        icon(kind);
    }

    // Convex outlines in a 20-unit square, clockwise in top-left coordinates.
    private static void q(int a, int b, int c, int d, int e, int f, int g, int h) {
        point(left + unit * a, top + unit * b, ink);
        point(left + unit * g, top + unit * h, ink);
        point(left + unit * e, top + unit * f, ink);
        point(left + unit * c, top + unit * d, ink);
    }

    private static void bar(int x, int y, int w, int h) {
        q(x,y, x+w,y, x+w,y+h, x,y+h);
    }

    private static void icon(int kind) {
        switch (kind) {
            case FRONT:
                bar(2,1,2,18);
                q(4,2, 11,1, 11,9, 4,10);
                q(11,3, 18,4, 18,11, 11,10);
                bar(1,17,6,2);
                break;
            case ATTACK:
                q(1,15, 12,4, 16,8, 5,19);
                q(7,2, 19,1, 18,13, 18,13);
                break;
            case ADVANCE:
                for (int x = 1; x <= 10; x += 9) {
                    q(x,1, x+9,10, x+4,10, x,6);
                    q(x+4,10, x+9,10, x,19, x,14);
                }
                break;
            case PLAY:
                q(4,1, 19,10, 4,19, 4,19);
                break;
            case PAUSE:
                bar(3,2,5,16);
                bar(12,2,5,16);
                break;
            case UNDO:
                q(1,8, 9,1, 9,15, 9,15);
                bar(8,6,6,4);
                q(14,6, 19,11, 19,16, 14,10);
                q(14,10, 19,16, 19,19, 15,15);
                break;
            case CANCEL:
                q(1,4, 4,1, 19,16, 16,19);
                q(1,16, 16,1, 19,4, 4,19);
                break;
            case OFFICER:
                q(2,3, 10,0, 18,3, 18,3);
                bar(2,3,16,2);
                bar(5,5,10,2);
                q(6,8, 14,8, 13,12, 7,12);
                q(1,16, 7,13, 10,19, 1,19);
                q(13,13, 19,16, 19,19, 10,19);
                break;
            case TROOPS:
                bar(7,1,6,7);
                bar(1,4,4,5);
                bar(15,4,4,5);
                q(0,13, 5,10, 4,17, 0,17);
                q(15,10, 20,13, 20,17, 16,17);
                q(6,11, 10,9, 14,11, 14,11);
                bar(6,11,8,8);
                break;
            case DETAIL:
                bar(5,0,10,2);
                bar(5,18,10,2);
                bar(0,5,2,10);
                bar(18,5,2,10);
                q(0,5, 5,0, 5,2, 2,5);
                q(15,0, 20,5, 18,5, 15,2);
                q(0,15, 2,15, 5,18, 5,20);
                q(18,15, 20,15, 15,20, 15,18);
                bar(8,4,4,3);
                bar(8,9,4,7);
                break;
            case PLAN:
                bar(3,2,2,17);
                bar(15,2,2,17);
                bar(5,2,10,2);
                bar(7,0,6,5);
                bar(7,8,6,2);
                bar(7,12,6,2);
                bar(5,17,10,2);
                break;
            case MAP:
                bar(9,4,2,12);
                bar(4,9,12,2);
                q(6,5, 10,0, 14,5, 14,5);
                q(6,15, 14,15, 10,20, 10,20);
                q(0,10, 5,6, 5,14, 5,14);
                q(15,6, 20,10, 15,14, 15,14);
                break;
            case TUNE:
                bar(1,4,18,2);
                bar(1,14,18,2);
                bar(4,1,4,8);
                bar(12,11,4,8);
                break;
            case BACK:
                q(1,10, 10,2, 10,18, 10,18);
                bar(9,8,10,4);
                break;
            case CONFIRM:
                q(1,11, 4,8, 11,15, 8,18);
                q(5,15, 16,2, 19,5, 8,18);
                break;
            case SELECT:
                bar(9,0,2,7);
                bar(9,13,2,7);
                bar(0,9,7,2);
                bar(13,9,7,2);
                bar(3,3,14,2);
                bar(3,15,14,2);
                bar(3,5,2,10);
                bar(15,5,2,10);
                break;
            case MORE:
                for (int x = 1; x <= 15; x += 7) bar(x,8,4,4);
                break;
        }
    }
}
