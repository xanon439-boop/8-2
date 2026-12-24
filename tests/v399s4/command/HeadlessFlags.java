package age.of.civilizations2.jakowski.lukasz;

// CFG constructs this renderer at startup. The regression runs without OpenGL.
class UnionFlagsToGenerate_Manager {}

// Keep the native history event while skipping glyph measurement without a font atlas.
class HistoryLog_Peace extends HistoryLog {
    protected HistoryLog_Peace(int first, int second) {
        historyLog_Type = HistoryLog_Types.TRUCE;
        iCivA = first;
        iCivB = second;
    }
}
