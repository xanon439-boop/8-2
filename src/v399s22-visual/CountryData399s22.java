package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

/** Selected country at menu open. Ratios are in thousandths. Missing records use -1. */
final class CountryData399s22 {
    private static final double EPS = 1.0e-7;
    private static final int TYPES = 5; // Fuel is not main equipment.

    final int id, color;
    final String name;
    int staffing = -1, equipped = -1, supplied = -1, reserve = -1, bottleneck = -1;
    int understaffed = -1, halfStrength = -1, underEquipped = -1, shortSupply = -1, prolonged = -1;
    int moving = -1, training = -1, recruiting = -1, orders = -1, suspended = -1;
    int enabledPlans = -1, waitingPlans = -1, meanOrg10 = -1;
    int civilIntact = -1, militaryIntact = -1, civilDamaged = -1, militaryDamaged = -1;
    int tradeTurn = -1, importCost = -1, exportGain = -1;
    int voyages = -1, homeward = -1, waitingFuel = -1;
    int dockProjects = -1, pausedDocks = -1, shipReserve = -1;
    int government = -1, opposition = -1;
    int unhappyAreas = -1, unhappyShare = -1, lowestHappiness = -1, peakRisk = -1;
    String unhappyPlace, riskPlace;
    int researchProgress = -1, researchActive = -1, researchHalf = -1, leadingProgress = -1;
    String leadingProject;
    int buildCivil = -1, buildMilitary = -1, convertMilitary = -1, convertCivil = -1, blockedSites = -1;
    int shortageTurns = -1, consumerPenalty = -1, rationTurns = -1, overtimeTurns = -1;
    int criticalItem = -1, warTurn = -1, warRecords = -1, peaceTurns = -1;
    int embargoes = -1, attaches = -1;
    long absentMen = -1, unmet = -1, armyLosses = -1, civilianDeaths = -1, prisoners = -1, captured = -1;
    final int[] coverage = new int[TYPES], using = new int[TYPES], below = new int[TYPES];
    final long[] gap = new long[TYPES], target = new long[TYPES];
    final long[] stock = new long[TYPES], output = new long[TYPES];

    static CountryData399s22 read(int active) {
        Game game = CFG.game;
        if (game == null || active <= 0) return null;
        try {
            if (active >= game.getCivsSize()) return null;
            Civilization civ = game.getCiv(active);
            // During loading getCiv may return the neutral country instead.
            if (civ == null || civ.getCivID() != active) return null;
            CountryData399s22 result = new CountryData399s22(active, civ, game);
            return CFG.game == game ? result : null;
        } catch (RuntimeException worldChanging) {
            return null;
        }
    }

    private CountryData399s22(int id, Civilization civ, Game game) {
        this.id = id;
        Save_Civ_GameData data = civ.civGameData;
        String label = data == null ? null : clean(civ.getCivName());
        name = label == null ? "国家 #" + id : label;
        color = data == null || data.iR < 0 || data.iR > 255 || data.iG < 0 || data.iG > 255
                || data.iB < 0 || data.iB > 255 ? 0x8293A0FF
                : (data.iR << 24) | (data.iG << 16) | (data.iB << 8) | 255;

        if (data != null) {
            parties(data.partyPolitics184);
            research(data.researchProjects);
            war(data);
            try {
                regions(civ, game);
            } catch (RuntimeException changingProvinces) {
                // Wait for a complete province list on the next menu opening.
            }
        }

        IndustryRules$Country industry = data == null ? null : data.industry;
        double[] available = industry != null && industry.equipmentReady ? industry.equipmentStock : null;
        for (int i = 0; i < TYPES; i++) {
            boolean current = industry != null && (i != 3 || industry.armorScale229);
            stock[i] = current ? whole(available, i) : -1;
            output[i] = current ? whole(industry.equipmentOutput, i) : -1;
        }
        DivisionModel$State state = data == null ? null : data.divisionState;
        if (state != null) activity(state);
        Arrays.fill(coverage, -1);
        if (state == null || state.divisions == null) missingRoster();
        else {
            try {
                army(state, available);
            } catch (RuntimeException changingRoster) {
                missingRoster();
            }
        }
        if (industry != null) {
            embargoes = partners(industry.embargo345, game.getCivsSize());
            attaches = partners(industry.attache345, game.getCivsSize());
            if (industry.initialized) {
                shortageTurns = Math.max(-1, industry.shortageTurns);
                overtimeTurns = Math.max(-1, industry.overtimeTurns);
                rationTurns = Math.max(-1, industry.rationTurns);
                double penalty = industry.consumerOutputPenalty;
                if (penalty >= 0 && penalty <= 0.30) consumerPenalty = fraction(penalty);
            }
            CampaignTrade$Result trade = industry.materialResult;
            if (trade != null && !trade.broken && trade.turn >= 0) {
                tradeTurn = trade.turn;
                importCost = Math.max(-1, trade.importFactories);
                exportGain = Math.max(-1, trade.exportFactories);
            }
            if (industry.persistedNaval != null) naval(industry.persistedNaval);
        }
        factories(game);
    }

