package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;
import java.util.ArrayList;
import java.util.LinkedHashSet;

public final class StartupConfig399s10 {
    private StartupConfig399s10() {}

    private static final String ROOT = "UI/v399s10_startup/";
    private static boolean loaded;
    private static boolean transientFailure;
    private static int retryDelay;

    public static float uiScale = 1.0f;
    public static String menuTitle, menuSubtitle, versionStamp, defaultMusic, noSaveText;
    public static final String[] menuButtons = new String[8];

    public static String scenarioTitle, scenarioSubtitle, libraryTitle, librarySubtitle;
    public static String sandboxTitle, sandboxSubtitle, blocsTitle, scenarioBack, scenarioLoad, scenarioChoose;
    public static int factionCount;
    public static final String[] factionTags = new String[8];
    public static final String[] factionNames = new String[8];
    public static final String[] factionNotes = new String[8];

    public static String lobbyBack, lobbyRules, lobbyStart, difficultyPrefix, spiritsTitle, focusesTitle;
    public static String[] difficultyLabels, fogLabels, lobbyTabs, lobbyModes, spiritHints;

    public static String loadingBrand, loadingSubtitle, loadingStatusLabel;
    public static String[] loadingStages, quoteTexts, quoteSources;
    public static int quoteCount;
    public static int quotePoolVersion;
    private static final String QUOTES = "loading_quotes.json";
    private static final String BUNDLE = "game/languages/loading/Bundle";
    private static final String[] SOURCE_MARKERS = {"\n——", "\n—", "\n--", " —— ", " — "};
    private static boolean bundleLoaded;
    private static final int MAX_MANAGER_PROBES = 512;
    private static String cachedRawLang, cachedRawSettingsLang;
    private static String cachedNormLang, loadedSettingsLang;
    private static String attemptedLang, attemptedSettingsLang;
    private static long retryBundleAt;
    private static Object attemptedFiles, attemptedManager;

    public static boolean dispatchEnabled = true;
    public static String dispatchHeader, dispatchAdviceTitle, dispatchSuppressLabel, dispatchConfirmButton;
    public static String dispatchDefaultReport;
    public static String[] dispatchDefaultAdviceFocus, dispatchDefaultAdviceNoFocus;
    private static Country[] countries;

    public static void ensureLoaded() {
        if (loaded) return;
        if (retryDelay > 0 && Gdx.files != null) {
            retryDelay--;
            return;
        }
        loadConfiguration();
    }

    public static void reload() {
        cachedRawLang = cachedRawSettingsLang = null;
        cachedNormLang = loadedSettingsLang = null;
        retryBundleAt = 0;
        bundleLoaded = false;
        loadConfiguration();
    }

    private static void loadConfiguration() {
        retryDelay = 0;
        if (Gdx.files == null) {
            // Install defaults only once while waiting for the file service.
            if (loaded || transientFailure || loadingStages == null) {
                loadMenu(null);
                loadQuotes(null);
                loadDispatch(null);
            }
            loaded = false;
            transientFailure = false;
            return;
        }
        transientFailure = false;
        try {
            loadMenu(readJson("startup_config.json"));
        } catch (RuntimeException ignored) {
            loadMenu(null);
        }
        try {
            loadQuotes(readJson(QUOTES));
        } catch (RuntimeException ignored) {
            loadQuotes(null);
        }
        try {
            loadDispatch(readJson("opening_dispatch.json"));
        } catch (RuntimeException ignored) {
            loadDispatch(null);
        }
        loaded = !transientFailure;
        if (transientFailure) retryDelay = 60;
    }

    private static JsonValue readJson(String fileName) {
        String path = ROOT + fileName;
        try {
            JsonValue local = readObject(Gdx.files.local(path));
            if (local != null) return local;
        } catch (SerializationException ignored) {
            // Try the packaged configuration below.
        } catch (RuntimeException failure) {
            transientFailure = true;
        }
        try {
            return readObject(Gdx.files.internal(path));
        } catch (SerializationException ignored) {
            return null;
        } catch (RuntimeException failure) {
            transientFailure = true;
            return null;
        }
    }

