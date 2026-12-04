package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.UUID;

final class ScenarioStudioUi {
    private static Object outputSelection = new Object();

    private ScenarioStudioUi() {}

    static void selectionChanged() {
        outputSelection = new Object();
    }

    static void open(Menu_OutputFile_Scenarios menu) {
        if (!CFG.isAndroid()) {
            Menu_OutputFile_Scenarios.clickLoadScenario();
            return;
        }
        try {
            ScenarioStudioAndroid.show(new Selection(menu));
        } catch (RuntimeException failure) {
            report("制作台交换未能打开", failure);
        }
    }

    static final class Selection {
        final Menu_OutputFile_Scenarios menu;
        final Application app;
        final Game game;
        final AoCMap map;
        final Files files;
        final Object selection;
        final int view;
        final int index;
        final String directory;
        final String tag;
        final boolean internal;

        Selection(Menu_OutputFile_Scenarios menu) {
            this.menu = menu;
            app = Gdx.app;
            game = CFG.game;
            map = CFG.map;
            files = Gdx.files;
            selection = outputSelection;
            view = CFG.menuManager.getViewID();
            index = Menu_OutputFile_Scenarios.iPreviewScenarioID;
            Game_Scenarios rows = game.getGameScenarios();
            if (index < 0 || index >= rows.lScenarios_TagsList.size()
                    || index >= rows.isInternal.size() || rows.isInternal.get(index) == null) {
                throw new IllegalStateException("请先选择可用剧本");
            }
            tag = rows.getScenarioTag(index);
            if (!ScenarioIndex399s.isTag(tag)) throw new IllegalStateException("剧本标签无效");
            directory = "map/" + map.getFile_ActiveMap_Path() + "scenarios/";
            internal = rows.getScenarioIsInternal(index);
        }

        boolean current() {
            if (app != Gdx.app || game != CFG.game || map != CFG.map || files != Gdx.files
                    || selection != outputSelection || !menu.getVisible()
                    || view != CFG.menuManager.getViewID()
                    || index != Menu_OutputFile_Scenarios.iPreviewScenarioID
                    || !directory.equals("map/" + map.getFile_ActiveMap_Path() + "scenarios/")) {
                return false;
            }
            Game_Scenarios rows = game.getGameScenarios();
            return index < rows.lScenarios_TagsList.size() && index < rows.isInternal.size()
                    && rows.isInternal.get(index) != null && tag.equals(rows.getScenarioTag(index))
                    && internal == rows.getScenarioIsInternal(index);
        }

        FileHandle folder() {
            return internal ? files.internal(directory + tag) : files.local(directory + tag);
        }
    }

    static void legacy(Selection selection) {
        if (confirm(selection)) Menu_OutputFile_Scenarios.clickLoadScenario();
    }

    static void export(Selection selection) {
        if (!confirm(selection)) return;
        FileHandle output = selection.files.local(
                "temp/scenario-studio/" + UUID.randomUUID() + "/" + selection.tag + "-studio.zip");
        try {
            output.parent().mkdirs();
            final int missingImages;
            try (OutputStream zip = output.write(false)) {
                missingImages = ScenarioStudioExport.write(selection.folder(), selection.directory, selection.tag, zip);
            }
            AoCGame.mLinkHandler.saveFileToDirectory(output,
                    () -> {
                        clearExport(output);
                        notifyUser(missingImages == 0 ? "制作台剧本已导出"
                                : "制作台剧本已导出 · " + missingImages + " 张国策图片需从素材库补齐");
                    },
                    () -> {
                        clearExport(output);
                        notifyUser("制作台剧本未导出");
                    });
        } catch (IOException | RuntimeException failure) {
            clearExport(output);
            report("制作台导出失败", failure);
        }
    }

    private static void clearExport(FileHandle output) {
        output.delete();
        output.parent().delete();
    }

    static void apply(Selection selection, File staging) {
        if (!confirm(selection)) return;
        String imported;
        try (InputStream stream = new java.io.FileInputStream(staging)) {
            imported = ScenarioStudioImport.apply(selection.directory, selection.tag, selection.internal, stream);
        } catch (IOException | RuntimeException failure) {
            report("制作台导入失败", failure);
            return;
        }
        try {
            Game_Scenarios rows = selection.game.getGameScenarios();
            rows.loadGame_Scenarios(false);
            List<?> tags = rows.lScenarios_TagsList;
            int next = tags.indexOf(imported);
            if (next < 0) throw new IllegalStateException("剧本目录中缺少 " + imported);
            selection.menu.disposeStudioFlags();
            Menu_OutputFile_Scenarios.disposePreview();
            CFG.menuManager.disposeChooseScenarioFlags();
            Menu_OutputFile_Scenarios.iPreviewScenarioID = next;
            CFG.menuManager.rebuildOutputFile_Scenarios();
            Menu_OutputFile_Scenarios.loadPreview();
            notifyUser("制作台剧本已导入为本地剧本");
        } catch (RuntimeException failure) {
            report("制作台剧本已导入，请重新打开剧本列表", failure);
        }
    }

    static boolean confirm(Selection selection) {
        if (selection.current()) return true;
        notifyUser("交换已取消，剧本选择已改变");
        return false;
    }

    static void report(String message, Throwable failure) {
        if (Gdx.app != null) Gdx.app.error("ScenarioStudio", message, failure);
        String detail = failure.getMessage();
        notifyUser(detail == null || detail.isEmpty() ? message : message + " · " + detail);
    }

    static void notifyUser(String message) {
        LinkHandler link = AoCGame.mLinkHandler;
        if (link != null) link.toast(message);
    }
}
