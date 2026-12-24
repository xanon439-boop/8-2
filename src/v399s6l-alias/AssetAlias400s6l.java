package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;

/**
 * v399s6l：资源路径别名表。游戏按多个路径读取内容完全相同的文件（UI/H、XH、XXH、XXXH、XXXXH 五套密度图中内容相同的图，
 * UI/events/nuclear_event 与 gfx/events/nuclear_event 的核爆图，UI/menumain.png 与 UI/bg/load_1.png），
 * 重复副本可以从 APK 删除，只保留规范路径。com.badlogic.gdx.backends.android.DefaultAndroidFiles 的 internal(String) 与
 * getFileHandle(String, FileType)（仅 Internal 类型）在最前面调用 {@link #map(String)}：请求路径在表里就改成规范路径，
 * 不在表里（含 null、空串、任何其它路径）原样返回，所以未删除重复文件的 APK 也一样能读到同样内容（规范路径始终保留）。
 *
 * 本文件由 scripts/gen_asset_alias.py 依据 data/apk_dedupe_v1.tsv 生成，请勿手改。共 899 项。
 * 全部状态都是本类的静态只读表（首次使用时随类初始化解析为 HashMap，只读，线程安全），不新增任何存档字段，不可序列化。
 * 解析对格式错误的记录一律跳过，绝不抛异常（类初始化失败会让所有资源读取失败）。
 */
public final class AssetAlias400s6l {
    private AssetAlias400s6l() {}

    /** 密度目录，序号 0..4 对应表里 D 记录的数字。 */
    private static final String[] DENSITY = {"H", "XH", "XXH", "XXXH", "XXXXH"};

