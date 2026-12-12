package age.of.civilizations2.jakowski.lukasz;
public final class Specs {
    public static void main(String[] args) {
        for (EventData.Spec s : EventData.SPECS)
            System.out.println(s.key+"\t"+(s.writable?1:0)+"\t"+(s.integer?1:0)+"\t"+s.hi);
    }
}
