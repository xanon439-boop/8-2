package age.of.civilizations2.jakowski.lukasz;

import android.content.ContextWrapper;
import android.content.res.AssetManager;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.backends.android.DefaultAndroidFiles;
import com.badlogic.gdx.files.FileHandle;

import java.nio.charset.StandardCharsets;

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v399s6l 路径别名探针（JVM，对 dex2jar 转换后的候选 DEX 运行，-Xverify:all）：
 * 1. 纯逻辑：data/apk_dedupe_v1.tsv 的每一对在 AssetAlias400s6l.map 里都改写正确，规范路径与表外路径原样，null/空串/异常输入安全，
 *    表项数等于清单行数，没有链式别名，解析对坏记录不抛异常；
 * 2. 端到端：用测试替身 AssetManager（内存 assets）驱动真正打补丁后的 DefaultAndroidFiles.internal / getFileHandle，
 *    分别在“重复文件已删除”与“重复文件仍在”两种 APK 下，被删路径都能 exists/read 到与规范路径相同的字节，handle.path() 为规范路径；
 *    非 Internal 类型（Local/Absolute/External）完全不改写；表外路径原样；
 * 3. 改写成本：同一路径反复调用不随表大小变化（只做一次 HashMap 查找）。
 */
public class AliasProbe {
    static int checks;

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            throw new AssertionError(what);
        }
    }

    static void eq(Object a, Object b, String what) {
        check(a == null ? b == null : a.equals(b), what + "：期望 " + b + "，实际 " + a);
    }

    public static void main(String[] args) throws Exception {
        String root = args[0];
        List<String[]> pairs = new ArrayList<String[]>();
        for (String line : java.nio.file.Files.readAllLines(Paths.get(root, "data/apk_dedupe_v1.tsv"), StandardCharsets.UTF_8)) {
            if (line.trim().isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] cols = line.split("\t");
            check(cols.length == 2 && cols[0].startsWith("assets/") && cols[1].startsWith("assets/"), "清单行格式：" + line);
            pairs.add(new String[] {cols[0].substring(7), cols[1].substring(7)});
        }
        check(pairs.size() == 899, "清单应有 899 对：" + pairs.size());
        logic(pairs);
        endToEnd(pairs, true);
        endToEnd(pairs, false);
        cost(pairs);
        System.out.println("v399s6l 路径别名探针通过：" + checks + " 项检查，清单 " + pairs.size() + " 对");
    }

    static void logic(List<String[]> pairs) {
        Set<String> from = new HashSet<String>();
        for (String[] p : pairs) {
            from.add(p[0]);
        }
        eq(AssetAlias400s6l.size(), pairs.size(), "表项数");
        for (String[] p : pairs) {
            eq(AssetAlias400s6l.map(p[0]), p[1], "改写 " + p[0]);
            eq(AssetAlias400s6l.map(p[1]), p[1], "规范路径原样 " + p[1]);
            check(!from.contains(p[1]), "链式别名：" + p[1]);
        }
        // 表外路径原样（含相近但不同的路径、大小写、前后缀、目录、反斜杠）
        String[] outside = {"UI/H/", "UI/XH", "UI/XH/", "UI/XH/no_such_file.png", "ui/xh/bg_game_action.png", "UI/XH/bg_game_action.png ",
            " UI/XH/bg_game_action.png", "/UI/XH/bg_game_action.png", "assets/UI/XH/bg_game_action.png", "UI\\XH\\bg_game_action.png",
            "UI/events/nuclear_event/news_event_nuke.png", "UI/events/default.png", "UI/events/nuclear_event", "gfx/events/nuclear_event/secret.png",
            "UI/menumain.PNG", "UI/bg/load_2.png", "map/Earth/data/Earth_6596.dat", "x", "中文/路径.png", "\0"};
        for (String s : outside) {
            eq(AssetAlias400s6l.map(s), s, "表外原样 " + s);
        }
        check(AssetAlias400s6l.map(null) == null, "null 返回 null");
        eq(AssetAlias400s6l.map(""), "", "空串原样");
        String longPath = new String(new char[100000]).replace('\0', 'a');
        check(AssetAlias400s6l.map(longPath) == longPath, "超长路径原样");
        // 抽查明确的样例
        eq(AssetAlias400s6l.map("UI/menumain.png"), "UI/bg/load_1.png", "B3 主菜单背景");
        eq(AssetAlias400s6l.map("UI/events/nuclear_event/secret.png"), "gfx/events/nuclear_event/secret.png", "B2 secret");
        for (int i = 1; i <= 5; i++) {
            eq(AssetAlias400s6l.map("UI/events/nuclear_event/nuclearExplosion" + i + ".png"),
                "gfx/events/nuclear_event/nuclearExplosion" + i + ".png", "B2 nuclearExplosion" + i);
        }
        eq(AssetAlias400s6l.map("UI/XH/bg_game_action.png"), "UI/H/bg_game_action.png", "B1 XH");
        // 解析对坏输入不抛异常，好记录照常生效
        HashMap<String, String> m = AssetAlias400s6l.parse(null);
        check(m.isEmpty(), "parse(null)");
        m = AssetAlias400s6l.parse(new String[] {null, "", "\n\n", "D\t\n", "Dx\t9\n", "Dx\t\n", "Pa\n", "P\tb\n", "Pa\tb\nXzz\tqq\nDok.png\t0129\nDbad.png\t01x\nDz.png\t5\n"});
        eq(m.get("a"), "b", "坏记录之后的好记录 P");
        eq(m.get("UI/XH/ok.png"), "UI/H/ok.png", "好记录 D XH");
        eq(m.get("UI/XXH/ok.png"), "UI/H/ok.png", "好记录 D XXH");
        check(!m.containsKey("UI/H/ok.png"), "规范密度不应改写自身");
        check(!m.containsKey("UI/XH/z.png") && !m.containsKey("UI/XH/x"), "规范密度序号越界的记录整条忽略");
        check(!m.containsKey("UI/H/ok.png"), "规范密度自身");
    }

    /** 内存 assets：deleted=true 时只放规范文件，false 时放齐所有（被删路径与规范路径同内容）。 */
    static void endToEnd(List<String[]> pairs, boolean deleted) throws Exception {
        AssetManager assets = new AssetManager();
        for (String[] p : pairs) {
            byte[] data = ("content-of:" + p[1]).getBytes(StandardCharsets.UTF_8);
            assets.files.put(p[1], data);
            if (!deleted) {
                assets.files.put(p[0], data);
            }
        }
        assets.files.put("UI/H/untouched.png", "plain".getBytes(StandardCharsets.UTF_8));
        DefaultAndroidFiles files = new DefaultAndroidFiles(assets, new ContextWrapper(), false);
        String mode = deleted ? "[已删除]" : "[未删除]";
        for (String[] p : pairs) {
            byte[] want = ("content-of:" + p[1]).getBytes(StandardCharsets.UTF_8);
            FileHandle viaInternal = files.internal(p[0]);
            eq(viaInternal.path(), p[1], mode + " internal 改写后 path " + p[0]);
            check(viaInternal.exists(), mode + " internal exists " + p[0]);
            check(java.util.Arrays.equals(viaInternal.readBytes(), want), mode + " internal 读到规范内容 " + p[0]);
            FileHandle viaGet = files.getFileHandle(p[0], Files.FileType.Internal);
            eq(viaGet.path(), p[1], mode + " getFileHandle(Internal) path " + p[0]);
            check(java.util.Arrays.equals(viaGet.readBytes(), want), mode + " getFileHandle(Internal) 内容 " + p[0]);
            eq(files.internal(p[1]).path(), p[1], mode + " 规范路径原样 " + p[1]);
            // 非 Internal 类型一律不改写
            eq(files.getFileHandle(p[0], Files.FileType.Local).path(), p[0], mode + " Local 不改写 " + p[0]);
            eq(files.getFileHandle(p[0], Files.FileType.Absolute).path(), p[0], mode + " Absolute 不改写 " + p[0]);
            eq(files.getFileHandle(p[0], Files.FileType.External).path(), p[0], mode + " External 不改写 " + p[0]);
            eq(files.local(p[0]).path(), p[0], mode + " local() 不改写 " + p[0]);
            eq(files.absolute(p[0]).path(), p[0], mode + " absolute() 不改写 " + p[0]);
        }
        eq(files.internal("UI/H/untouched.png").path(), "UI/H/untouched.png", mode + " 表外路径原样");
        check(files.internal("UI/XH/untouched.png").path().equals("UI/XH/untouched.png"), mode + " 表外 XH 路径原样");
        check(!files.internal("UI/XH/untouched.png").exists(), mode + " 表外不存在的路径仍不存在");
        eq(files.internal("").path(), "", mode + " 空串");
        // null 的行为与改动前相同（FileHandle 构造时 NullPointerException），不引入新异常类型
        boolean npe = false;
        try {
            files.internal(null);
        } catch (NullPointerException e) {
            npe = true;
        }
        check(npe, mode + " internal(null) 仍是 NullPointerException");
        npe = false;
        try {
            files.getFileHandle(null, Files.FileType.Internal);
        } catch (NullPointerException e) {
            npe = true;
        }
        check(npe, mode + " getFileHandle(null, Internal) 仍是 NullPointerException");
    }

    static void cost(List<String[]> pairs) {
        String hit = pairs.get(0)[0];
        String miss = "map/Earth/scenarios/kaissreich/_INFO.json";
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 200000; i++) {
                AssetAlias400s6l.map(hit);
                AssetAlias400s6l.map(miss);
            }
        }
        long t0 = System.nanoTime();
        for (int i = 0; i < 2000000; i++) {
            AssetAlias400s6l.map(hit);
            AssetAlias400s6l.map(miss);
        }
        long ns = (System.nanoTime() - t0) / 4000000;
        System.out.println("map 单次约 " + ns + " ns（命中与未命中各 200 万次）");
        check(ns < 2000, "map 单次耗时应在微秒量级：" + ns + " ns");
    }
}
