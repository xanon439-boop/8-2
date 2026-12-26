package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Selected land province and its state, anchored above the legacy bottom strip. */
public final class Hoi4StateCard539 {
    private static final Color SAVED_COLOR = new Color();
    private static final Color BODY = new Color(0.08f, 0.10f, 0.13f, 0.92f);
    private static final Color BRASS = new Color(0.58f, 0.50f, 0.32f, 0.90f);
    private static final Color BAND = new Color(0.12f, 0.15f, 0.20f, 0.95f);
    private static final Color STEEL = new Color(0.23f, 0.29f, 0.35f, 1f);
    private static final Color GOLD = new Color(0.96f, 0.84f, 0.55f, 1f);
    private static final Color IVORY = new Color(0.92f, 0.91f, 0.84f, 1f);
    private static final Color DIM = new Color(0.52f, 0.56f, 0.60f, 1f);
    private static final int NONE = -1, CLOSE = 4;
    private static final String[] LABEL = {"+民工", "+军工", "+船坞", "基建"};
    private static final int[] summary = new int[12];
    private static final int[] cachedSummary = new int[12];
    private static final StringBuilder buf = new StringBuilder(96);
    private static String stateTitle, control, industry, provinceTitle, defenses, feedback;
    private static long feedbackUntil;
    private static int cachedProv = -1, cachedState = -1, cachedCiv = -1, dismissed = -1;
    private static int cachedSupply, cachedFrontage, cachedFort, cachedBunker, cachedPort;
    private static String cachedStateName, cachedProvName;
    private static int left, top, width, height, pad, row, header, buttonY, buttonH;
    private static boolean compact, canBuild, captured;
    private static int pressed = NONE;

    private Hoi4StateCard539() {}

    public static void resetSession() {
        hide();
        captured = false;
        cachedProv = cachedState = cachedCiv = dismissed = -1;
        cachedStateName = cachedProvName = null;
        stateTitle = control = industry = provinceTitle = defenses = null;
        buf.setLength(0);
    }

    // Leave capture intact until UP, even if selection disappears during the gesture.
    private static void hide() {
        left = top = width = height = buttonY = buttonH = 0;
        compact = canBuild = false;
        pressed = NONE;
        feedback = null;
        feedbackUntil = 0;
    }

    public static boolean isVisible() {
        return height > 0;
    }

    public static boolean contains(int x, int y) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private static int viewerId() {
        try {
            return CFG.game.getPlayer(0) == null ? 0 : CFG.game.getPlayer(0).getCivID();
        } catch (IndexOutOfBoundsException noPlayer) {
            return 0;
        }
    }

    private static int combatWidth(Province p) {
        try {
            int terrain = p.getTerrainTypeID();
            String terrainTag = (CFG.terrainTypesManager != null && terrain >= 0
                    && terrain < CFG.terrainTypesManager.getTerrainsSize())
                    ? CFG.terrainTypesManager.getName(terrain) : "";
            int value = (int) Math.round(Hoi4CombatMath400.terrainBaseWidth(terrainTag));
            if (value > 0) return value;
        } catch (Throwable unknownTerrain) {
            // A custom map can contain terrain IDs absent from the combat table.
        }
        return 80;
    }

    private static boolean sameName(String a, String b) {
        return a == b || (a != null && a.equals(b));
    }

    private static void updateText(Province p, int id, int sid, int civ) {
        int supplyPct = Logistics399s36.supplyPercent(id, civ);
        int frontage = combatWidth(p), fort = p.getLevelOfFort();
        int bunker = p.getLevelOfBunker(), port = p.getLevelOfPort();
        String stateName = Hoi4State539.stateName(sid), provName = p.getName();
        if (cachedProv != id || cachedState != sid || cachedCiv != civ) {
            pressed = NONE;
            feedback = null;
        } else if (cachedSupply == supplyPct && cachedFrontage == frontage
                && cachedFort == fort && cachedBunker == bunker && cachedPort == port
                && sameName(cachedStateName, stateName) && sameName(cachedProvName, provName)
                && java.util.Arrays.equals(cachedSummary, summary)) {
            return;
        }

        buf.setLength(0);
        stateTitle = buf.append(stateName).append(" · ")
                .append(summary[0]).append("地块").toString();
        buf.setLength(0);
        buf.append("控制 ").append(summary[2]).append("% · 槽位 ")
                .append(summary[4]).append('/').append(summary[3]);
        if (summary[11] > 0) buf.append(" (在建 ").append(summary[11]).append(')');
        control = buf.toString();
        buf.setLength(0);
        int infra = summary[8], pop = summary[9];
        buf.append("民 ").append(summary[5]).append("  军 ").append(summary[6])
                .append("  坞 ").append(summary[7]).append("  基建 ").append(infra / 10);
        if (infra % 10 != 0) buf.append('.').append(infra % 10);
        buf.append("  人 ");
        if (pop >= 1000) buf.append(pop / 1000).append('.').append(pop / 100 % 10).append('M');
        else buf.append(pop).append('K');
        industry = buf.toString();
        buf.setLength(0);
        provinceTitle = buf.append(provName).append(" · 战宽 ").append(frontage).toString();
        buf.setLength(0);
        buf.append("要塞 ").append(fort).append("  海防 ").append(bunker)
                .append("  港 ").append(port).append("  补给 ");
        if (supplyPct < 0) buf.append('—');
        else buf.append(supplyPct).append('%');
        defenses = buf.toString();
        cachedProv = id;
        cachedState = sid;
        cachedCiv = civ;
        cachedSupply = supplyPct;
        cachedFrontage = frontage;
        cachedFort = fort;
        cachedBunker = bunker;
        cachedPort = port;
        cachedStateName = stateName;
        cachedProvName = provName;
        System.arraycopy(summary, 0, cachedSummary, 0, summary.length);
    }

