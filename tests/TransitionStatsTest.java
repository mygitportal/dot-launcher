package id.dot.launcher;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Per-transition frame statistics: windows, counts, worst frame, first-frame delay, bounds, threads and allocation. */
public final class TransitionStatsTest {
    private static int n;
    private static void check(boolean pass,String name){if(!pass)throw new AssertionError(name);n++;}
    private static final long MS=1_000_000L,FRAME=8_333_333L,T0=5_000_000_000L;
    /** The report line of a kind, or null. */
    private static String line(String summary,String name){
        for(String l:summary.split("\n"))if(l.startsWith(name+": "))return l;
        return null;
    }
    private static long number(String line,String label){
        Matcher m=Pattern.compile(Pattern.quote(label)+"(\\d+)").matcher(line);if(!m.find())throw new AssertionError("no "+label+" in "+line);return Long.parseLong(m.group(1));
    }
    public static void main(String[] args)throws Exception{
        names();
        empty();
        window();
        inFlight();
        windows();
        scale();
        overlap();
        delays();
        sameRuleAsFrameStats();
        repeats();
        tap();
        bounded();
        finished();
        threads();
        allocation();
        System.out.println("TransitionStats: "+n+" checks passed");
    }

    private static void names(){
        String[] expected={"Buka drawer","Kembali ke Home","Swipe batal","Ganti tab","Ganti halaman Home","Panel","Folder","Gestur kembali"};
        check(TransitionStats.KINDS==expected.length,"eight kinds");
        int[] kinds={TransitionStats.DRAWER_OPEN,TransitionStats.HOME_RETURN,TransitionStats.SETTLE,TransitionStats.TAB,TransitionStats.PAGE,TransitionStats.SHEET,TransitionStats.FOLDER,TransitionStats.BACK};
        for(int i=0;i<kinds.length;i++)check(kinds[i]==i&&TransitionStats.name(kinds[i]).equals(expected[i]),"name of kind "+i);
        check(TransitionStats.name(-1).isEmpty()&&TransitionStats.name(TransitionStats.KINDS).isEmpty(),"no name for unknown kinds");
        // Every kind is reported under its name, in kind order, BACK included for the predictive back branch.
        TransitionStats all=new TransitionStats(FRAME);
        for(int k=TransitionStats.KINDS-1;k>=0;k--)all.begin(k,T0+k*MS,100*MS);
        String s=all.summary();String[] lines=s.split("\n");
        check(lines.length==1+TransitionStats.KINDS&&lines[0].equals("Frame per transisi:"),"heading and one line per kind");
        for(int k=0;k<TransitionStats.KINDS;k++)check(lines[1+k].startsWith(expected[k]+": 1 transisi · 0 frame · deadline terlewat 0 · terburuk - · jeda frame pertama -"),"line for "+expected[k]+": "+lines[1+k]);
    }

    private static void empty(){
        TransitionStats t=new TransitionStats(FRAME);
        check(t.summary().equals("Frame per transisi: belum ada transisi")&&t.transitions()==0,"empty report");
        t.frame(T0,5*MS,true);
        check(t.summary().equals("Frame per transisi: belum ada transisi"),"frames without transitions report nothing");
        t.begin(-1,T0,100*MS);t.begin(TransitionStats.KINDS,T0,100*MS);t.begin(99,T0,100*MS);
        check(t.transitions()==0&&t.summary().equals("Frame per transisi: belum ada transisi"),"unknown kinds ignored");
    }

