package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.Hoi4MobileCmd517.*;
import static age.of.civilizations2.jakowski.lukasz.HudLayout399s43.*;

public final class Hoi4TacticalHud517 {
    private Hoi4TacticalHud517() {}

    private static final int FRONT=1, ATTACK=2, EXECUTE=3, MORE=5, DESK=6,
            CANCEL=7, BACKGROUND=8, BOX=9, AUTO=10, CREATE=11, REFILL=12, ALL=13,
            DROP_ATTACK=14, DROP_ALL=15, CLOSE=16, EXIT=17, OUTSIDE=19, POP_FILL=20, SPLIT=21, FALLBACK=22, RAIL=23;
    private static final int[][] bars={
        {}, {BOX,AUTO}, {CREATE,SPLIT,RAIL,CANCEL}, {REFILL,BOX,MORE}, {FRONT,ATTACK,EXECUTE,RAIL,MORE}
    };
    private static final int PAGE=24, STANCE=25;
    private static final int BTN_FALLBACK=26, BTN_DELETE=27;
    private static final int[] singleBar={CREATE,RAIL,CANCEL}, emptyBar={REFILL,BOX,DESK};
    private static final int[] narrowArmy={FRONT,ATTACK,EXECUTE,MORE};
    private static final int[] armyBar={FRONT,ATTACK,BTN_FALLBACK,EXECUTE,RAIL,BTN_DELETE,MORE};
    private static final int[] armyGrid={STANCE,FALLBACK,ALL,POP_FILL,DROP_ATTACK,DROP_ALL,DESK,RAIL};
    private static final int[] unplannedGrid={FALLBACK,ALL,POP_FILL,DESK,RAIL};
    private static final int[] emptyGrid={DESK,DROP_ALL};
    private static boolean secondPage, canExecute;
    private static int[] grid, bar;
    private static int gridSize, columns, capacity, closeWidth;
    private static boolean rail, downRail, lastTarget, lastRailActive;
    private static final int[] popup=new int[4];
    private static final StringBuilder title=new StringBuilder(48);
    static final int FILL=1, CLEAR=2, SELECT=3;
    private static final Color saved=new Color(0xffffffff);
    private static final Color paper=new Color(0xeee8d6ff), dim=new Color(0x878b8eff),
            steel=new Color(0x202e39ff), brass=new Color(0x937444ff), muted=new Color(0x34393cff),
            green=new Color(0x50f6a2ff), amber=new Color(0xffbc49ff), gold=new Color(0xffd282ff),
            red=new Color(0xee7565ff);
    private static int barX, barY, cell, barH, barW, keys, topX, topY, topW, topH, cancelW;
    private static int mode, stateId, selected, free, stance, pressed, downState, downMode, units;
    private static long slot, downSlot;
    private static long selectionNs;
    private static Object[] selectionIds=new Object[0];
    private static int selectionSize;
    private static float hintAlpha;
    private static final Color hintInk=new Color(0xffd282ff);
    private static boolean plan, running, front, goals, boxMode, moreOpen, canCreate, downRunning, downBox;
    private static final StringBuilder message=new StringBuilder(64);
    private static CharSequence caption;
    private static boolean refresh=true;
    private static boolean hidden=true;
    private static int gap, row, col;
    private static BattlePlans$Plan downPrimary;
    private static int turn, divisions, members, plans;
    private static DivisionModel$State roster;
    private static BattlePlans$Plan primary;
    private static Object line;
    private static String lastFeedback;
    private static String downReason;

    static int clampBarX(int center, int width, int left, int right) {
        return Math.max(left, Math.min(center-width/2, right-width));
    }

    static int resolveSmartButtonMode(int units, int free, boolean hasPlan) {
        return hasPlan ? CLEAR : units<24 && free>0 ? FILL : SELECT;
    }

    static int resolveHudState(long slot,int armyUnits,int selectedUnits) {
        return slot>0 ? (armyUnits>0 ? 4 : 3) : (selectedUnits>0 ? 2 : 1);
    }

