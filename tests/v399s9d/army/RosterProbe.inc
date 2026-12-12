    static DivisionModel.Template template;

    static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    static DivisionModel.Division create(int province) throws Exception {
        var d = division(province, template.manpower());
        d.template = template.copy();
        d.equipment = Equipment.recipe(template, d.men);
        Equipment.commit(d);
        return d;
    }

    static BattlePlans.Plan plan(DivisionModel.State state, long slot, long id, boolean marine) {
        var plan = new BattlePlans.Plan();
        plan.armySlot = slot;
        plan.id = id;
        plan.marine = marine;
        plan.enemy = 3;
        plan.front.add(marine ? 3 : 1);
        state.battlePlans.add(plan);
        return plan;
    }

    static void bind(BattlePlans.Plan target) throws Exception {
        ArmyDesk.panel = allocate(DivisionUi.Panel.class);
        ArmyDesk.s = st;
        ArmyDesk.c = ME;
        ArmyDesk.game = CFG.game;
        ArmyDesk.turn = TURN;
        ArmyDesk.mode = 0;
        ArmyDesk.line = target;
        ArmyDesk.slot = target.armySlot;
        check(LandPlanTouch273.openFront(target, new java.util.LinkedHashSet<>()), "地图战线未打开");
        OrderMenu.select("调整分配");
    }

    static void staleRoster() throws Exception {
        long slot = Create379a.empty(st);
        var q = plan(st, slot, 9002, false);
        var delegated = create(1);
        var self = create(1);
        var transit = create(1);
        for (var d : st.divisions) {
            d.volunteerFrom340 = 2;
            q.units.add(d.id);
            st.armyMembers.put(d.id, slot);
        }
        self.volunteerSelf343 = true;
        transit.volunteerTransit343 = 3;
        var bytes = new java.io.ByteArrayOutputStream();
        try (var out = new java.io.ObjectOutputStream(bytes)) {
            out.writeObject(st);
        }
        try (var in = new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray()))) {
            CFG.game.getCiv(ME).civGameData.divisionState = st = (DivisionModel.State)in.readObject();
        }
        ArmySlots.sync(st);
        check(st.divisions.size() == 3 && st.battlePlans.get(0).units.equals(List.of(delegated.id))
                && st.armyMembers.equals(Map.of(delegated.id, slot)), "旧编组未按指挥权恢复");
    }

    static void transfer(String mode) throws Exception {
        long a = Create379a.empty(st), b = Create379a.empty(st);
        var d = create(1);
        var other = create(1);
        boolean visitor = List.of("foreign", "transit", "switch", "changed-authority").contains(mode);
        BattlePlans.Plan source = null;
        if (visitor) {
            d.volunteerFrom340 = 2;
            d.volunteerSelf343 = mode.equals("foreign");
            d.volunteerTransit343 = mode.equals("transit") ? 3 : 0;
        } else {
            if (mode.equals("same-army")) a = b;
            source = plan(st, a, 9001, mode.equals("landing"));
            source.units.add(d.id);
            source.goals.add(2);
            source.enabled = List.of("active", "same-army", "landing").contains(mode);
            source.launched = source.marine;
            if (mode.equals("marshal")) source.marshalGroup389 = 42;
        }
        var target = plan(st, b, 9002, false);
        target.units.add(other.id);
        ArmySlots.sync(st);
        bind(target);
        if (List.of("active", "foreign", "transit", "marshal", "landing").contains(mode)) {
            check(OrderMenu.rows.stream().noneMatch(row -> row.contains(d.name)), "越权候选");
            check(OrderMenu.rows.stream().anyMatch(row -> row.contains(other.name)), "误删己方师");
            OrderMenu.select("确认分配");
            check(target.units.equals(List.of(other.id)), "未选师被加入");
            if (!visitor) {
                check(source.units.equals(List.of(d.id)) && st.armyMembers.get(d.id).equals(a), "调空原计划");
                if (mode.equals("active")) check(source.enabled, "原计划被关闭");
            } else {
                check(!st.armyMembers.containsKey(d.id), "越权编入集团军");
            }
            return;
        }
        OrderMenu.select(d.name);
        if (mode.equals("changed-army")) source.enabled = true;
        if (mode.equals("changed-authority")) Vol340.setSelf(2, ME, true);
        OrderMenu.select("确认分配");
        if (mode.startsWith("changed-")) {
            check(target.units.equals(List.of(other.id)), "确认时未复核权限");
            if (!visitor) check(source.enabled && source.units.equals(List.of(d.id)), "提交后原线变化");
            return;
        }
        check(target.units.equals(List.of(other.id, d.id)) && st.armyMembers.get(d.id).equals(b), "合法调动被拒");
        if (visitor) switchControl(d, other, target);
        else check(source.units.isEmpty(), "原线未移除");
    }

    static void switchControl(DivisionModel.Division d, DivisionModel.Division other, BattlePlans.Plan q) throws Exception {
        int limit = CatalogFilesAuthority.armyLimit();
        for (int i = 1; i < limit; ++i) q.units.add(create(1).id);
        ArmySlots.sync(st);
        check(ArmyLimit389.planCount(st, q) == limit + 1, "授权后人数");
        var order = new DivisionModel.Order();
        order.from = 1;
        order.to = 2;
        order.divisions.addAll(List.of(d.id, other.id));
        order.unitPlanSources = new HashMap<>(Map.of(d.id, q.id, other.id, q.id));
        st.orders.add(order);
        d.moving = other.moving = true;
        q.relief = new HashMap<>(Map.of(d.id, 1, other.id, 1));
        q.pausedUnits = new java.util.HashSet<>(List.of(d.id, other.id));
        q.enabled = true;
        ArmyDesk.picks.add(d.id);
        ArmyDesk.transfer.add(d.id);
        FieldTouch.units.add(d.id);
        Vol340.setSelf(2, ME, true);
        check(!ArmyDesk.picks.contains(d.id) && !ArmyDesk.transfer.contains(d.id)
                && !FieldTouch.units.contains(d.id), "失权师残留于选区");
        check(!st.armyMembers.containsKey(d.id) && !q.units.contains(d.id), "自控残留");
        check(d.volunteerSelf343 && !Army378Ops.fieldUnit(d, ME, ME) && !d.moving, "自控权限");
        check(q.enabled && other.moving && st.orders.size() == 1 && order.divisions.equals(List.of(other.id))
                && order.unitPlanSources.equals(Map.of(other.id, q.id)), "混编命令被清空或仍保留旧命令");
        check(q.relief.equals(Map.of(other.id, 1)) && q.pausedUnits.equals(java.util.Set.of(other.id)), "计划元数据残留");
        ArmyDesk.undo();
        ArmySlots.sync(st);
        int count = ArmyLimit389.planCount(st, q);
        check(count == limit && ArmyLimit389.efficiency(count) == 1.0 && !q.units.contains(d.id), "指挥效率或撤销错误");
        Vol340.setSelf(2, ME, false);
        check(Army378Ops.fieldUnit(d, ME, ME) && !st.armyMembers.containsKey(d.id), "恢复委托");
        System.out.println("authorized=" + (limit + 1) + " self-controlled=" + count + " efficiency=1.0");
    }

    static void recall(String mode) throws Exception {
        var home = CFG.game.getCiv(ME);
        var ally = CFG.game.getCiv(2);
        home.civGameData.iCapitalProvinceID = 1;
        field(Civilization.class, "iNumOfProvinces").setInt(home, 1);
        field(Civilization.class, "lProvinces").set(home, new ArrayList<>(List.of(1)));
        ally.civGameData.divisionState = new DivisionModel.State();
        var abroad = DivisionRuntime.state(2);
        st.sequence = mode.equals("recovery") ? 9002 : 9001;
        abroad.sequence = 9001;
        boolean land = mode.equals("field-recall"), mixed = mode.equals("mixed-launch");
        var d = create(land ? 1 : SEA);
        long old = d.id;
        st.divisions.remove(d);
        abroad.divisions.add(d);
        d.volunteerFrom340 = ME;
        d.volunteerOrigin358 = 70;
        var foreign = plan(abroad, 0, abroad.next(), !land);
        foreign.enabled = true;
        foreign.launched = !land;
        foreign.landingInitial = mixed ? 2 : 1;
        foreign.units.add(old);
        if (mixed) {
            var guard = create(SEA);
            st.divisions.remove(guard);
            abroad.divisions.add(guard);
            foreign.units.add(guard.id);
        }
        var local = plan(st, 0, st.next(), true);
        local.status = "尚未启动";
        ArmySlots.sync(abroad);
        if (!land && !mixed) {
            if (mode.equals("sea-switch")) Vol340.setSelf(ME, 2, true);
            else LandingPlan.abandon(abroad, foreign, "撤回");
            check(d.retreatLanding == foreign.id && foreign.landingRetreating == 1, "撤离未开始");
            d.retreatRoute162 = 123;
            d.retreatPacket180 = d.staged180 = 555;
            d.retreatShipTurn = TURN + 1;
        }
        check(Vol340.recall(ME, 2) == 1 && st.divisions.contains(d), "召回失败");
        check(!abroad.armyMembers.containsKey(old) && !foreign.units.contains(old), "召回后旧编组残留");
        check(d.retreatLanding == 0 && d.retreatPort == 0 && d.retreatRoute162 == 0 && d.retreatPacket180 == 0
                && d.staged180 == 0 && d.retreatShipTurn == 0 && d.volunteerTransit343 == 3 && d.province == 1,
                "撤退或海运状态带回");
        if (mode.equals("roundtrip")) {
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.ObjectOutputStream(bytes)) {
                out.writeObject(st);
                out.writeObject(abroad);
            }
            try (var in = new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray()))) {
                home.civGameData.divisionState = st = (DivisionModel.State)in.readObject();
                ally.civGameData.divisionState = abroad = (DivisionModel.State)in.readObject();
            }
            local = st.battlePlans.get(0);
            foreign = abroad.battlePlans.get(0);
        }
        LandingCombat.retreatCountry(ME);
        check(Vol340.recall(ME, 2) == 0 && foreign.landingRetreating == 0
                && foreign.landingWithdrawn == (land ? 0 : 1) && foreign.landingLost == 0, "旧计划结算次数");
        check(foreign.enabled == mixed && foreign.units.size() == (mixed ? 1 : 0), "召回影响其他师");
        check(local.landingWithdrawn == 0 && local.landingLost == 0 && "尚未启动".equals(local.status), "同号计划串写");
        System.out.println("foreign=" + foreign.id + " withdrawn=" + foreign.landingWithdrawn
                + " remaining=" + foreign.landingRetreating + " home=" + local.id + " " + local.status);
    }

    public static void main(String[] args) throws Exception {
        Gdx.files = new DataFiles(args[0]);
        ((DataFiles)Gdx.files).internal.put("frontline/growth_rules.json",
                new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("/data/growth.json")), "UTF-8"));
        CFG.fontArmy = new com.badlogic.gdx.graphics.g2d.BitmapFont(
                new com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData(),
                new com.badlogic.gdx.graphics.g2d.TextureRegion(), false);
        Zetvl.Configuration = allocate(Zetvl_Configuration.class);
        world();
        template = DivisionModel.standard("步兵", 9, 0);
        template.id = 1234;
        Province province = CFG.game.getProvince(1);
        field(Province.class, "iProvinceID").setInt(province, 1);
        Province_Army owner = allocate(Province_Army.class);
        field(Province_Army.class, "iCivID").setInt(owner, ME);
        field(Province_Army.class, "iArmy").setInt(owner, template.manpower());
        field(Save_Provinces_GameData.class, "iCivsSize").setInt(province.saveProvinceData, 1);
        field(Save_Provinces_GameData.class, "lArmies").set(province.saveProvinceData, new ArrayList<>(List.of(owner)));
        field(IndustryRules.class, "indexedGame").set(null, CFG.game);
        field(SupplyRules.class, "freeze").setInt(null, 1);
        field(SupplyRules.class, "transport").set(null, new boolean[]{false, true});
        field(SupplyRules.class, "supplied").set(null, new boolean[]{false, true});
        new DivisionRuntime.World(ME);
        String mode = args[1];
        if (mode.equals("stale-roster")) staleRoster();
        else if (List.of("recovery", "collision", "roundtrip", "mixed-launch", "field-recall", "sea-switch").contains(mode)) recall(mode);
        else transfer(mode);
        System.out.println("PASS " + mode);
    }
}
