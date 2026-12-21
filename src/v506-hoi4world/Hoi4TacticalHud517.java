package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.Hoi4MobileCmd517.*;
import static age.of.civilizations2.jakowski.lukasz.HudLayout399s43.*;

public final class Hoi4TacticalHud517 {
    private Hoi4TacticalHud517() {}

    private static final int FRONT=1, ATTACK=2, EXECUTE=3, STANCE=4, SMART=5, DESK=6,
            CANCEL=7, BACKGROUND=8;
    static final int FILL=1, CLEAR=2, SELECT=3;
    private static final Color saved=new Color();
    private static final Color brass=new Color(0xffd581ff), paper=new Color(0xeee8d6ff),
            dim=new Color(0x93958fff), green=new Color(0x46eb9aff), amber=new Color(0xffb440ff),
            blue=new Color(0x79a5caff), teal=new Color(0x54c8bcff), red=new Color(0xee6554ff);
    private static int barX, barY, cell, barH, barW, topX, topY, topW, topH, cancelW;
    private static int mode, smart, stance, pressed, downSmart;
    private static long slot, downSlot;
    private static boolean plan, running, downPlan, downRunning;
    private static int cachedMode=-1, cachedCount=-1;
    private static String caption;

    static int clampBarX(int center, int width, int left, int right) {
        return Math.max(left, Math.min(center-width/2, right-width));
    }

    static int resolveSmartButtonMode(int units, int free, boolean hasPlan) {
        return units<24 && free>0 ? FILL : hasPlan ? CLEAR : SELECT;
    }

    static String statusText(int state, int count) {
        switch (state) {
            case MODE_LONG_BOX: return "战术框选：已框中 " + count + " 师 · 松手确认";
            case MODE_QUICK_FRONT: return "一键前线：单击任意邻国地块沿边境布防";
            case MODE_QUICK_ATTACK: return "一划进攻：在敌境拖划目标，松手即保存";
            default: return count>0 ? "已选 " + count + " 师 · 单击行军 · 长按框选 · 双击选军" : null;
        }
    }

    private static void layout() {
        topW=barW=0;
        if (!canShowTacticalHud()) return;
        int pad=Math.max(3,CFG.PADDING), text=Math.max(1,CFG.TEXT_HEIGHT);
        mode=getMode();
        int count=mode==MODE_LONG_BOX ? getLongBoxCount() : mode==MODE_NONE ? getSelectedCount() : 0;
        if (cachedMode!=mode || cachedCount!=count) {
            caption=statusText(mode,count);
            cachedMode=mode;
            cachedCount=count;
        }
        topY=Math.max(Math.max(alertsY+alertsH,clockY+clockH),AdaptiveUi.bottom)+pad;
        topH=Math.max(26,text+2*pad);
        if (caption!=null) {
            cancelW=Math.max(2*topH,3*text);
            topW=Math.min(CFG.GAME_WIDTH-2*pad,caption.length()*text+cancelW+2*pad);
            if (topW<=cancelW || topY+topH>CFG.GAME_HEIGHT/3) topW=0;
            topX=(CFG.GAME_WIDTH-topW)/2;
        }

        long activeSlot=getActiveArmySlot();
        if (slot!=activeSlot || ArmyDesk.panel!=null) Hoi4ArmyQuick517.resetClearArm();
        slot=activeSlot;
        FormationDockUi$Bounds bo=FormationDockUi.shown;
        if (slot<=0 || ArmyDesk.panel!=null || bo==null || !bo.current()) return;
        int mini=CFG.map==null || CFG.map.getMapBG()==null ? CFG.GAME_WIDTH/4
                : CFG.map.getMapBG().getMinimapWidth();
        int left=Math.max(0,AoCGame.LEFT)+Math.max(0,mini)+pad;
        int right=Math.min(modesX,CFG.GAME_WIDTH-Math.max(0,AoCGame.RIGHT))-pad;
        barH=Math.max(42,Math.round(CFG.BUTTON_HEIGHT*.68f));
        // Leave the existing Command376 group tabs above the dock accessible.
        int tabs=Math.max(text+2*pad,CFG.BUTTON_HEIGHT*3/5);
        barY=bo.y-tabs-2*pad-barH;
        cell=Math.min(2*barH,(right-left)*10/57);
        if (cell<24 || barY<topY+topH+pad) return;
        barW=5*cell+cell*7/10;
        int center=CFG.GAME_WIDTH/2;
        for (int i=0;i<bo.count;i++) {
            if (bo.slots[i]!=slot) continue;
            int x=bo.x+i*bo.width;
            if (x+bo.width>0 && x<CFG.GAME_WIDTH) center=x+bo.width/2;
            break;
        }
        barX=clampBarX(center,barW,left,right);
        plan=hasActivePlan(slot);
        running=plan && isPlanExecuting(slot);
        stance=getPlanStance(slot);
        int units=getArmyUnitCount(slot);
        smart=resolveSmartButtonMode(units,units<24 ? getUnassignedCount() : 0,plan);
        if (smart!=CLEAR) Hoi4ArmyQuick517.resetClearArm();
    }

