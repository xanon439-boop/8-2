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
    private static final Color paper=new Color(0xeee8d6ff), dim=new Color(0x878b8eff),
            steel=new Color(0x202e39ff), brass=new Color(0x937444ff), muted=new Color(0x34393cff),
            green=new Color(0x50f6a2ff), amber=new Color(0xffbc49ff), gold=new Color(0xffd282ff),
            red=new Color(0xee7565ff), copper=new Color(0x513622ff);
    private static int barX, barY, cell, barH, barW, keys, topX, topY, topW, topH, cancelW;
    private static int mode, smart, stance, pressed, downSmart, units;
    private static long slot, downSlot;
    private static boolean plan, running, downPlan, downRunning;
    private static final StringBuilder message=new StringBuilder(64);
    private static CharSequence caption;
    private static boolean refresh=true;
    private static boolean hidden;
    private static int turn, divisions, members, plans;
    private static DivisionModel$State roster;
    private static BattlePlans$Plan primary;
    private static Object line;
    private static String lastFeedback;

    static int clampBarX(int center, int width, int left, int right) {
        return Math.max(left, Math.min(center-width/2, right-width));
    }

    static int resolveSmartButtonMode(int units, int free, boolean hasPlan) {
        return hasPlan ? CLEAR : units<24 && free>0 ? FILL : SELECT;
    }

    private static CharSequence statusText(int count, boolean compact) {
        message.setLength(0);
        switch (mode) {
            case MODE_LONG_BOX:
                return message.append(compact ? "已框 " : "战术框选：已框中 ").append(count)
                        .append(compact ? " 师" : " 师 · 松手确认");
            case MODE_QUICK_FRONT: return compact ? "点邻国建前线" : "一键前线：单击任意邻国地块沿边境布防";
            case MODE_QUICK_ATTACK: return compact ? "敌境划进攻" : "一划进攻：在敌境拖划目标，松手即保存";
            default: return message.append("已选 ").append(count)
                    .append(compact ? " 师 · 单击行军" : " 师 · 单击行军 · 长按框选 · 双击选军");
        }
    }

    private static void layoutTop(int left,int right,int pad,int text,String feedback) {
        int available=right-left;
        if (available<=0) return;
        int count=mode==MODE_LONG_BOX ? getLongBoxCount() : getSelectedCount();
        boolean action=mode!=MODE_NONE || count>0;
        caption=action ? statusText(count,false) : feedback;
        if (caption==null) return;
        topY=Math.max(Math.max(alertsY+alertsH,clockY+clockH),AdaptiveUi.bottom)+pad;
        topH=action ? Math.max(40,text+2*pad) : Math.max(26,Math.min(40,text+pad));
        cancelW=action ? Math.min(available,Math.max(72,3*text)) : 0;
        if (action && (caption.length()*text+cancelW+2*pad>available
                || topY+topH>CFG.GAME_HEIGHT/3)) {
            caption=statusText(count,true);
            topH=Math.max(40,Math.min(48,text+pad));
            cancelW=Math.min(available,Math.min(cancelW,88));
            if (available-cancelW<Math.max(80,caption.length()*12)+2*pad
                    || topY+topH>CFG.GAME_HEIGHT-pad) {
                topW=cancelW;
                topX=right-topW;
                topY=Math.max(0,Math.min(topY,CFG.GAME_HEIGHT-pad-topH));
                if (topY+topH>modesY-pad && topX+topW>modesX-pad) {
                    if (modesX-pad-topW>=left) topX=modesX-pad-topW;
                    else if (modesY-pad>=topH) topY=modesY-pad-topH;
                    else if (modesX-pad-left>4 && (modesX-pad-left)*topH>(modesY-pad)*topW) {
                        topX=left;
                        topW=cancelW=modesX-pad-left;
                    } else {
                        topY=0;
                        topH=Math.max(0,modesY-pad);
                        if (topH<=4) topW=cancelW=0;
                    }
                }
                return;
            }
        }
        if (!action && topY+topH>CFG.GAME_HEIGHT-pad) return;
        topW=Math.min(available,caption.length()*text+cancelW+2*pad);
        topX=left+(available-topW)/2;
        if (topY+topH>modesY-pad && topX+topW>modesX-pad) {
            if (modesX-pad-topW>=left) topX=modesX-pad-topW;
            else if (modesY-pad>=topH) topY=modesY-pad-topH;
            else { topX=left; topW=Math.max(0,modesX-pad-left); cancelW=Math.min(cancelW,topW); }
        }
    }

    private static void forgetArmy() {
        refresh=true;
        roster=null;
        primary=null;
        line=null;
    }

    private static int smartIndex() {
        return keys==6 ? 4 : keys==4 && units==0 ? 2 : -1;
    }

    // The army queries build temporary collections. Refresh on changes and before input.
    private static void updateArmy(String feedback) {
        DivisionModel$State state=Hoi4ArmyQuick517.currentState();
        int n=state==null ? 0 : state.divisions.size();
        int m=state==null ? 0 : state.armyMembers.size();
        int p=state==null || state.battlePlans==null ? 0 : state.battlePlans.size();
        if (refresh || roster!=state || turn!=Game_Calendar.TURN_ID || n!=divisions
                || m!=members || p!=plans || line!=ArmyDesk.line || feedback!=lastFeedback) {
            roster=state;
            turn=Game_Calendar.TURN_ID;
            divisions=n;
            members=m;
            plans=p;
            line=ArmyDesk.line;
            lastFeedback=feedback;
            primary=Hoi4ArmyQuick517.findPrimaryPlan(state,slot);
            plan=primary!=null;
            units=getArmyUnitCount(slot);
            boolean showPlan=plan && smartIndex()!=2;
            int free=!showPlan && smartIndex()>=0 && units<24 ? getUnassignedCount() : 0;
            smart=resolveSmartButtonMode(units,free,showPlan);
            if (!plan) Hoi4ArmyQuick517.resetClearArm();
            refresh=false;
        }
        running=plan && primary.enabled;
        stance=plan ? primary.stance : 0;
    }

    private static void layout() {
        topW=barW=cancelW=0;
        if (!canShowTacticalHud()) { forgetArmy(); return; }
        int pad=Math.max(3,CFG.PADDING), text=Math.max(1,CFG.TEXT_HEIGHT);
        int safeLeft=Math.max(0,AoCGame.LEFT), safeRight=Math.max(0,AoCGame.RIGHT);
        mode=getMode();
        String feedback=Hoi4ArmyQuick517.getFeedbackText();
        layoutTop(safeLeft+pad,CFG.GAME_WIDTH-safeRight-pad,pad,text,feedback);

        long activeSlot=getActiveArmySlot();
        if (slot!=activeSlot || ArmyDesk.panel!=null) {
            refresh=true;
            Hoi4ArmyQuick517.resetClearArm();
        }
        slot=activeSlot;
        FormationDockUi$Bounds bo=FormationDockUi.shown;
        if (slot<=0 || ArmyDesk.panel!=null || bo==null || !bo.current()) { forgetArmy(); return; }
        int mini=CFG.map==null || CFG.map.getMapBG()==null ? CFG.GAME_WIDTH/4
                : CFG.map.getMapBG().getMinimapWidth();
        int left=safeLeft+Math.max(0,mini)+pad;
        int right=Math.min(modesX,CFG.GAME_WIDTH-safeRight)-pad;
        barH=Math.max(42,Math.round(CFG.BUTTON_HEIGHT*.68f));
        // Leave the existing Command376 group tabs above the dock accessible.
        int tabs=Math.max(text+2*pad,CFG.BUTTON_HEIGHT*3/5);
        barY=bo.y-tabs-2*pad-barH;
        int minWidth=Math.max(48,Math.min(84,3*text+8));
        int available=right-left;
        int columns=available>=6*minWidth ? 6 : 4;
        if (available<4*48 || barY<(topW>0 ? topY+topH+pad : pad)) {
            refresh=true;
            return;
        }
        if (keys!=columns) refresh=true;
        keys=columns;
        cell=Math.min(2*barH,available/keys);
        barW=keys*cell;
        int center=CFG.GAME_WIDTH/2;
        for (int i=0;i<bo.count;i++) {
            if (bo.slots[i]!=slot) continue;
            int x=bo.x+i*bo.width;
            if (x+bo.width>0 && x<CFG.GAME_WIDTH) center=x+bo.width/2;
            break;
        }
        barX=clampBarX(center,barW,left,right);
        updateArmy(feedback);
    }

    private static boolean enabled(int id) {
        if (id==SMART) return smart!=SELECT || units>0;
        if (id==DESK || id==CANCEL) return true;
        return units>0 && (id!=EXECUTE || plan);
    }

    private static int commandIcon(int id) {
        switch (id) {
            case FRONT: return mode==MODE_QUICK_FRONT ? HudSkin399s43.CMD_FRONT_ON : HudSkin399s43.CMD_FRONT_OFF;
            case ATTACK: return mode==MODE_QUICK_ATTACK ? HudSkin399s43.CMD_ATTACK_ON : HudSkin399s43.CMD_ATTACK_OFF;
            case EXECUTE: return running ? HudSkin399s43.CMD_STOP_ON
                    : plan ? HudSkin399s43.CMD_PLAY_ON : HudSkin399s43.CMD_PLAY_OFF;
            case STANCE: return stance==1 ? HudSkin399s43.CMD_STANCE_CAUTIOUS
                    : stance==2 ? HudSkin399s43.CMD_STANCE_AGGRESSIVE : HudSkin399s43.CMD_STANCE_BALANCED;
            case SMART: return smart==FILL ? HudSkin399s43.CMD_FILL
                    : smart==CLEAR ? HudSkin399s43.CMD_CLEAR : HudSkin399s43.CMD_SELECT;
            case DESK: return HudSkin399s43.CMD_MORE;
            default: return -1;
        }
    }

    private static void button(SpriteBatch batch,int id,int x,int y,int w,int h,
                               String label,Color accent) {
        boolean live=enabled(id);
        boolean held=live && pressed==id && (id==CANCEL || slot==downSlot);
        Color edge=!live ? muted : accent!=null ? accent : held ? gold : brass;
        Color ink=!live ? dim : held || accent==red ? Color.WHITE : accent!=null ? accent : paper;
        HudSkin399s43.draw(batch,live && (held || accent!=null) ? HudSkin399s43.ACTION_SELECTED
                : HudSkin399s43.ACTION_NORMAL,x,y,w,h);
        Image pixel=ImageManager.getImage(Images.pix255_255_255);
        if (pixel!=null && w>4) {
            if (id==CANCEL) batch.setColor(.46f,.09f,.08f,.96f);
            else if (!live) batch.setColor(.13f,.14f,.15f,.34f);
            else if (accent==red) batch.setColor(.46f,.09f,.08f,.34f);
            else if (accent==green) batch.setColor(.04f,.57f,.33f,.29f);
            else if (accent!=null) batch.setColor(.93f,.59f,.12f,.26f);
            else batch.setColor(steel.r,steel.g,steel.b,.10f);
            pixel.draw(batch,x,y,w,h);
            if (held) {
                batch.setColor(1f,.92f,.74f,.18f);
                pixel.draw(batch,x+2,y+2,w-4,h-4);
            }
        }
        int iconId=commandIcon(id);
        final int padV=2, gap=2;
        int innerH=h-2*padV;
        int iconH=(innerH-gap)*58/100;
        if (innerH>=38 && iconId>=0 && HudSkin399s43.drawIconFit(batch,iconId,x+4,y+padV,w-8,iconH,live ? 1f : .42f)) {
            int textY=y+padV+iconH+gap;
            int textH=Math.max(12,innerH-iconH-gap);
            String shortLabel=id==EXECUTE ? (running ? "停止" : "执行")
                    : id==DESK ? "更多" : id==SMART && smart==FILL ? "补满" : label;
            HudClock399s43.label(batch,shortLabel,x+2,textY,w-4,textH,ink,1f);
        } else {
            HudClock399s43.label(batch,label,x+2,y+padV,w-4,innerH,ink,1f);
        }
        if (pixel!=null && w>4) {
            int border=id==CANCEL ? 2 : 1;
            batch.setColor(edge);
            pixel.draw(batch,x,y,w,border);
            pixel.draw(batch,x,y,border,h);
            pixel.draw(batch,x+w-border,y,border,h);
            pixel.draw(batch,x,y+h-border,w,border);
            if (id!=CANCEL && live && (held || accent!=null)) {
                if (held) batch.setColor(gold);
                pixel.draw(batch,x+3,y+h-2,w-6,1);
            }
        }
    }

    static void hide() {
        hidden=true;
        topX=topY=topW=topH=cancelW=0;
        barX=barY=barW=barH=cell=keys=0;
        pressed=downSmart=0;
        downSlot=0;
        downPlan=downRunning=false;
        forgetArmy();
    }

    static void draw(SpriteBatch batch) {
        layout();
        hidden=false;
        if (topW==0 && barW==0) return;
        saved.set(batch.getColor());
        float oldSx = CFG.fontMain == null ? 0f : CFG.fontMain.getData().scaleX;
        float oldSy = CFG.fontMain == null ? 0f : CFG.fontMain.getData().scaleY;
        boolean hasFont = CFG.fontMain != null;
        try {
            if (topW>0) {
                int info=topW-cancelW;
                if (info>0) {
                    HudSkin399s43.draw(batch,HudSkin399s43.PANEL_MAPMODE_BG,topX,topY,info,topH);
                    if (cancelW==0) {
                        Image pixel=ImageManager.getImage(Images.pix255_255_255);
                        if (pixel!=null) {
                            batch.setColor(copper);
                            pixel.draw(batch,topX,topY,info,topH);
                        }
                    }
                    HudClock399s43.label(batch,caption,topX,topY,info,topH,cancelW==0 ? gold : paper,.94f);
                }
                if (cancelW>0) button(batch,CANCEL,topX+info,topY,cancelW,topH,"取消",red);
            }
            if (barW==0) return;
            if (!HudSkin399s43.draw(batch,HudSkin399s43.CMD_BAR_BG,barX-3,barY-2,barW+6,barH+4)) {
                Image pixel=ImageManager.getImage(Images.pix255_255_255);
                if (pixel!=null) {
                    batch.setColor(steel);
                    pixel.draw(batch,barX-3,barY-2,barW+6,barH+4);
                }
            }
            button(batch,FRONT,barX,barY,cell,barH,"前线",mode==MODE_QUICK_FRONT ? amber : null);
            button(batch,ATTACK,barX+cell,barY,cell,barH,"进攻",mode==MODE_QUICK_ATTACK ? amber : null);
            int smartCell=smartIndex();
            if (smartCell!=2)
                button(batch,EXECUTE,barX+2*cell,barY,cell,barH,running ? "❚❚ 停" : "▶ 执行",
                        running ? green : null);
            if (keys==6) {
                button(batch,STANCE,barX+3*cell,barY,cell,barH,
                        stance==1 ? "谨慎" : stance==2 ? "激进" : "均衡",null);
            }
            if (smartCell>=0) {
                boolean armed=smart==CLEAR && Hoi4ArmyQuick517.isClearArmed(slot);
                button(batch,SMART,barX+smartCell*cell,barY,cell,barH,
                        armed ? "确认清" : smart==CLEAR ? "清令" : smart==FILL ? "+补满"
                                : units==0 ? "0/24" : "全选",
                        armed ? red : smart==FILL && units==0 ? gold : null);
            }
            button(batch,DESK,barX+barW-cell,barY,cell,barH,"≡",null);
        } finally {
            batch.setColor(saved);
            if (hasFont && CFG.fontMain != null) CFG.fontMain.getData().setScale(oldSx, oldSy);
        }
    }

    private static int target(int x,int y) {
        if (hidden) return 0;
        layout();
        if (cancelW>0 && x>=topX+topW-cancelW && x<topX+topW && y>=topY && y<topY+topH)
            return CANCEL;
        if (x>=barX && x<barX+barW && y>=barY && y<barY+barH) {
            int index=(x-barX)/cell;
            int id=index==smartIndex() ? SMART : index==keys-1 ? DESK : FRONT+index;
            return enabled(id) ? id : BACKGROUND;
        }
        return 0;
    }

    static boolean hit(int x,int y) { return target(x,y)!=0; }

    static boolean touchDown(int x,int y) {
        refresh=true;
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
        refresh=true;
        if (id!=target(x,y) || id==BACKGROUND || (id!=CANCEL && downSlot!=slot)) return true;
        refresh=true;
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
