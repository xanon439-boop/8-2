package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/**
 * v399s8：KR 精神定义表的剧本侧来源。ScenarioContent398j.get 在 Events_GameData.krContent398j 为空时先问本类：
 * 当前剧本目录的 <tag>_CONTENT.json 若带 "ideas" 对象，就返回把它装进完整配置骨架后的 JSON 文本；
 * 没有（或读取失败）返回 null，由原来的空配置字符串兜底，行为与 v399s7 相同。
 *
 * 旧读取方（ScenarioFocusAuthority 只读 "focuses" 布尔值）不受额外键影响。
 * 结果按“剧本标签 + 内置/本地 + 地图路径 + 本地文件时间与大小”缓存：同一份配置每次返回同一个 String 对象，
 * 因为 Kr398g.data 用对象同一性判断是否需要重新解析。所有状态只放本类静态变量，不新增存档字段。
 */
final class KrIdeas400s8 {
    /** 配置骨架：与 ScenarioContent398j 的空配置相同，只有 ideas 一段由剧本文件填入。 */
    static final String HEAD = "{\"spec\":{},\"ideas\":";
    static final String TAIL = ",\"events\":{},\"start\":{},\"bypass\":{},\"projects\":{},\"sync\":{},\"votes\":{},"
            + "\"seed\":{},\"initial\":{},\"native\":{},\"targetNames\":{}}";

    private static String cacheKey;
    private static String cacheValue;

    private KrIdeas400s8() {}

    static synchronized String fallback() {
        try {
            Game game = CFG.game;
            Files files = Gdx.files;
            if (game == null || files == null || CFG.map == null) return null;
            Game_Scenarios scenarios = game.getGameScenarios();
            if (scenarios == null || scenarios.lScenarios_TagsList == null) return null;
            int index = game.getScenarioID();
            if (index < 0 || index >= scenarios.lScenarios_TagsList.size()) return null;
            String tag = scenarios.getScenarioTag(index);
            String map = CFG.map.getFile_ActiveMap_Path();
            if (tag == null || tag.isEmpty() || map == null || map.isEmpty()) return null;
            boolean internal = scenarios.getScenarioIsInternal(index);
            String path = "map/" + map + "scenarios/" + tag + "/" + tag + "_CONTENT.json";
            FileHandle file = internal ? files.internal(path) : files.local(path);
            String key = tag + "|" + internal + "|" + map + "|"
                    + (internal || !file.exists() ? 0L : file.lastModified() * 31L + file.length());
            if (key.equals(cacheKey)) return cacheValue;
            String value = file.exists() ? parseIdeas(file.readString("UTF-8")) : null;
            cacheKey = key;
            cacheValue = value;
            return value;
        } catch (RuntimeException failure) {
            cacheKey = null;
            cacheValue = null;
            return null;
        }
    }

    /** 将 CONTENT.json 文本转换为完整配置 JSON；没有 ideas 或不是对象返回 null。 */
    static String build(String text) {
        try {
            return parseIdeas(text);
        } catch (RuntimeException failure) {
            return null;
        }
    }

    private static String parseIdeas(String text) {
        JsonValue root = new JsonReader().parse(text);
        if (root == null || !root.isObject()) return null;
        JsonValue ideas = root.get("ideas");
        if (ideas == null || !ideas.isObject() || ideas.size == 0) return null;
        return HEAD + write(new StringBuilder(), ideas).toString() + TAIL;
    }

    /** 把 JsonValue 树写回 JSON 文本（字符串转义；数字沿用原文）。 */
    private static StringBuilder write(StringBuilder out, JsonValue value) {
        if (value.isObject() || value.isArray()) {
            boolean object = value.isObject();
            out.append(object ? '{' : '[');
            for (JsonValue child = value.child; child != null; child = child.next) {
                if (child != value.child) out.append(',');
                if (object) quote(out, child.name).append(':');
                write(out, child);
            }
            return out.append(object ? '}' : ']');
        }
        if (value.isString()) return quote(out, value.asString());
        if (value.isNull()) return out.append("null");
        return out.append(value.asString());
    }

    private static StringBuilder quote(StringBuilder out, String text) {
        out.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"');
    }
}
