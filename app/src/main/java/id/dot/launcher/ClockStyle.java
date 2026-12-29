package id.dot.launcher;

/** Home clock styles. The numbers are stored in preferences, so only append new ones. */
final class ClockStyle {
    static final int CLASSIC=0,BOLD=1,STACKED=2,CENTER=3,DOTS=4,ANALOG=5,COMPACT=6,ORBIT=7,MOON=8,GALAXY=9,SATURN=10,CONSTELLATION=11,ECLIPSE=12;
    /** Indonesian, shown through Lang.t; Dot matrix, Analog and Orbit read the same in English. */
    static final String[] NAMES={Lang.key("Klasik"),Lang.key("Tebal"),Lang.key("Bertumpuk"),Lang.key("Tengah tipis"),"Dot matrix","Analog",Lang.key("Ringkas"),"Orbit",Lang.key("Fase bulan"),Lang.key("Galaksi"),Lang.key("Saturnus"),Lang.key("Rasi bintang"),Lang.key("Gerhana")};
    /** Without a saved choice, keep what the user already saw: dots on Dot Mono, classic elsewhere. */
    static int resolve(int saved,boolean monoTheme,boolean spaceTheme){return saved<0||saved>=NAMES.length?spaceTheme?ORBIT:resolve(saved,monoTheme):saved;}
    static int resolve(int saved,boolean monoTheme){return saved>=0&&saved<NAMES.length?saved:monoTheme?DOTS:CLASSIC;}
}
