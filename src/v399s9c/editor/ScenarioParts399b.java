package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** 一个剧本的一次读取。主档、归属和附表在提交选择之前一起验证，不跨来源找同名文件。 */
final class ScenarioParts399b {
    private final Scenario_WastelandProvinces_GameData waste;
    private final Province_Cores_GameData cores;
    private final Save_Scenarios_Zetvl opening;

    private static <T> T read(String path, boolean internal, Class<T> kind, T absent)
            throws IOException {
        FileHandle file = internal ? Gdx.files.internal(path) : Gdx.files.local(path);
        if (!file.exists()) return absent;
        try {
            Object value = CFG.deserialize(file.readBytes());
            if (!kind.isInstance(value)) throw new IOException("文件类型不匹配");
            return kind.cast(value);
        } catch (IOException | ClassNotFoundException | GdxRuntimeException failure) {
            throw new IOException(path + " 读取失败 · " + failure, failure);
        }
    }

    ScenarioParts399b(String base, boolean internal, int provinces, int civs) throws IOException {
        waste = read(base + "_W", internal, Scenario_WastelandProvinces_GameData.class,
                new Scenario_WastelandProvinces_GameData(new ArrayList<Integer>()));
        if (waste.lWastelandProvincesIDs == null) throw new IOException(base + "_W 缺少地块列表");
        for (Integer pid : waste.lWastelandProvincesIDs) {
            if (pid == null || pid < 0 || pid >= provinces) throw new IOException(base + "_W 无效地块 " + pid);
        }
        cores = read(base + "_C", internal, Province_Cores_GameData.class, new Province_Cores_GameData());
        ScenarioStudioData.validateCores(cores, null, provinces, civs, null);
        opening = read(base + "_Zetvl", internal, Save_Scenarios_Zetvl.class, new Save_Scenarios_Zetvl());
        if (opening.provinceCores == null || opening.provinceCores.size() > provinces) {
            throw new IOException(base + "_Zetvl 开局覆盖长度无效");
        }
        for (int pid = 0; pid < opening.provinceCores.size(); pid++) {
            Province_Core core = opening.provinceCores.get(pid);
            if (core == null) throw new IOException(base + "_Zetvl 缺少地块核心 " + pid);
            for (int i = 0; i < core.getCivsSize(); i++) {
                int civ = core.getCivID(i);
                if (civ < 0 || civ > civs) throw new IOException(base + "_Zetvl 无效文明 " + civ);
                if (core.getCoreType(i) == null) core.setCoreType(i, Province_CoreType.CoreArea);
            }
        }
    }

    private static String base(Game_Scenarios scenarios, int row) {
        String tag = scenarios.getScenarioTag(row);
        return "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/" + tag + "/" + tag;
    }

    /** 旧入口也只从当前选中的那一侧读数据。 */
    static void load(Game_Scenarios scenarios, boolean editor) throws IOException {
        int row = CFG.game.getScenarioID();
        new ScenarioParts399b(base(scenarios, row), scenarios.getScenarioIsInternal(row),
                CFG.game.getProvincesSize(), CFG.game.getCivsSize() - 1).apply(scenarios, editor);
    }

    static void loadCores(Game_Scenarios scenarios, boolean editor) throws IOException {
        int row = CFG.game.getScenarioID();
        Province_Cores_GameData data = read(base(scenarios, row) + "_C", scenarios.getScenarioIsInternal(row),
                Province_Cores_GameData.class, new Province_Cores_GameData());
        ScenarioStudioData.validateCores(data, null, CFG.game.getProvincesSize(), CFG.game.getCivsSize() - 1, null);
        if (editor) editorCores(data);
        CFG.province_Cores_GameData = data;
    }

    private static void editorCores(Province_Cores_GameData data) {
        for (Province_Cores_Provinces_GameData row : data.lProvinces) {
            Province p = CFG.game.getProvince(row.iProvinceID);
            p.buildProvinceCore();
            for (Province_Cores_Civs_GameData entry : row.lCores) {
                CoreBatch400.loadCore(p.getCore(), entry.iCivID, Game_Calendar.TURN_ID, entry.Type);
            }
        }
    }

