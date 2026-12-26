package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.HudLayout399s43.*;
import static age.of.civilizations2.jakowski.lukasz.HudSkin399s43.*;

/** Render thread only. The root updates layout before drawing and input. */
public final class HudClock399s43 {
    private HudClock399s43() {}
    private static final Color saved = new Color(), ink = new Color();
    private static final Color clockColor = new Color();
    private static final GlyphLayout glyphs = new GlyphLayout();
    private static final StringBuilder digits = new StringBuilder("0000.00.00 00:00");
    private static int lastYear, lastMonth, lastDay, lastHour;
    private static boolean framePaused;
    private static int frameSpeed;
    private static boolean valid;
    static final int GLOBE = 9;
    private static final StringBuilder percent = new StringBuilder(4);
    private static int lastPercent = -1;

    static void reset() { valid = false; }

    private static void put(int end, int count, int number) {
        while (count-- > 0) {
            digits.setCharAt(end--, (char)('0' + number % 10));
            number /= 10;
        }
    }

    // Clock399s43 exposes date parts only. Commit them together before any drawing.
    private static CharSequence dateText() {
        int year, month, day, hour, speed;
        boolean paused;
        for (int retry = 0; ; retry++) {
            long revision = Clock399s43.revision();
            year = Clock399s43.year();
            month = Clock399s43.month();
            day = Clock399s43.day();
            hour = Clock399s43.hour();
            paused = Clock399s43.paused();
            speed = Clock399s43.speed();
            if (revision == Clock399s43.revision()) break;
            if (valid) return digits;
            // Allow one extra first-frame read. Never publish a torn date.
            if (retry == 4) {
                framePaused = paused;
                frameSpeed = speed;
                return "----.--.-- --:00";
            }
        }
        framePaused = paused;
        frameSpeed = speed;
        if (!valid || year != lastYear || month != lastMonth || day != lastDay || hour != lastHour) {
            put(3, 4, year);
            put(6, 2, month);
            put(9, 2, day);
            put(12, 2, hour);
            lastYear = year;
            lastMonth = month;
            lastDay = day;
            lastHour = hour;
            valid = true;
        }
        return digits;
    }

    static void label(SpriteBatch sb, CharSequence text, int x, int y, int w, int h) {
        label(sb, text, x, y, w, h, Color.WHITE, 1f);
    }

    static void label(SpriteBatch sb, CharSequence text, int x, int y, int w, int h,
                      Color color, float maxScale) {
        BitmapFont font = CFG.fontMain;
        if (font == null || w <= 4 || h <= 4) return;
        float sx = font.getScaleX(), sy = font.getScaleY();
        ink.set(font.getColor());
        saved.set(sb.getColor());
        try {
            font.setColor(color);
            font.getData().setScale(1f);
            glyphs.setText(font, text);
            float scale = Math.min((w - 4) / Math.max(1f, glyphs.width),
                                   (h - 4) / Math.max(1f, glyphs.height));
            scale = Math.min(scale, maxScale);
            if (scale != 1f) {
                font.getData().setScale(scale);
                glyphs.setText(font, text);
            }
            font.draw(sb, glyphs, x + (int)((w - glyphs.width) / 2),
                      -y - (int)((h - glyphs.height) / 2));
        } finally {
            font.getData().setScale(sx, sy);
            font.setColor(ink);
            sb.setColor(saved);
        }
    }

    private static int buttonTop() {
        return clockY + (speedY - clockY - buttonSize) / 2;
    }

    private static void button(SpriteBatch sb, int slot, int x, String fallback) {
        int inset = Math.min(3, buttonSize / 12);
        int top = buttonTop() + inset;
        int size = buttonSize - 2 * inset;
        if (size <= 0) return;
        if (!HudSkin399s43.draw(sb, slot, x + inset, top, size, size))
            label(sb, fallback, x + inset, top, size, size);
    }

    static void draw(SpriteBatch sb) {
        if (clockH <= 0 || clockW <= 0) return;
        clockColor.set(sb.getColor());
        try {
            sb.setColor(Color.WHITE);
            drawClock(sb);
        } finally {
            sb.setColor(clockColor);
        }
    }

