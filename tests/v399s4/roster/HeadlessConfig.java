package age.of.civilizations2.jakowski.lukasz;

// Standalone ART has no libGDX rendering lifecycle. The simulation and report code come from the game DEX.
final class CFG {
    static Game game;
    static AoCMap map = new AoCMap();
    static Game_Ages gameAges;
    static EventsManager eventsManager;
    static boolean LOGS;
    static boolean SPECTATOR_MODE;

    static void exceptionStack(Throwable error) {
        throw new AssertionError(error);
    }
}

final class AoCMap {
    int getActiveMapID() { return 0; }
    int getNumOfMaps() { return 1; }
    String getFile_ActiveMap_Path() { return "Earth/"; }
}
