package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class CFG {
    static final Game game = new Game();
}

class Game {
    final Map<Integer, Province> provinces = new HashMap<>();

    int getCivsSize() {
        return 3;
    }

    boolean getCivsAtWar(int a, int b) {
        return a != b && a > 0 && b > 0;
    }

    boolean isAlly(int a, int b) {
        return false;
    }

    void straightBorder(int friendlyEnd) {
        provinces.clear();
        for (int id = 0; id < 15; id++) {
            Province province = new Province(id <= friendlyEnd ? 1 : 2);
            if (id > 0) province.neighbors.add(id - 1);
            if (id < 14) province.neighbors.add(id + 1);
            provinces.put(id, province);
        }
        for (int id : List.of(20, 21, 22)) provinces.put(id, new Province(2));
    }
}

class Province {
    final int country;
    final List<Integer> neighbors = new ArrayList<>();

    Province(int country) {
        this.country = country;
    }

    int getCivID() {
        return country;
    }

    boolean getSeaProvince() {
        return false;
    }

    int getWasteland() {
        return -1;
    }

    int getNeighboringProvincesSize() {
        return neighbors.size();
    }

    int getNeighboringProvinces(int index) {
        return neighbors.get(index);
    }
}

class FrontlineRules {
    static Province province(int id) {
        return CFG.game.provinces.get(id);
    }
}
