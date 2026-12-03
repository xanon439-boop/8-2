package age.of.civilizations2.jakowski.lukasz;

public class AoCMap {
    private String path = "mapA/";
    String defaultTag = "";
    public String getFile_ActiveMap_Path() { return path; }
    public int getActiveMapID() { return path.equals("mapA/") ? 0 : 1; }
    public String getMapDefaultScenario(int mapId) { return defaultTag; }
    void select(String mapName) { path = mapName + "/"; }
}
