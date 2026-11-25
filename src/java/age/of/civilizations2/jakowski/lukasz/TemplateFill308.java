package age.of.civilizations2.jakowski.lukasz;

/**
 * v308：编制编辑器连续填格。往空格放入营或支援连后，选择自动移到下一个空格，
 * 连点同一兵种即可依次填满（例如选第一格后点 7 次步兵、2 次炮兵）。
 * 替换已有格子、移除时不移动选择。
 */
final class TemplateFill308 {
    private TemplateFill308() {}

    static void line(DivisionUi$Panel panel, DivisionModel$Template t, int slot, int choice) {
        boolean empty = TemplateSpecialties.lineType(t, slot) < 0;
        TemplateSpecialties.setLine(t, slot, choice);
        if (!empty || choice < 0 || t.line == null) return;
        try {
            for (int i = slot + 1; i < t.line.length; i++) {
                if (TemplateSpecialties.lineType(t, i) < 0) {
                    panel.slot = i;
                    return;
                }
            }
        } catch (RuntimeException ex) {
            // 保持原选择
        }
    }

    static void support(DivisionUi$Panel panel, DivisionModel$Template t, int slot, int value) {
        int[] before = t.supportSlots();
        boolean empty = before != null && slot >= 0 && slot < before.length && before[slot] < 0;
        t.setSupport(slot, value);
        if (!empty || value < 0) return;
        try {
            int[] after = t.supportSlots();
            for (int i = slot + 1; after != null && i < after.length; i++) {
                if (after[i] < 0) {
                    panel.slot = i;
                    return;
                }
            }
        } catch (RuntimeException ex) {
            // 保持原选择
        }
    }
}
