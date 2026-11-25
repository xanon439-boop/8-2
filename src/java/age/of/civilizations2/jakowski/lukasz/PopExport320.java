package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

/** v320：打开统计页时按配置导出一次当前存档的各国人口和经济。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class PopExport320 {
    private PopExport320() {}

    private static boolean exported;
    private static int game;

    static void maybe() {
        try {
            if (!GrowthRules292.exportPopulation() || CFG.game == null || Gdx.files == null) return;
            int g = System.identityHashCode(CFG.game);
            if (exported && game == g) return;
            StringBuilder csv = new StringBuilder("civ,tag,name,provinces,ports,population,economy\n");
            for (int civ = 1; civ < CFG.game.getCivsSize(); civ++) {
                Civilization c = CFG.game.getCiv(civ);
                if (c == null || c.getNumOfProvinces() <= 0) continue;
                csv.append(civ).append(',').append(cell(c.getCivTag())).append(',').append(cell(c.getCivName()))
                        .append(',').append(c.getNumOfProvinces()).append(',').append(NavalRules.countPorts(civ))
                        .append(',').append(c.countPopulation())
                        .append(',').append(c.countEconomy()).append('\n');
            }
            FileHandle f = Gdx.files.external("AoC2_Frontline/population_export.csv");
            f.parent().mkdirs();
            f.writeString(csv.toString(), false, "UTF-8");
            game = g;
            exported = true;
            try {
                SystemEvents.log("已导出各国人口：AoC2_Frontline/population_export.csv");
            } catch (RuntimeException ignored) {
                // 文件已写出，日志失败不重复导出
            }
        } catch (RuntimeException ex) {
            // 外部存储不可写等情况不影响统计页
        }
    }

    private static String cell(String value) {
        if (value == null) return "";
        if (value.indexOf(',') < 0 && value.indexOf('"') < 0 && value.indexOf('\n') < 0 && value.indexOf('\r') < 0) return value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