    private static String clean(String text) {
        if (text == null) return null;
        text = text.replace('\n', ' ').replace('\r', ' ').trim();
        return text.isEmpty() ? null : text;
    }

    private void parties(PartyPolitics$State state) {
        if (state == null || state.parties == null || state.shares == null
                || state.parties.length != state.shares.length || state.incumbent == null) return;
        int total = 0, incumbent = -1, rival = -1;
        for (int i = 0; i < state.parties.length; i++) {
            String key = state.parties[i];
            int share = state.shares[i];
            if (key == null || key.trim().isEmpty() || share < 0 || share > 1000 - total) return;
            for (int j = 0; j < i; j++) if (key.equals(state.parties[j])) return;
            total += share;
            if (state.banned != null && state.banned.contains(key)) continue;
            if (key.equals(state.incumbent)) incumbent = share;
            else rival = Math.max(rival, share);
        }
        if (total == 1000 && incumbent >= 0) {
            government = incumbent;
            opposition = rival;
        }
    }

    private static String place(Province p) {
        try {
            // This getter only reads the province name or its first existing city.
            return clean(p.getName());
        } catch (RuntimeException missingCity) {
            return null;
        }
    }

    private void regions(Civilization civ, Game game) {
        int count = civ.getNumOfProvinces();
        if (count <= 0) return;
        int unhappy = 0;
        long residents = 0, affected = 0;
        double lowest = 2, peak = -1;
        Province low = null, high = null;
        boolean happinessKnown = true, riskKnown = true, populationKnown = true;
        for (int i = 0; i < count; i++) {
            Province p = controlledBy(game, civ.getProvinceID(i), id);
            if (p == null) continue;
            Save_Provinces_GameData save = p.saveProvinceData;
            double happiness = save.fHappiness, risk = save.fRevolutionaryRisk;
            if (!(risk >= 0 && risk <= 1)) riskKnown = false;
            else if (risk > peak) {
                peak = risk;
                high = p;
            }
            if (!(happiness >= 0 && happiness <= 1)) {
                happinessKnown = false;
                continue;
            }
            if (happiness < lowest) {
                lowest = happiness;
                low = p;
            }
            int population = save.oPopulation == null ? -1 : save.oPopulation.getPopulation();
            if (population < 0) populationKnown = false;
            else residents += population;
            if (happiness < 0.5) {
                unhappy++;
                if (population >= 0) affected += population;
            }
        }
        if (happinessKnown && low != null) {
            unhappyAreas = unhappy;
            if (populationKnown) unhappyShare = ratio(affected, residents);
            lowestHappiness = fraction(lowest);
            unhappyPlace = place(low);
        }
        if (riskKnown && high != null) {
            peakRisk = fraction(peak);
            riskPlace = place(high);
        }
    }

