package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** One read-only display estimate per ongoing battle. The original percentage
 * still belongs to the simulation, order receipts and completed reports. */
final class BubbleBalance399s29 {
    private static final Map<DivisionMap$CombatBubble, BubbleBalance399s29> saved =
            Collections.synchronizedMap(new WeakHashMap<DivisionMap$CombatBubble, BubbleBalance399s29>());

    // Only scalar totals survive capture. Neither a saved army nor the bubble
    // itself is reachable from the value in the weak map.
    private final Side defense;
    private final int score;

    private static boolean live(DivisionMap$CombatBubble b) {
        return b.days397k > 0 && b.ongoing397k != null && !b.ongoing397k.isEmpty();
    }

    static double attacker(DivisionMap$CombatBubble b) {
        if (!live(b)) return b.attackerPct;
        BubbleBalance399s29 entry = saved.get(b);
        return entry == null ? Math.round(b.attackerPct) : entry.score;
    }

    static boolean withdrawing(DivisionMap$CombatBubble b) {
        if (b == null || !live(b)) return false;
        BubbleBalance399s29 entry = saved.get(b);
        return entry != null && entry.defense.pending && entry.defense.width == 0;
    }

    static void capture(DivisionMap$CombatBubble b) {
        Daily398t$Battle battle = (Daily398t$Battle) Daily398t.current.get();
        if (battle != null && battle.cell == b.province) {
            record(b, battle.allA, battle.allD);
        }
    }

    static void record(DivisionMap$CombatBubble b, List<DivisionCombat$Force> attack,
                       List<DivisionCombat$Force> defense) {
        saved.remove(b);
        if (!live(b) || attack == null || defense == null) return;
        try {
            update(b, attack, new Side(defense, b.province, null));
        } catch (RuntimeException unavailable) {
            // Malformed legacy templates or missing map data must never
            // interrupt settlement or restore. Keep the native fallback.
        }
    }

    // The original ongoing list can still contain a cancelled ally's job.
    // Rebuild only surviving attacks from existing lists, without ensureLists.
    static void refresh(DivisionMap$CombatBubble b) {
        BubbleBalance399s29 previous = saved.remove(b);
        if (previous == null || !live(b) || CFG.game == null) return;
        try {
            update(b, surviving(b), previous.defense);
        } catch (RuntimeException unavailable) {
            // As on load, leave the old percentage available.
        }
    }

    private static List<DivisionCombat$Force> surviving(DivisionMap$CombatBubble b) {
        List<DivisionCombat$Force> attack = new ArrayList<>();
        for (Object item : b.ongoing397k) {
            DivisionCombat$Job job = (DivisionCombat$Job) item;
            DivisionModel$Order order = job.order;
            DivisionModel$State state = CFG.game.getCiv(job.c).civGameData.divisionState;
            if (state == null || state.orders == null || !state.orders.contains(order)
                    || order.battleDays397k <= 0 || state.divisions == null || order.divisions == null) continue;
            HashSet<Long> ids = new HashSet<Long>(order.divisions);
            for (Object entry : state.divisions) {
                DivisionModel$Division d = (DivisionModel$Division) entry;
                if (d != null && d.moving && d.province == order.from && ids.contains(d.id)) {
                    attack.add(new DivisionCombat$Force(job.c, d));
                }
            }
        }
        return attack;
    }

    private static void update(DivisionMap$CombatBubble b, List<DivisionCombat$Force> attack, Side d) {
        // CombatWidth.directions queries yellow() and cap(). Both must operate
        // on the same detached, eligible attackers as the pressure estimate.
        List<DivisionCombat$Force> views = new ArrayList<>(attack.size());
        Side a = new Side(attack, b.province, views);
        if (a.width <= 0) return;
        if (d.width <= 0) {
            // A pending withdrawal can keep the order alive for another
            // turn. An empty or incomplete roster alone proves nothing.
            if (d.pending && !d.incomplete && !a.incomplete) {
                saved.put(b, new BubbleBalance399s29(d, b.attackerPct));
            }
            return;
        }
        int width = CombatWidth.battleWidth(views, b.province);
        saved.put(b, new BubbleBalance399s29(a, d, width, b.days397k));
    }

    private BubbleBalance399s29(Side d, double original) {
        defense = d;
        score = (int) Math.round(original);
    }

