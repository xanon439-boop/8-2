package age.of.civilizations2.jakowski.lukasz;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

final class MigrateOpening {
    public static void main(String[] args) throws Exception {
        Scenario_GameData scenario;
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(Path.of(args[0])))) {
            scenario = (Scenario_GameData) input.readObject();
        }
        for (String line : Files.readAllLines(Path.of(args[1]), StandardCharsets.UTF_8)) {
            String[] fields = line.split("\t");
            int slot = Integer.parseInt(fields[0]);
            if (!fields[1].equals(scenario.lCivsTags.get(slot))) {
                throw new IllegalArgumentException("剧本国家槽位不匹配：" + line);
            }
            ScenarioSetup$Data setup = (ScenarioSetup$Data) scenario.initialCountrySetup.get(slot);
            if (fields[2].equals("population")) {
                if (setup.population398e <= 0) {
                    setup.population398e = Integer.parseInt(fields[3]);
                }
            } else if (fields[2].equals("party")) {
                PartyPolitics$State state = new PartyPolitics$State();
                state.incumbent = fields[3];
                int count = (fields.length - 4) / 2;
                state.parties = new String[count];
                state.shares = new int[count];
                for (int i = 0; i < count; i++) {
                    state.parties[i] = fields[4 + i * 2];
                    state.shares[i] = Integer.parseInt(fields[5 + i * 2]);
                }
                setup.partyOpening185 = state;
            } else {
                throw new IllegalArgumentException("未知开局字段：" + fields[2]);
            }
        }
        try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(Path.of(args[2])))) {
            output.writeObject(scenario);
        }
    }
}
