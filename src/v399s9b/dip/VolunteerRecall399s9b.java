package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

/** 总览和窄屏外交共用一次性确认。菜单生成时锁定操作者，不影响系统自动回国。 */
final class VolunteerRecall399s9b implements Runnable, OrderMenu.Pick {
    private final Game game = CFG.game;
    private final int turn = Game_Calendar.TURN_ID;
    private final int me, host, count;
    private final boolean overview;
    private boolean opened, finished;

    VolunteerRecall399s9b(int me, int[] posting) {
        this.me = me;
        host = posting[0];
        count = posting[1];
        overview = true;
    }

    VolunteerRecall399s9b(int me, int host) {
        this.me = me;
        this.host = host;
        count = Vol340.at(me, host);
        overview = false;
    }

    private boolean current() {
        return CFG.game == game && turn == Game_Calendar.TURN_ID && FrontRoster.country() == me
                && (overview || CFG.getActiveCivInfo() == host)
                && host > 0 && host < game.getCivsSize() && count > 0 && Vol340.at(me, host) == count;
    }

    public void run() {
        if (opened) return;
        opened = true;
        if (!current()) {
            FieldTouch.note("驻外情况已变化，请重新选择");
            return;
        }
        OrderMenu.show("从 " + Dept314.name(host) + " 召回 " + count + " 个师？",
                Arrays.asList("取消", "确认召回 · " + Vol340.TRANSIT + " 回合后返回"), this, () -> choose(0));
    }

    public void choose(int row) {
        if (!opened || finished) return;
        finished = true;
        if (!current()) {
            FieldTouch.note("驻外情况已变化，请重新选择");
            return;
        }
        if (row == 1) {
            int sent = Vol340.recall(me, host);
            FieldTouch.note("已召回 " + sent + " 个师，" + Vol340.TRANSIT + " 回合后返回");
        }
        if (overview) Vol340.diplomacy(me);
        else Dip345.refresh();
    }
}
