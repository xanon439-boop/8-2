package age.of.civilizations2.jakowski.lukasz;

/** v374：全国自动施工、建筑施工顺序从“生产”挪到“建设”页。 */
final class Build374 {
    private Build374() {}

    static void entries(final IndustryUi$Panel p) {
        try {
            p.button("全国自动施工设置 ›", new Runnable() {
                public void run() {
                    ProductionDesk.automaticConstruction(p);
                }
            });
            p.button("建筑施工顺序 ›", new Runnable() {
                public void run() {
                    NativeConstruction.showPriority(p);
                }
            });
        } catch (RuntimeException ex) {
            // 不影响建设页
        }
    }
}
