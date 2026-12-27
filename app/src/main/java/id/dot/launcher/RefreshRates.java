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
    /**
     * The profiler's display line, "Mode layar: 120 Hz saat mulai, 60 Hz saat selesai · tersedia 60/120 Hz": the mode's
     * rate when the capture started and ended, and every supported rate once, in whole hertz and ascending.
     */
    static String modeLine(float startHz,float endHz,float[] supported){
        int[] whole=new int[supported.length];int n=0;
        for(float rate:supported){
            int hz=Math.round(rate);boolean seen=hz<=0;
            for(int i=0;i<n&&!seen;i++)seen=whole[i]==hz;
            if(!seen)whole[n++]=hz;
        }
        java.util.Arrays.sort(whole,0,n);
        StringBuilder list=new StringBuilder();
        for(int i=0;i<n;i++)list.append(i>0?"/":"").append(whole[i]);
        return "Mode layar: "+hz(startHz)+" saat mulai, "+hz(endHz)+" saat selesai · tersedia "+(n==0?"-":list+" Hz");
    }
    private static String hz(float rate){return rate>0?Math.round(rate)+" Hz":"-";}
}
