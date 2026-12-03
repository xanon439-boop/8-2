package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import sun.misc.Unsafe;

public final class TradeUIProbe {
    private static final int BUYER = 1;
    private static final int SELLER = 2;
    private static final int STEEL = 0;
    private static final int TURN = 100;
    private static final int TRADE_LAW_PRICE = 1500;
    private static CampaignTrade.Market market;
    private static Object desk;
    private static Class<?> deskType;
    private static int previewRebuilds;

    private static void set(Class<?> type, Object target, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static CampaignTrade.Result result(int turn, int domestic, int imported, int exported) {
        var result = new CampaignTrade.Result(turn);
        result.domestic[STEEL] = domestic;
        result.fixedSteel = domestic;
        result.imports[STEEL] = imported;
        result.exports[STEEL] = exported;
        result.demand[STEEL] = 5;
        return result;
    }

    private static void prepareMarket(boolean candidate) throws Exception {
        var memory = Unsafe.class.getDeclaredField("theUnsafe");
        memory.setAccessible(true);
        market = (CampaignTrade.Market) ((Unsafe) memory.get(null)).allocateInstance(CampaignTrade.Market.class);
        var buyer = engineCountry(BUYER);
        var seller = engineCountry(SELLER);
        var spirit = new CivBonus_GameData();
        spirit.BONUS_TYPE = CivBonus_Type.BONUS;
        spirit.systemExportShare = 0.10f;
        CFG.game.getCiv(SELLER).civGameData.lBonuses.add(spirit);
        var buyerActual = result(TURN, 100, 27, 20);
        buyerActual.demand[STEEL] = 80;
        var sellerActual = result(TURN, 120, 0, 16);
        var sellerPreview = result(TURN + 1, 120, 0, 16);
        if (candidate) {
            reserve(buyerActual, BUYER);
            reserve(sellerActual, SELLER);
            reserve(sellerPreview, SELLER);
        }
        buyer.materialResult = buyerActual;
        seller.materialResult = sellerActual;
        var type = CampaignTrade.Market.class;
        set(type, market, "game", CFG.game);
        set(type, market, "turn", TURN + 1);
        set(type, market, "results", new CampaignTrade.Result[]{null, buyerActual, candidate ? sellerPreview : sellerActual});
        set(type, market, "countries", new IndustryRules.Country[]{null, buyer, seller});
        set(type, market, "marketKeys", new String[]{"", "BUYER", "SELLER"});
        set(type, market, "countryTags", new String[]{"", "BUYER", "SELLER"});
        set(type, market, "tags", Map.of("BUYER", BUYER, "SELLER", SELLER));
        set(type, market, "identities", Map.of("BUYER", BUYER, "SELLER", SELLER));
        set(type, market, "factories", new int[]{0, 20, 20});
        set(type, market, "initialFactories", new int[]{0, 20, 20});
        set(type, market, "ships", new int[3]);
        set(type, market, "routeCache", new HashMap<>(Map.of("1/2/false/", TradeRoutes.LAND)));
        set(type, market, "openOrders", Map.of());
        set(type, market, "locked", new java.util.BitSet());
        set(type, market, "receiptZones", Map.of());
        pinPreview();
        deskType = Class.forName(CampaignTrade.class.getName() + "$Desk");
        var constructor = deskType.getDeclaredConstructor(IndustryUi.Panel.class);
        constructor.setAccessible(true);
        desk = constructor.newInstance((Object) null);
    }

    private static void reserve(CampaignTrade.Result result, int nation) throws Exception {
        var migration = Class.forName(CampaignTrade.class.getPackageName() + ".TradeMarket399s");
        var reserve = migration.getDeclaredMethod("reserve", CampaignTrade.Result.class, int.class);
        reserve.setAccessible(true);
        reserve.invoke(null, result, nation);
    }

    // Keep the test independent of game turn generation. Market rows and the table still use the real DEX.
    private static void pinPreview() throws Exception {
        set(CampaignTrade.class, null, "preview", market);
        set(CampaignTrade.class, null, "previewGame", CFG.game);
        set(CampaignTrade.class, null, "previewTurn", Game_Calendar.TURN_ID);
    }

    private static IndustryRules.Country engineCountry(int nation) {
        return CFG.game.getCiv(nation).civGameData.industry;
    }

    private static void expect(boolean check, String failure) {
        if (!check) throw new AssertionError(failure);
    }

    private static int row(String fragment) {
        for (int i = 0; i < OrderMenu.rows.size(); i++) {
            if (OrderMenu.rows.get(i).contains(fragment)) return i;
        }
        throw new AssertionError("Missing row «" + fragment + "» in " + OrderMenu.rows);
    }

    private static void click(String rowText) {
        int index = row(rowText);
        expect(OrderMenu.clickable.get(index), "Expected enabled menu item: " + rowText);
        OrderMenu.onPick.choose(index);
    }

    private static void clickExact(String label) {
        for (int index = 0; index < OrderMenu.rows.size(); index++) {
            if (!OrderMenu.rows.get(index).equals(label)) continue;
            expect(OrderMenu.clickable.get(index), "Expected enabled menu item: " + label);
            OrderMenu.onPick.choose(index);
            return;
        }
        throw new AssertionError("Missing exact action «" + label + "» in " + OrderMenu.rows);
    }

    private static void mainMenu() throws Exception {
        // v400 起 Trade339.main 默认打开整屏面板；这里验证的是降级用的原菜单，面板另见 desk/。
        try {
            Class.forName(CampaignTrade.class.getPackageName() + ".TradeDesk400").getDeclaredField("legacyMode").set(null, true);
        } catch (ClassNotFoundException before) {
            // 旧版 DEX 没有面板
        }
        var main = Trade339.class.getDeclaredMethod("main", deskType);
        main.setAccessible(true);
        main.invoke(null, desk);
    }

    private static void mainAndSeller(boolean candidate, int rate) throws Exception {
        mainMenu();
        expect(OrderMenu.title.startsWith("贸易"), "Trade home");
        var steelRow = OrderMenu.rows.get(row("钢铁"));
        expect(steelRow.contains("100"), "Home has actual steel production");
        click("钢铁");
        expect(OrderMenu.title.contains("卖家"), "Steel sellers");
        String sellerRow = OrderMenu.rows.get(row("卖方"));
        expect(sellerRow.contains("可卖"), "Seller should use real market listing");
        if (candidate) {
            expectAmounts(steelRow, 50, 20, 50, false);
            expectAmounts(OrderMenu.rows.get(0), 50, 20, 50, false);
            expectAmounts(sellerRow, 72, 16, 48, true);
            expectSellerPrice(sellerRow, rate);
            String guide = OrderMenu.rows.get(row("直属附庸"));
            expect(guide.contains("1 座民工通常可买 8 单位") && guide.contains("同一直属附庸可买 40 单位")
                    && guide.contains("每批最多装 8 单位"), "Seller explains cost and shipping separately: " + guide);
            expect(sellerRow.contains("可卖 56"), "Seller offered 56 separate from sold, reserve and home");
            expect(steelRow.contains("缺 3") && OrderMenu.rows.get(0).contains("缺 3"),
                    "Real balance uses domestic 50 and imported 27 against demand 80");
        } else {
            expect(steelRow.contains(" · 出 20"), "Old display includes actual export only");
        }
        click("卖方");
        expect(OrderMenu.title.contains("钢铁") && OrderMenu.title.contains("卖方"), "Seller opens order quantities");
        row("+1 批");
        row("+5 批");
    }

    private static void expectAmounts(String text, int reserve, int sold, int home, boolean forecast) {
        expect(text.contains("法定出口 " + reserve), "Legal export allocation: " + text);
        String expectedLabel = forecast ? "预计出口 " : "实际出口 ";
        String otherLabel = forecast ? "实际出口 " : "预计出口 ";
        expect(text.contains(expectedLabel + sold) && !text.contains(otherLabel),
                "Expected " + expectedLabel + "label: " + text);
        expect(text.contains("国产可用 " + home), "Domestic usable stocks excluding imports: " + text);
    }

    public static void seedPreviewIfInvalidated() {
        try {
            var cached = CampaignTrade.class.getDeclaredField("preview");
            cached.setAccessible(true);
            if (market != null && cached.get(null) == null) {
                previewRebuilds++;
                pinPreview();
            }
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static void openLawThroughHome() throws Exception {
        mainMenu();
        expect(row("贸易法：") == 8, "Expected trade-law entry after six resources and refinery");
        click("贸易法：");
        expect(OrderMenu.title.contains("贸易法"), "Trade law opened from trade home");
        for (var label : new String[]{"出口导向", "自由贸易", "有限出口", "封闭经济"}) {
            lawIndex(label);
        }
    }

    private static void baselineLaw() throws Exception {
        var nation = engineCountry(BUYER);
        PoliticalPower.set(BUYER, 0);
        openLawThroughHome();
        chooseLaw("封闭经济");
        expect(nation.tradeLaw341 == 0, "Baseline peace blocks closed economy");
        chooseLaw("自由贸易");
        expect(nation.tradeLaw341 == 1 && PoliticalPower.get(BUYER) == 0
                && Law341.cooldown(BUYER) == 10, "Baseline policy is free and applies cooldown");
        click("贸易法：");
        chooseLaw("有限出口");
        expect(nation.tradeLaw341 == 1 && Law341.cooldown(BUYER) == 10,
                "Baseline cooldown prevents second change");
    }

    private static void changeState(int economy, boolean war, int points) {
        var nation = CFG.game.getCiv(BUYER);
        nation.civGameData.iEconomyLaw = economy;
        nation.war = war;
        PoliticalPower.set(BUYER, points);
    }

    private static void expectBlocked(String law, String reason) {
        int index = lawIndex(law);
        String text = OrderMenu.rows.get(index);
        expect(text.contains(reason),
                "Visible blocker for " + law + ": " + text);
        expect(!OrderMenu.clickable.get(index), "Blocked option must be disabled: " + text);
        int priorLaw = Law341.trade(BUYER);
        int priorPoints = PoliticalPower.get(BUYER);
        // Run the underlying callback deliberately, as if a stale UI had retained it.
        OrderMenu.onPick.choose(index);
        expect(Law341.trade(BUYER) == priorLaw && PoliticalPower.get(BUYER) == priorPoints,
                "Blocked option must leave law and PP unchanged");
    }

    private static void selectAndConfirm(String law, int expectedId, int remaining) {
        int index = lawIndex(law);
        expect(OrderMenu.clickable.get(index), "Eligible option is clickable");
        OrderMenu.onPick.choose(index);
        if (Law341.trade(BUYER) != expectedId) {
            var confirmation = OrderMenu.rows.stream().filter(line -> line.startsWith("确认")).findFirst();
            expect(confirmation.isPresent(), "Eligible option applies immediately or presents confirmation");
            click(confirmation.get());
        }
        expect(Law341.trade(BUYER) == expectedId && PoliticalPower.get(BUYER) == remaining,
                "One eligible policy change charges exactly 150 PP");
    }

    private static void openLawDirectly() {
        Law341.tradeMenu(BUYER, () -> {});
    }

    private static void candidateLaw() throws Exception {
        changeState(0, false, TRADE_LAW_PRICE - 1);
        openLawThroughHome();
        var explanationMenu = OrderMenu.active;
        click("每种国产原料");
        expect(OrderMenu.active != explanationMenu && OrderMenu.title.equals("贸易法"),
                "Selecting the explanation preserves the law menu");
        var menu = String.join(" ", OrderMenu.rows);
        expect((menu + OrderMenu.title).matches("(?s).*150(?:[.]0)?\\s*PP.*"), "Visible 150 PP price");
        expectBlocked("自由贸易", "不足");

        var expectedBonuses = Map.of(
                "出口导向", new String[]{"+10%", "+5%"},
                "自由贸易", new String[]{"+15%", "+10%"},
                "有限出口", new String[]{"+5%", "+1%"},
                "封闭经济", new String[]{"0", "0"});
        for (var law : expectedBonuses.entrySet()) {
            String text = OrderMenu.rows.get(lawIndex(law.getKey()));
            for (String bonus : law.getValue()) expect(text.contains(bonus), "Law bonus text: " + text);
        }

        changeState(0, false, TRADE_LAW_PRICE);
        openLawDirectly();
        int freeTrade = lawIndex("自由贸易");
        expect(OrderMenu.clickable.get(freeTrade), "Exactly 150 PP enables free trade");
        PoliticalPower.set(BUYER, TRADE_LAW_PRICE - 1);
        OrderMenu.onPick.choose(freeTrade);
        expect(Law341.trade(BUYER) == 0 && PoliticalPower.get(BUYER) == TRADE_LAW_PRICE - 1,
                "A formerly enabled choice revalidates PP at selection");

        changeState(0, true, TRADE_LAW_PRICE);
        openLawThroughHome();
        expectBlocked("有限出口", "部分动员");
        expectBlocked("封闭经济", "战时动员");

        changeState(1, false, 2 * TRADE_LAW_PRICE);
        openLawThroughHome();
        expectBlocked("封闭经济", "战争");
        selectAndConfirm("有限出口", 2, TRADE_LAW_PRICE);
        expect(OrderMenu.title.startsWith("贸易"), "Success returns to trade");
        expectAmounts(OrderMenu.rows.get(row("钢铁")), 50, 20, 50, false);
        click("贸易法：");
        selectAndConfirm("自由贸易", 1, 0);
        expect(Game_Calendar.TURN_ID == TURN, "Two changes completed in the same turn");

        changeState(2, false, TRADE_LAW_PRICE);
        openLawDirectly();
        expectBlocked("封闭经济", "战争");
        changeState(2, true, TRADE_LAW_PRICE);
        openLawDirectly();
        selectAndConfirm("封闭经济", 3, 0);
        expect(Law341.exportShare(BUYER) == 0, "Wartime closed economy does not reserve exports");

        changeState(0, false, TRADE_LAW_PRICE);
        openLawDirectly();
        expect(Law341.trade(BUYER) == 3 && Law341.exportShare(BUYER) == 0,
                "Existing closed economy is preserved when eligibility for a new switch changes");
        var activeMenu = OrderMenu.active;
        chooseLaw("封闭经济");
        expect(OrderMenu.active != activeMenu && OrderMenu.title.equals("贸易法"),
                "Selecting the current law reopens the law menu");
        expect(Law341.trade(BUYER) == 3 && PoliticalPower.get(BUYER) == TRADE_LAW_PRICE,
                "Selecting the active law leaves state and PP untouched");
        selectAndConfirm("出口导向", 0, 0);

        changeState(3, true, TRADE_LAW_PRICE);
        openLawDirectly();
        selectAndConfirm("封闭经济", 3, 0);
    }

    private static int lawIndex(String name) {
        for (int i = 0; i < OrderMenu.rows.size(); i++) {
            String clean = OrderMenu.rows.get(i).replace("【不可选】", "").replaceAll("^[\\x01\\x02✓ ]+", "");
            if (clean.startsWith(name)) return i;
        }
        throw new AssertionError("Missing law name: " + name);
    }

    private static void chooseLaw(String name) {
        OrderMenu.onPick.choose(lawIndex(name));
    }

    private static void byCountry(int rate) throws Exception {
        mainMenu();
        click("按国家浏览");
        expect(OrderMenu.title.contains("按国家浏览"), "Country browse from trade home");
        click("卖方");
        expect(OrderMenu.title.contains("可卖原料") && OrderMenu.title.contains("卖方"),
                "Country browse opens the seller commodities");
        String commodity = OrderMenu.rows.get(row("钢铁"));
        expectAmounts(commodity, 72, 16, 48, true);
        expectSellerPrice(commodity, rate);
        click("钢铁");
        expect(OrderMenu.title.contains("钢铁") && OrderMenu.title.contains("卖方"),
                "Country seller resource opens the same orders");
        row("+1 批");
    }

    private static void expectSellerPrice(String row, int rate) {
        String expected = "1 民工最多 " + rate + " 单位";
        String incorrect = "1 民工最多 " + (rate == 8 ? 40 : 8) + " 单位";
        expect(row.contains(expected) && !row.contains(incorrect), "Price for this seller: " + row);
    }

    private static void offerPrice(int rate) {
        String offer = market.offerStatus(BUYER, SELLER, STEEL, TradeRoutes.LAND, TradeRoutes.LAND);
        expect(offer.equals("陆路 · 1 民工最多 " + rate + " 单位"), "Real land quote status: " + offer);
        System.out.println("offerStatus «" + offer + "»");
    }

    private static void subjectPricing() throws Exception {
        offerPrice(8);
        byCountry(8);
        var seller = CFG.game.getCiv(SELLER);
        seller.puppetOf = BUYER;
        try {
            offerPrice(40);
            mainAndSeller(true, 40);
            byCountry(40);
            String reverse = market.offerStatus(SELLER, BUYER, STEEL, TradeRoutes.LAND, TradeRoutes.LAND);
            expect(reverse.equals("陆路 · 1 民工最多 8 单位"), "A subject buying from its overlord pays ordinary price");
            System.out.println("reverse offerStatus «" + reverse + "»");
        } finally {
            seller.puppetOf = 0;
        }
        offerPrice(8);
    }

    private static void openingPreview() throws Exception {
        var previous = engineCountry(BUYER).materialResult;
        var previousPreview = market.results[BUYER];
        var preview = result(TURN + 1, 40, 8, 4);
        reserve(preview, BUYER);
        engineCountry(BUYER).materialResult = null;
        market.results[BUYER] = preview;
        try {
            mainMenu();
            String material = OrderMenu.rows.get(row("钢铁"));
            expect(material.contains("预计"), "An opening forecast is clearly labeled: " + material);
            expectAmounts(material, 20, 4, 20, true);
            click("钢铁");
            expect(OrderMenu.rows.get(0).contains("预计"), "The same opening forecast appears inside sellers");
            expectAmounts(OrderMenu.rows.get(0), 20, 4, 20, true);
        } finally {
            engineCountry(BUYER).materialResult = previous;
            market.results[BUYER] = previousPreview;
        }
    }

    private static void budgetAction(String label, int savedValue, String display) throws Exception {
        int budgetIndex = row("自动进口预算 ·");
        expect(budgetIndex == OrderMenu.rows.size() - 1, "The budget entry is the last row");
        click("自动进口预算 ·");
        expect(OrderMenu.title.equals("自动进口预算")
                && OrderMenu.rows.get(0).contains("手动订单优先"), "Budget opens with its current rules");
        int priorRefreshes = previewRebuilds;
        clickExact(label);
        expect(OrderMenu.title.startsWith("贸易") && OrderMenu.rows.get(row("自动进口预算 ·")).equals("自动进口预算 · " + display + " ›"),
                "Budget save returns to trade with updated amount");
        expect(previewRebuilds == priorRefreshes + 1, "Budget save invalidates the forecast once");
        var field = IndustryRules.Country.class.getDeclaredField("autoImportBudgetPlusOne399s");
        field.setAccessible(true);
        expect(field.getInt(engineCountry(BUYER)) == savedValue, "Budget persisted with separate unlimited and zero");
    }

    private static void expectSavedBudget(int expected) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var output = new ObjectOutputStream(bytes)) {
            output.writeObject(engineCountry(BUYER));
        }
        try (var input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            var reloaded = (IndustryRules.Country) input.readObject();
            var field = IndustryRules.Country.class.getDeclaredField("autoImportBudgetPlusOne399s");
            field.setAccessible(true);
            expect(field.getInt(reloaded) == expected, "Country save/load preserves the selected budget");
        }
    }

    private static void budget() throws Exception {
        mainMenu();
        expect(OrderMenu.rows.get(row("自动进口预算 ·")).contains("不限"), "Old country defaults to unlimited");
        budgetAction("减少 1 座", 20, "19 座民工");
        budgetAction("增加 1 座", 21, "20 座民工");
        budgetAction("增加 5 座", 26, "25 座民工");
        expectSavedBudget(26);
        budgetAction("减少 5 座", 21, "20 座民工");
        budgetAction("设为 0 座", 1, "0 座民工");
        budgetAction("减少 5 座", 1, "0 座民工");
        expectSavedBudget(1);
        budgetAction("不限", 0, "不限");
        expectSavedBudget(0);
    }

    private static void oldReceipt() throws Exception {
        var previous = engineCountry(BUYER).materialResult;
        engineCountry(BUYER).materialResult = result(TURN, 100, 27, 20);
        try {
            mainMenu();
            String material = OrderMenu.rows.get(row("钢铁"));
            expect(material.contains("实际出口 20") && material.contains("国产可用 80"),
                    "Older receipt keeps its historical funding and balance: " + material);
            expect(material.contains("法定出口") && !material.contains("法定出口 -1")
                    && !material.contains("法定出口 50"), "No fabricated reserve for older receipt: " + material);
        } finally {
            engineCountry(BUYER).materialResult = previous;
        }
    }

    private static void spiritInLawMenu(boolean candidate) {
        String sharePrefix = candidate ? "法定出口" : "出口上限";
        Law341.tradeMenu(SELLER, () -> {});
        expect(OrderMenu.rows.get(lawIndex("出口导向")).contains(sharePrefix + " 60%"),
                "Actual +10 percentage-point spirit affects the legal share");
        expect(OrderMenu.rows.get(lawIndex("自由贸易")).contains(sharePrefix + " 90%"),
                "Spirit also applies to the alternate open-economy law");
        expect(OrderMenu.rows.get(lawIndex("封闭经济")).contains(sharePrefix + " 0%"),
                "Closed economy ignores the export spirit");
        CFG.game.getCiv(SELLER).civGameData.lBonuses.get(0).systemSpiritInactive = true;
        Law341.tradeMenu(SELLER, () -> {});
        expect(OrderMenu.rows.get(lawIndex("出口导向")).contains(sharePrefix + " 50%"),
                "Inactive spirit does not change legal share");
    }

    public static void main(String[] args) throws Exception {
        boolean candidate = args.length == 1 && args[0].equals("candidate");
        prepareMarket(candidate);
        mainAndSeller(candidate, 8);
        spiritInLawMenu(candidate);
        if (candidate) {
            subjectPricing();
            openingPreview();
            oldReceipt();
            budget();
            candidateLaw();
        } else {
            baselineLaw();
        }
        System.out.println("PASS: real trade home, seller selection and law click policy");
    }
}
