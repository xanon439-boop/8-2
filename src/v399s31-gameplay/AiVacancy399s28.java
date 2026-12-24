package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Send one division through each open land route before assembling the main attacks. */
final class AiVacancy399s28 {
    private static final double EPS = 1.0e-7;
    private static final int SEARCH_LIMIT = 64;
    private static final int LOOKAHEAD_DEGREE = 24;

    private AiVacancy399s28() {}

    private static final class Scout implements Comparable<Scout> {
        final DivisionModel$Division unit;
        final double fuel;
        final boolean assault;
        double power = Double.NaN;
        double margin = Double.NaN;

        Scout(DivisionModel$Division d, double fuel, boolean opposed) {
            unit = d;
            this.fuel = fuel;
            // Rank only. A unit short of equipment or organization for a
            // defended attack can still take an empty province.
            assault = opposed && d.stability + EPS >= .4 * d.cap() && ArmyStock399s20.ready(d);
        }

        private double strength() {
            if (Double.isNaN(power)) power = unit.power(true);
            return power;
        }

        private double margin() {
            if (Double.isNaN(margin))
                margin = unit.stability - Organization399s28.capacity(unit) / 5.0;
            return margin;
        }

        public int compareTo(Scout other) {
            if (assault != other.assault) return assault ? 1 : -1;
            int cost = Double.compare(fuel, other.fuel);
            if (cost != 0) return cost;
            int dugIn = Double.compare(unit.entrenchment, other.unit.entrenchment);
            return dugIn != 0 ? dugIn : Double.compare(strength(), other.strength());
        }
    }

    private static final class Post {
        final int from;
        final List<DivisionModel$Division> free = new ArrayList<DivisionModel$Division>();
        final List<Scout> scouts = new ArrayList<Scout>();
        final List<Target> reserved = new ArrayList<Target>();
        Target visit, via;
        int stationed, next, pending;

        Post(int from) { this.from = from; }

        // Fuel can only decrease. A division skipped here cannot become
        // affordable again during this pass.
        Scout peek(double budget) {
            while (next < scouts.size()) {
                Scout s = scouts.get(next);
                if (s.fuel <= budget + EPS) return s;
                next++;
            }
            return null;
        }

        int surplus() { return scouts.size() - next - pending - reserved.size(); }

        Scout unreserved() { return scouts.get(reserved.size()); }

        // Called only after the guards and main attack reserve have been
        // removed. Keep the original priority of assault troops, fuel and
        // entrenchment. Among otherwise equivalent scouts, prefer the one
        // with more organization to spend before it must stop and rest.
        int lead() {
            int best = next;
            Scout first = scouts.get(next);
            if (first.assault) return best;
            for (int i = next + 1; i < scouts.size(); i++) {
                Scout other = scouts.get(i);
                if (other.assault || other.fuel != first.fuel
                        || other.unit.entrenchment != first.unit.entrenchment) break;
                if (other.margin() > scouts.get(best).margin()) best = i;
            }
            return best;
        }
    }

    // One snapshot for the vacancy pass. Look ahead only through empty
    // hostile land, never through this turn's targets or an existing order.
    private static final class Survey {
        final AiCommit399s28.Opposition opposition;
        final DivisionRuntime$World world;
        final Set<Integer> booked;
        final Map<Integer, Boolean> vacancies = new HashMap<Integer, Boolean>();
        final Map<Integer, Target> targets = new LinkedHashMap<Integer, Target>();
        final Map<Integer, List<Integer>> onward = new HashMap<Integer, List<Integer>>();

        Survey(int civ, Set<Integer> booked) {
            opposition = new AiCommit399s28.Opposition(civ);
            world = new DivisionRuntime$World(civ);
            this.booked = booked;
        }

        boolean vacant(int to) {
            Boolean empty = vacancies.get(to);
            if (empty == null) {
                empty = opposition.vacant(to);
                vacancies.put(to, empty);
            }
            return empty;
        }

        boolean open(int from, int to) {
            return !booked.contains(to) && BattlePlans.openLandEdge399q(opposition.civ, from, to)
                    && world.moveAllowed(from, to);
        }

        boolean important(int cell, Province p) {
            return p.getIsCapital() || p.getLevelOfPort() > 0 || p.getLevelOfFort() > 0
                    || cell == CFG.game.getCiv(opposition.civ).getCapitalProvinceID();
        }

