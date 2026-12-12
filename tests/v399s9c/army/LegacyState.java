package age.of.civilizations2.jakowski.lukasz;

import java.io.FileOutputStream;
import java.io.ObjectOutputStream;
import java.util.HashMap;

/** 由上版 JAR 生成没有 hiredGenerals399s9c 字段的存档。 */
public final class LegacyState {
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        var st = new DivisionModel.State();
        st.armySlots = new HashMap<>();
        st.armySlots.put(1L, "slot-general");
        var plan = new BattlePlans.Plan();
        plan.generalId = "plan-general";
        st.battlePlans.add(plan);
        try (var out = new ObjectOutputStream(new FileOutputStream(args[0]))) {
            out.writeObject(st);
        }
    }
}