    /** [start, start + duration + one frame interval] against [vsync, vsync + total], both ends included. */
    private static void window(){
        TransitionStats t=new TransitionStats(FRAME);
        long start=T0,duration=380*MS,end=start+duration+FRAME;
        t.begin(TransitionStats.DRAWER_OPEN,start,duration);
        t.frame(start-20*MS,19*MS,true);                   // done before begin
        t.frame(start-10*MS,10*MS,false);                  // done exactly at begin: overlaps, counted
        t.frame(start-1,30*MS,true);                       // under way at begin, the animation's first step: counted
        t.frame(start,4*MS,false);
        int inside=3;
        for(long v=start+FRAME;v<end;v+=FRAME){t.frame(v,6*MS,false);inside++;}
        t.frame(end,7*MS,true);inside++;                   // last frame: one interval after the end of the animation
        t.frame(end+1,40*MS,true);                         // after the window
        t.frame(-5,50*MS,true);                            // no vsync
        String l=line(t.summary(),"Buka drawer");
        check(l!=null&&number(l,": ")==1&&number(l,"· ")==inside,"frames overlapping the window: "+l);
        check(l.contains("deadline terlewat 2 ")&&l.contains("terburuk 30.0 ms")&&l.contains("jeda frame pertama 0.0 ms (median)"),"missed, worst and delay: "+l);

        // A negative duration is an empty animation: only the frame interval remains.
        TransitionStats zero=new TransitionStats(FRAME);zero.begin(TransitionStats.TAB,T0,-100*MS);
        zero.frame(T0+FRAME,5*MS,false);zero.frame(T0+FRAME+1,5*MS,false);
        check(line(zero.summary(),"Ganti tab").contains("1 transisi · 1 frame"),"negative duration");
        // Without a frame interval the window ends with the animation.
        TransitionStats exact=new TransitionStats(0);exact.begin(TransitionStats.TAB,T0,100*MS);
        exact.frame(T0+100*MS,5*MS,false);exact.frame(T0+100*MS+1,5*MS,false);
        check(line(exact.summary(),"Ganti tab").contains("1 frame"),"zero interval");
        TransitionStats negative=new TransitionStats(-FRAME);negative.begin(TransitionStats.TAB,T0,100*MS);
        negative.frame(T0+100*MS+1,5*MS,false);
        check(line(negative.summary(),"Ganti tab").contains("0 frame"),"negative interval counts as none");
        // An absurd duration is cut to MAX_DURATION instead of overflowing.
        TransitionStats huge=new TransitionStats(FRAME);huge.begin(TransitionStats.SHEET,T0,Long.MAX_VALUE);
        huge.frame(T0+TransitionStats.MAX_DURATION,5*MS,false);huge.frame(T0+TransitionStats.MAX_DURATION+FRAME+1,5*MS,false);
        check(line(huge.summary(),"Panel").contains("1 frame"),"duration bounded");
    }

    /**
     * The review's replay: a vsync passes while the release still switches screens, so the frame that runs the first
     * step and lays out the Drawer (31 ms) has its vsync 0.4 ms before begin(). It is the row's worst frame and its miss,
     * as in the whole-capture Deadline terlewat, and the first frame's delay is 0.
     */
    private static void inFlight(){
        TransitionStats t=new TransitionStats(FRAME);FrameStats all=new FrameStats();
        long start=T0,v=start-400_000L;
        t.begin(TransitionStats.DRAWER_OPEN,start,371*MS);
        t.frame(v,31*MS,FrameStats.missedDeadline(31*MS,FRAME,false));all.addDetailed(31*MS,0,FRAME,false,MS,MS,MS,v);
        for(int i=0;i<44;i++){v+=FRAME;t.frame(v,4*MS,false);all.addDetailed(4*MS,0,FRAME,false,MS,MS,MS,v);}
        String l=line(t.summary(),"Buka drawer");
        check(l.equals("Buka drawer: 1 transisi · 45 frame · deadline terlewat 1 · terburuk 31.0 ms · jeda frame pertama 0.0 ms (median)"),"in-flight first frame: "+l);
        check(number(all.summary(),"Deadline terlewat: ")==1,"the whole capture counts the same miss");
    }

    /** A frame counts only for transitions of its own window: the main window's icon spring never lands in Panel. */
    private static void windows(){
        final int MAIN=0x1234,SHEET=0x5678;
        TransitionStats t=new TransitionStats(FRAME);
        t.begin(MAIN,TransitionStats.SETTLE,T0,423*MS);                 // clearHeld's spring in the main window
        t.begin(SHEET,TransitionStats.SHEET,T0+2*MS,320*MS);            // the app sheet's entrance
        int mainFrames=0,sheetFrames=0;
        for(long v=T0;v<=T0+423*MS+FRAME;v+=FRAME){t.frame(MAIN,v,9*MS,false);mainFrames++;}
        for(long v=T0+5*MS;v<=T0+2*MS+320*MS+FRAME;v+=FRAME){t.frame(SHEET,v,3*MS,false);sheetFrames++;}
        t.frame(MAIN,T0+100*MS,40*MS,true);mainFrames++;                // a main-window jank during the sheet's entrance
        String s=t.summary(),panel=line(s,"Panel"),settle=line(s,"Swipe batal");
        check(panel.equals("Panel: 1 transisi · "+sheetFrames+" frame · deadline terlewat 0 · terburuk 3.0 ms · jeda frame pertama 3.0 ms (median)"),"sheet row: sheet frames only: "+panel);
        check(settle.equals("Swipe batal: 1 transisi · "+mainFrames+" frame · deadline terlewat 1 · terburuk 40.0 ms · jeda frame pertama 0.0 ms (median)"),"main row: main frames only: "+settle);
        // The windowless calls are window 0, another window again.
        TransitionStats only=new TransitionStats(FRAME);only.begin(TransitionStats.TAB,T0,100*MS);only.frame(T0+FRAME,5*MS,false);only.frame(MAIN,T0+FRAME,5*MS,false);
        check(line(only.summary(),"Ganti tab").contains("1 transisi · 1 frame"),"window 0 by default");
    }

