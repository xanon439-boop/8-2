package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/** Snapshot of the two fronts already chosen by CombatPanel397q. */
final class BattleFigures399s29 {
    final int fire, protection, org, strength;
    final String detail;

    static BattleFigures399s29 make(List<DivisionCombat$Force> attackers,
                                   List<DivisionCombat$Force> defenders,
                                   int cell, int width, boolean defending) {
        Front own = new Front(defending ? defenders : attackers, cell, defending, true);
        Front enemy = new Front(defending ? attackers : defenders, cell, !defending, false);
        if (defending) own.river = RiverCombat397j.defenseMultiplierForAttackers(attackers, cell);
        return new BattleFigures399s29(own, enemy, width, defending,
                LandExchange399s26.enabled(attackers, defenders, cell));
    }

    private static final class Front {
        double used, hardness, armor, piercing;
        double soft, hard, block, men, full, organization, cap;
        double readiness, training, fuel, terrain, river, preparation;
        boolean unknownPlan;

        Front(List<DivisionCombat$Force> forces, int cell, boolean defending, boolean own) {
            if (forces == null) return;
            ArmyStats399s26 stats = new ArmyStats399s26();
            double total = 0;
            for (DivisionCombat$Force f : forces) {
                if (f == null || f.d == null || f.d.template == null || f.d.men <= 0) continue;
                // Even a player can open a battle with a pre-migration inventory.
                DivisionModel$Division d = BattleViewer399s27.copy(f.d);
                stats.read(d);
                double w = CombatWidth.unit(d);
                used += w;
                hardness += w * stats.hardness;
                armor += w * stats.armor;
                piercing += w * stats.piercing;
                if (!own) continue;

                soft += stats.soft;
                hard += stats.hard;
                block += defending ? stats.defense : stats.breakthrough;
                men += d.men;
                full += d.maximum();
                double maximum = d.cap();
                cap += maximum;
                organization += Math.max(0, Math.min(maximum, d.stability));

                // Independent mean effects weighted by the same nominal power as
                // LandExchange. Never call the scorer that updates country data.
                double weight = stats.loaded(!defending);
                total += weight;
                readiness += weight * d.readiness();
                training += weight * ArmyTraining.power(d, 1.0);
                fuel += weight * FuelLogistics.landPower(d, !defending, 1.0);
                terrain += weight * DivisionBalance.terrain(d, cell, !defending);
                if (defending) {
                    preparation += weight * Math.max(0, Math.min(35, d.entrenchment));
                } else {
                    river += weight * RiverCombat397j.attackMultiplier(d, cell);
                    if (f.order398u == null || !(d.planning > 0)) continue;
                    // The AI branch can initialize diplomacy after a game switch.
                    if (d.readyPlan398t == FrontPreparation399q.AI && WarDiplomacyRules.sessionGame != CFG.game) {
                        unknownPlan = true;
                    } else if (Army398t.usesPlan(f, cell)) {
                        preparation += weight * Math.min(30, d.planning);
                    }
                }
            }
            if (used > 0) {
                hardness /= used;
                armor /= used;
                piercing /= used;
            }
            if (total > 0) {
                readiness /= total;
                training /= total;
                fuel /= total;
                terrain /= total;
                river /= total;
                preparation /= total;
            }
        }
    }

    private static int points(double value) {
        // Width-averaged hardness can put an exact half point a few ulps below .5.
        return (int) Math.round(value + 1e-9);
    }

    private static int percent(double amount, double maximum) {
        if (!(maximum > 0)) return 0;
        return (int) Math.round(100 * Math.min(1, Math.max(0, amount / maximum)));
    }

    private static String change(double multiplier) {
        long tenths = Math.round((multiplier - 1) * 1000);
        String value = tenths % 10 == 0 ? Long.toString(tenths / 10) : Double.toString(tenths / 10.0);
        return (tenths > 0 ? "+" : "") + value + "%";
    }

    private BattleFigures399s29(Front own, Front enemy, int width, boolean defending, boolean standard) {
        fire = points(own.soft * (1 - enemy.hardness) + own.hard * enemy.hardness);
        protection = points(own.block);
        org = percent(own.organization, own.cap);
        strength = percent(own.men, own.full);
        String side = defending ? "防守方" : "进攻方";
        if (!(own.used > 0)) {
            detail = side + " · 暂无前线部队";
            return;
        }
        double space = CombatWidth.engagement(own.used, width);
        if (!defending) space *= CombatWidth.attackFactor(own.used, width);
        String prep = defending ? "堑壕 " : "计划 ";
        prep += own.unknownPlan ? "待确认" : change(1 + own.preparation / 100);
        detail = side + " · 前线  敌方硬度 " + percent(enemy.hardness, 1) + "%"
                + "\n实装攻击 " + fire + (defending ? "  防御 " : "  突破 ") + protection
                + "\n软攻 " + points(own.soft) + "  硬攻 " + points(own.hard)
                + "\n组织度 " + org + "%  兵力 " + strength + "%"
                + "\n主要修正 · 加权平均，非最终结算"
                + "\n组织 " + change(own.readiness) + "  经验 " + change(own.training)
                + "\n地形 " + change(own.terrain) + "  " + (defending ? "河防 " : "渡河 ") + change(own.river)
                + "\n燃油 " + change(own.fuel) + "  " + prep
                + "\n战场宽度 " + change(space)
                + (standard ? "\n装甲承伤 " + change(LandExchange399s26.protection(own.armor, enemy.piercing))
                            + "  组织杀伤 " + change(LandExchange399s26.orgMultiplier(own.armor, enemy.piercing))
                            : "\n按陆战点数估算");
    }
}
