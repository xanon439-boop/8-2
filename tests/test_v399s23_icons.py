"""Exercise the bunker loader from the exported s23 DEX. Use the sim lib directory for gdx."""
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
import v399s23_icons as icons

ARGS = None

# Extract only the instructions producing Images.Bunker. Replace the density
# getter and image registration to avoid starting the Android/GL application.
PROBE = r"""
import age.of.civilizations2.jakowski.lukasz.AssetAlias400s6l;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.*;
import java.nio.file.Paths;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public class IconProbe extends ClassLoader implements Opcodes {
    static final String PKG = "age/of/civilizations2/jakowski/lukasz/";
    static final Set<String> available = new HashSet<String>();
    static final List<String> checked = new ArrayList<String>();
    static String density, loaded;

    public static String getRescouresPath() { return density + "/"; }
    public static int addImage(String path) {
        assert loaded == null;
        loaded = path;
        return 73;
    }

    Method extract() throws Exception {
        ClassNode menu = new ClassNode();
        new ClassReader(PKG + "Menu_InitGame").accept(menu, ClassReader.SKIP_FRAMES);
        ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        out.visit(V1_8, ACC_PUBLIC, "IconSlice", null, "java/lang/Object", null);
        MethodVisitor load = out.visitMethod(ACC_PUBLIC | ACC_STATIC, "load", "()I", null, null);
        load.visitCode();
        boolean copy = false;
        for (MethodNode m : menu.methods) {
            if (!m.name.equals("loadAssets") || !m.desc.equals("()V")) continue;
            for (AbstractInsnNode insn : m.instructions) {
                if (insn.getOpcode() == PUTSTATIC) {
                    FieldInsnNode field = (FieldInsnNode) insn;
                    assert field.owner.equals(PKG + "Images") || !copy;
                    if (copy) {
                        assert field.name.equals("Bunker") && field.desc.equals("I");
                        load.visitInsn(IRETURN);
                        load.visitMaxs(0, 0);
                        load.visitEnd();
                        out.visitEnd();
                        byte[] bytes = out.toByteArray();
                        return defineClass("IconSlice", bytes, 0, bytes.length).getMethod("load");
                    }
                    copy = field.owner.equals(PKG + "Images") && field.name.equals("nuclear_weapons");
                    continue;
                }
                if (!copy) continue;
                if (insn instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) insn;
                    if (call.owner.equals(PKG + "CFG") || call.owner.equals(PKG + "ImageManager"))
                        call.owner = "IconProbe";
                }
                insn.accept(load);
            }
        }
        throw new AssertionError("Missing bunker assignment");
    }

    static void check(Method load, String expected, String... probes) throws Exception {
        loaded = null;
        checked.clear();
        int result = (Integer) load.invoke(null);
        assert result == 73 && expected.equals(loaded) : expected + " vs " + loaded;
        assert checked.equals(Arrays.asList(probes)) : checked;
    }

    public static void main(String[] args) throws Exception {
        Method load = new IconProbe().extract();
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(),
            new Class<?>[] {Files.class}, new InvocationHandler() {
                public Object invoke(Object proxy, Method m, Object[] params) {
                    assert m.getName().equals("internal");
                    final String path = (String) params[0];
                    checked.add(path);
                    return new FileHandle(path) {
                        public boolean exists() { return available.contains(AssetAlias400s6l.map(path)); }
                    };
                }
            });
        Set<String> apk = new HashSet<String>();
        if (args.length > 0) apk.addAll(java.nio.file.Files.readAllLines(Paths.get(args[0])));
        for (String scale : new String[] {"H", "XH", "XXH", "XXXH", "XXXXH"}) {
            density = scale;
            String prefix = "UI/" + scale + "/icons/";
            String old = prefix + "b_bunker.png", current = prefix + "bBunker.png";
            String fort = prefix + "b_fort.png";
            assert AssetAlias400s6l.map(current).equals("UI/H/icons/bBunker.png");
            available.clear();
            available.add(AssetAlias400s6l.map(fort));
            check(load, fort, old, current);
            available.add(old);
            check(load, old, old);
            available.add("UI/H/icons/bBunker.png");
            check(load, old, old);
            available.remove(old);
            check(load, current, old, current);
            if (args.length > 0) {
                available.clear();
                available.addAll(apk);
                check(load, current, old, current);
            }
        }
        System.out.println("Bunker: 5 densities x 4 combinations, APK inventory=" + (args.length > 0));
    }
}
"""


class Icons(unittest.TestCase):
    def setUp(self):
        if ARGS is None:
            self.skipTest("Provide s22/s23 smali, exported s23 JAR and gdx")

    def test_patch(self):
        relative = Path(icons.PKG) / icons.TARGET
        old = (ARGS.baseline / relative).read_text(encoding="utf-8")
        new = (ARGS.smali / relative).read_text(encoding="utf-8")
        self.assertEqual(new.count('"icons/bBunker.png"'), 1)
        self.assertEqual(new.count('"icons/b_bunker.png"'), 2)
        self.assertEqual(new.count('"icons/b_fort.png"'), 2)
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / relative
            path.parent.mkdir(parents=True)
            for newline in ("\n", "\r\n"):
                path.write_bytes(old.replace("\n", newline).encode())
                expected = new.replace("\n", newline).encode()
                icons.patch_all(Path(tmp))
                self.assertEqual(path.read_bytes(), expected)
                icons.patch_all(path.parent)
                self.assertEqual(path.read_bytes(), expected)
            for drift in (old + "# drift", new + "# drift", old.replace("\n", "\r\n", 1),
                          new.replace("bBunker", "bbunker"), new.replace("    :s23_bunker_add\n", ""),
                          new.replace("if-eqz v2, :s23", "if-nez v2, :s23"),
                          new.replace("    .registers 20", "    .registers 21")):
                path.write_bytes(drift.encode())
                with self.assertRaises(ValueError):
                    icons.patch_all(Path(tmp))
                self.assertEqual(path.read_bytes(), drift.encode())

    def test_export(self):
        backend = ARGS.smali / "com/badlogic/gdx/backends/android/DefaultAndroidFiles.smali"
        body = backend.read_text(encoding="utf-8").split(".method public internal(", 1)[1].split(".end method", 1)[0]
        self.assertIn("AssetAlias400s6l;->map(Ljava/lang/String;)Ljava/lang/String;\n\n    move-result-object p1", body)
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "IconProbe.java"
            src.write_text(PROBE, encoding="utf-8")
            libs = [ARGS.jar, ARGS.gdx, ARGS.gdx.with_name("asm.jar"), ARGS.gdx.with_name("asm-tree.jar")]
            cp = os.pathsep.join([tmp, *map(str, libs)])
            subprocess.run([shutil.which("javac", path=str(jdk)) or "javac", "--release", "8",
                            "-encoding", "UTF-8", "-cp", cp, "-d", tmp, src], check=True)
            subprocess.run([shutil.which("java", path=str(jdk)) or "java", "-Xverify:all", "-ea",
                            "-cp", cp, "IconProbe", *([ARGS.names] if ARGS.names else [])],
                           check=True, timeout=60)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline", "smali", "jar", "gdx"):
        parser.add_argument("--" + name, required=True, type=Path)
    parser.add_argument("--names", type=Path, help="Optional local APK asset names, without assets/ prefix")
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
