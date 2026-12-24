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

    private AiVacancy399s28() {}

    private static final class Scout implements Comparable<Scout> {
        final DivisionModel$Division unit;
        final double fuel;
        final boolean assault;
        double power = Double.NaN;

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
    }

    private static final class Target implements Comparable<Target> {
        final int to;
        final List<Post> posts = new ArrayList<Post>();
        Post preferred;
        double overload = Double.POSITIVE_INFINITY;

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

        public int compareTo(Target other) {
            int routes = Integer.compare(posts.size(), other.posts.size());
            return routes != 0 ? routes : Double.compare(overload, other.overload);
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
                if (AiCommit399s28.issue(opposition, best.from, to, choice.unit)) {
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

    private static void prepare(AiCommit399s28.Opposition opposition, Post post, DivisionRuntime$World world, double budget,
                                Set<Integer> booked, Map<Integer, Boolean> vacancies,
                                Map<Integer, Target> targets) {
        int civ = opposition.civ;
        int from = post.from;
        if (post.free.isEmpty() || !BattlePlans.own(civ, from)) return;
        Province p = FrontlineRules.province(from);
        boolean keep = p.getIsCapital() || p.getLevelOfPort() > 0 || p.getLevelOfFort() > 0
                || from == CFG.game.getCiv(civ).getCapitalProvinceID();
        boolean opposed = false;
        Set<Integer> routes = new LinkedHashSet<Integer>();
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int to = p.getNeighboringProvinces(i);
            if (!BattlePlans.enemy(civ, to, -1)) continue;
            Boolean empty = vacancies.get(to);
            if (empty == null) {
                empty = opposition.vacant(to);
                vacancies.put(to, empty);
            }
            if (!empty) keep = true;
            if (booked.contains(to) || !BattlePlans.openLandEdge399q(civ, from, to)
                    || !world.moveAllowed(from, to)) continue;
            if (empty) routes.add(to);
            else opposed = true;
        }
        if (routes.isEmpty() || (keep && post.stationed == 1)) return;
        boolean access = DivisionLogistics.access(world, from);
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
            Target target = targets.get(to);
            if (target == null) {
                target = new Target(to);
                targets.put(to, target);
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
        DivisionRuntime$World world = new DivisionRuntime$World(civ);
        double budget = DivisionAi.budget(civ);
        if (!Double.isFinite(budget) || budget < 0) budget = 0;
        Map<Integer, Boolean> vacancies = new HashMap<Integer, Boolean>();
        Map<Integer, Target> targets = new LinkedHashMap<Integer, Target>();
        AiCommit399s28.Opposition opposition = new AiCommit399s28.Opposition(civ);
        for (Post post : posts.values()) prepare(opposition, post, world, budget, booked, vacancies, targets);
        List<Target> sequence = new ArrayList<Target>(targets.values());
        Collections.sort(sequence);
        List<Target> queue = new ArrayList<Target>();
        for (Target target : sequence) target.plan(queue);
        for (Target target : sequence)
            if (target.preferred != null) budget = target.send(opposition, guard, budget);
        for (Target target : sequence)
            if (target.preferred == null) budget = target.send(opposition, guard, budget);
    }
}
