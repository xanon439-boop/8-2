package age.of.civilizations2.jakowski.lukasz;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 普通来源共用日期额度。剧本设值与负值仍由原紧张度账本直接处理。 */
@SuppressWarnings({"rawtypes", "unchecked"})
final class Tension390 {
    private Tension390() {}

    private static final float PER_THREE_DAYS = 3f;
    private static final int WAR = 0, TREATY = 1, CLAIM = 2, FOCUS = 3, ACTIVITY = 4;
    private static final String[] LABELS = {"宣战", "和约领土变更", "宣称", "国策", "其他活动"};

    private static final class Change implements Serializable {
        private static final long serialVersionUID = 1L;
        final int actor, kind;
        float left;

        Change(int actor, int kind, float left) {
            this.actor = actor;
            this.kind = kind;
            this.left = left;
        }
    }

    private static long day() {
        long day = 365L * Game_Calendar.currentYear + Game_Calendar.currentDay;
        for (int i = 1; i < Game_Calendar.currentMonth && i <= 12; i++) day += Game_Calendar.getNumOfDaysInMonth(i);
        return day;
    }

    static boolean positive(TensionBalance$Snapshot ledger, int actor, float amount) {
        if (!(amount > 0f)) return false;
        queue(ledger, actor, ACTIVITY, amount, null);
        return true;
    }

    static void treaty(TensionBalance$Snapshot ledger, int actor, float amount) {
        queue(ledger, actor, TREATY, amount, null);
    }

    static void claim(TensionBalance$Snapshot ledger, int actor, int target, float amount) {
        if (ledger == null) return;
        synchronized (ledger) {
            if (ledger.tensionClaims390 == null || ledger.tensionClaimTurn390 != ledger.turn) {
                ledger.tensionClaims390 = new HashSet<Long>();
                ledger.tensionClaimTurn390 = ledger.turn;
            }
            long pair = ((long) actor << 32) | (target & 0xffffffffL);
            if (ledger.tensionClaims390.add(pair)) queue(ledger, actor, CLAIM, amount, null);
        }
    }

    static void war(TensionBalance$Snapshot ledger, int actor, int target, float amount) {
        String key = null;
        try {
            Game game = CFG.game;
            if (game != null) {
                int id = game.getWarID(actor, target);
                if (id >= 0) {
                    War_GameData war = game.getWar(id);
                    if (war != null) {
                        int a = war.getAggressorsSize() > 0 ? war.getAggressorID(0).getCivID() : actor;
                        int b = war.getDefendersSize() > 0 ? war.getDefenderID(0).getCivID() : target;
                        key = "war:" + war.getWarTurnID() + ":" + Math.min(a, b) + ":" + Math.max(a, b) + ":" + war.WAR_TAG;
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // 旧战事资料仍由原宣战入口和 chargedPairs 核对。
        }
        queue(ledger, actor, WAR, amount, key);
    }

    static boolean positiveFocus(float amount) {
        if (!(amount > 0f)) return false;
        queue(TensionBalance.ledger(), Tension359.scriptActor(), FOCUS, amount, null);
        return true;
    }

    static void focusNode(int actor, FocusTrees$Node node) {
        if (node == null) return;
        float amount = (float) node.tension;
        TensionBalance$Snapshot ledger = TensionBalance.ledger();
        if (ledger == null) return;
        String key = node.id == null || node.id.isEmpty() ? null : "focus:" + actor + ":" + node.id;
        if (amount > 0f) {
            queue(ledger, actor, FOCUS, amount, key);
        } else if (amount < 0f) {
            synchronized (ledger) {
                if (recordSource(ledger, key)) Tension359.add(actor, amount);
            }
        }
    }

    private static boolean recordSource(TensionBalance$Snapshot s, String key) {
        if (key == null) return true;
        if (s.tensionSources390 == null) s.tensionSources390 = new HashSet<String>();
        return s.tensionSources390.add(key);
    }

    private static void queue(TensionBalance$Snapshot s, int actor, int kind, float amount, String key) {
        if (s == null || !(amount > 0f) || Float.isInfinite(amount)) return;
        synchronized (s) {
            if (!recordSource(s, key) || s.value >= 100f) return;
            append(s, actor, kind, amount);
            release(s);
        }
    }

    private static void append(TensionBalance$Snapshot s, int actor, int kind, float amount) {
        if (!(amount > 0f) || Float.isInfinite(amount)) return;
        if (s.tensionPending390 == null) s.tensionPending390 = new ArrayList<Change>();
        s.tensionPending390.add(new Change(actor, kind, Math.min(100f, amount)));
    }

    static void migrateDeferred(TensionBalance$Snapshot s, float wars) {
        synchronized (s) {
            if (wars <= 0f && s.deferredClaims <= 0f) return;
            append(s, 0, WAR, wars);
            append(s, 0, CLAIM, s.deferredClaims);
            s.deferredWars = s.deferredClaims = s.deferredApplied = 0f;
        }
    }

    static void advance(TensionBalance$Snapshot s) {
        synchronized (s) {
            release(s);
        }
    }

    private static void release(TensionBalance$Snapshot s) {
        long today = day();
        if (!s.tensionClock390) {
            s.tensionClock390 = true;
            s.tensionDay390 = today;
            s.tensionRoom390 = PER_THREE_DAYS;
        } else if (today - s.tensionDay390 >= 3L) {
            s.tensionRoom390 = PER_THREE_DAYS;
            s.tensionDay390 = today - (today - s.tensionDay390) % 3L;
        }
        List<Change> pending = s.tensionPending390;
        if (pending == null || pending.isEmpty()) return;
        Tension359.entries(s);
        int done = 0;
        while (done < pending.size() && s.tensionRoom390 > 0f && s.value < 100f) {
            Change change = pending.get(done);
            float wanted = Math.min(Math.min(change.left, s.tensionRoom390), 100f - s.value);
            float applied = TensionBalance.apply(s, wanted);
            s.tensionRoom390 -= wanted;
            change.left -= wanted;
            if (change.left <= 0f) done++;
            if (applied <= 0f) continue;
            Tension359.credit(s, change.actor, applied);
            switch (change.kind) {
                case WAR: s.wars += applied; break;
                case CLAIM: s.claims += applied; break;
                case FOCUS: s.event += applied; break;
                case TREATY: s.activity += applied; break;
                default: s.activity += applied; s.positiveActivity += applied; break;
            }
        }
        if (done > 0) pending.subList(0, done).clear();
    }

    static void resetPending(TensionBalance$Snapshot s) {
        synchronized (s) {
            if (s.tensionPending390 != null) s.tensionPending390.clear();
        }
    }

    static String breakdown(String original) {
        TensionBalance$Snapshot s = TensionBalance.snapshot();
        if (s == null) return original;
        synchronized (s) {
            List<Change> pending = s.tensionPending390;
            if (pending == null || pending.isEmpty()) return original;
            float[] totals = new float[LABELS.length];
            for (Change change : pending) totals[change.kind] += change.left;
            StringBuilder text = new StringBuilder(original);
            text.append("\n普通增长每 3 天最多 ").append((int) PER_THREE_DAYS).append(" 点 · 待计入");
            for (int i = 0; i < totals.length; i++) {
                if (totals[i] <= 0f) continue;
                text.append(" · ").append(LABELS[i]).append(' ').append(Math.round(totals[i] * 10f) / 10f);
            }
            text.append(" · 本期余量 ").append(Math.round(s.tensionRoom390 * 10f) / 10f);
            return text.toString();
        }
    }
}
