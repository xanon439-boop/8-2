"""Compare map taps on exported s24 and s25 classes. Use gdx.jar from the sim lib directory."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s25_tap as tap

ARGS = None
PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

// Redirect only the fixture's named static calls in temporary copies of the
// exported classes. The production branch instructions and fields stay intact.
class TapHost implements Opcodes {
    public static void main(String[] args) throws Exception {
        String pkg = "age/of/civilizations2/jakowski/lukasz/";
        ClassNode host = new ClassNode();
        new ClassReader(pkg+"TapProbe").accept(host, 0);
        Set<String> mocks = new HashSet<String>();
        for (MethodNode m: host.methods) mocks.add(m.name + m.desc);
        for (String name: Arrays.asList("FieldTouch", "Army378", "DragGate", "Touch304",
                "SlotStrip", "ArmyDesk", "Vol343$Units", "BlankTap399s25")) {
            if (args[1].equals("24") && name.equals("BlankTap399s25")) continue;
            ClassNode node = new ClassNode();
            new ClassReader(pkg+name).accept(node, 0);
            for (MethodNode m: node.methods) for (AbstractInsnNode i: m.instructions) {
                if (i.getOpcode() != INVOKESTATIC) continue;
                MethodInsnNode call = (MethodInsnNode)i;
                if (!call.owner.startsWith(pkg)) continue;
                String key = call.owner.substring(pkg.length()) + "_" + call.name;
                if (mocks.contains(key + call.desc)) {
                    call.owner = host.name;
                    call.name = key;
                }
            }
            ClassWriter out = new ClassWriter(0);
            node.accept(out);
            Files.write(Paths.get(args[0], node.name + ".class"), out.toByteArray());
        }
    }
}

class SeaMap { int origin; boolean pickingPort; }

class Map_Scale {
    static boolean scaling;
    boolean getScaleMode() { return scaling; }
    float getCurrentScale() { return 2.0f; }
}

class AoCMap {
    final Map_Scale scale = new Map_Scale();
    Map_Scale getMapScale() { return scale; }
}

class CFG {
    static AoCMap map = new AoCMap();
    static int PADDING = 12;
    static boolean brushTool, chooseProvinceMode, regroupArmyMode, migrateMode;
    static float DENSITY = 1.0f;
    static int TEXT_HEIGHT = 20;
    static Game game;
    static Toast toast;
    static void setRender_3(boolean refresh) {}
}

public class TapProbe {
    static String hit;
    static boolean handled, held;
    static int confirmed;
    static boolean FieldTouch_context() { return true; }
    static boolean FieldTouch_permitted() { return true; }
    static void FieldTouch_remember() { FieldTouch.desk = ArmyDesk.panel; }
    static int FieldTouch_point() { return 123; }
    static void FieldTouch_note(String msg) {}
    static void FieldTouch_command() { held = true; }
    static boolean Army378_owns() { return true; }
    static boolean DivisionTouch_inputReady() { return true; }
    static boolean SeaAreas_active() { return false; }
    static boolean SeaMap_sea(int p) { return false; }
    static boolean ResourceMap_active() { return false; }
    static boolean Vol343_active() { return false; }
    static boolean Vol343_allowed(Object u) { return true; }
    static boolean FrontlineRules_visible(int p) { return true; }
    static Province FrontlineRules_province(int p) { return null; }
    static List DivisionMap_located(int c, int p) { return null; }
    static void LandMarch_confirm(int p) { confirmed++; }
    static boolean FrontStatus_restoreMove() { return false; }
    static boolean ArmyAllocation_mapTap(int x, int y) { return false; }
    static boolean MapUX397p_mapTap(int x, int y) { return hit("map"); }
    static boolean DivisionStackPopup_tap(int x, int y) { return hit("stack"); }
    static boolean FieldTouch_frontTap(int x, int y) { return hit("front"); }
    static boolean CampaignOps_battleTap(int x, int y) { return hit("battle"); }
    static boolean FieldTouch_selectCounter(int x, int y, Runnable back) { return hit("counter"); }
    static boolean LandPlanTouch273_tapSpecialPlan(int x, int y) { return hit("special"); }
    static void ScenarioBrush_pinch() {}
    static void LineDrag_cancel() {}
    static boolean suppress;
    static final List<String> calls = new ArrayList<String>();
    static boolean MapPinch385_suppressMapTap() { return suppress; }
    static boolean OccMap340_active() { return hit.equals("occupied"); }
    static boolean NavalPressureMap_hit(int x, int y) { return marker("naval", x, y, 1); }
    static boolean Desk348_tap(Game game, int x, int y) { return marker("occupied", x, y, 2); }
    static boolean HubSupply_tap(int x, int y) { return marker("hub", x, y, 1); }
    static boolean FleetOverlay_tap(int x, int y) { return marker("fleet", x, y, 2); }
    static boolean SeaMap_tap(int x, int y, int mx, int my) {
        assert x/2 == mx && y/2 == my;
        return marker("sea", x, y, 1);
    }
    static boolean FrontRoster_tap(int x, int y) { return marker("roster", x, y, 1); }
    static boolean DivisionTouch_pickMapPoint(int x, int y) { return marker("point", x, y, 2); }
    static boolean marker(String name, int x, int y, int scale) {
        assert x == FieldTouch.x/scale && y == FieldTouch.y/scale : name;
        calls.add(name);
        return hit(name);
    }

    static boolean hit(String name) {
        if (!name.equals(hit)) return false;
        handled = true;
        return true;
    }

    static Field field(Class<?> c, String name) throws Exception {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    static void begin() throws Exception {
        calls.clear();
        DivisionTouch.handledMapTap = false;
        hit = "";
        handled = held = false;
        confirmed = 0;
        FieldTouch.clear();
        FieldTouch.tracking = true;
        FieldTouch.moved = false;
        FieldTouch.desk = ArmyDesk.panel = new DivisionUi.Panel();
        ArmyDesk.slot = 4L;
        Army378.bn = 1;
        field(Army378.class, "owner").set(null, ArmyDesk.panel);
        field(Army378.class, "slot").setLong(null, ArmyDesk.slot);
        field(Army378.class, "turn").setInt(null, Game_Calendar.TURN_ID);
        field(Army378.class, "published").setBoolean(null, true);
        field(Touch304.class, "pendingTarget").setInt(null, -1);
        Tilt381.point(0, 0);
        FieldTouch.began = System.nanoTime();
    }

    static boolean release() {
        return FieldTouch.up(0, 0);
    }

    // Set exactly one guard at a time. Marker objects only need identity.
    static void exclude(Class<?> owner, String name, Object value) throws Exception {
        begin();
        Field flag = field(owner, name);
        Object previous = flag.get(null);
        if (value == null) {
            Class<?> allocator = Class.forName("sun.misc.Unsafe");
            Object instance = field(allocator, "theUnsafe").get(null);
            value = allocator.getMethod("allocateInstance", Class.class).invoke(instance, flag.getType());
        }
        flag.set(null, value);
        assert !release() && ArmyDesk.panel != null : owner + "." + name;
        flag.set(null, previous);
    }

    // The ordinary map dispatch occurs after FieldTouch.up on s24. The s25
    // command bar consumes the release and must dispatch those hits itself.
    static void downstream() throws Exception {
        List<String> order = Arrays.asList("naval", "occupied", "hub", "fleet", "sea", "roster", "point");
        for (String marker: order) for (boolean selected: new boolean[]{false, true}) {
            begin();
            hit = marker;
            if (selected) FieldTouch.units.add(7L);
            assert FieldTouch.up(201, 107) && handled && ArmyDesk.panel != null : marker;
            assert calls.equals(marker.equals("occupied") ? Collections.singletonList(marker)
                    : order.subList(0, order.indexOf(marker)+1)) : calls;
            assert DivisionTouch.handledMapTap == Arrays.asList("occupied", "hub", "fleet").contains(marker);
            assert confirmed == 0 && field(Touch304.class, "pendingTarget").getInt(null) == -1;
        }
        begin();
        suppress = true;
        assert release() && ArmyDesk.panel != null && calls.isEmpty();
        suppress = false;
        begin();
        Map_Scale.scaling = true;
        assert release() && ArmyDesk.panel != null && calls.isEmpty();
        Map_Scale.scaling = false;
    }

    public static void main(String[] args) throws Exception {
        boolean patched = args[0].equals("25");
        if (patched) downstream();
        for (boolean selected: new boolean[]{false, true}) {
            begin();
            BattlePlans.Plan plan = ArmyDesk.line = new BattlePlans.Plan();
            plan.enabled = true;
            if (selected) FieldTouch.units.add(7L);
            assert release() == (selected || patched);
            assert (ArmyDesk.panel == null) == patched;
            assert plan.enabled && confirmed == 0;
            assert field(Touch304.class, "pendingTarget").getInt(null) == (selected && !patched ? 123 : -1);
        }
        for (String marker: Arrays.asList("map", "stack", "front", "battle", "counter", "special")) {
            begin();
            hit = marker;
            if (patched) FieldTouch.units.add(7L);
            assert release() && handled && ArmyDesk.panel != null : marker;
        }
        begin();
        FieldTouch.units.add(7L);
        FieldTouch.armyTarget = true;
        assert release() && confirmed == 1 && ArmyDesk.panel != null;
        begin();
        Tilt381.point(200, 0);
        FieldTouch.move(200, 0);
        Tilt381.point(0, 0);
        assert !release() && FieldTouch.moved && ArmyDesk.panel != null;
        begin();
        FieldTouch.began -= 500000000L;
        assert release() && held && ArmyDesk.panel != null;
        begin();
        FieldTouch.boxing = true;
        assert release() && FieldTouch.boxReady && ArmyDesk.panel != null;
        for (int mode=1; mode<=6; mode++) {
            begin();
            ArmyDesk.mode = mode;
            assert !release() && ArmyDesk.panel != null : mode;
            ArmyDesk.mode = 0;
        }
        for (String flag: Arrays.asList("pinch", "swallowed", "armyTarget"))
            exclude(FieldTouch.class, flag, true);
        for (String flag: Arrays.asList("brushTool", "chooseProvinceMode", "regroupArmyMode", "migrateMode"))
            exclude(CFG.class, flag, true);
        exclude(Army378.class, "published", false);
        exclude(Army378.class, "turn", Game_Calendar.TURN_ID+1);
        exclude(ArmyDesk.class, "roster", true);
        exclude(ArmyDesk.class, "idle", true);
        exclude(ArmyDesk.class, "slot", 0L);
        exclude(BattlePlans.class, "picking", 1);
        exclude(DivisionUi.class, "picking", true);
        exclude(DivisionUi.class, "eventPicking", null);
        exclude(FieldTouch.class, "editor", null);
        exclude(FieldTouch.class, "sea", null);
        exclude(SeaAreas.class, "targeting", true);
        exclude(ArmyAllocation.class, "pending", null);
        exclude(BattleDesk397p.class, "picking", null);
        exclude(FrontStatus.class, "move", null);
        exclude(LineDrag.class, "source", null);
        begin();
        FieldTouch.desk = ArmyDesk.panel = null;
        FieldTouch.units.add(7L);
        assert release() && field(Touch304.class, "pendingTarget").getInt(null) == 123;
        FieldTouch.tracking = true;
        FieldTouch.began = System.nanoTime();
        assert release() && confirmed == 1;
        System.out.println("s" + args[0] + " tap dispatch passed");
    }
}
"""


