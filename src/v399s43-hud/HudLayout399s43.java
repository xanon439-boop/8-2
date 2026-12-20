package age.of.civilizations2.jakowski.lukasz;

/** Top-left origin. Call update before drawing or hit testing. Indices start at zero. */
public final class HudLayout399s43 {
    private HudLayout399s43() {}
    private static int width=-1,height=-1,text=-1,modes=-1,cards=-1;
    public static int clockX,clockY,clockW,clockH,minusX,toggleX,dateX,dateW,plusX,buttonSize;
    public static int speedX,speedY,speedW,speedH,globeX,globeY,globeSize;
    public static int modesX,modesY,modesW,modesH,modeSize,modeHeight;
    private static final int MODE_PAD=4, MODE_INSET=1;
    public static int armyX,armyY,armyW,armyH,cardW,visibleCards;
    public static int flagX,flagY,flagW,flagH,statsX,statsY,statsW,statsH;
    public static int actionsX,actionsY,actionsW,actionsH,actionW,alertsX,alertsY,alertsW,alertsH;

    public static int actionX(int i) { return actionsX+i*actionW; }
    public static final int SPEED_CELLS=5;
    private static int speedGap() { return dateW>=2*SPEED_CELLS-1 ? 1 : 0; }
    public static int speedCellX(int i) { return speedX+i*(dateW+speedGap())/SPEED_CELLS; }
    public static int speedCellW(int i) { return speedCellX(i+1)-speedCellX(i)-speedGap(); }
    public static int modeX(int i) { return modesX+MODE_PAD+i*modeSize+MODE_INSET; }
    public static int modeY(int i) { return modesY+MODE_PAD+MODE_INSET; }
    public static int modeW() { return modeSize-2*MODE_INSET; }
    public static int modeH() { return modeHeight-2*MODE_INSET; }
    public static int cardX(int i) { return armyX+i*cardW; }

    public static void update(int modeCount,int cardCount) {
        int w=Math.max(0,CFG.GAME_WIDTH),h=Math.max(0,CFG.GAME_HEIGHT);
        int t=Math.max(1,CFG.TEXT_HEIGHT);
        modeCount=Math.max(0,modeCount);
        cardCount=Math.max(0,cardCount);
        if(width==w && height==h && text==t && modes==modeCount && cards==cardCount) return;
        width=w; height=h; text=t; modes=modeCount; cards=cardCount;
        int gap=Math.min(Math.min(w,h)/32,Math.max(2,t/4));
        int railY=SupplyMap399s36.y();
        int room=Math.max(0,h-railY-SupplyMap399s36.h()-2*gap);
        clockY=globeY=gap;
        int idealClockH=Math.max(64,Math.min(116,Math.max(h/10,4*t)));
        int clockRoom=railY>0?Math.max(0,railY-2*gap):h;
        clockH=globeSize=Math.min(Math.min(w/12,h/5),Math.min(idealClockH,clockRoom));
        globeX=w-gap-globeSize;
        int budget=Math.max(0,globeX-2*gap-w/2);
        int minDateW=Math.min(40,budget);
        int maxBtn=(budget-minDateW)/3;
        int minBtn=Math.min(24,maxBtn);
        clockH=Math.min(clockRoom,Math.max(clockH,minBtn+minBtn/3));
        speedH=clockH<40?clockH/4:Math.max(10,clockH/4);
        buttonSize=Math.min(maxBtn,Math.max(minBtn,Math.min(clockH-speedH,budget/6)));
        dateW=Math.min(Math.max(minDateW,Math.max(12*t,4*buttonSize)),budget-3*buttonSize);
        clockW=3*buttonSize+dateW;
        clockX=minusX=globeX-gap-clockW;
        toggleX=minusX+buttonSize;
        dateX=toggleX+buttonSize;
        plusX=dateX+dateW;
        speedY=clockY+clockH-speedH;
        speedX=dateX;
        speedW=speedCellW(0);

        flagX=flagY=statsY=gap;
        int available=Math.max(0,clockX-gap-flagX);
        int row=Math.min(Math.max(24,t+t/2),Math.max(0,(h-2*gap)/6));
        statsH=actionsH=alertsH=row;
        flagH=2*row;
        flagW=Math.min(3*row,available/5);
        statsX=actionsX=flagX+flagW;
        actionW=Math.min(3*row,(available-flagW)/6);
        statsW=actionsW=6*actionW;
        actionsY=statsY+statsH;
        alertsX=flagX;
        alertsY=actionsY+actionsH;
        alertsW=flagW+actionsW;

        int inset=Math.min(Math.min(w,h)/2,Math.max(8,Math.min(10,gap)));
        int modeRoom=Math.max(0,h-inset-Math.max(globeY+globeSize,railY+SupplyMap399s36.h())-gap);
        // The army span below reserves the full dock width on both sides.
        int limit=Math.max(0,w*28/100-inset-gap-2*MODE_PAD);
        int preferred=Math.max(60,Math.min(116,Math.min(w/22,h/10)));
        modeSize=modes==0?0:Math.min(preferred,limit/modes);
        modeHeight=Math.min(Math.max(0,modeRoom-2*MODE_PAD),Math.max(60,Math.min(120,modeSize*11/10)));
        modesW=modes*modeSize+2*MODE_PAD;
        modesH=modeHeight+2*MODE_PAD;
        modesX=w-inset-modesW;
        modesY=h-inset-modesH;
        int span=Math.max(0,w-2*Math.max(w/4,modesW+inset+gap));
        int minimum=Math.max(32,Math.min(2*t,span/3));
        visibleCards=Math.min(cards,span/minimum);
        cardW=visibleCards==0?0:Math.min(Math.max(minimum,Math.min(3*t,h/10)),span/visibleCards);
        armyW=visibleCards*cardW;
        armyH=Math.min(Math.min(room,Math.max(0,h-gap-alertsY-alertsH)),cardW*4/3);
        armyX=(w-armyW)/2;
        armyY=h-gap-armyH;
    }
}
