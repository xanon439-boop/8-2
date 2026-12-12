package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;
import java.io.IOException;
import java.util.List;
import java.util.Map;

final class CampaignLoad399s9d {
    private CampaignLoad399s9d() {}

    // 单文件也可带 _2 和 TS。新版续存会保留旧主体，缺头时不能读回旧战局。
    static boolean split(FileHandle root, String tag, boolean required) throws IOException {
        if (required) return true;
        for (String suffix : new String[]{"_1", "_2X", "_4", "_3", "_5", "_6", "_7", "_8", "_9", "_10", "_11"}) {
            FileHandle file = root.child(tag + suffix);
            if (file.type() == Files.FileType.Local ? ScenarioIndex399s.localExists(file) : file.exists()) return true;
        }
        return false;
    }

    // 外层对象及各分卷的行数已通过原预检。此处只读反序列化结果，不访问当前战局。
    static void validate(Map<String, Object> parts, String tag, boolean split, FileHandle root) throws IOException {
        List<Save_Civ_GameData> countries;
        List<Save_CivDiplo_GameData> diplomacy;
        List<Save_Provinces_GameData> provinces;
        Events_GameData events;
        if (split) {
            countries = ((Save_GameData_2) parts.get(tag + "_2X")).lCivsData;
            diplomacy = ((Save_GameData_3) parts.get(tag + "_3")).lCivsDiploData;
            provinces = ((Save_GameData_4) parts.get(tag + "_4")).lProvincesData;
            events = ((Save_GameData_11) parts.get(tag + "_11")).eventsGameData;
        } else {
            Save_GameData data = (Save_GameData) parts.get(tag);
            countries = data.lCivsData;
            diplomacy = data.lCivsDiploData;
            provinces = data.lProvincesData;
            events = data.eventsGameData;
        }
        for (int i = 0; i < countries.size(); i++) {
            Save_Civ_GameData civ = countries.get(i);
            String at = (split ? tag + "_2X" : tag) + " · 国家 " + (i + 1);
            if (civ.sCivTag == null || civ.sCivTag.trim().isEmpty()) throw new IOException(at + " 缺少国家标识");
            if (civ.lRelation == null) throw new IOException(at + " 缺少关系表");
            // 早期关系表允许短表，未记录的关系仍按游戏原有规则处理。
            for (Object value : civ.lRelation) {
                if (!(value instanceof Float) || Float.isNaN((Float) value) || Float.isInfinite((Float) value)) {
                    throw new IOException(at + " 关系值无效");
                }
            }
            List<?> truces = diplomacy.get(i).lTruce;
            if (truces == null) throw new IOException((split ? tag + "_3" : tag) + " · 国家 " + (i + 1) + " 缺少停战表");
            for (Object row : truces) {
                if (!(row instanceof Save_CivDiploInfo_GameData) || ((Save_CivDiploInfo_GameData) row).id < 0
                        || ((Save_CivDiploInfo_GameData) row).id > countries.size()) {
                    throw new IOException((split ? tag + "_3" : tag) + " · 国家 " + (i + 1) + " 停战记录无效");
                }
            }
            IndustryRules.Country state = civ.industry;
            // 旧版没有工业扩展，缺省时没有可恢复的外交附表。
            if (state == null) continue;
            if (state.persistedClaims != null) {
                for (Map.Entry<?, ?> entry : state.persistedClaims.entrySet()) {
                    Object target = entry.getKey();
                    if (!(target instanceof Integer) || (Integer) target < 1 || (Integer) target > countries.size()
                            || !(entry.getValue() instanceof int[])) throw new IOException(at + " 宣称记录无效");
                    int[] claim = (int[]) entry.getValue();
                    // 四项旧时钟、五项三日时钟均有效。未生效的宣称以 -1 表示没有截止回合。
                    if (claim.length < 4 || claim[3] < -1 || (claim.length >= 6 && (claim[5] < 0 || claim[5] > 1))) {
                        throw new IOException(at + " 对国家 " + target + " 的宣称数据无效");
                    }
                }
            }
            if (state.persistedDmz != null) {
                for (Map.Entry<?, ?> entry : state.persistedDmz.entrySet()) {
                    Object province = entry.getKey();
                    if (!(province instanceof Integer) || (Integer) province < 0 || (Integer) province >= provinces.size()
                            || !(entry.getValue() instanceof Integer) || (Integer) entry.getValue() < 0) {
                        throw new IOException(at + " 非军事区记录无效，省份 " + province);
                    }
                }
            }
        }
        String file = split ? tag + "_4" : tag;
        for (int i = 0; i < provinces.size(); i++) {
            Save_Provinces_GameData p = provinces.get(i);
            if (p.lArmies == null || p.iCivsSize < 1 || p.iCivsSize != p.lArmies.size()) {
                throw new IOException(file + " · 省份 " + i + " 驻军表与记录数不一致");
            }
            for (Object row : p.lArmies) {
                if (!(row instanceof Province_Army)) throw new IOException(file + " · 省份 " + i + " 驻军记录无效");
                int id = ((Province_Army) row).getCivID();
                if (id < 0 || id > countries.size()) throw new IOException(file + " · 省份 " + i + " 驻军国家无效 " + id);
            }
        }
        file = split ? tag + "_11" : tag;
        if (events == null || events.lEvents == null || events.iEventsSize != events.lEvents.size()) {
            throw new IOException(file + " · 事件表缺失或记录数不一致");
        }
        for (Object event : events.lEvents) {
            if (!(event instanceof Event_GameData)) throw new IOException(file + " · 事件记录无效");
        }
        nextFrame(root.child("TS").child("TURN").child("Age_of_Civilizations"));
    }