class MapTap(unittest.TestCase):
    def setUp(self):
        if ARGS is None:
            self.skipTest("Provide the s24/s25 smali and exported jars")

    def test_patch(self):
        relative = Path(tap.PKG) / "FieldTouch.smali"
        old = (ARGS.baseline / relative).read_text(encoding="utf-8")
        new = (ARGS.smali / relative).read_text(encoding="utf-8")
        self.assertEqual(tap.restore("FieldTouch", new), old)
        self.assertEqual(new.count("BlankTap399s25;->eligible()Z"), 1)
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / relative
            path.parent.mkdir(parents=True)
            for newline in ("\n", "\r\n"):
                path.write_bytes(old.replace("\n", newline).encode())
                expected = new.replace("\n", newline).encode()
                tap.patch_all(Path(tmp))
                self.assertEqual(path.read_bytes(), expected)
                tap.patch_all(path.parent)
                self.assertEqual(path.read_bytes(), expected)
            for drift in (old + "# drift", new + "# drift",
                          new.replace("if-nez v0, :consumed_25", "if-eqz v0, :consumed_25"),
                          new.replace("if-eqz v10, :ordinary_25", "if-nez v10, :ordinary_25"),
                          new.replace("if-nez v10, :cond_165", "if-nez v10, :cond_214"),
                          new.replace(tap.HEADER + "13", tap.HEADER + "12")):
                path.write_bytes(drift.encode())
                with self.assertRaises(ValueError):
                    tap.patch_all(Path(tmp))
                self.assertEqual(path.read_bytes(), drift.encode())

    def test_export(self):
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        javac = shutil.which("javac", path=str(jdk)) or "javac"
        java = shutil.which("java", path=str(jdk)) or "java"
        pkg = tap.PKG.replace("/", ".")
        for version, jar in (("24", ARGS.baseline_jar), ("25", ARGS.jar)):
            with self.subTest(version=version), tempfile.TemporaryDirectory() as tmp:
                src = Path(tmp) / "TapProbe.java"
                src.write_text(PROBE, encoding="utf-8")
                libs = [jar, ARGS.gdx, ARGS.gdx.with_name("asm.jar"), ARGS.gdx.with_name("asm-tree.jar")]
                cp = os.pathsep.join([tmp, *map(str, libs)])
                subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                                "-d", tmp, src], check=True, timeout=60)
                subprocess.run([java, "-cp", cp, pkg + ".TapHost", tmp, version], check=True, timeout=60)
                subprocess.run([java, "-Xverify:all", "-ea", "-cp", cp, pkg + ".TapProbe", version],
                               check=True, timeout=60)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline", "smali", "baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
