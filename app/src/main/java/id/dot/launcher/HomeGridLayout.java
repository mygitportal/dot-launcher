package id.dot.launcher;

/**
 * Pure geometry for the free-placement Home: cell bounds, icon fit, widget spans, drop footprints, paging and edge hover.
 * Lengths are pixels unless the name ends in Dp. No Android dependencies.
 */
final class HomeGridLayout {
    private HomeGridLayout(){}
    /** Hovering this long near a side edge while dragging flips the page. */
    static final int EDGE_DWELL_MS=600;
    /** Width of the zone along each side edge that flips pages while dragging. */
    static final float EDGE_DP=28;
    /** A fling at least this fast, in dp per second, changes the page after a short drag. */
    static final float FLING_DP=500;
    /** Providers round their sizes; a length this far past a cell boundary does not take another cell. */
    static final float SLACK_DP=4;
    /** Share of the page width a slow drag must cover to change the page. */
    static final float COMMIT=.35f;

    /** Start of a cell when length is split into count cells; cells differ by at most one pixel and the last ends at length. */
    static int start(int index,int length,int count){
        if(count<=0||length<=0)return 0;
        return (int)((long)Math.max(0,Math.min(count,index))*length/count);
    }
    /** Length of span cells from index. */
    static int extent(int index,int span,int length,int count){return start(index+span,length,count)-start(index,length,count);}
    /** Cell under position p, or -1 outside the axis. */
    static int cellAt(float p,int length,int count){
        if(length<=0||count<=0||!(p>=0)||p>=length)return -1;
        int c=Math.min(count-1,(int)(p*count/length));
        while(c>0&&p<start(c,length,count))c--;
        while(c<count-1&&p>=start(c+1,length,count))c++;
        return c;
    }
    /** First cell of a span whose centre is at centre, kept inside the axis. */
    static int footprint(float centre,int length,int count,int span){
        if(length<=0||count<=0)return 0;
        int s=Math.max(1,Math.min(count,span));
        int first=Math.round(centre*count/length-s/2f);
        return Math.max(0,Math.min(count-s,first));
    }
    /** -1 within zone of the left edge or past it, 1 within zone of the right edge or past it, otherwise 0. */
    static int edge(float x,int width,float zone){
        if(width<=0||zone<=0||zone*2>=width)return 0;
        return x<zone?-1:x>width-zone?1:0;
    }
    /** Remembers which edge a drag hovers and since when, so a flip happens only after EDGE_DWELL_MS there. */
    static final class EdgeDwell {
        private int side;private long since;
        /** Records the edge at time now; true when it changed, which starts a new dwell. */
        boolean hover(int edge,long now){if(edge==side)return false;side=edge;since=now;return true;}
        /** The side to flip toward once the hover has lasted EDGE_DWELL_MS, otherwise 0. */
        int due(long now){return side!=0&&now-since>=EDGE_DWELL_MS?side:0;}
        /** After a flip the next one needs another full dwell. */
        void restart(long now){since=now;}
        int side(){return side;}
        void clear(){side=0;}
    }
    /** Page to settle on after a horizontal drag of dx with velocity vx, both positive to the right, on pages width wide. */
    static int settlePage(int current,int pages,float dx,float vx,int width,float density){
        int last=Math.max(0,pages-1),page=Math.max(0,Math.min(last,current));
        if(pages<=1||width<=0||density<=0)return page;
        boolean far=Math.abs(dx)>width*COMMIT,fling=Math.abs(vx)/density>=FLING_DP&&Math.abs(dx)/density>=16&&vx*dx>0;
        if(!far&&!fling)return page;
        return Math.max(0,Math.min(last,page+(dx<0?1:-1)));
    }
    /** Translation of the pages while dragging dx: follows the finger, with growing resistance past the first and last page. */
    static float dragOffset(float dx,int current,int pages,int width){
        if(width<=0)return 0;
        boolean beyond=dx>0&&current<=0||dx<0&&current>=pages-1;
        if(!beyond)return Math.max(-width,Math.min(width,dx));
        float limit=width*.18f,d=Math.abs(dx);
        return Math.signum(dx)*limit*d/(d+limit);
    }
    /** Largest icon, at most preferredDp and at least 24 dp, that fits a cell with the Home tile's padding and optional label. */
    static int iconDp(float cellWidthDp,float cellHeightDp,boolean label,float fontScale,int preferredDp){
        float below=label?32+14*Math.max(0f,fontScale-1f):11;
        int fit=(int)Math.floor(Math.min(cellWidthDp-8,cellHeightDp-below));
        return Math.max(24,Math.min(preferredDp,fit));
    }
    /** Cells needed for a length: the fewest whose length holds it, within 1..max. */
    static int span(float lengthDp,float cellDp,int max){
        int hi=Math.max(1,max);
        if(!(cellDp>0)||!(lengthDp>SLACK_DP))return 1;
        double n=Math.ceil((lengthDp-SLACK_DP)/cellDp);
        return n>=hi?hi:Math.max(1,(int)n);
    }
    /** Most cells that stay within a maximum length, within 1..max; no maximum (0 or less) allows max. */
    static int maxSpan(float lengthDp,float cellDp,int max){
        int hi=Math.max(1,max);
        if(!(lengthDp>0)||!(cellDp>0))return hi;
        double n=Math.floor((lengthDp+SLACK_DP)/cellDp);
        return n>=hi?hi:Math.max(1,(int)n);
    }
    /** Widget span on one axis: the provider's target cells (Android 12 and later) when set, else from its minimum size. */
    static int widgetSpan(int targetCells,int minDp,float cellDp,int max){
        return targetCells>0?Math.max(1,Math.min(Math.max(1,max),targetCells)):span(minDp,cellDp,max);
    }
    /** Span while a resize handle is dragged by delta from a start span, snapped to the nearest cell, within min..max. */
    static int resizeSpan(int start,float delta,float cell,int min,int max){
        int lo=Math.max(1,min),hi=Math.max(lo,max);
        int n=cell>0?Math.round(start+delta/cell):start;
        return Math.max(lo,Math.min(hi,n));
    }
    /** Rough cell length before Home has been laid out: the screen minus its fixed parts, split evenly, at least 40 dp. */
    static float estimateCellDp(int screenDp,int chromeDp,int count){return Math.max(40f,(screenDp-chromeDp)/(float)Math.max(1,count));}
    /**
     * Whether the activity layout makes room for the keyboard. With the grid Home only the Drawer and the Settings hub
     * have a text field in the window (searchShowing); Home and the Settings pages only get the keyboard from dialogs,
     * which resize themselves, so the grid and its widgets keep their size. Klasik pads everywhere, as before.
     */
    static boolean padsForIme(boolean searchShowing,boolean gridActive){return searchShowing||!gridActive;}
}