    void apply(Game_Scenarios scenarios, boolean editor) {
        for (Integer id : waste.lWastelandProvincesIDs) CFG.game.getProvince(id).setWasteland(0);
        CFG.province_Cores_GameData = cores;
        scenarios.buildProvincePopulationAndEconomy(true, editor);
        if (editor) {
            int inferred = 0;
            for (Province_Cores_Provinces_GameData row : cores.lProvinces) {
                if (row.iProvinceID < opening.provinceCores.size()) continue;
                int owner = CFG.game.getProvince(row.iProvinceID).getCivID();
                for (Province_Cores_Civs_GameData entry : row.lCores) {
                    if (entry.Type == null && entry.iCivID != owner) inferred++;
                }
            }
            if (inferred > 0) {
                String message = "旧剧本有 " + inferred + " 条非属主核心未指定类型，按默认核心区载入";
                Gdx.app.log("ScenarioParts399b", message);
                if (CFG.toast != null) CFG.toast.setInView(message);
            }
            editorCores(cores);
            CFG.province_Cores_GameData = cores;
        }
        CFG.scenarioZetvl = opening;
        for (int pid = 0; pid < opening.provinceCores.size(); pid++) {
            CFG.game.getProvince(pid).saveProvinceData.oProvinceCore = opening.provinceCores.get(pid);
        }
        // 延用开局文件按国家、地块、民族分别调整人口的规则。倒序避免零人口移除后跳项。
        if (opening.initPopulations == null || opening.initPopulations.isEmpty()) return;
        for (int id = 0; id < CFG.game.getCivsSize(); id++) {
            Float scale = opening.initPopulations.get(id);
            if (scale == null || scale == 1f) continue;
            Civilization civ = CFG.game.getCiv(id);
            for (int i = 0; i < civ.getNumOfProvinces(); i++) {
                Province_Population pop = CFG.game.getProvince(civ.getProvinceID(i)).getPopulationData();
                for (int j = pop.getNationalitiesSize() - 1; j >= 0; j--) {
                    pop.setPopulationOfCivID(pop.getNational(j).getCivID(), (int) (pop.getPopulationID(j) * scale));
                }
            }
        }
    }

    // 份额表与有效核心列表可以不同，按实际参与分配的条目个数计算。
    static int shareMax(Province_Cores_GameData data, int pid, int civ) {
        for (Province_Cores_Provinces_GameData row : data.lProvinces) {
            if (row.iProvinceID != pid) continue;
            int available = 100;
            for (Province_Cores_Civs_GameData entry : row.lCores) {
                if (entry.iCivID != civ) available--;
            }
            return Math.max(1, available);
        }
        Province p = CFG.game.getProvince(pid);
        int owner = p.getCivID();
        return owner > 0 && owner != civ && p.getCore().getHaveACore(owner) ? 99 : 100;
    }

    // 总和未超额时保留空余份额。超额时其他项按原比例缩小，先固定不足 1% 的项。
    static void updateShare(Province_Cores_Provinces_GameData row, int civ, int percent) {
        List<Province_Cores_Civs_GameData> cores = row.lCores;
        double weight = 0;
        Province_Cores_Civs_GameData target = null;
        for (Province_Cores_Civs_GameData entry : cores) {
            if (entry.iCivID == civ) target = entry;
            else weight += entry.fPercPop;
        }
        if (target == null) throw new IllegalArgumentException("核心国家不存在 " + civ);
        int assigned = Math.max(1, Math.min(percent, 101 - cores.size()));
        target.setPerc(assigned / 100f);
        double free = (100 - assigned) / 100d;
        if (weight <= free) return;
        List<Province_Cores_Civs_GameData> pending = new ArrayList<>(cores);
        pending.remove(target);
        int size;
        do {
            size = pending.size();
            for (int i = size - 1; i >= 0; i--) {
                Province_Cores_Civs_GameData entry = pending.get(i);
                if (entry.fPercPop * free >= weight * .01) continue;
                weight -= entry.fPercPop;
                free -= .01;
                entry.setPerc(.01f);
                pending.remove(i);
            }
        } while (size != pending.size());
        for (Province_Cores_Civs_GameData entry : pending) {
            entry.setPerc((float) (entry.fPercPop * free / weight));
        }
    }

    /** 只有用户主动改人口时才分配新份额。已有份额超出可用总额时，按原比例让出差额。 */
    static void editShare(Province_Cores_GameData data, int pid, int civ, int percent, Province_CoreType type) {
        List<Province_Cores_Provinces_GameData> rows = data.lProvinces;
        for (Province_Cores_Provinces_GameData row : rows) {
            if (row.iProvinceID != pid) continue;
            for (Province_Cores_Civs_GameData entry : row.lCores) {
                if (entry.iCivID == civ) {
                    row.updateCorePercOfPopulation(civ, percent);
                    return;
                }
            }
            row.addCore(civ, percent, type);
            return;
        }
        Province p = CFG.game.getProvince(pid);
        int owner = p.getCivID();
        if (owner > 0 && owner != civ && p.getCore().getHaveACore(owner)) {
            Province_CoreType ownerType = p.getCore().getCoreType(p.getCore().getCivIndex(owner));
            rows.add(new Province_Cores_Provinces_GameData(pid, owner, 100, ownerType));
            data.addCore(pid, civ, percent, type);
        } else {
            rows.add(new Province_Cores_Provinces_GameData(pid, civ, percent, type));
        }
    }
}
