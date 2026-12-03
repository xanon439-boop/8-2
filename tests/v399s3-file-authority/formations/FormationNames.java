package age.of.civilizations2.jakowski.lukasz;

import java.io.ObjectInputStream;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.zip.ZipFile;

@SuppressWarnings("unchecked")
public final class FormationNames {
    private static final String AUTHOR_NAME = "Infanterie Divisie met Artillerieondersteuning";
    private static final String FORTY = "步".repeat(39) + "𠮷";
    private static final String FORTY_ONE = FORTY + "步";

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    private static Scenario_GameData load(String zip) throws Exception {
        try (var file = new ZipFile(zip);
             var input = new ObjectInputStream(file.getInputStream(file.getEntry("kaissreich/kaissreich")))) {
            return (Scenario_GameData) input.readObject();
        }
    }

    private static DivisionModel.Template checkScenario(String zip) throws Exception {
        Scenario_GameData scenario = load(zip);
        DivisionModel.Template authored = null;
        int divisions = 0;
        for (int i = 0; i < scenario.getCivSize(); i++) {
            ScenarioSetup.Data data = (ScenarioSetup.Data) scenario.initialCountrySetup.get(i);
            if (data == null || data.divisions == null) continue;
            for (Object item : data.divisions.templates) {
                var template = (DivisionModel.Template) item;
                if (!AUTHOR_NAME.equals(template.name)) continue;
                template.copy().validate();
                authored = template;
            }
            for (DivisionModel.Division division : data.divisions.divisions) {
                DivisionModel.Template template = division.template;
                if (!AUTHOR_NAME.equals(template.name)) continue;
                DivisionModel.Template copy = template.copy();
                copy.validate();
                check(copy.name.equals(AUTHOR_NAME), "the imported name stays intact");
                check(Arrays.equals(template.line, copy.line) && Arrays.equals(template.support, copy.support),
                    "validation preserves template parameters");
                divisions++;
            }
        }
        check(authored != null && divisions == 2, "original DEI template and both affected divisions");
        return authored;
    }

    private static void checkInvalid(Runnable operation, String reason) {
        try {
            operation.run();
            throw new AssertionError("accepted " + reason);
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage() != null, reason);
        }
    }

    private static void checkRuntime(DivisionModel.Template authored) {
        DivisionModel.Template bad = authored.copy();
        bad.name = " ";
        checkInvalid(bad::validate, "a blank loaded name");
        bad.name = AUTHOR_NAME;
        bad.line = new int[2];
        checkInvalid(bad::validate, "an invalid grid");
        bad.line = authored.line.clone();
        bad.line[0] = Integer.MAX_VALUE;
        checkInvalid(bad::validate, "an invalid battalion");
        Arrays.fill(bad.line, -1);
        bad.legacyMen = 0;
        checkInvalid(bad::validate, "an empty formation");

        long[] manpower = {100_000}, money = {100_000};
        DivisionModel.Resources resources = (DivisionModel.Resources) Proxy.newProxyInstance(
            FormationNames.class.getClassLoader(), new Class<?>[]{DivisionModel.Resources.class},
            (o, method, args) -> switch (method.getName()) {
                case "manpower" -> {
                    if (args == null) yield manpower[0];
                    manpower[0] = (Long) args[0];
                    yield null;
                }
                case "money" -> {
                    if (args == null) yield money[0];
                    money[0] = (Long) args[0];
                    yield null;
                }
                case "controlled", "connected", "safe", "supplied", "spendRecruit" -> true;
                case "fee" -> 1L;
                case "turn", "waitTurns", "recruitMoveCost" -> 1;
                case "stock" -> 100_000d;
                case "takeGear" -> args[0];
                case "demand", "refundMove", "returnGear" -> null;
                default -> throw new AssertionError("unexpected resource call " + method.getName());
            }
        );
        DivisionModel.State state = new DivisionModel.State();
        check(RecruitLedger.recruit(state, authored.copy(), 1, 1, resources) != null && state.recruits.size() == 1,
            "actual recruitment accepts the imported template");
    }

    private static void checkEditing(DivisionModel.Template authored) throws Exception {
        var panel = new DivisionUi.Panel();
        panel.state.templates.add(authored.copy());
        panel.working = authored.copy();
        panel.working.support[0] = !authored.support[0];
        panel.saveTemplate(false);
        var saved = (DivisionModel.Template) panel.state.templates.get(0);
        check(saved.name.equals(AUTHOR_NAME) && saved.support[0] != authored.support[0], "save a change without renaming");
        check(saved.revision == authored.revision + 1, "normal revision increment");

        panel.working = saved.copy();
        panel.working.name = FORTY_ONE;
        panel.saveTemplate(false);
        check(panel.state.templates.get(0) == saved && panel.working.name.equals(FORTY_ONE)
            && panel.message.contains("40"), "reject a changed name of 41 code points at save");

        panel.working.id++;
        panel.working.name = AUTHOR_NAME;
        panel.saveTemplate(false);
        check(panel.state.templates.size() == 1 && panel.message.contains("40"), "reject a new template with an overlong name");

        panel.working = saved.copy();
        var session = new Designer398s.Session();
        Designer398s.lambda$4(panel, panel.working, session, AUTHOR_NAME);
        check(panel.working.name.equals(AUTHOR_NAME) && session.history == 0, "opening the name editor preserves original name");
        Designer398s.lambda$4(panel, panel.working, session, FORTY_ONE);
        check(panel.working.name.equals(AUTHOR_NAME) && session.history == 0, "modern keyboard rejects 41 code points");
        Designer398s.lambda$4(panel, panel.working, session, FORTY);
        check(panel.working.name.equals(FORTY) && session.history == 1, "modern keyboard accepts 40 code points");
        panel.saveTemplate(false);
        check(((DivisionModel.Template) panel.state.templates.get(0)).name.equals(FORTY), "save the replacement name");

        var keyboard = Class.forName("age.of.civilizations2.jakowski.lukasz.TemplateWorkbench$1$1");
        var constructor = keyboard.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        panel.working = saved.copy();
        panel.working.id++;
        var callback = (EditorKeyboard.Saved) constructor.newInstance(null, panel.working, panel);
        callback.input(FORTY_ONE);
        check(panel.working.name.equals(AUTHOR_NAME) && panel.message.contains("40"), "classic keyboard rejects overlong name");
        callback.input(FORTY);
        panel.saveTemplate(false);
        check(panel.state.templates.size() == 2 && ((DivisionModel.Template) panel.state.templates.get(1)).name.equals(FORTY),
            "classic keyboard and a new template accept 40 code points");
    }

    public static void main(String[] args) throws Exception {
        for (String zip : args) {
            DivisionModel.Template authored = checkScenario(zip);
            checkRuntime(authored);
            checkEditing(authored);
            System.out.println("PASS imported formation, recruitment, edit and rename validation " + zip);
        }
    }
}