    private BubbleBalance399s29(Side a, Side d, int width, int days) {
        defense = d;
        double left = a.weight(d, width, true);
        double right = d.weight(a, width, false);
        // A long fight is evidence of a stall only while the defender still
        // has both personnel and organization. Use the same observable inputs
        // on load, even though old saves have no daily casualty history.
        double elapsed = Math.max(0, days - 3);
        double holding = Math.max(0.0, (d.org / d.capacity - .35) / .65) * d.width / d.nominal;
        double stall = elapsed / (elapsed + 12.0) * holding;
        double share = Rules397k.share(left, right * (1.0 + .8 * stall));
        // Even overwhelming numerical superiority loses credibility if a
        // fresh enemy still holds. Release the discount as the line wears down.
        share = Math.max(2.0, Math.min(98.0, share));
        share -= .75 * stall * Math.max(0.0, share - 50.0);
        // Round once before perspective() takes the complement.
        score = (int) Math.round(share);
    }

    private static final class Side {
        boolean pending, incomplete;
        double width, nominal, org, capacity;
        double soft, hard, block, hardness, armor, piercing;

        Side(List<DivisionCombat$Force> forces, int cell, List<DivisionCombat$Force> attackers) {
            boolean attack = attackers != null;
            ArmyStats399s26 stats = new ArmyStats399s26();
            IdentityHashMap<DivisionModel$Division, Boolean> seen = new IdentityHashMap<>();
            for (DivisionCombat$Force force : forces) {
                if (force == null || force.d == null) {
                    incomplete = true;
                    continue;
                }
                DivisionModel$Division d = force.d;
                if (d.men <= 0 || (!attack && d.province != cell) || seen.put(d, Boolean.TRUE) != null) continue;
                if (d.template == null || d.template.line == null || d.template.support == null
                        || Double.isNaN(d.stability) || Double.isInfinite(d.stability)) {
                    incomplete = true;
                    continue;
                }
                // Retreating troops often have zero organization. Check this
                // before skipping the exhausted, and never clear their orders.
                if (Land397l.pending(d)) {
                    if (!attack) pending = true;
                    continue;
                }
                if (!(d.stability > 0)) continue;
                // Equipment and engineer lookups may reconcile old inventories.
                DivisionModel$Division view = BattleViewer399s27.copy(d);
                double w = CombatWidth.unit(view);
                double cap = Organization399s28.capacity(view);
                if (!(w > 0 && cap > 0)) {
                    incomplete = true;
                    continue;
                }
                if (attack) attackers.add(new DivisionCombat$Force(force.c, view));
                double remaining = Math.min(cap, d.stability);
                width += w;
                nominal += CombatWidth.template(view.template);
                org += w * remaining;
                capacity += w * cap;
                stats.read(view);
                double readiness = .4 + .6 * remaining / cap;
                double factor = readiness * (attack ? RiverCombat397j.attackMultiplier(view, cell)
                        : 1.0 + Math.min(35.0, Math.max(0.0, d.entrenchment)) / 100.0);
                factor *= ArmyTraining.power(view, 1.0) * FuelLogistics.landPower(view, attack, 1.0)
                        * DivisionBalance.terrain(view, cell, attack);
                soft += factor * stats.soft;
                hard += factor * stats.hard;
                block += factor * (attack ? stats.breakthrough : stats.defense);
                hardness += w * stats.hardness;
                armor += w * stats.armor;
                piercing += w * stats.piercing;
            }
        }

        // Estimate the next exchange over the available width. Extra divisions
        // sustain the line with diminishing returns but cannot all fire at once.
        double weight(Side enemy, int limit, boolean attack) {
            double line = LandExchange399s26.widthFactor(width, limit, attack);
            double fraction = enemy.hardness / enemy.width;
            double shots = line * (soft * (1.0 - fraction) + hard * fraction);
            double cover = enemy.block * LandExchange399s26.widthFactor(enemy.width, limit, !attack);
            double damage = LandExchange399s26.protection(enemy.armor / enemy.width, piercing / width);
            double orgFactor = LandExchange399s26.orgMultiplier(armor / width, enemy.piercing / enemy.width);
            double hits = LandExchange399s26.hits(shots, cover) * damage * orgFactor;
            return org * Math.sqrt(.1 * line + hits);
        }
    }
}
