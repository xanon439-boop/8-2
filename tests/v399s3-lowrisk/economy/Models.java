package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

class CFG {
    static Game game;
    static Throwable lastFailure;

    static void setRender_3(boolean active) {}

    static void exceptionStack(Throwable failure) {
        if (!(failure instanceof SyntheticFailure)) throw new AssertionError(failure);
        lastFailure = failure;
    }
}

class Game {
    final Civilization civ = new Civilization();

    int getCivsSize() {
        return 2;
    }

    Civilization getCiv(int id) {
        return id == 1 ? civ : null;
    }

    int getProvincesSize() {
        return 0;
    }

    int getWarsSize() {
        return 0;
    }

    Province getProvince(int id) {
        throw new AssertionError("fixture has no province inventory");
    }
}

class Civilization {
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();
    boolean wartime;

    int getCivID() {
        return 1;
    }

    String getCivTag() {
        return "ger";
    }

    int getNumOfProvinces() {
        return 1;
    }

    int getProvinceID(int index) {
        return -1;
    }

    int getHappiness() {
        return 70;
    }

    void setHappiness(int value) {}

    boolean isAtWar() {
        return wartime;
    }

    long getMoney() {
        return 0L;
    }

    void setMoney(long value) {}

    float getWarWeariness() {
        return 0f;
    }

    float getModifier_MovementPoints() {
        return 0f;
    }
}

class IndustryRules {
    static Country state;

    static Country country(int id) {
        return state;
    }

    static double factories(int id, boolean military) {
        return 0.0;
    }

    static class Country {
        double[] equipmentStock = new double[6];
        double stock;
        int politicalPointsEncoded;
        int persistedCabinetUntil;
        int rationTurns;
        int rationCooldown;
        int overtimeTurns;
        int overtimeCooldown;
        int militiaCooldown;
        boolean persistedPpActive;
        String[] persistedAdvisors;
        Set<String> advisorReserve = new HashSet<>();
        Set<String> persistedHiredAdvisors;
        Map<String, Integer> persistedDecisionCooldowns = new HashMap<>();
    }
}

class Equipment {
    static IndustryRules.Country ensure(int id) {
        return IndustryRules.country(id);
    }

    static double clean(double value) {
        return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
    }

    static double stock(int id, int type) {
        var state = ensure(id);
        synchronized (state) {
            return state.equipmentStock[type];
        }
    }

    static void add(int id, int type, double value) {
        if (type == 5) FuelStorage.credit(id, value);
        else ensure(id).equipmentStock[type] += value;
    }

    static void set(int id, int type, double value) {
        if (type == 5) FuelStorage.set(id, value);
        else ensure(id).equipmentStock[type] = value;
    }
}

class CampaignTrade {
    static boolean abortPreview;
    static Runnable afterPost;

    static void invalidateCountryPreview(int country) {
        if (abortPreview) throw new SyntheticFailure("inventory preview");
        if (afterPost != null) afterPost.run();
    }
}

class SyntheticFailure extends RuntimeException {
    SyntheticFailure(String reason) {
        super(reason);
    }
}

class FrontlineRules {
    static boolean valid(int id) {
        return CFG.game != null && id == 1;
    }
}

class SpiritRules {
    static double extra(Civilization civ, int kind) {
        return 0;
    }
}

class WarHistory {
    static float sync(Civilization civ) {
        return 0;
    }

    static float activePenalty(Civilization civ) {
        return 0;
    }
}

class ManpowerSupport {
    static String fmt(long value) {
        return Long.toString(value);
    }

    static long core(Civilization civ) {
        return 0L;
    }

    static int available(Civilization civ) {
        return 10000;
    }
}

class WorldTension {
    static float get() {
        return 0;
    }
}

class TensionBalance {
    static float activityDelta(float amount) {
        return amount;
    }
}

class PhaseSettlement {}

class CountryControl {
    static int player(int country) {
        return -1;
    }
}

class FocusTrees {
    static CountryState state(int id) {
        return new CountryState();
    }

    static class CountryState {
        String activeId;
    }
}

class Game_Calendar {
    static int TURN_ID;
}

class FieldTouch {
    static String lastMessage;

    static void note(String message) {
        lastMessage = message;
    }
}

class IndustrialStrategy286 {
    static boolean reserveIndustrialPP(int country) {
        return false;
    }
}
