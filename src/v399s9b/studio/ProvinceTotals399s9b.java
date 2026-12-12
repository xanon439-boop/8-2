package age.of.civilizations2.jakowski.lukasz;

final class ProvinceTotals399s9b {
    private ProvinceTotals399s9b() {}

    // 省份面板与开局文件都填写总量。按最大余数分配，余数相同沿用原族群顺序。
    static void set(Province province, int target) {
        Province_Population pop = province.getPopulationData();
        int total = pop.getPopulation();
        if (target == total) return;
        if (target == 0) {
            pop.clearData();
            return;
        }
        if (total == 0) {
            pop.setPopulationOfCivID(province.getCivID(), target);
            return;
        }
        int size = pop.getNationalitiesSize();
        int[] countries = new int[size];
        int[] counts = new int[size];
        int[] remainders = new int[size];
        int left = target;
        for (int i = 0; i < size; ++i) {
            countries[i] = pop.getCivID(i);
            long amount = (long) target * pop.getPopulationID(i);
            counts[i] = (int) (amount / total);
            remainders[i] = (int) (amount % total);
            left -= counts[i];
        }
        while (left > 0) {
            int best = 0;
            for (int i = 1; i < size; ++i) {
                if (remainders[i] > remainders[best]) best = i;
            }
            counts[best]++;
            remainders[best] = -1;
            --left;
        }
        pop.clearData();
        for (int i = 0; i < size; ++i) {
            if (counts[i] > 0) pop.setPopulationOfCivID(countries[i], counts[i]);
        }
    }
}
