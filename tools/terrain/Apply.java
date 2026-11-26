package age.of.civilizations2.jakowski.lukasz;
import java.io.*; import java.util.*;
public class Apply {
    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]); File out = new File(a[2]); out.mkdirs();
        Map<String,String> m = new HashMap<String,String>();
        BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(a[1]), "UTF-8"));
        for (String l; (l = br.readLine()) != null; ) { String[] s = l.split("\t", -1); if (s.length >= 2) m.put(s[0], s[1]); }
        br.close();
        int changed = 0, n = 0;
        for (File f : dir.listFiles()) {
            byte[] raw = java.nio.file.Files.readAllBytes(f.toPath());
            ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(raw));
            Province_GameData2 p = (Province_GameData2) in.readObject(); in.close();
            String t = m.get(f.getName());
            byte[] w = raw;
            if (t != null && p.provinceInfo != null && !t.equals("<keep>") && !t.equals(String.valueOf(p.provinceInfo.sTerrainTAG))) {
                p.provinceInfo.sTerrainTAG = t;
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                ObjectOutputStream oo = new ObjectOutputStream(bo); oo.writeObject(p); oo.close();
                w = bo.toByteArray(); changed++;
            }
            java.nio.file.Files.write(new File(out, f.getName()).toPath(), w);
            n++;
        }
        System.out.println("written " + n + " changed " + changed);
    }
}