    // Caller owns the x, y, width, height buffer. Four rows include the header.
    static boolean computePopupBounds(int left,int right,int top,int barRight,int barY,
                                      int pad,int width,int rowHeight,int[] out) {
        return computePopupBounds(left,right,top,barRight,barY,pad,width,rowHeight,4,out);
    }

    static boolean computePopupBounds(int left,int right,int top,int barRight,int barY,
                                      int pad,int width,int[] out) {
        return computePopupBounds(left,right,top,barRight,barY,pad,width,44,out);
    }

    static boolean computePopupBounds(int left,int right,int top,int barRight,int barY,
                                       int pad,int width,int rowHeight,int rows,int[] out) {
        int w=Math.min(width,right-left);
        int rh=Math.min(rowHeight,(barY-top-(rows+2)*pad)/rows);
        if (w<3*pad+2 || rh<1) return false;
        out[0]=Math.max(left,Math.min(right-w,barRight-w));
        out[2]=w;
        out[3]=rows*rh+(rows+1)*pad;
        out[1]=barY-pad-out[3];
        return true;
    }

    private static void closeMore() {
        moreOpen=false;
        secondPage=false;
        Hoi4ArmyQuick517.resetClearArm();
    }

    private static void layoutTop(int left,int right,int pad,int text,String feedback) {
        message.setLength(0);
        hintAlpha=0f;
        boolean deleting=Hoi4MobileCmd517.isDeleteMode();
        if (deleting) caption="删除模式：点任意战线/进攻箭头删除 · 再点删除清全军命令";
        else if (feedback!=null) caption=feedback;
        else if (boxMode) caption="框选模式：直接拖动地图框选部队";
        else if (mode==MODE_DRAG_ORDER) caption="松手下达行军/进攻命令";
        else if (mode==MODE_LONG_BOX) caption="拖动框选部队 · 松手确认";
        else if (mode==MODE_QUICK_FRONT) caption="点邻国地块沿边境布防";
        else if (mode==MODE_QUICK_ATTACK) caption="在敌境拖划进攻目标，松手保存";
        else if (mode==MODE_NONE && rail) caption="铁路战略部署：点击目标省沿铁路高速调兵";
        else {
            if (selected<=0) return;
            long remaining=3500000000L-(System.nanoTime()-selectionNs);
            if (remaining<=0) return;
            CFG.setRender_3(true);
            hintAlpha=Math.min(1f,remaining/400000000f);
            caption=message.append("已选 ").append(selected).append(" 师 · 点地图行军 · 拖兵牌画多段路径 · 双击友省铁路调兵");
        }
        if (caption==null || right<=left) return;
        boolean action=!deleting && !moreOpen && (boxMode || mode!=MODE_NONE || rail);
        topH=action ? Math.max(40,text+2*pad) : Math.max(26,Math.min(40,text+pad));
        topH=Math.min(topH,barY-pad-topY);
        if (topH<16) return;
        cancelW=action && mode!=MODE_DRAG_ORDER ? Math.min(right-left,Math.max(64,3*text)) : 0;
        topW=Math.min(right-left,caption.length()*text+cancelW+2*pad);
        topX=left+(right-left-topW)/2;
    }

    private static void forgetArmy() {
        refresh=true;
        roster=null;
        primary=null;
        line=null;
    }

    // The army queries build temporary collections. Refresh on changes and before input.
    private static void updateArmy(String feedback) {
        DivisionModel$State state=Hoi4ArmyQuick517.currentState();
        int n=state==null || state.divisions==null ? 0 : state.divisions.size();
        int m=state==null || state.armyMembers==null ? 0 : state.armyMembers.size();
        int p=state==null || state.battlePlans==null ? 0 : state.battlePlans.size();
        if (refresh || running!=(primary!=null && primary.enabled) || roster!=state || turn!=Game_Calendar.TURN_ID || n!=divisions
                || m!=members || p!=plans || line!=ArmyDesk.line || feedback!=lastFeedback) {
            lastTarget=FieldTouch.armyTarget;
            lastRailActive=rail;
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
            free=units<24 && (slot>0 || selected==0) ? getUnassignedCount() : 0;
            canCreate=slot<=0 && selected>0 && canCreateArmyFromSelection();
            front=plan && hasFrontline(slot);
            goals=plan && hasAttackGoals(slot);
            if (!plan) Hoi4ArmyQuick517.resetClearArm();
            running=plan && primary.enabled;
            canExecute=plan && Hoi4ArmyQuick517.canToggleExecute(slot);
            refresh=false;
        }
    }

