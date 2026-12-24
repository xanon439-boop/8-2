#!/usr/bin/env python3
"""生成仅含原生序列化类型与空容器的离线建档用文件。"""

import argparse
import base64
import json
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

GENERATOR = r"""
package age.of.civilizations2.jakowski.lukasz;

import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;

public final class StudioBlankWire {
    private static <T> ArrayList<T> sample(T value) {
        return new ArrayList<>(Collections.singletonList(value));
    }

    private static void write(String dir, String name, Object value) throws Exception {
        try (UTF8ObjectOutputStream out = new UTF8ObjectOutputStream(new FileOutputStream(dir + "/" + name))) {
            out.writeObject(value);
        }
    }

    public static void main(String[] args) throws Exception {
        String dir = args[0];
        Scenario_GameData main = new Scenario_GameData();
        main.lCivsTags = sample((String) null);
        main.lCivsCapitals = sample(-1);
        main.lStartingMoney = sample(main.getStartingMoney());
        main.lHappiness = sample(75);
        main.lTechnologyLevels = sample(1f);
        main.lTechnologyByContinents = sample(new ArrayList<Scenario_GameData_Technology>());
        main.initialCountrySetup = sample(new ScenarioSetup.Data());
        main.setStartingArmyInCapitals(0);
        main.setNeutralArmy(0);
        write(dir, "main", main);

        Scenario_GameData_Province2 owners = new Scenario_GameData_Province2();
        owners.lProvinceOwners = sample(0);
        owners.krOwnersEdited = true;
        write(dir, "_PD", owners);

        Scenario_GameData_Diplomacy2 diplomacy = new Scenario_GameData_Diplomacy2();
        diplomacy.lAlliances = new ArrayList<>();
        diplomacy.lDefensivePacts = new ArrayList<>();
        diplomacy.lGuarantee = new ArrayList<>();
        diplomacy.lMilitaryAccess = new ArrayList<>();
        diplomacy.lPacts = new ArrayList<>();
        diplomacy.lRelations = new ArrayList<>();
        diplomacy.lTruces = new ArrayList<>();
        diplomacy.lVassals = new ArrayList<>();
        write(dir, "_D", diplomacy);
        write(dir, "_W", new Scenario_WastelandProvinces_GameData(new ArrayList<Integer>()));
        write(dir, "_C", new Province_Cores_GameData());
        write(dir, "_A", new Scenario_GameData_Armies());
        write(dir, "_HRE", new HolyRomanEmpire_GameData());
        write(dir, "_Zetvl", new Save_Scenarios_Zetvl());
        write(dir, "_PB", new ProvinceBuffs_GameData());
    }
}
"""
FILES = ("main", "_PD", "_D", "_W", "_C", "_A", "_HRE", "_Zetvl", "_PB")


def generate(game_jar: Path, output: Path, java_home: Path) -> None:
    with TemporaryDirectory(prefix="studio-blank-wire-") as work:
        root = Path(work)
        java = root / "StudioBlankWire.java"
        java.write_text(GENERATOR, encoding="utf-8")
        subprocess.run((java_home / "bin/javac", "-cp", game_jar, "-d", root, java), check=True)
        subprocess.run((java_home / "bin/java", "-cp", str(root) + os.pathsep + str(game_jar),
                        "age.of.civilizations2.jakowski.lukasz.StudioBlankWire", root), check=True)
        records = {"" if name == "main" else name: base64.b64encode((root / name).read_bytes()).decode("ascii")
                   for name in FILES}
    output.write_text(
        "// 由 blank_project.py 生成，内容为原生类型和空容器，无地图或剧本资料。\n"
        "const studioBlankWire = " + json.dumps(records, indent=2, ensure_ascii=True) + ";\n",
        encoding="utf-8")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("game_jar", type=Path)
    parser.add_argument("--jdk", type=Path, default=Path(os.getenv("JAVA_HOME", "/workspace/aoc2-toolchain/temurin-21.0.11+10")))
    parser.add_argument("--output", type=Path, default=Path(__file__).with_name("blank_project.js"))
    args = parser.parse_args()
    generate(args.game_jar.resolve(), args.output, args.jdk)
