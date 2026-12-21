package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;

@SuppressWarnings("unchecked")
public final class Hoi4MobileCmd517 {
    public static final int MODE_NONE=0, MODE_QUICK_FRONT=1, MODE_QUICK_ATTACK=2, MODE_LONG_BOX=3;
    private static int mode, sx, sy, x, y, lastTapProv, used, px, py;
    private static long modeSlot, downTime, lastTapNs, pulseTime;
    private static int lastTapX, lastTapY, lastMapX, lastMapY;
    private static int badgeCount=-1;
    private static String badgeText;
    private static final Color brass=new Color(1f,.84f,.48f,1f);
    private static long lastTapSlot;
    private static boolean longPressArm, suppressUntilUp, waitAllPointersUp;
    private static boolean down, dragged, inUp, friendly, quickAttackStarted;
    private static final float[] trail=new float[512];
    private static final Color saved=new Color();
    private static Texture white;
    private Hoi4MobileCmd517() {}

    public static int getMode() { return mode; }
    public static int getSelectedCount() { return FieldTouch.units.size(); }
    public static long getActiveArmySlot() { return ArmyDesk.slot; }
    public static int getArmyUnitCount(long s) { return Hoi4ArmyQuick517.getArmyUnitCount(s); }
    public static int getUnassignedCount() { return Hoi4ArmyQuick517.getUnassignedCount(); }
    public static boolean hasActivePlan(long s) { return Hoi4ArmyQuick517.hasActivePlan(s); }
    public static boolean isPlanExecuting(long s) { return Hoi4ArmyQuick517.isPlanExecuting(s); }
    public static int getPlanStance(long s) { return Hoi4ArmyQuick517.getPlanStance(s); }
    public static void toggleExecute(long s) { Hoi4ArmyQuick517.toggleExecute(s); }
    public static void cycleStance(long s) { Hoi4ArmyQuick517.cycleStance(s); }
    public static int quickFillArmy(long s) { return Hoi4ArmyQuick517.quickFillArmy(s); }
    public static void clearArmyOrders(long s) { Hoi4ArmyQuick517.clearArmyOrders(s); }
    public static void selectArmyUnits(long s) { Hoi4ArmyQuick517.selectArmyUnits(s); }
    public static void openLegacyArmyDesk(long s) { cancelMode(); Hoi4ArmyQuick517.openLegacyArmyDesk(s); }
    public static boolean onCreateFromDock() { return Hoi4ArmyQuick517.quickCreateFromDock(); }
    public static int nextStance(int n) { return Hoi4ArmyQuick517.nextStance(n); }
    public static int capJoinCount(int n,int k,int limit) { return Hoi4ArmyQuick517.capJoinCount(n,k,limit); }
    public static boolean canShowTacticalHud() { return !Vol343.active() && Hoi4ArmyQuick517.currentCiv()>0; }

