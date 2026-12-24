package age.of.civilizations2.jakowski.lukasz;

/** Organization recovery during the existing once-per-turn replenishment pass. */
final class Recovery399s25 {
    private Recovery399s25() {}

    static boolean blocked(DivisionModel$Division d, int turn) {
        // All three timestamps start at Integer.MIN_VALUE. Avoid subtracting
        // them from turn in int arithmetic, including on the opening turn.
        long previous = (long) turn - 1L;
        return d.lastCombat >= previous || d.lastAdvanceTurn >= previous
                || d.retreatTurn >= previous || Land397l.pending(d);
    }

    static boolean skipNormal(DivisionModel$Division d, DivisionModel$Resources resources) {
        // A failed rally can still be in its cooldown or at its organization
        // cap. An expired or exhausted budget allows ordinary recovery again.
        int turn = resources.turn();
        return blocked(d, turn) || DivisionManeuver.remaining(d, turn) > 0.0;
    }

    static double normal(double adjusted) {
        // Keep the campaign and template modifiers. Limit legacy templates
        // whose unscaled recovery is 50.
        return Math.min(6.0, adjusted * 0.25);
    }
}
