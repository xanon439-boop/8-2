package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.HudLayout399s43.*;

import static age.of.civilizations2.jakowski.lukasz.HudSkin399s43.*;
public final class HudRoot399s43 {
    private HudRoot399s43() {}
    private static final String[] MODES = {"地图", "外交", "占领"};
    private static final String[] ACTIONS={"政治","外交","国策","贸易","决议","陆军"};
    private static final int[] DEPTS={10,12,16,17,18,19};
    private static final int ACTION=10, ADD=20, NEXT=21, CARD=30;
    private static final StringBuilder caption=new StringBuilder(96);
    private static final Color hudColor=new Color();
    private static int pressed, first, count, shown;
    private static long downSlot;
    private static boolean paging;
    private static final MenuElement[] hiddenDate = new MenuElement[3];
    private static final boolean[] dateVisible = new boolean[3];

    public static void syncLegacyDate(MenuElement element, int index, boolean suppress) {
        int slot = index - 10;
        if (element == null) return;
        if (suppress) {
            if (hiddenDate[slot] != element) {
                dateVisible[slot] = element.getVisible();
                hiddenDate[slot] = element;
            }
            element.setVisible(false);
        } else if (hiddenDate[slot] == element) {
            element.setVisible(dateVisible[slot]);
            hiddenDate[slot] = null;
        }
    }

    public static boolean suppressLegacyResourceBox() {
        return suppressLegacyTurnButton();
    }

    public static boolean suppressLegacyTensionGlobe() {
        return Clock399s43.available();
    }

    private static long slotAt(int index) {
        Object value=ArmyDesk.slots.get(index);
        return value instanceof Long ? ((Long)value).longValue() : 0;
    }

    private static long army(int index) {
        for(int i=0;i<ArmyDesk.slots.size();i++) {
            long id=slotAt(i);
            if(id>0 && index--==0) return id;
        }
        return 0;
    }

    private static void layout() {
        count=0;
        int me=FrontRoster.country();
        if(me>0) for(int i=0;i<ArmyDesk.slots.size();i++)
            if(slotAt(i)>0) count++;
        update(MODES.length,me>0?count+1:0);
        paging=count+1>visibleCards && visibleCards>=3;
        int capacity=Math.max(0,visibleCards-(paging?2:1));
        if(!paging || first>=count) first=0;
        shown=Math.min(capacity,count-first);
    }

    // Native HUD owns the flag, statistics, alerts and their touch targets.
    private static boolean actionsVisible() {
        return FrontRoster.country()>0 && !ModalGuard399s9.isAnyOpen(CFG.menuManager);
    }

    private static void actions(SpriteBatch b) {
        if(!actionsVisible()) return;
        HudSkin399s43.draw(b,PANEL_FUNCTIONS,actionsX,actionsY,actionsW,actionsH);
        for(int i=0;i<ACTIONS.length;i++) {
            HudSkin399s43.draw(b,pressed==ACTION+i?ACTION_SELECTED:ACTION_NORMAL,
                actionX(i),actionsY,actionW,actionsH);
            HudClock399s43.label(b,ACTIONS[i],actionX(i),actionsY,actionW,actionsH);
        }
    }

    private static void cards(SpriteBatch b) {
        if(armyH<=0) return;
        for(int i=0;i<visibleCards;i++) {
            int x=cardX(i);
            if(i==visibleCards-1) {
                if(!HudSkin399s43.draw(b,ARMY_ADD,x,armyY,cardW,armyH))
                    HudClock399s43.label(b,"+",x,armyY,cardW,armyH);
            } else if(paging && i==visibleCards-2) {
                HudSkin399s43.draw(b,ACTION_NORMAL,x,armyY,cardW,armyH);
                HudClock399s43.label(b,first+shown<count?">":"|<",x,armyY,cardW,armyH);
            } else if(i<shown) {
                long id=army(first+i);
                HudSkin399s43.draw(b,id==ArmyDesk.slot?ARMY_SELECTED:ARMY_CARD,x,armyY,cardW,armyH);
                caption.setLength(0);
                caption.append('#').append(id);
                HudClock399s43.label(b,caption,x,armyY+armyH*2/3,cardW,armyH-armyH*2/3);
            }
        }
    }

    public static boolean suppressLegacyTurnButton() {
        return Clock399s43.available();
    }

