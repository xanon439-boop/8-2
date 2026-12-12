package age.of.civilizations2.jakowski.lukasz;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class CampaignChecks399s9b {
    private CampaignChecks399s9b() {}

    // 仅检查预读对象。旧档用当前日期换算；有锚点时另用保存的旧速度。
    private static void clock(String file, int month, int day, float speed, long anchor, float oldSpeed)
            throws IOException {
        if (month < 1 || month > 12 || day < 1 || day > Game_Calendar.getNumOfDaysInMonth(month)) {
            throw new IOException(file + " · 存档日期无效 " + month + " 月 " + day + " 日");
        }
        if (!(speed > 0) || Float.isInfinite(speed)) {
            throw new IOException(file + " · 游戏速度无效 " + speed);
        }
        // LegacyEconomyClock399s5.loaded 用 2 * day + 1 编码，零表示未保存旧日历。
        if (anchor != 0 && ((anchor & 1L) == 0 || !(oldSpeed > 0) || Float.isInfinite(oldSpeed))) {
            throw new IOException(file + " · 旧档时间换算记录无效 " + anchor + " / " + oldSpeed);
        }
    }

    static void validate(Map<String, Object> parts, String tag, boolean split) throws IOException {
        List<?> countries;
        List<?> players;
        List<?> wars;
        if (split) {
            Save_GameData_1 data = (Save_GameData_1) parts.get(tag + "_1");
            clock(tag + "_1", data.iMonth, data.iDay, data.GAME_SPEED, data.legacyDay399s5, data.legacySpeed399s5);
            countries = ((Save_GameData_2) parts.get(tag + "_2X")).lCivsData;
            players = ((Save_GameData_5) parts.get(tag + "_5")).lPlayers;
            wars = ((Save_GameData_7) parts.get(tag + "_7")).lWars;
        } else {
            Save_GameData data = (Save_GameData) parts.get(tag);
            clock(tag, data.iMonth, data.iDay, data.GAME_SPEED, data.legacyDay399s5, data.legacySpeed399s5);
            countries = data.lCivsData;
            players = data.lPlayers;
            wars = data.lWars;
        }
        // 国家表从 1 起，0 为中立，-1 为空席；观察者可以没有玩家记录。
        for (int i = 0; i < players.size(); i++) {
            int id = ((Save_Player_GameData) players.get(i)).iCivID;
            if (id < -1 || id > countries.size()) {
                throw new IOException((split ? tag + "_5" : tag) + " · 玩家 " + (i + 1)
                        + " 引用了不存在的国家 " + id + "，国家数 " + countries.size());
            }
        }

        // 完整的战争表只在所有分卷预读完毕后可用。只清运行战分，不修改历史或和约。
        Set<String> active = new HashSet<>();
        for (Object row : wars) active.add(((War_GameData) row).WAR_TAG);
        for (Object row : countries) {
            IndustryRules.Country country = ((Save_Civ_GameData) row).industry;
            if (country != null && country.persistedWarScores != null) {
                country.persistedWarScores.keySet().retainAll(active);
            }
        }
    }
}
