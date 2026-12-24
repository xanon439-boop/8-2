"""Run the AI defense JVM scenarios and inspect --keep-smali with --smali."""

import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s19_defense as defense

SMALI = None
JAVA = ROOT / "src/v399s19-gameplay/AllianceDefense399s19.java"

PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;
import java.util.*;

class CFG {
    static Game game;
    static Ideologies_Manager ideologiesManager = new Ideologies_Manager();
}
class Ideologies_Manager { int REBELS_ID = 9; }
class Game_Calendar { static int TURN_ID; }
class AiWarfareConfig399s11 {
    static boolean landEnabled;
    static void ensureLoaded() {}
}
class FrontlineRules {
    static boolean valid(int id) { return id > 0 && CFG.game.civs.containsKey(id); }
}
class CountryControl {
    static boolean human(int id) { return CFG.game.getCiv(id).human; }
}
class PartyRoutes {
    static boolean managedRebel(int id) { return CFG.game.getCiv(id).rebel; }
}
class WarRepair195 {
    static boolean conferenceOpen() { return CFG.game.conference; }
    static boolean pendingTreaty(int wi) { return CFG.game.getWar(wi).pending; }
}
class WarDiplomacyRules {
    static final Map<String,WarDiplomacyRules$WarLedger> LEDGERS = new HashMap<>();
}
class WarDiplomacyRules$WarLedger {
    boolean peaceTriggered;
    final Set<Integer> capitulated = new HashSet<>();
}
class Message { int iFromCivID, iValue; }
class Message_CallToArms extends Message {
    Message_CallToArms(int from, int target) { iFromCivID = from; iValue = target; }
}
class MessageBox_GameData {
    final List<Message> list = new ArrayList<>();
    int getMessagesSize() { return list.size(); }
    Message getMessage(int i) { return list.get(i); }
}
class Civilization_Diplomacy_GameData {
    MessageBox_GameData messageBox = new MessageBox_GameData();
}
class Civilization {
    int alliance, lord, land = 1, ideology;
    boolean player, human, rebel;
    Civilization_Diplomacy_GameData diplomacy = new Civilization_Diplomacy_GameData();
    Civilization(int id) { lord = id; }
    int getPuppetOfCivID() { return lord; }
    int getAllianceID() { return alliance; }
    int getNumOfProvinces() { return land; }
    int getIdeologyID() { return ideology; }
    boolean getControlledByPlayer() { return player; }
    Civilization_Diplomacy_GameData getCivilization_Diplomacy_GameData() { return diplomacy; }
}
class Alliance {
    int[] ids;
    int getCivilization(int i) { return ids[i]; }
    int getCivilizationsSize() { return ids.length; }
}
class WarCiv_GameData {
    int id;
    WarCiv_GameData(int id) { this.id = id; }
    int getCivID() { return id; }
}
class War_GameData {
    String WAR_TAG;
    boolean pending;
    final List<Integer> attackers = new ArrayList<>(), defenders = new ArrayList<>();
    int getDefendersSize() { return defenders.size(); }
    int getAggressorsSize() { return attackers.size(); }
    WarCiv_GameData getAggressorID(int i) { return new WarCiv_GameData(attackers.get(i)); }
    WarCiv_GameData getDefenderID(int i) { return new WarCiv_GameData(defenders.get(i)); }
    boolean getIsAggressor(int id) { return attackers.contains(id); }
    boolean getIsDefender(int id) { return defenders.contains(id); }
}
class Game {
    boolean conference;
    int calls, lookups;
    final Map<Integer,Civilization> civs = new HashMap<>();
    final List<Integer> players = new ArrayList<>();
    final List<War_GameData> wars = new ArrayList<>();
    final Alliance roster = new Alliance();
    final Set<Integer> enemies = new HashSet<>(), guarantees = new HashSet<>();
    final Set<Integer> access = new HashSet<>();
    int truce, pact, defense;
    static int key(int a, int b) { return a * 10000 + b; }
    static int pair(int a, int b) { return key(Math.min(a,b), Math.max(a,b)); }
    Game(int max) {
        for (int i = 1; i <= max; i++) civs.put(i, new Civilization(i));
    }
    Civilization getCiv(int id) { return civs.get(id); }
    int getPlayerID_ByCivID(int id) { return players.indexOf(id); }
    int getWarsSize() { return wars.size(); }
    War_GameData getWar(int i) { return wars.get(i); }
    int getAlliancesSize() { return 2; }
    Alliance getAlliance(int i) { assert i == 1; return roster; }
    void ally(int... ids) {
        roster.ids = ids;
        for (int id : ids) getCiv(id).alliance = 1;
    }
    boolean getCivsAreAllied(int a, int b) {
        return getCiv(a).alliance > 0 && getCiv(a).alliance == getCiv(b).alliance;
    }
    boolean getCivsAtWar(int a, int b) { return enemies.contains(key(a,b)); }
    int getCivTruce(int a, int b) { return pair(a,b) == truce ? 1 : 0; }
    int getCivNonAggressionPact(int a, int b) { return pair(a,b) == pact ? 1 : 0; }
    int getDefensivePact(int a, int b) { return pair(a,b) == defense ? 1 : 0; }
    int getGuarantee(int a, int b) { return guarantees.contains(key(a,b)) ? 1 : 0; }
    int getMilitaryAccess(int a, int b) { return access.contains(key(a,b)) ? 1 : 0; }
    int getWarID(int a, int b) {
        lookups++;
        for (int i = 0; i < wars.size(); i++) {
            War_GameData w = getWar(i);
            if ((w.getIsDefender(a) && w.getIsAggressor(b)) ||
                    (w.getIsAggressor(a) && w.getIsDefender(b))) return i;
        }
        return -1;
    }
    void fight(int a, int b) {
        enemies.add(key(a,b));
        enemies.add(key(b,a));
    }
    War_GameData war(int attacker, int defender) {
        War_GameData w = new War_GameData();
        w.WAR_TAG = "war" + wars.size();
        wars.add(w);
        w.attackers.add(attacker);
        w.defenders.add(defender);
        fight(attacker, defender);
        return w;
    }
}
class DiplomacyManager {
    // Mirror the native roster override and addDefender's all-attacker side effect.
    static void joinAWar(int ai, int defended, int enemy) {
        Game g = CFG.game;
        int wi = g.getWarID(defended, enemy);
        assert wi >= 0 && g.getWar(wi).defenders.get(0) == defended;
        assert g.getWar(wi).attackers.get(0) == enemy;
        assert !g.getCivsAtWar(ai, enemy) && !g.getCivsAtWar(enemy, ai);
        // Game.joinWar calls war_CheckDiplomacy for the primary enemy only.
        g.access.remove(Game.key(ai, enemy));
        g.access.remove(Game.key(enemy, ai));
        g.fight(ai, enemy);
        for (int id : g.roster.ids) {
            if (id == ai || g.getCiv(id).land <= 0 || !g.getCivsAtWar(enemy, id)) continue;
            int selected = g.getWarID(id, enemy);
            if (selected < 0) continue;
            assert wi == selected : "native redirect to another war";
            break;
        }
        War_GameData w = g.getWar(wi);
        assert !w.getIsAggressor(ai) && !w.getIsDefender(ai);
        w.defenders.add(ai);
        for (int other : w.attackers) g.fight(ai, other);
        g.calls++;
    }
}
class Probe {
    static Game g;
    static War_GameData w;
    static Civilization ai;
    static WarDiplomacyRules$WarLedger ledger;
    static void reset() {
        g = CFG.game = new Game(32);
        Game_Calendar.TURN_ID = 0;
        AiWarfareConfig399s11.landEnabled = true;
        w = g.war(1, 2);
        g.ally(2, 3);
        ai = g.getCiv(3);
        WarDiplomacyRules.LEDGERS.clear();
        ledger = new WarDiplomacyRules$WarLedger();
        WarDiplomacyRules.LEDGERS.put(w.WAR_TAG, ledger);
    }
    static void tick(int expected) {
        AllianceDefense399s19.tick();
        assert g.calls == expected : "expected " + expected + ", got " + g.calls;
    }
    static void blocked() {
        tick(0);
        assert !w.getIsDefender(3);
    }
    public static void main(String[] args) {
        reset(); AiWarfareConfig399s11.landEnabled = false; blocked();
        AiWarfareConfig399s11.landEnabled = true; tick(1); tick(1);
        Game_Calendar.TURN_ID++; tick(1);
        reset(); WarDiplomacyRules.LEDGERS.clear(); tick(1);
        assert WarDiplomacyRules.LEDGERS.isEmpty();
        reset(); g.players.addAll(Arrays.asList(1,2,3)); blocked();
        reset(); ai.player = true; blocked();
        reset(); ai.human = true; blocked();
        reset(); ai.lord = 2; blocked();
        reset(); ai.ideology = 9; blocked();
        reset(); ai.rebel = true; blocked();
        reset(); g.conference = true; blocked();
        reset(); w.pending = true; blocked();
        reset(); ledger.peaceTriggered = true; blocked();
        for (int id : new int[]{1,2,3}) {
            reset(); g.getCiv(id).land = 0; blocked();
            reset(); ledger.capitulated.add(id); blocked();
        }
        reset(); g.getCiv(2).alliance = 0; blocked();
        reset(); g.getCiv(2).alliance = 2; blocked();
        reset(); ai.alliance = 0; blocked();
        reset(); g.roster.ids = new int[]{3,4}; blocked();
        reset(); g.roster.ids = new int[]{2,3,-1}; blocked();
        reset(); g.roster.ids = new int[]{2,4}; blocked();
        reset(); w.defenders.clear(); blocked();
        reset(); w.attackers.clear(); blocked();
        reset(); g.enemies.remove(Game.key(1,2)); blocked();
        reset(); g.enemies.remove(Game.key(2,1)); blocked();
        reset(); w.attackers.add(3); blocked();
        reset(); w.defenders.add(3); tick(0);
        reset(); g.getCiv(2).alliance = 0; g.ally(1,3); blocked();
        reset(); g.getCiv(2).alliance = 0; g.ally(4,3); w.defenders.add(4); blocked();

        for (int test = 0; test < 13; test++) {
            reset(); w.attackers.add(4); w.defenders.add(5);
            switch (test) {
                case 0: g.truce = Game.pair(3,4); break;
                case 1: g.pact = Game.pair(3,4); break;
                case 2: g.defense = Game.pair(3,4); break;
                case 3: g.guarantees.add(Game.key(3,4)); break;
                case 4: g.guarantees.add(Game.key(4,3)); break;
                case 5: g.getCiv(4).alliance = 1; break;
                case 6: g.getCiv(4).lord = 3; break;
                case 7: g.enemies.add(Game.key(3,4)); break;
                case 8: g.enemies.add(Game.key(4,3)); break;
                case 9: g.enemies.add(Game.key(3,5)); break;
                case 10: g.enemies.add(Game.key(5,3)); break;
                case 11: g.war(3,4); g.enemies.clear(); g.fight(1,2); break;
                case 12: g.war(3,5); g.enemies.clear(); g.fight(1,2); break;
            }
            blocked();
        }

        for (int key : new int[]{Game.key(3,4), Game.key(4,3), Game.key(3,5), Game.key(5,3)}) {
            reset(); w.attackers.add(4); w.attackers.add(5);
            g.access.add(key); blocked();
            assert g.access.contains(key) && !g.getCivsAtWar(3,1);
            g.access.clear(); Game_Calendar.TURN_ID++; tick(1);
        }
        reset(); w.attackers.add(4);
        g.access.add(Game.key(3,1)); g.access.add(Game.key(1,3)); tick(1);
        assert g.access.isEmpty() && g.getCivsAtWar(3,4);

        reset(); w.attackers.add(4); w.defenders.add(5);
        List<Message> mail = ai.diplomacy.messageBox.list;
        mail.add(new Message_CallToArms(5,4)); blocked(); assert mail.size() == 1;
        mail.set(0, new Message_CallToArms(1,2)); blocked();
        mail.set(0, new Message_CallToArms(6,7)); tick(1);
        assert mail.size() == 1 && g.getCivsAtWar(3,4) && g.getCivsAtWar(4,3);
        assert w.defenders.equals(Arrays.asList(2,5,3)) && w.attackers.equals(Arrays.asList(1,4));

        reset(); g.ally(4,2,3); g.war(1,4).pending = true; blocked();
        g.getCiv(4).land = 0; tick(1);
        reset(); g.ally(4,2,3); g.war(4,1).pending = true; blocked();
        reset(); g.ally(4,3,2); w.defenders.add(4); g.fight(1,4); tick(1);
        reset(); g.ally(3,2,3,4,5); g.players.addAll(Arrays.asList(2,5)); tick(2); tick(2);
        assert w.getIsDefender(3) && w.getIsDefender(4) && !w.getIsDefender(5);
        reset(); g.war(4,2); tick(2); tick(2);
        assert g.getWar(1).getIsDefender(3) && w.getIsDefender(3);

        reset(); int[] roster = new int[24];
        for (int i = 0; i < roster.length; i++) roster[i] = i + 2;
        g.ally(roster); tick(16); Game_Calendar.TURN_ID++; tick(23); tick(23);
        reset(); for (int i = 0; i < 128; i++) g.war(4,5);
        g.wars.remove(0); g.wars.add(w);
        blocked(); Game_Calendar.TURN_ID++; tick(1);
        reset(); tick(1); reset(); tick(1); // different game, same turn, same tag
        CFG.game = null; AllianceDefense399s19.tick();
    }
}
"""


class Defense(unittest.TestCase):
    def test_jvm(self):
        self.assertNotRegex(JAVA.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")
        bins = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
        bins.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
        bins.append(os.environ["PATH"])

        def tool(name):
            return shutil.which(name, path=os.pathsep.join(bins)) or name

        with tempfile.TemporaryDirectory() as tmp:
            probe = Path(tmp) / "Probe.java"
            probe.write_text(PROBE, encoding="utf-8")
            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-d", tmp, JAVA, probe], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", tmp,
                            defense.PKG.replace("/", ".") + ".Probe"], check=True)

    def test_smali(self):
        if not SMALI:
            self.skipTest("provide --smali to check the exported hook")
        root = SMALI / defense.PKG
        source = (root / defense.TARGET).read_text(encoding="utf-8")
        helper = (root / "AllianceDefense399s19.smali").read_text(encoding="utf-8")
        self.assertIn(".method public static tick()V", helper)
        self.assertEqual(helper.count("DiplomacyManager;->joinAWar(III)V"), 1)
        self.assertEqual(helper.count("Game;->getMilitaryAccess(II)I"), 2)
        self.assertNotIn("->setMilitaryAccess(", helper)
        self.assertNotRegex(helper, r"->(?:declareWar|addDefender|addAggressor|setCivRelation|ledger)\w*\(")
        self.assertNotRegex(helper, r"\b[is]put\b")
        self.assertEqual(source.count(defense.HELPER), 1)
        method = defense.METHOD.search(source).group()
        self.assertIn(defense.CLAIM + defense.HOOK, method)
        clean = source.replace(defense.HOOK, "")
        self.assertEqual(defense.patch(clean), source)
        self.assertEqual(defense.patch(source), source)
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp) / defense.PKG / defense.TARGET
            target.parent.mkdir(parents=True)
            for newline in ("\n", "\r\n"):
                target.write_bytes(clean.replace("\n", newline).encode())
                defense.patch_all(Path(tmp))
                self.assertEqual(target.read_bytes(), source.replace("\n", newline).encode())
                with patch.object(Path, "write_bytes", side_effect=AssertionError("rewrote hook")):
                    defense.patch_all(Path(tmp))
        for drift in (method.replace(".registers 5", ".registers 4"),
                      method.replace(defense.CLAIM, ""),
                      method.replace("lastAdvanceTurn", "differentTurn"),
                      method.replace(defense.HOOK, defense.HOOK * 2),
                      method.replace(defense.CLAIM + defense.HOOK, defense.HOOK + defense.CLAIM),
                      method * 2, method + defense.HOOK):
            with self.assertRaises(ValueError):
                defense.patch(source.replace(method, drift))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    options, rest = parser.parse_known_args()
    SMALI = options.smali
    unittest.main(argv=[sys.argv[0]] + rest)
