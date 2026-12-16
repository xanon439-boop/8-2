package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.Json;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Exercise the exact map configuration classes without the test host. */
public final class ConfigProbe {
    public static void main(String[] args) throws Exception {
        Json json = new Json();
        json.setElementType(AoCMap.Config.class, "Map", AoCMap.MapInformations.class);
        Object config = json.fromJson(AoCMap.Config.class, Files.readString(Path.of(args[0])));
        List<?> maps = (List<?>) MapIO.get(config, "Map");
        assert maps.size() == 1;
        Object map = maps.get(0);
        assert "Earth".equals(MapIO.get(map, "MapName"));
        assert "kaissreich".equals(MapIO.get(map, "Scenario"));
        assert Integer.valueOf(10596).equals(MapIO.get(map, "NumberOfProvinces"));
        assert Integer.valueOf(5).equals(MapIO.get(map, "MapScale"));
        System.out.println("PASS native AoCMap.Config, Earth 10596, scale 5, kaissreich");
    }
}
