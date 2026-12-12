package age.of.civilizations2.jakowski.lukasz;
import java.io.*;

public class OldPolicy {
    public static void main(String[] args)throws Exception {
        IndustryRules.Country country = new IndustryRules.Country();
        country.occLawPrev341=0;
        country.occLaw341=2;
        country.occLawTurn341=95;
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(args[0]))) {
            out.writeObject(country);
        }
    }
}
