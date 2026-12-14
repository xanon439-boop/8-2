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
    private static Object session;
    private static int quote = -1;
    private static Civilization country;
    private static String countryDate;

    static {
        for (int i = 0; i < PCT_LABELS.length; i++) PCT_LABELS[i] = i + "%";
    }

    private StartupLoading399s10() {}

    public static void onStart() {
        StartupConfig399s10.ensureLoaded();
        peakProgress = displayProgress = 0f;
        session = CFG.startTheGameData;
        quote = (quote + 1) % StartupConfig399s10.quoteCount;
        int id = CFG.game == null ? -1 : CFG.getActiveCivInfo();
        country = id > 0 && id < CFG.game.getCivsSize() ? CFG.game.getCiv(id) : null;
        String name = country == null ? "" : country.getCivName();
        String date = CFG.game == null ? "" : Game_Calendar.getCurrentDate();
        if (name == null) name = "";
        countryDate = date == null || date.isEmpty() ? name
                : name.isEmpty() ? date : name + " (" + date + ")";
    }

    public static void drawOverlay(SpriteBatch oSB, float progress) {
        if (quote < 0 || session != CFG.startTheGameData) onStart();
        if (quote >= StartupConfig399s10.quoteCount) quote = 0;
        float clamped = progress > 0f ? Math.min(progress, 1f) : 0f;
        if (clamped > peakProgress) peakProgress = clamped;
        float delta = Math.max(0f, Gdx.graphics.getDeltaTime());
        if (displayProgress < peakProgress) displayProgress += (peakProgress - displayProgress) * Math.min(1f, delta * 10f);
        if (peakProgress >= .999f) displayProgress = 1f;
        int w = CFG.GAME_WIDTH;
        int h = CFG.GAME_HEIGHT;
        int margin = Math.round(h * 0.04f);
        StartupAssets399s10.drawVignette(oSB, w, h, 0.50f);
        int bannerW = Math.round(w * 0.68f);
        drawBanner(oSB, (w - bannerW) / 2, margin, bannerW, Math.round(h * 0.17f));
        int baseW = Math.round(w * 0.88f);
        int baseH = Math.round(h * 0.16f);
        drawBase(oSB, (w - baseW) / 2, h - margin - baseH, baseW, baseH, displayProgress);
    }

    private static float scale(int h, float fraction) {
        return h * fraction * StartupConfig399s10.uiScale / Math.max(1, CFG.TEXT_HEIGHT);
    }

    private static void drawBanner(SpriteBatch b, int x, int y, int w, int h) {
        StartupAssets399s10.drawMenuPanel(b, x, y, w, h);
        int mid = x + w / 2;
        StartupAssets399s10.drawBrassBox(b, mid - w / 10, y - 2, w / 5, 5, true, false);
        StartupAssets399s10.drawBrassBox(b, mid - 9, y - 5, 18, 11, true, false);
        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.quoteTexts[quote], x + h / 5, y + h / 6,
                w - 2 * (h / 5), h / 2, scale(h, .26f), IVORY, true);
        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.quoteSources[quote], x + w * 2 / 3, y + h * 2 / 3,
                w / 3 - h / 5, h / 5, scale(h, .16f), BRASS, true);
    }

    private static void drawBase(SpriteBatch b, int x, int y, int w, int h, float progress) {
        int pad = h / 10;
        int left = w * 24 / 100;
        int right = w / 5;
        int plateX = x + w - right;
        StartupAssets399s10.drawMenuPanel(b, x, y, w, h);
        StartupAssets399s10.drawBrassBox(b, x + pad, y + pad, left - pad, h - 2 * pad, false, false);
        int textX = x + 2 * pad;
        if (country != null && !country.getFlag_IsNull() && country.getFlag() != null) {
            int fw = Math.min(left / 3, (h - 4 * pad) * 3 / 2);
            int fh = fw * 2 / 3;
            int fy = y + (h - fh) / 2;
            Image flag = country.getFlag();
            flag.draw(b, textX, fy - flag.getHeight(), fw, fh);
            GameUiPolish399s9.drawTopFlagFrameOverlay(b, textX, fy, fw, fh);
            textX += fw + pad;
        }
        int textW = x + left - pad - textX;
        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.enteringLabel, textX, y + 2 * pad,
                textW, h / 4, scale(h, .16f), BRASS, false);
        StartupAssets399s10.drawFittedText(b, countryDate, textX, y + h / 2,
                textW, h / 3, scale(h, .21f), IVORY, false);

        String stage = StartupConfig399s10.loadingStages[progress < 0.25f ? 0
                : progress < 0.55f ? 1 : progress < 0.85f ? 2 : 3];
        int barX = x + left + 2 * pad;
        int barW = plateX - 2 * pad - barX;
        StartupAssets399s10.drawFittedText(b, stage, barX, y + pad, barW, h * 2 / 5, scale(h, .21f), IVORY, true);
        StartupAssets399s10.drawLoadingBar(b, barX, y + h / 2, barW, h / 3, progress);

        StartupAssets399s10.drawBrassBox(b, plateX, y + pad, right - pad, h - 2 * pad, false, false);
        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.loadingBrand, plateX + pad, y + 2 * pad,
                right - 3 * pad, h / 5, scale(h, .15f), BRASS, true);
        StartupAssets399s10.drawFittedText(b, PCT_LABELS[(int) (progress * 100f)],
                plateX + pad, y + h * 9 / 20, right - 3 * pad, h * 2 / 5, scale(h, .31f), GOLD, true);
    }
}