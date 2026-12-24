package age.of.civilizations2.jakowski.lukasz;

public final class CFG {
    static Game game;
    static Toast toast;
    static boolean SPECTATOR_MODE;
    public static void setRender_3(boolean redraw) {}
    public static String getNumber_SHORT(long amount) { return Long.toString(amount); }
    static AoCMap map = new AoCMap();

    public static void exceptionStack(Throwable failure) {
        throw new AssertionError(failure);
    }
}
