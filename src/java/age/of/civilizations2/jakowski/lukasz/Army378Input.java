package age.of.civilizations2.jakowski.lukasz;

/** 集团军命令栏与详情面板共同持有一次手势；由按下的那一层消费到松手。 */
final class Army378Input {
    private Army378Input() {}

    private static int pointers, button, key, startX, startY;
    private static boolean detail, cancelled;
    private static Object game, state, panel;
    private static String label;
    private static int turn, mode, country;
    private static long slot;

    private static int bit(int ptr) {
        return ptr >= 0 && ptr < 32 ? 1 << ptr : 0;
    }

    private static int slop() {
        return Math.max(3, Math.max(CFG.PADDING * 2, CFG.TEXT_HEIGHT / 2));
    }

    static boolean down(int x, int y, int ptr) {
        if (pointers != 0) {
            if (ptr != 0 || (pointers & 1) == 0) {
                pointers |= bit(ptr);
                cancel();
                return true;
            }
            // 系统中断可能丢失 up；新主指开始新手势。
            release();
        }
        if (ptr != 0 || !Army378.inputReady()) return Command376.down(x, y, ptr);
        detail = Army378.detailTouchAt(x, y) && Army378Detail.down(x, y);
        button = detail ? -1 : Army378.hit(x, y);
        if (!detail && button < 0) return Command376.down(x, y, ptr);

        pointers = 1;
        cancelled = false;
        startX = x;
        startY = y;
        key = detail ? -1 : Army378.actionKey(button);
        label = detail ? null : Army378.paintedLabel(button);
        if (!detail && (label == null || !label.equals(Army378.actionLabel(button)))) cancelled = true;
        Army378.pressed = button;
        game = CFG.game;
        state = ArmyDesk.s;
        panel = ArmyDesk.panel;
        country = ArmyDesk.c;
        slot = ArmyDesk.slot;
        mode = ArmyDesk.mode;
        turn = Game_Calendar.TURN_ID;
        return true;
    }

    static boolean move(int x, int y, int ptr) {
        if (pointers == 0) return Command376.move(x, y, ptr);
        if (ptr != 0 || !current()) cancel();
        if (!cancelled) {
            if (detail) Army378Detail.move(x, y);
            else if (Math.abs(x - startX) > slop() || Math.abs(y - startY) > slop()) cancel();
        }
        return true;
    }

    static boolean pinch() {
        if (pointers == 0) return Command376.pinch();
        cancel();
        return true;
    }

    static boolean up(int x, int y, int ptr) {
        if (pointers == 0) return Command376.up(x, y, ptr);
        boolean submit = ptr == 0 && pointers == 1 && !cancelled && current();
        int was = button;
        boolean inDetail = detail;
        pointers &= ~bit(ptr);
        if (ptr != 0) cancel();
        if (pointers == 0) release();
        if (submit) {
            try {
                if (inDetail) {
                    if (Army378.detailTouchAt(x, y)) Army378Detail.up(x, y);
                } else if (Math.abs(x - startX) <= slop() && Math.abs(y - startY) <= slop()
                        && Army378.hit(x, y) == was && Army378.actionKey(was) == key
                        && label != null && label.equals(Army378.actionLabel(was))) {
                    Army378.tap(was);
                }
            } catch (RuntimeException ex) {
                FieldTouch.note("集团军状态已变化，请重新选择");
            }
        }
        return true;
    }

    private static boolean current() {
        return game == CFG.game && state == ArmyDesk.s && panel == ArmyDesk.panel
                && turn == Game_Calendar.TURN_ID && country == ArmyDesk.c && slot == ArmyDesk.slot
                && mode == ArmyDesk.mode && Army378.inputReady() && (!detail || Army378.detailVisible());
    }

    private static void cancel() {
        cancelled = true;
        Army378.pressed = -1;
    }

    private static void release() {
        pointers = 0;
        Army378.pressed = -1;
        game = state = panel = null;
    }
}