    private static void pauseFrame(SpriteBatch sb, int h, int edge) {
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        if (pixel == null) return;
        saved.set(sb.getColor());
        try {
            sb.setColor(.85f, .36f, .15f, .94f);
            pixel.draw(sb, dateX, clockY, dateW, edge);
            pixel.draw(sb, dateX, clockY + h - edge, dateW, edge);
            pixel.draw(sb, dateX, clockY + edge, edge, h - 2 * edge);
            pixel.draw(sb, dateX + dateW - edge, clockY + edge, edge, h - 2 * edge);
        } finally {
            sb.setColor(saved);
        }
    }

    private static void drawClock(SpriteBatch sb) {
        final CharSequence date = dateText();
        final boolean paused = framePaused;
        final int speed = frameSpeed;
        HudSkin399s43.draw(sb, PANEL_CLOCK, clockX, clockY, clockW, clockH);
        button(sb, CLOCK_MINUS, minusX, "-");
        button(sb, paused ? CLOCK_PLAY : CLOCK_PAUSE, toggleX, paused ? "\u25b6" : "||");
        int dateH = speedY - clockY;
        int edge = Math.min(4, Math.max(2, dateH / 16));
        if (dateH <= 2 * edge + 4 || dateW <= 2 * edge + 4) edge = 0;
        if (paused && edge > 0) pauseFrame(sb, dateH, edge);
        int datePad = edge + Math.min(3, Math.min(dateW, dateH) / 16);
        float dateScale = Math.max(1f, Math.min(1.8f, clockH / 68f));
        label(sb, date, dateX + datePad, clockY + datePad,
              dateW - 2 * datePad, dateH - 2 * datePad,
              Color.WHITE, dateScale);
        button(sb, CLOCK_PLUS, plusX, "+");
        int inset = Math.min(3, speedH / 5);
        for (int i = 0; i < SPEED_CELLS; i++)
            HudSkin399s43.draw(sb, i < speed ? SPEED_ON : SPEED_OFF,
                               speedCellX(i), speedY + inset, speedCellW(i), speedH - 2 * inset);
        drawGlobe(sb, globeX, globeY, globeSize, globeSize);
    }

    private static void drawGlobe(SpriteBatch sb, int x, int y, int w, int h) {
        int side = Math.min(w, h);
        if (side <= 0) return;
        x += (w - side) / 2;
        y += (h - side) / 2;
        HudSkin399s43.draw(sb, TENSION_GLOBE, x, y, side, side);
        int value = Math.round(WorldTension.get());
        if (value != lastPercent) {
            percent.setLength(0);
            percent.append(value).append('%');
            lastPercent = value;
        }
        int pad = side / 10;
        int bandW = side - 2 * pad, bandH = side * 2 / 5;
        int left = x + pad, top = y + (side - bandH) / 2;
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        if (pixel != null && bandH > 0) {
            saved.set(sb.getColor());
            try {
                sb.setColor(.05f, .06f, .07f, .66f);
                pixel.draw(sb, left, top, bandW, bandH);
            } finally {
                sb.setColor(saved);
            }
        }
        label(sb, percent, left, top, bandW, bandH,
              Color.WHITE, Math.max(1f, Math.min(1.6f, side / 80f)));
    }

    static int hit(int x, int y) {
        if (!Clock399s43.hudVisible() || clockW <= 0 || clockH <= 0) return 0;
        if (globeSize > 0 && x >= globeX && x < globeX + globeSize
                && y >= globeY && y < globeY + globeSize) return GLOBE;
        int top = buttonTop();
        if (buttonSize > 0 && y >= top && y < top + buttonSize) {
            if (x >= minusX && x < minusX + buttonSize) return 1;
            if (x >= toggleX && x < toggleX + buttonSize) return 2;
            if (x >= plusX && x < plusX + buttonSize) return 3;
        }
        if (speedH > 0 && y >= speedY && y < speedY + speedH) {
            for (int i = 0; i < SPEED_CELLS; i++) {
                int left = speedCellX(i);
                int width = speedCellW(i);
                if (width > 0 && x >= left && x < left + width) return 4 + i;
            }
        }
        if (x >= clockX && x < clockX + clockW
                && y >= clockY && y < clockY + clockH) return 2;
        return 0;
    }

    static void activate(int id) {
        if (id == 1) Clock399s43.speedDown();
        else if (id == 2) Clock399s43.togglePause();
        else if (id == 3) Clock399s43.speedUp();
        else if (id >= 4 && id <= 8) Clock399s43.setSpeed(id - 3);
        else return;
        Hoi4Sound515.playClock(id == 2);
    }
}
