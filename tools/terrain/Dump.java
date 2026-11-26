package age.of.civilizations2.jakowski.lukasz;
import java.io.*; import java.util.*;
public class Dump {
    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]);
        PrintWriter out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(a[1]), "UTF-8"));
        int same = 0, n = 0;
        for (File f : dir.listFiles()) {
            byte[] raw = java.nio.file.Files.readAllBytes(f.toPath());
            ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(raw));
            Province_GameData2 p = (Province_GameData2) in.readObject(); in.close();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            ObjectOutputStream oo = new ObjectOutputStream(bo); oo.writeObject(p); oo.close();
            if (Arrays.equals(bo.toByteArray(), raw)) same++; n++;
            List px = p.px(), py = p.py();
            long sx=0, sy=0; int minx=1<<30,maxx=-(1<<30),miny=1<<30,maxy=-(1<<30);
            for (int i=0;i<px.size();i++){int x=((Number)px.get(i)).intValue(), y=((Number)py.get(i)).intValue(); sx+=x; sy+=y; minx=Math.min(minx,x);maxx=Math.max(maxx,x);miny=Math.min(miny,y);maxy=Math.max(maxy,y);}
            Province_Info_GameData3 inf = p.provinceInfo;
            int cnt = Math.max(1, px.size());
            out.println(f.getName()+"\t"+(sx/cnt)+"\t"+(sy/cnt)+"\t"+minx+"\t"+maxx+"\t"+miny+"\t"+maxy+"\t"+(inf==null?"":inf.iShiftX+"\t"+inf.iShiftY+"\t"+inf.iContinentID+"\t"+inf.iRegionID+"\t"+inf.sTerrainTAG)+"\t"+(p.sea()==null?0:p.sea().size())+"\t"+(p.nb()==null?0:p.nb().size())+"\t"+p.port()+"\t"+px.size()+"\t"+(p.nb()==null?"":p.nb().toString().replace(" ",""))+"\t"+(p.sea()==null?"":p.sea().toString().replace(" ","")));
        }
        out.close();
        System.out.println("roundtrip identical "+same+"/"+n);
    }
}
