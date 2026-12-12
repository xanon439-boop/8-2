package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.IndustryRules.Job;
import age.of.civilizations2.jakowski.lukasz.IndustryRules.Labor;
import age.of.civilizations2.jakowski.lukasz.IndustryRules.Site;
import java.util.ArrayList;

final class Industry9d {
    static void assign(int civ) {
        Labor labor = IndustryRules.labor(civ);
        double available = labor.factoryBuild + labor.dockBuild + labor.idle;
        double strength = ConstructionCalendar.strength(civ);
        ArrayList<Job> active = new ArrayList<>();
        for (Site site : IndustryRules.controlled(civ)) {
            Job job = site.job;
            if (job == null || job.controller != civ || Industry9c.blocked(site)) continue;
            if (IndustryRules.managed(civ, job)) active.add(job);
            else available -= ConstructionCalendar.factoryCrew(civ, strength, job);
        }
        // 保留队列余数顺序和每单至少一工的规则。收尾工程按剩余工时留人，余量再分。
        while (!active.isEmpty()) {
            int count = active.size();
            int budget = (int) Math.ceil(Math.max(0, available) - 1e-7);
            for (int i = 0; i < count; ++i) {
                Job job = active.get(i);
                job.workers = Math.max(1, budget / count + (i < budget % count ? 1 : 0));
                double crew = ConstructionCalendar.factoryCrew(civ, strength, job);
                if (crew + 1e-7 < job.workers && available > 0) {
                    job.workers = Math.max(1, (int) Math.ceil(crew - 1e-7));
                    available -= crew;
                    active.remove(i);
                    break;
                }
            }
            if (active.size() == count) break;
        }
    }
}
