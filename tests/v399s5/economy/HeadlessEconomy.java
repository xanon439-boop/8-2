package age.of.civilizations2.jakowski.lukasz;

// The Android ART fixture exercises the release classes without starting the renderer.
final class CFG {
    static Game game;
    static AoCMap map;
    static Game_Ages gameAges;
    static boolean LOGS;
    static boolean SPECTATOR_MODE;

    static void exceptionStack(Throwable error) {
        throw new AssertionError(error);
    }
}
