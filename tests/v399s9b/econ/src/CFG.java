package age.of.civilizations2.jakowski.lukasz;

public final class CFG {
    static Game game;
    static Game_Ages gameAges;
    static boolean LOGS;
    static boolean SPECTATOR_MODE;
    static EventsManager eventsManager;

    static void exceptionStack(Throwable error) {
        throw new AssertionError(error);
    }
}
