package age.of.civilizations2.jakowski.lukasz;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.zip.*;

@SuppressWarnings("unchecked")
public class MapIO {
    static Gson g=new GsonBuilder().serializeNulls().create();
    static Object read(byte[] b) throws Exception {
        try(ObjectInputStream in=new ObjectInputStream(new ByteArrayInputStream(b))) {
            ObjectInputFilter filter=ObjectInputFilter.Config.createFilter("maxdepth=90;maxrefs=3000000;maxarray=300000;java.lang.*;java.util.*;java.util.concurrent.CopyOnWriteArrayList;age.of.civilizations2.jakowski.lukasz.*;!*");in.setObjectInputFilter(f->{var v=filter.checkInput(f);if(v==ObjectInputFilter.Status.REJECTED)System.err.println(f.serialClass());return v;});
            return in.readObject();
        }
    }
    static Object read(ZipFile z,String name)throws Exception{
        try(InputStream in=z.getInputStream(z.getEntry(name))){return read(in.readAllBytes());}
    }
    static byte[] encode(Object obj)throws Exception{
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(ObjectOutputStream out=new ObjectOutputStream(buf)){out.writeObject(obj);}
        return buf.toByteArray();
    }
    static Object get(Object o,String key)throws Exception{
        Field f=o.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(o);
    }
    static void describe(Object o) throws Exception{
        for(Field f:o.getClass().getDeclaredFields()) {
            if(Modifier.isStatic(f.getModifiers()))continue;
            Object v=get(o,f.getName());
            if(v instanceof List l)v="list "+l.size()+" "+l.stream().limit(2).toList();
            if(v instanceof Map m)v="map "+m.size()+" "+m.entrySet().stream().limit(2).toList();
            String s=String.valueOf(v);
            System.out.println(f.getName()+" "+s.substring(0,Math.min(110,s.length())));
        }
    }
    static void dump(ZipFile z, ZipFile sc, Path dir)throws Exception {
        try(BufferedWriter out=Files.newBufferedWriter(dir.resolve("provinces.jsonl"))){
            int n=z.getEntry("data/Earth_10596.idx")!=null?10596:6596;
            for(int i=0;i<n;i++) {
                Object o=read(z,"data/provinces/"+i);
                out.write(g.toJson(o));out.newLine();
            }
        }
        for(ZipEntry file:Collections.list(z.entries())){
            if(!file.getName().matches("data/wasteland_maps/[0-9][a-z0-9]*"))continue;
            Object w=read(z,file.getName());
            Files.writeString(dir.resolve("waste"+Path.of(file.getName()).getFileName()),g.toJson(get(w,"lWastelandProvincesIDs")));
        }
        for(String suffix:List.of("_PD","_C","_Zetvl","_A","_W","")) {
            Object o=read(sc,"kaissreich/kaissreich"+suffix);
            System.out.println(suffix);describe(o);
            if(suffix.equals("")) {
                Scenario_GameData a=(Scenario_GameData)o;
                Files.writeString(dir.resolve("key"),a.depositsMapKey);
                Files.writeString(dir.resolve("caps"),g.toJson(a.lCivsCapitals));
            } else Files.writeString(dir.resolve("scenario"+suffix),g.toJson(o));
        }
    }
    static long mix(long h,int v){return (h^v)*1099511628211L;}
    static long basis=-3750763034362895579L;
    static long point(Province_GameData2 p,int n){
        n=Math.min(n,p.getPointsX().size()-1);
        return ((long)p.getPointsX().get(n)<<32) ^ (p.getPointsY().get(n)&0xffffffffL);
    }
    static long edge(long h,long v){return mix(mix(h,(int)(v>>32)),(int)v);}
    static String xy(long v){return (v>>32)+","+(int)v;}
    static String key(List<Province_GameData2> ps,String initial,Map<Integer,String> shapes){
        long h=basis;
        for(int j=0;j<ps.size();j++){
            Province_GameData2 p=ps.get(j);
            int n=p.getPointsX().size()+1;  // Province duplicates its final vertex before hashing.
            h=mix(mix(h,p.getLevelOfPort() < -1?1:0),n);
            String[] sides=new String[n]; long[] hashes=new long[n];
            for(int i=0;i<n;i++){
                long a=point(p,i),b=point(p,(i+1)%n),u=Math.min(a,b),v=Math.max(a,b);
                sides[i]=xy(u)+"/"+xy(v);
                hashes[i]=edge(edge(basis,u),v);
            }
            Arrays.sort(sides);
            for(String s:sides)for(int c=0;c<s.length();c++)h=mix(h,s.charAt(c));
            long k=mix(basis,n);
            Arrays.sort(hashes);
            for(long v:hashes)k=edge(k,v);
            shapes.put(j,Long.toHexString(k));
        }
        StringBuilder result=new StringBuilder("Earth:"+ps.size()+":shape-"+Long.toHexString(h)+"|");
        for(String rec:initial.split("\\|")[1].split(",")){
            int id=Integer.parseInt(rec.split(":")[0]);
            result.append(id).append(":").append(shapes.get(id)).append(",");
        }
        return result.substring(0,result.length()-1);
    }
    static List<Province_GameData2> parse(Path file)throws Exception{
        List<Province_GameData2> ps=new ArrayList<>();
        try(BufferedReader br=Files.newBufferedReader(file)){
            for(String row;(row=br.readLine())!=null;)ps.add(g.fromJson(row,Province_GameData2.class));
        }
        return ps;
    }
    static void require(boolean b,String msg) {if(!b)throw new AssertionError(msg);}
    static void put(ZipOutputStream out,String name,byte[] bytes)throws Exception{
        out.putNextEntry(new ZipEntry(name));out.write(bytes);out.closeEntry();
    }
    static byte[] gzip(byte[] bytes)throws Exception {
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(GZIPOutputStream out=new GZIPOutputStream(buf)){out.write(bytes);}
        return buf.toByteArray();
    }
    static void emit(ZipFile z,ZipFile sc,Path base)throws Exception{
        List<Province_GameData2> before=parse(base.resolve("provinces.jsonl")),ps=parse(base.resolve("result.jsonl"));
        int n=ps.size();
        int[] parent=Files.lines(base.resolve("parents")).mapToInt(Integer::parseInt).toArray();
        require(n==10596 && parent.length==n && before.size()==6596,"size");
        String original=Files.readString(base.resolve("key"));
        Map<Integer,String> oldHash=new TreeMap<>(),newHash=new TreeMap<>();
        String oldKey=key(before,original,oldHash),newKey=key(ps,original,newHash);
        System.out.println("resource headers "+oldKey.split("\\|")[0]+" "+newKey.split("\\|")[0]);
        require(oldKey.equals(original),"source shape mismatch");
        Files.writeString(base.resolve("key34"),newKey);
        Files.writeString(base.resolve("old-shapes.json"),g.toJson(oldHash));
        Files.writeString(base.resolve("new-shapes.json"),g.toJson(newHash));
        JsonObject masks=g.fromJson(Files.readString(base.resolve("crc.json")),JsonObject.class);
        Method points=EarthAlignment386.class.getDeclaredMethod("pointHash",Province_GameData2.class);
        Method edges=EarthAlignment386.class.getDeclaredMethod("edgeHash",Province_GameData2.class);
        points.setAccessible(true);edges.setAccessible(true);
        ByteArrayOutputStream pack=new ByteArrayOutputStream(),index=new ByteArrayOutputStream();
        DataOutputStream dat=new DataOutputStream(pack),idx=new DataOutputStream(index);
        dat.writeInt(n);dat.writeBoolean(true);idx.writeInt(0x45364131);idx.writeInt(n);
        try(ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(base.resolve("binary.zip")))){
            for(int i=0;i<n;i++){
                Province_GameData2 p=ps.get(i),old=i<6596?before.get(i):p;
                byte[] b=encode(p),gz=gzip(b);
                put(out,"data/provinces/"+i,b);
                dat.writeInt(gz.length);idx.writeInt(pack.size());idx.writeInt(gz.length);idx.writeInt(b.length);
                dat.write(gz);
                idx.writeLong((long)points.invoke(null,old));idx.writeLong((long)points.invoke(null,p));
                idx.writeLong((long)edges.invoke(null,old));idx.writeLong((long)edges.invoke(null,p));
                idx.writeShort(Collections.max(p.getPointsX())-Collections.min(p.getPointsX()));
                idx.writeShort(Collections.max(p.getPointsY())-Collections.min(p.getPointsY()));
                JsonArray m=masks.getAsJsonArray(Integer.toString(i));
                idx.writeBoolean(m!=null);
                Province_Info_GameData3 a=old.provinceInfo;
                idx.writeFloat(a.fGrowthRate);idx.writeInt(a.iRegionID);idx.writeInt(a.iContinentID);
                idx.writeInt(Objects.hashCode(a.sTerrainTAG));
                if(m!=null){
                    require(m.size()==10,"mask count");
                    for(JsonElement v:m)idx.writeInt((int)v.getAsLong());
                }
            }
            idx.writeInt(pack.size());
            put(out,"data/Earth_10596.dat",pack.toByteArray());
            put(out,"data/Earth_10596.idx",index.toByteArray());
            for(ZipEntry e:Collections.list(z.entries())){
                String k=e.getName();
                if(!k.startsWith("data/wasteland_maps/") || e.isDirectory() || k.endsWith("Age_of_Civilizations"))continue;
                Object o=read(z,k);
                List<Integer> wasteland=(List<Integer>)get(o,"lWastelandProvincesIDs");
                Set<Integer> ids=new HashSet<>(wasteland);
                for(int j=6596;j<n;j++)if(ids.contains(parent[j]))wasteland.add(j);
                put(out,k,encode(o));
            }
            String tag="kaissreich/kaissreich";
            Scenario_GameData_Province2 pd=(Scenario_GameData_Province2)read(sc,tag+"_PD");
            Save_Scenarios_Zetvl zet=(Save_Scenarios_Zetvl)read(sc,tag+"_Zetvl");
            Province_Cores_GameData cores=(Province_Cores_GameData)read(sc,tag+"_C");
            Map<Integer,List<Province_Cores_Provinces_GameData>> grouped=new TreeMap<>();
            for(Object o:cores.lProvinces){
                Province_Cores_Provinces_GameData item=(Province_Cores_Provinces_GameData)o;
                grouped.computeIfAbsent(item.iProvinceID,k->new ArrayList<>()).add(item);
            }
            for(int i=6596;i<n;i++){
                int id=parent[i];
                pd.lProvinceOwners.add(pd.lProvinceOwners.get(id));
                zet.provinceCores.add((Province_Core)read(encode(zet.provinceCores.get(id))));
                if(grouped.containsKey(id))for(Province_Cores_Provinces_GameData src:grouped.get(id)){
                    Province_Cores_Provinces_GameData copy=(Province_Cores_Provinces_GameData)read(encode(src));
                    copy.iProvinceID=i;cores.lProvinces.add(copy);
                }
            }
            put(out,tag+"_C",encode(cores));put(out,tag+"_PD",encode(pd));put(out,tag+"_Zetvl",encode(zet));
            System.out.println("Native owners "+pd.lProvinceOwners.size()+", cores "+cores.lProvinces.size()+", Zetvl "+zet.provinceCores.size());
        }
    }
    public static void main(String[] args)throws Exception{
        try(ZipFile z=new ZipFile(args[1]);ZipFile sc=new ZipFile(args[2])) {
            if(args[0].equals("emit"))emit(z,sc,Path.of(args[3]));
            else if(args[0].equals("dump"))dump(z,sc,Path.of(args[3]));
        }
    }
}