    private void research(Research$State state) {
        if (state == null || state.running == null || state.slots < 1 || state.slots > 5
                || state.slots > state.running.length) return;
        int active = 0, half = 0;
        double done = 0, work = 0, best = -1;
        String title = null;
        boolean complete = true;
        for (int i = 0; i < state.slots; i++) {
            String key = state.running[i];
            if (key == null || key.trim().isEmpty()) continue;
            for (int j = 0; j < i; j++) if (key.equals(state.running[j])) return;
            active++;
            // Only use the existing catalog. Research.state can change the save.
            Object item = Research.catalog.get(key);
            if (!(item instanceof Research$Project) || state.progress == null) {
                complete = false;
                continue;
            }
            Research$Project project = (Research$Project) item;
            Object progress = state.progress.get(key);
            double n = progress == null ? 0 : progress instanceof Number
                    ? ((Number) progress).doubleValue() : Double.NaN;
            if (project.work <= 0 || !valid(n)) {
                complete = false;
                continue;
            }
            n = Math.min(n, project.work);
            done += n;
            work += project.work;
            double share = n / project.work;
            if (share >= 0.5) half++;
            if (share > best) {
                best = share;
                title = project.n == null ? null : clean(project.n.name);
            }
        }
        researchActive = active;
        if (!complete) return;
        researchHalf = half;
        if (active > 0) {
            researchProgress = fraction(done / work);
            leadingProgress = fraction(best);
            leadingProject = title;
        }
    }

    private void war(Save_Civ_GameData data) {
        prisoners = Math.max(-1L, data.frontlinePrisoners);
        captured = Math.max(-1L, data.frontlineCaptured);
        if (!data.systemWarHistoryInitialized || data.systemWars == null) return;
        long army = 0, civilians = 0;
        for (Object item : data.systemWars.values()) {
            if (!(item instanceof WarHistory$Entry)) return;
            WarHistory$Entry entry = (WarHistory$Entry) item;
            if (entry.army < 0 || entry.civilian < 0 || entry.army > Long.MAX_VALUE - army
                    || entry.civilian > Long.MAX_VALUE - civilians) return;
            army += entry.army;
            civilians += entry.civilian;
        }
        armyLosses = army;
        civilianDeaths = civilians;
        warRecords = data.systemWars.size();
        warTurn = Math.max(-1, data.systemWarRecoveryTurn);
        // WarHistory removes 0.25 per turn only while full peace continues.
        if (warTurn >= 0 && warRecords == 0 && !data.systemWasAtWar
                && data.systemPeaceBurden >= 0 && data.systemPeaceBurden <= 100) {
            peaceTurns = (int) Math.ceil(4.0 * data.systemPeaceBurden);
        }
    }

    private int partners(java.util.Set<?> records, int size) {
        if (records == null) return -1;
        int count = 0;
        for (Object key : records) {
            if (!(key instanceof Integer)) continue;
            int other = (Integer) key;
            if (other > 0 && other < size && other != id) count++;
        }
        return count;
    }

    private void naval(NavalRules$SavedState navy) {
        if (navy.voyages != null) {
            voyages = navy.voyages.size();
            homeward = waitingFuel = 0;
            for (Object item : navy.voyages) {
                if (!(item instanceof SeaMap$Voyage)) {
                    voyages = homeward = waitingFuel = -1;
                    break;
                }
                SeaMap$Voyage voyage = (SeaMap$Voyage) item;
                if (voyage.home) homeward++;
                if (voyage.fuelWaiting231) waitingFuel++;
            }
        }
        // NavalDockWorks reserves key -1 for the legacy national project.
        // Province orders are pending only while their saved value is positive.
        dockProjects = navy.dockDue > 0 ? 1 : 0;
        pausedDocks = dockProjects > 0 && navy.dockPaused != null && navy.dockPaused.contains(-1) ? 1 : 0;
        if (navy.dockProjects != null) {
            for (Object item : navy.dockProjects.entrySet()) {
                Map.Entry<?, ?> entry = (Map.Entry<?, ?>) item;
                Object key = entry.getKey(), value = entry.getValue();
                if (!(key instanceof Integer) || (Integer) key < 0
                        || !(value instanceof Integer) || (Integer) value <= 0) continue;
                dockProjects++;
                if (navy.dockPaused != null && navy.dockPaused.contains(key)) pausedDocks++;
            }
        }
        if (navy.reserve != null && navy.reserve.length > 0) {
            long ships = 0;
            for (int count : navy.reserve) {
                if (count < 0) return;
                ships += count;
            }
            if (ships <= Integer.MAX_VALUE) shipReserve = (int) ships;
        }
    }

