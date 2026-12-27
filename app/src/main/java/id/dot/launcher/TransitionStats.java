package id.dot.launcher;

import java.util.Arrays;

/**
 * Frames per kind of animation during the 20 second frame capture. A frame belongs to every transition whose window
 * [start, start + duration + one frame interval] holds its VSYNC_TIMESTAMP; per kind the report gives the transitions,
 * their frames, the frames that missed their deadline, the worst frame and the median delay of the first frame. begin()
 * runs on the main thread and frame() on the metrics thread: both are synchronized, bounded and allocate nothing.
 * Pure, so the JVM tests check it.
 */
final class TransitionStats {
    static final int DRAWER_OPEN=0,HOME_RETURN=1,SETTLE=2,TAB=3,PAGE=4,SHEET=5,FOLDER=6,BACK=7,KINDS=8;
    private static final String[] NAMES={"Buka drawer","Kembali ke Home","Swipe batal","Ganti tab","Ganti halaman Home","Panel","Folder","Gestur kembali"};
    /** Transitions kept per capture; later ones are only counted. */
    static final int MAX=256;
    /** Longest animation a window covers; a longer duration is cut to it. */
    static final long MAX_DURATION=10_000_000_000L;
    private final long interval;
    private final int[] kinds=new int[MAX],frames=new int[MAX],missed=new int[MAX];
    private final long[] starts=new long[MAX],ends=new long[MAX],firsts=new long[MAX],worst=new long[MAX];
    private int count,overflow;
    private boolean finished;

    /** frameIntervalNanos is one frame of the display: a window ends that long after its animation, for the last frame. */
    TransitionStats(long frameIntervalNanos){interval=Math.max(0,Math.min(frameIntervalNanos,MAX_DURATION));}
    /** The Indonesian name the report uses for kind. */
    static String name(int kind){return kind>=0&&kind<KINDS?NAMES[kind]:"";}
    /** Ends the sample: later begin() and frame() calls, from any thread, change nothing. */
    synchronized void finish(){finished=true;}
    /** A transition of kind starts at startNanos (System.nanoTime) and animates for durationNanos. */
    synchronized void begin(int kind,long startNanos,long durationNanos){
        if(finished||kind<0||kind>=KINDS)return;
        if(count>=MAX){overflow++;return;}
        int i=count++;
        kinds[i]=kind;starts[i]=startNanos;ends[i]=startNanos+Math.max(0,Math.min(durationNanos,MAX_DURATION))+interval;
        firsts[i]=-1;worst[i]=0;frames[i]=0;missed[i]=0;
    }
    /** One frame: its VSYNC_TIMESTAMP and TOTAL_DURATION, and whether it missed its deadline (FrameStats.missedDeadline). */
    synchronized void frame(long vsyncNanos,long totalNanos,boolean missedDeadline){
        if(finished||vsyncNanos<0)return;
        for(int i=0;i<count;i++){
            if(vsyncNanos<starts[i]||vsyncNanos>ends[i])continue;
            frames[i]++;
            if(missedDeadline)missed[i]++;
            if(totalNanos>worst[i])worst[i]=totalNanos;
            // Two windows (Dot and a sheet) can deliver slightly out of order: keep the earliest.
            if(firsts[i]<0||vsyncNanos<firsts[i])firsts[i]=vsyncNanos;
        }
    }
    /** Transitions that began, all kinds; for tests and the report. */
    synchronized int transitions(){return count+overflow;}
    /**
     * The report section: a heading and one line per kind that occurred, in the order of the kinds. The first-frame delay
     * is the median over the transitions that got a frame, taken like FrameStats' P50.
     */
    synchronized String summary(){
        if(count+overflow==0)return "Frame per transisi: belum ada transisi";
        StringBuilder out=new StringBuilder("Frame per transisi:");
        long[] delays=new long[count];
        for(int k=0;k<KINDS;k++){
            int n=0,frameSum=0,missSum=0,delayN=0;long worstAll=-1;
            for(int i=0;i<count;i++){
                if(kinds[i]!=k)continue;
                n++;frameSum+=frames[i];missSum+=missed[i];
                if(frames[i]>0){worstAll=Math.max(worstAll,worst[i]);delays[delayN++]=firsts[i]-starts[i];}
            }
            if(n==0)continue;
            out.append('\n').append(NAMES[k]).append(": ").append(n).append(" transisi · ").append(frameSum).append(" frame · deadline terlewat ").append(missSum)
                    .append(" · terburuk ").append(worstAll<0?"-":FrameStats.ms(worstAll)+" ms");
            String delay="-";
            if(delayN>0){Arrays.sort(delays,0,delayN);delay=FrameStats.ms(delays[Math.max(0,(int)Math.ceil(delayN*.5)-1)])+" ms";}
            out.append(" · jeda frame pertama ").append(delay).append(delayN>0?" (median)":"");
        }
        if(overflow>0)out.append("\nTransisi lebih dari ").append(MAX).append(", tidak dihitung: ").append(overflow);
        return out.toString();
    }
}
