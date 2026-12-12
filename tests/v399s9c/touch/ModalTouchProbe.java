package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.graphics.Color;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import sun.misc.Unsafe;

public final class ModalTouchProbe {
    private static final class Overlay extends SliderMenu {
        public void onBackPressed() { setVisible(false); }
    }
    private static void ok(boolean condition, String what) {
        if (!condition) throw new AssertionError(what);

    }

    private static final Unsafe UNSAFE;

    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (Unsafe) f.get(null);
        } catch (Exception ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static void put(Object bean, String name, Object value) throws Exception {
        Field f = bean instanceof Class<?> ? ((Class<?>)bean).getDeclaredField(name) : bean.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(bean, value);
    }

    public static void main(String[] args) throws Exception {
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[] {Application.class}, (proxy, method, values) -> {
                    if (method.getName().equals("getType")) return Application.ApplicationType.Android;
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 0;
                    return null;
                });
        MenuManager manager = (MenuManager) UNSAFE.allocateInstance(MenuManager.class);
        SliderMenu keyboard = new Overlay();
        keyboard.setVisible(false);
        SliderMenu dialog = new Overlay();
        dialog.setVisible(false);
        put(manager, "keyboard", keyboard);
        put(manager, "dialogMenu", dialog);
        put(manager, "viewID", 1);
        put(manager, "menus", new ArrayList<>(List.of(List.of(dialog), List.of(keyboard))));
        CFG.menuManager = manager;
        CFG.editorManager = new EditorManager();
        Field render = CFG.class.getDeclaredField("renderUpdate_3");
        render.setAccessible(true);
        render.set(null, Proxy.newProxyInstance(render.getType().getClassLoader(),
                new Class<?>[] {render.getType()}, (proxy, method, values) -> null));
        AoCGame game = new AoCGame(null);

        CFG.map=(AoCMap)UNSAFE.allocateInstance(AoCMap.class);
        put(CFG.map,"mapScale",UNSAFE.allocateInstance(Map_Scale.class));
        put(CFG.map,"mapCoordinates",UNSAFE.allocateInstance(Map_Coordinates.class));
        put(CFG.map,"mapTouchManager",new Map_TouchManager());
        put(CFG.map,"mapScroll",UNSAFE.allocateInstance(Map_Scroll.class));
        put(manager,"activeSliderMenuID",-1);
        put(manager,"activeMenuElementID",-1);
        put(manager,"INGAME",1);
        put(manager,"fromViewID",-1);
        put(manager,"colorPicker", UNSAFE.allocateInstance(ColorPicker_AoC.class));
        CFG.GAME_WIDTH=1280; CFG.GAME_HEIGHT=720; CFG.TEXT_HEIGHT=16; CFG.PADDING=6; Touch399s6b.densityOverride=1;
        CFG.fontMain = new com.badlogic.gdx.graphics.g2d.BitmapFont(new com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData(), new com.badlogic.gdx.graphics.g2d.TextureRegion(), false);
        Gdx.files=(com.badlogic.gdx.Files)Proxy.newProxyInstance(com.badlogic.gdx.Files.class.getClassLoader(),new Class<?>[]{com.badlogic.gdx.Files.class}, (p,m,a) -> new com.badlogic.gdx.files.FileHandle(m.getName().equals("internal")?"/data/probe/"+a[0]:"nosound"));
        CFG.soundsManager=(SoundsManager)UNSAFE.allocateInstance(SoundsManager.class);
        put(CFG.soundsManager,"lSounds",new ArrayList<>());
        CFG.game=(Game)UNSAFE.allocateInstance(Game.class);
        Civilization nation=(Civilization)UNSAFE.allocateInstance(Civilization.class);
        nation.civGameData=(Save_Civ_GameData)UNSAFE.allocateInstance(Save_Civ_GameData.class);
        CivBonus_GameData spirit=new CivBonus_GameData();
        spirit.BONUS_TYPE=CivBonus_Type.BONUS;
        put(nation.civGameData,"lBonuses",new ArrayList<>(java.util.Collections.nCopies(20,spirit)));
        put(CFG.game,"iCivsSize",2);
        put(CFG.game,"lCivs",new ArrayList<>(List.of(UNSAFE.allocateInstance(Civilization.class),nation)));
        put(CFG.class,"activeCivInfo",1);
        SliderMenu root=new SliderMenu(), stats=new SliderMenu();
        root.setVisible(true); stats.setVisible(true);
        CountrySpirits.View src=new CountrySpirits.View();
        put(src,"country",nation);
        src.root=root;src.parent=stats;src.anchored=true;
        Button_Transparent icon=new Button_Transparent(0,0,45,45,true);
        src.initMenu(null,80,300,300,60,new ArrayList<>(List.of(icon)),false,true);
        src.setVisible(true); icon.setIsInView(true); icon.setClickable(true);icon.setVisible(true);
        var menus=new ArrayList<>(List.of(root,stats,src));
        put(manager,"menus",new ArrayList<>(List.of(List.of(dialog),menus)));
        put(manager,"orderOfMenu",new ArrayList<>(List.of(List.of(0),new ArrayList<>(List.of(2,1,0)))));
        put(manager,"INGAME_CIV_INFO2",1);
        put(manager,"INGAME_CIV_INFO",0);
        Field contacts=MapPinch385.class.getDeclaredField("contacts");contacts.setAccessible(true);
        SpiritPanel399s9.open(1, 0);
        SpiritPanel399s9 panel = (SpiritPanel399s9) menus.get(3);
        int lx = panel.getPosX() + 45;
        int ly = panel.getPosY() + 80;
        MenuElement close = panel.getMenuElement(20);
        int cx = panel.getMenuPosX() + close.getPosX() + close.getWidth() / 2;
        int cy = panel.getMenuPosY() + close.getPosY() + close.getHeight() / 2;
        System.out.printf("Spirit panel top=%d header=%d width=%d height=%d left=%d slop=%d movable=%b%n", panel.getPosY(),panel.getTitle().getHeight(),panel.getWidth(),panel.getHeight(),panel.getPosX(),Touch399s6b.slop(FieldTouch.slop()),panel.getMoveable());
        CountMenu target=new CountMenu();
        Button_Transparent big=new Button_Transparent(0,0,120,180,true);
        target.initMenu(null,lx-30,panel.getPosY()-35,120,180,new ArrayList<>(List.of(big)),false,true);
        target.setVisible(true); big.setIsInView(true); big.setClickable(true);big.setVisible(true);
        menus.set(0,target);
        for (int dy : new int[] {-40,80,30,-20,80,30,80,-20,30}) {
            if(!panel.getVisible()) SpiritPanel399s9.open(1,0);
            int tx=lx, ty=panel.getPosY()+dy;
            int order=manager.getActiveOrder(0); int count=target.count;
            game.touchDown(tx,ty,0,0);
            int down=number(manager,"activeSliderMenuID");
            game.touchUp(tx,ty,0,0);
            ok(target.count==count && manager.getActiveOrder(0)==3,"U1 click-through "+dy);
            if(dy==-40) ok(!panel.getVisible(),"U1 outside dismiss");
            if(dy==-20) ok(panel.getVisible() && down==-1,"U1 header");
            if(dy==80 || dy==30) ok(selected(panel)==(dy==80?1:0),"U1 row after title");
            System.out.printf("dy=%d clicked under=%d activeDown=%d visible=%b selected=%d front=%d→%d%n",dy,target.count-count,down,panel.getVisible(),selected(panel),order,manager.getActiveOrder(0));
        }
        if(panel.getVisible())panel.actionClose();
        game.touchDown(lx,ly,0,0);
        game.touchUp(lx,ly,0,0);
        ok(target.count==1,"U1 underlay tap after dismissal");
        System.out.printf("under total control=%d%n",target.count);
        menus.set(0,root);
        for (int mode: new int[]{0,1,2,3,4,5}) {
            SpiritPanel399s9.open(1,0);
            int tx=mode%2==1?cx:lx,ty=mode%2==1?cy:ly;
            game.touchDown(tx,ty,0,0);
            game.touchDown(640,350,1,0);
            game.touchDragged(700,250,1);
            if(mode<2)game.touchUp(700,250,1,0);
            if(mode>=4)game.touchCancelled(700,250,1,0);
            game.touchUp(tx,ty,0,0);
            if(mode>=2&&mode<4)game.touchUp(700,250,1,0);
            System.out.printf("pinch=%d active=%b selected=%d contacts=%d%n",mode,panel.getVisible(),selected(panel),contacts.getInt(null));
            if(panel.getVisible())panel.actionClose();
        }
        for (int mode=0;mode<8;mode++){
            SpiritPanel399s9.open(1,0);
            int start = panel.getPosY() + 300;
            game.touchDown(lx, start, 0, 0);
            for (int j = 1; j <= 4; j++) {
                game.touchDragged(lx, start - j * 36, 0);
                manager.update();
            }
            game.touchUp(lx, start-144, 0, 0);
            int off=offset(panel);
            for(int i=0;i<mode;i++)manager.update();
            int now=offset(panel);
            int tx=lx,ty=ly;
            game.touchDown(tx,ty,0,0);
            int d=number(manager,"activeMenuElementID");
            for(int i=0;i<3;i++)manager.update();
            game.touchUp(tx,ty,0,0);
            System.out.printf("inertia frames=%d offset=%d now=%d end=%d hit=%d selected=%d%n",mode,off,now,offset(panel),d,selected(panel));
            panel.actionClose();
        }
        for(int mode=0;mode<8;mode++) {
            SpiritPanel399s9.open(1,0);
            int tx=mode%2==1 ? cx : lx,ty=mode%2==1 ? cy : ly;
            game.touchDown(tx,ty,0,0);
            if(mode<2) {
                for(int j=0;j<100;j++) manager.update();
            } else if (mode<4) {
                game.touchDragged(tx+15,ty+15,0);
                game.touchDragged(tx,ty,0);
            } else if(mode<6){
                game.touchDragged(tx+16,ty+16,0);
                game.touchDragged(tx,ty,0);
            } else {
                Gesture379a.systemCancel();
            }
            game.touchUp(tx,ty,0,0);
            System.out.printf("holdOrDrag=%d active=%b selected=%d contacts=%d%n",mode,panel.getVisible(),selected(panel),contacts.getInt(null));
            if(panel.getVisible())panel.actionClose();
        }
        for(int[] dim:new int[][]{{1280,720,1},{1280,720,2},{2340,1080,3},{1920,1080,3},{2400,1080,4},{1120,540,2},{960,480,2},{854,480,1}}) {
            CFG.GAME_WIDTH=dim[0]; CFG.GAME_HEIGHT=dim[1]; Touch399s6b.densityOverride=dim[2];
            int tested=0,shortRow=0,wrong=0;
            for(int sel=0;sel<20;sel++) {
                SpiritPanel399s9.open(1,sel);
                MenuElement row=panel.getMenuElement(sel);
                if(!row.getIsInView()||!row.getClickable()||row.getHeight()<Touch399s6b.dp(44))shortRow++;
                for(int i=0;i<20;i++) {
                    row=panel.getMenuElement(i);
                    if(!(row.getIsInView()&&row.getClickable())) continue;
                    int tx=panel.getMenuPosX()+row.getPosX()+row.getWidth()/2;
                    int ty=panel.getMenuPosY()+row.getPosY()+row.getHeight()/2;
                    game.touchDown(tx,ty,0,0); game.touchUp(tx,ty,0,0);
                    if(selected(panel)!=i)wrong++;
                    tested++;
                }
                panel.actionClose();
            }
            ok(tested>0 && wrong==0 && shortRow==0,"U1 visible rows");
            System.out.printf("screen=%dx%d density=%d tested=%d selected_clipped=%d wrong_hits=%d%n",dim[0],dim[1],dim[2],tested,shortRow,wrong);
        }
        CFG.GAME_WIDTH=1280;CFG.GAME_HEIGHT=720;Touch399s6b.densityOverride=1;
        CFG.SPECTATOR_MODE = true;
        put(CFG.map, "sMAP_TAGS", new ArrayList<>());
        ScenarioRules399s.scope();
        put(ScenarioRules399s.class,"document",new com.badlogic.gdx.utils.JsonReader().parse(new com.badlogic.gdx.files.FileHandle("/data/probe/rules")));
        System.out.println("party catalog available="+PoliticsFilesAuthority.catalogAvailable());
        var constructor = PartyPanel399s9.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        PartyPanel399s9 party = constructor.newInstance();
        Method bind = PartyPanel399s9.class.getDeclaredMethod("bind", Game.class, int.class, PartyPolitics.State.class);
        bind.setAccessible(true);
        Field shown=PartyPanel399s9.class.getDeclaredField("shares"), status=PartyPanel399s9.class.getDeclaredField("standing");
        shown.setAccessible(true); status.setAccessible(true);
        for(int[] votes:new int[][]{{425,450,125},{450,425,125},{440,440,120},{470,405,125}}) {
            PartyPolitics.State state = new PartyPolitics.State(new String[]{"First","Second","Hold"}, votes);
            state.incumbent="Hold"; state.electionsPaused=true;
            bind.invoke(party,CFG.game,1,state);
            int[] est=(int[])shown.get(party);
            ok(number(party,"leading")== (votes[0]==470 ? 0 : -1),"U2 foreign rounding");
            ok(((String)status.get(party)).indexOf('\n')<0,"U4 foreign single line");
            System.out.printf("foreign=%b real=%s view=%s leading=%d text=%s%n",FrontRoster.country()!=1,java.util.Arrays.toString(votes),java.util.Arrays.toString(est),number(party,"leading"),((String)status.get(party)).replace('\n','/'));
        }
        Scenario_GameData kr=(Scenario_GameData)CFG.deserialize(new com.badlogic.gdx.files.FileHandle("/data/probe/kr").readBytes());
        int tested=0, ties=0, wrong=0;
        for(int idx=0;idx<kr.initialCountrySetup.size();idx++){
            ScenarioSetup.Data d=(ScenarioSetup.Data)kr.initialCountrySetup.get(idx);
            if(d==null || d.partyOpening185==null) continue;
            PartyPolitics.State state=d.partyOpening185;
            int[] exact=state.shares.clone();
            int elected=PartyPolitics.winner(state);
            bind.invoke(party,CFG.game,1,state);
            int[] est=(int[])shown.get(party);
            int leading=number(party,"leading");
            int displayed=java.util.Arrays.stream(est).max().getAsInt();
            int nearLeader=0;
            for(int v:est) if(displayed-v<=1)nearLeader++;
            if(nearLeader>1)ties++;
            if(nearLeader>1 ? leading!=-1 : leading<0 || est[leading]!=displayed)wrong++;
            ok(java.util.Arrays.equals(exact,state.shares) && elected==PartyPolitics.winner(state),"U2 actual elections");
            ok(java.util.Arrays.stream(est).sum()==1000,"U3 estimated sum");
            ok(((String)status.get(party)).indexOf('\n')<0,"U4 KR single line");
            tested++;
        }
        ok(tested>0 && wrong==0,"U2 opening party standings");
        System.out.printf("KR tested=%d estimated_ties=%d inversion=%d%n",tested,ties,wrong);
        // 自制名单包含同一位被取缔成员。人数分散在 2.5% 阈值以下时不能将支持率重新分派给非法党。
        for(int n:new int[]{41,43,44,51,128}) {
            int[] raw=new int[n];
            String[] names=new String[n];
            for(int i=0;i<n;i++){names[i]="party"+i;raw[i]=1000/n + (i<1000%n?1:0);}
            PartyPolitics.State state=new PartyPolitics.State(names,raw);
            state.incumbent=names[0]; state.electionsPaused=true;
            PartyOpening399s9b.check(state,"check");
            PartyPolitics.ban(state,n-1);
            boolean banned=PartyPolitics.banned(state,n-1);
            int[] est=PartyChart.displayShares(1,state);
            bind.invoke(party, CFG.game,1,state);
            ok(banned && est[n-1]==0 && ((int[])shown.get(party))[n-1]==0
                    && java.util.Arrays.stream(est).sum()==1000,"U3 banned "+n);
            System.out.printf("many parties=%d lastBanned=%b actual=%d shown=%d bound=%d maxLegalShare=%d sum=%d%n",n,banned,state.shares[n-1],est[n-1],((int[])shown.get(party))[n-1],java.util.Arrays.stream(state.shares).max().getAsInt(),java.util.Arrays.stream(est).sum());
        }
        PartyPolitics.State tied=new PartyPolitics.State(new String[]{"First","Second","Hold"},new int[]{440,440,120});
        tied.incumbent="Second"; tied.electionsPaused=true;
        int chosen=PartyView399s9c.leading(tied,tied.shares,true);
        String domestic=PartyView399s9c.summary(tied,chosen,true);
        ok(chosen==1 && !domestic.contains("\n") && domestic.contains("平票"),"U4 own tie");
        PartyPolitics.State history=new PartyPolitics.State(new String[]{"First","Second","Hold"},new int[]{402,438,160});
        history.incumbent="Hold"; history.electionsPaused=true;
        var pre=PartyHistory.support(history);
        int[] old=PartyChart.displayShares(1,history);
        PartyPolitics.setShare(history,0,405);
        PartyHistory.record(history,pre,"test cause");
        bind.invoke(party,CFG.game,1,history);
        System.out.printf("history old=%s new=%s trend=%s last=%s%n",java.util.Arrays.toString(old),java.util.Arrays.toString((int[])shown.get(party)),PartyHistory.badge(history,0,Game_Calendar.currentTurn()),PartyHistory.lastReason(history,0,Game_Calendar.currentTurn()));
        ScenarioSetup.Data els=(ScenarioSetup.Data)kr.initialCountrySetup.get(35);
        PartyPolitics.State es=els.partyOpening185;
        System.out.println("ELS opening electionsPaused="+es.electionsPaused);
        bind.invoke(party,CFG.game,1,es);
        String title=(String)status.get(party);
        Field sch=PartyPanel399s9.class.getDeclaredField("schedule"); sch.setAccessible(true);
        String schedule=(String)sch.get(party);
        System.out.printf("ELS: index8=%s index9=%s estimated=%s text=%s schedule=%s%n", PartyPolitics.displayName(es,8),PartyPolitics.displayName(es,9),java.util.Arrays.toString((int[])shown.get(party)),title.replace('\n','/'),schedule.replace('\n','/'));
        Method draw=PartyPanel399s9.class.getDeclaredMethod("label",SpriteBatch.class,String.class,int.class,int.class,int.class,int.class,Color.class);
        draw.setAccessible(true);
        FakeBatch batch=(FakeBatch)UNSAFE.allocateInstance(FakeBatch.class);
        ProbeFont font=new ProbeFont();
        CFG.fontMain=font;
        int width=number(party,"rightX")-3*number(party,"pad");
        int h=Math.max(CFG.TEXT_HEIGHT,Touch399s6b.dp(14));
        System.out.printf("label test w=%d h=%d%n",width,h);
        for(int lh : new int[]{16,18,20}) {
            font.getData().lineHeight=lh; font.getData().down=-lh;
            System.out.println("font line height="+lh);
            draw.invoke(null,batch,title,0,100,width,h,Color.WHITE);
            draw.invoke(null,batch,schedule,0,100+h,width,h,Color.WHITE);
        }
        ok(font.calls==6,"U4 schedule and title");
        System.out.println("PASS U1-U4");
    }
    private static class FakeBatch extends SpriteBatch {
        public boolean isDrawing() {return true;}
        public int holds;
        public float getPackedColor() {return 0;}
        public void setPackedColor(float f){}
    }
    private static class ProbeFont extends BitmapFont {
        int calls;
        ProbeFont() {
            super(new BitmapFontData(),new TextureRegion(),false);
            BitmapFontData d=getData(); d.lineHeight=18f; d.down=-18f; d.capHeight=16f;
            Glyph g=new Glyph(); g.xadvance=13; g.height=16;g.width=13;g.id=45;
            d.missingGlyph=g;
        }
        public GlyphLayout draw(Batch batch,CharSequence text,float x,float y){
            GlyphLayout lay=new GlyphLayout(this,text);
            if(x==0) {
                ok(lay.runs.size==1 && lay.height<=CFG.TEXT_HEIGHT,"U4 clipped heading");
                calls++;
            }
            if(x==0)System.out.printf("draw=%s y=%.2f height=%.2f/%d runs=%d end=%.2f%n",text.toString().replace('\n','/'),-y,lay.height,CFG.TEXT_HEIGHT,lay.runs.size,-y+lay.height);
            return lay;
        }
    }

    private static class CountMenu extends SliderMenu {
        int count;
        public void actionElement(int id){count++;}
    }
    private static int selected(SliderMenu panel) throws Exception {
        return number(panel, "selected");
    }

    private static int number(Object panel, String key) throws Exception {
        Field f = panel.getClass().getDeclaredField(key);
        f.setAccessible(true);
        return f.getInt(panel);
    }

    private static int offset(SliderMenu panel) {
        return panel.getPosY() - panel.getMenuPosY();
    }
}
