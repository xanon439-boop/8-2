package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.HudLayout399s43.*;

import static age.of.civilizations2.jakowski.lukasz.HudSkin399s43.*;
public final class HudRoot399s43 {
    private HudRoot399s43() {}
    private static final String[] MODES = {"政治", "外交", "补给", "地形", "铁路"};
    private static final String[] ACTIONS={"政治","外交","国策","贸易","决议","陆军"};
    private static final int[] DEPTS={10,12,16,17,18,19};
    private static final int ACTION=10, ADD=20, NEXT=21, CARD=30;
    private static final StringBuilder caption=new StringBuilder(96);
    private static final Color hudColor=new Color();
    private static int pressed, first, count, shown;
    private static long downSlot;
    private static boolean paging, gestureSuppressed, primaryConsumed;
    private static final MenuElement[] hiddenDate = new MenuElement[5];
    private static final boolean[] dateVisible = new boolean[5];

    public static void syncLegacyDate(MenuElement element, int index, boolean suppress) {
        // Keep the native date slots 10..12 separate from InGame[8] and ProvinceInfo[0].
        if (element == null || (index != 0 && index != 8 && (index < 10 || index > 12))) return;
        int slot = index == 8 ? 3 : index == 0 ? 4 : index - 10;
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
        return !RailConstruction399s38.drawing() && FrontRoster.country()>0;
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
        if(armyH<=0 || RailConstruction399s38.drawing()) return;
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
        if (pressed != 0 || gestureSuppressed) cancelMultiTouch();
        if (!suppressLegacyTurnButton()) {
            pressed = 0;
            return;
        }
        if (oSB == null) return;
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
        int selected = selectedMode();
        int inset = Math.min(modeSize / 8, Math.max(2, modeSize / 16));
        for (int i = 0; i < MODES.length; i++) {
            int y = modeY(i);
            HudSkin399s43.draw(oSB, pressed == -1-i || selected == i ? ACTION_SELECTED : ACTION_NORMAL,
                modesX+inset, y+inset, modesW-2*inset, modeSize-2*inset);
            HudClock399s43.label(oSB, MODES[i], modesX+inset, y+inset,
                modesW-2*inset, modeSize-2*inset);
        }
    }

    private static int target(int x, int y) {
        // Clock availability includes ModalGuard for every HUD target.
        if (!suppressLegacyTurnButton() || CFG.menuManager.getVisible_InGame_MapModes()) return 0;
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

    public static void cancelGesture() {
        pressed = 0;
        downSlot = 0;
        gestureSuppressed = true;
    }

    private static boolean cancelMultiTouch() {
        com.badlogic.gdx.Input input = com.badlogic.gdx.Gdx.input;
        if (input == null) return gestureSuppressed;
        if (!input.isTouched()) {
            gestureSuppressed = false;
            return false;
        }
        if (!gestureSuppressed) {
            for (int i = 1, n = input.getMaxPointers(); i < n; i++) {
                if (input.isTouched(i)) {
                    cancelGesture();
                    break;
                }
            }
        }
        return gestureSuppressed;
    }

    public static boolean touchDown(int x, int y) {
        primaryConsumed = false;
        if (cancelMultiTouch()) return false;
        pressed = target(x, y);
        downSlot=pressed>=CARD?army(first+pressed-CARD):0;
        primaryConsumed = pressed != 0;
        return primaryConsumed;
    }

    public static boolean touchUp(int x, int y) {
        // Cancellation clears the action, but the HUD still owns this release.
        boolean consumed = primaryConsumed;
        primaryConsumed = false;
        if (cancelMultiTouch()) return consumed;
        int id = pressed;
        pressed = 0;
        if (id == 0) return consumed;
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
            case -1: case -2: case -3: case -4: case -5:
                selectMode(-1-id);
                break;
            default: HudClock399s43.activate(id);
        }
        return true;
    }

    private static int selectedMode() {
        if (CFG.viewsManager == null) return -1;
        if (RailConstruction399s38.drawing()) return 4;
        int view = CFG.viewsManager.getActiveViewID();
        if (view < 0) return 0;
        if (Stance354.active()) return 1;
        if (view == ViewsManager.VIEW_SUPPLIES_MODE) return 2;
        return view == ViewsManager.VIEW_TERRAIN_TYPE_MODE ? 3 : -1;
    }

    private static void selectMode(int mode) {
        if (CFG.viewsManager == null || CFG.game == null || OrderMenu.active != null) return;
        if (mode == 4 && (CFG.SPECTATOR_MODE || SeaMap.specialPicking())) return;
        if (RailConstruction399s38.drawing()) {
            SupplyMap399s36.reset();
            CFG.setRender_3(true);
            if (mode == 4) return;
        }
        int view = CFG.viewsManager.getActiveViewID();
        if (mode == 1) {
            if (!Stance354.active()) Stance354.toggle();
            return;
        }
        int next = mode == 0 ? -1 : mode == 3 ? ViewsManager.VIEW_TERRAIN_TYPE_MODE
                : ViewsManager.VIEW_SUPPLIES_MODE;
        if (view != next && (mode == 0 || next >= 0)) {
            CFG.viewsManager.setActiveViewID(mode == 0 ? view : next, false);
            CFG.setRender_3(true);
        }
        if (mode != 4 || !HubSupply.mode() || !RailDesk399s37.ready()) return;
        int country = SupplyMap399s36.builder;
        int[] job = IndustryRules.country(country).railJob36;
        if (job != null) {
            RailDesk399s37.confirmJob(job, true);
            return;
        }
        int[] origin = RailWorks399s36.extend(country, null, CFG.game.getActiveProvinceID(),
                Game_Calendar.TURN_ID);
        if (origin == null) {
            SupplyMap399s36.note("请先选择己方陆地");
            return;
        }
        CampaignFix.selectHub(-1);
        SupplyMap399s36.draft = origin;
        SupplyMap399s36.editing = true;
        CFG.setRender_3(true);
    }

    public static void reset() {
        for (int i = 0; i < hiddenDate.length; i++)
            syncLegacyDate(hiddenDate[i], i == 3 ? 8 : i == 4 ? 0 : i + 10, false);
        pressed = 0;
        first=0;
        HudClock399s43.reset();
    }
}