    public static boolean isTapWithinSlop(int dx,int dy,int slop) {
        return slop>=0 && (double)dx*dx+(double)dy*dy<=(double)slop*slop;
    }
    public static boolean shouldTriggerLongPress(long elapsed,int dx,int dy,int slop) {
        return elapsed>=320 && isTapWithinSlop(dx,dy,slop);
    }
    public static boolean isDoubleTap(long elapsed,int previous,int current) {
        return elapsed>=0 && elapsed<=380 && current>0 && previous==current;
    }
    public static boolean isDoubleTapWithinDist(long lastNs,long nowNs,int lastKey,int curKey,int dx,int dy,int maxDist) {
        long elapsed=nowNs-lastNs;
        return elapsed>=0 && elapsed<=380000000L && isDoubleTap(elapsed/1000000L,lastKey,curKey)
                && isTapWithinSlop(dx,dy,maxDist);
    }
    private static long now() { return System.nanoTime()/1000000L; }
    private static int slop() { return Math.max(10,Math.min(CFG.GAME_WIDTH,CFG.GAME_HEIGHT)/60); }
    private static void play(int sound) { Hoi4Sound515.tryPlay(CFG.soundsManager,sound,1f); }
    public static void cancelMode() {
        if ((quickAttackStarted && ArmyDesk.mode!=0) || (mode==MODE_QUICK_ATTACK && ArmyDesk.mode==2)) {
            ArmyDesk.clearMode();
        }
        quickAttackStarted=false;
        down=dragged=longPressArm=false;
        mode=used=lastTapProv=0;
        modeSlot=0;
    }
    public static void cancelGesture() {
        down=dragged=longPressArm=inUp=false;
        suppressUntilUp=waitAllPointersUp=true;
        lastTapProv=used=0;
        if (mode==MODE_LONG_BOX || mode==MODE_QUICK_ATTACK || quickAttackStarted) cancelMode();
    }
    public static void resetAll() {
        cancelGesture();
        mode=MODE_NONE;
        modeSlot=0L;
        pulseTime=lastTapNs=lastTapSlot=0L;
        px=py=lastTapX=lastTapY=0;
        friendly=false;
        Hoi4ArmyQuick517.resetClearArm();
    }
    private static boolean anyPointerTouched() {
        return touchedFrom(0);
    }
    private static boolean touchedFrom(int first) {
        if (Gdx.input!=null) {
            for (int i = first, n = Gdx.input.getMaxPointers(); i < n; i++) if (Gdx.input.isTouched(i)) return true;
        }
        return false;
    }
    private static void unlockIfReleased() {
        if (waitAllPointersUp && !anyPointerTouched()) {
            waitAllPointersUp=suppressUntilUp=false;
        }
    }
    private static boolean blocked() {
        if (FieldTouch.pinch || touchedFrom(1) || !FieldTouch.canBox() || !canShowTacticalHud()
                || ResourceMap.active() || FieldTouch.editing()) return true;
        if (mode!=MODE_QUICK_ATTACK || !quickAttackStarted) return !FieldTouch.permitted();
        // Native permitted() rejects every nonzero ArmyDesk mode, including our own stroke.
        return ArmyDesk.mode!=2 || !DivisionTouch.inputReady() || HudInput399s.mapModes(CFG.menuManager)
                || !MapRail.mapPointerEnabled() || SeaMap.specialPicking()
                || (OrderMenu.active!=null && OrderMenu.active.open);
    }
    public static void clearAllSelectionAndMode() {
        cancelMode();
        FieldTouch.tracking=false;
        FieldTouch.units.clear();
        FieldTouch.refreshSelection();
        ArmyDesk.slot=0;
        ArmyDesk.panel=null;
    }
    public static void startQuickFront(long slot) {
        cancelMode();
        if (slot>0) { modeSlot=slot; mode=MODE_QUICK_FRONT; }
    }
    public static void startQuickAttack(long slot) {
        if (!Hoi4ArmyQuick517.canStartQuickAttack(slot)) {
            Hoi4ArmyQuick517.setFeedback("请先点「前线」沿边境布防");
            return;
        }
        cancelMode();
        mode=MODE_QUICK_ATTACK;
        modeSlot=slot;
        used=0;
        quickAttackStarted=false;
    }
    public static boolean onTapArmyCard(long slot) {
        if (slot<=0) return false;
        cancelMode();
        boolean repeat=getActiveArmySlot()==slot;
        DivisionModel$State state=Hoi4ArmyQuick517.currentState();
        if (!Hoi4ArmyQuick517.bindArmyDesk(state)) return false;
        ArmyDesk.pickArmy(slot);
        if (ArmyDesk.panel!=null) {
            ArmyDesk.end();
            if (!Hoi4ArmyQuick517.bindArmyDesk(state)) return false;
            ArmyDesk.pickArmy(slot);
        }
        if (repeat) selectArmyUnits(slot);
        play(SoundsManager.SOUND_CLICK);
        return true;
    }
    private static void pulse(boolean own) {
        px=x; py=y; friendly=own; pulseTime=now();
    }
    public static boolean onSingleTapOrder() {
        if (suppressUntilUp || FieldTouch.button>0 || blocked() || mode!=MODE_NONE
                || FieldTouch.units==null || FieldTouch.units.isEmpty()) return false;
        if (findHitCounter(Tilt381.screenX,Tilt381.screenY)>=0) return false;
        int civ=Hoi4ArmyQuick517.currentCiv(), target=FieldTouch.point();
        if (civ<=0 || FieldTouch.civ!=civ || target<=0 || target>=CFG.game.getProvincesSize()
                || SeaMap.sea(target) || !FrontlineRules.visible(target)) return false;
        List<?> stationed=DivisionMap.located(FieldTouch.civ,target);
        if (stationed!=null && !stationed.isEmpty()) return false;
        DivisionModel$State state=Hoi4ArmyQuick517.currentState();
        if (state==null) return false;
        for (Object item:state.divisions) {
            DivisionModel$Division d=(DivisionModel$Division)item;
            if (d==null || d.men<=0 || d.province==target || !FieldTouch.units.contains(d.id)) continue;
            boolean own=ArmySlots.owner(target)==civ;
            LandMarch.confirm(target);
            pulse(own);
            play(own ? SoundsManager.SOUND_MOVE_ARMY : SoundsManager.SOUND_WAR);
            return true;
        }
        return false;
    }

