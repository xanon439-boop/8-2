package age.of.civilizations2.jakowski.lukasz;
public final class CFG {
    static Game game;
    static AoCMap map;
    static boolean SPECTATOR_MODE;
    public static void exceptionStack(Throwable failure) { throw new AssertionError(failure); }
}
// 固定测试工厂，不依赖剧本内的工业中心或工厂等级。
final class IndustryWork370 {
    static int available;
    static double factories(int civ, boolean military) { return civ == 1 && !military ? available : 0; }
}