    public static void draw(SpriteBatch oSB) {
        if (pressed != 0) cancelMultiTouch();
        if (oSB == null || !suppressLegacyTurnButton()) return;
        layout();
        hudColor.set(oSB.getColor());
        try {
            oSB.setColor(Color.WHITE);
            drawHud(oSB);
        } finally {
            oSB.setColor(hudColor);
        }
    }

    private static void drawHud(SpriteBatch oSB) {
        actions(oSB);
        cards(oSB);
        HudClock399s43.draw(oSB);
        if (modeSize <= 0) return;
        HudSkin399s43.draw(oSB, PANEL_MODES, modesX, modesY, modesW, modesH);
        int inset = Math.min(modeSize / 8, Math.max(2, modeSize / 16));
        for (int i = 0; i < MODES.length; i++) {
            int y = modeY(i);
            HudSkin399s43.draw(oSB, pressed == -1-i ? ACTION_SELECTED : ACTION_NORMAL,
                modesX+inset, y+inset, modesW-2*inset, modeSize-2*inset);
            HudClock399s43.label(oSB, MODES[i], modesX+inset, y+inset,
                modesW-2*inset, modeSize-2*inset);
        }
    }

    private static int target(int x, int y) {
        if (!suppressLegacyTurnButton() || CFG.menuManager.getVisible_InGame_MapModes()
                || CFG.menuManager.getDialogMenu().getVisible()
                || CFG.menuManager.getKeyboard().getVisible()) return 0;
        layout();
        if (modeSize > 0 && x >= modesX && x < modesX + modesW) {
            for (int i = 0; i < MODES.length; i++) {
                int top = modeY(i);
                if (y >= top && y < top + modeSize) return -1 - i;
            }
        }
        if(actionsVisible()) {
            if(y>=actionsY && y<actionsY+actionsH) {
                for(int i=0;i<ACTIONS.length;i++) {
                    int left=actionX(i);
                    if(x>=left && x<left+actionW) return ACTION+i;
                }
            }
            if(x>=armyX && x<armyX+armyW && y>=armyY && y<armyY+armyH && FormationDockUi.mapAvailable()) {
                int i=(x-armyX)/cardW;
                if(i==visibleCards-1) return ADD;
                if(paging && i==visibleCards-2) return NEXT;
                if(i<shown) return CARD+i;
            }
        }
        return HudClock399s43.hit(x, y);
    }

    private static boolean cancelMultiTouch() {
        if (com.badlogic.gdx.Gdx.input == null || !com.badlogic.gdx.Gdx.input.isTouched(1)) return false;
        pressed = 0;
        return true;
    }

    public static boolean touchDown(int x, int y) {
        if (cancelMultiTouch()) return false;
        pressed = target(x, y);
        downSlot=pressed>=CARD?army(first+pressed-CARD):0;
        return pressed != 0;
    }

    public static boolean touchUp(int x, int y) {
        if (cancelMultiTouch()) return false;
        int id = pressed;
        pressed = 0;
        if (id == 0) return false;
        if (target(x, y) != id) return true;
        if(id>=CARD) {
            if(downSlot>0 && downSlot==army(first+id-CARD)) ArmyDesk.pickArmy(downSlot);
        } else if(id==NEXT) {
            first=first+shown<count?first+shown:0;
        } else if(id==ADD) {
            int me=FrontRoster.country();
            if(DivisionRuntime.active(me)) {
                FieldTouch.refreshSelection();
                if(FieldTouch.units.isEmpty()) ArmyDesk400.openCreate();
                else FieldTouch.createSelectedArmy(me);
            }
        } else if(id>=ACTION && id<ACTION+ACTIONS.length) Dept314.open(DEPTS[id-ACTION]);
        else switch (id) {
            case HudClock399s43.GLOBE: WorldTension.open(); break;
            case -1: CFG.menuManager.setVisible_InGame_MapModes(true); break;
            case -2: Stance354.toggle(); break;
            case -3: OccMap340.toggle(); break;
            default: HudClock399s43.activate(id);
        }
        return true;
    }

    public static void reset() {
        for (int i = 0; i < hiddenDate.length; i++)
            syncLegacyDate(hiddenDate[i], i + 10, false);
        pressed = 0;
        first=0;
        HudClock399s43.reset();
    }
}
