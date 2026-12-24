"""Check land control using the whole DEX export."""
import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s29_regression import maps, no_river, HERE, JAVA, JAVAC, PACKAGE


def run(jar, gdx):
    with TemporaryDirectory() as folder:
        host, campaign, *sources = maps.map_sources(Path(folder))
        no_river(host)
        src = host.read_text(encoding="utf-8")
        # Drop BOTH fixture implementations so the JVM loads the real settlement methods.
        src = src[:src.index("class WarDiplomacyRules {")] + src[src.index("class ArmyTransit {"):]
        src = src[:src.index("class Game_Action {")] + src[src.index("class Game_Action_CR"):]
        src = src.replace("MapProbe.hit()", "ThreeDayCampaign.hit()")
        src = src.replace("class Province {", """class Province {
    void updateArmy(int n) { men = n; }
    int getLevelOfWatchTower() { return 0; }
    int getLevelOfArmoury() { return 0; }
    int getLevelOfFarm() { return 0; }
    int getLevelOfLibrary() { return 0; }
    int getLevelOfWorkshop() { return 0; }
    boolean getArmyCanRetreat(int c) { return false; }
    void setWasAttacked(int c) {}
    Province_Population getPopulationData() { return new Province_Population(); }
    int getEconomy() { return 1000; }
    void updateProvincePopulationLosses(int c, float f) {}
    void updateProvinceEconomyLosses(int c, float f) {}
    void setCivID(int c, boolean flag) { owner = c; }
""")
        src += """
class MenuManager { void setVisible_InGame_Dices(boolean b) {} }
class SettingsManager { boolean SHOW_BATTLE_RESULTS; }
class Ideologies_Manager { Ideology getIdeology(int i) { return new Ideology(); } }
class Ideology { boolean REVOLUTIONARY; }
class Province_Population { int getPopulation() { return 100000; } }
"""
        src = src.replace("class CFG {", """class CFG {
    static MenuManager menuManager = new MenuManager();
    static SettingsManager settingsManager = new SettingsManager();
    static int PLAYER_TURNID;
    static Ideologies_Manager ideologiesManager = new Ideologies_Manager();
""")
        src = src.replace("class Game {", """class Game {
    boolean getCivsInAlliance(int a, int b) { return a == b; }
    void updateWarStatistics_ConqueredProvinces(int a, int b, int c) {}
    int getActiveProvinceID() { return -1; }
    void updateWarStatistics(int a, int b, int c, int d, int e, int f, int g) {}
""")
        src = src.replace("class Civilization {", """class Civilization {
    int getPuppetOfCivID() { return getCivID(); }
    int getIdeologyID() { return 0; }
    void setFood(int c) {}
""")
        src = src.replace("class MoveUnits_TurnData {", """class MoveUnits_TurnData {
    int getMoveUnits_TotalNumOfUnits() { return u.get(0).men; }
    int getWarFieldWidth() { return 10000; }
""")
        src = src.replace("class Move_Units {", "class Move_Units { void setNumOfUnits(int n) { men = n; }")
        src = src.replace("class Game_Calendar {", "class Game_Calendar { static float LOSSESINWAR = 1, GAME_SPEED = 1;")
        assert "class WarDiplomacyRules " not in src and "class Game_Action " not in src
        host.write_text(src, encoding="utf-8")
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                        "-d", folder, host, campaign, *sources[:-1],
                        HERE / "v399s30/ReclaimProbe.java"], check=True)
        subprocess.run([JAVA, "-ea", "-Xverify:all", "-cp", folder + os.pathsep + cp,
                        PACKAGE + "ReclaimProbe"], check=True, timeout=60)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", required=True)
    parser.add_argument("--gdx", required=True)
    run(**vars(parser.parse_args()))
