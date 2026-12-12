package age.of.civilizations2.jakowski.lukasz;

// Event authoring runs without a selected game or map and cannot initialize the game's UI.
final class CFG {
    public static Game game;
    public static AoCMap map;
    public static EventsManager eventsManager;

    private CFG() {}

    static String extraRandomTag() {
        return "";
    }
}
