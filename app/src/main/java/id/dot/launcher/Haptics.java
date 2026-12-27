package id.dot.launcher;

/**
 * Touch feedback events and the HapticFeedbackConstants value each one uses on an Android version. Pure, so the JVM
 * tests check the mapping; Ui.haptic performs it. Every Dot long press is LONG_PRESS here: Ui.longPress turns the
 * framework's own long-press feedback off, so Getaran sentuh covers long presses too.
 */
final class Haptics {
    private Haptics(){}
    /** A drag's target changes: another Dock slot, Home grid footprint or folder target. */
    static final int HOVER=0;
    /** A drop is accepted: moved, placed, a folder created or extended, the Dock changed. */
    static final int DROP_OK=1;
    /** A drop on a target is refused. */
    static final int DROP_REJECT=2;
    /** Home flips to another page while a drag waits at its edge. */
    static final int PAGE=3;
    /** A resize handle snaps to a new span. */
    static final int RESIZE=4;
    /** A settings switch turned on or off by the user. */
    static final int TOGGLE_ON=5,TOGGLE_OFF=6;
    /**
     * A long press Dot takes: Home and Klasik icons, folders, the Dock and its slots, Drawer items, folder popup cells,
     * empty Home, and blocks, whose hold Dot times itself (HomePages.Hold).
     */
    static final int LONG_PRESS=7;
    static final int EVENTS=8;
    /**
     * HapticFeedbackConstants flags, copied like the constants below. Ui.haptic passes FLAGS: the view's own setting is
     * skipped, since Getaran sentuh decides, while Android's touch-feedback setting still applies.
     */
    static final int FLAG_IGNORE_VIEW_SETTING=1,FLAG_IGNORE_GLOBAL_SETTING=2,FLAGS=FLAG_IGNORE_VIEW_SETTING;

    /**
     * HapticFeedbackConstants values (public API, checked against the API 35 SDK), copied so this class has no Android
     * import and stays in the JVM tests. NONE is NO_HAPTICS.
     */
    static final int NONE=-1,FEEDBACK_LONG_PRESS=0,CLOCK_TICK=4,CONTEXT_CLICK=6,CONFIRM=16,REJECT=17,
            FEEDBACK_TOGGLE_ON=21,FEEDBACK_TOGGLE_OFF=22,GESTURE_THRESHOLD_ACTIVATE=23,SEGMENT_TICK=26,SEGMENT_FREQUENT_TICK=27;
    /** Android versions that added the constants: CONFIRM and REJECT in 11 (30), the toggle, gesture and segment ones in 14 (34). */
    static final int API_CONFIRM=30,API_SEGMENT=34;

    /** The HapticFeedbackConstants value for event on Android API sdk, or -1 (NONE) for no feedback. */
    static int constant(int event,int sdk){
        boolean confirm=sdk>=API_CONFIRM,segment=sdk>=API_SEGMENT;
        switch(event){
            case HOVER:return segment?SEGMENT_TICK:CLOCK_TICK;
            case DROP_OK:return confirm?CONFIRM:CONTEXT_CLICK;
            case DROP_REJECT:return confirm?REJECT:NONE;
            case PAGE:return segment?GESTURE_THRESHOLD_ACTIVATE:CLOCK_TICK;
            case RESIZE:return segment?SEGMENT_FREQUENT_TICK:CLOCK_TICK;
            case TOGGLE_ON:return segment?FEEDBACK_TOGGLE_ON:CLOCK_TICK;
            case TOGGLE_OFF:return segment?FEEDBACK_TOGGLE_OFF:CLOCK_TICK;
            case LONG_PRESS:return FEEDBACK_LONG_PRESS;
            default:return NONE;
        }
    }
}
