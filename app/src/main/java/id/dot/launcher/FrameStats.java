package id.dot.launcher;
import java.util.Arrays;
import java.util.Locale;

/** Local bounded sample of window FrameMetrics; no network, no per-frame allocations. */
final class FrameStats {
    private final long[] values=new long[4096];
    private int count,missed,over8,over16,over33,overflow;
    private final long[] layout=new long[4096],draw=new long[4096],gpu=new long[4096];
    private int layoutN,drawN,gpuN,deadlineN,deadlineMiss,firstDraw;
    /**
     * The gaps between consecutive frames' vsyncs under MAX_VSYNC_GAP, for Refresh terukur, and the deadlines of the frames
     * counted in deadlineN, for the frame budget.
     */
    private final long[] deadlines=new long[4096],vsyncGaps=new long[4096];
    private int fastGaps,gapN;private long lastVsync=-1;
    private boolean finished;
    /** One display frame in nanoseconds, for the plausible budget; the VSYNC_TIMESTAMP of the last few frames, for repeats. */
    private final long interval;private final long[] recent=new long[4];private int recentAt,repeats,replaced;private long minBudget=-1;
    /** A vsync gap of 10 ms or less belongs to a refresh rate of 100 Hz or more. */
    static final long FAST_GAP=10_000_000L;
    /** A vsync gap of 50 ms or more is a pause between frames, not the refresh rate. */
    static final long MAX_VSYNC_GAP=50_000_000L;
    /** A DEADLINE longer than this many frame intervals is no frame budget; see budget(). */
    static final int MAX_BUDGET_FRAMES=4;
    /** Without a known display frame: 60 Hz. */
    FrameStats(){this(0);}
    FrameStats(long frameIntervalNanos){interval=frameIntervalNanos>0?frameIntervalNanos:16_666_667L;}
    /** The report's missed-deadline rule, also used per transition: not the first draw, has a deadline, took at least that long. */
    static boolean missedDeadline(long total,long deadline,boolean first){return !first&&deadline>0&&total>=deadline;}
    /**
     * The frame budget for a DEADLINE (FRAME_DEADLINE - INTENDED_VSYNC): itself up to MAX_BUDGET_FRAMES frame intervals,
     * else the smallest such deadline so far, else two intervals; -1 without one. HWUI's JankTracker moves FRAME_DEADLINE
     * a frame later per buffer-stuffed frame, which on HyperOS 3 piles up to seconds, while the unmoved one is the smallest.
     */
    synchronized long budget(long deadline){
        if(deadline<=0)return -1;
        if(deadline<=MAX_BUDGET_FRAMES*interval){if(!finished&&(minBudget<0||deadline<minBudget))minBudget=deadline;return deadline;}
        return minBudget>0?minBudget:2*interval;
    }
    /** True when vsync is the VSYNC_TIMESTAMP of one of the last few frames; otherwise it joins them. */
    private boolean repeat(long vsync){
        for(long v:recent)if(v==vsync)return true;
        recent[recentAt]=vsync;recentAt=(recentAt+1)%recent.length;return false;
    }
    /** Ends the sample. Frames added later, from any thread, are ignored, so summary() no longer changes. */
    synchronized void finish(){finished=true;}
    synchronized void add(long nanos,int dropped){
        if(finished)return;
        missed+=Math.max(0,dropped);
        if(nanos<0)return;
        if(count>=values.length){overflow++;return;}
        values[count++]=nanos;
        if(nanos>8_333_333L)over8++;
        if(nanos>16_666_667L)over16++;
        if(nanos>33_333_333L)over33++;
    }
    synchronized void addDetailed(long total,int dropped,long deadline,boolean first,long layoutNs,long drawNs,long gpuNs){
        addDetailed(total,dropped,deadline,first,layoutNs,drawNs,gpuNs,-1);
    }
    /** vsync is the frame's VSYNC_TIMESTAMP, or -1 when unknown. */
    synchronized void addDetailed(long total,int dropped,long deadline,boolean first,long layoutNs,long drawNs,long gpuNs,long vsync){
        // A window shows one frame per vsync, and HyperOS 3 reports most of them twice with the same VSYNC_TIMESTAMP.
        if(vsync>0&&repeat(vsync)){if(!finished){missed+=Math.max(0,dropped);repeats++;}return;}
        int before=count;add(total,dropped);if(count==before)return;
        if(first)firstDraw++;
        else if(deadline>0){
            long b=budget(deadline);if(b!=deadline)replaced++;
            if(deadlineN<deadlines.length)deadlines[deadlineN]=b;
            deadlineN++;if(missedDeadline(total,b,false))deadlineMiss++;
        }
        if(layoutNs>=0&&layoutN<layout.length)layout[layoutN++]=layoutNs;
        if(drawNs>=0&&drawN<draw.length)draw[drawN++]=drawNs;
        if(gpuNs>=0&&gpuN<gpu.length)gpu[gpuN++]=gpuNs;
        if(vsync>0){
            long gap=vsync-lastVsync;
            if(lastVsync>0&&gap>0&&gap<MAX_VSYNC_GAP&&gapN<vsyncGaps.length){vsyncGaps[gapN++]=gap;if(gap<=FAST_GAP)fastGaps++;}
            lastVsync=vsync;
        }
    }
    private static String percentile(long[] values,int n){
        if(n==0)return "n/a";long[] sorted=Arrays.copyOf(values,n);Arrays.sort(sorted);
        return String.format(Locale.US,"%.2f ms",sorted[Math.max(0,(int)Math.ceil(n*.95)-1)]/1e6);
    }
    synchronized String summary(){
        if(count==0)return "Sampel frame kosong. Coba scroll selama pengukuran.";
        long[] sorted=Arrays.copyOf(values,count);Arrays.sort(sorted);
        double p50=sorted[Math.max(0,(int)Math.ceil(count*.50)-1)]/1e6;
        double p95=sorted[Math.max(0,(int)Math.ceil(count*.95)-1)]/1e6;
        String base=String.format(Locale.US,"Frame: %d · callback terlewat: %d · sampel berlebih: %d%s\nP50: %.2f ms · P95: %.2f ms\n>8.33 ms: %d · >16.67 ms: %d · >33.33 ms: %d",count,missed,overflow,repeats>0?" · vsync ganda dilewati: "+repeats:"",p50,p95,over8,over16,over33);
        if(deadlineN+layoutN+drawN+gpuN+firstDraw==0)return base;
        return base+String.format(Locale.US,"\nDeadline terlewat: %d/%d (first draw %d dikecualikan)\nP95 layout: %s · draw: %s · GPU: %s",deadlineMiss,deadlineN,firstDraw,percentile(layout,layoutN),percentile(draw,drawN),percentile(gpu,gpuN));
    }
    private static long median(long[] values,int n){long[] sorted=Arrays.copyOf(values,n);Arrays.sort(sorted);return sorted[Math.max(0,(int)Math.ceil(n*.50)-1)];}
    /** Whole hertz for a frame interval in nanoseconds. */
    static long hz(long intervalNanos){return intervalNanos>0?Math.round(1e9/intervalNanos):0;}
    /** Milliseconds with one decimal and a decimal point (Locale.US), like the rest of the report: 8.3. */
    static String ms(long nanos){return String.format(Locale.US,"%.1f",nanos/1e6);}
    /**
     * Refresh terukur: from the median gap between consecutive frames' VSYNC_TIMESTAMP values under 50 ms, the frame
     * interval Dot got, with the share of gaps of 10 ms or less (Frame ≥100 Hz). With deadlines (FrameMetrics.DEADLINE,
     * Android 12+) the median of their budgets (budget()) follows in milliseconds, with the count of deadlines it replaced
     * when there were any. DEADLINE is the work duration SurfaceFlinger gives the app, often longer than a refresh period
     * (about 20 ms on many Qualcomm builds), so it is no refresh rate.
     */
    synchronized String refreshSummary(){
        StringBuilder s=new StringBuilder("Refresh terukur: ");
        if(gapN>0){
            long gap=median(vsyncGaps,gapN);
            s.append(hz(gap)).append(" Hz (jarak vsync median ").append(ms(gap)).append(" ms)\nFrame ≥100 Hz: ")
                    .append(Math.round(100.0*fastGaps/gapN)).append("% (").append(fastGaps).append('/').append(gapN).append(')');
        }else s.append("belum ada data. Scroll atau pindah layar selama pengukuran.");
        int samples=Math.min(deadlineN,deadlines.length);
        if(samples>0)s.append("\nAnggaran frame (deadline) median: ").append(ms(median(deadlines,samples))).append(" ms");
        if(samples>0&&replaced>0)s.append(" · deadline tidak wajar diganti: ").append(replaced);
        return s.toString();
    }
}
