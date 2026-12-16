package age.of.civilizations2.jakowski.lukasz;

import java.io.*;
import java.util.Arrays;

/** Each invocation uses one converted DEX. No shared class loader or simulation stubs. */
public final class SaveProbe {
    public static void main(String[] args)throws Exception{
        if(args[0].equals("write")){
            try(ObjectOutputStream out=new ObjectOutputStream(new FileOutputStream(args[1]))){
                IndustryRules.Country c=new IndustryRules.Country();
                c.repairShare=.37;
                Save_Provinces_GameData cell=new Save_Provinces_GameData();
                cell.hubRange=3;
                cell.rail361=new int[]{43,4,57,2};
                out.writeObject(c);out.writeObject(cell);
            }
        }else{
            try(ObjectInputStream in=new ObjectInputStream(new FileInputStream(args[1]))){
                IndustryRules.Country c=(IndustryRules.Country)in.readObject();
                Save_Provinces_GameData p=(Save_Provinces_GameData)in.readObject();
                assert Math.abs(c.repairShare-.37)<.0001;
                assert p.hubRange==3 && Arrays.equals(p.rail361,new int[]{43,4,57,2});
                assert c.railJob36==null && p.hubReady36==0 && p.railReady36==0;
            }
            System.out.println("PASS s35 saved industry and province read into s36");
        }
    }
}
