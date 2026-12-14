package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Render-thread snapshot. All parsing and formatting happens on selection changes. */
public final class StartupLobbyData399s10 {
    private StartupLobbyData399s10() {}

    private static final String NA = "—";
    private static int selected = -1, scenario = Integer.MIN_VALUE, nationScenario = Integer.MIN_VALUE;
    private static Object game, nationGame;
    public static String civName = NA, leaderName = NA, tierText = NA, capitalName = NA, scenarioHeader = "";
    public static String civFactoriesStr = NA, milFactoriesStr = NA, provincesStr = NA;
    public static String stabilityStr = NA, warSupportStr = NA, populationStr = NA, introRaw = "";
    public static String rulingPartyName = NA, rulingPartyPct = NA;
    public static int partyCount, spiritCount, focusCount, majorCount, regionalCount;
    public static final String[] partyNames = new String[12], partyPcts = new String[12];
    public static final Color[] partyCols = new Color[12];
    public static final String[] spiritNames = new String[6], spiritHint = new String[6], focusNames = new String[4];
    public static final int[] spiritCategories = new int[6], majorCivs = new int[12], regionalCivs = new int[14];
    public static final ArrayList<String> militaryLines = new ArrayList<String>(16);
    private static final int[] sizes = new int[12];
    private static final float[] weights = new float[12];
    private static float total;
    private static final Pattern PERCENT = Pattern.compile("[+-]?\\d+(?:\\.\\d+)?\\s*[%％]");
    private static final String[] HINTS = {
        "关注部队战力与动员", "关注政局与稳定度", "关注工业产能与建设", "关注危机对稳定度的影响", "关注海空作战与投送"
    };
    private static final Pattern[] TYPES = {
        Pattern.compile("军事|陆军|军队|兵|作战|战士|武装|动员|国防|装甲|参谋"),
        Pattern.compile("政治|政府|王|皇|议会|党|共和|民主|君主|领袖"),
        Pattern.compile("工业|经济|工厂|生产|贸易|资源|农业|财政|建设|铁路|资本"),
        Pattern.compile("危机|风暴|动荡|萧条|崩溃|腐败|分裂|内战|衰退|混乱|债务|叛乱"),
        Pattern.compile("海军|空军|航空|舰|航母|飞行|海上|制空|海权|空中")
    };

    public static void ensure(int civId) {
        int sc = CFG.game == null ? -1 : CFG.game.getScenarioID();
        if (game == CFG.game && scenario == sc && selected == civId) return;
        civName = leaderName = tierText = capitalName = civFactoriesStr = milFactoriesStr = NA;
        provincesStr = stabilityStr = warSupportStr = populationStr = rulingPartyName = rulingPartyPct = NA;
        introRaw = "";
        partyCount = spiritCount = focusCount = 0;
        total = 0;
        militaryLines.clear();
        Arrays.fill(partyNames, null);
        Arrays.fill(partyPcts, null);
        Arrays.fill(partyCols, null);
        Arrays.fill(spiritNames, null);
        Arrays.fill(spiritHint, null);
        Arrays.fill(spiritCategories, 0);
        Arrays.fill(focusNames, null);
        scenarioHeader = CFG.game == null ? "" : Pick368.scenarioName() + " · " + Game_Calendar.getCurrentDate();
        Civilization c = CFG.game != null && civId > 0 && civId < CFG.game.getCivsSize()
                ? CFG.game.getCiv(civId) : null;
        if (c != null) {
            Pick368.cache(civId);
            civName = c.getCivName();
            leaderName = Pick368.leaderName(c);
            tierText = Pick368.tier(c);
            populationStr = Pick368.people(c);
            provincesStr = String.valueOf(c.getNumOfProvinces());
            int cap = c.getCapitalProvinceID();
            if (cap >= 0 && cap < CFG.game.getProvincesSize() && CFG.game.getProvince(cap) != null)
                capitalName = CFG.game.getProvince(cap).getName();
            int[] fac = Pick368.cacheFac;
            if (fac != null && fac.length >= 2) {
                civFactoriesStr = String.valueOf(fac[0]);
                milFactoriesStr = String.valueOf(fac[1]);
            }
            Kr373.militaryRows(c, militaryLines);
            String row = Kr373.stabilityRow(c);
            if (row != null) {
                Matcher m = PERCENT.matcher(row);
                if (m.find()) stabilityStr = percent(m.group());
                if (m.find()) warSupportStr = percent(m.group());
            }
            if (Pick368.cacheInfo != null) {
                introRaw = Pick368.str(Pick368.cacheInfo, "description", "").trim();
                if (introRaw.isEmpty()) introRaw = Pick368.str(Pick368.cacheInfo, "summary", "").trim();
                if (introRaw.isEmpty()) introRaw = Pick368.str(Pick368.cacheInfo, "desc", "").trim();
            }
            readParties();
            spiritCount = split(Pick368.cacheSpirits, "[、,，·\\r\\n]+", spiritNames);
            focusCount = split(Pick368.cacheFocus, "[、,，\\r\\n]+", focusNames);
            for (int i = 0; i < spiritCount; i++) {
                int k = 4;
                while (k >= 0 && !TYPES[k].matcher(spiritNames[i]).find()) k--;
                spiritCategories[i] = k < 0 ? 1 : k;
                spiritHint[i] = HINTS[spiritCategories[i]];
            }
        }
        game = CFG.game;
        scenario = sc;
        selected = civId;
    }