    private static JsonValue readObject(FileHandle file) {
        if (!file.exists()) return null;
        String json = file.readString("UTF-8");
        try {
            JsonValue root = new JsonReader().parse(json);
            return root != null && root.isObject() ? root : null;
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    private static JsonValue get(JsonValue parent, String key) {
        return parent != null && parent.isObject() ? parent.get(key) : null;
    }

    private static String value(JsonValue parent, String key, String fallback) {
        JsonValue item = get(parent, key);
        return item != null && item.isString() ? item.asString() : fallback;
    }

    private static String[] labels(JsonValue parent, String key, String[] defaults) {
        JsonValue list = get(parent, key);
        if (list != null && list.isArray()) {
            int i = 0;
            for (JsonValue v = list.child; v != null && i < defaults.length; v = v.next, i++) {
                if (v.isString()) defaults[i] = v.asString();
            }
        }
        return defaults;
    }

    private static void loadMenu(JsonValue root) {
        JsonValue scale = get(root, "ui_scale");
        float size = scale != null && scale.isNumber() ? scale.asFloat() : 1.0f;
        uiScale = Float.isNaN(size) ? 1.0f : Math.max(0.75f, Math.min(1.40f, size));

        JsonValue menu = get(root, "main_menu");
        menuTitle = value(menu, "title", "KAISERREICH 1.7");
        menuSubtitle = value(menu, "subtitle", "世界大战的遗产");
        versionStamp = value(menu, "version_stamp", "KR 1.7 Crossroads of Civilization | HOI4 UI");
        defaultMusic = value(menu, "default_music", "帝国军乐广播");
        noSaveText = value(menu, "no_save_text", "暂无可用存档");
        JsonValue buttons = get(menu, "buttons");
        menuButtons[0] = value(buttons, "continue", "继续游戏");
        menuButtons[1] = value(buttons, "single_player", "单人游戏");
        menuButtons[2] = value(buttons, "load_save", "载入存档");
        menuButtons[3] = value(buttons, "editor", "剧本编辑器");
        menuButtons[4] = value(buttons, "tutorial", "教学演习");
        menuButtons[5] = value(buttons, "settings", "游戏设置");
        menuButtons[6] = value(buttons, "achievements", "成就图鉴");
        menuButtons[7] = value(buttons, "exit", "退出游戏");

        JsonValue scenario = get(root, "scenario");
        scenarioTitle = value(scenario, "header_title", "选择剧本");
        scenarioSubtitle = value(scenario, "header_subtitle", "KAISERREICH 1.7 · 战史档案");
        libraryTitle = value(scenario, "library_title", "全部剧本");
        librarySubtitle = value(scenario, "library_subtitle", "切换历史时代剧本");
        sandboxTitle = value(scenario, "sandbox_title", "自定义沙盒");
        sandboxSubtitle = value(scenario, "sandbox_subtitle", "切换地图 · 自由开局");
        blocsTitle = value(scenario, "blocs_title", "世界阵营格局");
        scenarioBack = value(scenario, "back_button", "< 返回主菜单");
        scenarioLoad = value(scenario, "load_button", "载入存档");
        scenarioChoose = value(scenario, "choose_button", "选择国家 >");
        loadFactions(get(scenario, "factions"));

        JsonValue lobby = get(root, "lobby");
        lobbyBack = value(lobby, "back_button", "< 切换剧本");
        lobbyRules = value(lobby, "rules_button", "游戏规则");
        lobbyStart = value(lobby, "start_button", "开始游戏");
        difficultyPrefix = value(lobby, "difficulty_prefix", "难度: ");
        difficultyLabels = labels(lobby, "difficulty_labels", new String[] {"平民", "常规", "老兵", "精英"});
        fogLabels = labels(lobby, "fog_labels", new String[] {"迷雾: 关", "迷雾: 经典", "迷雾: 探索"});
        lobbyTabs = labels(lobby, "tabs", new String[] {"概况", "政党", "军事", "介绍"});
        lobbyModes = labels(lobby, "modes", new String[] {"主要列强", "特色国家", "自由选国"});
        spiritsTitle = value(lobby, "spirits_title", "民族精神");
        focusesTitle = value(lobby, "focuses_title", "核心开局国策");
        spiritHints = labels(lobby, "spirit_hints", new String[] {"关注部队战力与动员", "关注政局与稳定度", "关注工业产能与建设", "关注危机对稳定度的影响", "关注海空作战与投送"});
    }

    private static void addFaction(String tag, String name, String note) {
        factionTags[factionCount] = tag;
        factionNames[factionCount] = name;
        factionNotes[factionCount++] = note;
    }

    private static void loadFactions(JsonValue list) {
        factionCount = 0;
        if (list != null && list.isArray()) {
            for (JsonValue v = list.child; v != null && factionCount < factionTags.length; v = v.next) {
                String tag = value(v, "tag", null);
                String name = value(v, "name", null);
                if (tag != null && name != null) addFaction(tag, name, value(v, "note", ""));
            }
        }
        if (factionCount == 0) {
            addFaction("ger", "帝国公约", "旧世界霸主 · 黑色星期一危机");
            addFaction("fra", "第三国际", "工团革命 · 复仇之火");
            addFaction("can", "协约国", "流亡旧臣 · 光复本土");
            addFaction("rus", "莫斯科协约", "东方巨熊 · 蓄势待发");
        }
        for (int i = factionCount; i < factionTags.length; i++) {
            factionTags[i] = factionNames[i] = factionNotes[i] = "";
        }
    }

    private static void loadQuotes(JsonValue root) {
        loadingBrand = value(root, "brand", "KAISERREICH 1.7");
        loadingSubtitle = value(root, "subtitle", "世界大战的遗产");
        loadingStatusLabel = value(root, "status_label", value(root, "entering_label", "正在载入"));
        loadingStages = labels(root, "stages", new String[] {
            "正在校准世界疆界与地图...", "正在构建欧陆铁路网与省份...",
            "正在唤醒各国参谋部与国策树...", "最高统帅部准备就绪..."
        });
        ensureBundleQuotesLoaded();
        if (!bundleLoaded) loadFallbackQuotes(root);
    }

    private static void loadFallbackQuotes(JsonValue root) {
        String[] oldTexts = quoteTexts, oldSources = quoteSources;
        buildFallbackQuotes(root);
        checkQuoteChange(oldTexts, oldSources);
    }

    private static void checkQuoteChange(String[] texts, String[] sources) {
        if (!java.util.Arrays.equals(texts, quoteTexts) || !java.util.Arrays.equals(sources, quoteSources))
            quotePoolVersion++;
    }

    private static void buildFallbackQuotes(JsonValue root) {
        JsonValue list = get(root, "quotes");
        quoteCount = 0;
        if (list != null && list.isArray()) {
            for (JsonValue v = list.child; v != null; v = v.next) {
                if (!value(v, "text", "").trim().isEmpty()) quoteCount++;
            }
        }
        if (quoteCount == 0) {
            quoteTexts = new String[] {
                "旧世界已在战火中倾覆，唯有握紧钢铁与意志者，方能决定新世纪的黎明。",
                "地图上的一寸红线，是前线将士走过的百里风雪。",
                "当最后一列军车驶过大桥，整条战线才得以迎来清晨。",
                "舰队驶出港口的那一夜，海岸上的灯火为他们亮到天明。",
                "帝国的边界写在条约上，帝国的命运握在人民手中。",
                "前线每多守住一小时，身后就有一座城能从容撤离。",
                "工厂的汽笛先于军号响起，远方的战场已在等待今日的钢铁。",
                "愿后人翻开这部战史时，已不知空袭警报为何声。"
            };
            quoteSources = new String[] {
                "凯撒世界 · 战史序言",
                "东线 · 冬季行军录",
                "西线 · 铁路兵日记",
                "北海 · 护航纪事",
                "凯撒世界 · 帝国兴衰录",
                "莱茵河畔 · 守军家书",
                "鲁尔 · 战时工厂志",
                "凯撒世界 · 战史终章"
            };
            quoteCount = quoteTexts.length;
            return;
        }
        quoteTexts = new String[quoteCount];
        quoteSources = new String[quoteCount];
        int i = 0;
        for (JsonValue v = list.child; v != null; v = v.next) {
            String text = value(v, "text", "").trim();
            if (!text.isEmpty()) setQuote(i++, text, value(v, "source", "").trim());
        }
    }

    private static void setQuote(int index, String text, String source) {
        if (source.isEmpty()) {
            for (String marker : SOURCE_MARKERS) {
                int pos = text.lastIndexOf(marker);
                if (pos <= 0) continue;
                source = text.substring(pos + marker.length()).trim();
                text = text.substring(0, pos).trim();
                break;
            }
        }
        quoteTexts[index] = text;
        quoteSources[index] = source;
    }

    private static boolean installBundle(ArrayList<String> quotes) {
        if (quotes.isEmpty()) return false;
        String[] oldTexts = quoteTexts, oldSources = quoteSources;
        quoteCount = quotes.size();
        quoteTexts = new String[quoteCount];
        quoteSources = new String[quoteCount];
        LinkedHashSet<String> seen = new LinkedHashSet<String>();
        int count = 0;
        for (String quote : quotes) {
            setQuote(count, quote, "");
            String text = quoteTexts[count];
            if (seen.add(text.length() + ":" + text + quoteSources[count])) count++;
        }
        if (count < quoteCount) {
            quoteTexts = java.util.Arrays.copyOf(quoteTexts, count);
            quoteSources = java.util.Arrays.copyOf(quoteSources, count);
        }
        quoteCount = count;
        checkQuoteChange(oldTexts, oldSources);
        return true;
    }

    private static String unescape(String value) {
        if (value.indexOf('\\') < 0) return value;
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\' || i + 1 == value.length()) {
                out.append(c);
                continue;
            }
            c = value.charAt(++i);
            switch (c) {
                case 'n': out.append('\n'); break;
                case 'r': out.append('\r'); break;
                case 't': out.append('\t'); break;
                case '\\': case '=': case ':': out.append(c); break;
                case 'u':
                    int code = 0;
                    for (int j = 1; j <= 4; j++) {
                        char hex = j < value.length() - i ? value.charAt(i + j) : 0;
                        int digit = hex <= 127 ? Character.digit(hex, 16) : -1;
                        if (digit < 0) {
                            code = -1;
                            break;
                        }
                        code = code * 16 + digit;
                    }
                    if (code < 0) out.append('\\').append(c);
                    else {
                        out.append((char) code);
                        i += 4;
                    }
                    break;
                default: out.append('\\').append(c);
            }
        }
        return out.toString();
    }

