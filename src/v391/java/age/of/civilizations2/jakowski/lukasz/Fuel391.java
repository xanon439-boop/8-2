package age.of.civilizations2.jakowski.lukasz;

import java.io.Serializable;
import java.util.Collections;
import java.util.Locale;

final class Fuel391 {
    private static final int HISTORY = 3;
    private static final int FUEL = 5;
    private static final double EPS = 1e-8;
    private static volatile ReadingCache cached;

    private Fuel391() {}

    static final class Period implements Serializable {
        private static final long serialVersionUID = 1L;
        final int turn;
        double factory;
        double refill;
        double spent;
        boolean factoryPosted;
        boolean legacy;

        Period(int turn, double spent) {
            this.turn = turn;
            this.spent = spent;
        }

        Period copy() {
            Period copy = new Period(turn, spent);
            copy.factory = factory;
            copy.refill = refill;
            copy.factoryPosted = factoryPosted;
            copy.legacy = legacy;
            return copy;
        }
    }

    private static final class ReadingCache {
        final Game game;
        final Save_Civ_GameData saved;
        final IndustryRules$Country industry;
        final int civ;
        final int turn;
        final long revision;
        final long sampled;
        final FuelHud$Reading reading;

        ReadingCache(Game game, Save_Civ_GameData saved, IndustryRules$Country industry, int civ,
                     int turn, long revision, long sampled, FuelHud$Reading reading) {
            this.game = game;
            this.saved = saved;
            this.industry = industry;
            this.civ = civ;
            this.turn = turn;
            this.revision = revision;
            this.sampled = sampled;
            this.reading = reading;
        }
    }

