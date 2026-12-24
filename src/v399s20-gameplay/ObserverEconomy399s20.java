package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Snapshot only. The normal industry, equipment and trade screens may settle or repair records. */
final class ObserverEconomy399s20 {
    private ObserverEconomy399s20() {}

    static void rows(int civ, int tab, List<String> rows) {
        if (tab != 3 && tab != 4) return;
        Civilization c = CFG.game != null && civ > 0 && civ < CFG.game.getCivsSize()
                ? CFG.game.getCiv(civ) : null;
        if (c == null || c.civGameData == null) {
            rows.add("国家资料未记录");
            return;
        }
        Save_Civ_GameData d = c.civGameData;
        IndustryRules$Country industry = d.industry;
        // The owner of a site's original save record may no longer control the province.
        Map<?, ?> source = IndustryRules.indexedGame == CFG.game ? IndustryRules.INDEX
                : industry == null ? null : industry.sites;
        Map<Integer, IndustryRules$Site> sites = new TreeMap<>();
        if (source != null) {
            for (Object value : source.values()) {
                if (!(value instanceof IndustryRules$Site)) continue;
                IndustryRules$Site site = (IndustryRules$Site) value;
                if (site.controller == civ) sites.put(site.province, site);
            }
        }
        if (tab == 3) {
            economy(c, d, industry, rows);
            construction(d, industry, sites, rows);
            trade(industry, rows);
            provinces(c, sites, rows);
        } else {
            production(industry, rows);
            lines(industry, sites, rows);
        }
    }

    private static String number(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "未记录";
        double rounded = Math.round(v * 100) / 100.0;
        return rounded == (long) rounded ? Long.toString((long) rounded) : Double.toString(rounded);
    }

    private static String at(double[] values, int i) {
        return values == null || i >= values.length ? "未记录" : number(values[i]);
    }

    private static String at(int[] values, int i) {
        return values == null || i >= values.length ? "未记录" : Integer.toString(values[i]);
    }

    static String label(String[] names, int i) {
        String name = names != null && i >= 0 && i < names.length ? names[i] : null;
        return name == null || name.isEmpty() ? "未知编号 " + i : name;
    }

    static String place(int id) {
        Game game = CFG.game;
        Province p = game != null && id >= 0 && id < game.getProvincesSize() ? game.getProvince(id) : null;
        String name = p == null ? null : p.getName();
        return (name == null || name.isEmpty() ? "省份" : name) + " #" + id;
    }

    private static void economy(Civilization c, Save_Civ_GameData d, IndustryRules$Country x, List<String> rows) {
        rows.add("【经济与收支】");
        rows.add("经济法案记录 " + label(EconomyRules.NAMES, d.iEconomyLaw) + " · 人力记录 " + d.iManPower);
        // This ruleset disables spendable money. Keep legacy accounting figures explicitly labelled.
        rows.add("原版账面记录（货币已停用）");
        rows.add("国库 " + d.iMoney + " · 预算 " + c.iBudget);
        rows.add("税收 " + c.iIncomeTaxation + " · 生产收入 " + c.iIncomeProduction);
        rows.add("行政支出 " + c.iAdministrationCosts + " · 军费 " + c.iMilitaryUpkeep_Total);
        if (d.lLoansTaken != null) {
            for (Object item : d.lLoansTaken) {
                if (!(item instanceof Loan_GameData)) continue;
                Loan_GameData loan = (Loan_GameData) item;
                rows.add("贷款每回合偿还 " + loan.iGoldPerTurn + " · 余 " + loan.iTurnsLeft + " 回合");
            }
        }
        if (x == null) {
            rows.add("工业资料未记录");
            return;
        }
        rows.add("贸易法 " + label(Law341.TRADE, x.tradeLaw341) + " · 占领法 " + label(Law341.OCC, x.occLaw341));
        rows.add("自动建设 · 民工" + (x.autoCivil ? "开" : "关") + " · 军工" + (x.autoMilitary ? "开" : "关"));
        rows.add("建设投入 " + number(x.lastBuild) + " · 维修投入 " + number(x.lastRepair)
                + " · 维修占比 " + number(100 * x.repairShare) + "%");
        rows.add("炼油厂 " + x.refinery340 + " · 船坞 " + (x.persistedNaval == null ? "未记录" : x.persistedNaval.dockyards));
    }

