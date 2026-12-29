package id.dot.launcher;

/**
 * Gaya gerak (pref motion_style): how springs and fixed-length animations feel. Standar is the identity, so it moves
 * exactly as before the setting existed; Lembut is slower and softer, Cepat quicker and firmer. Stored in preferences,
 * so only append. Pure, so the JVM tests check it.
 */
final class MotionStyle {
    static final int SOFT=0,STANDARD=1,FAST=2;
    /** Indonesian, shown through Lang.t. */
    static final String[] NAMES={Lang.key("Lembut"),Lang.key("Standar"),Lang.key("Cepat")};
    private MotionStyle(){}
    /** A missing or unknown value is Standar. */
    static int sanitize(int saved){return saved>=SOFT&&saved<=FAST?saved:STANDARD;}
    static float stiffness(float stiffness,int style){return style==SOFT?stiffness*.75f:style==FAST?stiffness*1.4f:stiffness;}
    /**
     * Lembut takes .05 off, never below .6; Cepat adds .04, never above .97. A damping already past that bound stays as it
     * is, so a style never moves damping the other way.
     */
    static float damping(float damping,int style){
        if(style==SOFT)return Math.max(damping-.05f,Math.min(damping,.6f));
        if(style==FAST)return Math.min(damping+.04f,Math.max(damping,.97f));
        return damping;
    }
    static long duration(long ms,int style){return style==SOFT?Math.round(ms*1.15):style==FAST?Math.round(ms*.85):ms;}
}