    // Equal counts can still represent a different set of divisions.
    private static boolean selectionChanged() {
        int size=FieldTouch.units==null ? 0 : FieldTouch.units.size();
        if (selectionSize==size) {
            int i=0;
            while (i<size && FieldTouch.units.contains(selectionIds[i])) i++;
            if (i==size) return false;
        }
        if (size>0) selectionIds=FieldTouch.units.toArray(selectionIds);
        selectionSize=size;
        return true;
    }

    private static void layout() {
        topW=barW=cancelW=0;
        if (!canShowTacticalHud() || ArmyDesk.panel!=null) { hide(); return; }
        boolean wasHidden=hidden;
        hidden=false;
        int pad=Math.max(3,CFG.PADDING), text=Math.max(1,CFG.TEXT_HEIGHT);
        int safeLeft=Math.max(0,AoCGame.LEFT), safeRight=Math.max(0,AoCGame.RIGHT);
        int nextMode=getMode();
        boolean nextBox=isBoxSelectMode(), nextRail=isRailDeployActive();
        if ((nextMode!=MODE_NONE && nextMode!=mode) || (nextBox && !boxMode) || (nextRail && !rail))
            Hoi4ArmyQuick517.clearSuccessFeedback();
        mode=nextMode;
        boxMode=nextBox;
        long active=getActiveArmySlot();
        int count=getSelectedCount();
        rail=nextRail;
        if (selectionChanged() || wasHidden || active!=slot || selected!=count) {
            selectionNs=System.nanoTime();
            refresh=true;
        }
        if (lastTarget!=FieldTouch.armyTarget || rail!=lastRailActive) refresh=true;
        if (active!=slot || active<=0 || mode!=MODE_NONE) closeMore();
        slot=active;
        selected=count;
        if (moreOpen) Hoi4ArmyQuick517.isClearArmed(slot);
        String feedback=Hoi4ArmyQuick517.getFeedbackText();
        updateArmy(feedback);
        stateId=resolveHudState(slot,units,selected);
        bar=stateId==4 ? armyBar : stateId==2 && selected<2 ? singleBar : stateId==3 && !plan ? emptyBar : bars[stateId];
        if (bar==emptyBar && moreOpen) closeMore();
        grid=units<=0 ? emptyGrid : plan ? armyGrid : unplannedGrid;
        keys=bar.length;
        FormationDockUi$Bounds bo=FormationDockUi.shown;
        boolean dock=bo!=null && bo.current();
        int mini=CFG.map==null || CFG.map.getMapBG()==null ? CFG.GAME_WIDTH/4
                : CFG.map.getMapBG().getMinimapWidth();
        int left=safeLeft+Math.max(0,mini)+pad;
        int right=Math.min(modesX,CFG.GAME_WIDTH-safeRight)-pad;
        int tabs=Math.max(text+2*pad,CFG.BUTTON_HEIGHT*3/5);
        int bottom=dock ? bo.y : Math.min(armyY>0 ? armyY : modesY,modesY);
        barH=Math.max(42,Math.round(CFG.BUTTON_HEIGHT*.68f));
        barY=bottom-tabs-2*pad-barH;
        topY = HudRoot399s43.topHudSafeBottom() + Math.max(8, 2 * CFG.PADDING);
        int top=topY;
        int bottomLimit=(dock ? bo.y : CFG.GAME_HEIGHT)-pad;
        barY=Math.min(barY,bottomLimit-barH);
        if (slot<=0 && (right-left<24*keys || barY<top)) {
            left=safeLeft;
            if (stateId!=2) right=CFG.GAME_WIDTH-safeRight;
            int edge=Math.min(CFG.GAME_HEIGHT,bottom-pad);
            if (edge-top<20) edge=bottomLimit;
            barH=Math.min(barH,Math.min(edge-top,Math.max(20,(edge-top)/2)));
            if (barH<1) return;
            barY=edge-barH;
        }
        if ((stateId==1 || stateId==2) && CFG.menuManager!=null) {
            SliderMenu menu=CFG.menuManager.getInGame_ProvinceAction();
            if (menu!=null && menu.getVisible() && barY+barH>menu.getPosY()-pad) {
                int beside=Math.max(left,menu.getPosX()+menu.getWidth()+pad);
                if (right-beside>=24*keys) left=beside;
                else {
                    int edge=menu.getPosY()-pad;
                    barH=Math.min(barH,edge-top);
                    if (barH<1) return;
                    barY=edge-barH;
                }
            }
        }
        int available=right-left;
        if (bar==armyBar && available<6*keys) {
            closeMore();
            barY=bottomLimit;
            layoutTop(safeLeft+pad,CFG.GAME_WIDTH-safeRight-pad,pad,text,feedback);
            return;
        }
        if (slot>0 && (available<96 || barY<top+pad+40 || barY<72)) {
            if (bar!=armyBar && available<96) {
                left=safeLeft;
                available=right-left;
            }
            int space=bottomLimit-top-pad;
            if (bar!=armyBar && available<96) available=CFG.GAME_WIDTH-safeRight-left;
            if (available<36 || space<3) { closeMore(); return; }
            right=left+available;
            barH=Math.min(barH,Math.max(space/3,space-44));
            barY=bottomLimit-barH;
        }
        cell=Math.min(Math.max(2*barH,6*text),available/keys);
        if (slot<=0 && (stateId==2 ? cell<6 || barY<0 : cell<24 || barY<top)) return;
        layoutTop(safeLeft+pad,CFG.GAME_WIDTH-safeRight-pad,pad,text,feedback);
        barW=keys*cell;
        int center=slot>0 ? CFG.GAME_WIDTH/2 : left+barW/2;
        if (dock && slot>0) for (int i=0;i<bo.count;i++) {
            if (bo.slots[i]!=slot) continue;
            int x=bo.x+i*bo.width;
            if (x+bo.width>0 && x<CFG.GAME_WIDTH) center=x+bo.width/2;
            break;
        }
        barX=clampBarX(center,barW,left,right);
        gap=Math.min(6,pad);
        if (moreOpen) {
            // Both populated grids end in RAIL, already on the army bar.
            gridSize=grid.length-(bar==armyBar ? 1 : 0);
            if (grid==armyGrid) stance=Hoi4ArmyQuick517.getStance(slot);
            int bottomEdge=barY-pad;
            int height=bottomEdge-top;
            if (height<2) { closeMore(); return; }
            if (bottomEdge<=modesY) {
                left=safeLeft;
                right=CFG.GAME_WIDTH-safeRight;
            }
            int minWidth=Math.max(76,5*text);
            int fit=Math.max(1,(right-left-gap)/(minWidth+gap));
            columns=Math.min(gridSize,Math.min(3,fit));
            // Widen before paging. Reserve a header for the page and close controls.
            int maxRows=Math.max(1,height/16-1);
            if (columns*maxRows<gridSize)
                columns=Math.min(fit,(gridSize+maxRows-1)/maxRows);
            int needed=(gridSize+columns-1)/columns;
            int bodyRows=Math.min(needed,Math.max(maxRows,(needed+1)/2));
            capacity=bodyRows*columns;
            if (capacity>=gridSize) secondPage=false;
            int rows=bodyRows+1;
            int width=Math.max(260,columns*Math.max(100,6*text)+(columns+1)*gap);
            int hint=Math.max(26,Math.min(40,text+pad));
            top+=Math.min(hint+pad,Math.max(0,height-rows*20-(rows+1)*gap));
            gap=Math.min(gap,Math.max(0,(bottomEdge-top-rows*16)/(rows+1)));
            if (!computePopupBounds(left,right,top,barX+barW,bottomEdge+gap,gap,
                    width,Math.max(40,text+2*pad),rows,popup)) {
                closeMore();
                return;
            }
            if (topW>0 && topY+topH+gap>popup[1]) {
                topH=popup[1]-gap-topY;
                if (topH<16) topW=0;
            }
            row=(popup[3]-(rows+1)*gap)/rows;
            col=(popup[2]-(columns+1)*gap)/columns;
            closeWidth=Math.min(row,(popup[2]-3*gap)/2);
        }
    }