    private static String building(ConstructionType type) {
        if (type == ConstructionType.ARMOURY) return "军械库";
        if (type == ConstructionType.BUNKER) return "地堡";
        if (type == ConstructionType.FARM) return "农场";
        if (type == ConstructionType.FORT) return "堡垒";
        if (type == ConstructionType.LIBRARY) return "图书馆";
        if (type == ConstructionType.NUCLEAR_REACTOR) return "核反应堆";
        if (type == ConstructionType.PORT) return "港口";
        if (type == ConstructionType.SUPPLY) return "补给中心";
        if (type == ConstructionType.TOWER) return "瞭望塔";
        if (type == ConstructionType.WORKSHOP) return "工坊";
        if (type == ConstructionType.FUEL_TANK) return "储油罐";
        return "未知建筑";
    }

    private static void construction(Save_Civ_GameData d, IndustryRules$Country x,
                                     Map<Integer, IndustryRules$Site> sites, List<String> rows) {
        rows.add("【建设队列】");
        int start = rows.size();
        for (IndustryRules$Site s : sites.values()) {
            IndustryRules$Job job = s.job;
            if (job == null) continue;
            double required = job.kind >= 0 && job.kind < IndustryRules.JOBS.length
                    ? ConstructionCalendar.required(job) : job.requiredWork;
            rows.add("工单 " + job.order + " · " + place(s.province) + " · " + label(IndustryRules.JOBS, job.kind)
                    + " · 民工 " + job.workers + " · 进度 " + number(job.progress) + "/"
                    + (required > 0 ? number(required) : "未记录"));
        }
        if (d.lConstructions != null) {
            for (Object item : d.lConstructions) {
                if (!(item instanceof Construction_GameData)) continue;
                Construction_GameData job = (Construction_GameData) item;
                Object progress = x == null || x.nativeBuilds == null ? null : x.nativeBuilds.get(job);
                rows.add(place(job.iProvinceID) + " · " + building(job.constructionType)
                        + " · 余 " + job.iNumOfTurnsLeft + " 回合"
                        + (progress instanceof NativeBuildRules$Progress
                        ? " · 民工 " + number(((NativeBuildRules$Progress) progress).assigned) : ""));
            }
        }
        if (x != null && x.refineryQueue340 > 0) {
            rows.add("炼油厂排队 " + x.refineryQueue340 + " · 进度 " + x.refineryProgress340 + "/10");
        }
        NavalRules$SavedState navy = x == null ? null : x.persistedNaval;
        if (navy != null && navy.dockDue > 0) {
            rows.add("船坞扩建 · 计划回合 " + navy.dockDue);
        }
        if (navy != null && navy.dockProjects != null) {
            for (Object key : navy.dockProjects.keySet()) {
                if (!(key instanceof Integer)) continue;
                Object work = navy.dockWork == null ? null : navy.dockWork.get(key);
                rows.add(place((Integer) key) + " · 船坞扩建"
                        + (navy.dockPaused != null && navy.dockPaused.contains(key) ? "（暂停）" : "")
                        + (work instanceof Number ? " · 剩余工作量 " + number(((Number) work).doubleValue())
                        : " · 余 " + navy.dockProjects.get(key) + " 施工回合"));
            }
        }
        if (start == rows.size()) rows.add("暂无建设记录");
    }

