package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipFile;

final class MediaProbe {
    private static final String EVENT = "gfx/events/同名.png";
    private static final String FOCUS = "frontline/focuses/icon.png";
    private static final String PORTRAIT = "game/leadersIMG/portrait.png";
    private static final String PERSON = "game/leaders/Imported";

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(MediaProbe.class.getClassLoader(),
                new Class<?>[] {com.badlogic.gdx.Files.class}, (object, method, argv) ->
                        new FileHandle(root.resolve(method.getName()).resolve((String) argv[0]).toFile()));
        Gdx.app = (com.badlogic.gdx.Application) Proxy.newProxyInstance(MediaProbe.class.getClassLoader(),
                new Class<?>[] {com.badlogic.gdx.Application.class}, (object, method, argv) -> null);
        Path internal = root.resolve("internal");
        Path earth = root.resolve("local/map/Earth/scenarios");
        Path earthBuiltIn = internal.resolve("map/Earth/scenarios");
        Path other = root.resolve("local/map/Other/scenarios");
        Path first = earth.resolve("first");
        Path second = earth.resolve("second");
        writePng(internal.resolve(EVENT), 0x110000);
        writePng(internal.resolve(PORTRAIT), 0x220000);
        writePng(first.resolve("events/同名.png"), 0x330000);
        writePng(first.resolve("studio-assets/" + EVENT), 0x440000);
        writePng(first.resolve("studio-assets/" + FOCUS), 0x550000);
        writePng(first.resolve("studio-assets/frontline/focus392/atlas00.png"), 0x551111);
        writePng(first.resolve("own.png"), 0x660000);
        writePng(first.resolve("studio-assets/" + PORTRAIT), 0x770000);
        writePng(second.resolve("events/同名.png"), 0x880000);
        writePng(earthBuiltIn.resolve("first/events/同名.png"), 0x990000);
        writePng(other.resolve("first/events/同名.png"), 0xaa0000);
        leader(internal.resolve(PERSON), "全局");
        leader(first.resolve("studio-assets/" + PERSON), "本剧本");

        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, EVENT), 0x330000);
        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, "map/Earth/scenarios/second/events/同名.png"), 0x330000);
        expectImage(ScenarioFocusAuthority.imageFile(FOCUS), 0x550000);
        expectImage(ScenarioFocusAuthority.imageFile("frontline/focuses/atlas00.png"), 0x551111);
        check(!ScenarioStudioMedia.validFocusReference("focuses/../secret.png"), "隔离旧国策图片跳转");
        expectImage(ScenarioFocusAuthority.imageFile("frontline/focuses/scenario/own.png"), 0x660000);
        expectImage(ScenarioStudioMedia.publicInternal(Gdx.files, PORTRAIT), 0x770000);
        check(Leaders399h.read("Imported").getName().equals("本剧本"), "真实领导人反序列化");
        check(Arrays.asList(EventFiles399s.names(new String[0])).contains("Imported"), "编辑器领导人候选");
        check(PBTextInput.iconExists("同名.png"), "游戏编辑器检查选定图像");
        check(!ScenarioStudioMedia.eventInternal(Gdx.files, "UI/events/../../outside.png").exists(), "隔离事件跳转");

        Path escaped = first.resolve("studio-assets/frontline/focuses/escape.png");
        Files.createSymbolicLink(escaped, first.resolve("own.png"));
        check(ScenarioStudioMedia.focusOverride("frontline/focuses/escape.png") == null, "隔离本地符号链接");
        Files.delete(first.resolve("events/同名.png"));
        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, EVENT), 0x440000);
        Files.delete(first.resolve("studio-assets/" + EVENT));
        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, EVENT), 0x110000);
        check(!ScenarioFocusAuthority.imageFile("frontline/focuses/scenario/missing.png").exists(), "专属路径缺失");

        CFG.game.selected = 2;
        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, EVENT), 0x990000);
        check(Leaders399h.read("Imported").getName().equals("全局"), "内置不读取同名本地领导人");
        CFG.game.selected = 0;
        CFG.map.name = "Other/";
        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, EVENT), 0xaa0000);
        CFG.map.name = "Earth/";
        CFG.game.campaignIdentity399s = new CampaignIdentity399s.Identity("Earth/", "second", 2, 1, true);
        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, EVENT), 0x110000);
        CFG.menuManager.inGame = true;
        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, EVENT), 0x880000);
        CFG.game.campaignIdentity399s = new CampaignIdentity399s.Identity("Earth/", "first", 1, 1, true);
        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, EVENT), 0x990000);
        CFG.game.campaignIdentity399s = new CampaignIdentity399s.Identity("Earth/", "first", 0, 1, true);
        expectImage(ScenarioStudioMedia.eventInternal(Gdx.files, EVENT), 0x110000);
        CFG.menuManager.inGame = false;

        Field reload = FocusIcons399n.class.getDeclaredField("reload");
        reload.setAccessible(true);
        ScenarioStudioMedia.beforeFocus();
        reload.setBoolean(null, false);
        ScenarioStudioMedia.portraitChanged();
        writePng(first.resolve("studio-assets/" + FOCUS), 0xbb0000);
        ScenarioStudioMedia.changed();
        ScenarioStudioMedia.beforeFocus();
        check(reload.getBoolean(null) && ScenarioStudioMedia.portraitChanged(), "同名导入的两类图像缓存失效");
        expectImage(ScenarioFocusAuthority.imageFile(FOCUS), 0xbb0000);
        verifyEvents(first, Paths.get(args[1]), Paths.get(args[2]));
        System.out.println("通过真文件素材范围、缓存、跨图/读档，以及 1.11 原生事件分片回读。");
    }

    private static void verifyEvents(Path directory, Path original, Path studioDelta) throws Exception {
        Path event = directory.resolve("events/first_E");
        Files.copy(original, event);
        CFG.eventsManager = new EventsManager();
        ScenarioEvents399s.load(CFG.game.rows);
        Record399e.editor();
        check(CFG.eventsManager.eventsGD.lEvents.isEmpty() && CFG.eventsManager.eventsGD.krContent398j == null,
                "c85 原始分片为可读的真正空表");
        try (ZipFile zip = new ZipFile(studioDelta.toFile())) {
            String path = "assets/map/Earth/scenarios/kaissreich/events/kaissreich_E";
            try (var stream = zip.getInputStream(zip.getEntry(path))) {
                Files.copy(stream, event, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        ScenarioEvents399s.load(CFG.game.rows);
        Record399e.editor();
        Events_GameData data = CFG.eventsManager.eventsGD;
        check(data.lEvents.size() == 1 && data.krContent398j == null, "1.11 普通事件走原生通道");
        data.lEvents.get(0).setEventName("游戏内修改");
        ScenarioEvents399s.write();
        ScenarioEvents399s.load(CFG.game.rows);
        check(CFG.eventsManager.eventsGD.lEvents.get(0).getEventName().equals("游戏内修改"), "编辑器保存后重读");
    }

    private static void leader(Path path, String name) throws Exception {
        Leader_GameData data = new Leader_GameData();
        LeaderOfCiv_GameData record = new LeaderOfCiv_GameData();
        record.setName(name);
        data.setLeaderOfCiv(record);
        Files.createDirectories(path.getParent());
        Files.write(path, CFG.serialize(data));
    }

    private static void writePng(Path path, int rgb) throws Exception {
        Files.createDirectories(path.getParent());
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, rgb);
        ImageIO.write(image, "png", path.toFile());
    }

    private static void expectImage(FileHandle file, int rgb) throws Exception {
        check(file != null && file.exists(), "图像不存在");
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(file.readBytes()));
        check(image != null && (image.getRGB(0, 0) & 0xffffff) == rgb, "图像字节来自错误目录 " + file.path());
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}

final class CFG {
    static final AoCMap map = new AoCMap();
    static final Game game = new Game();
    static final MenuManager menuManager = new MenuManager();
    static final String CREATE_SCENARIO_GAME_DATA_TAG = "first";
    static EventsManager eventsManager;

    static boolean readLocalFiles() { return true; }
    static String extraRandomTag() { return ""; }
    static void exceptionStack(Throwable thrown) { throw new AssertionError(thrown); }

    static Object deserialize(byte[] raw) throws Exception {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(raw))) {
            return in.readObject();
        }
    }

    static byte[] serialize(Object object) throws Exception {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(raw)) {
            out.writeObject(object);
        }
        return raw.toByteArray();
    }
}

final class Game {
    final Game_Scenarios rows = new Game_Scenarios();
    CampaignIdentity399s.Identity campaignIdentity399s;
    int selected;
    int getScenarioID() { return selected; }
    Game_Scenarios getGameScenarios() { return rows; }
}

final class Game_Scenarios {
    final List<String> lScenarios_TagsList = Arrays.asList("first", "second", "first");
    final List<Boolean> isInternal = Arrays.asList(false, false, true);
    String getScenarioTag(int index) { return lScenarios_TagsList.get(index); }
    boolean getScenarioIsInternal(int index) { return isInternal.get(index); }
    int getScenarioEvents(int index) { return 0; }
}

final class AoCMap {
    String name = "Earth/";
    int getActiveMapID() { return 0; }
    int getNumOfMaps() { return 1; }
    String getFile_ActiveMap_Path() { return name; }
}

final class MenuManager {
    boolean inGame;
    boolean getInGameView() { return inGame; }
}