    private static boolean enabled(int id) {
        return disabledReason(id)==null;
    }

    private static String disabledReason(int id) {
        switch (id) {
            case ATTACK: return front ? null : "请先画前线";
            case EXECUTE: return canExecute ? null : !front ? "请先画前线" : "无进攻目标，无法执行";
            case DROP_ATTACK: return goals ? null : "没有可删除的进攻线";
            case DROP_ALL: return plan ? null : "无作战计划，无法删除";
            case STANCE:
                if (!plan) return "无作战计划，无法调姿态";
                return units>0 ? null : "请先为集团军编入部队";
            case ALL: return units>0 ? null : "集团军无可选部队";
            case POP_FILL: case REFILL: case AUTO:
                return units>=24 ? "集团军已满编" : free>0 ? null : "暂无可编入的空闲师";
            case CREATE: return canCreate ? null : "请选择可编入的己方空闲师";
            case SPLIT: return selected>=2 ? null : "需选中至少 2 师才能拆半";
            default: return null;
        }
    }

    private static boolean reject(String reason) {
        Hoi4ArmyQuick517.resetClearArm();
        Hoi4ArmyQuick517.setFeedback(reason);
        Hoi4Sound515.tryPlay(CFG.soundsManager,SoundsManager.SOUND_CLICK3,.55f);
        CFG.setRender_3(true);
        return true;
    }

