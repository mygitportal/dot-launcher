package id.dot.launcher;

/** Pure layout and bounded retry rules; safe defaults preserve existing preferences. */
final class LauncherOptions {
    static final int SMALL=0, NORMAL=1, LARGE=2;
    static int sizeMode(int mode){return mode>=SMALL&&mode<=LARGE?mode:NORMAL;}
    static int iconDp(int mode,int columns,int screenWidthDp){
        int base=columns==5?43:52;
        int preferred=base+(sizeMode(mode)-NORMAL)*7;
        int available=Math.max(24,columnContentDp(columns,screenWidthDp));
        return Math.max(24,Math.min(preferred,available));
    }
    /** Usable width of one drawer column, matching the grid's padding, rail and spacing. */
    static int columnContentDp(int columns,int screenWidthDp){return (screenWidthDp-36-5-Math.max(0,columns-1)*4)/Math.max(1,columns)-4;}
    static int tileDp(int iconDp, boolean labels,float fontScale){
        return Math.max(48,labels?Math.max(84,iconDp+32)+Math.round(14*Math.max(0,fontScale-1)):iconDp+16);
    }
    // A failed provider scan keeps the old catalog; retry only three times per burst.
    static long retryDelay(int consecutiveFailures){
        return consecutiveFailures>=1&&consecutiveFailures<=3?2000L<<(consecutiveFailures-1):0;
    }
}