    private static String percent(String s) {
        return s.replaceAll("\\s+", "").replace('％', '%');
    }

    private static int split(String raw, String delimiter, String[] out) {
        if (raw == null) return 0;
        int n = 0;
        for (String s : raw.split(delimiter)) {
            s = s.trim();
            if (!s.isEmpty()) out[n++] = s;
            if (n == out.length) break;
        }
        return n;
    }

    private static void readParties() {
        if (Pick368.partyRows == null) return;
        int n = Pick368.partyRows.size();
        partyCount = Math.min(n, partyNames.length);
        for (int i = 0; i < partyCount; i++) {
            int j = i == partyCount - 1 && Pick368.rulingRow >= partyCount && Pick368.rulingRow < n
                    ? Pick368.rulingRow : i;
            Object ro = Pick368.partyRows.get(j);
            String row = ro instanceof String ? (String) ro : (ro == null ? "" : ro.toString());
            partyNames[i] = PERCENT.matcher(row.replace("（执政）", "")).replaceAll("").trim();
            Object so = Pick368.partyShares != null && j < Pick368.partyShares.size()
                    ? Pick368.partyShares.get(j) : null;
            Number share = so instanceof Number ? (Number) so : null;
            float value = share == null ? 0 : share.floatValue();
            weights[i] = value > 0 && value <= 100 ? value : 0;
            total += weights[i];
            Object co = Pick368.partyColors != null && j < Pick368.partyColors.size()
                    ? Pick368.partyColors.get(j) : null;
            Color col = co instanceof Color ? (Color) co : null;
            partyCols[i] = col == null ? Color.GRAY : new Color(col);
        }
        for (int i = 0; i < partyCount; i++) {
            partyPcts[i] = Math.round(weights[i] * (total <= 1.001f ? 100f : 1f)) + "%";
            if (i == Pick368.rulingRow || (i == partyCount - 1 && Pick368.rulingRow >= partyCount
                    && Pick368.rulingRow < n)) {
                rulingPartyName = partyNames[i];
                rulingPartyPct = partyPcts[i];
            }
        }
    }

    static int resolveCivId(Object item) {
        if (item instanceof Integer) return ((Integer) item).intValue();
        String tag = item instanceof JsonValue ? Pick368.str((JsonValue) item, "tag", "")
                : item instanceof String ? (String) item : "";
        return tag == null || tag.trim().isEmpty() ? -1 : Pick368.find(tag.trim());
    }