    private static boolean layout() {
        int bottomReserve = Math.max((int) (CFG.GAME_HEIGHT * 0.20f),
                CFG.BUTTON_HEIGHT * 2 + CFG.PADDING * 3);
        int bottom = CFG.GAME_HEIGHT - bottomReserve;
        int topLimit = HudRoot399s43.topHudSafeBottom() + Math.max(8, CFG.PADDING * 2);
        int available = bottom - topLimit;
        pad = Math.max(4, CFG.PADDING);
        left = pad;
        width = Math.min(Math.max(260, (int) (CFG.GAME_WIDTH * 0.25f)), 390);
        width = Math.min(width, (int) (CFG.GAME_WIDTH * 0.34f) - left);
        row = Math.max(18, CFG.TEXT_HEIGHT + 3);
        header = Math.max(row + pad, CFG.BUTTON_HEIGHT / 2);
        buttonH = Math.max(header, CFG.BUTTON_HEIGHT * 2 / 3);
        if (available < header + row + pad + 1 || width < header + pad * 6) return false;
        canBuild = !CFG.SPECTATOR_MODE && summary[2] > 0;
        int fullCardH = header + row * 4 + pad * 3 + 1 + (canBuild ? buttonH + pad : 0);
        compact = available < fullCardH;
        if (compact) canBuild = false;
        if (pressed != CLOSE && !enabled(pressed)) pressed = NONE;
        if (feedback != null && System.currentTimeMillis() >= feedbackUntil) feedback = null;
        height = compact ? header + row + pad + 1 : fullCardH;
        if (!compact && feedback != null && available >= height + row) height += row;
        top = bottom - height;
        buttonY = bottom - row * 2 - pad * 2 - 1 - buttonH;
        return true;
    }

    public static void draw(SpriteBatch oSB) {
        int id = CFG.game == null ? -1 : CFG.game.getActiveProvinceID();
        if (id != dismissed) dismissed = -1;
        if (id < 0 || id == dismissed) {
            hide();
            return;
        }
        Province p;
        try {
            p = CFG.game.getProvince(id);
        } catch (IndexOutOfBoundsException invalidSelection) {
            hide();
            return;
        }
        if (p == null || p.getSeaProvince() || p.getWasteland() >= 0
                || !Hoi4State539.ensureBuilt(CFG.game)) {
            hide();
            return;
        }
        int sid = Hoi4State539.stateOf(id), civ = viewerId();
        if (sid < 0 || !Hoi4State539.readStateSummary(sid, civ, summary)) {
            hide();
            return;
        }
        updateText(p, id, sid, civ);
        if (!layout()) {
            hide();
            return;
        }
        SAVED_COLOR.set(oSB.getColor());
        float savedScaleX = CFG.fontMain.getData().scaleX;
        float savedScaleY = CFG.fontMain.getData().scaleY;
        try {
            paint(oSB);
        } finally {
            oSB.setColor(SAVED_COLOR);
            CFG.fontMain.getData().setScale(savedScaleX, savedScaleY);
        }
    }

    private static void rect(SpriteBatch sb, int x, int y, int w, int h, Color color) {
        sb.setColor(color);
        ImageManager.getImage(Images.pix255_255_255).draw(sb, x, y, w, h);
    }

