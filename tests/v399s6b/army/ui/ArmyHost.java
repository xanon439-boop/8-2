package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

// 离线宿主：同名替身排在游戏 JAR 之前，只替换图形、屏幕尺寸、整屏面板互斥会碰的外部成员。
// Army400、ArmyDesk400、ArmyData400、ArmyLayout400、ArmyView400、Army378Ops、ArmySlots、Unassigned391、Generals、PoliticalPower、
// DipDesk400、LawDesk400、ArmyDesk、Army378、Hoi4Hud 等都是候选 DEX 转出的 JAR 里的真实类；世界对象由 ArmyUiProbe 用真实类搭建。
final class CFG {
    static Game game;
    static Toast toast;
    static Game_Action gameAction;
    static AoCMap map;
    static int GAME_WIDTH = 2400;
    static int GAME_HEIGHT = 1080;
    static int TEXT_HEIGHT = 38;
    static int PADDING = 8;
    static float DENSITY = 2.75f;
    static boolean SPECTATOR_MODE;
    static int PLAYER_TURNID;
    static int renders;

    /** 测宽替身：全角字（汉字、全角标点、›）占一个字高，ASCII（数字、空格、字母）占 0.55 个字高，贴近真实字库。 */
    static int frontTextWidth(String text) {
        float w = 0f;
        for (int i = 0; i < text.length(); i++) w += text.charAt(i) < 128 ? 0.55f * TEXT_HEIGHT : TEXT_HEIGHT;
        return Math.round(w);
    }
    static void setRender_3(boolean on) { if (on) renders++; }
    static void exceptionStack(Throwable error) { error.printStackTrace(System.err); }
}
final class MenuSurface {
    static float tradeScale400() { return 1f; }
}
final class AoCGame {
    static int LEFT;
    static int RIGHT;
    static int TOP;
    static int BOTTOM;
}
final class FieldTouch {
    static final List<String> notes = new ArrayList<>();
    static int civ = 1;
    static void note(String text) { notes.add(text); }
    static void cancel() {}
    static String last() { return notes.isEmpty() ? null : notes.get(notes.size() - 1); }
}
final class FrontRoster {
    static int player = 1;
    static int country() { return player; }
}
/** 命令台的离开流程替身：真实 SlotStrip.leave 会走 ArmyDesk.end；这里只清命令台面板并计数。 */
final class SlotStrip {
    static int leaves;
    static void leave() {
        leaves++;
        ArmyDesk.panel = null;
    }
}
/** 地图手势取消链替身：真实 HudInput399s.cancel 会一路调到各面板的 cancelInteraction，面板打开后清手势要走到它。 */
final class HudInput399s {
    static int cancels;
    static void cancel() {
        cancels++;
        ArmyDesk400.cancelInteraction();
    }
}
/** 贸易面板替身：Army 面板打开前要关它。 */
final class TradeDesk400 {
    static boolean open;
    static int closes;
    static Runnable onClose;
    static void close() {
        open = false;
        closes++;
        if (onClose != null) {
            Runnable r = onClose;
            onClose = null;
            r.run();
        }
    }
    static void cancelInteraction() {}
    static boolean modal() { return open; }
}
final class Draw {
    static final List<int[]> rects = new ArrayList<>();
    static final List<Object[]> texts = new ArrayList<>();
    static void clear() { rects.clear(); texts.clear(); }
}
final class IndustryUi$StockCard {
    static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) { Draw.rects.add(new int[] {x, y, w, h}); }
}
final class UiLayout {
    static void text(SpriteBatch b, String s, int x, int y, int w, int h, Color c, boolean center) {
        Draw.texts.add(new Object[] {s, x, y, w, h});
    }
}
