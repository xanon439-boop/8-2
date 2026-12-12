        boolean single = args[1].equals("single");
        int slot = single ? 1 : 0;
        var two = authoredCountry();
        two.sCivTag = "FRA_工";
        civs.lCivsData.add(two);
        diplomacy.lCivsDiploData.add(authoredDiplomacy());
        legacy.lCivsData.add(two);
        legacy.lCivsDiploData.add(authoredDiplomacy());
        object(folder.resolve("copy_2X"), civs);
        object(folder.resolve("copy_3"), diplomacy);
        menu.loadGame(0);
        expect(!SaveSafe.loadFailed(), "source campaign failed");
        header.iTurnID = 41;
        header.sActiveScenarioTag = "candidate";
        object(folder.resolve("copy_1"), header);
        var original = game.campaignIdentity399s;
        for (String mode : List.of("nullSide","emptySide","nullMember","invalidMember","crossedMember",
                "emptyTag","blankTag","duplicateTag","nullCredits","invalidOwner","invalidScorer",
                "negative","infinite","nan","nullScore","valid","validScore")) {
            var wars = new Save_GameData_7();
            var w = war(1);
            wars.lWars.add(w);
            switch (mode) {
                case "valid": break;
                case "nullSide": set(w,"lDefenders",null); break;
                case "emptySide": set(w,"lAggressors",new ArrayList<>()); break;
                case "nullMember": set(w,"lDefenders",new ArrayList<>(java.util.Arrays.asList((WarCiv_GameData)null))); break;
                case "invalidMember": set(w,"lDefenders",new ArrayList<>(List.of(new WarCiv_GameData(3)))); break;
                case "crossedMember": set(w,"lDefenders",new ArrayList<>(List.of(new WarCiv_GameData(1)))); break;
                case "emptyTag": w.WAR_TAG = null; break;
                case "blankTag": w.WAR_TAG = " "; break;
                case "duplicateTag": wars.lWars.add(war(1)); break;
                default:
                    Double value = 1.0;
                    if (mode.equals("nullScore")) value = null;
                    if (mode.equals("negative")) value = -1.0;
                    if (mode.equals("infinite")) value = Double.POSITIVE_INFINITY;
                    if (mode.equals("nan")) value = Double.NaN;
                    var by = new java.util.HashMap<Integer,Double>();
                    by.put(mode.equals("invalidScorer") ? 3 : 1, value);
                    w.occupationBy399s9b = new java.util.HashMap<>();
                    w.occupationBy399s9b.put(mode.equals("invalidOwner") ? 0 : 2, mode.equals("nullCredits") ? null : by);
            }
            if (single) {
                legacy.lWars = wars.lWars;
                object(old.resolve("old"), legacy);
            } else {
                object(folder.resolve("copy_7"), wars);
            }
            menu.loadGame(slot);
            boolean valid = mode.equals("valid") || mode.equals("validScore");
            System.out.println(args[1] + " " + mode + " rejected=" + SaveSafe.loadFailed()
                    + " turn=" + Game_Calendar.TURN_ID + " wars=" + game.getWarsSize());
            expect(SaveSafe.loadFailed() != valid, mode + " rejected state");
            if (valid) {
                expect(game.getWarsSize() == 1 && Game_Calendar.TURN_ID == (single ? 16 : 41), "valid war missing");
                var ledger = WarDiplomacyRules.ledger(game.getWar(0));
                if (mode.equals("validScore")) expect(ledger.occupationBy.get(2).get(1) == 1.0, "score lost");
            } else {
                expect(game.campaignIdentity399s == original && Game_Calendar.TURN_ID == 23 && game.getWarsSize() == 0,
                        "invalid save replaced the current campaign");
            }
        }
    }
}