    private static boolean major(int id) {
        for (int i = 0; i < majorCount; i++) if (majorCivs[i] == id) return true;
        return false;
    }

    public static void ensureNations() {
        int sc = CFG.game == null ? -1 : CFG.game.getScenarioID();
        if (nationGame == CFG.game && nationScenario == sc) return;
        majorCount = regionalCount = 0;
        Arrays.fill(majorCivs, 0);
        Arrays.fill(regionalCivs, 0);
        int n = CFG.game == null ? 0 : CFG.game.getCivsSize();
        if (n > 1 && Pick368.featured != null) {
            for (int i = 0; i < Pick368.featured.size() && majorCount < 12; i++) {
                int id = resolveCivId(Pick368.featured.get(i));
                if (id > 0 && id < n && !major(id) && CFG.game.getCiv(id) != null)
                    majorCivs[majorCount++] = id;
            }
        }
        for (int id = 1; id < n; id++) {
            if (major(id)) continue;
            Civilization c = CFG.game.getCiv(id);
            int size = c == null ? 0 : c.getNumOfProvinces();
            if (size <= 0) continue;
            int pos = regionalCount;
            while (pos > 0 && sizes[pos - 1] < size) pos--;
            if (pos == sizes.length) continue;
            if (regionalCount < sizes.length) regionalCount++;
            for (int j = regionalCount - 1; j > pos; j--) {
                sizes[j] = sizes[j - 1];
                regionalCivs[j] = regionalCivs[j - 1];
            }
            sizes[pos] = size;
            regionalCivs[pos] = id;
        }
        nationGame = CFG.game;
        nationScenario = sc;
    }

    private static final String[] DIFFICULTY = {"平民", "常规", "老兵", "精英"};
    private static final String[] FOG = {"迷雾: 关", "迷雾: 经典", "迷雾: 探索"};
    public static String getDifficultyLabel() {
        return DIFFICULTY[Math.max(0, Math.min(CFG.DIFFICULTY, DIFFICULTY.length - 1))];
    }
    public static void cycleDifficulty() { CFG.DIFFICULTY = (CFG.DIFFICULTY + 1) % 4; }
    public static String getFogLabel() {
        return FOG[Math.max(0, Math.min(CFG.FOG_OF_WAR, FOG.length - 1))];
    }
    public static void cycleFog() { CFG.FOG_OF_WAR = (CFG.FOG_OF_WAR + 1) % 3; }

    private static final float[] quad = new float[20];
    private static final float DARK = Color.toFloatBits(54, 35, 23, 255);
    private static final float BRASS = Color.toFloatBits(166, 124, 62, 255);
    private static final float LIGHT = Color.toFloatBits(255, 225, 157, 255);
    private static final float GLINT = Color.toFloatBits(255, 248, 211, 86);
    private static final float TAU = (float) (2 * Math.PI);

    private static Texture pixel() {
        Image img = ImageManager.getImage(Images.pix255_255_255);
        return img == null ? null : img.getTexture();
    }

    // Game coordinates use negative batch Y. Packed vertices leave batch tint untouched.
    private static void vertex(int i, float x, float y, float color) {
        quad[i] = x;
        quad[i + 1] = -y;
        quad[i + 2] = color;
        quad[i + 3] = quad[i + 4] = .5f;
    }

    private static void arc(SpriteBatch b, Texture t, float x, float y, float outer, float inner,
                            float start, float end, float color) {
        int steps = Math.max(1, (int) Math.ceil((end - start) * Math.sqrt(outer + 1)));
        float u = (float) Math.sin(start), v = -(float) Math.cos(start);
        for (int i = 1; i <= steps; i++) {
            vertex(0, x + inner*u, y + inner*v, color);
            vertex(5, x + outer*u, y + outer*v, color);
            float a = start + (end - start) * i / steps;
            u = (float) Math.sin(a);
            v = -(float) Math.cos(a);
            vertex(10, x + outer*u, y + outer*v, color);
            vertex(15, x + inner*u, y + inner*v, color);
            b.draw(t, quad, 0, 20);
        }
    }