        List<Integer> exits(int cell) {
            List<Integer> exits = onward.get(cell);
            if (exits != null) return exits;
            exits = new ArrayList<Integer>();
            onward.put(cell, exits);
            Province p = FrontlineRules.province(cell);
            // A lone arrival would have to hold a strongpoint or a flank
            // facing a defender. Never infer safety from a partial scan.
            int size = p.getNeighboringProvincesSize();
            if (size > LOOKAHEAD_DEGREE || important(cell, p)) return exits;
            for (int i = 0; i < size; i++) {
                int to = p.getNeighboringProvinces(i);
                if (to == cell || !BattlePlans.enemy(opposition.civ, to, -1)) continue;
                if (!vacant(to)) {
                    exits.clear();
                    break;
                }
                if (!targets.containsKey(to) && open(cell, to) && !exits.contains(to))
                    exits.add(to);
            }
            return exits;
        }
    }

    private static final class Target implements Comparable<Target> {
        final int to;
        final List<Post> posts = new ArrayList<Post>();
        Post preferred;
        double overload = Double.POSITIVE_INFINITY;
        int outlets;
        boolean deep;

        Target(int to) { this.to = to; }

        void add(Post post) {
            posts.add(post);
            post.pending++;
            if (AiSupplyConfig399s13.enabled && AiSupplyConfig399s13.assaultEnabled) {
                long extra = AiSupplyBudget399s13.sameNode(post.from, to) ? 0L
                        : Math.max(1, AiSupplyConfig399s13.defaultDivisionTroops);
                double ratio = AiSupplyBudget399s13.projectedRatio(to, extra);
                overload = Math.min(overload, Math.max(0, ratio - AiSupplyConfig399s13.assaultSoftSupplyRatio));
            }
        }

        // At most two rings beyond the immediate destination. A link
        // between two exits on the same ring does not open a new one.
        void survey(Survey map) {
            List<Integer> exits = map.exits(to);
            outlets = exits.size();
            for (int via : exits) {
                for (int beyond : map.exits(via)) {
                    if (!exits.contains(beyond)) {
                        deep = true;
                        return;
                    }
                }
            }
        }

        public int compareTo(Target other) {
            int routes = Integer.compare(posts.size(), other.posts.size());
            if (routes != 0) return routes;
            int supply = Double.compare(overload, other.overload);
            if (supply != 0) return supply;
            if (deep != other.deep) return deep ? -1 : 1;
            int width = Integer.compare(other.outlets, outlets);
            return width != 0 ? width : Integer.compare(to, other.to);
        }

        // Reserve capacity before issuing any orders. If the adjacent posts
        // are full, look for a short chain of alternative origins. Each post
        // enters this search once, irrespective of its number of divisions.
        void plan(List<Target> queue) {
            for (Post post : posts) post.pending--;
            queue.clear();
            queue.add(this);
            for (int i = 0; i < queue.size(); i++) {
                Target current = queue.get(i);
                Post best = null;
                for (Post post : current.posts) {
                    if (post.visit == this) continue;
                    post.visit = this;
                    post.via = current;
                    int used = post.reserved.size();
                    if (used == post.scouts.size()) {
                        // Single-origin targets come first and never move.
                        for (int j = used - 1; j >= 0 && queue.size() < SEARCH_LIMIT; j--) {
                            Target other = post.reserved.get(j);
                            if (other.posts.size() == 1) break;
                            queue.add(other);
                        }
                    } else if (best == null || post.surplus() > best.surplus()
                            || (post.surplus() == best.surplus()
                                && post.unreserved().compareTo(best.unreserved()) < 0)) {
                        best = post;
                    }
                }
                if (best == null) continue;
                do {
                    Target move = best.via;
                    Post old = move.preferred;
                    if (old != null) old.reserved.remove(move);
                    best.reserved.add(move);
                    move.preferred = best;
                    best = old;
                } while (best != null);
                return;
            }
        }

        double send(AiCommit399s28.Opposition opposition, Set<Long> guard, double budget) {
            if (preferred != null) preferred.reserved.remove(this);
            // A refusal or a smaller remaining fuel budget can invalidate
            // the preferred route. Try other origins with spare capacity.
            while (!posts.isEmpty()) {
                Post best = null;
                Scout choice = null;
                for (Post post : posts) {
                    Scout s = post.peek(budget);
                    if (s == null) continue;
                    if (post == preferred) {
                        best = post;
                        choice = s;
                        break;
                    }
                    if (best == null || post.surplus() > best.surplus()
                            || (post.surplus() == best.surplus() && s.compareTo(choice) < 0)) {
                        best = post;
                        choice = s;
                    }
                }
                if (best == null) break;
                int pick = outlets > 0 ? best.lead() : best.next;
                choice = best.scouts.get(pick);
                if (AiCommit399s28.issue(opposition, best.from, to, choice.unit)) {
                    // Keep the remaining scouts in their original order.
                    for (int i = pick; i > best.next; i--)
                        Collections.swap(best.scouts, i, i - 1);
                    best.next++;
                    guard.add(choice.unit.id);
                    AiSupplyPlanner399s13.recordAssaultOrder(best.from, to, 1);
                    return Math.max(0, budget - choice.fuel);
                }
                posts.remove(best);
            }
            return budget;
        }
    }