    // Estimate in ems without allocating a GlyphLayout, including for long localized names.
    private static void text(SpriteBatch sb, String value, int x, int y, int w, int h,
                             Color color, boolean center) {
        float em = 0f;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            em += c == ' ' ? 0.35f : c < 128 ? 0.68f : 1f;
        }
        int font = Math.max(1, CFG.TEXT_HEIGHT);
        float scale = Math.min(1f, Math.min((h - 2f) / font, w / (Math.max(1f, em) * font)));
        if (center) x += Math.max(0, (w - (int) (em * font * scale)) / 2);
        CFG.fontMain.getData().setScale(scale);
        sb.setColor(Color.WHITE);
        CFG.drawText(sb, value, x, y + (h - (int) (font * scale)) / 2, color);
    }

    private static int buttonLeft(int kind) {
        return left + pad + kind * (width - pad) / 4;
    }

    private static boolean enabled(int kind) {
        return canBuild && kind >= 0 && kind < 4
                && (kind != Hoi4State539.BUILD_DOCK || summary[10] != 0);
    }

    private static void paint(SpriteBatch sb) {
        int x = left + pad, w = width - 2 * pad, right = left + width, bottom = top + height;
        rect(sb, left, top, width, height, BODY);
        rect(sb, left + 1, top + 1, width - 2, header - 1, BAND);
        rect(sb, left, top, width, 1, BRASS);
        rect(sb, left, bottom - 1, width, 1, BRASS);
        rect(sb, left, top, 1, height, BRASS);
        rect(sb, right - 1, top, 1, height, BRASS);
        text(sb, stateTitle, x, top, w - header, header, GOLD, false);
        rect(sb, right - header, top + 3, header - 3, header - 6, pressed == CLOSE ? BRASS : STEEL);
        text(sb, "×", right - header, top + 3, header - 3, header - 6, IVORY, true);
        int divider = bottom - row * (compact ? 1 : 2) - pad - 1;
        rect(sb, x, divider, w, 1, BRASS);
        text(sb, provinceTitle, x, divider + 1, w, row, GOLD, false);
        if (compact) return;
        text(sb, defenses, x, divider + 1 + row, w, row, IVORY, false);
        int y = top + header + pad;
        text(sb, control, x, y, w, row, IVORY, false);
        text(sb, industry, x, y + row, w, row, IVORY, false);
        int strip = y + 2 * row;
        if (feedback != null && strip + row <= (canBuild ? buttonY : divider - pad)) {
            rect(sb, x, strip, w, row, BAND);
            text(sb, feedback, x + pad, strip, w - 2 * pad, row, GOLD, false);
        }
        if (canBuild) {
            for (int i = 0; i < 4; i++) {
                int bx = buttonLeft(i), bw = buttonLeft(i + 1) - pad - bx;
                boolean active = enabled(i);
                rect(sb, bx, buttonY, bw, buttonH, !active ? BAND : pressed == i ? BRASS : STEEL);
                rect(sb, bx, buttonY, bw, 1, active ? DIM : STEEL);
                text(sb, LABEL[i], bx + 1, buttonY, bw - 2, buttonH, active ? IVORY : DIM, true);
            }
        }
    }

    private static int hit(int x, int y) {
        if (!contains(x, y)) return NONE;
        if (x >= left + width - header && y < top + header) return CLOSE;
        if (canBuild && y >= buttonY && y < buttonY + buttonH) {
            for (int i = 0; i < 4; i++) {
                if (enabled(i) && x >= buttonLeft(i) && x < buttonLeft(i + 1) - pad) return i;
            }
        }
        return NONE;
    }

    public static boolean onTouchDown(int x, int y) {
        if (captured) return true;
        captured = contains(x, y);
        pressed = hit(x, y);
        return captured;
    }

    public static boolean onTouchUp(int x, int y) {
        if (!captured) return false;
        captured = false;
        int action = pressed;
        pressed = NONE;
        if (action == NONE || action != hit(x, y) || CFG.game == null
                || CFG.game.getActiveProvinceID() != cachedProv) return true;
        if (action == CLOSE) {
            dismissed = cachedProv;
            hide();
        } else if (!CFG.SPECTATOR_MODE && viewerId() == cachedCiv
                && Hoi4State539.ensureBuilt(CFG.game) && Hoi4State539.stateOf(cachedProv) == cachedState
                && Hoi4State539.readStateSummary(cachedState, cachedCiv, summary)
                && summary[2] > 0 && enabled(action)) {
            feedback = Hoi4State539.requestBuild(cachedState, cachedCiv, action);
            feedbackUntil = System.currentTimeMillis() + 2500L;
            Hoi4Sound515.tryPlay(CFG.soundsManager, SoundsManager.SOUND_CLICK2, 0.55f);
        }
        return true;
    }
}