    private static String label(int id) {
        switch (id) {
            case FRONT: return "前线";
            case ATTACK: return "进攻";
            case BTN_FALLBACK: return "防线";
            case BTN_DELETE: return "删除";
            case EXECUTE: return running ? "暂停" : "执行";
            case MORE: return "更多";
            case BOX: return boxMode ? "框选中" : "框选";
            case AUTO: return "自动建军";
            case CREATE: return "新建集团军";
            case CANCEL: return "取消";
            case SPLIT: return "拆半";
            case FALLBACK: return "后备线";
            case RAIL: return "铁路调兵";
            case EXIT: return boxMode || rail && mode==MODE_NONE ? "退出" : "取消";
            // getStance swaps the stored balanced and cautious indices.
            case STANCE: return stance==0 ? "姿态:谨慎" : stance==1 ? "姿态:均衡" : "姿态:激进";
            case ALL: return "全选本军";
            case DESK: return "详细指挥";
            case DROP_ATTACK: return "只删进攻线";
            case DROP_ALL: return Hoi4ArmyQuick517.isClearArmed(slot) ? "再点确认删除" : "删除当前计划";
            case CLOSE: return "×";
            case PAGE: return secondPage ? "2/2 上一页" : "1/2 下一页";
            default: return "自动补满";
        }
    }

    private static Color accent(int id) {
        switch (id) {
            case FRONT: return mode==MODE_QUICK_FRONT ? amber : !front ? gold : null;
            case ATTACK: return mode==MODE_QUICK_ATTACK ? amber : !goals ? gold : null;
            case BTN_DELETE: return Hoi4MobileCmd517.isDeleteMode() ? red : null;
            case STANCE: return gold;
            case EXECUTE: return running ? amber : green;
            case MORE: return moreOpen ? gold : null;
            case BOX: return boxMode ? gold : null;
            case CREATE: case REFILL: return gold;
            case RAIL: return rail ? green : null;
            case EXIT: case DROP_ATTACK: case DROP_ALL: return red;
            default: return null;
        }
    }

    private static void panel(SpriteBatch batch,int skin,int x,int y,int w,int h) {
        if (!HudSkin399s43.draw(batch,skin,x,y,w,h)) {
            Image pixel=ImageManager.getImage(Images.pix255_255_255);
            if (pixel!=null) {
                batch.setColor(steel);
                pixel.draw(batch,x,y,w,h);
            }
        }
    }

