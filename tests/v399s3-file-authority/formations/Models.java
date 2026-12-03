package age.of.civilizations2.jakowski.lukasz;

class DivisionUi {
    static int templateIndex;

    static class Panel {
        final DivisionModel.State state = new DivisionModel.State();
        DivisionModel.Template working;
        int kind, templateReturn, c;
        String message;
        DivisionModel.State data() { return state; }
        DivisionRuntime.World world() { throw new AssertionError(); }
        void rebuild() {}
        void saveTemplate(boolean refit) { throw new AssertionError(); }
    }
}

class DivisionRuntime {
    static void project(int country) {}
    abstract static class World implements DivisionModel.Resources {}
}

class Designer398s {
    static class Session {
        int history;
    }

    static void remember(Session session) { session.history++; }

    static void lambda$4(DivisionUi.Panel panel, DivisionModel.Template template, Session session, String name) {
        throw new AssertionError();
    }
}
