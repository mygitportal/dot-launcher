package id.dot.launcher;

import java.util.Arrays;

/**
 * Frames per kind of animation during the 20 second frame capture. Transitions and frames carry the window they belong
 * to (an id Diagnostics takes from the Window), and a frame counts only for transitions of its own window: for every one
 * whose window [start, start + duration + one frame interval] overlaps the frame's span [VSYNC_TIMESTAMP, VSYNC_TIMESTAMP
 * + TOTAL_DURATION], so the frame already under way when a transition begins, often its heaviest, counts too. Per kind
 * the report gives the transitions, their frames, the frames that missed their deadline, the worst frame and the median
 * delay of the first frame. begin() runs on the main thread and frame() on the metrics thread: both are synchronized,
 * bounded and allocate nothing. Pure, so the JVM tests check it.
 */
final class TransitionStats {
    static final int DRAWER_OPEN=0,HOME_RETURN=1,SETTLE=2,TAB=3,PAGE=4,SHEET=5,FOLDER=6,BACK=7,KINDS=8;
    private static final String[] NAMES={Lang.key("Buka drawer"),Lang.key("Kembali ke Home"),Lang.key("Swipe batal"),Lang.key("Ganti tab"),Lang.key("Ganti halaman Home"),"Panel","Folder",Lang.key("Gestur kembali")};
    /** Transitions kept per capture; later ones are only counted. */
    static final int MAX=256;
    /** Longest animation a window covers; a longer duration is cut to it. */
    static final long MAX_DURATION=10_000_000_000L;
    /** A tab chip tap switches the list without an animation; this window covers the frames that lay out the new list. */
    static final long TAP_MS=100;
    private final long interval;
    private final int[] windows=new int[MAX],kinds=new int[MAX],frames=new int[MAX],missed=new int[MAX];
    private final long[] starts=new long[MAX],ends=new long[MAX],firsts=new long[MAX],worst=new long[MAX];
    private int count,overflow;
    private boolean finished;
    /** The window and VSYNC_TIMESTAMP of the last few frames, so a frame reported twice counts once. */
    private final int[] recentWindows=new int[8];private final long[] recentVsyncs=new long[8];private int recentAt;

    /** frameIntervalNanos is one frame of the display: a window ends that long after its animation, for the last frame. */
    TransitionStats(long frameIntervalNanos){interval=Math.max(0,Math.min(frameIntervalNanos,MAX_DURATION));}
    /** The Indonesian name of kind; the report shows it through Lang.t. */
    static String name(int kind){return kind>=0&&kind<KINDS?NAMES[kind]:"";}
    /** Ends the sample: later begin() and frame() calls, from any thread, change nothing. */
    synchronized void finish(){finished=true;}
    /**
     * An animation's duration in nanoseconds as ValueAnimator plays it: durationMs times the animator duration scale
     * (developer options; 0 with animations off). A scale that is not a number counts as 1.
     */
    static long durationNanos(long durationMs,float scale){
        double s=scale>=0?scale:scale<0?0:1;
        return Math.round(Math.max(0,durationMs)*1e6*s);
    }
    /** A transition of kind starts in the only window: begin(0, ...). */
    synchronized void begin(int kind,long startNanos,long durationNanos){begin(0,kind,startNanos,durationNanos);}
    /** A transition of kind starts in window at startNanos (System.nanoTime) and animates for durationNanos. */
    synchronized void begin(int window,int kind,long startNanos,long durationNanos){
        if(finished||kind<0||kind>=KINDS)return;
        if(count>=MAX){overflow++;return;}
        int i=count++;
        windows[i]=window;kinds[i]=kind;starts[i]=startNanos;ends[i]=startNanos+Math.max(0,Math.min(durationNanos,MAX_DURATION))+interval;
        firsts[i]=-1;worst[i]=0;frames[i]=0;missed[i]=0;
    }
    /** A frame of the only window: frame(0, ...). */
    synchronized void frame(long vsyncNanos,long totalNanos,boolean missedDeadline){frame(0,vsyncNanos,totalNanos,missedDeadline);}
    /**
     * One frame of window: its VSYNC_TIMESTAMP and TOTAL_DURATION, and whether it missed its deadline
     * (FrameStats.missedDeadline). A vsync one of the window's last few frames had is the same frame again: ignored.
     */
    synchronized void frame(int window,long vsyncNanos,long totalNanos,boolean missedDeadline){
        if(finished||vsyncNanos<0)return;
        if(vsyncNanos>0){
            for(int i=0;i<recentVsyncs.length;i++)if(recentVsyncs[i]==vsyncNanos&&recentWindows[i]==window)return;
            recentWindows[recentAt]=window;recentVsyncs[recentAt]=vsyncNanos;recentAt=(recentAt+1)%recentVsyncs.length;
        }
        long done=vsyncNanos+Math.max(0,totalNanos);
        for(int i=0;i<count;i++){
            if(windows[i]!=window||vsyncNanos>ends[i]||done<starts[i])continue;
            frames[i]++;
            if(missedDeadline)missed[i]++;
            if(totalNanos>worst[i])worst[i]=totalNanos;
            // Frames can be delivered slightly out of order: keep the earliest.
            if(firsts[i]<0||vsyncNanos<firsts[i])firsts[i]=vsyncNanos;
        }
    }
    /** Transitions that began, all kinds; for tests and the report. */
    synchronized int transitions(){return count+overflow;}
    /**
     * The report section: a heading and one line per kind that occurred, in the order of the kinds. The first-frame delay
     * is the median over the transitions that got a frame, taken like FrameStats' P50; a first frame already under way at
     * the start has none (0).
     */
    synchronized String summary(){
        if(count+overflow==0)return Lang.t("Frame per transisi: belum ada transisi");
        StringBuilder out=new StringBuilder(Lang.t("Frame per transisi:"));
        long[] delays=new long[count];
        for(int k=0;k<KINDS;k++){
            int n=0,frameSum=0,missSum=0,delayN=0;long worstAll=-1;
            for(int i=0;i<count;i++){
                if(kinds[i]!=k)continue;
                n++;frameSum+=frames[i];missSum+=missed[i];
                if(frames[i]>0){worstAll=Math.max(worstAll,worst[i]);delays[delayN++]=Math.max(0,firsts[i]-starts[i]);}
            }
            if(n==0)continue;
            out.append('\n').append(Lang.t(NAMES[k])).append(": ").append(Lang.n(n,"%d transisi")).append(" · ").append(Lang.n(frameSum,"%d frame")).append(" · ").append(Lang.t("deadline terlewat")).append(' ').append(missSum)
                    .append(" · ").append(Lang.t("terburuk")).append(' ').append(worstAll<0?"-":FrameStats.ms(worstAll)+" ms");
            String delay="-";
            if(delayN>0){Arrays.sort(delays,0,delayN);delay=FrameStats.ms(delays[Math.max(0,(int)Math.ceil(delayN*.5)-1)])+" ms";}
            out.append(" · ").append(Lang.t("jeda frame pertama")).append(' ').append(delay).append(delayN>0?" (median)":"");
        }
        if(overflow>0)out.append('\n').append(Lang.f("Transisi lebih dari %d, tidak dihitung: %d",MAX,overflow));
        return out.toString();
    }
}