    /**
     * 紧凑别名表：每个元素是若干整行记录，行以换行分隔。
     * D 记录 = "D" + 相对路径 + "\t" + 规范密度序号 + 被删密度序号…，表示 UI/&lt;密度&gt;/&lt;相对路径&gt; 改写到 UI/&lt;规范密度&gt;/&lt;相对路径&gt;；
     * P 记录 = "P" + 被删路径 + "\t" + 规范路径。
     */
    private static final String[] TABLE = {
        "Dbg_game_action.png\t01234\nDbg_game_menu.png\t01234\nDbg_game_menu_r.png\t01234\nDbg_stats.png\t01234\nDbot/left.png\t0134\nDbot/left_red.png\t0134\nDbottom/end_left.png\t0134\nDbottom/icons_bg.png\t0134\nDbottom/prov_name.png\t0134\nDbottom/prov_name_left.png\t0134\nDbuttons/add.png\t0134\nDbuttons/arrow.png\t0134\nDbuttons/arrow_active.png\t0134\nDbuttons/clear.png\t0134\nDbuttons/clear_checkbox_false.png\t0134\nDbuttons/clear_checkbox_true.png\t0134\nDbuttons/clear_h.png\t0134\nDbuttons/close.png\t0134\nDbuttons/close_h.png\t0134\nDbuttons/localization.png\t01234\nDbuttons/menu.png\t0134\nDbuttons/menu_1.png\t0134\nDbuttons/menu_1_h.png\t0134\nDbuttons/menu_h.png\t0134\nDbuttons/remove.png\t0134\nDbuttons/show.png\t0134\nDbuttons/up.png\t01234\nDbuttons/v.png\t0134\nDbuttons/v_active.png\t0134\nDbuttons/x.png\t0134\nDbuttons/x_active.png\t0134\nDcrowns/Crown_n.png\t0134\nDcrowns/crown.png\t0134\nDcrowns/crown_#.png\t0134\nDcrowns/crown_1.png\t0134\nDcrowns/crown_55technocracy.png\t01234\nDcrowns/crown_Azu.png\t0134\nDcrowns/crown_a.png\t0134\nDcrowns/crown_b.png\t0134\nDcrowns/crown_c.png\t0134\nDcrowns/crown_d.png\t0134\nDcrowns/crown_e.png\t0134\nDcrowns/crown_f.png\t0134\nDcrowns/crown_g.png\t0134\nDcrowns/crown_h.png\t0134\nDcrowns/crown_i.png\t0134\nDcrowns/crown_j.png\t0134\nDcrowns/crown_k.png\t0134\nDcrowns/crown_l.png\t0134\nDcrowns/crown_larksism.png\t0134\nDcrowns/crown_m.png\t0134\nDcrowns/crown_o.png\t0134\nDcrowns/crown_p.png\t0134\nDcrowns/crown_q.png\t0134\nDcrowns/crown_r.png\t0134\nDcrowns/crown_s.png\t0134\nDcrowns/crown_t.png\t0134\nDcrowns/crown_u.png\t0134\nDcrowns/crown_v.png\t0134\nDcrowns/crown_w.png\t0134\nDcrowns/crown_x.png\t0134\nDcrowns/crown_x_Azu.png\t0134\nDcrowns/crown_y.png\t0134\nDcrowns/crown_z.png\t0134\nDcrowns/hre.png\t0134\nDdialog/desc.png\t0134\nDdialog/line_2xdesc.png\t0134\nDdialog/title.png\t0134\nDdifficulty/difficulty_box.png\t0134\nDdifficulty/difficulty_heaven.png\t0134\nDdifficulty/difficulty_hell.png\t0134\nDeditor/editor_line.png\t0134\nDeditor/editor_top.png\t0134\nDeditor/editor_top_line.png\t0134\nDflags/circle.png\t01234\nDflags/circle_sh.png\t01234\nDflags/rect.png\t0134\nDgame_logo.png\t01\nDgame_logo.png\t234\nDgradient.png\t01234\nDgraph/bg.png\t0134\nDgraph/frame.png\t0134\nDgraph/over.png\t0134\nDicons/MilitaryXP.png\t01234\nDicons/Resource.png\t01234\nDicons/act_migrate.png\t0134\nDicons/act_more.png\t0134\nDicons/act_move.png\t0134\nDicons/act_moveto.png\t0134\nDicons/act_plunder.png\t0134\nDicons/act_recruit.png\t0134\nDicons/alliance.png\t0134\nDicons/ar_down.png\t01234\nDicons/ar_up.png\t01234\nDicons/army.png\t01234\nDicons/az.png\t0134\nDicons/bBunker.png\t01234\nDicons/b_armoury.png\t0134\nDicons/b_farm.png\t0134\nDicons/b_fort.png\t0134\nDicons/b_library.png\t0134\nDicons/b_port.png\t0123\nDicons/b_shaft.png\t01234\nDicons/b_supply.png\t0134\nDicons/b_tower.png\t0134\nDicons/b_workshop.png\t0134\nDicons/building_icon_strip.png\t01234\nDicons/check_false.png\t01234\nDicons/check_true.png\t01234\nDicons/defensive.png\t0134\nDicons/defensive_position.png\t0134\nDicons/development.png\t0134\nDicons/development_down.png\t01234\nDicons/dice.png\t01234\nDicons/diplo_army.png\t0123\nDicons/diplomacy_points.png\t0134\nDicons/disease.png\t0134\nDicons/economy.png\t0123\nDicons/editor_city.png\t0134\nDicons/editor_civ.png\t0134\nDicons/editor_game.png\t0134\nDicons/editor_leaders.png\t0134\nDicons/editor_map.png\t01234\nDicons/feather.png\t01234\nDicons/festival.png\t0134\nDicons/gift.png\t0134\nDicons/gold.png\t0134\nDicons/gold_medium.png\t0134\nDicons/goldenage.png\t01234\nDicons/goldenage_m.png\t01234\nDicons/goldenage_s.png\t01234\nDicons/happiness.png\t0123\nDicons/happiness1.png\t01234\nDicons/happiness2.png\t01234\nDicons/heart.png\t01234\nDicons/hre_icon.png\t0134\nDicons/indepe.png\t0134\nDicons/indepe2.png\t0134\nDicons/loan.png\t0134\nDicons/loan2.png\t0134\nDicons/lord.png\t0134\nDicons/message.png\t0134\nDicons/military.png\t0134\nDicons/military2.png\t0134\nDicons/movement_points.png\t0123\nDicons/nonagg.png\t0134\nDicons/nuclearBoom.png\t01234\nDicons/nuclear_weapons.png\t01234\nDicons/picker_icon.png\t01234\nDicons/plunder.png\t0134\nDicons/popstability.png\t0134\nDicons/population.png\t0123\nDicons/population_growth.png\t0134\nDicons/provinces.png\t0134\nDicons/rank.png\t0134\nDicons/relations.png\t0134\nDicons/relations_dec.png\t0134\nDicons/relations_inc.png\t0134\nDicons/research.png\t0134\nDicons/revolution.png\t0134\nDicons/rivals.png\t0134\nDicons/rus3.png\t01234\nDicons/save.png\t0134\nDicons/screenshot_mode.png\t01234\nDicons/skull.png\t0134\nDicons/stats.png\t0134\nDicons/supply.png\t0123\nDicons/tech_med.png\t01234\nDicons/technology.png\t0134\nDicons/time.png\t0123\nDicons/trade.png\t0134\nDicons/transfer_control.png\t0134\nDicons/truce.png\t0134\nDicons/union.png\t0134\nDicons/unit_armor.png\t0123\nDicons/unit_cavalry.png\t0123\nDicons/unit_infantry.png\t0123\nDicons/unit_motorized.png\t0123\nDicons/unit_mountaineer.png\t0123\nDicons/vassal.png\t0134\nDicons/victory_points.png\t0134\nDicons/war.png\t0134\nDicons/war_preparations.png\t0134\nDicons/war_support.png\t0123\nDicons/weariness.png\t0134\nDicons/wiki.png\t0134\nDicons/world_tension_globe.png\t0123\nDloading/loading_edge.png\t0134\nDloading/slider_edge.png\t0134\nDmain_menu/android.png\t01234\nDmain_menu/app.png\t01234\nDmain_menu/bg0.png\t01234\nDmain_menu/fb.png\t01234\nDmain_menu/main_menu_edge.png\t0134\nDmain_menu/main_menu_edge2.png\t0134\nDmain_menu/pc.png\t01234\nDmain_menu/twit.png\t01234\nDmain_menu/yt.png\t01234\nDminimap_aoc2.png\t0134\nDnew_game/box - \u526f\u672c.png\t01234\nDnew_game/box.png\t0134\nDnew_game/box_hover.png\t0134\nDnew_game/box_line_end.png\t0134\nDnew_game/box_line_end_hover.png\t0134\nDnew_game/top.png\t0134\nDnew_game/top_edge.png\t0134\nDnew_game/top_edge_line.png\t0134\nDnew_game/top_edge_line_horizontal.png\t0134\nDnew_game/top_edge_title.png\t0134\nDnuclearBoom.png\t01234\nDscroll_posiotion.png\t01234\nDscroll_posiotion_active.png\t01234\nDslide/slide_bg.png\t0134\nDslide/slide_full.png\t01234\nDslider_gradient.png\t01234\nDsr/0/1.png\t01234\nDsr/0/2.png\t01234\nDsr/0/3.png\t01234\nDsr/0/4.png\t01234\nDsr/0/5.png\t01234\nDsr/1/1.png\t01234\nDsr/1/2.png\t01234\nDsr/1/3.png\t01234\nDsr/1/4.png\t01234\nDsr/1/5.png\t01234\nDsr/Age_of_Civilizations\t01234\nDsr_over/0.png\t0134\nDsr_over/1.png\t0134\nDsr_over/Age_of_Civilizations\t01234\nDterrain/cd.png\t0134\nDterrain/desert.png\t0134\nDterrain/drylands.png\t0134\nDterrain/forest.png\t0134\nDterrain/grasslands.png\t0134\nDterrain/highlands.png\t0134\nDterrain/hills.png\t0134\nDterrain/inland.png\t0134\nDterrain/jungle.png\t0134\nDterrain/marsh.png\t0134\nDterrain/mountains.png\t0134\nDterrain/notfound.png\t0134\nDterrain/plains.png\t0134\nDterrain/savanna.png\t0134\nDterrain/sea.png\t0134\nDterrain/semidesert.png\t0134\nDterrain/steppes.png\t0134\nDterrain/taiga.png\t0134\nDterrain/terrain_urban.png\t0134\nDterrain/tundra.png\t0134\nDtitle/title_edge.png\t0134\nDtop/background.png\t01234\nDtop/background_extended.png\t01234\nDtop/circle.png\t0134\nDtop/civ_color.png\t0134\nDtop/civ_color_sh.png\t0134\nDtop/deployment_entry_progressbar.png\t01234\nDtop/deployment_entry_progressbar_bg.png\t01234\nDtop/deployment_entry_stalled_progressbar.png\t01234\nDtop/flag_frame.png\t0134\nDtop/flag_frame_h.png\t0134\nDtop/left.png\t0134\nDtop/left2.png\t0134\nDtop/left2_sha.png\t01234\nDtop/left3.png\t0134\nDtop/left_extra.png\t0134\nDtop/message.png\t0134\nDtop/message_g.png\t0134\nDtop/message_r.png\t0134\nDtop/officer_corp_spirit_bg_disabled.png\t01234\nDtop/officer_corp_spirit_bg_disabled_clicked.png\t01234\nDtop/officer_corp_spirit_bg_enabled.png\t01234\nDtop/right.png\t0134\nDtop/view_right.png\t0134\nDtop/view_right_h.png\t0134\nDtop/view_right_last.png\t0134\nPUI/events/nuclear_event/nuclearExplosion1.png\tgfx/events/nuclear_event/nuclearExplosion1.png\nPUI/events/nuclear_event/nuclearExplosion2.png\tgfx/events/nuclear_event/nuclearExplosion2.png\nPUI/events/nuclear_event/nuclearExplosion3.png\tgfx/events/nuclear_event/nuclearExplosion3.png\nPUI/events/nuclear_event/nuclearExplosion4.png\tgfx/events/nuclear_event/nuclearExplosion4.png\nPUI/events/nuclear_event/nuclearExplosion5.png\tgfx/events/nuclear_event/nuclearExplosion5.png\nPUI/events/nuclear_event/secret.png\tgfx/events/nuclear_event/secret.png\nPUI/menumain.png\tUI/bg/load_1.png\n"
    };