    private static void button(SpriteBatch batch,int id,int x,int y,int w,int h) {
        Color accent=accent(id);
        boolean live=enabled(id);
        boolean held=live && pressed==id && (id==CANCEL || slot==downSlot);
        Color edge=!live ? muted : accent!=null ? accent : held ? gold : brass;
        Color ink=!live ? dim : held || accent==red ? Color.WHITE : accent!=null ? accent : paper;
        panel(batch,live && (held || accent!=null) ? HudSkin399s43.ACTION_SELECTED
                : HudSkin399s43.ACTION_NORMAL,x,y,w,h);
        Image pixel=ImageManager.getImage(Images.pix255_255_255);
        if (pixel!=null && w>4) {
            if (live && accent==red) batch.setColor(.46f,.09f,.08f,.96f);
            else if (!live) batch.setColor(.13f,.14f,.15f,.34f);
            else if (accent==green) batch.setColor(.04f,.57f,.33f,.29f);
            else if (accent!=null) batch.setColor(.93f,.59f,.12f,.26f);
            else batch.setColor(steel.r,steel.g,steel.b,.10f);
            pixel.draw(batch,x,y,w,h);
            if (held) {
                batch.setColor(1f,.92f,.74f,.18f);
                pixel.draw(batch,x+2,y+2,w-4,h-4);
            }
        }
        String text=id==RAIL && bar==armyBar ? "铁路" : id==RAIL && w-4<4*CFG.TEXT_HEIGHT ? "铁调" : label(id);
        HudClock399s43.label(batch,text,x+2,y+2,w-4,h-4,ink,1f);
        if (pixel!=null && w>4) {
            int border=id==EXIT ? 2 : 1;
            batch.setColor(edge);
            pixel.draw(batch,x,y,w,border);
            pixel.draw(batch,x,y,border,h);
            pixel.draw(batch,x+w-border,y,border,h);
            pixel.draw(batch,x,y+h-border,w,border);
            if (id!=EXIT && live && (held || accent!=null)) {
                if (held) batch.setColor(gold);
                pixel.draw(batch,x+3,y+h-2,w-6,1);
            }
        }
    }

    private static void drawPopup(SpriteBatch batch) {
        int x=popup[0]+gap, y=popup[1]+gap, w=popup[2]-2*gap;
        panel(batch,HudSkin399s43.PANEL_MAPMODE_BG,popup[0],popup[1],popup[2],popup[3]);
        int header=w-closeWidth-gap;
        if (capacity<gridSize) button(batch,PAGE,x,y,header,row);
        else {
            title.setLength(0);
            title.append("第").append(slot).append("集团军 · ").append(units).append("/24");
            HudClock399s43.label(batch,title,x,y,header,row,paper,1f);
        }
        button(batch,CLOSE,x+w-closeWidth,y,closeWidth,row);
        y+=row+gap;
        int start=secondPage ? capacity : 0;
        for (int i=0;i<capacity && start+i<gridSize;i++)
            button(batch,grid[start+i],x+i%columns*(col+gap),y+i/columns*(row+gap),col,row);
    }

    static void hide() {
        hidden=true;
        topW=barW=cancelW=0;
        closeMore();
        cancelGesture();
        forgetArmy();
    }

    static void draw(SpriteBatch batch) {
        layout();
        if (hidden || batch==null || barW==0 && topW==0) return;
        saved.set(batch.getColor());
        float oldSx = CFG.fontMain == null ? 0f : CFG.fontMain.getData().scaleX;
        float oldSy = CFG.fontMain == null ? 0f : CFG.fontMain.getData().scaleY;
        boolean hasFont = CFG.fontMain != null;
        try {
            if (topW>0) {
                int info=topW-cancelW;
                if (info>0) {
                    Color ink=cancelW==0 ? gold : paper;
                    if (hintAlpha>0f) {
                        Image pixel=ImageManager.getImage(Images.pix255_255_255);
                        batch.setColor(steel.r,steel.g,steel.b,hintAlpha);
                        if (pixel!=null) pixel.draw(batch,topX,topY,info,topH);
                        hintInk.a=hintAlpha;
                        ink=hintInk;
                    } else panel(batch,HudSkin399s43.PANEL_MAPMODE_BG,topX,topY,info,topH);
                    HudClock399s43.label(batch,caption,topX,topY,info,topH,ink,.94f);
                }
                if (cancelW>0) button(batch,EXIT,topX+info,topY,cancelW,topH);
            }
            if (barW>0) {
                panel(batch,HudSkin399s43.CMD_BAR_BG,barX,barY,barW,barH);
                for (int i=0;i<keys;i++) button(batch,bar[i],barX+i*cell,barY,cell,barH);

            }
            if (moreOpen) drawPopup(batch);
        } finally {
            batch.setColor(saved);
            if (hasFont && CFG.fontMain != null) CFG.fontMain.getData().setScale(oldSx, oldSy);
        }
    }