    private void activity(DivisionModel$State state) {
        if (state.recruits != null) {
            recruiting = state.recruits.size();
            for (Object item : state.recruits) {
                if (!(item instanceof DivisionModel$Recruit)) {
                    recruiting = -1;
                    break;
                }
            }
        }
        if (state.orders != null) {
            orders = state.orders.size();
            suspended = 0;
            for (Object item : state.orders) {
                if (!(item instanceof DivisionModel$Order)) {
                    orders = suspended = -1;
                    break;
                }
                if (((DivisionModel$Order) item).combatSuspended) suspended++;
            }
        }
        if (state.battlePlans != null) {
            enabledPlans = waitingPlans = 0;
            for (Object item : state.battlePlans) {
                if (!(item instanceof BattlePlans$Plan)) {
                    enabledPlans = waitingPlans = -1;
                    break;
                }
                BattlePlans$Plan plan = (BattlePlans$Plan) item;
                if (plan.enabled) {
                    enabledPlans++;
                    if (plan.holdUntilWar) waitingPlans++;
                }
            }
        }
    }

    private void missingRoster() {
        staffing = equipped = supplied = reserve = bottleneck = criticalItem = -1;
        unmet = -1;
        absentMen = understaffed = halfStrength = underEquipped = -1;
        moving = training = shortSupply = prolonged = meanOrg10 = -1;
        Arrays.fill(coverage, -1);
        Arrays.fill(using, -1);
        Arrays.fill(below, -1);
        Arrays.fill(gap, -1);
        Arrays.fill(target, -1);
    }

