package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.IOException;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class CampaignRules399s implements Serializable {
    private static final long serialVersionUID = 1L;
    static final String PARTIES = "parties.json";
    static final String POLITICS = "political_rules.json";

    final String rules;
    private final String parties;
    private final String politics;
    private final byte[] checksum;

    private CampaignRules399s(String map, String tag, int source, String rules, String parties, String politics) {
        this.rules = rules;
        this.parties = parties;
        this.politics = politics;
        checksum = checksum(map, tag, source);
    }

    static CampaignRules399s capture(String map, String tag, int source) throws IOException {
        if (Gdx.files == null || tag.isEmpty() || source == CampaignIdentity399s.UNKNOWN) return null;
        String path = "map/" + map + "scenarios/" + tag + "/" + tag + "_RULES.json";
        FileHandle file = source == CampaignIdentity399s.INTERNAL ? Gdx.files.internal(path) : Gdx.files.local(path);
        String rules = read(file);
        JsonValue declarations = null;
        if (rules != null) {
            declarations = object(file, rules).get("catalogs");
            if (declarations != null && !declarations.isObject()) throw new IOException(path + " · catalogs 必须为对象");
        }
        String parties = shared(declarations, "parties", PARTIES);
        String politics = shared(declarations, "politicalRules", POLITICS);
        return new CampaignRules399s(map, tag, source, rules, parties, politics);
    }

    void validate(String map, String tag, int source) throws IOException {
        if (checksum == null || !MessageDigest.isEqual(checksum, checksum(map, tag, source))) {
            throw new IOException("存档的剧本规则快照与校验值不符");
        }
    }

    String shared(String file) {
        return PARTIES.equals(file) ? parties : politics;
    }

    private static String shared(JsonValue declarations, String key, String file) throws IOException {
        JsonValue declared = declarations == null ? null : declarations.get(key);
        if (declared == null || declared.isObject() || declared.isBoolean() && !declared.asBoolean()) return null;
        if (!declared.isBoolean()) throw new IOException("剧本 catalogs." + key + " 必须为布尔值或目录对象");
        FileHandle shared;
        try {
            shared = CatalogFilesAuthority.source(Gdx.files, file);
        } catch (RuntimeException error) {
            throw new IOException(file + " · " + error.getMessage(), error);
        }
        String text = read(shared);
        if (text != null) object(shared, text);
        return text;
    }

    private static JsonValue object(FileHandle file, String text) throws IOException {
        try {
            JsonValue root = new JsonReader().parse(text);
            if (!root.isObject()) throw new IllegalArgumentException("根节点必须为对象");
            return root;
        } catch (RuntimeException error) {
            throw new IOException(file.path() + " · " + error.getMessage(), error);
        }
    }

    private static String read(FileHandle file) throws IOException {
        try {
            return file.exists() ? file.readString("UTF-8") : null;
        } catch (RuntimeException error) {
            throw new IOException(file.path() + " · " + error.getMessage(), error);
        }
    }

    private byte[] checksum(String map, String tag, int source) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
        digest.update((byte) source);
        append(digest, map);
        append(digest, tag);
        append(digest, rules);
        append(digest, parties);
        append(digest, politics);
        return digest.digest();
    }

    private static void append(MessageDigest digest, String text) {
        if (text == null) {
            digest.update((byte) 0);
            return;
        }
        digest.update((byte) 1);
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        for (int shift = 24; shift >= 0; shift -= 8) digest.update((byte) (bytes.length >>> shift));
        digest.update(bytes);
    }
}