    private static boolean inside(int x,int y,int l,int t,int w,int h) {
        return x>=l && x<l+w && y>=t && y<t+h;
    }

    private static int target(int x,int y) {
        if (hidden) return 0;
        if (moreOpen) {
            if (!inside(x,y,popup[0],popup[1],popup[2],popup[3])) return OUTSIDE;
            int l=popup[0]+gap, t=popup[1]+gap, w=popup[2]-2*gap;
            if (inside(x,y,l+w-closeWidth,t,closeWidth,row)) return CLOSE;
            if (capacity<gridSize && inside(x,y,l,t,w-closeWidth-gap,row)) return PAGE;
            t+=row+gap;
            int start=secondPage ? capacity : 0;
            for (int i=0;i<capacity && start+i<gridSize;i++) {
                if (!inside(x,y,l+i%columns*(col+gap),t+i/columns*(row+gap),col,row)) continue;
                return grid[start+i];
            }
            return BACKGROUND;
        }
        if (inside(x,y,topX,topY,topW,topH))
            return x>=topX+topW-cancelW ? EXIT : BACKGROUND;
        if (inside(x,y,barX,barY,barW,barH)) {
            return bar[(x-barX)/cell];
        }
        return 0;
    }

    static boolean hit(int x,int y) { return target(x,y)!=0; }

    static boolean touchDown(int x,int y) {
        if (hidden) return false;
        boolean modal=moreOpen;
        int initial=target(x,y);
        if (initial==0) return false;
        downReason=disabledReason(initial);
        refresh=true;
        layout();
        pressed=initial==BACKGROUND ? BACKGROUND : target(x,y);
        if (modal && (!moreOpen || initial!=pressed)) pressed=OUTSIDE;
        else if (initial!=pressed) pressed=BACKGROUND;
        if (downReason==null) downReason=disabledReason(pressed);
        if (pressed==0) pressed=BACKGROUND;
        if (pressed==OUTSIDE) closeMore();
        downSlot=slot;
        downPrimary=primary;
        downState=stateId;
        downMode=mode;
        downRail=rail;
        downBox=boxMode;
        downRunning=running;
        return true;
    }

    static void cancelGesture() {
        pressed=0;
        downPrimary=null;
    }

