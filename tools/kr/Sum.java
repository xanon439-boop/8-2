import java.io.*; import java.util.*; import java.lang.reflect.*;
public class Sum {
 static Object g(Object o,String p){ try{ for(String s:p.split("\\.")){ if(o==null) return null; Field f=null; for(Class<?> k=o.getClass();k!=null&&f==null;k=k.getSuperclass()) try{f=k.getDeclaredField(s);}catch(NoSuchFieldException e){} f.setAccessible(true); o=f.get(o);} return o;}catch(Exception e){throw new RuntimeException(p,e);} }
 public static void main(String[] a) throws Exception {
  Object sc; try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(new FileInputStream(a[0])))) { sc = in.readObject(); }
  List tags=(List)g(sc,"lCivsTags"), caps=(List)g(sc,"lCivsCapitals"), hap=(List)g(sc,"lHappiness"), wb=(List)g(sc,"initialWarBases"), tl=(List)g(sc,"lTechnologyLevels"), setups=(List)g(sc,"initialCountrySetup");
  PrintStream out=new PrintStream(System.out,true,"UTF-8");
  for(int i=0;i<tags.size();i++){
   Object d=setups.get(i); int divs=0; long men=0; int tpl=0; int civ=0,mil=0,sites=0,dock=0,ships=0; String laws="",eq="",party="",res="",sp="";Object mp=null;
   if(d!=null){
    List dv=(List)g(d,"divisions.divisions"); if(dv!=null){divs=dv.size(); for(Object x:dv) men+=(Integer)g(x,"men");}
    List t=(List)g(d,"divisions.templates"); if(t!=null) tpl=t.size();
    Object ind=g(d,"industry");
    if(ind!=null){ Map s=(Map)g(ind,"sites"); if(s!=null){ sites=s.size(); for(Object st:s.values()) for(Object f:(List)g(st,"factories")) { if((Boolean)g(f,"military")) mil++; else civ++; } }
      laws=g(ind,"scenarioLaws")+"/"+g(ind,"initialEconomy")+"/"+g(ind,"initialConscription")+"/"+g(ind,"tradeLaw341");
      Object nv=g(ind,"persistedNaval"); if(nv!=null){ dock=(Integer)g(nv,"dockyards"); int[] r=(int[])g(nv,"reserve"); if(r!=null) for(int v:r) ships+=v; Map fl=(Map)g(nv,"fleets"); if(fl!=null) ships+=1000*fl.size(); }
      double[] es=(double[])g(ind,"equipmentStock"); if(es!=null) eq=Arrays.toString(es).replaceAll("\\.\\d+","");
    }
    mp=g(d,"initialManpower"); party=String.valueOf(g(d,"partyOpening185")!=null); res=String.valueOf(g(d,"researchStart")!=null);
    List spl=(List)g(d,"spirits"); if(spl!=null) for(Object x:spl) sp+=g(x,"sName")+";";
   }
   out.println(i+"\t"+tags.get(i)+"\t"+caps.get(i)+"\th"+hap.get(i)+"\tw"+wb.get(i)+"\tt"+(tl==null?"":tl.get(i))+"\tdiv"+divs+"\tmen"+men+"\ttpl"+tpl+"\tciv"+civ+"\tmil"+mil+"\tsites"+sites+"\tdock"+dock+"\tships"+ships+"\tlaw"+laws+"\tmp"+mp+"\tparty"+party+"\tres"+res+"\teq"+eq+"\tsp"+sp);
  }
 }}
