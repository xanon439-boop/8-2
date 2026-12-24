package age.of.civilizations2.jakowski.lukasz;

import java.util.Iterator;

final class Tension392 {
    private static final int WAR = 0, FOCUS = 3;

    private Tension392() {}

    static void migrate(TensionBalance$Snapshot ledger) {
        if (ledger.sourcesMigrated392) return;
        synchronized (ledger) {
            if (ledger.sourcesMigrated392) return;
            if (ledger.tensionPending390 != null) {
                Iterator<?> pending = ledger.tensionPending390.iterator();
                while (pending.hasNext()) {
                    Object item = pending.next();
                    if (!(item instanceof Tension390$Change)) {
                        pending.remove();
                        continue;
                    }
                    Tension390$Change change = (Tension390$Change) item;
                    if (change.kind != WAR && change.kind != FOCUS) pending.remove();
                }
            }
            ledger.deferredClaims = 0f;
            ledger.deferredApplied = 0f;
            ledger.tensionClaims390 = null;
            ledger.sourcesMigrated392 = true;
        }
    }
}
