package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class StartupLoading399s10 {
    private static final String[] QUOTES = {
        "旧世界已在战火中倾覆，唯有握紧钢铁与意志者，方能决定新世纪的黎明。",
        "地图上的一寸红线，是前线将士走过的百里风雪。",
        "当最后一列军车驶过大桥，整条战线才得以迎来清晨。",
        "舰队驶出港口的那一夜，海岸上的灯火为他们亮到天明。",
        "帝国的边界写在条约上，帝国的命运握在人民手中。",
        "前线每多守住一小时，身后就有一座城能从容撤离。",
        "工厂的汽笛先于军号响起，远方的战场已在等待今日的钢铁。",
        "愿后人翻开这部战史时，已不知空袭警报为何声。"
    };
    private static final String[] SOURCES = {
        "凯撒世界 · 战史序言", "东线 · 冬季行军录",
        "西线 · 铁路兵日记", "北海 · 护航纪事",
        "凯撒世界 · 帝国兴衰录", "莱茵河畔 · 守军家书",
        "鲁尔 · 战时工厂志", "凯撒世界 · 战史终章"
    };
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
        peakProgress = displayProgress = 0f;
        session = CFG.startTheGameData;
        quote = (quote + 1) % QUOTES.length;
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
        float clamped = progress > 0f ? Math.min(progress, 1f) : 0f;
        if (clamped > peakProgress) peakProgress = clamped;
        float delta = Math.max(0f, Gdx.graphics.getDeltaTime());
        if (displayProgress < peakProgress) displayProgress += (peakProgress - displayProgress) * Math.min(1f, delta * 10f);
        if (peakProgress >= .999f) displayProgress = 1f;
        int w = CFG.GAME_WIDTH;
        int h = CFG.GAME_HEIGHT;
        int margin = clamp(h * 0.04f, 16, 32);
        StartupAssets399s10.drawVignette(oSB, w, h, 0.50f);
        int bannerW = clamp(w * 0.68f, 440, 860);
        drawBanner(oSB, (w - bannerW) / 2, margin, bannerW, clamp(h * 0.16f, 72, 110));
        int baseW = clamp(w * 0.88f, 540, 1080);
        int baseH = clamp(h * 0.145f, 68, 96);
        drawBase(oSB, (w - baseW) / 2, h - margin - baseH, baseW, baseH, displayProgress);
    }

    private static int clamp(float value, int min, int max) {
        return Math.max(min, Math.min(max, Math.round(value)));
    }

    private static void drawBanner(SpriteBatch b, int x, int y, int w, int h) {
        StartupAssets399s10.drawMenuPanel(b, x, y, w, h);
        int mid = x + w / 2;
        StartupAssets399s10.drawBrassBox(b, mid - w / 10, y - 2, w / 5, 5, true, false);
        StartupAssets399s10.drawBrassBox(b, mid - 9, y - 5, 18, 11, true, false);
        StartupAssets399s10.drawFittedText(b, QUOTES[quote], x + 18, y + h / 6,
                w - 36, h / 2, 1.25f, IVORY, true);
        StartupAssets399s10.drawFittedText(b, SOURCES[quote], x + w * 2 / 3, y + h * 2 / 3,
                w / 3 - 16, h / 5, 0.85f, BRASS, true);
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
        StartupAssets399s10.drawFittedText(b, "正在进入", textX, y + 2 * pad,
                textW, h / 4, 0.85f, BRASS, false);
        StartupAssets399s10.drawFittedText(b, countryDate, textX, y + h / 2,
                textW, h / 3, 1f, IVORY, false);

        String stage = progress < 0.25f ? "正在校准世界疆界与地图..."
                : progress < 0.55f ? "正在部署欧陆铁路网与战线编制..."
                : progress < 0.85f ? "正在唤醒各国参谋部与国策树..."
                : "最高统帅部准备就绪...";
        int barX = x + left + 2 * pad;
        int barW = plateX - 2 * pad - barX;
        StartupAssets399s10.drawFittedText(b, stage, barX, y + pad, barW, h * 2 / 5, 1f, IVORY, true);
        StartupAssets399s10.drawLoadingBar(b, barX, y + h / 2, barW, h / 3, progress);

        StartupAssets399s10.drawBrassBox(b, plateX, y + pad, right - pad, h - 2 * pad, false, false);
        StartupAssets399s10.drawFittedText(b, "KAISERREICH 1.7", plateX + pad, y + 2 * pad,
                right - 3 * pad, h / 5, 0.8f, BRASS, true);
        StartupAssets399s10.drawFittedText(b, PCT_LABELS[(int) (progress * 100f)],
                plateX + pad, y + h * 9 / 20, right - 3 * pad, h * 2 / 5, 1.65f, GOLD, true);
    }
}
