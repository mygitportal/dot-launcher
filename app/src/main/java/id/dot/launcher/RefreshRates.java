package id.dot.launcher;

/**
 * Which display mode the high refresh rate request names. Modes are given as parallel arrays of physical width, height
 * and refresh rate, so this stays pure and the JVM tests check it; MainActivity reads them from Display.Mode.
 */
final class RefreshRates {
    private RefreshRates(){}
    /** A display whose fastest mode is no faster than this has no high refresh rate, and Dot asks for nothing. */
    static final float MIN_HIGH_HZ=61f;
    /** How far a mode's rate may be from the asked rate and still be its mode. */
    private static final float SAME_HZ=.5f;

    /**
     * Index of the fastest mode with the physical size width x height; on a tie the mode at preferred (the current one), so
     * Dot never asks for a switch between equal modes. -1 when no mode has that size.
     */
    static int fastest(int[] widths,int[] heights,float[] rates,int width,int height,int preferred){
        int best=-1;
        for(int i=0;i<rates.length;i++){
            if(widths[i]!=width||heights[i]!=height)continue;
            if(best<0||rates[i]>rates[best]||rates[i]==rates[best]&&i==preferred)best=i;
        }
        return best;
    }
    /**
     * Index of the mode with the physical size width x height whose rate is within half a hertz of rate; on a tie the mode
     * at preferred, otherwise the closest. -1 when there is none, or rate is not above 0.
     */
    static int matching(int[] widths,int[] heights,float[] rates,int width,int height,float rate,int preferred){
        if(!(rate>0))return -1;
        int best=-1;float gap=0;
        for(int i=0;i<rates.length;i++){
            if(widths[i]!=width||heights[i]!=height)continue;
            float d=Math.abs(rates[i]-rate);
            if(d>SAME_HZ)continue;
            if(best<0||d<gap||d==gap&&i==preferred){best=i;gap=d;}
        }
        return best;
    }
}
