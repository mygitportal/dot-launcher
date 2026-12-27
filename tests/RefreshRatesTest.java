package id.dot.launcher;

/** The display mode the high refresh rate request names. */
public final class RefreshRatesTest {
    private static int n;
    private static void check(boolean pass,String name){if(!pass)throw new AssertionError(name);n++;}
    public static void main(String[] args){
        // POCO F7 style panel: one 1.5K resolution at 60 and 120 Hz.
        int[] w={1220,1220},h={2712,2712};float[] hz={60f,120f};
        check(RefreshRates.fastest(w,h,hz,1220,2712,0)==1,"60 Hz now: the 120 Hz mode");
        check(RefreshRates.fastest(w,h,hz,1220,2712,1)==1,"120 Hz now: stays on it");
        check(RefreshRates.fastest(w,h,hz,1220,2712,-1)==1,"current mode not listed: still the fastest of that size");
        check(RefreshRates.matching(w,h,hz,1220,2712,120f,0)==1&&RefreshRates.matching(w,h,hz,1220,2712,60f,1)==0,"the mode of a rate");
        check(hz[RefreshRates.fastest(w,h,hz,1220,2712,0)]>RefreshRates.MIN_HIGH_HZ,"120 Hz is a high rate");

        // Two resolutions: the faster mode of the other size is never chosen, so a touch never changes the resolution.
        int[] w2={1080,1080,1440,1440},h2={2400,2400,3200,3200};float[] hz2={60f,90f,60f,144f};
        check(RefreshRates.fastest(w2,h2,hz2,1080,2400,0)==1,"FHD+: 90 Hz, not the 144 Hz WQHD+ mode");
        check(RefreshRates.fastest(w2,h2,hz2,1440,3200,2)==3,"WQHD+: 144 Hz");
        check(RefreshRates.matching(w2,h2,hz2,1080,2400,144f,0)==-1,"144 Hz has no FHD+ mode: the rate goes alone");
        check(RefreshRates.matching(w2,h2,hz2,1440,3200,144f,2)==3,"144 Hz at WQHD+");
        check(RefreshRates.fastest(w2,h2,hz2,720,1600,0)==-1&&RefreshRates.matching(w2,h2,hz2,720,1600,60f,0)==-1,"unknown size: no mode");
        check(RefreshRates.fastest(w2,h2,hz2,2400,1080,0)==-1,"a rotated size is another size");

        // Equal modes (for example two 120 Hz modes in different groups): the current one wins, else the first.
        int[] w3={1220,1220,1220},h3={2712,2712,2712};float[] hz3={60f,120f,120f};
        check(RefreshRates.fastest(w3,h3,hz3,1220,2712,2)==2,"tie: the current 120 Hz mode");
        check(RefreshRates.fastest(w3,h3,hz3,1220,2712,1)==1,"tie: the current 120 Hz mode (first)");
        check(RefreshRates.fastest(w3,h3,hz3,1220,2712,0)==1,"tie away from the current mode: the first");
        check(RefreshRates.matching(w3,h3,hz3,1220,2712,120f,2)==2&&RefreshRates.matching(w3,h3,hz3,1220,2712,120f,0)==1,"matching tie");

        // Rates that are not whole numbers: within half a hertz, the closest.
        float[] odd={59.94f,119.88f,120f};
        check(RefreshRates.matching(w3,h3,odd,1220,2712,120f,1)==2,"closest rate wins over the current mode");
        check(RefreshRates.matching(w3,h3,odd,1220,2712,119.9f,2)==1,"119.9 -> 119.88");
        check(RefreshRates.matching(w3,h3,odd,1220,2712,60f,1)==0,"60 -> 59.94");
        check(RefreshRates.matching(w3,h3,odd,1220,2712,90f,1)==-1,"no 90 Hz mode");
        check(RefreshRates.matching(w3,h3,odd,1220,2712,0f,1)==-1&&RefreshRates.matching(w3,h3,odd,1220,2712,-1f,1)==-1&&RefreshRates.matching(w3,h3,odd,1220,2712,Float.NaN,1)==-1,"no rate, no mode");

        // A 60 Hz-only panel gets no request; an empty list has no mode.
        int[] w4={1080},h4={2400};float[] hz4={60f};
        int only=RefreshRates.fastest(w4,h4,hz4,1080,2400,0);
        check(only==0&&!(hz4[only]>RefreshRates.MIN_HIGH_HZ),"60 Hz only: nothing to ask for");
        check(RefreshRates.fastest(new int[0],new int[0],new float[0],1080,2400,-1)==-1,"no modes");

        // The profiler's display line.
        check(RefreshRates.modeLine(120f,120f,new float[]{60f,120f}).equals("Mode layar: 120 Hz saat mulai, 120 Hz saat selesai · tersedia 60/120 Hz"),"F7 line");
        check(RefreshRates.modeLine(120.00001f,59.94f,new float[]{120f,59.94f,60f,90f,120.00001f,144f}).equals("Mode layar: 120 Hz saat mulai, 60 Hz saat selesai · tersedia 60/90/120/144 Hz"),"whole hertz, once, ascending: "+RefreshRates.modeLine(120.00001f,59.94f,new float[]{120f,59.94f,60f,90f,120.00001f,144f}));
        check(RefreshRates.modeLine(0f,60f,new float[0]).equals("Mode layar: - saat mulai, 60 Hz saat selesai · tersedia -"),"unknown values");
        check(RefreshRates.modeLine(60f,60f,new float[]{0f,-1f,60f}).endsWith("tersedia 60 Hz"),"no rate of 0 or below");
        System.out.println("RefreshRates: "+n+" checks passed");
    }
}