    // left, top, right (exclusive), bottom (exclusive), province, civilization.
    // Reused on the input/render thread. Choose the world copy nearest the query.
    private static double left,top,right,bottom;
    private static boolean project(int i,double center) {
        int[] boxes=FrontRoster.unitBoxes;
        left=boxes[i]; top=boxes[i+1]; right=boxes[i+2]; bottom=boxes[i+3];
        if (right<=left || bottom<=top) return false;
        if (UprightCounters.screenBoxes.get(i/6)) return true;
        double scale=CFG.map.getMapScale().getCurrentScale();
        if (!(scale>0)) return false;
        double ox=CFG.map.getMapCoordinates().getPosX(), oy=CFG.map.getMapCoordinates().getPosY();
        double width=CFG.map.getMapBG().getWidth();
        if (width>0) ox+=width*Math.rint((center/scale-ox-(left+right)*.5)/width);
        left=(left+ox)*scale; right=(right+ox)*scale;
        top=(top+oy)*scale; bottom=(bottom+oy)*scale;
        return true;
    }
    private static int findHitCounter(int sx,int sy) {
        int civ=Hoi4ArmyQuick517.currentCiv();
        for (int pass=0;pass<2;pass++) {
            int pad=pass==0 ? 0 : (FieldTouch.units.isEmpty() ? Math.min(slop(),14) : Math.min(slop()/2,8));
            int best=-1;
            double distance=Double.MAX_VALUE;
            for (int i=FrontRoster.unitCount-6;i>=0;i-=6) {
                if (FrontRoster.unitBoxes[i+5]!=civ || !project(i,sx)) continue;
                if (sx<left-pad || sx>=right+pad || sy<top-pad || sy>=bottom+pad) continue;
                double dx=sx-(left+right)*.5, dy=sy-(top+bottom)*.5, d=dx*dx+dy*dy;
                if (d<distance) { distance=d; best=i; }
            }
            if (best>=0) return best;
        }
        return -1;
    }
    private static final java.util.BitSet hitCounters=new java.util.BitSet(65536);
    private static int cachedL,cachedT,cachedR,cachedB,cachedSize=-1,cachedGeneration,cachedCount;
    public static int getLongBoxCount() { return mode==MODE_LONG_BOX ? box(false) : 0; }
    private static int box(boolean apply) {
        int l=Math.min(sx,x), r=Math.max(sx,x), t=Math.min(sy,y), b=Math.max(sy,y);
        int size=FrontRoster.unitCount;
        if (!apply && cachedGeneration==FrontRoster.generation && cachedSize==size && cachedL==l && cachedR==r && cachedT==t && cachedB==b)
            return cachedCount;
        DivisionModel$State s=Hoi4ArmyQuick517.currentState();
        if (s==null) return 0;
        int civ=Hoi4ArmyQuick517.currentCiv(), count=0;
        if (apply) { FieldTouch.civ=civ; FieldTouch.units.clear(); }
        int[] boxes=FrontRoster.unitBoxes;
        hitCounters.clear();
        for (int i=0;i<size;i+=6) {
            if (boxes[i+5]!=civ || boxes[i+4]<=0 || !project(i,(l+(double)r)*.5)) continue;
            if (left<=r && right>l && top<=b && bottom>t) hitCounters.set(i/6);
        }
        for (int i=0;i<s.divisions.size();i++) {
            DivisionModel$Division d=(DivisionModel$Division)s.divisions.get(i);
            if (d==null || d.men<=0 || d.province<=0) continue;
            for (int k=hitCounters.nextSetBit(0);k>=0;k=hitCounters.nextSetBit(k+1)) {
                int boxIdx=k*6;
                if (boxes[boxIdx+4]!=d.province || !FieldTouch.matches(boxIdx,d)) continue;
                count++;
                if (apply) FieldTouch.units.add(d.id);
                break;
            }
        }
        if (apply) FieldTouch.refreshSelection();
        else {
            cachedL=l; cachedR=r; cachedT=t; cachedB=b;
            cachedGeneration=FrontRoster.generation; cachedSize=size; cachedCount=count;
        }
        return count;
    }
    private static void hold() {
        if (!down || suppressUntilUp) return;
        if (FieldTouch.button>0 || blocked()) { resetAll(); return; }
        if (longPressArm && !dragged && mode==MODE_NONE && shouldTriggerLongPress((System.nanoTime()-downTime)/1000000L,x-sx,y-sy,slop())) {
            longPressArm=false;
            cachedSize=-1;
            mode=MODE_LONG_BOX;
            FieldTouch.tracking=false;
        }
    }
    private static void sample(int mapX,int mapY) {
        // Screen pixels determine spacing. ArmyDesk takes map coordinates.
        if (used>=2) {
            double dx=x-trail[used-2], dy=y-trail[used-1];
            double dist2=dx*dx+dy*dy;
            if (dist2>24*24) {
                int steps=Math.min(7,(int)Math.ceil(Math.sqrt(dist2)/24.0));
                for (int i=1;i<steps;i++) {
                    int ix=(int)Math.round(lastMapX+((double)mapX-lastMapX)*i/steps);
                    int iy=(int)Math.round(lastMapY+((double)mapY-lastMapY)*i/steps);
                    ArmyDesk.sample(ix,iy);
                }
            }
        }
        ArmyDesk.sample(mapX,mapY);
        lastMapX=mapX; lastMapY=mapY;
        if (used>0 && trail[used-2]==x && trail[used-1]==y) return;
        if (used==trail.length) used-=2;
        trail[used++]=x; trail[used++]=y;
    }
    public static boolean onFieldDown(Map_TouchManager map,int a,int b) {
        if (FieldTouch.button>0 || blocked()) {
            resetAll();
            return false;
        }
        if (waitAllPointersUp) return false;
        longPressArm=mode==MODE_NONE;
        sx=x=Tilt381.screenX; sy=y=Tilt381.screenY; downTime=System.nanoTime(); down=true; dragged=false;
        if (mode!=MODE_QUICK_ATTACK) return false;
        if (!Hoi4ArmyQuick517.beginQuickAttack(modeSlot)) { cancelMode(); return true; }
        quickAttackStarted=true;
        sample(a,b);
        return true;
    }
    public static boolean onFieldMove(int a,int b) {
        if (inUp || !down) return false;
        x=Tilt381.screenX; y=Tilt381.screenY;
        if (FieldTouch.button>0 || blocked()) { resetAll(); return false; }
        if (mode==MODE_QUICK_ATTACK) {
            sample(a,b);
            return true;
        }
        if (!isTapWithinSlop(x-sx,y-sy,slop())) {
            dragged=true;
            longPressArm=false;
        }
        hold();
        return mode==MODE_LONG_BOX;
    }
    public static boolean onFieldUp(int a,int b) {
        if (suppressUntilUp) {
            unlockIfReleased();
            return false;
        }
        if (inUp) return false;
        if (!down) return false;
        if (FieldTouch.button>0 || blocked()) {
            if (mode==MODE_QUICK_ATTACK) Hoi4ArmyQuick517.setFeedback("地图操作受限，进攻线已取消");
            resetAll();
            return false;
        }
        inUp=true;
        try {
            x=Tilt381.screenX; y=Tilt381.screenY;
            hold();
            if (!down) return false;
            down=longPressArm=false;
            if (mode==MODE_LONG_BOX) {
                if (isTapWithinSlop(x-sx,y-sy,slop())) {
                    cancelMode();
                    FieldTouch.x=a; FieldTouch.y=b;
                    if (FieldTouch.permitted()) FieldTouch.command();
                    return true;
                }
                box(true);
                cancelMode();
                return true;
            }
            if (mode==MODE_QUICK_ATTACK) {
                try {
                    if (!quickAttackStarted || ArmyDesk.mode!=2) {
                        Hoi4ArmyQuick517.setFeedback("绘制模式已结束，请重新划线");
                        return false;
                    }
                    sample(a,b);
                    FieldTouch.x=a; FieldTouch.y=b;
                    int endProv=FieldTouch.point();
                    boolean empty=ArmyDesk.draft==null || ArmyDesk.draft.isEmpty();
                    if (!Hoi4ArmyQuick517.commitQuickAttack(endProv) && Hoi4ArmyQuick517.getFeedbackText()==null) {
                        Hoi4ArmyQuick517.setFeedback(empty ? "未划入有效敌省，请划入目标敌国领土"
                                : "进攻线未获接受，请检查前线和敌国目标后重划");
                    }
                    return true;
                } finally { cancelMode(); }
            }
            if (dragged || !isTapWithinSlop(x-sx,y-sy,slop())) { lastTapProv=0; return false; }
            if (mode==MODE_QUICK_FRONT) {
                FieldTouch.x=a; FieldTouch.y=b;
                if (Hoi4ArmyQuick517.buildQuickBorderFront(modeSlot,FieldTouch.point())) {
                    pulse(true); cancelMode();
                }
                FieldTouch.tracking=false;
                return true;
            }
            int idx=findHitCounter(x,y), prov=idx<0 ? 0 : FrontRoster.unitBoxes[idx+4];
            long slot=prov>0 ? Hoi4ArmyQuick517.findArmySlotOfCounter(idx) : 0L;
            long time=System.nanoTime();
            boolean twice=slot==lastTapSlot
                    && isDoubleTapWithinDist(lastTapNs,time,lastTapProv,prov,x-lastTapX,y-lastTapY,Math.max(slop()*2,28));
            lastTapSlot=slot;
            lastTapNs=time; lastTapX=x; lastTapY=y; lastTapProv=twice ? 0 : prov;
            if (prov<=0) return false;
            FieldTouch.tracking=false;
            if (twice && slot>0) {
                DivisionModel$State state=Hoi4ArmyQuick517.currentState();
                ArmyDesk.end();
                if (!Hoi4ArmyQuick517.bindArmyDesk(state)) return false;
                ArmyDesk.pickArmy(slot);
                selectArmyUnits(slot);
            } else {
                FieldTouch.civ=Hoi4ArmyQuick517.currentCiv();
                FieldTouch.units.clear();
                FieldTouch.pickGroup(idx);
                FieldTouch.refreshSelection();
            }
            play(SoundsManager.SOUND_CLICK);
            return true;
        } finally { inUp=false; }
    }