    /** Durations as ValueAnimator plays them: times the animator duration scale. */
    private static void scale(){
        check(TransitionStats.durationNanos(371,1f)==371*MS&&TransitionStats.durationNanos(371,.5f)==185_500_000L&&TransitionStats.durationNanos(371,1.5f)==556_500_000L,"0.5x and 1.5x");
        check(TransitionStats.durationNanos(371,0f)==0&&TransitionStats.durationNanos(371,Float.NaN)==371*MS&&TransitionStats.durationNanos(-5,1f)==0,"off, unknown, negative");
        // At 0.5x a 371 ms drawer open ends its window at 185.5 ms plus one frame; the scroll frames after it are not its own.
        TransitionStats t=new TransitionStats(FRAME);t.begin(TransitionStats.DRAWER_OPEN,T0,TransitionStats.durationNanos(371,.5f));
        t.frame(T0+185*MS,1*MS,false);t.frame(T0+185_500_000L+FRAME+1,1*MS,false);t.frame(T0+300*MS,1*MS,false);
        check(line(t.summary(),"Buka drawer").contains("1 transisi · 1 frame"),"scaled window");
    }

    /** A frame counts for every transition whose window it overlaps, also two of one kind. */
    private static void overlap(){
        TransitionStats t=new TransitionStats(FRAME);
        t.begin(TransitionStats.DRAWER_OPEN,T0,100*MS);           // [T0, T0+108.3]
        t.begin(TransitionStats.TAB,T0+50*MS,100*MS);             // [T0+50, T0+158.3]
        t.begin(TransitionStats.TAB,T0+60*MS,10*MS);              // [T0+60, T0+78.3]
        t.frame(T0+20*MS,3*MS,false);                             // drawer only
        t.frame(T0+65*MS,12*MS,true);                             // drawer and both tabs
        t.frame(T0+120*MS,9*MS,false);                            // first tab only
        String s=t.summary(),drawer=line(s,"Buka drawer"),tab=line(s,"Ganti tab");
        check(drawer.contains("1 transisi · 2 frame · deadline terlewat 1 · terburuk 12.0 ms"),"drawer: "+drawer);
        check(tab.contains("2 transisi · 3 frame · deadline terlewat 2 · terburuk 12.0 ms"),"tabs count the shared frame twice: "+tab);
        // Tab delays: 15 ms and 5 ms; the median of two is the lower, as FrameStats' P50.
        check(tab.contains("jeda frame pertama 5.0 ms (median)"),"tab delay: "+tab);
        check(line(s,"Panel")==null&&line(s,"Kembali ke Home")==null,"kinds that did not occur are not listed");
        check(s.indexOf("Buka drawer")<s.indexOf("Ganti tab"),"kind order");
    }

