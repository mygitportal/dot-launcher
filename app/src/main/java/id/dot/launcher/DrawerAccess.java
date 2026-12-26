package id.dot.launcher;

/** Configurable primary drawer entry paths; invalid persisted values safely fall back to both. */
final class DrawerAccess {
    static final int SWIPE=0, BUTTON=1, BOTH=2;
    private DrawerAccess(){}
    static int sanitize(int value){return value>=SWIPE&&value<=BOTH?value:BOTH;}
    static boolean swipe(int value){return sanitize(value)!=BUTTON;}
    static boolean button(int value){return sanitize(value)!=SWIPE;}
    static boolean searchVisible(boolean drawerSearch,boolean homeSearchSession){return drawerSearch||homeSearchSession;}
    static String visibleQuery(boolean drawerSearch,boolean homeSearchSession,String oldQuery){
        return !searchVisible(drawerSearch,homeSearchSession)||homeSearchSession||oldQuery==null?"":oldQuery;
    }
}