    private static double amount(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) ? 0 : Math.max(0, value);
    }

    private static Period period(IndustryRules$Country country, int turn) {
        Period[] periods = country.fuelHistory391;
        if (periods == null || periods.length != HISTORY) {
            periods = new Period[HISTORY];
            country.fuelHistory391 = periods;
        }
        for (int i = 0; i < periods.length; i++) {
            Period old = periods[i];
            if (old != null && old.turn == turn) return old;
            if (old == null || old.turn < turn) {
                for (int j = periods.length - 1; j > i; j--) periods[j] = periods[j - 1];
                FuelLogistics$Usage usage = country.fuel230;
                Period added = new Period(turn, usage != null && usage.turn == turn ? amount(usage.supplied) : 0);
                periods[i] = added;
                return added;
            }
        }
        return null;
    }

    static void produced(IndustryRules$Country country, int turn, double[] opening) {
        synchronized (country) {
            Period period = period(country, turn);
            if (period == null || period.factoryPosted) return;
            period.factory = amount(country.equipmentStock[FUEL] - opening[FUEL]);
            period.factoryPosted = true;
            country.fuelRevision391++;
        }
    }

    static void spent(IndustryRules$Country country, int turn, double debited) {
        if (debited <= EPS) return;
        synchronized (country) {
            Period period = period(country, turn);
            if (period == null) return;
            period.spent = amount(country.fuel230.supplied);
            country.fuelRevision391++;
        }
    }

    static void refilled(IndustryRules$Country country, double output, int turn) {
        if (output <= EPS) return;
        synchronized (country) {
            Period period = period(country, turn);
            if (period == null) return;
            period.refill += amount(output);
            country.fuelRevision391++;
        }
    }

    static FuelLogistics$Usage copyUsage(FuelLogistics$Usage value) {
        if (value == null) return null;
        FuelLogistics$Usage copy = new FuelLogistics$Usage();
        copy.turn = value.turn;
        copy.supplied = value.supplied;
        copy.wanted = value.wanted;
        copy.baseline235 = value.baseline235;
        copy.blocked235 = value.blocked235;
        return copy;
    }

    private static Period[] copyHistory(Period[] history) {
        if (history == null) return null;
        Period[] result = new Period[history.length];
        for (int i = 0; i < history.length; i++) {
            if (history[i] != null) result[i] = history[i].copy();
        }
        return result;
    }

    static Runnable checkpoint(final IndustryRules$Country country) {
        synchronized (country) {
            final FuelLogistics$Usage usage = copyUsage(country.fuel230);
            final Period[] history = copyHistory(country.fuelHistory391);
            final int[] materials = country.materialStock148;
            final double oil = country.oilCarry234;
            final double stock = country.stock;
            final CampaignTrade$Result receipt = country.materialResult;
            final double extraOil = receipt == null ? 0 : receipt.extraOil235;
            return new Runnable() {
                public void run() {
                    synchronized (country) {
                        country.fuel230 = usage;
                        country.fuelHistory391 = history;
                        country.materialStock148 = materials;
                        country.oilCarry234 = oil;
                        country.stock = stock;
                        if (receipt != null && country.materialResult == receipt) receipt.extraOil235 = extraOil;
                        country.fuelRevision391++;
                    }
                }
            };
        }
    }

    private static Save_Civ_GameData saved(Game game, int civ) {
        if (game == null || civ <= 0 || civ >= game.getCivsSize()) return null;
        Civilization nation = game.getCiv(civ);
        return nation == null ? null : nation.civGameData;
    }

    static FuelHud$Reading read(boolean force) {
        try {
            int civ = Desk348.observer();
            Game game = CFG.game;
            Save_Civ_GameData saved = saved(game, civ);
            if (saved == null) return null;
            IndustryRules$Country country = saved.industry;
            int turn = Game_Calendar.currentTurn();
            long now = System.nanoTime();
            ReadingCache old = cached;
            if (!force && old != null && old.game == game && old.saved == saved && old.industry == country
                    && old.civ == civ && old.turn == turn && now - old.sampled < 1000000000L
                    && (country == null || old.revision == country.fuelRevision391)) return old.reading;

            double capacity = FuelStorage.capacity(civ);
            double stock = Equipment.stock(civ, FUEL);
            double gain = 0;
            double use = 0;
            boolean forecast = false;
            try {
                CampaignTrade$Result estimate = CampaignTrade.productionEstimate(civ);
                if (estimate != null && !estimate.broken) {
                    gain = estimate.autoFuelOutput() + estimate.potentialRefill();
                    use = estimate.turnFuelUse390();
                    forecast = true;
                }
            } catch (RuntimeException ignored) {
                // A market preview can be temporarily unavailable while switching saves.
            }
            country = saved.industry;
            long revision = 0;
            Period[] periods = null;
            if (country != null) {
                synchronized (country) {
                    if (country.equipmentStock != null && country.equipmentStock.length > FUEL) {
                        stock = country.equipmentStock[FUEL];
                    }
                    periods = recent(country, turn);
                    revision = country.fuelRevision391;
                }
            }
            FuelHud$Reading reading = new FuelHud$Reading(amount(stock), amount(capacity), amount(gain), amount(use),
                    Math.max(1, CFG.gameAges.getAge_TurnDays(Game_Calendar.CURRENT_AGEID)));
            reading.forecast391 = forecast;
            reading.periods391 = periods;
            applyTopLabel(reading);
            if (game != CFG.game || saved != saved(game, civ) || turn != Game_Calendar.currentTurn()) return null;
            cached = new ReadingCache(game, saved, country, civ, turn, revision, now, reading);
            return reading;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Period[] recent(IndustryRules$Country country, int turn) {
        Period[] report = new Period[HISTORY];
        if (country.fuelHistory391 != null) {
            for (Period period : country.fuelHistory391) {
                if (period != null && period.turn <= turn && (long) period.turn > (long) turn - HISTORY) {
                    report[turn - period.turn] = period.copy();
                }
            }
        }
        FuelLogistics$Usage usage = country.fuel230;
        if (usage != null && usage.turn <= turn && (long) usage.turn > (long) turn - HISTORY
                && report[turn - usage.turn] == null && usage.wanted > EPS) {
            Period old = new Period(usage.turn, amount(usage.supplied));
            old.legacy = true;
            report[turn - usage.turn] = old;
        }
        return report;
    }

    private static String number(double value) {
        if (value > EPS && value < 0.0005) return "<0.001";
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String net(double value) {
        if (value > EPS) return "+" + number(value);
        if (value < -EPS) return "-" + number(-value);
        return "0";
    }

    private static void applyTopLabel(FuelHud$Reading reading) {
        if (reading.periods391 == null) return;
        Period latest = null;
        for (Period period : reading.periods391) {
            if (period != null) { latest = period; break; }
        }
        if (latest == null || reading.status == 2) return;
        double produced = latest.factory + latest.refill;
        if (latest.spent <= EPS && produced <= EPS) return;
        long percent = reading.capacity > 0 ? Math.round(100 * Math.min(1, reading.stock / reading.capacity)) : 0;
        String gauge = percent + "%";
        String period = latest == reading.periods391[0] ? "" : latest == reading.periods391[1] ? "上期" : "前期";
        reading.actualLabel391 = gauge + " " + period + (latest.spent > EPS ? "-" + number(latest.spent) : "+" + number(produced));
        reading.actualMarker391 = "燃油 " + gauge + "·";
    }

    static String topLabel(FuelHud$Reading reading, String fallback, int width) {
        if (reading.actualLabel391 == null) return fallback;
        if (CFG.frontTextWidth(reading.actualLabel391) <= width) return reading.actualLabel391;
        if (CFG.frontTextWidth(reading.actualMarker391) <= width) return reading.actualMarker391;
        return reading.actualMarker391.substring(3);
    }

    private static String actual(Period[] periods) {
        StringBuilder lines = new StringBuilder();
        if (periods != null) for (int age = 0; age < periods.length; age++) {
            Period period = periods[age];
            if (period == null) continue;
            lines.append('\n').append(age == 0 ? "本期实际" : "第" + period.turn + "回合实际");
            if (age == 0) lines.append("（第").append(period.turn).append("回合）");
            double production = period.factory + period.refill;
            if (period.legacy) {
                lines.append("  支出 ").append(number(period.spent)).append(" · 入库和净额无记录");
            } else {
                lines.append("  入库 ").append(number(production)).append(" · 支出 ")
                        .append(number(period.spent)).append(" · 净额 ").append(net(production - period.spent));
            }
        }
        return lines.length() == 0 ? "\n暂无近期实际结算" : lines.toString();
    }

    static String productionStatus(int civ) {
        Save_Civ_GameData saved = saved(CFG.game, civ);
        IndustryRules$Country country = saved == null ? null : saved.industry;
        Period[] report = null;
        if (country != null) synchronized (country) { report = recent(country, Game_Calendar.currentTurn()); }
        return actual(report) + "\n每 1 单位原油可炼成 6 燃油。";
    }

    static void details() {
        FuelHud$Reading reading = read(true);
        if (reading == null) return;
        StringBuilder text = new StringBuilder("燃油储备\n库存 ").append(number(reading.stock))
                .append(" / ").append(number(reading.capacity)).append(actual(reading.periods391));
        if (reading.forecast391) {
            text.append("\n预计每日 产出 ").append(number(reading.gain)).append(" · 消耗 ")
                    .append(number(reading.use)).append(" · 净额 ").append(net(reading.daily));
            if (reading.daily < -1e-6) text.append("\n按预计收支可维持 ").append(reading.days).append(" 天");
            if (reading.daily > 1e-6 && reading.stock < reading.capacity) {
                text.append("\n预计 ").append((int) Math.ceil((reading.capacity - reading.stock) / reading.daily)).append(" 天后满仓");
            }
        } else {
            text.append("\n每日预测暂不可用");
        }
        OrderMenu.show(text.toString(), Collections.emptyList(), null, null);
    }
}
