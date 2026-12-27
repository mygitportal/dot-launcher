package id.dot.launcher;
final class DockLayout {
    static final int MAX=9, DEFAULT=5, MIN=4;
    static int maxSlots(int widthDp,int smallestDp,boolean landscape){
        if(landscape&&smallestDp<600)return 6;
        return widthDp>=840?9:widthDp>=600?7:6;
    }
    static int visibleSlots(int requested,int widthDp,int heightDp,int smallestDp,boolean vertical,boolean labels){
        return visibleSlots(requested,widthDp,heightDp,smallestDp,vertical,labels,false);
    }
    static int visibleSlots(int requested,int widthDp,int heightDp,int smallestDp,boolean vertical,boolean labels,boolean drawerButton){
        int max=maxSlots(widthDp,smallestDp,vertical);
        int extent=vertical?Math.max(192,heightDp-80):Math.max(192,dockWidth(widthDp)-16);
        int capacity=extent/48-(drawerButton?1:0);
        return Math.max(MIN,Math.min(Math.min(Math.max(MIN,requested),max),capacity));
    }
    static int occupiedCells(int appSlots,boolean drawerButton){return appSlots+(drawerButton?1:0);}
    static int buttonInsertion(int appSlots){return (appSlots+1)/2;}
    static int dockWidth(int widthDp){return Math.max(0,Math.min(widthDp-32,widthDp>=840?640:widthDp>=600?560:Integer.MAX_VALUE));}
    static int iconSize(int extent,int slots){return Math.max(36,Math.min(52,extent/Math.max(1,slots)-4));}
    static int dockHeight(boolean labels){return labels?96:80;}
    /**
     * How far the middle of Home's portrait Dock sits above the bottom of Home's area (the navigation bar's top), in dp, as
     * HomeScreen lays it out from the bottom: the screen's 8 dp padding, the search bar (56 dp) when it is on, the 8 dp
     * gap, then half the Dock. The content above the Dock is weighted, so the swipe hint over the Dock does not move it.
     */
    static float centreAboveBottom(boolean search,boolean labels){return 8+(search?56:0)+8+dockHeight(labels)/2f;}
    static int opaqueBlend(int fg,int bg,int percent){
        int inv=100-percent;return 0xFF000000|((((fg>>16)&255)*percent+((bg>>16)&255)*inv)/100<<16)|((((fg>>8)&255)*percent+((bg>>8)&255)*inv)/100<<8)|(((fg&255)*percent+(bg&255)*inv)/100);
    }
}