    private static void button(SpriteBatch batch, int id, int x, int y, int w, int h,
                               String label, Color accent, boolean active) {
        boolean held=pressed==id && (id==CANCEL || slot==downSlot);
        HudSkin399s43.draw(batch,held || active ? HudSkin399s43.ACTION_SELECTED
                : HudSkin399s43.ACTION_NORMAL,x,y,w,h);
        Image pixel=ImageManager.getImage(Images.pix255_255_255);
        if (pixel!=null) {
            if (held || id==CANCEL || active) {
                if (held) batch.setColor(1f,.76f,.28f,.48f);
                else if (id==SMART && active) batch.setColor(.55f,.19f,.03f,.68f);
                else if (id==CANCEL) batch.setColor(.46f,.09f,.08f,.85f);
                else batch.setColor(accent.r,accent.g,accent.b,.28f);
                pixel.draw(batch,x+2,y+2,w-4,h-4);
                batch.setColor(brass);
                pixel.draw(batch,x,y,w,2);
                pixel.draw(batch,x,y,2,h);
                pixel.draw(batch,x+w-2,y,2,h);
                pixel.draw(batch,x,y+h-2,w,2);
            }
            batch.setColor(accent);
            pixel.draw(batch,x+4,y+h-5,w-8,3);
        }
        HudClock399s43.label(batch,label,x+2,y+1,w-4,h-5,held ? Color.WHITE :
                active || accent==dim ? accent : paper,1f);
    }

    static void draw(SpriteBatch batch) {
        layout();
        if (topW==0 && barW==0) return;
        saved.set(batch.getColor());
        float oldSx = CFG.fontMain == null ? 0f : CFG.fontMain.getData().scaleX;
        float oldSy = CFG.fontMain == null ? 0f : CFG.fontMain.getData().scaleY;
        boolean hasFont = CFG.fontMain != null;
        try {
            if (topW>0) {
                HudSkin399s43.draw(batch,HudSkin399s43.PANEL_MAPMODE_BG,topX,topY,topW,topH);
                HudClock399s43.label(batch,caption,topX,topY,topW-cancelW,topH,paper,.94f);
                button(batch,CANCEL,topX+topW-cancelW,topY,cancelW,topH,"取消",brass,false);
            }
            if (barW==0) return;
            button(batch,FRONT,barX,barY,cell,barH,"前线",green,mode==MODE_QUICK_FRONT);
            button(batch,ATTACK,barX+cell,barY,cell,barH,"进攻",amber,mode==MODE_QUICK_ATTACK);
            button(batch,EXECUTE,barX+2*cell,barY,cell,barH,running ? "❚❚ 停" : "▶ 执行",
                    !plan ? dim : running ? green : brass,plan);
            button(batch,STANCE,barX+3*cell,barY,cell,barH,stance==1 ? "谨慎" : stance==2 ? "激进" : "均衡",
                    stance==1 ? teal : stance==2 ? red : blue,false);
            boolean armed=smart==CLEAR && Hoi4ArmyQuick517.isClearArmed(slot);
            button(batch,SMART,barX+4*cell,barY,cell,barH,
                    armed ? "确认清" : smart==FILL ? "+补满" : smart==CLEAR ? "清令" : "全选",
                    smart==CLEAR ? red : brass,armed);
            button(batch,DESK,barX+5*cell,barY,barW-5*cell,barH,"≡",brass,false);
        } finally {
            batch.setColor(saved);
            if (hasFont && CFG.fontMain != null) CFG.fontMain.getData().setScale(oldSx, oldSy);
        }
    }

    private static int target(int x,int y) {
        layout();
        if (x>=topX && x<topX+topW && y>=topY && y<topY+topH)
            return x>=topX+topW-cancelW ? CANCEL : BACKGROUND;
        if (x>=barX && x<barX+barW && y>=barY && y<barY+barH)
            return FRONT+(x-barX)/cell;
        return 0;
    }

    static boolean hit(int x,int y) { return target(x,y)!=0; }

    static boolean touchDown(int x,int y) {
        pressed=target(x,y);
        downSlot=slot;
        downSmart=smart;
        downPlan=plan;
        downRunning=running;
        return pressed!=0;
    }

    static void cancelGesture() { pressed=0; }

    static boolean touchUp(int x,int y) {
        int id=pressed;
        pressed=0;
        if (id==0) return false;
        if (id!=target(x,y) || id==BACKGROUND || (id!=CANCEL && downSlot!=slot)) return true;
        int sound=SoundsManager.SOUND_CLICK;
        if (id!=SMART || smart!=CLEAR) Hoi4ArmyQuick517.resetClearArm();
        switch (id) {
            case FRONT: startQuickFront(slot); sound=SoundsManager.SOUND_MOVE_ARMY; break;
            case ATTACK: startQuickAttack(slot); sound=SoundsManager.SOUND_WAR; break;
            case EXECUTE:
                if (!downPlan || !plan || running!=downRunning) return true;
                toggleExecute(slot);
                if (!downRunning) sound=SoundsManager.SOUND_MOVE_ARMY;
                break;
            case STANCE: cycleStance(slot); break;
            case SMART:
                if (smart!=downSmart) return true;
                if (smart==FILL) quickFillArmy(slot);
                else if (smart==CLEAR) clearArmyOrders(slot);
                else selectArmyUnits(slot);
                break;
            case DESK: openLegacyArmyDesk(slot); break;
            case CANCEL: clearAllSelectionAndMode(); break;
        }
        Hoi4Sound515.tryPlay(CFG.soundsManager,sound,1f);
        CFG.setRender_3(true);
        return true;
    }
}
