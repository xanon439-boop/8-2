package age.of.civilizations2.jakowski.lukasz;

import java.util.List;
import java.util.Random;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class StartupLoading399s10 {
    private static final String[] PCT_LABELS = new String[101];
    private static final Color IVORY = new Color(0xF3EAD2FF), GOLD = new Color(0xE8C778FF);
    private static final Color IRON = new Color(0x11171FE6), EDGE = new Color(0xA88B4EFF);
    private static final Color DARK = new Color(0x080D13FF), LOW = new Color(0xB58E44FF);
    private static final Color TINT = new Color();
    private static final Color SAVED = new Color();
    private static String cachedQuoteText, cachedQuoteSource;
    private static String cachedStage, cachedPct, cachedStatusLine, cachedSourceLine;
    private static int cachedQuote = -1, cachedWidth, lineCount;
    private static float cachedScale;
    private static final String[] wrappedLines = new String[2];
    private static float peakProgress = 0f;
    private static float displayProgress = 0f;
    private static int lastStep;
    private static int quote;
    private static final Random quoteRandom = new Random();
    private static int lastQuotePoolVersion = -1;
    private static long quoteShownNanos;

    static {
        for (int i = 0; i < PCT_LABELS.length; i++) PCT_LABELS[i] = i + "%";
    }

    private StartupLoading399s10() {}

    public static void drawColdStart(SpriteBatch oSB, int stepId) {
        if (stepId < 0 || oSB == null || !oSB.isDrawing()) return;
        int w = CFG.GAME_WIDTH;
        int h = CFG.GAME_HEIGHT;
        if (w <= 0 || h <= 0) return;
        int pixel = Images.pix255_255_255;
        if (pixel < 0 || pixel >= ImageManager.getImagesSize() || ImageManager.getImage(pixel) == null) return;

        SAVED.set(oSB.getColor());
        StartupConfig399s10.ensureLoaded();
        StartupConfig399s10.ensureBundleQuotesLoaded();
        if (stepId <= 1 && lastStep > 1) {
            peakProgress = displayProgress = 0f;
            lastQuotePoolVersion = -1;
        }
        lastStep = stepId;
        float delta = Math.min(0.1f, Math.max(0f, Gdx.graphics != null ? Gdx.graphics.getDeltaTime() : 0f));
        if (Float.isNaN(delta)) delta = 0f;
        updateProgress(stepId, delta);
        updateQuote();

        float ui = StartupConfig399s10.uiScale;
        try {
            StartupAssets399s10.drawVignette(oSB, w, h, 0.22f);
            drawStatus(oSB, w, h, ui);
            drawFooter(oSB, w, h, ui);
        } finally {
            oSB.setColor(SAVED);
        }
    }

    private static void updateQuote() {
        int count = StartupConfig399s10.quoteCount;
        if (count <= 0) return;
        long now = System.nanoTime();
        if (lastQuotePoolVersion != StartupConfig399s10.quotePoolVersion) {
            lastQuotePoolVersion = StartupConfig399s10.quotePoolVersion;
            quoteRandom.setSeed(now ^ (now >>> 32) ^ lastQuotePoolVersion);
            quote = quoteRandom.nextInt(count);
            quoteShownNanos = now;
        } else if (count > 1 && now - quoteShownNanos >= 3500000000L) {
            int next = quoteRandom.nextInt(count - 1);
            quote = next >= quote ? next + 1 : next;
            quoteShownNanos += ((now - quoteShownNanos) / 3500000000L) * 3500000000L;
        }
    }

    private static void updateProgress(int stepId, float delta) {
        int n;
        try {
            n = CFG.map != null ? CFG.map.getMapNumOfProvinces(CFG.map.getActiveMapID()) : 0;
        } catch (RuntimeException ignored) {
            n = 0;
        }
        float denom = n > 0 ? (3f * n + 33f) : 0f;
        float raw = denom > 0f ? Math.max(0f, Math.min(1f, stepId / denom)) : 0f;
        peakProgress = Math.max(peakProgress, raw);
        if (peakProgress >= 1f) displayProgress = 1f;
        else displayProgress += (peakProgress - displayProgress) * (delta * 8f);
    }

    private static Texture zetvlTex(int id) {
        if (id < 0) return null;
        try {
            Image img = Zetvl_Exclusive_ImageManager.getImage(id);
            return img != null && img.getTexture() != null && img.getTexture().getWidth() > 0
                    && img.getTexture().getHeight() > 0 ? img.getTexture() : null;
        } catch (RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void texture(SpriteBatch b, Texture t, int x, int y, int w, int h) {
        b.setColor(Color.WHITE);
        b.draw(t, x, -y - h, w, h, 0, 0, t.getWidth(), t.getHeight(), false, false);
    }

    private static void drawStatus(SpriteBatch b, int w, int h, float ui) {
        Texture statusTex = zetvlTex(Zetvl_Exclusive_Images.LoadingScreen_loadingStatus);
        int statusW = clamp(Math.round(w * .48f * ui), Math.round(w * .36f), Math.round(w * .66f));
        int tw = statusTex == null ? 7 : statusTex.getWidth();
        int th = statusTex == null ? 1 : statusTex.getHeight();
        int statusH = Math.round(statusW * (float) th / tw);
        if (statusH > Math.round(h * .145f)) {
            statusH = Math.round(h * .145f);
            statusW = Math.round(statusH * (float) tw / th);
        }
        int x = (w - statusW) / 2;
        if (statusTex != null) texture(b, statusTex, x, 0, statusW, statusH);
        else plate(b, x, 0, statusW, statusH, true);
        int textY = Math.round(statusH * .18f);
        int textH = Math.round(statusH * .38f);
        int textBottom = textY + textH;
        if (CFG.fontMain != null) {
            String stage = StartupConfig399s10.loadingStages[displayProgress < .25f ? 0
                    : displayProgress < .55f ? 1 : displayProgress < .85f ? 2 : 3];
            String pct = PCT_LABELS[(int) (displayProgress * 100f)];
            if (stage != cachedStage || pct != cachedPct) {
                cachedStage = stage;
                cachedPct = pct;
                cachedStatusLine = stage + "  " + pct;
            }
            int pad = Math.round(statusW * .14f);
            StartupAssets399s10.drawFittedText(b, cachedStatusLine, x + pad, textY,
                    statusW - 2 * pad, textH,
                    statusH * .23f / Math.max(1, CFG.TEXT_HEIGHT), IVORY, true);
        }
        drawProgress(b, w, statusTex, statusW, statusH, textBottom);
    }

    private static void drawProgress(SpriteBatch b, int w, Texture statusTex, int statusW, int statusH, int textBottom) {
        Texture p1Tex = zetvlTex(Zetvl_Exclusive_Images.LoadingScreen_Progress_1);
        Texture p2Tex = zetvlTex(Zetvl_Exclusive_Images.LoadingScreen_Progress_2);
        if (p1Tex == null || p2Tex == null) {
            int width = Math.round(statusW * .78f);
            int height = Math.max(5, Math.round(statusH * .09f));
            goldBar(b, (w - width) / 2, statusH - height - 2, width, height);
            return;
        }
        float s = statusTex != null ? statusW / (float) statusTex.getWidth()
                : statusW * .78f / Math.max(1, p2Tex.getWidth());
        int barW = Math.min(statusW - 12, Math.max(40, Math.round(p2Tex.getWidth() * s)));
        if (barW <= 0) return;
        int barH = Math.max(6, Math.round(p2Tex.getHeight() * s));
        int barX = (w - barW) / 2;
        int rawBarY = clamp(statusH - Math.round(4f * (p2Tex.getHeight() / 5f) * s),
                statusH - barH - 2, statusH - barH / 3);
        int barY = Math.max(textBottom + 2, rawBarY);
        if (barY + barH > statusH + Math.max(2, barH / 3)) {
            int available = statusH - barY;
            barH = Math.max(4, available + Math.max(2, available / 2));
        }
        int fillW = Math.max(0, Math.min(barW, Math.round(barW * displayProgress)));
        int remW = barW - fillW;
        b.setColor(Color.WHITE);
        if (fillW > 0) {
            int p2W = p2Tex.getWidth();
            int srcW = Math.max(1, Math.min(p2W, Math.round(p2W * (fillW / (float) barW))));
            b.draw(p2Tex, barX, -barY - barH, fillW, barH, 0, 0, srcW, p2Tex.getHeight(), false, false);
        }
        if (remW > 0) {
            int p1W = p1Tex.getWidth();
            int p1Cut = Math.max(0, Math.min(p1W - 1, Math.round(p1W * (fillW / (float) barW))));
            int p1Rem = p1W - p1Cut;
            if (p1Rem > 0) {
                b.draw(p1Tex, barX + fillW, -barY - barH, remW, barH, p1Cut, 0, p1Rem, p1Tex.getHeight(), false, false);
            }
        }
    }

    private static void drawFooter(SpriteBatch b, int w, int h, float ui) {
        Texture left = zetvlTex(Zetvl_Exclusive_Images.clausewitz_logo);
        Texture right = zetvlTex(Zetvl_Exclusive_Images.pdx_dev_logo);
        int pad = Math.max(16, Math.round(w * .018f));
        int logoH = clamp(Math.round(h * .068f * ui), 32, Math.round(h * .095f));
        int cap = Math.round(w * .16f);
        int leftLogoW = left == null ? Math.round(w * .14f) : logoWidth(left, logoH, cap);
        int rightLogoW = right == null ? 0 : logoWidth(right, logoH, cap);
        if (left != null) logo(b, left, pad, h - pad, leftLogoW);
        else if (CFG.fontMain != null) {
            StartupAssets399s10.drawFittedText(b, StartupConfig399s10.loadingBrand, pad, h - pad - logoH / 2,
                    leftLogoW, logoH / 2, logoH * .34f / Math.max(1, CFG.TEXT_HEIGHT), GOLD, true);
        }
        if (right != null) logo(b, right, w - pad - rightLogoW, h - pad, rightLogoW);
        int maxTipW = Math.max(200, w - 2 * (pad + Math.max(leftLogoW, rightLogoW) + pad));
        Texture tip = zetvlTex(Zetvl_Exclusive_Images.LoadingScreen_loadingTip);
        int tipW = Math.min(maxTipW, clamp(Math.round(w * .56f * ui), Math.round(w * .42f), Math.round(w * .68f)));
        int tw = tip == null ? 7 : tip.getWidth();
        int th = tip == null ? 1 : tip.getHeight();
        int tipH = Math.round(tipW * (float) th / tw);
        if (tipH > Math.round(h * .165f)) {
            tipH = Math.round(h * .165f);
            tipW = Math.round(tipH * (float) tw / th);
        }
        int x = (w - tipW) / 2, y = h - tipH;
        if (tip != null) texture(b, tip, x, y, tipW, tipH);
        else plate(b, x, y, tipW, tipH, false);
        if (CFG.fontMain != null && tipH > 0) drawQuote(b, w, y, tipW, tipH);
    }

    private static int logoWidth(Texture t, int height, int cap) {
        return Math.min(cap, Math.round(height * (float) t.getWidth() / t.getHeight()));
    }

    private static void logo(SpriteBatch b, Texture t, int x, int bottom, int width) {
        int height = Math.round(width * (float) t.getHeight() / t.getWidth());
        texture(b, t, x, bottom - height, width, height);
    }

    private static void drawQuote(SpriteBatch b, int w, int y, int tipW, int tipH) {
        int quoteCount = StartupConfig399s10.quoteCount;
        String[] quoteTexts = StartupConfig399s10.quoteTexts;
        String[] quoteSources = StartupConfig399s10.quoteSources;
        if (quoteCount <= 0 || quoteTexts == null || quoteTexts.length == 0) return;
        quote = clamp(quote, 0, Math.min(quoteCount, quoteTexts.length) - 1);
        String text = quoteTexts[quote];
        String src = (quoteSources != null && quote < quoteSources.length) ? quoteSources[quote] : null;
        if (text == null || text.isEmpty()) return;
        int innerW = Math.round(tipW * .74f);
        int x = (w - innerW) / 2;
        int bleed = tipW / 32;
        for (int row = 0; row < tipH; row++) {
            float t = (row + .5f) / tipH;
            TINT.set(DARK).lerp(LOW, .16f * t);
            TINT.a = .62f * Math.min(1f, Math.min(t / .22f, (1f - t) / .12f));
            rect(b, x - bleed, y + row, innerW + 2 * bleed, 1, TINT);
        }
        float quoteScale = tipH * .18f / Math.max(1, CFG.TEXT_HEIGHT);
        if (quote != cachedQuote || innerW != cachedWidth || quoteScale != cachedScale
                || !text.equals(cachedQuoteText) || (src == null ? cachedQuoteSource != null : !src.equals(cachedQuoteSource))) {
            List<String> lines = OrderMenu.wrap(text, Math.max(1, Math.round(innerW / quoteScale)));
            lineCount = Math.min(2, lines.size());
            for (int i = 0; i < lineCount; i++) wrappedLines[i] = lines.get(i);
            if (lines.size() > 2) {
                StringBuilder rest = new StringBuilder(wrappedLines[1]);
                for (int i = 2; i < lines.size(); i++) rest.append(lines.get(i));
                wrappedLines[1] = rest.toString();
            }
            cachedSourceLine = src == null || src.trim().isEmpty() ? null : "— " + src.trim();
            cachedQuoteText = text;
            cachedQuoteSource = src;
            cachedQuote = quote;
            cachedWidth = innerW;
            cachedScale = quoteScale;
        }
        boolean two = lineCount == 2;
        float centerOffset = cachedSourceLine == null ? (two ? .05f : .04f) : 0f;
        for (int i = 0; i < lineCount; i++) {
            int top = Math.round(tipH * (centerOffset + (two ? .22f + i * .23f : .28f)));
            int end = Math.round(tipH * (centerOffset + (two ? .45f + i * .23f : .64f)));
            StartupAssets399s10.drawFittedText(b, wrappedLines[i], x, y + top, innerW, end - top, quoteScale, IVORY, true);
        }
        if (cachedSourceLine == null) return;
        StartupAssets399s10.drawFittedText(b, cachedSourceLine, x, y + Math.round(tipH * (two ? .70f : .66f)),
                innerW, Math.round(tipH * .22f), tipH * .14f / Math.max(1, CFG.TEXT_HEIGHT), GOLD, true);
    }

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color color) {
        if (w <= 0 || h <= 0) return;
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        AdaptiveUi$Theme.rect(b, x, y - (pixel != null ? pixel.getHeight() : 0), w, h, color);
    }

    private static void plate(SpriteBatch b, int x, int y, int w, int h, boolean top) {
        for (int i = 0; i < h; i++) {
            int cut = Math.round(i * .65f);
            int row = y + (top ? i : h - 1 - i);
            int width = w - 2 * cut;
            rect(b, x + cut, row, width, 1, i == h - 1 ? EDGE : i == h - 2 ? DARK : IRON);
            if (top && i < h - 1) {
                rect(b, x + cut, row, 1, 1, EDGE);
                rect(b, x + cut + width - 1, row, 1, 1, EDGE);
                rect(b, x + cut + 1, row, 1, 1, DARK);
                rect(b, x + cut + width - 2, row, 1, 1, DARK);
            }
        }
        if (!top) {
            for (int i = -4; i <= 4; i++) {
                int r = 4 - Math.abs(i);
                rect(b, x + w / 2 - r, y + i, 2 * r + 1, 1, EDGE);
            }
        }
    }

    private static void goldBar(SpriteBatch b, int x, int y, int w, int h) {
        rect(b, x, y, w, h, EDGE);
        rect(b, x + 1, y + 1, w - 2, h - 2, DARK);
        int fill = Math.round((w - 2) * displayProgress);
        if (fill <= 0) return;
        for (int i = 0; i < fill; i++) {
            TINT.set(LOW).lerp(GOLD, i / (float) Math.max(1, fill - 1));
            rect(b, x + 1 + i, y + 1, 1, h - 2, TINT);
        }
        rect(b, x + 1, y + 1, fill, 1, IVORY);
        for (int r = 4; r >= 0; r--) {
            TINT.set(IVORY);
            TINT.a = .8f / (1 + r * r);
            rect(b, x + fill - r, y + h / 2 - r, 2 * r + 1, 2 * r + 1, TINT);
        }
    }
}