    private static void delays(){
        TransitionStats t=new TransitionStats(FRAME);
        long[] delay={9*MS,2*MS,4*MS};
        for(int i=0;i<delay.length;i++){long start=T0+i*1000*MS;t.begin(TransitionStats.SHEET,start,320*MS);t.frame(start+delay[i]+FRAME,8*MS,false);t.frame(start+delay[i],5*MS,false);}
        // A sheet that drew nothing in its window: counted as a transition, not in the median.
        t.begin(TransitionStats.SHEET,T0+9000*MS,320*MS);
        String l=line(t.summary(),"Panel");
        check(l.contains("4 transisi · 6 frame")&&l.contains("terburuk 8.0 ms"),"sheets: "+l);
        check(l.contains("jeda frame pertama 4.0 ms (median)"),"median of 2, 4 and 9 ms, earliest frame even when it came later: "+l);
        TransitionStats even=new TransitionStats(FRAME);
        for(int i=0;i<4;i++){long start=T0+i*1000*MS;even.begin(TransitionStats.FOLDER,start,300*MS);even.frame(start+(i+1)*2*MS,5*MS,false);}
        check(line(even.summary(),"Folder").contains("jeda frame pertama 4.0 ms (median)"),"median of 2, 4, 6 and 8 ms is the lower middle");
        TransitionStats none=new TransitionStats(FRAME);none.begin(TransitionStats.PAGE,T0,400*MS);none.frame(T0-6*MS,5*MS,false);
        check(line(none.summary(),"Ganti halaman Home").endsWith("0 frame · deadline terlewat 0 · terburuk - · jeda frame pertama -"),"no frame: no worst, no delay");
        check(FrameStats.ms(8_333_333L).equals("8.3")&&FrameStats.ms(16_666_667L).equals("16.7")&&FrameStats.ms(0).equals("0.0")&&FrameStats.ms(123_456_789L).equals("123.5"),"decimal point, as the rest of the report");
    }

    /** Missed deadlines per transition follow the rule of Deadline terlewat in FrameStats. */
    private static void sameRuleAsFrameStats(){
        check(FrameStats.missedDeadline(10*MS,10*MS,false)&&FrameStats.missedDeadline(11*MS,10*MS,false),"at or over the deadline misses");
        check(!FrameStats.missedDeadline(9*MS,10*MS,false),"under the deadline");
        check(!FrameStats.missedDeadline(40*MS,10*MS,true),"the first draw never misses");
        check(!FrameStats.missedDeadline(40*MS,-1,false)&&!FrameStats.missedDeadline(40*MS,0,false),"no deadline (Android 11 and older) never misses");
        FrameStats frames=new FrameStats();TransitionStats t=new TransitionStats(FRAME);
        t.begin(TransitionStats.HOME_RETURN,T0,1000*MS);
        long[][] sample={{5*MS,8*MS,0},{9*MS,8*MS,0},{8*MS,8*MS,0},{30*MS,8*MS,1},{12*MS,-1,0},{20*MS,16*MS,0},{7*MS,16*MS,0}};
        for(int i=0;i<sample.length;i++){
            long total=sample[i][0],deadline=sample[i][1];boolean first=sample[i][2]==1;long vsync=T0+i*FRAME;
            frames.addDetailed(total,0,deadline,first,MS,MS,MS,vsync);
            t.frame(vsync,total,FrameStats.missedDeadline(total,deadline,first));
        }
        String report=frames.summary(),l=line(t.summary(),"Kembali ke Home");
        long missed=number(report,"Deadline terlewat: ");
        check(missed==3&&l.contains("7 frame · deadline terlewat "+missed+" ")&&l.contains("terburuk 30.0 ms"),"same count as FrameStats: "+report+" / "+l);
    }

