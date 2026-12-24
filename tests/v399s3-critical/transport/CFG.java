package age.of.civilizations2.jakowski.lukasz;

public class CFG {
    static Game game;
    public static void exceptionStack(Throwable error) {
        if (!(error instanceof TransportRegression.DeliveryException)) {
            throw new AssertionError("unexpected production or retreat failure", error);
        }
    }
}

class AoCGame {
    public static LinkHandler mLinkHandler;
}
