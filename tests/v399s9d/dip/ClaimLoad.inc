        set(CFG.map,"iMAP_NUM_OF_PROVINCES",List.of(2));
        var keys=List.of(SaveStore399s.key("copy"), SaveStore399s.key("old"));
        boolean paused=mode.equals("paused"), interrupted=mode.equals("interrupted");
        if(interrupted) {
            // 再验证早期每回合六日的四项存档，转换后仍在刚到暴露阈值的时点。
            expect(threshold%2==0,"legacy fixture");
            row.industry.persistedClaims.put(2,new int[]{start,30,threshold/2,-1});
            object(folder.resolve("copy_2X"),civs);
        }
        int loads = paused ? 3 : 2;
        for(int pass=0;pass<loads;pass++) {
            expect(SaveStore399s.load(keys,0,menu),"load");
            expect(!SaveSafe.loadFailed() && CFG.game==game,"host");
            CFG.gameAction.activeTurnAction=Game_Action.TurnStates.INPUT_ORDERS;
            for(int c=1;c<=2;c++) set(game.getCiv(c),"iNumOfProvinces",1);
            WarDiplomacyRules.ensure();
            Politics356.tick(game);
            if(mode.equals("stale")) {
                CFG.FOG_OF_WAR=0;
                if(pass==0) {
                    Diplomacy399s9b.remember(1,2);
                    expect(Diplomacy399s9b.remembered(1)==2,"initial selection");
                    header.iMonth=13;
                    object(folder.resolve("copy_1"),header);
                    SaveStore399s.load(keys,0,menu);
                    expect(SaveSafe.loadFailed() && Diplomacy399s9b.remembered(1)==2,
                            "failed preflight dropped the live selection");
                    System.out.println("D03 invalid preflight retained slot 2");
                    header.iMonth=10;
                    header.sActiveScenarioTag="otherWorld";
                    two.sCivTag="SWE";
                    object(folder.resolve("copy_1"),header);
                    object(folder.resolve("copy_2X"),civs);
                } else {
                    expect(game.getCiv(2).getCivTag().equals("SWE") && Dip400.me()==1,"new slots");
                    expect(Diplomacy399s9b.selectable(1,2) && Diplomacy399s9b.remembered(1)==0,
                            "selection leaked across worlds");
                    System.out.println("D03 successful load cleared visible slot 2");
                }
                continue;
            }

            var cl=WarDiplomacyRules.getClaim(1,2);
            expect(cl.progressTurns==threshold && Claim359.foundAt(cl)==threshold,"threshold");
            boolean dead=mode.equals("dead"), frozen=paused && pass<2;
            if(dead || frozen) {
                int civ=dead && pass==1 ? 1 : 2;
                set(game.getCiv(civ),"iNumOfProvinces",0);
                game.getProvince(1).saveProvinceData.iTrueOwnerOfProvince=frozen ? civ : 0;
            }
            Game_Calendar.TURN_ID++;
            var manager=CFG.menuManager;
            CFG.menuManager=null;
            if(interrupted && pass==0) {
                // 暴露后、进度写入前存档，单靠进度推断会重扣。
                Claim359.tick();
                WarDiplomacyRules.syncPersistence();
            } else {
                WarDiplomacyRules.advanceTurn();
                WarDiplomacyRules.advanceTurn();
            }
            CFG.menuManager=manager;
            float a=game.getCivRelation_OfCivB(1,2), b=game.getCivRelation_OfCivB(2,1);
            int news=Politics356.NEWS.size();
            System.out.println("D01 "+mode+" #"+pass+" progress="+cl.progressTurns+" rel="+a+"/"+b+" news="+news);
            if(frozen || dead) {
                expect(a==0 && b==0 && news==0 && cl.progressTurns==threshold,"inactive penalty");
                expect((WarDiplomacyRules.getClaim(1,2)==null)==dead,"claim retention");
            } else if(interrupted && pass==1) {
                expect(Math.abs(a+14f/3)<0.0001 && b==-14f && news==0,"duplicate exposure");
                expect(cl.progressTurns==threshold+1,"progress after interrupted save");
            } else {
                expect(a==-5f && b==-15f && news==1,"missing or duplicate discovery");
                expect(cl.progressTurns==threshold+(interrupted?0:1),"active progress");
            }
            if(!dead) {
                int[] packed=game.getCiv(1).civGameData.industry.persistedClaims.get(2);
                expect(packed.length==6 && packed[4]==3 && packed[5]==(frozen?0:1),"save receipt");
                header.campaignTension=game.campaignTension;
                header.iTurnID=Game_Calendar.TURN_ID;
                object(folder.resolve("copy_1"),header);
                civs.lCivsData.set(0,game.getCiv(1).civGameData);
                civs.lCivsData.set(1,game.getCiv(2).civGameData);
                object(folder.resolve("copy_2X"),civs);
            }
        }
    }
}