    /**
     * The F7's drawer opens: 3 transitions, 274 frames, as every frame came twice with one VSYNC_TIMESTAMP. A window counts
     * a vsync once; the same vsync in another window is another frame. Missed deadlines use DEADLINE as given.
     */
    private static void repeats(){
        final int MAIN=0x1234,SHEET=0x5678;final long D0=13_670_000L;
        TransitionStats t=new TransitionStats(FRAME);FrameStats all=new FrameStats(FRAME);int vsyncs=0;
        for(int n=0;n<3;n++){
            long start=T0+n*2000*MS;t.begin(MAIN,TransitionStats.DRAWER_OPEN,start,371*MS);
            for(long v=start,k=0;v<=start+371*MS+FRAME;v+=FRAME,k++){
                long total=k==5?17_500_000L:4*MS,deadline=k==0?D0:D0+(k+2)*FRAME;   // DEADLINE grows a frame per frame
                for(int copy=0;copy<2;copy++){all.addDetailed(total,0,deadline,false,MS,MS,MS,v);t.frame(MAIN,v,total,FrameStats.missedDeadline(total,deadline,false));}
                vsyncs++;
            }
        }
        String l=line(t.summary(),"Buka drawer");
        check(vsyncs==138&&l.startsWith("Buka drawer: 3 transisi · 138 frame · deadline terlewat 0 · terburuk 17.5 ms"),"one frame per vsync, misses by the moved DEADLINE: "+l);
        check(number(all.summary(),"Deadline terlewat: ")==0&&all.summary().startsWith("Frame: 138 "),"the whole capture agrees: "+all.summary());
        // Another window's frame at the same vsync is its own; copies interleaved across windows count once each.
        TransitionStats two=new TransitionStats(FRAME);
        two.begin(MAIN,TransitionStats.SETTLE,T0,100*MS);two.begin(SHEET,TransitionStats.SHEET,T0,100*MS);
        for(int copy=0;copy<2;copy++)for(int k=0;k<3;k++){two.frame(MAIN,T0+k*FRAME,3*MS,false);two.frame(SHEET,T0+k*FRAME,6*MS,false);}
        String s=two.summary();
        check(line(s,"Swipe batal").contains("1 transisi · 3 frame · deadline terlewat 0 · terburuk 3.0 ms")&&line(s,"Panel").contains("1 transisi · 3 frame · deadline terlewat 0 · terburuk 6.0 ms"),"per window: "+s);
        // The copy is ignored even when it reports more: the first report of a vsync is the frame.
        TransitionStats copy=new TransitionStats(FRAME);copy.begin(TransitionStats.TAB,T0,100*MS);copy.frame(T0+FRAME,5*MS,false);copy.frame(T0+FRAME,30*MS,true);copy.frame(T0,9*MS,false);
        check(line(copy.summary(),"Ganti tab").startsWith("Ganti tab: 1 transisi · 2 frame · deadline terlewat 0 · terburuk 9.0 ms"),"copy ignored, an older new vsync counted: "+line(copy.summary(),"Ganti tab"));
    }

