        Path rules=local.resolve("map/Earth/scenarios/transferred/transferred_RULES.json");
        Files.createDirectories(rules.getParent());
        Files.write(rules,"{\"catalogs\":{\"generals\":true}}".getBytes("UTF-8"));
        set(header,"scenarioRules399s",CampaignRules399s.capture("Earth/","transferred",CampaignIdentity399s.LOCAL));
        object(folder.resolve("copy_1"),header);
        var cc=civs.lCivsData.get(0);
        cc.divisionState=new DivisionModel.State();
        object(folder.resolve("copy_2X"),civs);
        menu.loadGame(slot);
        expect(!SaveSafe.loadFailed(),"initial load");
        CFG.toast=new Toast();
        CFG.serviceRibbon_Manager=allocate(ServiceRibbon_Manager.class);
        game.getPlayer(0).statistics_Civ_GameData=allocate(Statistics_Civ_GameData.class);
        set(game.getPlayer(0).statistics_Civ_GameData,"sTag","");
        var st=DivisionRuntime.state(1);
        var army=Create379a.empty(st);
        System.out.println("army="+army+" candidates="+Army400.candidates(1).size());
        var g=Army400.candidates(1).get(0);
        System.out.println("general="+g.id+" costPP="+g.costPP);
        PoliticalPower.set(1,1000);
        System.out.println("original posted="+Army400.generalId(st,army)+" pp="+PoliticalPower.get(1)+" price="+Army400.appointPrice(1,g));
        String result=Army400.doAppoint(1,st,army,g.id);
        System.out.println("first hire reason="+result+" posted="+Army400.generalId(st,army)+" pp="+PoliticalPower.get(1));
        System.out.println("running="+DivisionRuntime.running()+" current="+(st==game.getCiv(1).civGameData.divisionState)+" hires="+st.hiredGenerals399s9c);
        expect(result==null,"appointment failed");
        expect(Army400.doAppoint(1,st,army,"")==null,"resign");
        System.out.println("resign before reload price="+Army400.appointPrice(1,g));
        expect(Army400.doAppoint(1,st,army,g.id)==null,"reappoint");
        System.out.println("reappointed before reload pp="+PoliticalPower.get(1));
        int paid=1000-10*g.costPP;
        expect(paid==PoliticalPower.get(1),"first hire price");
        if(args[2].equals("resigned"))expect(Army400.doAppoint(1,st,army,"")==null,"resign before saving");
        SaveManager.saveGame();
        expect(SaveManager.gameSaved,"prior save");
        menu.loadGame(0);
        expect(!SaveSafe.loadFailed(),"reload current save");
        st=DivisionRuntime.state(1);
        System.out.println("same game="+(CFG.game==game)+" plans="+st.battlePlans.size()+" after load posted="+Army400.generalId(st,army)+" pp="+PoliticalPower.get(1)+" price="+Army400.appointPrice(1,g));
        expect(Army400.appointPrice(1,g)==0&&paid==PoliticalPower.get(1),"rehire quote changed");
        if(!args[2].equals("resigned"))expect(Army400.doAppoint(1,st,army,"")==null,"resign after reload");
        System.out.println("resign after reload price="+Army400.appointPrice(1,g));
        result=Army400.doAppoint(1,st,army,g.id);
        System.out.println("second hire reason="+result+" posted="+Army400.generalId(st,army)+" pp="+PoliticalPower.get(1));
        expect(result==null&&paid==PoliticalPower.get(1),"charged twice");
        // 同一国家编号换到全新师状态，不继承已聘名单。
        game.getCiv(1).civGameData.divisionState=new DivisionModel.State();
        expect(!Generals.isHired(1,g.id),"hire leaked across state");
        {
            try(var stream=new java.io.ObjectInputStream(Files.newInputStream(root.resolve("legacy-state.bin")))) {
                st=(DivisionModel.State)stream.readObject();
            }
            game.getCiv(1).civGameData.divisionState=st;
            st.armySlots.clear();
            st.battlePlans.clear();
            expect(Generals.isHired(1,"slot-general")&&Generals.isHired(1,"plan-general"),"legacy hire missing");
            System.out.println("PASS old UID=1 slot and plan migration");
        }
        System.out.println("PASS G1 "+args[2]);
    }
}