    private static final HashMap<String, String> MAP = parse(TABLE);

    /** 请求路径在表中则返回规范路径，否则（含 null、空串）原样返回。O(1)。 */
    public static String map(String path) {
        if (path == null) {
            return null;
        }
        String to = MAP.get(path);
        return to == null ? path : to;
    }

    /** 表项数（供测试与日志核对）。 */
    static int size() {
        return MAP.size();
    }

    /** 解析紧凑表；格式错误的记录跳过，永不抛异常。包内可见，供 JVM 测试直接使用。 */
    static HashMap<String, String> parse(String[] chunks) {
        HashMap<String, String> out = new HashMap<String, String>(2048);
        if (chunks == null) {
            return out;
        }
        for (String chunk : chunks) {
            if (chunk == null) {
                continue;
            }
            int from = 0;
            int length = chunk.length();
            while (from < length) {
                int end = chunk.indexOf('\n', from);
                if (end < 0) {
                    end = length;
                }
                try {
                    record(out, chunk, from, end);
                } catch (RuntimeException ignored) {
                    // 坏记录跳过
                }
                from = end + 1;
            }
        }
        return out;
    }

    private static void record(HashMap<String, String> out, String text, int from, int end) {
        int tab = text.indexOf('\t', from);
        if (end - from < 4 || tab < 0 || tab >= end) {
            return;
        }
        char kind = text.charAt(from);
        String left = text.substring(from + 1, tab);
        String right = text.substring(tab + 1, end);
        if (left.length() == 0 || right.length() == 0) {
            return;
        }
        if (kind == 'P') {
            out.put(left, right);
        } else if (kind == 'D') {
            int canon = right.charAt(0) - '0';
            if (canon < 0 || canon >= DENSITY.length) {
                return;
            }
            String target = "UI/" + DENSITY[canon] + "/" + left;
            for (int i = 1; i < right.length(); i++) {
                int d = right.charAt(i) - '0';
                if (d >= 0 && d < DENSITY.length && d != canon) {
                    out.put("UI/" + DENSITY[d] + "/" + left, target);
                }
            }
        }
    }
}
