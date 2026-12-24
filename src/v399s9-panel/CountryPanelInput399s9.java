package age.of.civilizations2.jakowski.lukasz;

/** Hit testing and scroll state for the country panel in top-down pixel coordinates. */
public final class CountryPanelInput399s9 {
    private CountryPanelInput399s9() {}

    public static final class ScrollState {
        public float spiritScrollY;
        public float managementScrollY;
        public int hoveredSpiritIndex = -1;

        public void clampTo(CountryPanelLayout399s9.Layout layout) {
            if (layout == null) {
                return;
            }
            spiritScrollY = clamp(spiritScrollY, layout.spiritScrollMaxY);
            managementScrollY = clamp(managementScrollY, layout.managementScrollMaxY);
        }
    }

    public interface Actions {
        void openFocusTree();
        void onSpiritClick(int index);
        void onDiplomacy();
        void onManagementAction(int index);
    }

    public static boolean click(CountryPanelLayout399s9.Layout layout,
                                CountryPanelRenderer399s9.Model model, ScrollState scroll,
                                float x, float y, Actions actions) {
        if (layout == null || model == null || scroll == null || actions == null) {
            return false;
        }
        if (layout.focusStrip.contains(x, y)) {
            if (!model.isPlayer) {
                return false;
            }
            actions.openFocusTree();
            return true;
        }

        int spiritIndex = spiritAt(layout, scroll, x, y);
        if (spiritIndex >= 0) {
            if (!hasSpirit(model, spiritIndex)) {
                return false;
            }
            scroll.hoveredSpiritIndex = spiritIndex;
            actions.onSpiritClick(spiritIndex);
            return true;
        }

        if (!layout.management.contains(x, y)) {
            return false;
        }
        for (int i = 0; i < layout.managementActionCount; i++) {
            if (!layout.managementHit(i, 0f, scroll.managementScrollY).contains(x, y)) {
                continue;
            }
            if (model.managementActions == null || i >= model.managementActions.size()
                    || !CountryPanelRenderer399s9.isActionAllowed(model, model.managementActions.get(i))) {
                return false;
            }
            if (i == 0) {
                actions.onDiplomacy();
            } else {
                actions.onManagementAction(i);
            }
            return true;
        }
        return false;
    }

    public static boolean scroll(CountryPanelLayout399s9.Layout layout, ScrollState scroll,
                                 float x, float y, float deltaY) {
        if (layout == null || scroll == null || !Float.isFinite(deltaY) || deltaY == 0f) {
            return false;
        }
        if (layout.spiritScrollMaxY > 0f && layout.spiritViewport.contains(x, y)) {
            float before = clamp(scroll.spiritScrollY, layout.spiritScrollMaxY);
            scroll.spiritScrollY = clamp(before + deltaY, layout.spiritScrollMaxY);
            return scroll.spiritScrollY != before;
        }
        if (layout.managementScrollMaxY > 0f && layout.management.contains(x, y)) {
            float before = clamp(scroll.managementScrollY, layout.managementScrollMaxY);
            scroll.managementScrollY = clamp(before + deltaY, layout.managementScrollMaxY);
            return scroll.managementScrollY != before;
        }
        return false;
    }

    public static int updateHover(CountryPanelLayout399s9.Layout layout, ScrollState scroll,
                                  float x, float y) {
        if (scroll == null) {
            return -1;
        }
        scroll.hoveredSpiritIndex = layout == null ? -1 : spiritAt(layout, scroll, x, y);
        return scroll.hoveredSpiritIndex;
    }

    public static int updateHover(CountryPanelLayout399s9.Layout layout,
                                  CountryPanelRenderer399s9.Model model, ScrollState scroll,
                                  float x, float y) {
        if (scroll == null) {
            return -1;
        }
        int index = layout == null ? -1 : spiritAt(layout, scroll, x, y);
        scroll.hoveredSpiritIndex = hasSpirit(model, index) ? index : -1;
        return scroll.hoveredSpiritIndex;
    }

    private static boolean hasSpirit(CountryPanelRenderer399s9.Model model, int index) {
        return model != null && model.spirits != null && index >= 0
                && index < model.spirits.length && model.spirits[index] != null;
    }

    private static int spiritAt(CountryPanelLayout399s9.Layout layout, ScrollState scroll,
                                float x, float y) {
        if (!layout.spiritViewport.contains(x, y)) {
            return -1;
        }
        for (int i = 0; i < layout.spiritCount; i++) {
            if (layout.spiritSlot(i, scroll.spiritScrollY).touch.contains(x, y)) {
                return i;
            }
        }
        return -1;
    }

    private static float clamp(float value, float max) {
        return Float.isNaN(value) ? 0f : Math.max(0f, Math.min(value, max));
    }
}