    /** A tab chip tap: a TAP_MS window, begun in the chip's click before the list switches; the wiring is in the source. */
    private static void tap()throws Exception{
        check(TransitionStats.TAP_MS*MS>=2*16_666_667L&&TransitionStats.TAP_MS<=150,"a short window that still covers two 60 Hz frames");
        TransitionStats t=new TransitionStats(FRAME);t.begin(TransitionStats.TAB,T0,TransitionStats.durationNanos(TransitionStats.TAP_MS,1f));
        int inside=0;for(long v=T0+FRAME;v<=T0+TransitionStats.TAP_MS*MS+FRAME;v+=FRAME){t.frame(v,6*MS,false);inside++;}
        t.frame(T0+TransitionStats.TAP_MS*MS+FRAME+1,6*MS,false);
        check(line(t.summary(),"Ganti tab").startsWith("Ganti tab: 1 transisi · "+inside+" frame"),"the re-layout frames after a tap: "+line(t.summary(),"Ganti tab"));
        String j="app/src/main/java/id/dot/launcher/";
        String drawer=LangTest.plain(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(j+"DrawerScreen.java")),java.nio.charset.StandardCharsets.UTF_8));
        String diagnostics=LangTest.plain(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(j+"Diagnostics.java")),java.nio.charset.StandardCharsets.UTF_8));
        check(drawer.contains("segment(chips,names[f],()->{if(f!=activity.drawerFilter)activity.diagnostics.transition(TransitionStats.TAB,TransitionStats.TAP_MS);setFilter(f);})"),"a chip tap that changes the tab begins a Ganti tab transition before setFilter");
        check(diagnostics.contains("captureStats=new FrameStats(frame);transitionStats=new TransitionStats(frame);"),"both samples get the display frame");
        check(diagnostics.contains("FrameStats.missedDeadline(total,deadline,first)")&&!diagnostics.contains("current.budget("),"transition frames miss by DEADLINE as given, as gfxinfo counts");
    }

    private static void bounded(){
        TransitionStats t=new TransitionStats(FRAME);
        for(int i=0;i<TransitionStats.MAX+5;i++)t.begin(TransitionStats.TAB,T0+i*10*MS,5*MS);
        t.frame(T0+(TransitionStats.MAX+2)*10*MS,5*MS,false);       // only an uncounted transition's window
        t.frame(T0,5*MS,false);
        String s=t.summary(),l=line(s,"Ganti tab");
        check(t.transitions()==TransitionStats.MAX+5,"every begin counted");
        check(l.contains(TransitionStats.MAX+" transisi · 1 frame"),"kept transitions: "+l);
        check(s.endsWith("Transisi lebih dari "+TransitionStats.MAX+", tidak dihitung: 5"),"overflow line: "+s.substring(s.lastIndexOf('\n')+1));
    }

    private static void finished(){
        TransitionStats t=new TransitionStats(FRAME);
        t.begin(TransitionStats.SETTLE,T0,165*MS);t.frame(T0+FRAME,6*MS,false);t.finish();
        String fixed=t.summary();
        t.begin(TransitionStats.SETTLE,T0+FRAME,165*MS);t.begin(TransitionStats.TAB,T0,100*MS);
        t.frame(T0+2*FRAME,30*MS,true);t.frame(T0+FRAME/2,1*MS,false);t.finish();
        check(fixed.equals(t.summary())&&line(fixed,"Swipe batal").contains("1 transisi · 1 frame · deadline terlewat 0 · terburuk 6.0 ms · jeda frame pertama 8.3 ms"),"nothing changes after finish: "+fixed);
        check(t.transitions()==1,"no begin after finish");
    }

    /** begin() on the main thread and frame() on the metrics thread, then finish() while frames still come. */
    private static void threads()throws InterruptedException{
        final TransitionStats t=new TransitionStats(FRAME);
        final AtomicLong delivered=new AtomicLong();final AtomicBoolean stop=new AtomicBoolean();
        // Every frame lands in every window: all transitions span the whole run.
        Thread metrics=new Thread(()->{long v=T0+1;while(!stop.get()){t.frame(v++,9*MS,true);delivered.incrementAndGet();}},"metrics");
        metrics.setDaemon(true);metrics.start();
        for(int i=0;i<200;i++){t.begin(i%TransitionStats.KINDS,T0,1_000_000*MS);if(i%20==0)Thread.yield();}
        long deadline=System.nanoTime()+30_000*MS;
        while(delivered.get()<20_000){if(!metrics.isAlive()||System.nanoTime()>deadline)throw new AssertionError("metrics thread stalled");Thread.yield();}
        t.finish();String report=t.summary();long atFinish=delivered.get();
        while(delivered.get()<atFinish+10_000){if(!metrics.isAlive()||System.nanoTime()>deadline)throw new AssertionError("metrics thread stalled");Thread.yield();}
        stop.set(true);metrics.join();
        check(report.equals(t.summary()),"frames after finish change nothing");
        long total=0;
        for(int k=0;k<TransitionStats.KINDS;k++){
            String l=line(report,TransitionStats.name(k));
            long frames=number(l,"transisi · "),missed=number(l,"deadline terlewat ");
            check(number(l,": ")==25&&frames==missed&&frames<=25*(atFinish+1),"consistent counts for "+TransitionStats.name(k)+": "+l);
            total+=frames;
        }
        check(total>0,"frames were counted while transitions began");
    }

    /** frame() allocates nothing (HotSpot's per-thread allocation counter; skipped on other JVMs). */
    private static void allocation(){
        java.lang.management.ThreadMXBean bean=java.lang.management.ManagementFactory.getThreadMXBean();
        if(!(bean instanceof com.sun.management.ThreadMXBean)){System.out.println("allocation check skipped: no allocation counter");return;}
        com.sun.management.ThreadMXBean counter=(com.sun.management.ThreadMXBean)bean;
        if(!counter.isThreadAllocatedMemorySupported()){System.out.println("allocation check skipped: not supported");return;}
        counter.setThreadAllocatedMemoryEnabled(true);
        TransitionStats t=new TransitionStats(FRAME);
        for(int i=0;i<TransitionStats.MAX;i++)t.begin(i%TransitionStats.KINDS,T0+i*MS,500*MS);
        for(int i=0;i<20_000;i++)t.frame(T0+i*FRAME/100,5*MS,i%3==0);          // warm up
        long id=Thread.currentThread().getId(),before=counter.getThreadAllocatedBytes(id);
        for(int i=0;i<200_000;i++)t.frame(T0+i*FRAME/1000,5*MS,i%3==0);
        long allocated=counter.getThreadAllocatedBytes(id)-before;
        check(allocated<64*1024,"frame() allocates nothing: "+allocated+" bytes for 200000 frames");
    }
}
