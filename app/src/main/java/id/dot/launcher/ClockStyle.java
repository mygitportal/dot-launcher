package id.dot.launcher;

/** Home clock styles. The numbers are stored in preferences, so only append new ones. */
final class ClockStyle {
    static final int CLASSIC=0,BOLD=1,STACKED=2,CENTER=3,DOTS=4,ANALOG=5,COMPACT=6,ORBIT=7,MOON=8;
    static final String[] NAMES={"Klasik","Tebal","Bertumpuk","Tengah tipis","Dot matrix","Analog","Ringkas","Orbit","Fase bulan"};
    /** Without a saved choice, keep what the user already saw: dots on Dot Mono, classic elsewhere. */
    static int resolve(int saved,boolean monoTheme,boolean spaceTheme){return saved<0||saved>=NAMES.length?spaceTheme?ORBIT:resolve(saved,monoTheme):saved;}
    static int resolve(int saved,boolean monoTheme){return saved>=0&&saved<NAMES.length?saved:monoTheme?DOTS:CLASSIC;}
}
