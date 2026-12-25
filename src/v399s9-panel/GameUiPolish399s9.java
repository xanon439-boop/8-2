package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CountryPanelAssets399s9.Asset;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class GameUiPolish399s9 {
    private static final Color ACTION_NORMAL = new Color(242 / 255f, 233 / 255f, 213 / 255f, 1f);
    private static final Color ACTION_HOVER = new Color(1f, 227 / 255f, 160 / 255f, 1f);
    private static final Color ACTION_PRESSED = new Color(1f, 212 / 255f, 121 / 255f, 1f);
    private static final Color ACTION_DISABLED = new Color(164 / 255f, 169 / 255f, 173 / 255f, 1f);

    private static String lastFocusTapId;
    private static long lastFocusTapMs;
    private static String lastTechTapId;
    private static long lastTechTapMs;

    public static Color provinceActionTextColor(boolean clickable, boolean hovered, boolean pressed) {
        if (!clickable) return ACTION_DISABLED;
        if (pressed) return ACTION_PRESSED;
        return hovered ? ACTION_HOVER : ACTION_NORMAL;
    }

    public static double sanitizePercent(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(100.0, v));
    }

    public static boolean handleOrderMenuBack() {
        try {
            MenuManager mm = CFG.menuManager;
            if (mm == null || (mm.getDialogMenu() != null && mm.getDialogMenu().getVisible())
                    || (mm.getKeyboard() != null && mm.getKeyboard().getVisible())) {
                return false;
            }
            OrderMenu order = OrderMenu.active;
            if (order == null || !order.open || OrderMenu.owner != mm
                    || OrderMenu.group < 0 || mm.getViewID() != OrderMenu.group || !order.getVisible()) {
                return false;
            }
            java.util.List<?> menus = mm.getActiveMenu();
            if (menus == null || !menus.contains(order)) {
                return false;
            }
            order.onBackPressed();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void clearFocusDoubleTap() {
        lastFocusTapId = null;
        lastFocusTapMs = 0L;
    }

    public static boolean checkFocusDoubleTap(String prevSelectedId, String tappedId) {
        if (tappedId == null) {
            lastFocusTapId = null;
            return false;
        }
        long now = System.currentTimeMillis();
        long elapsed = now - lastFocusTapMs;
        if (prevSelectedId != null && prevSelectedId.equals(tappedId)
                && tappedId.equals(lastFocusTapId) && elapsed >= 0L && elapsed <= 450L) {
            lastFocusTapId = null;
            lastFocusTapMs = 0L;
            return true;
        }
        lastFocusTapId = tappedId;
        lastFocusTapMs = now;
        return false;
    }

    public static void clearTechDoubleTap() {
        lastTechTapId = null;
        lastTechTapMs = 0L;
    }

    public static boolean checkTechDoubleTap(String prevSelectedId, String tappedId) {
        if (tappedId == null) {
            lastTechTapId = null;
            return false;
        }
        long now = System.currentTimeMillis();
        long elapsed = now - lastTechTapMs;
        if (prevSelectedId != null && prevSelectedId.equals(tappedId)
                && tappedId.equals(lastTechTapId) && elapsed >= 0L && elapsed <= 450L) {
            lastTechTapId = null;
            lastTechTapMs = 0L;
            return true;
        }
        lastTechTapId = tappedId;
        lastTechTapMs = now;
        return false;
    }

    public static boolean canDoubleTapStartTech(int civId, String projectId) {
        try {
            if (CFG.SPECTATOR_MODE || projectId == null) return false;
            // The API stubs omit the InnerClasses metadata for the research types.
            java.lang.reflect.Method stateMethod = Research.class.getDeclaredMethod("state", int.class);
            Object state = stateMethod.invoke(null, civId);
            Object project = Research.catalog.get(projectId);
            if (state == null || project == null) return false;

            Class<?> stateType = stateMethod.getReturnType();
            Class<?> projectType = Class.forName(Research.class.getName() + "$Project");
            java.lang.reflect.Method eligible = Research.class.getDeclaredMethod("eligible", stateType, projectType);
            if (!Boolean.TRUE.equals(eligible.invoke(null, state, project))) return false;

            int slots = stateType.getDeclaredField("slots").getInt(state);
            String[] running = (String[]) stateType.getDeclaredField("running").get(state);
            for (int i = 0; i < slots; i++) {
                if (running[i] == null) return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    private static final class LayoutRow {
        final java.util.ArrayList<MenuElement> members = new java.util.ArrayList<MenuElement>();
        int height;
        int tier = 5;
    }

    public static void reorderBudgetMenuElements(java.util.List<MenuElement> elems) {
        if (elems == null || elems.size() <= 17) return;
        reorderRows(elems, new int[] {11, 12, 13, 17}, 20);
    }

    public static void reorderMapModesElements(java.util.List<MenuElement> elems) {
        if (elems == null || elems.isEmpty()) return;
        int minTopY = Integer.MAX_VALUE;
        boolean canPrioritize = elems.size() >= 23;
        for (MenuElement e : elems) {
            if (e == null) canPrioritize = false;
            else if (e.getVisible() && e.getHeight() > 0) minTopY = Math.min(minTopY, e.getPosY());
        }

        for (int i = 0; i < elems.size(); i++) {
            MenuElement e = elems.get(i);
            // ResourceMap reuses a native row class at physical index 1.
            if (i == 1 || e == null || !e.getVisible()) continue;
            String name = e.getClass().getName();
            if (name.contains("Desk348") || name.contains("Stance354") || name.contains("ResourceMap")) continue;
            String type = name.substring(name.lastIndexOf('.') + 1);
            if ((type.startsWith("Menu_InGame_MapModes$") || type.startsWith("Button_Menu_"))
                    && HudRoot399s43.isLegacyMapModeView(e.getCurrent())) {
                e.setVisible(false);
                e.setClickable(false);
            }
        }
        if (minTopY == Integer.MAX_VALUE) return;

        int landMode = 10;
        for (int i = 0; canPrioritize && i < elems.size(); i++) {
            MenuElement e = elems.get(i);
            if (!e.getVisible() || e.getHeight() <= 0
                    || !e.getClass().getName().endsWith("Desk348$Mode")) continue;
            try {
                if (!e.getClass().getDeclaredField("sea").getBoolean(e)) {
                    landMode = i;
                    break;
                }
            } catch (NoSuchFieldException | IllegalAccessException | SecurityException unavailable) {
                break; // Keep Buildings as the fallback.
            }
        }
        int[] priorities = canPrioritize ? new int[] {0, 22, 15, landMode, 13} : new int[0];
        // Each priority names one physical element. Only unranked entries need a Y/index sort.
        MenuElement[] ranked = new MenuElement[priorities.length];
        java.util.TreeMap<Long, MenuElement> remaining = new java.util.TreeMap<Long, MenuElement>();
        for (int i = 0; i < elems.size(); i++) {
            MenuElement e = elems.get(i);
            if (e == null || !e.getVisible() || e.getHeight() <= 0) continue;
            int tier = 0;
            while (tier < priorities.length && priorities[tier] != i) tier++;
            if (tier < priorities.length) ranked[tier] = e;
            else remaining.put(((long) e.getPosY() << 32) | i, e);
        }
        int y = minTopY;
        for (MenuElement e : ranked) {
            if (e == null) continue;
            e.setPosY(y);
            y += e.getHeight() + CFG.PADDING;
        }
        for (MenuElement e : remaining.values()) {
            e.setPosY(y);
            y += e.getHeight() + CFG.PADDING;
        }
        for (MenuElement e : elems) {
            if (e != null && !e.getVisible()) {
                e.setPosY(minTopY);
                e.setHeight(0);
            }
        }
    }

    public static void reorderBuildMenuElements(java.util.List<MenuElement> elems) {
        if (elems == null || elems.isEmpty()) return;
        int minTopY = Integer.MAX_VALUE;
        boolean hasTransfer = false;
        for (MenuElement e : elems) {
            if (e == null || !e.getVisible()) continue;
            if (e.getHeight() > 0) minTopY = Math.min(minTopY, e.getPosY());
            if (e.getClass().getName().endsWith("Menu_InGame_Build$27")) hasTransfer = true;
        }

        java.util.TreeMap<Long, java.util.List<MenuElement>> rows =
                new java.util.TreeMap<Long, java.util.List<MenuElement>>();
        for (MenuElement e : elems) {
            if (e == null) continue;
            String name = e.getClass().getName();
            boolean header = name.endsWith("Menu_InGame_Build$22");
            if (hideBuildEntry(name) || (header && !hasTransfer)) {
                e.setVisible(false);
                e.setClickable(false);
                continue;
            }
            if (header && !e.getVisible()) e.setVisible(true);
            if (!e.getVisible() || e.getHeight() <= 0) continue;
            // Within tier 6 the header precedes the action even for reversed or equal Y.
            // ProductionDesk.appendDockReturn uses the generic editor row class.
            Runnable action = e instanceof EventEditorUi$Row ? ((EventEditorUi$Row) e).action : null;
            boolean dockReturn = action != null && action.getClass().getName().contains("ProductionDesk$");
            int tier = dockReturn ? 7 : buildingTier(name);
            int order = tier * 2 + (header ? 0 : 1);
            long key = ((long) order << 32) + e.getPosY();
            java.util.List<MenuElement> row = rows.get(key);
            if (row == null) {
                row = new java.util.ArrayList<MenuElement>();
                rows.put(key, row);
            }
            row.add(e);
        }
        if (minTopY == Integer.MAX_VALUE) return;

        int y = minTopY;
        for (java.util.List<MenuElement> group : rows.values()) {
            LayoutRow row = new LayoutRow();
            for (MenuElement e : group) {
                // Keep side-by-side controls together, but stack colliding injected buttons.
                for (MenuElement other : row.members) {
                    if (e.getPosX() < other.getPosX() + other.getWidth()
                            && other.getPosX() < e.getPosX() + e.getWidth()) {
                        y += row.height + CFG.PADDING;
                        row = new LayoutRow();
                        break;
                    }
                }
                e.setPosY(y);
                row.members.add(e);
                row.height = Math.max(row.height, e.getHeight());
            }
            y += row.height + CFG.PADDING;
        }
        for (MenuElement e : elems) {
            if (e != null && !e.getVisible()) {
                e.setPosY(minTopY);
                e.setHeight(0);
            }
        }
    }

    private static boolean hideBuildEntry(String name) {
        String prefix = "Menu_InGame_Build$";
        int start = name.lastIndexOf(prefix);
        if (start < 0) return false;
        switch (name.substring(start + prefix.length())) {
            case "1": case "4": case "5": case "8": case "9":
            case "10": case "11": case "12": case "13": case "14": case "15":
            case "23": case "24": case "25": case "26":
            case "28": case "29": case "30": case "31": case "32": case "33":
                return true;
            default:
                return false;
        }
    }

    private static int buildingTier(String name) {
        if (name.contains("FactoryConstruction") || name.contains("IndustryUi")
                || name.contains("DockyardConstruction") || name.contains("RailConstruction")) return 0;
        if (name.endsWith("Menu_InGame_Build$16") || name.endsWith("Menu_InGame_Build$17")) return 1;
        if (name.endsWith("Menu_InGame_Build$2") || name.endsWith("Menu_InGame_Build$3")
                || name.endsWith("Menu_InGame_Build$20") || name.endsWith("Menu_InGame_Build$21")) return 2;
        if (name.endsWith("Menu_InGame_Build$6") || name.endsWith("Menu_InGame_Build$7")) return 3;
        if (name.endsWith("Menu_InGame_Build$18") || name.endsWith("Menu_InGame_Build$19")) return 4;
        if (name.endsWith("Menu_InGame_Build$22") || name.endsWith("Menu_InGame_Build$27")) return 6;
        return name.contains("ProductionDesk") ? 7 : 5;
    }

    private static void reorderRows(java.util.List<MenuElement> elems, int[] priorities, int background) {
        java.util.TreeMap<Integer, LayoutRow> rows = new java.util.TreeMap<Integer, LayoutRow>();
        for (int i = 0; i < elems.size(); i++) {
            if (i == background) continue;
            MenuElement e = elems.get(i);
            if (!e.getVisible() || e.getHeight() <= 0) continue;
            int y = e.getPosY();
            LayoutRow row = rows.get(y);
            if (row == null) {
                row = new LayoutRow();
                rows.put(y, row);
            }
            row.members.add(e);
            row.height = Math.max(row.height, e.getHeight());
            if (priorities == null) {
                row.tier = Math.min(row.tier, buildingTier(e.getClass().getName()));
            } else {
                for (int tier = 0; tier < priorities.length; tier++) {
                    if (priorities[tier] == i) row.tier = Math.min(row.tier, tier);
                }
            }
        }
        if (rows.isEmpty()) return;
        int y = rows.firstKey();
        for (int tier = 0; tier <= 5; tier++) {
            for (LayoutRow row : rows.values()) {
                if (row.tier != tier) continue;
                for (MenuElement e : row.members) e.setPosY(y);
                y += row.height + CFG.PADDING;
            }
        }
    }

    private static Slider activeDragSlider;
    private static int activeDragPixelX;
    private static int activeDragLastVal;
    private static int activeDragLastDispatchedVal;
    private static int tradeGrabOffsetX;

    private static final int IDLE = 0, PENDING = 1, HORIZONTAL = 2, VERTICAL = 3;
    private static int sellerDragState = IDLE;
    private static int sellerDragRow = -1;
    private static int sellerDragCiv = -1;
    private static String sellerDragKey;
    private static int sellerDragTab = -1;
    private static int sellerDragStartLots;
    private static int sellerDragPreviewLots;
    private static int sellerDragMax;
    private static int sellerDragDownX;
    private static int sellerDragDownY;

    public static void beginTradeSellerDrag(int rowIdx, int civId, String sellerKey, int tab,
            int startLots, boolean canPlus, int downX, int downY) {
        sellerDragRow = rowIdx;
        sellerDragCiv = civId;
        sellerDragKey = sellerKey;
        sellerDragTab = tab;
        sellerDragStartLots = startLots;
        sellerDragPreviewLots = Math.max(0, startLots);
        sellerDragMax = canPlus ? 100000 : sellerDragPreviewLots;
        sellerDragDownX = downX;
        sellerDragDownY = downY;
        sellerDragState = PENDING;
    }

    public static int moveTradeSellerDrag(int x, int y) {
        if (sellerDragState == IDLE || sellerDragState == VERTICAL) {
            return 0;
        }
        int slop = Math.max(10, Touch399s6b.dp(10));
        int dp12 = Math.max(12, Touch399s6b.dp(12));
        int dx = x - sellerDragDownX;
        int dy = y - sellerDragDownY;
        if (sellerDragState == PENDING) {
            int ax = Math.abs(dx);
            int ay = Math.abs(dy);
            int resolveThreshold = Math.max(slop * 2, 24);
            if (ax >= slop && ax * 5 > ay * 7) {
                sellerDragState = HORIZONTAL;
            } else if (ay >= slop || ax + ay >= resolveThreshold) {
                sellerDragState = VERTICAL;
                return 0;
            } else {
                return 1;
            }
        }
        int effectiveDx = dx > 0 ? dx - slop : (dx < 0 ? dx + slop : 0);
        long target = (long) sellerDragStartLots + (long) (effectiveDx / dp12);
        sellerDragPreviewLots = (int) Math.max(0L, Math.min(sellerDragMax, target));
        return 2;
    }

    public static boolean isTradeSellerDragHorizontal() {
        return sellerDragState == HORIZONTAL;
    }

    public static int getTradeSellerDragRow() {
        return sellerDragRow;
    }

    public static int getTradeSellerDragCiv() {
        return sellerDragCiv;
    }

    public static String getTradeSellerDragKey() {
        return sellerDragKey;
    }

    public static int getTradeSellerDragTab() {
        return sellerDragTab;
    }

    public static int getTradeSellerDragStartLots() {
        return sellerDragStartLots;
    }

    public static int getTradeSellerDragPreviewLots() {
        return sellerDragPreviewLots;
    }

    public static int tradeSellerDragPreview(int civId, String sellerKey) {
        return isTradeSellerDragHorizontal() && civId == sellerDragCiv
                && (sellerDragKey == null ? sellerKey == null : sellerDragKey.equals(sellerKey))
                ? sellerDragPreviewLots : -1;
    }

    public static void endTradeSellerDrag() {
        sellerDragState = IDLE;
        sellerDragRow = -1;
        sellerDragCiv = -1;
        sellerDragKey = null;
        sellerDragTab = -1;
        sellerDragStartLots = 0;
        sellerDragPreviewLots = 0;
        sellerDragMax = 0;
        sellerDragDownX = 0;
        sellerDragDownY = 0;
    }

    public static void beginSliderDrag(Slider s, int localX) {
        if (s == null) {
            endSliderDrag();
            return;
        }
        activeDragSlider = s;
        activeDragPixelX = Math.max(0, Math.min(localX, s.getWidth()));
        activeDragLastDispatchedVal = s.getCurrent();
        activeDragLastVal = activeDragLastDispatchedVal;
    }

    public static int computeSliderPosX(int iCurrent, int iMin, int iMax, int width) {
        if (width <= 0 || iMax <= iMin) return 0;
        long cur = Math.max((long) iMin, Math.min((long) iMax, (long) iCurrent));
        double ratio = (double) (cur - (long) iMin) / (double) ((long) iMax - (long) iMin);
        return Math.max(0, Math.min(width, (int) Math.round(ratio * (double) width)));
    }

    public static String formatDipTenths(int v) {
        long av = Math.abs((long) v);
        String prefix = (v < 0) ? "-" : "";
        return prefix + (av / 10L) + "." + (av % 10L);
    }

    public static String formatOccupiedProductivity(int civId) {
        if (civId <= 0 || CFG.game == null) return "--";
        try {
            Civilization civ = CFG.game.getCiv(civId);
            if (civ == null) return "--";
            String pkg = "age.of.civilizations2.jakowski.lukasz.";
            Class<?> occ = Class.forName(pkg + "Occ340");
            java.lang.reflect.Method occupied = occ.getDeclaredMethod("occupied", Province.class);
            java.lang.reflect.Method factor = occ.getDeclaredMethod("factor", Province.class, int.class);
            // IndustryRules.site(id) creates missing sites and marks control dirty.
            java.lang.reflect.Field index = Class.forName(pkg + "IndustryRules").getDeclaredField("INDEX");
            java.util.Map<?, ?> sites = (java.util.Map<?, ?>) index.get(null);
            java.lang.reflect.Field factories = Class.forName(pkg + "IndustryRules$Site").getDeclaredField("factories");
            factories.setAccessible(true);
            double sum = 0.0, weighted = 0.0;
            long totalFactories = 0;
            int count = 0;
            for (int i = 0; i < civ.getNumOfProvinces(); i++) {
                int id = civ.getProvinceID(i);
                Province p = CFG.game.getProvince(id);
                if (p == null || p.getCivID() != civId || !Boolean.TRUE.equals(occupied.invoke(null, p))) continue;
                double value = ((Number) factor.invoke(null, p, civId)).doubleValue();
                Object s = sites.get(Integer.valueOf(id));
                java.util.Collection<?> list = s == null ? null : (java.util.Collection<?>) factories.get(s);
                int weight = list == null ? 0 : list.size();
                sum += value;
                count++;
                weighted += value * weight;
                totalFactories += weight;
            }
            if (count == 0) return "--";
            // With no factories, show the mean potential productivity of occupied provinces.
            double average = totalFactories == 0 ? sum / count : weighted / totalFactories;
            return Math.round(average * 100.0) + "%";
        } catch (Exception ex) {
            return "--";
        } catch (LinkageError ex) {
            return "--";
        }
    }

    public static int computeSmoothSliderValue(Slider s, int localX, int min, int max) {
        if (max <= min) return min;
        if (s == null) {
            return min;
        }
        int width = Math.max(1, s.getWidth());
        int clampedX = Math.max(0, Math.min(localX, width));
        int val;
        if (clampedX <= 0) {
            val = min;
        } else if (clampedX >= width) {
            val = max;
        } else {
            val = (int) Math.max(min, Math.min(max, (long) min
                    + Math.round(((double) ((long) max - (long) min) * (double) clampedX) / (double) width)));
        }
        if (s == activeDragSlider) {
            activeDragPixelX = clampedX;
            activeDragLastVal = val;
        }
        return val;
    }

    public static boolean shouldFireSliderMoveCallback(Slider s) {
        if (s != activeDragSlider) {
            return true;
        }
        if (activeDragLastVal != activeDragLastDispatchedVal) {
            activeDragLastDispatchedVal = activeDragLastVal;
            return true;
        }
        return false;
    }

    public static int getSmoothSliderPosX(Slider s, int quantizedPosX) {
        return s != null && s == activeDragSlider ? activeDragPixelX : quantizedPosX;
    }

    public static void endSliderDrag() {
        activeDragSlider = null;
    }

    public static void beginTradeSliderDrag(int touchX, int knobCenterX, int knobHalfW) {
        int offset = touchX - knobCenterX;
        tradeGrabOffsetX = Math.abs(offset) <= Math.max(knobHalfW, 18) ? offset : 0;
    }

    public static int adjustTradeSliderTouchX(int touchX) {
        return touchX - tradeGrabOffsetX;
    }

    public static void endTradeSliderDrag() {
        tradeGrabOffsetX = 0;
    }

    public static final String EXTRA_FONT_GLYPHS = "审夜灯毫迟阅昼霜雪气射藩畅锚寻扫乘析汇璀璨唯软父赔瓶颈嵌↓▸";

    private static final Color BAR_SLATE = new Color(22f / 255f, 30f / 255f, 38f / 255f, 0.94f);
    private static final Color BAR_HEADER = new Color(30f / 255f, 41f / 255f, 51f / 255f, 0.92f);
    private static final Color BAR_STEEL = new Color(90f / 255f, 109f / 255f, 126f / 255f, 1f);
    private static final Color BAR_BRASS = new Color(140f / 255f, 120f / 255f, 74f / 255f, 1f);
    private static final Color BAR_GOLD = new Color(196f / 255f, 165f / 255f, 100f / 255f, 1f);
    private static final Color CAMPAIGN_TRIM = new Color(196f / 255f, 165f / 255f, 100f / 255f, 0.65f);

    private static final Color BRASS = new Color(0.72f, 0.60f, 0.36f, 1f);
    private static final Color DARK_BRASS = new Color(0.42f, 0.34f, 0.22f, 1f);
    private static final Color GOLD = new Color(0.90f, 0.74f, 0.40f, 1f);
    private static final Color PAPER = new Color(0.94f, 0.89f, 0.77f, 1f);
    private static final Color TAB_IDLE = new Color(0.063f, 0.078f, 0.098f, 1f);
    private static final Color STEEL = new Color(0.086f, 0.118f, 0.149f, 1f);
    private static final Color STEEL_ALT = new Color(0.114f, 0.153f, 0.196f, 1f);
    private static final Color STEEL_LIT = new Color(0.125f, 0.169f, 0.212f, 1f);
    private static final Color STEEL_HOVER = new Color(0.165f, 0.220f, 0.275f, 1f);
    private static final Color LOCKED_EDGE = new Color(0.25f, 0.23f, 0.24f, 1f);
    private static final Color LOCKED_FILL = new Color(0.11f, 0.11f, 0.13f, 1f);
    private static final Color LOCKED_STRIPE = new Color(0.49f, 0.31f, 0.30f, 1f);
    private static final Color LOCKED_TEXT = new Color(0.90f, 0.56f, 0.52f, 1f);
    private static final Color COPPER_FILL = new Color(0.25f, 0.13f, 0.12f, 1f);
    private static final Color COPPER_HOVER = new Color(0.33f, 0.18f, 0.15f, 1f);
    private static final Color COPPER_EDGE = new Color(0.68f, 0.32f, 0.27f, 1f);
    private static final Color CLOSE_FILL = new Color(0.510f, 0.176f, 0.231f, 1f);
    private static final Color CLOSE_HOVER = new Color(0.380f, 0.125f, 0.173f, 1f);
    private static final Color HEADER_BG = new Color(0.078f, 0.106f, 0.133f, 0.96f);
    private static final Color ACCEPT_FILL = new Color(0.14f, 0.25f, 0.17f, 0.96f);
    private static final Color ACCEPT_FILL_LIT = new Color(0.20f, 0.34f, 0.23f, 0.96f);
    private static final Color DECLINE_FILL = new Color(0.29f, 0.12f, 0.12f, 0.96f);
    private static final Color NEXT_TURN_FILL = new Color(0.16f, 0.24f, 0.17f, 0.96f);
    private static final Color NEXT_TURN_FILL_LIT = new Color(0.23f, 0.34f, 0.24f, 0.96f);

    private GameUiPolish399s9() {}

    public static boolean drawDeskHeaderPlate(SpriteBatch batch, int x, int y, int w, int h) {
        return drawNinePatchAsset(batch, Asset.DESK_HEADER_PLATE, x, y, w, h, 16, 12, 1f, 1f, 1f, 1f);
    }

    public static boolean drawDeskCardHeaderPlate(SpriteBatch batch, int x, int y, int w, int h) {
        return drawNinePatchAsset(batch, Asset.DESK_CARD_HEADER, x, y, w, h, 8, 6, 1f, 1f, 1f, 1f);
    }

    public static boolean drawHoi4SteelButton(SpriteBatch batch, int x, int y, int w, int h,
                                             boolean pressed, boolean active, boolean enabled) {
        if (!enabled) {
            return drawNinePatchAsset(batch, Asset.HOI4_BTN_STEEL, x, y, w, h, 16, 12, 0.56f, 0.58f, 0.62f, 0.88f);
        }
        if (pressed) {
            return drawNinePatchAsset(batch, Asset.HOI4_BTN_STEEL, x, y, w, h, 16, 12, 0.74f, 0.78f, 0.84f, 1f);
        }
        if (active) {
            return drawNinePatchAsset(batch, Asset.HOI4_BTN_STEEL, x, y, w, h, 16, 12, 1f, 0.96f, 0.86f, 1f);
        }
        return drawNinePatchAsset(batch, Asset.HOI4_BTN_STEEL, x, y, w, h, 16, 12, 0.92f, 0.94f, 0.98f, 1f);
    }

    public static boolean drawHoi4CloseButton(SpriteBatch batch, int x, int y, int w, int h, boolean pressed) {
        if (pressed) {
            return drawNinePatchAsset(batch, Asset.HOI4_BTN_CLOSE, x, y, w, h, 16, 12, 0.76f, 0.72f, 0.74f, 1f);
        }
        return drawNinePatchAsset(batch, Asset.HOI4_BTN_CLOSE, x, y, w, h, 16, 12, 1f, 1f, 1f, 1f);
    }

    public static boolean drawHoi4AcceptButton(SpriteBatch batch, int x, int y, int w, int h,
                                               boolean pressed, boolean enabled) {
        if (!enabled) {
            return drawNinePatchAsset(batch, Asset.HOI4_BTN_ACCEPT, x, y, w, h, 20, 12, 0.56f, 0.58f, 0.60f, 0.88f);
        }
        if (pressed) {
            return drawNinePatchAsset(batch, Asset.HOI4_BTN_ACCEPT, x, y, w, h, 20, 12, 0.74f, 0.78f, 0.76f, 1.0f);
        }
        return drawNinePatchAsset(batch, Asset.HOI4_BTN_ACCEPT, x, y, w, h, 20, 12, 1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static final Color ARMY_SLATE = new Color(22f / 255f, 30f / 255f, 38f / 255f, 1f);

    private static void solidRect(SpriteBatch oSB, int x, int y, int w, int h, Color c) {
        if (w <= 0 || h <= 0) return;
        Image pix = ImageManager.getImage(Images.pix255_255_255);
        oSB.setColor(c);
        pix.draw(oSB, x, y - pix.getHeight(), w, h);
    }

    private static final Color NODE_BLUE = new Color(90f / 255f, 139f / 255f, 184f / 255f, 1f);
    private static final Color NODE_CRIMSON = new Color(184f / 255f, 68f / 255f, 68f / 255f, 1f);
    private static final Color NODE_EMERALD = new Color(0.22f, 0.62f, 0.40f, 1f);
    private static final Color BLUEPRINT_BG = new Color(16f / 255f, 27f / 255f, 41f / 255f, 1f);
    private static final Color BLUEPRINT_GRID = new Color(27f / 255f, 46f / 255f, 69f / 255f, 1f);
    private static final Color SLOT_AMBER = new Color(229f / 255f, 178f / 255f, 76f / 255f, 1f);

    private static void chromeFrame(SpriteBatch oSB, int x, int y, int w, int h, int t, Color color) {
        solidRect(oSB, x, y, w, t, color);
        solidRect(oSB, x, y + h - t, w, t, color);
        solidRect(oSB, x, y + t, t, h - 2 * t, color);
        solidRect(oSB, x + w - t, y + t, t, h - 2 * t, color);
    }

    private static final Color NEWS_OUTER = new Color(38f / 255f, 34f / 255f, 28f / 255f, 1f);
    private static final Color NEWS_INNER = new Color(78f / 255f, 70f / 255f, 58f / 255f, 1f);
    private static final Color NEWS_PAPER = new Color(220f / 255f, 210f / 255f, 188f / 255f, 0.94f);
    private static final Color NEWS_INK = new Color(43f / 255f, 38f / 255f, 31f / 255f, 1f);
    private static final Color WAR_RED = new Color(154f / 255f, 51f / 255f, 51f / 255f, 1f);
    private static final Color WAR_BLUE = new Color(53f / 255f, 96f / 255f, 136f / 255f, 1f);
    private static final Color WAR_RED_WASH = new Color(154f / 255f, 51f / 255f, 51f / 255f, 0.10f);
    private static final Color WAR_BLUE_WASH = new Color(53f / 255f, 96f / 255f, 136f / 255f, 0.10f);
    private static final Color WAR_TRIM = new Color(201f / 255f, 164f / 255f, 92f / 255f, 0.55f);
    private static final Color REL_GREEN = new Color(59f / 255f, 125f / 255f, 79f / 255f, 1f);
    private static final Color REL_GOLD = new Color(201f / 255f, 164f / 255f, 92f / 255f, 1f);
    private static final Color REL_STEEL = new Color(70f / 255f, 96f / 255f, 120f / 255f, 1f);
    private static final Color REL_RECESS = new Color(17f / 255f, 24f / 255f, 32f / 255f, 0.24f);

    public static void drawEventNewspaperFrame(SpriteBatch oSB, int x, int y, int w, int h) {
        if (oSB == null || !oSB.isDrawing() || w <= 8 || h <= 8) return;
        float prevPacked = oSB.getPackedColor();
        try {
            chromeFrame(oSB, x, y, w, h, 1, NEWS_OUTER);
            chromeFrame(oSB, x + 3, y + 3, w - 6, h - 6, 1, NEWS_INNER);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawEventNewspaperMasthead(SpriteBatch oSB, int x, int y, int w, int h) {
        if (oSB == null || !oSB.isDrawing() || w <= 8 || h <= 6) return;
        float prevPacked = oSB.getPackedColor();
        try {
            Texture img = CountryPanelAssets399s9.get(Asset.HOI4_NEWS_HEADER);
            if (img != null) {
                oSB.setColor(1f, 1f, 1f, 1f);
                oSB.draw(img, x, -(y + h), w, h);
                return;
            }
            solidRect(oSB, x, y, w, h, NEWS_PAPER);
            solidRect(oSB, x, y, w, 1, NEWS_INK);
            solidRect(oSB, x, y + 2, w, 1, NEWS_INK);
            solidRect(oSB, x, y + h - 3, w, 1, NEWS_INK);
            solidRect(oSB, x, y + h - 1, w, 1, NEWS_INK);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawLegacyEventNewspaperOverlay(SliderMenu menu, SpriteBatch oSB, int ox, int oy) {
        if (menu == null || oSB == null || !oSB.isDrawing()) return;
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy;
        int w = menu.getWidth();
        int h = menu.getHeight();
        if (w <= 8 || h <= 8) return;
        float prevPacked = oSB.getPackedColor();
        try {
            drawEventNewspaperMasthead(oSB, x, y, w, Math.min(54, h / 6));
            drawEventNewspaperFrame(oSB, x, y, w, h);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawWarOverviewChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy) {
        if (menu == null || oSB == null || !oSB.isDrawing()) return;
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy;
        int w = menu.getWidth();
        int h = menu.getHeight();
        if (w <= 8 || h <= 8) return;
        float prevPacked = oSB.getPackedColor();
        try {
            SliderMenuTitle title = menu.getTitle();
            int titleH = title == null ? 0 : Math.max(0, title.getHeight());
            int top = y - titleH;
            int headerH = titleH > 0 ? titleH : Math.min(54, Math.max(5, h / 6));
            int mid = w / 2;
            solidRect(oSB, x, y, mid, h, WAR_RED_WASH);
            solidRect(oSB, x + mid, y, w - mid, h, WAR_BLUE_WASH);
            solidRect(oSB, x + mid, y, 1, h, WAR_TRIM);
            solidRect(oSB, x, top + 1, mid, 3, WAR_RED);
            solidRect(oSB, x + mid, top + 1, w - mid, 3, WAR_BLUE);
            solidRect(oSB, x, top, w, 1, WAR_TRIM);
            solidRect(oSB, x, top + headerH - 1, w, 1, WAR_TRIM);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawDiplomacyRelationChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy) {
        if (menu == null || oSB == null || !oSB.isDrawing()) return;
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy;
        int w = menu.getWidth();
        int h = menu.getHeight();
        if (w <= 8 || h <= 8) return;
        float prevPacked = oSB.getPackedColor();
        try {
            int segment = w / 4;
            solidRect(oSB, x + 1, y + 4, w - 2, h - 5, REL_RECESS);
            solidRect(oSB, x, y, w, 1, REL_STEEL);
            solidRect(oSB, x, y + 1, segment, 3, WAR_RED);
            solidRect(oSB, x + segment, y + 1, segment, 3, REL_GREEN);
            solidRect(oSB, x + 2 * segment, y + 1, segment, 3, REL_GOLD);
            solidRect(oSB, x + 3 * segment, y + 1, w - 3 * segment, 3, REL_STEEL);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    private static final Color BATTLE_EMERALD = new Color(62f / 255f, 142f / 255f, 104f / 255f, 1f);
    private static final Color BATTLE_RAIL = new Color(17f / 255f, 24f / 255f, 32f / 255f, 1f);
    private static final Color BUBBLE_KEYLINE = new Color(24f / 255f, 18f / 255f, 12f / 255f, 1f);
    private static final Color BUBBLE_BRASS = new Color(213f / 255f, 173f / 255f, 98f / 255f, 1f);

    public static void drawBattleCardChrome(SpriteBatch oSB, int x, int y, int w, int h, int mode) {
        if (oSB == null || !oSB.isDrawing() || w <= 2 || h <= 2) return;
        float prevPacked = oSB.getPackedColor();
        try {
            if (mode == 3) {
                solidRect(oSB, x + 1, y + 1, w - 2, h - 2, BATTLE_RAIL);
                chromeFrame(oSB, x, y, w, h, 1, BAR_BRASS);
            } else if (mode >= 0 && mode <= 2) {
                Color cap = mode == 0 ? BAR_GOLD : mode == 1 ? BATTLE_EMERALD : NODE_CRIMSON;
                Color edge = mode == 0 ? BAR_STEEL : BAR_BRASS;
                solidRect(oSB, x, y, w, 2, cap);
                solidRect(oSB, x, y + h - 1, w, 1, BAR_BRASS);
                if (mode != 1) solidRect(oSB, x, y + 2, 1, h - 3, edge);
                if (mode != 2) solidRect(oSB, x + w - 1, y + 2, 1, h - 3, edge);
            }
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawCombatBubbleFrame(SpriteBatch oSB, int x, int y, int w, int h) {
        if (oSB == null || !oSB.isDrawing() || w <= 2 || h <= 2) return;
        float prevPacked = oSB.getPackedColor();
        try {
            chromeFrame(oSB, x - 1, y - 1, w + 2, h + 2, 1, BUBBLE_KEYLINE);
            chromeFrame(oSB, x, y, w, h, 1, BUBBLE_BRASS);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawFocusNodeChrome(SpriteBatch oSB, int x, int y, int w, int h, int state, float progress, boolean selected) {
        if (oSB == null || !oSB.isDrawing() || w <= 4 || h <= 4) return;
        float prevPacked = oSB.getPackedColor();
        try {
            Color edge = state == 3 ? BAR_GOLD : state == 2 ? GOLD : state == 1 ? NODE_BLUE
                    : state == 4 ? LOCKED_EDGE : BAR_STEEL;
            chromeFrame(oSB, x, y, w, h, state >= 1 && state <= 3 ? 2 : 1, edge);
            if (state == 3) {
                int badgeW = Math.min(6, w - 4);
                solidRect(oSB, x + w - 2 - badgeW, y + 2, badgeW, Math.min(4, h - 4), NODE_EMERALD);
            } else if (state == 2) {
                int barH = Math.min(4, h - 4);
                int fill = Math.round((w - 4) * Math.max(0f, Math.min(1f, progress)));
                solidRect(oSB, x + 2, y + h - 2 - barH, w - 4, barH, TAB_IDLE);
                solidRect(oSB, x + 2, y + h - 2 - barH, fill, barH, NODE_EMERALD);
            } else if (state == 4) {
                int tw = Math.min(10, w);
                int th = Math.min(10, h);
                solidRect(oSB, x, y, tw, 1, NODE_CRIMSON);
                solidRect(oSB, x, y, 1, th, NODE_CRIMSON);
                solidRect(oSB, x + w - tw, y + h - 1, tw, 1, NODE_CRIMSON);
                solidRect(oSB, x + w - 1, y + h - th, 1, th, NODE_CRIMSON);
            }
            if (selected) chromeFrame(oSB, x + 1, y + 1, w - 2, h - 2, 1, GOLD);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawResearchSlotBlueprintChrome(SpriteBatch oSB, int x, int y, int w, int h, boolean active, boolean empty, float progress) {
        if (oSB == null || !oSB.isDrawing() || w <= 4 || h <= 4) return;
        float prevPacked = oSB.getPackedColor();
        try {
            solidRect(oSB, x, y, w, h, BLUEPRINT_BG);
            for (int dx = 16; dx < w - 2; dx += 16) {
                solidRect(oSB, x + dx, y + 2, 1, h - 4, BLUEPRINT_GRID);
            }
            for (int dy = 16; dy < h - 2; dy += 16) {
                solidRect(oSB, x + 2, y + dy, w - 4, 1, BLUEPRINT_GRID);
            }
            chromeFrame(oSB, x, y, w, h, empty || active ? 2 : 1, empty ? SLOT_AMBER : active ? BAR_GOLD : BAR_STEEL);
            if (!empty && progress > 0f) {
                int fill = Math.max(1, Math.round((w - 4) * Math.min(1f, progress)));
                int barH = Math.min(4, h - 4);
                solidRect(oSB, x + 2, y + h - 2 - barH, fill, barH, NODE_EMERALD);
                solidRect(oSB, x + 2, y + h - 2 - barH, fill, 1, BAR_GOLD);
            }
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    private static void clippedSolidRect(SpriteBatch oSB, int rx, int ry, int rw, int rh,
                                         int clipX, int clipY, int clipW, int clipH, Color color) {
        int left = Math.max(rx, clipX);
        int top = Math.max(ry, clipY);
        int right = Math.min(rx + rw, clipX + clipW);
        int bottom = Math.min(ry + rh, clipY + clipH);
        if (right > left && bottom > top) solidRect(oSB, left, top, right - left, bottom - top, color);
    }

    public static void drawResearchNodeAccent(SpriteBatch oSB, int x, int y, int w, int h, int status, int pct, int clipX, int clipY, int clipW, int clipH) {
        if (oSB == null || !oSB.isDrawing() || w <= 0 || h <= 0 || clipW <= 0 || clipH <= 0) return;
        float prevPacked = oSB.getPackedColor();
        try {
            Color edge = status == 3 ? BAR_GOLD : status == 2 ? GOLD : status == 1 ? NODE_BLUE : BAR_STEEL;
            clippedSolidRect(oSB, x, y, w, Math.min(h, status == 0 ? 1 : 2), clipX, clipY, clipW, clipH, edge);
            if (status == 2) {
                int fill = Math.round(w * (Math.max(0, Math.min(100, pct)) / 100f));
                int barH = Math.min(4, h);
                clippedSolidRect(oSB, x, y + h - barH, fill, barH, clipX, clipY, clipW, clipH, NODE_EMERALD);
            } else if (status == 3) {
                int badgeW = Math.min(6, w);
                clippedSolidRect(oSB, x + w - badgeW, y + 2, badgeW, Math.min(4, h - 2),
                        clipX, clipY, clipW, clipH, NODE_EMERALD);
            }
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawOutlinerTabTrim(SpriteBatch oSB, int x, int y, int w, int h) {
        if (oSB == null || !oSB.isDrawing() || w <= 2 || h <= 2) return;
        float prevPacked = oSB.getPackedColor();
        try {
            solidRect(oSB, x, y, w, 2, BAR_GOLD);
            solidRect(oSB, x, y + 2, 1, h - 3, BAR_BRASS);
            solidRect(oSB, x, y + h - 1, w, 1, BAR_BRASS);
            solidRect(oSB, x + 1, y + 2, 1, h - 3, BAR_STEEL);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static int clampOutlinerY(int rawY, int tabH) {
        int minY = CFG.BUTTON_HEIGHT * 2 + CFG.PADDING * 2;
        int maxY = CFG.GAME_HEIGHT - CFG.BUTTON_HEIGHT * 3 - CFG.PADDING * 2 - Math.max(0, tabH);
        if (maxY < minY) {
            return Math.max(0, Math.min(rawY, Math.max(0, CFG.GAME_HEIGHT - Math.max(0, tabH))));
        }
        return Math.max(minY, Math.min(rawY, maxY));
    }

    public static boolean drawArmyCardPlate(SpriteBatch oSB, int x, int y, int w, int h, Color accent) {
        if (oSB == null || !oSB.isDrawing() || w <= 0 || h <= 0) return false;
        float prevPacked = oSB.getPackedColor();
        try {
            if (!drawNinePatchAsset(oSB, Asset.HOI4_ARMY_CARD, x, y, w, h, 14, 12, 1f, 1f, 1f, 1f)) {
                solidRect(oSB, x, y, w, h, BAR_BRASS);
                solidRect(oSB, x + 1, y + 1, w - 2, h - 2, ARMY_SLATE);
            }
            solidRect(oSB, x + 1, y, w - 2, Math.min(2, h), accent != null ? accent : BAR_GOLD);
            return true;
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawTensionRingOverlay(SpriteBatch oSB, int x, int y, int w, int h, float tensionFrac) {
        if (oSB == null || !oSB.isDrawing() || w <= 0 || h <= 0) return;
        float prevPacked = oSB.getPackedColor();
        try {
            float t = Math.max(0f, Math.min(1f, tensionFrac));
            Texture img = CountryPanelAssets399s9.get(Asset.HOI4_TENSION_RING);
            if (img == null) return;
            if (t < 0.5f) {
                oSB.setColor(1f, 0.96f - 0.24f * t, 0.88f - 0.64f * t, 1f);
            } else {
                oSB.setColor(1f, 0.84f - 0.52f * (t - 0.5f), 0.56f - 0.24f * (t - 0.5f), 1f);
            }
            oSB.draw(img, x, -(y + h), w, h);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawTopFlagFrameOverlay(SpriteBatch oSB, int x, int y, int w, int h) {
        if (oSB == null || !oSB.isDrawing() || w <= 0 || h <= 0) return;
        float prevPacked = oSB.getPackedColor();
        try {
            Texture img = CountryPanelAssets399s9.get(Asset.HOI4_FLAG_FRAME);
            if (img != null) {
                oSB.setColor(1f, 1f, 1f, 1f);
                oSB.draw(img, x, -(y + h), w, h);
                return;
            }
            for (int i = 0; i < 2 && w > 2 * i && h > 2 * i; i++) {
                Color edge = i == 0 ? BAR_GOLD : BAR_BRASS;
                solidRect(oSB, x + i, y + i, w - 2 * i, 1, edge);
                solidRect(oSB, x + i, y + h - 1 - i, w - 2 * i, 1, edge);
                solidRect(oSB, x + i, y + i + 1, 1, h - 2 * i - 2, edge);
                solidRect(oSB, x + w - 1 - i, y + i + 1, 1, h - 2 * i - 2, edge);
            }
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawAlertHookChrome(SpriteBatch oSB, int x, int y, int w, int h, boolean ready) {
        if (oSB == null || !oSB.isDrawing() || w <= 0 || h <= 0) return;
        float prevPacked = oSB.getPackedColor();
        try {
            Color trim = ready ? BAR_GOLD : BAR_STEEL;
            solidRect(oSB, x, y, w, Math.min(2, h), trim);
            if (h > 2) solidRect(oSB, x, y + h - 1, w, 1, trim);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    private static boolean drawNinePatchAsset(SpriteBatch batch, Asset asset, int x, int y, int w, int h,
                                              int srcEdge, int dstEdge, float r, float g, float b, float a) {
        if (batch == null || !batch.isDrawing() || asset == null || srcEdge <= 0 || dstEdge <= 0
                || w <= dstEdge * 2 || h <= dstEdge * 2) {
            return false;
        }
        Texture tex = CountryPanelAssets399s9.get(asset);
        if (tex == null) {
            return false;
        }
        int tw = tex.getWidth();
        int th = tex.getHeight();
        if (tw <= srcEdge * 2 || th <= srcEdge * 2) {
            return false;
        }

        float saved = batch.getPackedColor();
        try {
            batch.setColor(r, g, b, a);
            for (int row = 0; row < 3; row++) {
                int sy = row == 0 ? 0 : (row == 1 ? srcEdge : th - srcEdge);
                int syEnd = row == 0 ? srcEdge : (row == 1 ? th - srcEdge : th);
                int dy = row == 0 ? y : (row == 1 ? y + dstEdge : y + h - dstEdge);
                int dyEnd = row == 0 ? y + dstEdge : (row == 1 ? y + h - dstEdge : y + h);
                int dh = dyEnd - dy;
                for (int col = 0; col < 3; col++) {
                    int sx = col == 0 ? 0 : (col == 1 ? srcEdge : tw - srcEdge);
                    int sxEnd = col == 0 ? srcEdge : (col == 1 ? tw - srcEdge : tw);
                    int dx = col == 0 ? x : (col == 1 ? x + dstEdge : x + w - dstEdge);
                    int dxEnd = col == 0 ? x + dstEdge : (col == 1 ? x + w - dstEdge : x + w);
                    int dw = dxEnd - dx;
                    batch.draw(tex, dx, (float) -dyEnd, dw, dh, sx, sy, sxEnd - sx, syEnd - sy, false, false);
                }
            }
            return true;
        } finally {
            batch.setPackedColor(saved);
        }
    }

    public static String normalizeGlyphs(String text) {
        if (text == null || text.isEmpty()) return text;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\u203a' || ch == '\u2039' || ch == '\u00b1') {
                return text.replace("估算 \u00b1", "误差")
                        .replace("估算\u00b1", "误差")
                        .replace("\u00b1", "+-")
                        .replace('\u203a', '>')
                        .replace('\u2039', '<');
            }
        }
        return text;
    }

    public static int topHudButtonWidth(Text btn, int extraPaddingCount) {
        String text = btn == null ? null : normalizeGlyphs(btn.getText());
        int textWidth = text == null || text.isEmpty() ? 0 : CFG.frontTextWidth(text);
        return Math.max(Touch399s6b.dp(46),
                Math.round(textWidth * 0.78f) + CFG.PADDING * (2 + extraPaddingCount)) + topLeftWidth();
    }

    private static int topLeftWidth() {
        int id = Images.top_left2;
        return id >= 0 && id < ImageManager.getImagesSize() ? ImageManager.getImage(id).getWidth() : 0;
    }

    public static void drawTopHudButton(Text btn, SpriteBatch batch, int ox, int oy, boolean active) {
        if (btn == null || batch == null || !batch.isDrawing()) return;
        int topLeftW = topLeftWidth();
        int w = btn.getWidth() - topLeftW;
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return;
        String text = normalizeGlyphs(btn.getText());
        Color color = btn.getColor(active);
        if (text == null || text.isEmpty() || color == null) return;
        int tw = Math.max(1, CFG.frontTextWidth(text));
        int th = Math.max(1, CFG.TEXT_HEIGHT);
        float scale = Math.min(0.80f, Math.min(w / (float) tw, h / (float) th));
        int x = btn.getPosX() + topLeftW + ox;
        int y = btn.getPosY() + oy + (h - Math.round(th * scale)) / 2;
        float packed = batch.getPackedColor();
        try {
            drawFittedLabel(batch, text, x, y, w, color, true, scale);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void openMetricShortcutMenu(String summary, boolean isStability) {
        if (CFG.SPECTATOR_MODE || !DivisionTouch.inputReady() || FrontRoster.country() <= 0) return;
        ModalGuard399s9.closeAll();
        if (isStability) {
            if (!Board400.openPolitics()) DomesticDesk.open();
        } else {
            LawDesk400.openLaws();
        }
    }

    public static void openResourceShortageAlert() {
        if (CFG.game == null || CFG.SPECTATOR_MODE || !DivisionTouch.inputReady()) return;
        if (FrontRoster.country() <= 0) return;
        ModalGuard399s9.closeAll();
        Top397w.trade(false);
    }

    public static void openManpowerShortageAlert() {
        if (CFG.game == null || CFG.SPECTATOR_MODE || !DivisionTouch.inputReady()) return;
        int civId = FrontRoster.country();
        if (civId <= 0) return;
        ModalGuard399s9.closeAll();
        BoardData400.openConscription(CFG.game, civId);
    }

    public static boolean handleTopBarClick(SliderMenu menu, int elementId) {
        if (menu == null || elementId < 0 || elementId >= menu.getMenuElementsSize()) return false;
        MenuElement el = menu.getMenuElement(elementId);
        if (el instanceof ManpowerSupport$ManpowerTop) {
            if (el.getVisible() && !CFG.SPECTATOR_MODE && DivisionTouch.inputReady() && CFG.game != null) {
                int civId = FrontRoster.country();
                if (civId > 0) {
                    ModalGuard399s9.closeAll();
                    BoardData400.openConscription(CFG.game, civId);
                }
            }
            return true;
        }
        if (elementId == 3 && menu instanceof Menu_InGame) {
            if (el != null && el.getVisible() && !CFG.SPECTATOR_MODE
                    && DivisionTouch.inputReady() && FrontRoster.country() > 0) {
                ModalGuard399s9.closeAll();
                Dept314.open(0xc);
            }
            return true;
        }
        return false;
    }

    public static void drawModalHeader(SliderMenuTitle header, SpriteBatch batch, int ox,
                                       int x, int y, int w, boolean active) {
        if (header == null || batch == null || !batch.isDrawing() || w <= 0) return;
        int h = header.getHeight();
        if (h <= 0) return;
        int left = x + ox;
        int top = y - h;
        float packed = batch.getPackedColor();
        try {
            int inset = 4 + CFG.PADDING;
            if (drawDeskHeaderPlate(batch, left, top, w, h)) {
                if (w > 32 && h > 16) {
                    rect(batch, left + 12, top + 6, Math.min(3, w - 24), h - 12, GOLD);
                }
                inset = Math.max(inset, 18);
            } else {
                rect(batch, left, top, w, h, STEEL);
                rect(batch, left, top, w, 1, BRASS);
                rect(batch, left, y - 1, w, 1, BRASS);
                rect(batch, left, top, Math.min(4, w), h, GOLD);
            }
            batch.setPackedColor(packed);
            drawBoundedText(batch, header.getText(), left + inset, top + 1,
                    w - inset - h, h - 2, PAPER, false);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawModalRowBG(MenuElement btn, SpriteBatch batch, int ox, int oy, boolean active) {
        if (btn == null || batch == null || !batch.isDrawing()) return;
        int x = btn.getPosX() + ox;
        int y = btn.getPosY() + oy;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return;

        boolean exit = false;
        Color edge = LOCKED_EDGE;
        Color fill = LOCKED_FILL;
        Color stripe = LOCKED_STRIPE;
        if (btn.getClickable()) {
            boolean lit = active || btn.getIsHovered();
            String text = btn.getText();
            String label = text == null ? "" : text.trim();
            if ("返回".equals(label) || "关闭".equals(label)) {
                exit = true;
                edge = BRASS;
                fill = lit ? CLOSE_HOVER : CLOSE_FILL;
                stripe = COPPER_EDGE;
            } else {
                edge = lit ? GOLD : DARK_BRASS;
                fill = lit ? STEEL_LIT : STEEL;
                stripe = lit ? GOLD : BRASS;
            }
        }
        float packed = batch.getPackedColor();
        try {
            if (exit && drawHoi4CloseButton(batch, x, y, w, h, active)) return;
            rect(batch, x, y, w, h, edge);
            rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
            rect(batch, x + 1, y + 1, Math.min(3, w - 2), h - 2, stripe);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawPageButtonBG(MenuElement btn, SpriteBatch batch, int ox, int oy,
                                        boolean active, boolean selected, boolean caution) {
        if (btn == null || batch == null || !batch.isDrawing()) return;
        int x = btn.getPosX() + ox;
        int y = btn.getPosY() + oy;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return;
        boolean lit = active || btn.getIsHovered();
        float packed = batch.getPackedColor();
        try {
            if (caution) {
                if (drawHoi4CloseButton(batch, x, y, w, h, active)) return;
                rect(batch, x, y, w, h, COPPER_EDGE);
                rect(batch, x + 1, y + 1, w - 2, h - 2, lit ? COPPER_HOVER : COPPER_FILL);
            } else if (drawHoi4SteelButton(batch, x, y, w, h, active, selected, btn.getClickable())) {
                if (selected && w > 28) {
                    rect(batch, x + 12, y + 2, w - 24, 2, GOLD);
                }
            } else if (selected) {
                rect(batch, x, y, w, h, GOLD);
                rect(batch, x + 1, y + 2, w - 2, h - 3, lit ? STEEL_HOVER : STEEL_LIT);
            } else {
                rect(batch, x, y, w, h, lit ? GOLD : BRASS);
                rect(batch, x + 1, y + 1, w - 2, h - 2, lit ? STEEL_LIT : STEEL);
                rect(batch, x + 1, y + 1, Math.min(3, w - 2), h - 2, BRASS);
            }
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawDiploTabBG(MenuElement btn, SpriteBatch batch, int ox, int oy,
                                      boolean active, boolean selected) {
        if (btn == null || batch == null) return;
        if (!batch.isDrawing()) return;
        int x = btn.getPosX() + ox;
        int y = btn.getPosY() + oy;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return;
        boolean lit = active || btn.getIsHovered();
        float packed = batch.getPackedColor();
        try {
            rect(batch, x, y, w, h, selected ? BRASS : DARK_BRASS);
            Color fill = selected ? (lit ? STEEL_HOVER : STEEL_LIT) : (lit ? STEEL : TAB_IDLE);
            rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
            if (selected) {
                rect(batch, x, y, w, Math.min(2, h), GOLD);
            } else {
                rect(batch, x, y + h - 1, w, 1, BRASS);
            }
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawActionRowBG(MenuElement btn, SpriteBatch batch, int ox, int oy,
                                       boolean active) {
        if (btn == null || batch == null) return;
        if (!batch.isDrawing()) return;
        int x = btn.getPosX() + ox + 3;
        int y = btn.getPosY() + oy + 2;
        int w = btn.getWidth() - 6;
        int h = btn.getHeight() - 4;
        if (w <= 4 || h <= 4) return;
        boolean enabled = btn.getClickable();
        boolean lit = enabled && (active || btn.getIsHovered());
        float packed = batch.getPackedColor();
        try {
            rect(batch, x, y, w, h, enabled ? (lit ? GOLD : DARK_BRASS) : LOCKED_EDGE);
            rect(batch, x + 1, y + 1, w - 2, h - 2,
                    enabled ? (lit ? STEEL_LIT : STEEL) : LOCKED_FILL);
            rect(batch, x + 1, y + 1, 3, h - 2, enabled ? GOLD : LOCKED_STRIPE);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawOpinionRowBG(MenuElement btn, SpriteBatch batch, int ox, int oy,
                                        boolean active) {
        if (btn == null || batch == null || !batch.isDrawing()) return;
        int x = btn.getPosX() + ox + 3;
        int y = btn.getPosY() + oy + 2;
        int w = btn.getWidth() - 6;
        int h = btn.getHeight() - 4;
        if (w <= 0 || h <= 0) return;
        boolean lit = active || btn.getIsHovered();
        float packed = batch.getPackedColor();
        try {
            rect(batch, x, y, w, h, lit ? GOLD : DARK_BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, lit ? STEEL_LIT : STEEL);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static Color actionTextColor(boolean active, boolean clickable, boolean hovered) {
        if (active) {
            Color configured = CFG.COLOR_TEXT_OPTIONS_NS_ACTIVE;
            return configured != null ? configured : GOLD;
        }
        if (clickable) return hovered ? GOLD : PAPER;
        return LOCKED_TEXT;
    }

    public static void drawResourceTitle(SpriteBatch batch, String text, int x, int y, int w,
                                         int h, Color color, boolean center) {
        if (batch == null || w <= 0 || h <= 0) return;
        if (!batch.isDrawing()) return;
        float packed = batch.getPackedColor();
        try {
            int pad = CFG.PADDING;
            rect(batch, x - pad, y, w + pad * 2, 1, DARK_BRASS);
            batch.setPackedColor(packed);
            if (text == null || text.isEmpty()) return;
            int th = Math.max(1, CFG.TEXT_HEIGHT);
            int tw = Math.max(1, CFG.frontTextWidth(text));
            int safeH = Math.max(1, h - 2);
            float scale = Math.min(0.78f, Math.min(w / (float) tw,
                    Math.max(1f, h - 2f) / th * 0.88f));
            int dy = Math.max(0, (safeH - Math.round(th * scale)) / 2);
            drawFittedLabel(batch, text, x, y + 1 + dy, w, color, center, scale);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawResourceCount(SpriteBatch batch, String text, int x, int y, int w,
                                         int h, Color color, boolean center) {
        if (text == null || text.isEmpty() || w <= 0 || h <= 0 || batch == null) return;
        if (!batch.isDrawing()) return;
        float packed = batch.getPackedColor();
        try {
            int tw = Math.max(1, CFG.frontTextWidth(text));
            int th = Math.max(1, CFG.TEXT_HEIGHT);
            int safeH = Math.max(1, h - 4);
            float scale = Math.min(0.82f, Math.min(w / (float) tw, (safeH * 0.88f) / (float) th));
            int dy = Math.max(0, (safeH - Math.round(th * scale)) / 2 - 1);
            drawFittedLabel(batch, text, x, y + dy, w, color, center, scale);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawBoundedText(SpriteBatch batch, String text, int x, int y, int w,
                                        int h, Color color, boolean center) {
        text = normalizeGlyphs(text);
        if (text == null || text.isEmpty() || w <= 0 || h <= 0 || batch == null) return;
        if (!batch.isDrawing()) return;
        float packed = batch.getPackedColor();
        try {
            int th = Math.max(1, CFG.TEXT_HEIGHT);
            boolean tight = h <= th * 1.15f;
            float vScale = tight
                    ? Math.min(1f, Math.max(1f, h - 2f) * 0.90f / (float) th)
                    : Math.min(1f, h / (float) th);
            float hScale = Math.max(0.65f, w / (float) Math.max(1, CFG.frontTextWidth(text)));
            float scale = Math.min(vScale, hScale);
            int fh = Math.round(th * scale);
            int dy = Math.max(0, (h - fh) / 2 - (tight ? 1 : 0));
            drawFittedLabel(batch, text, x, y + dy, w, color, center, scale);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static int provinceResourcesBoxHeight(int menuHeight, int pad) {
        return Math.min(Math.max(1, menuHeight - pad * 2),
                Math.max(Touch399s6b.dp(46), CFG.TEXT_HEIGHT * 3 + pad * 3));
    }

    private static int cachedResProvId = -1;
    private static final int[] cachedResVals = new int[6];
    private static final String[] cachedResStrs = new String[6];
    // Reuse the boxed map key even for province IDs outside the Integer cache.
    private static Integer cachedResKey;

    public static void drawProvinceResourcesBar(SliderMenu menu, SpriteBatch batch, int ox,
                                               int oy, int provId) {
        if (menu == null || batch == null || !batch.isDrawing()
                || !ProvinceResources279.known(provId)) return;
        ProvinceResources279.update(provId);

        MenuElement btn = null;
        for (int i = menu.getMenuElementsSize() - 1; i >= 0; i--) {
            MenuElement element = menu.getMenuElement(i);
            if (element instanceof ProvinceResources279$ResourceButton) {
                btn = element;
                break;
            }
        }
        if (btn == null) return;

        int x = menu.getPosX() + btn.getPosX() + ox;
        int y = menu.getPosY() + btn.getPosY() + oy;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 8 || h <= 8) return;
        float packed = batch.getPackedColor();
        try {
            rect(batch, x, y, w, h, DARK_BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, STEEL);
            rect(batch, x, y, w, 1, BRASS);

            int pad = Math.max(1, CFG.PADDING);
            int availH = h - 2;
            int titleH = Math.min(Math.max(0, availH / 3),
                    Math.max(CFG.TEXT_HEIGHT + 2, Touch399s6b.dp(16)));
            if (titleH >= 4) {
                if (w - pad * 2 > 0) {
                    batch.setPackedColor(packed);
                    drawBoundedText(batch, "资源／回合", x + pad, y + 1, w - pad * 2,
                            titleH - 2, BRASS, false);
                }
                rect(batch, x + 1, y + 1 + titleH, w - 2, 1, DARK_BRASS);
            }

            int gridY = y + 1 + titleH + (titleH >= 4 ? 2 : 0);
            int gridH = (y + h - 1) - gridY;
            if (gridH < 4 || w <= 8) return;
            int innerPad = Math.max(1, Math.min(4, Math.min(CFG.PADDING / 2, (w - 6) / 6)));
            int cellW = (w - innerPad * 2) / 3;
            int cellH = gridH / 2;
            if (cellW < 4 || cellH < 4) return;
            int iconS = Math.min(cellH - 2, Math.min(cellW / 2, Math.max(4, cellW * 34 / 100)));
            if (cachedResProvId != provId || cachedResKey == null) {
                cachedResKey = Integer.valueOf(provId);
                cachedResProvId = provId;
                java.util.Arrays.fill(cachedResStrs, null);
            }
            int[] yields = null;
            try {
                Object data = ResourceYield.perTurn(CFG.game).get(cachedResKey);
                if (data instanceof int[]) yields = (int[]) data;
            } catch (RuntimeException ignored) {
                // Match Res322.provText's zero fallback for unavailable yields.
            }
            for (int i = 0; i < 6; i++) {
                int row = i / 3;
                int col = i % 3;
                int cx = x + innerPad + col * cellW;
                int cy = gridY + row * cellH;
                if (cellW >= 14 && cellH >= 14) {
                    solidRect(batch, cx, cy, cellW - 1, cellH - 1, RESOURCE_EDGE);
                    solidRect(batch, cx + 1, cy + 1, cellW - 3, cellH - 3, RESOURCE_WELL);
                    solidRect(batch, cx + 1, cy + 1, cellW - 3, 1, PROVINCE_METAL);
                }
                if (iconS >= 4) {
                    batch.setColor(Color.WHITE);
                    ResourceUi.draw(batch, i, cx + 2, cy + (cellH - iconS) / 2, iconS);
                }
                int tx = cx + (iconS >= 4 ? iconS + 4 : 2);
                int tw = (cx + cellW - 2) - tx;
                if (tw >= 4) {
                    int value = yields != null && i < yields.length ? Math.max(0, yields[i]) : 0;
                    String val = cachedResStrs[i];
                    if (val == null || cachedResVals[i] != value) {
                        try {
                            val = CFG.getNumber_SHORT(value);
                            cachedResStrs[i] = val;
                            cachedResVals[i] = value;
                        } catch (RuntimeException ignored) {
                            val = "0";
                        }
                    }
                    boolean nonZero = value > 0 && !"0".equals(val);
                    batch.setPackedColor(packed);
                    drawBoundedText(batch, val, tx, cy + 1, tw, cellH - 2,
                            nonZero ? GOLD : PAPER, false);
                }
            }
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static int alertStripUsableWidth(SliderMenu menu) {
        if (menu == null) return 0;
        int tensionReserve = CFG.SPECTATOR_MODE ? 0
                : Math.max(0, Hoi4Hud.tensionWidth()) + Math.max(8, CFG.PADDING * 3);
        int maxW = CFG.GAME_WIDTH - menu.getPosX() - tensionReserve;
        return Math.max(0, Math.min(menu.getWidth(), maxW));
    }

    public static int clampModalBodyTop(int bodyTop, int headerHeight, int tabHeight,
                                       int bodyHeight, int footerHeight, int pad) {
        if (BattleDesk397p.building) return bodyTop;
        int safePad = Math.max(2, pad);
        int safeTop = Math.max(safePad, AdaptiveUi.bottom + Math.max(4, safePad));
        int minBodyTop = safeTop + Math.max(0, headerHeight) + Math.max(0, tabHeight);
        int footerH = Math.max(0, footerHeight);
        int hardMaxTop = Math.max(0, CFG.GAME_HEIGHT - safePad - footerH - 1);
        int effMinTop = Math.min(minBodyTop, hardMaxTop);
        int maxBodyTop = Math.max(effMinTop,
                CFG.GAME_HEIGHT - safePad - Math.max(0, bodyHeight) - footerH);
        return Math.max(effMinTop, Math.min(bodyTop, maxBodyTop));
    }

    public static int clampModalBodyHeight(int bodyTop, int bodyHeight, int footerHeight, int pad) {
        if (BattleDesk397p.building) return bodyHeight;
        int safePad = Math.max(2, pad);
        int maxH = CFG.GAME_HEIGHT - safePad - bodyTop - Math.max(0, footerHeight);
        if (maxH <= 0) return 0;
        return Math.max(1, Math.min(Math.max(1, bodyHeight), maxH));
    }

    public static int compactBackRowHeight() {
        return Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 2, Touch399s6b.dp(28));
    }

    private static final Color RESOURCE_WELL = new Color(14f / 255f, 20f / 255f, 28f / 255f, 1f);
    private static final Color RESOURCE_EDGE = new Color(52f / 255f, 67f / 255f, 84f / 255f, 1f);
    private static final Color PROVINCE_METAL = new Color(24f / 255f, 32f / 255f, 40f / 255f, 1f);
    private static final Color PROVINCE_RAIL = new Color(184f / 255f, 154f / 255f, 98f / 255f, 1f);
    private static final Color METRIC_WELL = new Color(15f / 255f, 21f / 255f, 29f / 255f, 1f);
    private static final Color METRIC_EDGE = new Color(56f / 255f, 72f / 255f, 90f / 255f, 1f);

    public static void drawTopMetricCell(SpriteBatch oSB, int x, int y, int w, int h) {
        if (oSB == null || !oSB.isDrawing() || w < 3 || h < 3) return;
        float packed = oSB.getPackedColor();
        try {
            solidRect(oSB, x, y, w, h, METRIC_EDGE);
            solidRect(oSB, x + 1, y + 1, w - 2, h - 2, METRIC_WELL);
            solidRect(oSB, x + 1, y + 1, w - 2, 1, WAR_TRIM);
        } finally {
            oSB.setPackedColor(packed);
        }
    }

    public static void drawTopMetricDividers(SpriteBatch oSB, int x, int y, int w, int h,
                                             int split1X, int split2X) {
        if (oSB == null || !oSB.isDrawing() || w < 4 || h < 4) return;
        float packed = oSB.getPackedColor();
        try {
            if (split1X > x && split1X < x + w - 1)
                solidRect(oSB, split1X, y + 2, 1, h - 3, DARK_BRASS);
            if (split2X > x && split2X < x + w - 1)
                solidRect(oSB, split2X, y + 2, 1, h - 3, DARK_BRASS);
        } finally {
            oSB.setPackedColor(packed);
        }
    }

    public static void drawProvinceBarChrome(SliderMenu menu, SpriteBatch batch, int ox,
                                             int oy, int maxWidth) {
        if (menu == null || batch == null || !batch.isDrawing() || maxWidth <= 0) return;
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy;
        int w = maxWidth;
        int h = menu.getHeight();
        if (w <= 0 || h <= 0) return;
        float packed = batch.getPackedColor();
        try {
            solidRect(batch, x, y, w, h, DARK_BRASS);
            solidRect(batch, x + 1, y + 2, w - 2, h - 3, RESOURCE_WELL);
            solidRect(batch, x + 2, y + 3, w - 4, h - 5, PROVINCE_METAL);
            solidRect(batch, x, y, w, Math.min(2, h), PROVINCE_RAIL);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawLegacyHeaderChrome(SliderMenu menu, SpriteBatch batch, int ox,
                                              int oy, int headerHeight) {
        if (menu == null || batch == null || !batch.isDrawing()) return;
        if (headerHeight <= 0) {
            headerHeight = ImageManager.getImage(Images.top_flag_frame).getHeight() + CFG.PADDING * 4;
        }
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy;
        int w = menu.getWidth();
        int h = headerHeight;
        if (w <= 0 || h <= 0) return;
        float packed = batch.getPackedColor();
        try {
            rect(batch, x, y, w, h, DARK_BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, STEEL);
            rect(batch, x, y, w, 1, BRASS);
            rect(batch, x, y + h - 1, w, 1, BRASS);
            rect(batch, x, y, Math.min(3, w), h, GOLD);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawLegacyPanelChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy) {
        if (menu == null || batch == null || !batch.isDrawing()) return;
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy;
        int w = menu.getWidth();
        int h = menu.getHeight() + Math.max(0, CFG.PADDING);
        if (w <= 0 || h <= 0) return;
        float packed = batch.getPackedColor();
        try {
            rect(batch, x, y, w, h, BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, STEEL);
            rect(batch, x, y, w, Math.min(2, h), GOLD);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawLegacyPanelChromeTight(SliderMenu menu, SpriteBatch batch, int ox, int oy) {
        if (menu == null || batch == null || !batch.isDrawing()) return;
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy;
        int w = menu.getWidth();
        int h = menu.getHeight();
        if (w <= 0 || h <= 0) return;
        float packed = batch.getPackedColor();
        try {
            rect(batch, x, y, w, h, BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, STEEL);
            rect(batch, x, y, w, Math.min(2, h), GOLD);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    public static void drawLegacyBannerRectAlpha(SpriteBatch oSB, int x, int y, int w, int h, float alpha) {
        if (oSB == null || !oSB.isDrawing() || w <= 0 || h <= 0) return;
        float a = Math.max(0f, Math.min(1f, alpha));
        if (a <= 0.001f) return;
        float prevPacked = oSB.getPackedColor();
        try {
            Image pix = ImageManager.getImage(Images.pix255_255_255);
            int drawY = y - pix.getHeight();
            Color c = BAR_SLATE;
            oSB.setColor(c.r, c.g, c.b, c.a * a);
            pix.draw(oSB, x, drawY, w, h);
            if (w > 2 && h > 2) {
                c = BAR_HEADER;
                oSB.setColor(c.r, c.g, c.b, c.a * a);
                pix.draw(oSB, x + 1, drawY + 1, Math.max(0, w - 2), Math.min(h / 3, CFG.BUTTON_HEIGHT));
            }
            c = BAR_STEEL;
            oSB.setColor(c.r, c.g, c.b, c.a * a);
            pix.draw(oSB, x, drawY, 1, h);
            pix.draw(oSB, x + w - 1, drawY, 1, h);
            c = BAR_BRASS;
            oSB.setColor(c.r, c.g, c.b, c.a * a);
            pix.draw(oSB, x, drawY + h - 1, w, 1);
            c = BAR_GOLD;
            oSB.setColor(c.r, c.g, c.b, c.a * a);
            pix.draw(oSB, x, drawY, w, Math.min(2, h));
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawCampaignWindowChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy) {
        if (menu == null || oSB == null || !oSB.isDrawing()) return;
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy;
        int w = menu.getWidth();
        int h = menu.getHeight();
        if (w <= 0 || h <= 0) return;
        float prevPacked = oSB.getPackedColor();
        try {
            if (menu.getClass().getName().endsWith("CampaignWindow$Chrome")) {
                rect(oSB, x + 1, y + Math.max(0, h - 2), w - 2, 1, BAR_BRASS);
                return;
            }
            rect(oSB, x + 1, y, w - 2, Math.min(2, h), CAMPAIGN_TRIM);
            int len = Math.min(10, (w - 2) / 2);
            if (len > 0 && h >= 4) {
                rect(oSB, x + 1, y + 1, len, 1, BAR_BRASS);
                rect(oSB, x + w - 1 - len, y + 1, len, 1, BAR_BRASS);
                rect(oSB, x + 1, y + h - 2, len, 1, BAR_BRASS);
                rect(oSB, x + w - 1 - len, y + h - 2, len, 1, BAR_BRASS);
            }
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawFlagBotLeftChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy) {
        if (menu == null || oSB == null || !oSB.isDrawing()) return;
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy;
        int w = menu.getWidth();
        int h = menu.getHeight();
        if (w <= 0 || h <= 0) return;
        float prevPacked = oSB.getPackedColor();
        try {
            rect(oSB, x, y, w, h, BAR_SLATE);
            rect(oSB, x + 1, y + 1, w - 2, Math.min(h / 3, CFG.BUTTON_HEIGHT), BAR_HEADER);
            rect(oSB, x, y, 1, h, BAR_STEEL);
            rect(oSB, x + w - 1, y, 1, h, BAR_STEEL);
            rect(oSB, x, y + h - 1, w, 1, BAR_BRASS);
            rect(oSB, x, y, w, Math.min(2, h), BAR_GOLD);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawFlagBotRightLeftChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy) {
        drawFlagBotLeftChrome(menu, oSB, ox, oy);
    }

    public static void drawActionInfoBarChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy) {
        if (menu == null || oSB == null || !oSB.isDrawing()) return;
        int w = menu.getWidth();
        int h = menu.getHeight();
        if (w <= 0 || h <= 0) return;
        int count = menu.getMenuElementsSize();
        if (count > 0) {
            MenuElement edge = menu.getMenuElement(0);
            w = Math.max(1, Math.min(w, edge.getPosX() + edge.getWidth() + CFG.PADDING + 1));
        }
        int dy = (int) (h * (100f - CFG.fMOVE_MENU_PERCENTAGE) / 100f);
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy + dy;
        float prevPacked = oSB.getPackedColor();
        try {
            rect(oSB, x, y, w, h + 1, BAR_SLATE);
            rect(oSB, x, y, 1, h, BAR_STEEL);
            rect(oSB, x + w - 1, y, 1, h, BAR_STEEL);
            if (dy < h) rect(oSB, x, y - dy + h - 1, w, 1, BAR_BRASS);
            rect(oSB, x, y, w, 2, BAR_GOLD);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawProvinceSubActionBarChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy) {
        if (menu == null || oSB == null || !oSB.isDrawing()) return;
        int w = menu.getWidth();
        int h = menu.getHeight();
        if (w <= 0 || h <= 0) return;
        int count = menu.getMenuElementsSize();
        if (count > 0) {
            MenuElement edge = menu.getMenuElement(count - 1);
            w = Math.max(1, Math.min(w, edge.getPosX() + edge.getWidth() + CFG.PADDING + 1));
        }
        int dy = (int) (h * (100f - CFG.fMOVE_MENU_PERCENTAGE) / 100f);
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + oy + dy;
        float prevPacked = oSB.getPackedColor();
        try {
            rect(oSB, x, y, w, h + 1, BAR_SLATE);
            rect(oSB, x, y, 1, h, BAR_STEEL);
            rect(oSB, x + w - 1, y, 1, h, BAR_STEEL);
            if (dy < h) rect(oSB, x, y - dy + h - 1, w, 1, BAR_BRASS);
            rect(oSB, x, y, w, 2, BAR_GOLD);
        } finally {
            oSB.setPackedColor(prevPacked);
        }
    }

    public static void drawOptionsCardChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy) {
        if (menu == null || batch == null || !batch.isDrawing()) return;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        boolean foundVisible = false;
        int count = menu.getMenuElementsSize();
        for (int i = 0; i < count; i++) {
            MenuElement element = menu.getMenuElement(i);
            if (element == null || !element.getVisible()) continue;
            int elementX = element.getPosX();
            int elementY = element.getPosY();
            minX = Math.min(minX, elementX);
            minY = Math.min(minY, elementY);
            maxX = Math.max(maxX, elementX + element.getWidth());
            maxY = Math.max(maxY, elementY + element.getHeight());
            foundVisible = true;
        }
        if (!foundVisible) return;

        int pad = Math.max(2, CFG.PADDING);
        int x = menu.getPosX() + minX + ox - pad;
        int y = menu.getPosY() + minY + oy - pad;
        int w = (maxX - minX) + pad * 2;
        int h = (maxY - minY) + pad * 2;
        float packed = batch.getPackedColor();
        try {
            rect(batch, x, y, w, h, BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, STEEL);
            rect(batch, x, y, w, Math.min(2, h), GOLD);
        } finally {
            batch.setPackedColor(packed);
        }
    }

    private static boolean isInGameChromeActive() {
        return CFG.menuManager != null && CFG.menuManager.getInGameView();
    }

    public static boolean drawInGameTitleChrome(SliderMenuTitle title, SpriteBatch batch,
                                                 int tx, int posX, int posY, int width, boolean active) {
        if (!isInGameChromeActive() || title == null || batch == null || !batch.isDrawing()) return false;
        int h = title.getHeight();
        if (width <= 0 || h <= 0) return false;
        int x = posX + tx;
        int y = posY - h;
        float saved = batch.getPackedColor();
        try {
            if (drawDeskHeaderPlate(batch, x, y, width, h)) {
                if (active && width > 28) {
                    rect(batch, x + 12, y, width - 24, 1, GOLD);
                }
            } else {
                rect(batch, x, y, width, h, DARK_BRASS);
                rect(batch, x + 1, y + 1, width - 2, h - 2, HEADER_BG);
                rect(batch, x, y + h - 1, width, 1, BRASS);
                rect(batch, x, y, width, Math.min(2, h), active ? GOLD : BRASS);
            }
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawGameButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                           boolean active) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            boolean clickable = btn.getClickable();
            boolean lit = clickable && (active || btn.getIsHovered());
            Color edge;
            Color fill;
            Color accent;
            int accentHeight = 1;
            if (btn instanceof Button_Game_Accept) {
                if (drawHoi4AcceptButton(batch, x, y, w, h, active, clickable)) return true;
                edge = lit ? GOLD : BRASS;
                fill = lit ? ACCEPT_FILL_LIT : ACCEPT_FILL;
                accent = GOLD;
                accentHeight = 2;
            } else if (btn instanceof Button_Game_Decline) {
                if (drawHoi4CloseButton(batch, x, y, w, h, active)) return true;
                edge = COPPER_EDGE;
                fill = lit ? COPPER_HOVER : DECLINE_FILL;
                accent = lit ? LOCKED_TEXT : LOCKED_STRIPE;
            } else {
                if (drawHoi4SteelButton(batch, x, y, w, h, active, clickable && btn.getIsHovered(), clickable)) {
                    return true;
                }
                edge = lit ? BRASS : DARK_BRASS;
                fill = clickable ? (lit ? STEEL_LIT : STEEL) : LOCKED_FILL;
                accent = lit ? GOLD : BRASS;
            }
            rect(batch, x, y, w, h, edge);
            rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
            rect(batch, x, y, w, Math.min(accentHeight, h), accent);
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawFlagActionButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                                 boolean active) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            boolean lit = active || btn.getIsHovered();
            Color fill = btn.getClickable() ? (lit ? STEEL_LIT : STEEL) : LOCKED_FILL;
            rect(batch, x, y, w, h, DARK_BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
            rect(batch, x, y + h - 1, w, 1, LOCKED_EDGE);
            rect(batch, x, y, Math.min(2, w), h, lit ? GOLD : BRASS);
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawBuildRowBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                         boolean active) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            boolean lit = active || btn.getIsHovered();
            rect(batch, x, y, w, h, lit ? BRASS : DARK_BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, HEADER_BG);
            if (btn.getClickable() || active) {
                rect(batch, x, y, Math.min(2, w), h, GOLD);
            }
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawStatisticsRowBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                              boolean active, boolean altRow) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            boolean clickable = btn.getClickable();
            boolean hi = active || btn.getIsHovered();
            Color fill = !clickable ? LOCKED_FILL : hi ? STEEL_LIT : (altRow ? STEEL_ALT : STEEL);
            rect(batch, x, y, w, h, fill);
            rect(batch, x, y + h - 1, w, 1, DARK_BRASS);
            if (hi) {
                rect(batch, x, y, Math.min(2, w), h, GOLD);
            }
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawStatisticsTitleBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                                boolean active) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            boolean lit = active || btn.getIsHovered();
            if (drawDeskCardHeaderPlate(batch, x, y, w, h)) {
                if (lit && w > 12) {
                    rect(batch, x + 6, y, w - 12, 1, GOLD);
                }
            } else {
                rect(batch, x, y, w, h, DARK_BRASS);
                rect(batch, x + 1, y + 1, w - 2, h - 2, HEADER_BG);
                rect(batch, x, y, w, 1, lit ? GOLD : BRASS);
                rect(batch, x, y + h - 1, w, 1, BRASS);
            }
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawBuildCardBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                          boolean active, boolean destroy) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            boolean clickable = btn.getClickable();
            boolean lit = clickable && (active || btn.getIsHovered());
            Color edge;
            Color fill;
            Color accent;
            if (destroy) {
                edge = COPPER_EDGE;
                fill = lit ? COPPER_HOVER : COPPER_FILL;
                accent = COPPER_EDGE;
            } else {
                edge = clickable ? (lit ? BRASS : DARK_BRASS) : LOCKED_EDGE;
                fill = clickable ? (lit ? STEEL_LIT : STEEL) : LOCKED_FILL;
                accent = clickable ? (lit ? GOLD : BRASS) : LOCKED_STRIPE;
            }
            rect(batch, x, y, w, h, edge);
            rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
            rect(batch, x, y, Math.min(3, w), h, accent);
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawInGameDiplomacyRowBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                                   boolean active) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            boolean clickable = btn.getClickable();
            boolean lit = clickable && (active || btn.getIsHovered());
            Color fill = clickable ? (lit ? STEEL_LIT : STEEL) : LOCKED_FILL;
            rect(batch, x, y, w, h, DARK_BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
            rect(batch, x, y, Math.min(2, w), h, clickable ? GOLD : LOCKED_STRIPE);
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawCheckboxButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                               boolean active) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            boolean clickable = btn.getClickable();
            boolean lit = clickable && (active || btn.getIsHovered());
            boolean checked = (btn instanceof Button) && ((Button) btn).getCheckboxState();
            Color fill = clickable ? (lit ? STEEL_LIT : STEEL) : LOCKED_FILL;
            rect(batch, x, y, w, h, lit ? GOLD : DARK_BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
            rect(batch, x, y, w, Math.min(2, h), checked ? GOLD : BRASS);

            int box = Math.min(h - 4, Math.max(8, h / 2));
            int margin = Math.min(6, Math.max(2, (w - box) / 4));
            if (box >= 4 && w > box + margin * 2) {
                int bx = x + w - box - margin;
                int by = y + (h - box) / 2;
                rect(batch, bx, by, box, box, BRASS);
                rect(batch, bx + 1, by + 1, box - 2, box - 2, TAB_IDLE);
                if (checked) {
                    int inset = box >= 10 ? 3 : Math.max(1, box / 4);
                    rect(batch, bx + inset, by + inset, box - inset * 2, box - inset * 2, GOLD);
                }
            }
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawOptionsButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                              boolean active) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            if (drawHoi4SteelButton(batch, x, y, w, h, active, btn.getIsHovered(), btn.getClickable())) return true;
            boolean lit = active || btn.getIsHovered();
            rect(batch, x, y, w, h, DARK_BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, lit ? STEEL_LIT : STEEL);
            rect(batch, x, y, w, 1, lit ? GOLD : BRASS);
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawViewTabBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                        boolean active) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        Image topImg = ImageManager.getImage(Images.top_left2);
        int topOff = topImg != null ? Math.max(0, topImg.getHeight()) : 0;
        if (topOff > 0 && h <= topOff) return true;
        if (topOff > 0) {
            y += topOff;
            h -= topOff;
        }
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            boolean lit = active || btn.getIsHovered();
            rect(batch, x, y, w, h, BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, lit ? STEEL_HOVER : STEEL);
            if (active) rect(batch, x, y, w, Math.min(2, h), GOLD);
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static boolean drawNextTurnButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty,
                                               boolean active) {
        if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;
        int x = btn.getPosX() + tx;
        int y = btn.getPosY() + ty;
        int w = btn.getWidth();
        int h = btn.getHeight();
        if (w <= 0 || h <= 0) return true;
        float saved = batch.getPackedColor();
        try {
            if (drawHoi4AcceptButton(batch, x, y, w, h, active, btn.getClickable())) return true;
            boolean lit = active || btn.getIsHovered();
            rect(batch, x, y, w, h, BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, lit ? NEXT_TURN_FILL_LIT : NEXT_TURN_FILL);
            rect(batch, x, y, w, Math.min(2, h), GOLD);
        } finally {
            batch.setPackedColor(saved);
        }
        return true;
    }

    public static void drawSliderBarChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy) {
        if (menu == null || batch == null || !batch.isDrawing()) return;
        int w = menu.getWidth();
        int h = menu.getHeight();
        if (w <= 0 || h <= 0) return;
        float pct = Math.max(0f, Math.min(100f, CFG.fMOVE_MENU_PERCENTAGE));
        int dy = (int) (h * (100f - pct) / 100f);
        int x = menu.getPosX() + ox;
        int y = menu.getPosY() + dy + oy;
        float saved = batch.getPackedColor();
        try {
            rect(batch, x, y, w, h, BRASS);
            rect(batch, x + 1, y + 1, w - 2, h - 2, STEEL);
            rect(batch, x, y, w, Math.min(2, h), GOLD);
        } finally {
            batch.setPackedColor(saved);
        }
    }

    public static void drawProvinceActionBarChrome(SliderMenu menu, SpriteBatch oSB,
                                                   int iTranslateX, int iTranslateY) {
        if (menu == null || oSB == null || !oSB.isDrawing()) return;
        int w = Math.min(menu.getWidth(), Math.max(0, ProvinceBox389.right(menu) + CFG.PADDING + 1));
        int h = menu.getHeight();
        if (w <= 0 || h <= 0) return;
        float pct = CFG.fMOVE_MENU_PERCENTAGE;
        int slideY = (int) ((float) h * (100f - pct) / 100f);
        int x = menu.getPosX() + iTranslateX;
        int y = menu.getPosY() + iTranslateY + slideY;
        float saved = oSB.getPackedColor();
        try {
            rect(oSB, x, y, w, h, BRASS);
            rect(oSB, x + 1, y + 1, w - 2, h - 2, STEEL);
            rect(oSB, x, y, w, Math.min(2, h), GOLD);
        } finally {
            oSB.setPackedColor(saved);
        }
    }

    private static void drawFittedLabel(SpriteBatch batch, String text, int x, int y, int w,
                                         Color color, boolean center, float scale) {
        String fitted = UiLayout.fit(text, w, scale);
        int fw = Math.round(CFG.frontTextWidth(fitted) * scale);
        int dx = center ? Math.max(0, (w - fw) / 2) : 0;
        UiLayout.label(batch, fitted, x + dx, y, color, scale);
    }

    private static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        if (w > 0 && h > 0) AdaptiveUi$Theme.rect(batch, x, y, w, h, color);
    }
}
