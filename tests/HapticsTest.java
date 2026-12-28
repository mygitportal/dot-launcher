package id.dot.launcher;

/** The touch feedback mapping per Android version, and the setting's backup type. */
public final class HapticsTest {
    private static int n;
    private static void check(boolean pass,String name){if(!pass)throw new AssertionError(name);n++;}
    private static void maps(int event,int sdk,int expected,String name){
        int got=Haptics.constant(event,sdk);check(got==expected,name+" on API "+sdk+": "+got+" != "+expected);
    }
    public static void main(String[] args){
        // HapticFeedbackConstants values as android.jar 35 defines them; the class copies them.
        check(Haptics.NONE==-1&&Haptics.FEEDBACK_LONG_PRESS==0&&Haptics.CLOCK_TICK==4&&Haptics.CONTEXT_CLICK==6,"old constants");
        check(Haptics.CONFIRM==16&&Haptics.REJECT==17,"API 30 constants");
        check(Haptics.FEEDBACK_TOGGLE_ON==21&&Haptics.FEEDBACK_TOGGLE_OFF==22&&Haptics.GESTURE_THRESHOLD_ACTIVATE==23
                &&Haptics.SEGMENT_TICK==26&&Haptics.SEGMENT_FREQUENT_TICK==27,"API 34 constants");

        // Android 14 and later (the POCO F7 runs 16): the dedicated constants.
        for(int sdk:new int[]{34,35,36}){
            maps(Haptics.HOVER,sdk,26,"HOVER -> SEGMENT_TICK");
            maps(Haptics.DROP_OK,sdk,16,"DROP_OK -> CONFIRM");
            maps(Haptics.DROP_REJECT,sdk,17,"DROP_REJECT -> REJECT");
            maps(Haptics.PAGE,sdk,23,"PAGE -> GESTURE_THRESHOLD_ACTIVATE");
            maps(Haptics.RESIZE,sdk,27,"RESIZE -> SEGMENT_FREQUENT_TICK");
            maps(Haptics.TOGGLE_ON,sdk,21,"TOGGLE_ON -> TOGGLE_ON");
            maps(Haptics.TOGGLE_OFF,sdk,22,"TOGGLE_OFF -> TOGGLE_OFF");
            maps(Haptics.LONG_PRESS,sdk,0,"LONG_PRESS -> LONG_PRESS");
        }
        // Android 11 to 13: CONFIRM and REJECT exist, the API 34 ones fall back to CLOCK_TICK.
        for(int sdk=30;sdk<=33;sdk++){
            maps(Haptics.HOVER,sdk,4,"HOVER -> CLOCK_TICK");
            maps(Haptics.DROP_OK,sdk,16,"DROP_OK -> CONFIRM");
            maps(Haptics.DROP_REJECT,sdk,17,"DROP_REJECT -> REJECT");
            maps(Haptics.PAGE,sdk,4,"PAGE -> CLOCK_TICK");
            maps(Haptics.RESIZE,sdk,4,"RESIZE -> CLOCK_TICK");
            maps(Haptics.TOGGLE_ON,sdk,4,"TOGGLE_ON -> CLOCK_TICK");
            maps(Haptics.TOGGLE_OFF,sdk,4,"TOGGLE_OFF -> CLOCK_TICK");
            maps(Haptics.LONG_PRESS,sdk,0,"LONG_PRESS -> LONG_PRESS");
        }
        // Android 8 to 10 (minSdk 26): an accepted drop clicks, a refused one is silent.
        for(int sdk=26;sdk<=29;sdk++){
            maps(Haptics.HOVER,sdk,4,"HOVER -> CLOCK_TICK");
            maps(Haptics.DROP_OK,sdk,6,"DROP_OK -> CONTEXT_CLICK");
            maps(Haptics.DROP_REJECT,sdk,-1,"DROP_REJECT -> none");
            maps(Haptics.PAGE,sdk,4,"PAGE -> CLOCK_TICK");
            maps(Haptics.RESIZE,sdk,4,"RESIZE -> CLOCK_TICK");
            maps(Haptics.TOGGLE_ON,sdk,4,"TOGGLE_ON -> CLOCK_TICK");
            maps(Haptics.TOGGLE_OFF,sdk,4,"TOGGLE_OFF -> CLOCK_TICK");
            maps(Haptics.LONG_PRESS,sdk,0,"LONG_PRESS -> LONG_PRESS");
        }
        // Every event has feedback on the F7; unknown events never vibrate.
        for(int e=0;e<Haptics.EVENTS;e++)check(Haptics.constant(e,36)>=0,"event "+e+" vibrates on Android 16");
        for(int e:new int[]{-1,Haptics.EVENTS,99,Integer.MIN_VALUE,Integer.MAX_VALUE})for(int sdk:new int[]{26,30,34,36})maps(e,sdk,-1,"unknown event "+e);
        // FLAG_IGNORE_GLOBAL_SETTING (2) is a flag, never a result: Android's touch-feedback setting always applies.
        for(int e=0;e<Haptics.EVENTS;e++)for(int sdk=26;sdk<=36;sdk++){int c=Haptics.constant(e,sdk);check(c==-1||c==0||c==4||c==6||c==16||c==17||c>=21&&c<=27,"known constant "+c);}

        // Ui.haptic's flags: past the view's own flag, which Dot's long presses turn off, never past Android's setting.
        check(Haptics.FLAG_IGNORE_VIEW_SETTING==1&&Haptics.FLAG_IGNORE_GLOBAL_SETTING==2,"flag values as android.jar 35 defines them");
        check(Haptics.FLAGS==Haptics.FLAG_IGNORE_VIEW_SETTING&&(Haptics.FLAGS&Haptics.FLAG_IGNORE_GLOBAL_SETTING)==0,"FLAG_IGNORE_VIEW_SETTING only");

        check(BackupRules.type("haptics")=='b',"Getaran sentuh is backed up as a boolean");
        System.out.println("Haptics: "+n+" checks passed");
    }
}