    static boolean stationary(int civ, DivisionModel$Division d) {
        return d != null && d.template != null && !d.exercising && d.marchTarget == 0L && d.retreatPort == 0
                && Organization399s28.ready(d)
                && d.volunteerFrom340 <= 0 && d.volunteerTransit343 == 0 && !d.volunteerSelf343
                && d.retreatTurn != Game_Calendar.TURN_ID && d.retreatLanding == 0L
                && d.retreatPacket180 == 0L && d.retreatRoute162 == 0L
                && d.ferryCoast == 0 && d.staged180 == 0L && d.stagingRoute180 == 0L
                && BattlePlans.ready(civ, d, false);
    }

    private static void prepare(Survey map, Post post, double budget) {
        int civ = map.opposition.civ;
        int from = post.from;
        if (post.free.isEmpty() || !BattlePlans.own(civ, from)) return;
        Province p = FrontlineRules.province(from);
        boolean keep = map.important(from, p);
        boolean opposed = false;
        Set<Integer> routes = new LinkedHashSet<Integer>();
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int to = p.getNeighboringProvinces(i);
            if (!BattlePlans.enemy(civ, to, -1)) continue;
            boolean empty = map.vacant(to);
            if (!empty) keep = true;
            if (!map.open(from, to)) continue;
            if (empty) routes.add(to);
            else opposed = true;
        }
        if (routes.isEmpty() || (keep && post.stationed == 1)) return;
        boolean access = DivisionLogistics.access(map.world, from);
        for (DivisionModel$Division d : post.free) {
            double cost = Command375.marchCost(d, civ), carried = DivisionLogistics.carried(d);
            if (!Double.isFinite(cost) || cost < 0 || !Double.isFinite(carried)) continue;
            double fuel = Math.max(0.0, cost - Math.max(0.0, carried));
            if (fuel > EPS && (!access || fuel > budget + EPS)) continue;
            post.scouts.add(new Scout(d, fuel, opposed && post.free.size() > 1));
        }
        if (post.scouts.isEmpty()) return;
        Collections.sort(post.scouts);
        // Guards and stationary units lacking fuel already cover the post.
        int n = post.scouts.size();
        if (keep && post.stationed == n) post.scouts.remove(--n);
        if (n > 1 && post.scouts.get(n - 1).assault) post.scouts.remove(n - 1);
        if (post.scouts.isEmpty()) return;
        for (int to : routes) {
            Target target = map.targets.get(to);
            if (target == null) {
                target = new Target(to);
                map.targets.put(to, target);
            }
            target.add(post);
        }
    }

    static void claim(int civ, List<DivisionModel$Division> army, Set<Long> guard) {
        if (army == null || army.isEmpty() || guard == null || !AiCommit399s28.enabled(civ)) return;
        Set<Integer> booked = new HashSet<Integer>();
        Set<Long> seen = new HashSet<Long>();
        for (Object item : DivisionRuntime.state(civ).orders) {
            DivisionModel$Order order = (DivisionModel$Order) item;
            if (order == null) continue;
            booked.add(order.to);
            if (order.divisions != null) for (Object id : order.divisions) seen.add((Long) id);
        }
        Map<Integer, Post> posts = new LinkedHashMap<Integer, Post>();
        for (DivisionModel$Division d : army) {
            if (!stationary(civ, d) || !seen.add(d.id)) continue;
            Post post = posts.get(d.province);
            if (post == null) {
                post = new Post(d.province);
                posts.put(d.province, post);
            }
            post.stationed++;
            if (!guard.contains(d.id)) post.free.add(d);
        }
        if (posts.isEmpty()) return;
        AiSupplyConfig399s13.ensureLoaded();
        Survey map = new Survey(civ, booked);
        double budget = DivisionAi.budget(civ);
        if (!Double.isFinite(budget) || budget < 0) budget = 0;
        for (Post post : posts.values()) prepare(map, post, budget);
        List<Target> sequence = new ArrayList<Target>(map.targets.values());
        for (Target target : sequence) target.survey(map);
        Collections.sort(sequence);
        List<Target> queue = new ArrayList<Target>();
        for (Target target : sequence) target.plan(queue);
        for (Target target : sequence)
            if (target.preferred != null) budget = target.send(map.opposition, guard, budget);
        for (Target target : sequence)
            if (target.preferred == null) budget = target.send(map.opposition, guard, budget);
    }
}
