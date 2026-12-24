import com.googlecode.d2j.dex.Dex2jar;
import com.googlecode.d2j.reader.DexFileReader;
import java.nio.file.Paths;

/** Translate only game classes. The probes supply their own hosts and libGDX. */
public final class Convert {
    public static void main(String[] args) throws Exception {
        DexFileReader reader = new DexFileReader(Paths.get(args[0])) {
            @Override
            public Boolean ignoreClass(String name) {
                return !name.startsWith("Lage/of/civilizations2/jakowski/lukasz/");
            }
        };
        Dex2jar.from(reader).skipDebug().to(Paths.get(args[1]));
    }
}