    private void army(DivisionModel$State state, double[] available) {
        int active = 0;
        long capacity = 0;
        double organization = 0;
        double[] deficit = new double[TYPES], required = new double[TYPES];
        // Keep shared templates local to this read. Native readiness checks migrate gear.
        IdentityHashMap<DivisionModel$Template, Equipment$Recipe> recipes = new IdentityHashMap<>();
        absentMen = understaffed = halfStrength = underEquipped = 0;
        moving = training = shortSupply = prolonged = 0;
        for (Object item : state.divisions) {
            if (!(item instanceof DivisionModel$Division)) {
                missingRoster();
                return;
            }
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d.men <= 0) continue;
            active++;
            if (d.moving) moving++;
            if (d.exercising && !d.exercisePaused) training++;
            if (d.supplyShortage < 0) shortSupply = prolonged = -1;
            else if (shortSupply >= 0 && d.supplyShortage > 0) {
                shortSupply++;
                if (d.supplyShortage >= 3) prolonged++;
            }
            if (valid(d.stability)) organization += d.stability;
            else organization = Double.NaN;

            if (absentMen < 0) continue;
            Equipment$Recipe recipe = recipes.get(d.template);
            if (recipe == null) {
                recipe = recipe(d.template);
                if (recipe != null) recipes.put(d.template, recipe);
            }
            if (recipe == null || recipe.men <= 0) {
                absentMen = understaffed = halfStrength = underEquipped = -1;
                Arrays.fill(using, -1);
                Arrays.fill(below, -1);
                continue;
            }
            capacity += recipe.men;
            if (d.men < recipe.men) {
                absentMen += recipe.men - d.men;
                understaffed++;
                if (2L * d.men < recipe.men) halfStrength++;
            }
            int result = readiness(d, recipe, deficit, required);
            if (result < 0) underEquipped = -1;
            else if (result == 0 && underEquipped >= 0) underEquipped++;
        }
        if (absentMen >= 0) staffing = ratio(capacity - absentMen, capacity);
        if (shortSupply >= 0) supplied = ratio(active - shortSupply, active);
        if (underEquipped >= 0) equipped = ratio(active - underEquipped, active);
        if (active > 0 && valid(organization)) {
            long mean = Math.round(organization / active * 10);
            if (mean <= Integer.MAX_VALUE) meanOrg10 = (int) mean;
        }
        coverage(available, deficit, required);
    }

    private static Equipment$Recipe recipe(DivisionModel$Template t) {
        if (t == null || t.line == null || t.support == null || t.legacyMen < 0) return null;
        if (t.legacyMen == 0) {
            for (int type : t.line) if (type < -1 || type >= Equipment.LINE.length) return null;
        }
        return new Equipment$Recipe(t);
    }

    // RecipeCache380c.main without touching the game cache. Support companies
    // contribute to manpower, but their extra equipment is outside the 85% check.
    private int readiness(DivisionModel$Division d, Equipment$Recipe recipe,
                          double[] deficit, double[] required) {
        double[] need = Equipment.scaled380c(recipe, d.men);
        if (recipe.legacy <= 0) {
            double scale = (double) d.men / recipe.men;
            for (int s = 0; s < recipe.support.length && s < Equipment.SUPPORT.length; s++) {
                if (!recipe.support[s]) continue;
                for (int i = 0; i < TYPES; i++)
                    need[i] = Math.max(0, need[i] - Equipment.SUPPORT[s][i] * scale);
            }
        } else if (!valid(recipe.gear)) need[0] = Double.NaN;

        boolean used = false, known = true, ready = true;
        for (int i = 0; i < TYPES; i++) {
            if (!valid(need[i])) {
                using[i] = below[i] = -1;
                known = false;
                continue;
            }
            if (need[i] <= EPS) continue;
            used = true;
            if (using[i] >= 0) using[i]++;
            if (d.equipment == null || i >= d.equipment.length || !valid(d.equipment[i])
                    || (i == 3 && !d.armorScale229)) {
                below[i] = -1;
                known = false;
                continue;
            }
            double issued = d.equipment[i];
            if (issued + EPS < 0.85 * need[i]) {
                ready = false;
                if (below[i] >= 0) below[i]++;
            }
            double missing = Math.max(0, need[i] - issued);
            deficit[i] += missing;
            required[i] += missing + 0.28 * need[i];
        }
        return !used || !known ? -1 : ready ? 1 : 0;
    }

    private void coverage(double[] available, double[] deficit, double[] required) {
        int limiting = -1, urgent = -1;
        double lowestFill = 1;
        double lowest = Double.POSITIVE_INFINITY;
        boolean complete = true;
        for (int i = 0; i < TYPES; i++) {
            gap[i] = below[i] < 0 ? -1 : ceil(deficit[i]);
            target[i] = below[i] < 0 ? -1 : ceil(required[i]);
            if (using[i] == 0) continue;
            if (target[i] < 0 || stock[i] < 0 || required[i] <= 0) {
                complete = false;
                continue;
            }
            // Compare unrounded on-hand units with the actual shortfall before
            // adding the reserve target. The two limiting items may differ.
            if (deficit[i] - available[i] > EPS) {
                double fill = available[i] / deficit[i];
                if (fill < lowestFill) {
                    lowestFill = fill;
                    urgent = i;
                }
            }
            double share = available[i] / required[i];
            coverage[i] = share >= 1.0 - 1.0e-12 ? 1000 : partial(share);
            if (share < lowest) {
                lowest = share;
                limiting = i;
            }
        }
        if (complete && limiting >= 0) {
            reserve = coverage[limiting];
            if (reserve < 1000) bottleneck = limiting;
            if (urgent >= 0) {
                criticalItem = urgent;
                unmet = ceil(deficit[urgent] - available[urgent]);
            }
        }
    }

    private static boolean valid(double n) {
        return n >= 0 && n <= Double.MAX_VALUE;
    }

    private static long whole(double[] values, int i) {
        if (values == null || i >= values.length) return -1;
        double n = values[i];
        return n >= 0 && n < Long.MAX_VALUE ? (long) n : -1;
    }

    private static long ceil(double n) {
        if (!(n >= 0 && n < Long.MAX_VALUE)) return -1;
        return n == 0 ? 0 : Math.max(1L, (long) Math.ceil(n - EPS));
    }

    private static int ratio(long part, long total) {
        if (part < 0 || total <= 0) return -1;
        return part == total ? 1000 : partial((double) part / total);
    }

    private static int fraction(double share) {
        return share >= 1 ? 1000 : partial(share);
    }

    private static int partial(double share) {
        return share == 0 ? 0 : Math.max(1, Math.min(999, (int) Math.round(share * 1000)));
    }

    private static Province controlledBy(Game game, int province, int id) {
        if (province < 0 || province >= game.getProvincesSize()) return null;
        try {
            Province p = game.getProvince(province);
            Save_Provinces_GameData save = p == null ? null : p.saveProvinceData;
            // getCivID logs an exception for an empty army list.
            return save != null && save.lArmies != null && !save.lArmies.isEmpty()
                    && save.lArmies.get(0) instanceof Province_Army && p.getCivID() == id ? p : null;
        } catch (RuntimeException missingProvince) {
            return null;
        }
    }

    private void factories(Game game) {
        if (IndustryRules.indexedGame != game || IndustryRules.INDEX == null) return;
        int[] damaged = new int[2], totals = new int[2];
        int[] jobs = new int[4];
        int blocked = 0;
        boolean found = false, known = true, complete = true;
        try {
            for (Object value : IndustryRules.INDEX.values()) {
                if (!(value instanceof IndustryRules$Site)) continue;
                IndustryRules$Site site = (IndustryRules$Site) value;
                // Site.controller can lag behind a transfer. Use the same current
                // province owner as IndustryRules.controlled, without rebuilding it.
                if (controlledBy(game, site.province, id) == null) continue;
                found = true;
                IndustryRules$Job job = site.job;
                if (job != null && job.controller == id) {
                    if (job.kind < 0 || job.kind >= jobs.length) known = false;
                    else {
                        jobs[job.kind]++;
                        if (job.kind < 2 && blocked >= 0) {
                            if (site.factories == null || site.slots < 0) blocked = -1;
                            else if (site.factories.size() >= site.slots) blocked++;
                        }
                    }
                }
                if (site.factories == null) {
                    complete = false;
                    continue;
                }
                for (Object item : site.factories) {
                    if (!(item instanceof IndustryRules$Factory)) {
                        complete = false;
                        break;
                    }
                    IndustryRules$Factory f = (IndustryRules$Factory) item;
                    int i = f.military ? 1 : 0;
                    if (damaged[i] < 0) continue;
                    totals[i]++;
                    if (!(f.health >= 0 && f.health <= 1)) damaged[i] = -1;
                    else if (f.health < 0.999999999) damaged[i]++;
                }
            }
        } catch (RuntimeException changingIndex) {
            return;
        }
        if (!found) return;
        if (known) {
            buildCivil = jobs[0];
            buildMilitary = jobs[1];
            convertMilitary = jobs[2];
            convertCivil = jobs[3];
            blockedSites = blocked;
        }
        if (!complete) return;
        civilDamaged = damaged[0];
        militaryDamaged = damaged[1];
        if (civilDamaged >= 0) civilIntact = ratio(totals[0] - civilDamaged, totals[0]);
        if (militaryDamaged >= 0) militaryIntact = ratio(totals[1] - militaryDamaged, totals[1]);
    }
}