    public static void invalidateGl() { white=null; }
    private static boolean ready() {
        if (Gdx.app==null || Gdx.gl==null) return false;
        if (white==null || !Gdx.gl.glIsTexture(white.getTextureObjectHandle())) white=createWhite();
        return true;
    }
    private static Texture createWhite() {
        Pixmap pixels = new Pixmap(2, 2, Pixmap$Format.RGBA8888);
        try {
            pixels.setColor(Color.WHITE);
            pixels.fill();
            return new Texture(pixels);
        } finally {
            pixels.dispose();
        }
    }
    private static void line(SpriteBatch b,float a,float c,float d,float e,float thick) {
        // AoCGame's screen camera spans -GAME_HEIGHT..0. Match Image.draw.
        float dx=d-a, dy=c-e;
        b.draw(white,a,-c-thick/2,0,thick/2,(float)Math.sqrt(dx*dx+dy*dy),
                thick,1,1,(float)Math.toDegrees(Math.atan2(dy,dx)),0,0,2,2,false,false);
    }
    private static void drawBadge(SpriteBatch batch,int rightEdge,int topEdge) {
        int count=getLongBoxCount();
        if (badgeCount!=count) {
            badgeText="已框 "+count+" 师";
            badgeCount=count;
        }
        int h=Math.max(24,CFG.TEXT_HEIGHT+10), w=h*4;
        int l=Math.max(0,Math.min(rightEdge-w,CFG.GAME_WIDTH-w));
        int t=topEdge>=h+10 ? topEdge-h-10 : Math.min(topEdge+10,CFG.GAME_HEIGHT-h);
        batch.setColor(.81f,.63f,.32f,.98f);
        batch.draw(white,l,-t-h,w,h);
        batch.setColor(.08f,.12f,.14f,.98f);
        batch.draw(white,l+2,-t-h+2,w-4,h-4);
        // label restores both font scales, font ink and batch tint in finally.
        HudClock399s43.label(batch,badgeText,l+3,t+2,w-6,h-4,brass,.94f);
    }
    public static void drawMapOverlay(SpriteBatch batch) {
        unlockIfReleased();
        hold();
        long age=now()-pulseTime;
        boolean ring=pulseTime!=0 && age>=0 && age<650;
        long elapsed=longPressArm ? System.nanoTime()-downTime : 0L;
        boolean charging=elapsed>120_000_000L && elapsed<320_000_000L;
        if ((!ring && !charging && mode!=MODE_LONG_BOX && used<4) || batch==null || !ready()) return;
        saved.set(batch.getColor());
        try {
            if (charging) {
                float p=(elapsed-120_000_000L)/200_000_000f;
                float radius=42f-20f*p, u=sx, v=sy-radius;
                batch.setColor(1f,.79f,.38f,.9f*p);
                for (int i=1;i<=36;i++) {
                    double angle=i*p*Math.PI/18;
                    float a=sx+radius*(float)Math.sin(angle), b=sy-radius*(float)Math.cos(angle);
                    line(batch,u,v,a,b,2f+p);
                    u=a; v=b;
                }
            }
            if (mode==MODE_LONG_BOX) {
                int l=Math.min(x,sx), r=Math.max(x,sx), t=Math.min(y,sy), b=Math.max(y,sy);
                batch.setColor(.15f,.9f,.5f,.17f);
                batch.draw(white,l,-b,r-l,b-t);
                batch.setColor(.2f,1,.6f,.95f);
                line(batch,l,t,r,t,2); line(batch,l,b,r,b,2);
                line(batch,l,t,l,b,2); line(batch,r,t,r,b,2);
                batch.setColor(1,.84f,.35f,1);
                for (int i=0;i<4;i++) {
                    int u=(i&1)==0 ? l : r, v=i<2 ? t : b;
                    line(batch,u-9,v,u+9,v,3); line(batch,u,v-9,u,v+9,3);
                }
                drawBadge(batch,r,t);
            }
            batch.setColor(1,.42f,.16f,.9f);
            for (int i=2;i<used;i+=2) line(batch,trail[i-2],trail[i-1],trail[i],trail[i+1],4);
            if (ring) {
                float f=age/650f, radius=12+48*f, u=px+radius, v=py;
                batch.setColor(friendly?.16f:1,friendly?1:.4f,friendly?.6f:.1f,1-f);
                for (int i=1;i<=36;i++) {
                    double angle=i*Math.PI/18;
                    float a=px+radius*(float)Math.cos(angle), b=py+radius*(float)Math.sin(angle);
                    line(batch,u,v,a,b,3); u=a; v=b;
                }
            }
        } finally { batch.setColor(saved); }
    }
}
