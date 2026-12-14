package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class StartupLoading399s10 {
    private static final String[] PCT_LABELS = new String[101];
    private static final Color IVORY = new Color(1f, 0.95f, 0.81f, 1f);
    private static final Color BRASS = new Color(0.91f, 0.78f, 0.54f, 1f);
    private static final Color GOLD = new Color(1f, 0.84f, 0.39f, 1f);
    private static float peakProgress = 0f;
    private static float displayProgress = 0f;
    private static int lastStep;
    private static int quote;
    private static double quoteTimer;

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

        StartupConfig399s10.ensureLoaded();
        if (stepId <= 1 && lastStep > 1) {
            peakProgress = displayProgress = 0f;
            quote = 0;
            quoteTimer = 0;
        }
        lastStep = stepId;
        float delta = Math.min(0.1f, Math.max(0f, Gdx.graphics != null ? Gdx.graphics.getDeltaTime() : 0f));
        if (Float.isNaN(delta)) delta = 0f;
        updateProgress(stepId, delta);
        quoteTimer += delta;
        if (quoteTimer >= 5.5f) {
            quoteTimer -= 5.5f;
            quote++;
        }
        if (quote >= StartupConfig399s10.quoteCount) quote = 0;

        int margin = Math.round(h * 0.04f);
        int bannerW = Math.round(w * 0.68f);
        int baseW = Math.round(w * 0.88f);
        int baseH = Math.round(h * 0.16f);
        try {
            StartupAssets399s10.drawVignette(oSB, w, h, 0.45f);
            drawBanner(oSB, (w - bannerW) / 2, margin, bannerW, Math.round(h * 0.17f));
            drawBase(oSB, (w - baseW) / 2, h - margin - baseH, baseW, baseH, displayProgress);
        } finally {
            oSB.setColor(Color.WHITE);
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

    private static float scale(int h, float fraction) {
        return h * fraction * StartupConfig399s10.uiScale / Math.max(1, CFG.TEXT_HEIGHT);
    }

    private static void drawBanner(SpriteBatch b, int x, int y, int w, int h) {
        StartupAssets399s10.drawMenuPanel(b, x, y, w, h);
        if (CFG.fontMain == null) return;
        int pad = Math.min(w / 10, h / 5);
        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.quoteTexts[quote], x + pad, y + h / 6,
                w - 2 * pad, h / 2, scale(h, .26f), IVORY, true);
        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.quoteSources[quote], x + w * 2 / 3, y + h * 2 / 3,
                w / 3 - pad, h / 5, scale(h, .16f), BRASS, true);
    }

    private static void drawBase(SpriteBatch b, int x, int y, int w, int h, float progress) {
        int pad = Math.min(w / 20, h / 10);
        int left = w * 24 / 100;
        int right = w / 5;
        int plateX = x + w - right;
        int barX = x + left + 2 * pad;
        int barW = plateX - 2 * pad - barX;
        StartupAssets399s10.drawMenuPanel(b, x, y, w, h);
        StartupAssets399s10.drawBrassBox(b, x + pad, y + pad, left - pad, h - 2 * pad, false, false);
        StartupAssets399s10.drawBrassBox(b, plateX, y + pad, right - pad, h - 2 * pad, false, false);
        StartupAssets399s10.drawLoadingBar(b, barX, y + h / 2, barW, h / 3, progress);
        if (CFG.fontMain == null) return;

        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.loadingBrand, x + 2 * pad, y + 2 * pad,
                left - 3 * pad, h / 4, scale(h, .21f), GOLD, true);
        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.loadingSubtitle, x + 2 * pad, y + h / 2,
                left - 3 * pad, h / 3, scale(h, .16f), BRASS, true);

        String stage = StartupConfig399s10.loadingStages[progress < 0.25f ? 0
                : progress < 0.55f ? 1 : progress < 0.85f ? 2 : 3];
        StartupAssets399s10.drawFittedText(b, stage, barX, y + pad, barW, h * 2 / 5, scale(h, .21f), IVORY, true);

        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.loadingStatusLabel, plateX + pad, y + 2 * pad,
                right - 3 * pad, h / 5, scale(h, .15f), BRASS, true);
        StartupAssets399s10.drawFittedText(b, PCT_LABELS[(int) (progress * 100f)],
                plateX + pad, y + h * 9 / 20, right - 3 * pad, h * 2 / 5, scale(h, .31f), GOLD, true);
    }
}