    // 非数字后缀可能是创作者的旁注或备份，不作为回放。数字溢出则不能安全续写。
    private static int frameNumber(String text) {
        if (text.isEmpty()) return -1;
        long number = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch < '0' || ch > '9') return -1;
            number = number * 10 + ch - '0';
            if (number >= Integer.MAX_VALUE) throw new GdxRuntimeException("回放分片编号溢出 " + text);
        }
        return (int) number;
    }

    static int firstFrame(FileHandle counter) {
        FileHandle dir = counter.parent();
        return dir.child(dir.parent().parent().name() + "_C_0").exists() ? 0 : 1;
    }

    // 保存、回放、读档共用同一编号规则。读取不改盘，重建的索引在下次保存时跟随整槽事务提交。
    static int nextFrame(FileHandle counter) {
        FileHandle dir = counter.parent();
        String prefix = dir.parent().parent().name() + "_C_";
        String[] names;
        if (counter.type() == Files.FileType.Local) {
            if (!dir.file().exists()) return 0;
            names = dir.file().list();
            if (names == null) throw new GdxRuntimeException("无法列出回放目录 " + dir);
        } else {
            FileHandle[] entries = dir.list();
            names = new String[entries.length];
            for (int i = 0; i < entries.length; i++) names[i] = entries[i].name();
        }
        int count = 0, last = -1;
        boolean zero = false;
        for (String name : names) {
            if (!name.startsWith(prefix)) continue;
            String number = name.substring(prefix.length());
            int frame = frameNumber(number);
            if (frame < 0) continue;
            if ((number.length() > 1 && number.charAt(0) == '0') || dir.child(name).isDirectory()) {
                throw new GdxRuntimeException("回放分片编号无效 " + name);
            }
            if (frame == 0) zero = true;
            last = Math.max(last, frame);
            count++;
        }
        String raw = counter.exists() ? counter.readString("UTF-8").trim() : "";
        // 只在目录提供完整证据时修复损坏或落后的索引，不将缺片解释成全新的空回放。
        int recorded = frameNumber(raw);
        boolean continuous = count == last + 1 || (!zero && count == last && recorded == last);
        if (!continuous || recorded > last || (count == 0 && !raw.isEmpty())) {
            throw new GdxRuntimeException("回放分片不完整，请核对 " + dir);
        }
        return last + 1;
    }
}
