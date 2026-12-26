package id.dot.launcher;

final class DrawerTabs {
    static final int ALL=0,FAVORITES=1,RECENT=2,CATEGORIES=3,COUNT=4,DEFAULT_MASK=15;
    private final int[] positions=new int[COUNT];
    static int sanitize(int mask){return (mask&DEFAULT_MASK)|1;}
    static boolean enabled(int mask,int index){return index>=0&&index<COUNT&&(sanitize(mask)&(1<<index))!=0;}
    static int fallback(int mask,int index){return enabled(mask,index)?index:ALL;}
    static int[] visible(int mask){
        int[] result=new int[Integer.bitCount(sanitize(mask))];int at=0;
        for(int i=0;i<COUNT;i++)if(enabled(mask,i))result[at++]=i;return result;
    }
    static int toggle(int mask,int index,boolean enabled){
        if(index<=ALL||index>=COUNT)return sanitize(mask);
        return sanitize(enabled?mask|(1<<index):mask&~(1<<index));
    }
    static int next(int current,int direction,int mask){
        current=fallback(mask,current);if(direction==0)return current;
        int step=direction<0?1:-1;
        for(int i=current+step;i>=0&&i<COUNT;i+=step)if(enabled(mask,i))return i;
        return current;
    }
    // Legacy three-tab helper used by older unit cases.
    static int next(int current,int direction){return next(current,direction,7);}
    static int clamp(int index){return Math.max(0,Math.min(COUNT-1,index));}
    void save(int index,int position){positions[clamp(index)]=Math.max(0,position);}
    int restore(int index,int size){return Math.min(positions[clamp(index)],Math.max(0,size-1));}
    void clear(){java.util.Arrays.fill(positions,0);}
}