    public static void drawIdeologyPie(SpriteBatch oSB, int cx, int cy, int radius) {
        if (oSB == null || radius < 2 || !oSB.isDrawing()) return;
        Texture t = pixel();
        if (t == null) return;
        float w = Math.max(1f, radius * .085f), r = radius - w;
        arc(oSB,t,cx,cy,radius,0,0,TAU,DARK);
        arc(oSB,t,cx,cy,radius-.15f*w,r+.2f*w,0,TAU,BRASS);
        arc(oSB,t,cx,cy,radius-.2f*w,r+.53f*w,-1.45f,.55f,LIGHT);
        float start = 0;
        for (int i = 0; i < partyCount; i++) {
            if (weights[i] <= 0) continue;
            float end = start + TAU * weights[i] / total;
            arc(oSB,t,cx,cy,r,0,start,end,partyCols[i].toFloatBits());
            start = end;
        }
        arc(oSB,t,cx,cy,r,r*.94f,-1.5f,.9f,GLINT);
    }

    // Normalized line segments, four coordinates per stroke.
    private static final int[][] SYMBOLS = {
        {-6,-4,6,-4, -6,-4,-5,3, 6,-4,5,3, -5,3,0,7, 5,3,0,7, 0,-8,0,4, -3,1,3,1},
        {-7,-5,-5,4, -7,-5,-3,0, -3,0,0,-6, 0,-6,3,0, 3,0,7,-5, 7,-5,5,4, -5,4,5,4, -5,1,5,1},
        {-8,0,-5,0, 5,0,8,0, 0,-8,0,-5, 0,5,0,8, -6,-6,-3,-3, 3,3,6,6, -6,6,-3,3, 3,-3,6,-6},
        {3,-8,-5,1, -5,1,4,-1, 4,-1,-3,8, 1,-6,-2,0, 2,0,-2,6},
        {0,-4,0,7, -4,-2,4,-2, -7,1,-5,5, -5,5,0,7, 0,7,5,5, 5,5,7,1, -7,1,-3,3, 7,1,3,3}
    };

    public static void drawSpiritCategoryEmblem(SpriteBatch oSB, int cx, int cy, int r, int category) {
        if (oSB == null || !oSB.isDrawing() || r < 2 || category < 0 || category >= SYMBOLS.length) return;
        Texture t = pixel();
        if (t == null) return;
        int[] lines = SYMBOLS[category];
        float s = r / 10f;
        for (int pass = 0; pass < 2; pass++) {
            float color = pass == 0 ? DARK : LIGHT;
            float h = Math.max(.65f, s * (category == 2 ? 1.2f : .85f)) + (pass == 0 ? .8f : 0);
            if (category == 2 || category == 4) {
                float ring = category == 2 ? 4.5f*s : 2*s;
                arc(oSB,t,cx,category == 2 ? cy : cy-5.5f*s,ring+h,Math.max(0,ring-h),0,TAU,color);
            }
            for (int i = 0; i < lines.length; i += 4) {
                float x = cx + lines[i]*s, y = cy + lines[i+1]*s;
                float a = cx + lines[i+2]*s, b = cy + lines[i+3]*s;
                float dx = a-x, dy = b-y, scale = h / (float) Math.sqrt(dx*dx + dy*dy);
                dx *= scale;
                dy *= scale;
                vertex(0,x-dx-dy,y-dy+dx,color);
                vertex(5,x-dx+dy,y-dy-dx,color);
                vertex(10,a+dx+dy,b+dy-dx,color);
                vertex(15,a+dx-dy,b+dy+dx,color);
                oSB.draw(t,quad,0,20);
            }
        }
    }
}
