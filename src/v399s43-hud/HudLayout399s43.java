package age.of.civilizations2.jakowski.lukasz;

/** Top-left origin. Call update before drawing or hit testing. Indices start at zero. */
public final class HudLayout399s43 {
    private HudLayout399s43() {}
    private static int width=-1,height=-1,text=-1,modes=-1,cards=-1,railLeft=-1,railTop=-1,railHeight=-1;
    private static int cachedLeft=-1,cachedRight=-1;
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
    public static int modeW() { return Math.max(0,modeSize-2*MODE_INSET); }
    public static int modeH() { return Math.max(0,modeHeight-2*MODE_INSET); }
    public static int cardX(int i) { return armyX+i*cardW; }

    public static void update(int modeCount,int cardCount) {
        int w=Math.max(0,CFG.GAME_WIDTH),h=Math.max(0,CFG.GAME_HEIGHT);
        int safeLeft=Math.max(0,AoCGame.LEFT),safeRight=Math.max(0,AoCGame.RIGHT);
        int t=Math.max(1,CFG.TEXT_HEIGHT);
        modeCount=Math.max(0,modeCount);
        if (cardCount < 0) cardCount=Math.max(0,cards);
        int railX=SupplyMap399s36.x(),railY=SupplyMap399s36.y(),railH=SupplyMap399s36.h();
        if(width==w && height==h && text==t && modes==modeCount && cards==cardCount
                && cachedLeft==safeLeft && cachedRight==safeRight
                && railLeft==railX && railTop==railY && railHeight==railH) return;
        cachedLeft=safeLeft; cachedRight=safeRight;
        int contentW=Math.max(0,w-safeLeft-safeRight);
        railLeft=railX; railTop=railY; railHeight=railH;
        width=w; height=h; text=t; modes=modeCount; cards=cardCount;
        float density=t/16f;
        int pad=Math.max(4,Math.round(6f * density));
        int gap=pad;
        int minBtn=Math.max(24,Math.round(34f * density));
        int room=Math.max(0,h-railY-railH-2*gap);
        clockY=globeY=gap;
        clockH=globeSize=Math.min(Math.min(contentW/14,h/8),Math.max(54,Math.min(76,Math.max(h/9,3*t+t/2))));
        globeX=w-safeRight-gap-globeSize;
        int budget=Math.max(0,globeX-2*gap-safeLeft-contentW/2);
        int rightEdge=globeX-gap;
        int clockRight=rightEdge;
        if (railX>=0 && railX<w-safeRight && clockY+clockH>railY && clockY<railY+railH) {
            if (railX-gap-safeLeft>=3) clockRight=Math.min(rightEdge,railX-gap);
            else clockY=railY+railH+gap;
        }
        int capacity=Math.max(0,clockRight-safeLeft-2*pad);
        budget=Math.min(capacity,Math.max(budget,3*minBtn+40));
        int minDateW=Math.min(40,Math.max(0,budget-3*minBtn));
        int maxBtn=(budget-minDateW)/3;
        speedH=clockH/4;
        int preferredBtn=clockH*3/4;
        buttonSize=Math.max(0,Math.min(maxBtn,Math.max(minBtn,preferredBtn)));
        buttonSize=Math.min(buttonSize,Math.max(1,clockH-speedH));
        dateW=Math.min(Math.max(minDateW,Math.max(10*t,4*buttonSize)),Math.max(0,budget-3*buttonSize));
        clockW=3*buttonSize+dateW;
        clockX=minusX=Math.max(0,clockRight-clockW);
        toggleX=minusX+buttonSize;
        dateX=toggleX+buttonSize;
        plusX=dateX+dateW;
        speedY=clockY+clockH-speedH;
        speedX=dateX;
        speedW=speedCellW(0);

        flagX=safeLeft+pad;
        flagY=statsY=gap;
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

        int inset=pad;
        int modeRoom=Math.max(0,h-inset-Math.max(clockY+clockH,railY+railH)-gap);
        // Cap the dock including its padding. The army span reserves the outer gaps below.
        int limit=Math.max(0,contentW*28/100-2*MODE_PAD);
        int preferred=Math.max(54,Math.min(68,Math.min(contentW/15,h/8)));
        modeSize=modes==0?0:Math.min(preferred,limit/modes);
        modeHeight=Math.min(Math.max(0,modeRoom-2*MODE_PAD),Math.max(56,Math.min(80,modeSize*11/10)));
        modesW=modes*modeSize+2*MODE_PAD;
        modesH=modeHeight+2*MODE_PAD;
        modesX=w-safeRight-inset-modesW;
        modesY=h-inset-modesH;
        int span=Math.max(0,contentW-2*Math.max(contentW/4,modesW+inset+gap));
        int minimum=Math.max(32,Math.min(2*t,span/3));
        visibleCards=Math.min(cards,span/minimum);
        cardW=visibleCards==0?0:Math.min(Math.max(minimum,Math.min(3*t,h/10)),span/visibleCards);
        armyW=visibleCards*cardW;
        armyH=Math.min(Math.min(room,Math.max(0,h-gap-alertsY-alertsH)),cardW*4/3);
        armyX=safeLeft+(contentW-armyW)/2;
        armyY=h-gap-armyH;
    }
}
