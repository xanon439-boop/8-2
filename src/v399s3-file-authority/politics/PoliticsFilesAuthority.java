package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.util.Collections;
import java.util.List;
import java.util.Map;

final class PoliticsFilesAuthority {
    private static final long CHECK_INTERVAL_NANOS = 2_000_000_000L;
    private static final String[] RULE_SECTIONS = {
        "defaults", "families", "parties", "countries", "advisors", "focusParties"
    };
    private static final PartyPolitics$Catalog EMPTY_CATALOG =
            new PartyPolitics$Catalog(Collections.emptyMap());
    private static final Config<PartyPolitics$Catalog> PARTIES =
            new Config<>("parties.json", EMPTY_CATALOG, PoliticsFilesAuthority::decodeParties);
    private static final Config<Map<?, ?>> RULES =
            new Config<>("political_rules.json", Collections.emptyMap(), PoliticsFilesAuthority::decodeRules);

    private PoliticsFilesAuthority() {}

    static synchronized PartyPolitics$Catalog catalog() {
        return PARTIES.read();
    }

    static synchronized boolean catalogAvailable() {
        return PARTIES.read() != EMPTY_CATALOG;
    }

    static synchronized List<String> catalogWarnings() {
        PARTIES.read();
        return PARTIES.problem.isEmpty() ? Collections.emptyList() : Collections.singletonList(PARTIES.problem);
    }

    static synchronized Map<?, ?> rules() {
        Map<?, ?> previous = RULES.current;
        Map<?, ?> current = RULES.read();
        if (previous != current) PartyGovernment.nations.clear();
        return current;
    }

    static synchronized String rulesWarning() {
        rules();
        return RULES.problem;
    }

    private static Map<?, ?> object(Object value, String field) {
        if (!(value instanceof Map)) throw new IllegalArgumentException(field + " 应为对象");
        return (Map<?, ?>) value;
    }

    private static Map<?, ?> decodeRules(String text) {
        Map<?, ?> rules = object(PolicyFixes.parse(text), "政治规则");
        for (String key : RULE_SECTIONS) object(rules.get(key), key);
        return rules;
    }

    private static PartyPolitics$Catalog decodeParties(String text) {
        Map<?, ?> data = object(PolicyFixes.parse(text), "政党目录");
        if (!(data.get("parties") instanceof List)) {
            throw new IllegalArgumentException("parties 应为列表");
        }
        if (data.containsKey("defaults")) object(data.get("defaults"), "defaults");
        if (data.containsKey("countries")) object(data.get("countries"), "countries");
        PartyPolitics$Catalog catalog = new PartyPolitics$Catalog(data);
        if (!catalog.issues.isEmpty()) throw new IllegalArgumentException(catalog.issues.toString());
        return catalog;
    }

    private interface Decoder<T> {
        T decode(String text);
    }

    private static final class Config<T> {
        final String name;
        final T unavailable;
        final Decoder<T> decoder;
        Files files;
        T current;
        boolean checked;
        long nextCheck;
        String location;
        long modified;
        long size;
        String text;
        String problem = "";

        Config(String name, T unavailable, Decoder<T> decoder) {
            this.name = name;
            this.unavailable = unavailable;
            this.decoder = decoder;
            current = unavailable;
        }

        T read() {
            Files activeFiles = Gdx.files;
            if (files != activeFiles) {
                files = activeFiles;
                checked = false;
                clearSource(null);
                problem = "";
            }
            if (activeFiles == null) return current;

            long now = System.nanoTime();
            if (checked && now - nextCheck < 0) return current;
            checked = true;
            nextCheck = now + CHECK_INTERVAL_NANOS;

            FileHandle selected = null;
            try {
                selected = CatalogFilesAuthority.source(activeFiles, name);
                String currentLocation = selected.type() + " " + selected.path();
                if (!currentLocation.equals(location)) clearSource(currentLocation);
                if (!selected.exists()) throw new IllegalArgumentException("找不到正式配置文件");
                long fileModified = selected.lastModified();
                long fileSize = selected.length();
                if (text != null && problem.isEmpty() && modified == fileModified
                        && size == fileSize && (fileModified > 0 || packagedAndroid(selected))) {
                    return current;
                }

                String contents = selected.readString("UTF-8");
                if (!contents.equals(text)) {
                    current = decoder.decode(contents);
                    text = contents;
                }
                modified = fileModified;
                size = fileSize;
                problem = "";
            } catch (RuntimeException error) {
                if (selected == null) clearSource(null);
                String where = selected == null ? name : location;
                String warning = "配置无法读取 · " + where + " · " + error.getMessage();
                if (!warning.equals(problem)) {
                    problem = warning;
                    CatalogFilesAuthority.report(warning);
                }
            }
            return current;
        }

        private void clearSource(String newLocation) {
            location = newLocation;
            current = unavailable;
            text = null;
        }

        private static boolean packagedAndroid(FileHandle source) {
            return "Internal".equals(source.type().name())
                    && Gdx.app != null && "Android".equals(Gdx.app.getType().name());
        }
    }
}
