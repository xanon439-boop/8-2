package age.of.civilizations2.jakowski.lukasz;

import java.util.Calendar;
import age.of.civilizations2.jakowski.lukasz.IndustryRules.Job;
import age.of.civilizations2.jakowski.lukasz.IndustryRules.Site;

/** 工单与厂址共用的容量、队列和日期口径。 */
final class Industry9c {
    static boolean blocked(Site site) {
        return site.job.kind < 2 && site.factories.size() >= site.slots;
    }

    // 数量事件从末尾删厂。保留未被删除的改造目标，删除前方工厂时同步下标。
    static void beforeRemove(Site site, int index) {
        Job job = site.job;
        if (job != null && job.kind >= 2) {
            if (job.convertIndex == index) IndustryRules.cancel(site.province);
            else if (job.convertIndex > index) --job.convertIndex;
        }
    }

    static String timing(ConstructionRows.Site row, int kind) {
        return timing(IndustryRules.site(row.provinceId), kind);
    }

    static String timing(Site site, int kind) {
        Job job = site.job;
        int civ = site.controller;
        double crew;
        if (job == null) {
            if (kind < 2 && site.factories.size() >= site.slots) return "工业槽位已满";
            crew = Math.min(5.0, IndustryRules.freeWorkers(civ));
            if (crew < 0.9999999) return "等待空闲民工";
            job = new Job(kind, civ, 5, 0L);
        } else {
            if (blocked(site)) return "工业槽位已满，施工暂停，扩槽后恢复";
            if (job.kind != kind) return "本省已有在建工程";
            if (job.controller != civ) return "控制权已变更，施工暂停";
            crew = IndustryRules.labor(civ).factoryBuild;
            double strength = ConstructionCalendar.strength(civ);
            for (Site other : IndustryRules.controlled(civ)) {
                Job earlier = other.job;
                if (earlier != null && earlier.controller == civ && earlier.order < job.order && !blocked(other))
                    crew -= ConstructionCalendar.factoryCrew(civ, strength, earlier);
            }
            crew = Math.min(crew, job.workers);
        }
        if (crew <= 1.0e-9) return "等待空闲民工";
        double rate = ConstructionCalendar.output(civ, ConstructionCalendar.strength(civ), crew);
        rate = ConstructionCalendar.adjustFactoryOutput(rate, job);
        if (rate <= 0) return "施工效率为零，施工暂停";
        double left = ConstructionCalendar.required(job) - job.progress;
        int turns = Math.max(0, (int) Math.ceil((left - 1.0e-9) / rate));
        Calendar date = ResearchSettlement.displayDate(turns);
        return IndustryRules.fmt(crew) + " 民工预计 " + turns + " 回合（" + 3L * turns + " 天）· "
            + date.get(Calendar.YEAR) + "-" + (date.get(Calendar.MONTH) + 1) + "-" + date.get(Calendar.DAY_OF_MONTH);
    }
}
