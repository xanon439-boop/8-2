    static void conference(boolean defenders, boolean reverse, int lord, int[] original,
                           int[] score, int... expected) throws Exception {
        fresh();
        War_GameData war=defenders ? new War_GameData(1,2) : new War_GameData(2,1);
        for (int id : new int[]{3,4}) {
            if(defenders) war.addDefender(id); else war.addAggressor(id);
        }
        CFG.game.wars.add(war);
        CFG.game.getCiv(3).lord=lord;
        var ledger=WarDiplomacyRules.ledger(war);
        var p=new PeaceTreaty_Data();
        p.scoreCountDefenders=defenders;
        var data=p.peaceTreatyGameData;
        data.iWarID=0;
        var rows=defenders ? data.lCivsDemands_Defenders : data.lCivsDemands_Aggressors;
        for (int id : reverse ? new int[]{4,3,2} : new int[]{2,3,4}) {
            var row=new PeaceTreaty_Demands(id,0);
            row.iTotalNumOfVicotryPoints=row.iVictoryPointsLeft=original[id-2];
            rows.add(row);
            if(score[id-2]>0) ledger.score.put(id,(double)score[id-2]);
        }
        var old=new HashMap<>(ledger.score);
        for(int pass=0;pass<2;pass++) {
            if(pass==0) WarDiplomacyRules.onInitPeaceTreaty(p);
            else WarDiplomacyRules.applyWarParticipationScores(p,war);
            int[] actual=new int[3];
            for(var row:rows) {
                expect(row.iTotalNumOfVicotryPoints==row.iVictoryPointsLeft,"remaining budget");
                actual[row.iCivID-2]=row.iVictoryPointsLeft;
            }
            expect(Arrays.equals(actual,expected),Arrays.toString(actual)+" expected "+Arrays.toString(expected));
            expect(ledger.score.equals(old),"rewrote war ledger");
        }
    }
    public static void main(String[] args)throws Exception {
        for(boolean defenders:new boolean[]{false,true}) for(boolean reverse:new boolean[]{false,true}) {
            int[] full={100,0,0}, empty={0,0,0}, even={10,10,10}, uneven={10,0,0};
            conference(defenders,reverse,3,full,uneven,98,1,1);
            conference(defenders,reverse,3,full,even,34,33,33);
            conference(defenders,reverse,3,new int[]{2,0,0},new int[]{8,9,7},1,1,0);
            conference(defenders,reverse,3,new int[]{60,30,10},empty,60,30,10);
            conference(defenders,reverse,3,empty,empty,0,0,0);
            conference(defenders,reverse,3,empty,even,34,33,33);
            conference(defenders,reverse,2,new int[]{60,30,10},empty,90,0,10);
            conference(defenders,reverse,2,full,new int[]{0,30,10},75,0,25);
            conference(defenders,reverse,1,full,even,34,33,33);
        }
        System.out.println("D02 PASS 36 cases x 2 allocations, both sides, ties, small pools, no scores, puppet credits");
    }
}
