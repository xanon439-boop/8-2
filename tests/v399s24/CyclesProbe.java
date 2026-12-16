package age.of.civilizations2.jakowski.lukasz;

import java.io.InputStream;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.jar.JarFile;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.*;

// JDK 17 test harness only. Copy whole method bodies, omitting unrelated
// classes' initialization and the Android application lifecycle.
public class CyclesProbe implements Opcodes {
    static final String PKG = "age/of/civilizations2/jakowski/lukasz/";

    static void copy(JarFile jar, String owner, final String name, final ClassWriter out)
            throws Exception {
        try (InputStream in = jar.getInputStream(jar.getJarEntry(PKG + owner + ".class"))) {
            new ClassReader(in).accept(new ClassVisitor(ASM9) {
                public MethodVisitor visitMethod(int flags, String n, String desc,
                                                 String signature, String[] exceptions) {
                    if (!n.equals(name)) return null;
                    // Accessors keep their original receiver in slot zero.
                    if (!desc.equals("()V"))
                        return out.visitMethod(ACC_PUBLIC | ACC_STATIC, n,
                                "(L" + PKG + owner + ";" + desc.substring(1), null, null);
                    return out.visitMethod(ACC_PUBLIC | (flags & ACC_STATIC), n, desc, null, null);
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
    }

    public static void main(String[] args) throws Exception {
        ClassWriter out = new ClassWriter(0);
        out.visit(V1_6, ACC_PUBLIC, PKG + "CycleMethods", null, "java/lang/Object", null);
        MethodVisitor init = out.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(ALOAD, 0);
        init.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(RETURN);
        init.visitMaxs(1, 1);
        init.visitEnd();
        String check = "checkOccupiedProvincesIfAreAtWar";
        try (JarFile jar = new JarFile(args[0])) {
            copy(jar, "Game_Action", "updateRelations", out);
            copy(jar, "Turn_NewTurn", check, out);
            copy(jar, "Game", "getCivRelation_OfCivB", out);
            copy(jar, "Game", "getCivsAtWar", out);
            copy(jar, "Civilization", "getRelation", out);
        }
        out.visitEnd();
        Class<?> host = MethodHandles.lookup().defineClass(out.toByteArray());
        Object instance = host.getConstructor().newInstance();
        Method occupied = host.getMethod(check);
        Method relations = host.getMethod("updateRelations");
        Game game = CFG.game;
        game.candidate = args[1].equals("1");
        int repetitions = game.candidate ? 1 : 2;
        game.read = host.getMethod("getCivRelation_OfCivB", Game.class, int.class, int.class);
        game.war = host.getMethod("getCivsAtWar", Game.class, int.class, int.class);
        Civilization.read = host.getMethod("getRelation", Civilization.class, int.class);
        for (int t = 1; t <= 300; t++) {
            Game_Calendar.TURN_ID = t;
            occupied.invoke(null);
            if (t % 4 == 0) relations.invoke(instance);
            int scans = t / 10 * 6596;
            int reads = t / 4 * 113 * 112 * repetitions;
            if (game.province.calls != scans || game.lookups != (game.candidate ? 1 : 3) * scans ||
                    game.forward != reads / 2 || game.reverse != reads / 2)
                throw new AssertionError("turn " + t);
        }
        for (int a = 0; a < 113; a++)
            for (int b = 0; b < 113; b++)
                if (game.count[a][b] != (a == b ? 0 : 75 * repetitions))
                    throw new AssertionError("directed pair " + a + "," + b);
        System.out.println("neutral relations forward=" + game.forward + " reverse=" +
                game.reverse + " writes=0 unoccupied land checks=" + game.province.calls +
                " getProvince=" + game.lookups);

        game.mixed = true;
        float[] cases = {0, -20, 30, Float.NaN, 31, -21, -100, -99, Math.nextUp(30f),
                         Math.nextDown(-20f), -0f, 55};
        for (int i = 0; i < game.getCivsSize(); i++) {
            Civilization civ = game.civs[i] = new Civilization();
            if (i != 2)
                for (int j = 0; j < cases.length; j++)
                    civ.civGameData.lRelation.add(cases[(i + j) % cases.length]);
        }
        relations.invoke(instance);
        List<Float> row = game.civs[2].civGameData.lRelation;
        if (row.size() != cases.length || row.contains(null) || java.util.Collections.frequency(row, 0f) != cases.length)
            throw new AssertionError("short row repair");
        if (game.writes != 48 || game.wars != 32) throw new AssertionError("mixed branches");
        System.out.println("mixed writes=" + game.writes + " wars=" + game.wars +
                " repaired=" + row.size());
        System.out.println(game.trace);
        game.trace.setLength(0);
        for (Civilization c : game.civs)
            for (float f : c.civGameData.lRelation)
                game.trace.append(',').append(Float.floatToRawIntBits(f));
        System.out.println("rows=" + game.trace);
        game.trace.setLength(0);
        game.lookups = 0;
        occupied.invoke(null);
        if (!game.trace.toString().equals("S0S1W1S2W2O2S3W3O3IR3:4") ||
                game.lookups != (game.candidate ? 7 : 12))
            throw new AssertionError(game.trace + " lookups=" + game.lookups);
        System.out.println("mixed provinces=" + game.trace);
    }
}

class CFG {
    static Game game = new Game();
    static boolean LOGS;
    static Ideologies_Manager ideologiesManager = new Ideologies_Manager();
}
class Ideologies_Manager { int REBELS_ID = 100; }
class Game_Calendar { static int TURN_ID; }
class Save_Civ_GameData { List<Float> lRelation = new ArrayList<Float>(); }
class Civilization {
    static Method read;
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    int getNumOfProvinces() { return 1; }
    int getIdeologyID() { CFG.game.trace.append("I"); return 0; }
    float getRelation(int i) throws Exception { return (Float) read.invoke(null, this, i); }
}
class Province {
    int calls, id;
    boolean getSeaProvince() {
        if (CFG.game.mixed) CFG.game.trace.append("S").append(id);
        return CFG.game.mixed && id == 0;
    }
    int getWasteland() {
        if (CFG.game.mixed) CFG.game.trace.append("W").append(id);
        return CFG.game.mixed && id == 1 ? 0 : -1;
    }
    boolean isOccupied() {
        calls++;
        if (CFG.game.mixed) CFG.game.trace.append("O").append(id);
        return CFG.game.mixed && id == 3;
    }
    int getCivID() { return 3; }
    int getTrueOwnerOfProvince() { return 4; }
}
class Game {
    boolean mixed, candidate;
    Method read, war;
    int forward, reverse, lookups, writes, wars;
    StringBuilder trace = new StringBuilder();
    int[][] count = new int[113][113];
    Civilization civ = new Civilization();
    Civilization[] civs = new Civilization[12];
    Province province = new Province();
    int getCivsSize() { return mixed ? civs.length : 114; }
    Civilization getCiv(int i) { return mixed ? civs[i] : civ; }
    float getCivRelation_OfCivB(int a, int b) throws Exception {
        count[a][b]++;
        if (a < b) forward++; else reverse++;
        return mixed ? (Float) read.invoke(null, this, a, b) : 0f;
    }
    boolean getCivsAtWar(int a, int b) throws Exception {
        wars++;
        trace.append("R").append(a).append(":").append(b);
        return (Boolean) war.invoke(null, this, a, b);
    }
    // Observe exact setter inputs and emulate row writes. No UI/cache side effects.
    void setCivRelation_OfCivB(int a, int b, float score) {
        if (!mixed) throw new AssertionError();
        writes++;
        trace.append("#").append(a).append(":").append(b).append("=")
             .append(Float.floatToRawIntBits(score));
        List<Float> row = civs[a].civGameData.lRelation;
        if (b == 0) row.add(0f);
        else row.set(b - 1, score);
    }
    int getProvincesSize() { return mixed ? 4 : 6596; }
    Province getProvince(int i) {
        if (!mixed && i != lookups / (candidate ? 1 : 3) % 6596)
            throw new AssertionError("province " + i);
        lookups++;
        province.id = i;
        return province;
    }
}
