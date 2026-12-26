package id.dot.launcher;

/** Offline moon phase from the mean synodic month; can differ from an almanac by most of a day. */
final class MoonPhase {
    static final double SYNODIC=29.530588853;
    private static final long NEW_MOON=947182440000L; // 2000-01-06 18:14 UTC
    private static final String[] NAMES={"Bulan baru","Sabit awal","Paruh awal","Cembung awal","Purnama","Cembung akhir","Paruh akhir","Sabit akhir"};
    private MoonPhase(){}
    /** Position in the cycle, 0 = new moon, 0.5 = full moon. */
    static double fraction(long epochMillis){double f=((epochMillis-NEW_MOON)/86400000.0/SYNODIC)%1.0;return f<0?f+1:f;}
    static double illumination(double fraction){return (1-Math.cos(2*Math.PI*fraction))/2;}
    static String name(double fraction){return NAMES[(int)Math.floor(fraction*8+.5)%8];}
}
