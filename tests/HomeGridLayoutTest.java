package id.dot.launcher;

public final class HomeGridLayoutTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        cells();
        drops();
        paging();
        sizes();
        keyboard();
        System.out.println("HomeGridLayout: "+n+" checks passed");
    }

    /** Review item 18: the keyboard pads the window only where a field in it needs the room. */
    private static void keyboard(){
        check(HomeGridLayout.padsForIme(true,true),"grid: the Drawer's and the Settings hub's search stay above the keyboard");
        check(!HomeGridLayout.padsForIme(false,true),"grid: Home and the Settings pages keep their size under a dialog's keyboard, so widgets are not resized");
        check(HomeGridLayout.padsForIme(false,false)&&HomeGridLayout.padsForIme(true,false),"Klasik pads everywhere, as before");
    }

    private static void cells(){
        for(int length:new int[]{1,7,100,1173,1174,1175,2000})for(int count=1;count<=8;count++){
            int sum=0,min=Integer.MAX_VALUE,max=0;
            for(int c=0;c<count;c++){int e=HomeGridLayout.extent(c,1,length,count);sum+=e;min=Math.min(min,e);max=Math.max(max,e);}
            check(sum==length&&max-min<=1,"cells of "+length+"/"+count+" cover the axis evenly");
            check(HomeGridLayout.start(0,length,count)==0&&HomeGridLayout.start(count,length,count)==length,"first and last edge "+length+"/"+count);
            check(HomeGridLayout.extent(0,count,length,count)==length,"full span is the whole axis "+length+"/"+count);
            for(int p=0;p<length;p++){
                int c=HomeGridLayout.cellAt(p,length,count);
                check(c>=0&&c<count&&HomeGridLayout.start(c,length,count)<=p&&p<HomeGridLayout.start(c+1,length,count),"pixel "+p+" of "+length+"/"+count);
            }
        }
        check(HomeGridLayout.cellAt(-1,100,4)==-1&&HomeGridLayout.cellAt(100,100,4)==-1&&HomeGridLayout.cellAt(Float.NaN,100,4)==-1,"outside the axis");
        check(HomeGridLayout.cellAt(5,0,4)==-1&&HomeGridLayout.cellAt(5,100,0)==-1&&HomeGridLayout.start(2,100,0)==0,"empty axis");
        check(HomeGridLayout.start(-3,100,4)==0&&HomeGridLayout.start(9,100,4)==100,"index clamped");
    }

    private static void drops(){
        // POCO F7 portrait, 4 columns: 361 dp of grid at density 2.75 is 993 px.
        int width=993;
        for(int c=0;c<4;c++){
            float centre=HomeGridLayout.start(c,width,4)+HomeGridLayout.extent(c,1,width,4)/2f;
            check(HomeGridLayout.footprint(centre,width,4,1)==c,"icon centre lands in its cell "+c);
        }
        for(int span=1;span<=4;span++)for(int x=-50;x<=width+50;x+=7){
            int f=HomeGridLayout.footprint(x,width,4,span);
            check(f>=0&&f+span<=4,"footprint inside the grid, span "+span+" at "+x);
        }
        check(HomeGridLayout.footprint(width/2f,width,4,2)==1,"two-cell item centred on the middle");
        check(HomeGridLayout.footprint(width/2f,width,4,4)==0&&HomeGridLayout.footprint(0,width,4,9)==0,"full or oversized span starts at 0");
        check(HomeGridLayout.footprint(width*.3f,width,4,3)==0&&HomeGridLayout.footprint(width*.7f,width,4,3)==1,"three wide snaps to the nearer side");
        check(HomeGridLayout.footprint(10,0,4,1)==0,"no width");
        float zone=28*2.75f;
        check(HomeGridLayout.edge(0,width,zone)==-1&&HomeGridLayout.edge(zone-1,width,zone)==-1&&HomeGridLayout.edge(-40,width,zone)==-1,"left edge");
        check(HomeGridLayout.edge(width-1,width,zone)==1&&HomeGridLayout.edge(width+30,width,zone)==1,"right edge");
        check(HomeGridLayout.edge(zone,width,zone)==0&&HomeGridLayout.edge(width/2f,width,zone)==0&&HomeGridLayout.edge(width-zone,width,zone)==0,"middle");
        check(HomeGridLayout.edge(5,100,60)==0&&HomeGridLayout.edge(5,0,10)==0,"zone wider than half the width is ignored");
        HomeGridLayout.EdgeDwell dwell=new HomeGridLayout.EdgeDwell();
        check(!dwell.hover(0,0)&&dwell.due(10000)==0,"no edge, no flip");
        check(dwell.hover(1,1000)&&dwell.due(1599)==0&&dwell.due(1600)==1,"right edge flips after 600 ms");
        check(!dwell.hover(1,1500)&&dwell.due(1600)==1,"staying on the edge keeps the dwell");
        dwell.restart(1600);check(dwell.due(2199)==0&&dwell.due(2200)==1,"next flip needs another dwell");
        check(dwell.hover(-1,2300)&&dwell.due(2800)==0&&dwell.due(2900)==-1,"other edge starts over");
        check(dwell.hover(0,2950)&&dwell.due(9000)==0&&dwell.side()==0,"leaving the edge cancels");
        dwell.hover(1,0);dwell.clear();check(dwell.due(5000)==0&&dwell.hover(1,6000),"clear forgets the edge");
    }

    private static void paging(){
        int w=1080;float d=2.75f;
        check(HomeGridLayout.settlePage(1,3,-50,0,w,d)==1,"short slow drag stays");
        check(HomeGridLayout.settlePage(1,3,-400,0,w,d)==2&&HomeGridLayout.settlePage(1,3,400,0,w,d)==0,"long drag changes page");
        check(HomeGridLayout.settlePage(1,3,-60,-2000,w,d)==2&&HomeGridLayout.settlePage(1,3,60,2000,w,d)==0,"fling changes page");
        check(HomeGridLayout.settlePage(1,3,-60,2000,w,d)==1,"fling against the drag stays");
        check(HomeGridLayout.settlePage(1,3,-20,-4000,w,d)==1,"tiny flick stays");
        check(HomeGridLayout.settlePage(0,3,500,3000,w,d)==0&&HomeGridLayout.settlePage(2,3,-500,-3000,w,d)==2,"no page past the ends");
        check(HomeGridLayout.settlePage(0,1,-900,-3000,w,d)==0&&HomeGridLayout.settlePage(5,3,0,0,w,d)==2,"single page and clamped current");
        check(HomeGridLayout.dragOffset(-300,1,3,w)==-300&&HomeGridLayout.dragOffset(300,1,3,w)==300,"follows the finger between pages");
        check(HomeGridLayout.dragOffset(-5000,1,3,w)==-w,"at most one page");
        float edge=HomeGridLayout.dragOffset(300,0,3,w),far=HomeGridLayout.dragOffset(3000,0,3,w);
        check(edge>0&&edge<300&&far>edge&&far<w*.18f,"resistance before the first page");
        check(HomeGridLayout.dragOffset(-300,2,3,w)<0&&HomeGridLayout.dragOffset(-300,2,3,w)>-300,"resistance after the last page");
        check(HomeGridLayout.dragOffset(100,0,1,0)==0,"no width");
    }

    private static void sizes(){
        // POCO F7: 361 x about 570 dp of grid.
        check(HomeGridLayout.iconDp(361/4f,570/6f,true,1f,52)==52,"4x6 keeps the 52 dp Home icon");
        check(HomeGridLayout.iconDp(361/5f,570/7f,true,1f,52)==49,"5x7 shrinks to the row");
        int small=HomeGridLayout.iconDp(361/6f,570/8f,true,1f,52);
        check(small>=36&&small+32<=570/8f&&small+8<=361/6f,"6x8 icon and label fit the cell");
        check(HomeGridLayout.iconDp(361/6f,570/8f,false,1f,52)==52,"without labels the width limits the icon");
        check(HomeGridLayout.iconDp(90,95,true,1.3f,52)<=95-32-14*.3f,"large font leaves room for the label");
        check(HomeGridLayout.iconDp(20,20,true,2f,52)==24,"at least 24 dp");
        check(HomeGridLayout.span(40,90,4)==1&&HomeGridLayout.span(94,90,4)==1&&HomeGridLayout.span(95,90,4)==2,"slack before another cell");
        check(HomeGridLayout.span(250,90,4)==3&&HomeGridLayout.span(1000,90,4)==4,"bounded by the grid");
        check(HomeGridLayout.span(0,90,4)==1&&HomeGridLayout.span(-5,90,4)==1&&HomeGridLayout.span(100,0,4)==1&&HomeGridLayout.span(100,Float.NaN,4)==1&&HomeGridLayout.span(100,90,0)==1,"degenerate input is one cell");
        check(HomeGridLayout.span(Integer.MAX_VALUE,1,6)==6,"huge size capped");
        check(HomeGridLayout.maxSpan(0,90,4)==4&&HomeGridLayout.maxSpan(-1,90,6)==6&&HomeGridLayout.maxSpan(100,0,4)==4,"no maximum allows the whole grid");
        check(HomeGridLayout.maxSpan(175,90,4)==1&&HomeGridLayout.maxSpan(176,90,4)==2&&HomeGridLayout.maxSpan(60,90,4)==1&&HomeGridLayout.maxSpan(5000,90,4)==4,"maximum length in cells");
        for(int len=1;len<600;len+=7){int lo=HomeGridLayout.span(len,90,6),hi=HomeGridLayout.maxSpan(len,90,6);check(hi>=lo-1&&hi>=1&&hi<=6,"max span near min span at "+len);}
        check(HomeGridLayout.widgetSpan(3,40,90,4)==3&&HomeGridLayout.widgetSpan(9,40,90,4)==4&&HomeGridLayout.widgetSpan(0,180,90,4)==2,"target cells win over min size");
        check(HomeGridLayout.resizeSpan(2,0,100,1,4)==2&&HomeGridLayout.resizeSpan(2,149,100,1,4)==3&&HomeGridLayout.resizeSpan(2,151,100,1,4)==4,"snaps to the nearest cell");
        check(HomeGridLayout.resizeSpan(2,-500,100,1,4)==1&&HomeGridLayout.resizeSpan(2,900,100,1,4)==4,"within min and max");
        check(HomeGridLayout.resizeSpan(3,-80,100,2,4)==2&&HomeGridLayout.resizeSpan(1,0,100,2,4)==2&&HomeGridLayout.resizeSpan(2,50,0,1,4)==2,"provider minimum and no cell size");
        check(HomeGridLayout.estimateCellDp(393,32,4)==90.25f&&HomeGridLayout.estimateCellDp(873,300,6)==95.5f&&HomeGridLayout.estimateCellDp(100,300,6)==40f,"estimate before layout");
    }
}
