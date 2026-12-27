package id.dot.launcher;
import java.util.Arrays;
import java.util.Locale;

/** Local bounded sample of window FrameMetrics; no network, no per-frame allocations. */
final class FrameStats {
    private final long[] values=new long[4096];
    private int count,missed,over8,over16,over33,overflow;
    private final long[] layout=new long[4096],draw=new long[4096],gpu=new long[4096];
    private int layoutN,drawN,gpuN,deadlineN,deadlineMiss,firstDraw;
    private boolean finished;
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
        int before=count;add(total,dropped);if(count==before)return;
        if(first)firstDraw++;
        else if(deadline>0){deadlineN++;if(total>=deadline)deadlineMiss++;}
        if(layoutNs>=0&&layoutN<layout.length)layout[layoutN++]=layoutNs;
        if(drawNs>=0&&drawN<draw.length)draw[drawN++]=drawNs;
        if(gpuNs>=0&&gpuN<gpu.length)gpu[gpuN++]=gpuNs;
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
        String base=String.format(Locale.US,"Frame: %d · callback terlewat: %d · sampel berlebih: %d\nP50: %.2f ms · P95: %.2f ms\n>8.33 ms: %d · >16.67 ms: %d · >33.33 ms: %d",count,missed,overflow,p50,p95,over8,over16,over33);
        if(deadlineN+layoutN+drawN+gpuN+firstDraw==0)return base;
        return base+String.format(Locale.US,"\nDeadline terlewat: %d/%d (first draw %d dikecualikan)\nP95 layout: %s · draw: %s · GPU: %s",deadlineMiss,deadlineN,firstDraw,percentile(layout,layoutN),percentile(draw,drawN),percentile(gpu,gpuN));
    }
}