    private static ArrayList<String> parseBundle(String data) {
        ArrayList<String> quotes = new ArrayList<String>();
        if (data == null || data.isEmpty()) return quotes;
        StringBuilder line = new StringBuilder();
        int pos = data.startsWith("\uFEFF") ? 1 : 0;
        while (pos < data.length()) {
            int start = pos;
            while (pos < data.length() && data.charAt(pos) != '\r' && data.charAt(pos) != '\n') pos++;
            int end = pos;
            if (pos < data.length() && data.charAt(pos++) == '\r'
                    && pos < data.length() && data.charAt(pos) == '\n') pos++;
            while (start < end && data.charAt(start) <= ' ') start++;
            if (line.length() == 0 && (start == end || data.charAt(start) == '#' || data.charAt(start) == '!'))
                continue;
            int slash = end;
            while (slash > start && data.charAt(slash - 1) == '\\') slash--;
            if (pos < data.length() && ((end - slash) & 1) != 0) {
                line.append(data, start, end - 1);
                continue;
            }
            line.append(data, start, end);
            int separator = -1;
            int valueStart = 0;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '\\') {
                    i++;
                    continue;
                }
                if (c == '=' || c == ':' || " \t\f".indexOf(c) >= 0) {
                    separator = i;
                    while (i < line.length() && " \t\f".indexOf(line.charAt(i)) >= 0) i++;
                    if (i < line.length() && (line.charAt(i) == '=' || line.charAt(i) == ':')) i++;
                    while (i < line.length() && " \t\f".indexOf(line.charAt(i)) >= 0) i++;
                    valueStart = i;
                    break;
                }
            }
            if (separator >= 0 && !"NumOfTexts".equalsIgnoreCase(unescape(line.substring(0, separator).trim()))) {
                String text = unescape(line.substring(valueStart)).trim();
                if (!text.isEmpty()) quotes.add(text);
            }
            line.setLength(0);
        }
        return quotes;
    }

    private static boolean readBundle(String path) {
        for (int i = 0; i < 2; i++) {
            try {
                FileHandle file = i == 0 ? Gdx.files.local(path) : Gdx.files.internal(path);
                if (file.exists() && installBundle(parseBundle(file.readString("UTF-8")))) return true;
            } catch (RuntimeException ignored) {
                // The other file location may still be available.
            }
        }
        return false;
    }

    private static String normalizeLang(String raw) {
        if (raw == null) return "";
        String lang = raw.trim();
        int i = 0;
        while (i < lang.length() && (lang.charAt(i) == '_' || lang.charAt(i) <= ' ')) i++;
        lang = lang.substring(i).trim();
        return "default".equalsIgnoreCase(lang) ? "" : lang;
    }

    private static boolean readLanguage(String lang) {
        if (lang.isEmpty()) return false;
        if (readBundle(BUNDLE + "_" + lang + ".properties")) return true;
        int region = lang.indexOf('_');
        if (region < 0) region = lang.indexOf('-');
        return region > 0 && readBundle(BUNDLE + "_" + lang.substring(0, region) + ".properties");
    }

    public static void ensureBundleQuotesLoaded() {
        String rawLang = LanguageManager.presentLanguage;
        String rawSettings = CFG.settingsManager == null ? null : CFG.settingsManager.LANGUAGE_TAG;
        boolean sameLang = rawLang == cachedRawLang || (rawLang != null && rawLang.equals(cachedRawLang));
        boolean sameSettings = rawSettings == cachedRawSettingsLang
                || (rawSettings != null && rawSettings.equals(cachedRawSettingsLang));
        if (bundleLoaded && sameLang && sameSettings && attemptedFiles == Gdx.files) return;
        String present = bundleLoaded && sameLang ? cachedNormLang : normalizeLang(rawLang);
        String settings = bundleLoaded && sameSettings ? loadedSettingsLang : normalizeLang(rawSettings);
        cachedRawLang = rawLang;
        cachedRawSettingsLang = rawSettings;
        if (bundleLoaded && present.equals(cachedNormLang) && settings.equals(loadedSettingsLang)
                && attemptedFiles == Gdx.files) return;
        long now = System.nanoTime();
        if (!bundleLoaded && retryBundleAt != 0 && now - retryBundleAt < 0
                && present.equals(attemptedLang) && settings.equals(attemptedSettingsLang)
                && attemptedFiles == Gdx.files && attemptedManager == CFG.langManager) return;
        boolean restoreFallback = bundleLoaded;
        attemptedLang = present;
        attemptedSettingsLang = settings;
        attemptedFiles = Gdx.files;
        attemptedManager = CFG.langManager;
        bundleLoaded = Gdx.files != null && (readLanguage(present)
                || (!settings.equals(present) && readLanguage(settings)) || readBundle(BUNDLE + ".properties"));
        if (!bundleLoaded) bundleLoaded = loadManagerQuotes();
        if (bundleLoaded) {
            cachedNormLang = present;
            loadedSettingsLang = settings;
            retryBundleAt = 0;
        } else {
            retryBundleAt = now + 250000000L;
            if (restoreFallback) loadFallbackQuotes(Gdx.files == null ? null : readJson(QUOTES));
        }
    }

    private static boolean loadManagerQuotes() {
        if (CFG.langManager == null) return false;
        int count = 0;
        try {
            count = Integer.parseInt(CFG.langManager.getLoading("NumOfTexts").trim());
        } catch (Throwable ignored) {
            // Some bundles omit the count.
        }
        ArrayList<String> quotes = new ArrayList<String>();
        int missing = 0;
        // Probe both L0-based and L1-based bundles.
        long limit = count > 0 ? Math.min((long) count + 1, MAX_MANAGER_PROBES) : 129;
        for (long i = 0; i < limit; i++) {
            String key = "L" + i;
            try {
                String text = CFG.langManager.getLoading(key);
                if (text != null) text = text.trim();
                if (text != null && !text.isEmpty() && !key.equals(text)) {
                    quotes.add(text);
                    if (quotes.size() == count) break;
                    missing = 0;
                    continue;
                }
            } catch (Throwable ignored) {
                // Missing keys may throw.
            }
            if (++missing >= 8) break;
        }
        return installBundle(quotes);
    }

    private static final class Country {
        final String tag, report;
        final String[] names, advice;

        Country(String tag, String[] names, String report, String[] advice) {
            this.tag = tag;
            this.names = names;
            this.report = report;
            this.advice = advice;
        }
    }

    private static Country[] defaultCountries() {
        return new Country[] {
            new Country("ger", new String[] {"德意志帝国", "德意志第二帝国", "German Empire"},
                    "柏林急电：黑色星期一的金融风暴已从交易所蔓延至鲁尔工业区。西线须严密监视莱茵河，东线各部保持警戒。请先稳住国内信贷，确保两线铁路运输畅通。",
                    new String[] {"一、优先审议开局国策《{focus}》，稳住帝国政治与经济秩序。", "二、合理分配{civ_fac}座民工与{mil_fac}座军工，保持北海舰队与两线防务戒备。"}),
            new Country("fra", new String[] {"法兰西公社", "法国公社", "Commune of France"},
                    "巴黎急电：第三国际各成员正协调动员日程，莱茵复仇的呼声响彻各地公社。请统一北部铁路与工业区的调度，等待盟友确认集结日期。",
                    new String[] {"一、优先推进开局国策《{focus}》，整合公社工业与军事路线。", "二、强化北部边防与装甲集群编制，随时准备应对欧陆决战。"}),
            new Country("eng", new String[] {"不列颠联盟", "英国联盟", "Union of Britain"},
                    "伦敦急电：大舰队已接到北大西洋护航任务。本土防务委员会报告沿海港口人手不足，请协调船厂排期，保障粮食运输与本土防务。",
                    null),
            new Country("can", new String[] {"加拿大", "Canada"},
                    "渥太华急电：王室召集协约国代表，商议重返不列颠的筹备工作。哈利法克斯港正清点船舶，请核实跨洋运力，并争取议会支持远征预算。",
                    null),
            new Country("aus", new String[] {"奥地利帝国", "Austrian Empire"},
                    "维也纳急电：多瑙河联邦整编方案即将交付各邦审议。布达佩斯仍对财政分摊持有异议，请协调各邦代表，先行统一铁路与工业统计。",
                    null),
            new Country("rus", new String[] {"俄罗斯共和国", "俄国共和国", "Russian Republic"},
                    "莫斯科急电：政府已将重整东欧疆域列入议程。西部各省铁路运力吃紧，议会仍在争论预算。请先稳定政局，再协调边境各省的动员计划。",
                    null),
            new Country("usa", new String[] {"美利坚合众国", "美国", "United States of America"},
                    "华盛顿急电：失业潮席卷工业带，各州与联邦的分歧日益加深。请以铁路枢纽和主要城市为支点巩固危机防线，协调各州工业动员，维持民生供应。",
                    null),
            new Country("jap", new String[] {"大日本帝国", "日本帝国", "Empire of Japan"},
                    "东京急电：内阁正审议太平洋扩张战略，海运燃料储备成为首要制约。请核对南方资源航线与本土船厂产能，再确定各阶段行动日程。",
                    null)
        };
    }

    private static void loadDispatch(JsonValue root) {
        JsonValue enabled = get(root, "enabled");
        dispatchEnabled = enabled == null || !enabled.isBoolean() || enabled.asBoolean();
        dispatchHeader = value(root, "header_title", "{country} · 局势简报");
        dispatchAdviceTitle = value(root, "advice_title", "参谋部首步建议");
        dispatchSuppressLabel = value(root, "suppress_label", "本次运行不再提示");
        dispatchConfirmButton = value(root, "confirm_button", "遵命，元帅！");
        dispatchDefaultReport = value(root, "default_report", "{country}最高统帅部致电{leader}：1936年世界局势暗流涌动，各大阵营矛盾日趋尖锐。请尽快稳定国内秩序、规划工业与防务布局，引领国家走出动荡时代。");
        dispatchDefaultAdviceFocus = labels(root, "default_advice_with_focus", new String[] {"一、优先审议开局国策《{focus}》。", "二、核查民工建设排期与军工生产线，安排首批工业科研。"});
        dispatchDefaultAdviceNoFocus = labels(root, "default_advice_no_focus", new String[] {"一、核对民用工厂建设排期，优先补足工业与基建缺口。", "二、核查军工与船坞生产线，安排首批工业科研。"});

        JsonValue map = get(root, "countries");
        if (map == null || !map.isObject()) {
            countries = defaultCountries();
            return;
        }
        countries = new Country[map.size];
        int i = 0;
        for (JsonValue v = map.child; v != null; v = v.next) {
            if (!v.isObject() || v.name == null || v.name.length() == 0) continue;
            JsonValue match = get(v, "match");
            int count = match != null && match.isArray() ? match.size : 0;
            String[] names = labels(v, "match", new String[count]);
            JsonValue pair = get(v, "advice");
            String[] advice = null;
            if (pair != null && pair.isArray() && pair.size == 2) {
                advice = labels(v, "advice", new String[2]);
                if (advice[0] == null || advice[1] == null) advice = null;
            }
            countries[i++] = new Country(v.name, names, value(v, "report", null), advice);
        }
    }

    private static Country findCountry(String civTag, String civName) {
        ensureLoaded();
        if (civTag != null) {
            int end = civTag.indexOf('_');
            if (end < 0) end = civTag.length();
            for (Country c : countries) {
                if (c == null) break;
                if (c.tag.length() == end && civTag.regionMatches(true, 0, c.tag, 0, end)) return c;
            }
        }
        if (civName != null && civName.length() != 0) {
            for (Country c : countries) {
                if (c == null) break;
                for (String name : c.names) {
                    if (civName.equals(name)) return c;
                }
            }
        }
        return null;
    }

    public static String resolveDispatchReport(String civTag, String civName) {
        Country c = findCountry(civTag, civName);
        return c != null && c.report != null ? c.report : dispatchDefaultReport;
    }

    public static String[] resolveDispatchAdvice(String civTag, String civName, boolean hasFocus) {
        Country c = findCountry(civTag, civName);
        if (c != null && c.advice != null) {
            if (!hasFocus && (c.advice[0].contains("{focus}") || c.advice[1].contains("{focus}")))
                return dispatchDefaultAdviceNoFocus;
            return c.advice;
        }
        return hasFocus ? dispatchDefaultAdviceFocus : dispatchDefaultAdviceNoFocus;
    }

    private static final String[] TOKENS = {
        "{country}", "{leader}", "{civ_fac}", "{mil_fac}", "{dockyards}",
        "{stability}", "{war_support}", "{spirit}", "{focus}"
    };
    // Reuse the report and both advice lines while the dispatch data is unchanged.
    private static final String[] arguments = new String[TOKENS.length];
    private static final String[] templates = new String[3];
    private static final String[] results = new String[3];
    private static int nextSlot;

    private static boolean setArgument(int index, String value) {
        if (value == null) value = "";
        if (value.equals(arguments[index])) return false;
        arguments[index] = value;
        return true;
    }

    public static synchronized String formatTemplate(String tpl, String country, String leader,
            String civFac, String milFac, String dockyards, String stability, String warSupport,
            String spirit, String focus) {
        if (tpl == null) return "";
        if (tpl.indexOf('{') < 0) return tpl;
        boolean changed = setArgument(0, country);
        changed |= setArgument(1, leader);
        changed |= setArgument(2, civFac);
        changed |= setArgument(3, milFac);
        changed |= setArgument(4, dockyards);
        changed |= setArgument(5, stability);
        changed |= setArgument(6, warSupport);
        changed |= setArgument(7, spirit);
        changed |= setArgument(8, focus);
        for (int i = 0; i < templates.length; i++) {
            if (changed) templates[i] = null;
            else if (tpl.equals(templates[i])) return results[i];
        }

        // Scan only the original text so replacement values stay literal.
        StringBuilder out = new StringBuilder(tpl.length());
        for (int pos = 0; pos < tpl.length();) {
            int token = 0;
            if (tpl.charAt(pos) == '{') {
                while (token < TOKENS.length && !tpl.startsWith(TOKENS[token], pos)) token++;
                if (token < TOKENS.length) {
                    out.append(arguments[token]);
                    pos += TOKENS[token].length();
                    continue;
                }
            }
            out.append(tpl.charAt(pos++));
        }
        int slot = nextSlot;
        nextSlot = (slot + 1) % templates.length;
        templates[slot] = tpl;
        results[slot] = out.toString();
        return results[slot];
    }
}