    private static void provinces(Civilization c, Map<Integer, IndustryRules$Site> sites, List<String> rows) {
        rows.add("【省份与工厂】");
        // Keep provinces with no industrial site visible too.
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            int id = c.getProvinceID(i);
            if (id >= 0 && !sites.containsKey(id)) sites.put(id, null);
        }
        int civil = 0, military = 0, damaged = 0;
        int first = rows.size();
        for (Map.Entry<Integer, IndustryRules$Site> entry : sites.entrySet()) {
            int id = entry.getKey();
            IndustryRules$Site site = entry.getValue();
            int a = 0, b = 0, loss = 0;
            if (site != null && site.factories != null) {
                for (Object item : site.factories) {
                    if (!(item instanceof IndustryRules$Factory)) continue;
                    IndustryRules$Factory f = (IndustryRules$Factory) item;
                    if (f.military) b++;
                    else a++;
                    if (f.health < 0.999999999) loss++;
                }
            }
            civil += a;
            military += b;
            damaged += loss;
            Province p = id >= 0 && id < CFG.game.getProvincesSize() ? CFG.game.getProvince(id) : null;
            rows.add(place(id) + (site == null ? " · 无工厂记录" : " · 民工 " + a + " · 军工 " + b
                    + " · 受损 " + loss + " · 槽位 " + site.slots)
                    + (p == null || p.saveProvinceData == null ? "" : " · 经济 " + p.saveProvinceData.iEconomy)
                    + (p == null ? "" : " · 税收 " + number(p.iIncome_Taxation)
                    + " · 生产 " + number(p.iIncome_Production) + " · 行政 " + number(p.iAdministrationCost)));
        }
        rows.add(first, sites.isEmpty() ? "暂无省份与工厂记录" : "民工 " + civil + " · 军工 " + military + " · 受损 " + damaged);
    }

    private static void trade(IndustryRules$Country x, List<String> rows) {
        rows.add("【资源与贸易】");
        if (x == null) {
            rows.add("资源与贸易未记录");
            return;
        }
        CampaignTrade$Result result = x.materialResult;
        if (result == null) rows.add("贸易结算未记录");
        else rows.add("第 " + result.turn + " 回合 · 进口占用民工 " + result.importFactories
                + " · 出口获得民工 " + result.exportFactories + (result.broken ? " · 结算异常" : ""));
        for (int i = 0; i < CampaignTrade.NAMES.length; i++) {
            rows.add(CampaignTrade.NAMES[i] + " · 库存 " + at(x.materialStock148, i)
                    + " · 目标 " + at(x.materialStockTargets148, i)
                    + (result == null ? "" : " · 国内产出 " + at(result.domestic, i) + " · 需求 " + at(result.demand, i)
                    + " · 进口 " + at(result.imports, i) + " · 出口 " + at(result.exports, i)));
        }
        rows.add("【进口订单与到货】");
        int start = rows.size();
        Map<String, String> suppliers = new HashMap<>();
        for (int id = 1; id < CFG.game.getCivsSize(); id++) {
            Civilization country = CFG.game.getCiv(id);
            Save_Civ_GameData d = country == null ? null : country.civGameData;
            if (d == null || d.industry == null || d.industry.tradeIdentity == null) continue;
            suppliers.put(d.industry.tradeIdentity, d.sCivName == null || d.sCivName.isEmpty()
                    ? "国家 #" + id : d.sCivName);
        }
        partners(x, x.materialOrders, suppliers, true, rows);
        if (result != null) partners(x, result.deliveries, suppliers, false, rows);
        if (rows.size() == start) rows.add("暂无订单或到货记录");
    }

    private static void partners(IndustryRules$Country x, Map<?, ?> data, Map<String, String> suppliers,
                                 boolean orders, List<String> rows) {
        if (data == null) return;
        for (Map.Entry<?, ?> entry : data.entrySet()) {
            if (!(entry.getValue() instanceof int[])) continue;
            Object key = entry.getKey();
            if (!(key instanceof String)) continue;
            Object name = suppliers.get(key);
            if (name == null && x.materialOrderNames != null) name = x.materialOrderNames.get(key);
            if (name == null) name = ((String) key).startsWith("贸易/") ? "未知供应国" : key;
            int[] values = (int[]) entry.getValue();
            for (int i = 0; i < values.length; i++) {
                if (values[i] == 0) continue;
                boolean priority = orders && x.materialPriority != null && x.materialPriority.contains(key + "/" + i);
                rows.add((orders ? "订单 " : "到货 ") + name
                        + " · " + label(CampaignTrade.NAMES, i) + " " + Math.abs((long) values[i])
                        + (orders ? " 批" : " 份") + (priority ? " · 优先" : "")
                        + (orders && (x.materialPaused || values[i] < 0) ? " · 暂停" : ""));
            }
        }
    }

    private static void production(IndustryRules$Country x, List<String> rows) {
        rows.add("【生产与库存】");
        if (x == null) {
            rows.add("生产与库存未记录");
            return;
        }
        rows.add("自动分配" + (x.autoEquipment ? "开" : "关") + " · 上次产量 " + number(x.lastOutput)
                + " · 战损 " + number(x.lastLostGear) + " · 缴获 " + number(x.lastCaptured));
        StringBuilder priority = new StringBuilder("分配优先级");
        if (x.equipmentPriority == null || x.equipmentPriority.length == 0) priority.append(" 未记录");
        else for (int i = 0; i < x.equipmentPriority.length; i++) {
            priority.append(" ").append(i + 1).append(".").append(label(Equipment.PRIORITY_NAMES, x.equipmentPriority[i]));
        }
        rows.add(priority.toString());
        for (int i = 0; i < Equipment.NAMES.length; i++) {
            rows.add(Equipment.NAMES[i] + " · 库存 " + (i == Equipment.SUPPLY ? number(x.stock) : at(x.equipmentStock, i))
                    + " · 产量 " + at(x.equipmentOutput, i));
        }
        rows.add("【步兵装备分型】");
        for (int i = 0; i < Rifles350.NAMES.length; i++) {
            rows.add(Rifles350.NAMES[i] + " · 库存 " + at(x.rifleStock350, i) + " · 产量 " + at(x.rifleOutput350, i));
        }
        rows.add("【补给与燃油】");
        rows.add("野战补给 " + number(x.fieldSupplies234) + " · 燃油储备 " + number(x.stock));
        FuelLogistics$Usage fuel = x.fuel230;
        rows.add(fuel == null ? "燃油用量未记录" : "第 " + fuel.turn + " 回合 · 需求 " + number(fuel.wanted)
                + " · 供给 " + number(fuel.supplied) + (fuel.blocked235 ? " · 受阻" : ""));
        if (x.materialResult != null) rows.add("结算时油库容量 " + x.materialResult.fuelCapacity);
    }

    private static void lines(IndustryRules$Country x, Map<Integer, IndustryRules$Site> sites, List<String> rows) {
        rows.add("【军工生产线】");
        int start = rows.size();
        for (IndustryRules$Site s : sites.values()) {
            if (s.factories == null) continue;
            int index = 0;
            for (Object item : s.factories) {
                index++;
                if (!(item instanceof IndustryRules$Factory)) continue;
                IndustryRules$Factory f = (IndustryRules$Factory) item;
                if (!f.military) continue;
                String product = f.product < 0 ? "空闲" : label(Equipment.NAMES, f.product);
                if (f.product == 0) {
                    int model = f.rifleLine350 == 0 && x != null ? Math.max(1, x.rifleBase350) : f.rifleLine350;
                    if (model > 0) product = label(Rifles350.NAMES, model - 1);
                }
                if (s.job != null && s.job.kind >= 2 && s.job.convertIndex == index - 1) product = "改建中";
                rows.add(place(s.province) + " · 工厂 " + index + " · " + product
                        + " · 效率 " + number(f.efficiency * 100) + "% · 完整度 " + number(f.health * 100) + "%");
            }
        }
        if (start == rows.size()) rows.add("暂无军工生产线记录");
    }
}
