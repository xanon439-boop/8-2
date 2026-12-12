        date(1936,1,1);
        Research.load();
        FocusTrees.ensureLoaded();
        System.out.println("case="+"KR"+" research="+Research.catalog.size()+" german_nodes="+FocusTrees.TREES.get("ger").size()+" focusLoadWarning="+FocusSource399s.warning);
        int count=0,collisions=0,failed=0;
        for(String tree:FocusTrees.TREES.keySet()) {
          java.util.Set<String> taken=new java.util.HashSet<>();
          for(FocusTrees.Node n:FocusTrees.TREES.get(tree)) {
            count++;
            if(!taken.add(n.autoRow+"/"+n.autoCol))collisions++;
            try {CampaignRules.parse(n.statEffects,false);}
            catch(IllegalArgumentException bad) {if(failed<2)System.out.println("bad "+n.id+" "+bad);failed++;}
          }
        }
        System.out.println("nodes="+count+" runtimeOverlap="+collisions+" invalidStatEffects="+failed);
        FocusTrees.Node node=FocusTrees.findNode(FocusTrees.TREES.get("ger"),"GER_army_reform_stuff");
        if(node!=null)System.out.println("node="+node.id+" canStart="+FocusTrees.canStart(germany,node)+" days="+FocusClock391.days(node)+" turns="+FocusClock391.displayTurns(node));
        check(failed==0 && collisions==0 && count==1865,"KR catalog");
        coalition();
        Research.State old=(Research.State)CFG.deserialize(java.nio.file.Files.readAllBytes(internal.resolve("legacy.dat")));
        check(old.speed==100 && old.lastTurn==73,"absent speed");
        System.out.println("PASS missing speed field on legacy record");
        java.util.Map<String,Object> repeated=new java.util.LinkedHashMap<>();
        repeated.put("example",java.util.Collections.emptyList());
        repeated.put(" EXAMPLE ",java.util.Collections.emptyList());
        java.util.Map output=new java.util.HashMap();
        try {
            FocusTrees.build399s(repeated,output);
            throw new AssertionError("overwrote normalized key");
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage().contains("example") && output.size()==1,"collision diagnostic");
        }
        System.out.println("PASS normalized key collision rejected");
        for(String v : List.of("0","1","25","100")) {
            CampaignRules.apply(germany,"rate.research set "+v);
            Research.State state=Research.state(germany);
            state.progress.put("rifle1", 5.5);
            state.branchBoost.put("rifle1",2.0);
            state.running[0]="rifle1";
            double before=Research.speed(germany,state);
            game.getCiv(germany).civGameData.researchProjects=(Research.State) CFG.deserialize(CFG.serialize(state));
            state=Research.state(germany);
            check(EventData.read("rate.research",germany)==Double.parseDouble(v),"changed speed");
            check(Research.speed(germany,state)==before && state.progress.get("rifle1")==5.5 &&
                  state.branchBoost.get("rifle1")==2 && "rifle1".equals(state.running[0]),"lost state");
            System.out.println("PASS research save speed="+v+" rate="+before);
        }
        if(!java.nio.file.Files.exists(internal.resolve("world.dat"))) return;
        field(CFG.map,"mapContinents",allocate(Map_Continents.class));
        field(CFG.map.getMapContinents(),"iContinentsSize",7);
        CFG.terrainTypesManager=allocate(TerrainTypesManager.class);
        ArrayList<Province> live=new ArrayList<>();
        try(java.io.DataInputStream bin=new java.io.DataInputStream(java.nio.file.Files.newInputStream(internal.resolve("world.dat")))){
           int n=bin.readInt();int zip=bin.readByte();
           for (int i=0;i<n;i++) {
               byte[] b=new byte[bin.readInt()];bin.readFully(b);
               java.io.InputStream in=new java.io.ByteArrayInputStream(b);
               if(zip==1)in=new java.util.zip.GZIPInputStream(in);
               try(ObjectInputStream stream=new ObjectInputStream(in)){
                 Province_GameData2 row=(Province_GameData2)stream.readObject();
                 live.add(new Province(i,row));
               }
           }
        }
        field(game,"lProvinces",live);
        int asym=0,dup=0,sea=0,land=0,blank=0;
        java.lang.reflect.Method edge=Rail361.class.getDeclaredMethod("adjacent",Province.class,int.class);
        edge.setAccessible(true);
        for(int i=0;i<live.size();i++){
          Province p=live.get(i);
          if(p.getSeaProvince())sea++;else{land++;if(openingOwners.get(i)==0)blank++;}
          java.util.Set<Integer> seen=new java.util.HashSet<>();
          for(int j=0;j<p.getNeighboringProvincesSize();j++){
             int to=p.getNeighboringProvinces(j);
             if(!seen.add(to)){dup++;System.out.println("duplicate "+i+" -> "+to);continue;}
             Province r=live.get(to);
             if(!(Boolean)edge.invoke(null,r,i)){
                boolean bySea=false;
                for(int q=0;q<r.getNeighboringSeaProvincesSize();q++)if(r.getNeighboringSeaProvinces(q)==i)bySea=true;
                if(!bySea) {
                   asym++;
                   System.out.println("asymmetric "+i+"->"+to+" : rail test "+edge.invoke(null,p,to)+"/"+edge.invoke(null,r,i)+" owner slots="+openingOwners.get(i)+"/"+openingOwners.get(to));
                }
             }
          }
        }
        check(asym==0 && dup==0 && sea==281 && land==6315 && blank==0,"Earth adjacency");
        System.out.println("constructed="+live.size()+" sea="+sea+" land="+land+" unassigned land="+blank+" asym="+asym+" repeated="+dup);
    }
}