    static boolean touchUp(int x,int y) {
        int id=pressed;
        pressed=0;
        if (id==0) return false;
        if (hidden || id==BACKGROUND || id==OUTSIDE) return true;
        refresh=true;
        layout();
        if (hidden || downMode!=mode || downRail!=rail || downBox!=boxMode) return true;
        if (id==EXIT || id==CLOSE || id==CANCEL) {
            if (id!=target(x,y)) return true;
        } else {
            if (downSlot>0 && (slot<=0 || roster==null || roster.armySlots==null || !roster.armySlots.containsKey(downSlot)))
                return reject("集团军已失效，请重新选择");
            if (downSlot!=slot) return true;
            if (downPrimary!=null && primary==null) return reject("作战计划已失效，请重新选择");
            if (id!=target(x,y) || downState!=stateId) return true;
            String reason=disabledReason(id);
            if (reason!=null || downReason!=null) return reject(reason!=null ? reason : downReason);
            if (downPrimary!=primary || id==EXECUTE && running!=downRunning) return true;
        }
        refresh=true;
        int sound=SoundsManager.SOUND_CLICK;
        boolean ok=true, played=false;
        if (id!=DROP_ALL) Hoi4ArmyQuick517.resetClearArm();
        if (id!=PAGE && id!=MORE && id!=STANCE && id!=DROP_ALL && id!=POP_FILL) closeMore();
        switch (id) {
            case PAGE: secondPage=!secondPage; break;
            case SPLIT: ok=splitSelectionHalf()>0; break;
            case FALLBACK: ok=startFallbackLine(slot); break;
            case BTN_FALLBACK:
                if (Hoi4MobileCmd517.isDeleteMode()) Hoi4MobileCmd517.cancelDeleteMode();
                ok=Hoi4ArmyQuick517.openFallbackTool();
                break;
            case BTN_DELETE: ok=Hoi4MobileCmd517.toggleDeleteMode(); break;
            case RAIL:
                boolean closing=rail && (slot<=0 || Hoi4ArmyQuick517.selectionBelongsTo(slot));
                ok=toggleRailDeploy(slot) || (closing && !isRailDeployActive());
                break;
            case FRONT:
                startQuickFront(slot);
                if (getMode()!=MODE_QUICK_FRONT) return reject("无法进入前线绘制，请重新选择集团军");
                Hoi4ArmyQuick517.clearSuccessFeedback();
                sound=SoundsManager.SOUND_MOVE_ARMY;
                break;
            case ATTACK:
                startQuickAttack(slot);
                if (getMode()!=MODE_QUICK_ATTACK) return reject("无法进入进攻线绘制，请检查前线");
                Hoi4ArmyQuick517.clearSuccessFeedback();
                sound=SoundsManager.SOUND_WAR;
                break;
            case EXECUTE:
                ok=Hoi4ArmyQuick517.tryToggleExecute(slot);
                if (ok && !downRunning) sound=SoundsManager.SOUND_MOVE_ARMY;
                break;
            case MORE:
                if (moreOpen) closeMore();
                else {
                    if (boxMode) { exitBoxSelect(); played=true; }
                    else if (mode==MODE_QUICK_FRONT || mode==MODE_QUICK_ATTACK) Hoi4MobileCmd517.cancelMode();
                    Hoi4ArmyQuick517.clearSuccessFeedback();
                    moreOpen=true;
                }
                break;
            case BOX:
                Hoi4ArmyQuick517.clearSuccessFeedback();
                toggleBoxSelect();
                played=true;
                break;
            case AUTO: ok=onCreateFromDock(); played=ok; break;
            case CREATE: ok=quickCreateFromSelection(); played=ok; break;
            case STANCE:
                Hoi4ArmyQuick517.cycleStance(slot);
                ok=Hoi4ArmyQuick517.getStance(slot)!=stance;
                break;
            case REFILL: case POP_FILL: ok=quickFillArmy(slot)>0; break;
            case ALL: ok=Hoi4ArmyQuick517.trySelectArmyUnits(slot); break;
            case DESK:
                if (boxMode) { exitBoxSelect(); played=true; }
                else if (mode==MODE_QUICK_FRONT || mode==MODE_QUICK_ATTACK) Hoi4MobileCmd517.cancelMode();
                openLegacyArmyDesk(slot);
                ok=ArmyDesk.panel!=null && ArmyDesk.slot==slot;
                break;
            case DROP_ATTACK: ok=clearAttackLineOnly(slot); break;
            case DROP_ALL:
                ok=Hoi4ArmyQuick517.tryClearArmyOrders(slot);
                if (Hoi4ArmyQuick517.isClearArmed(slot)) {
                    ok=true;
                    sound=SoundsManager.SOUND_CLICK2;
                } else closeMore();
                break;
            case EXIT:
                if (boxMode) { exitBoxSelect(); played=true; }
                else if (rail && mode==MODE_NONE) toggleRailDeploy(0L);
                else clearAllSelectionAndMode();
                break;
            case CANCEL:
                if (rail) toggleRailDeploy(0L);
                clearAllSelectionAndMode();
                break;
            case CLOSE: break;
        }
        if (!played) Hoi4Sound515.tryPlay(CFG.soundsManager,ok ? sound : SoundsManager.SOUND_CLICK3,ok ? 1f : .55f);
        CFG.setRender_3(true);
        return true;
    }
}
