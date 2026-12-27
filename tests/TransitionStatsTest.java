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
        overlap();
        delays();
        sameRuleAsFrameStats();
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

    /** [start, start + duration + one frame interval], both ends included. */
    private static void window(){
        TransitionStats t=new TransitionStats(FRAME);
        long start=T0,duration=380*MS,end=start+duration+FRAME;
        t.begin(TransitionStats.DRAWER_OPEN,start,duration);
        t.frame(start-1,30*MS,true);                       // the frame that started the animation: before begin
        t.frame(start,4*MS,false);                         // first counted frame, delay 0
        int inside=1;
        for(long v=start+FRAME;v<end;v+=FRAME){t.frame(v,6*MS,false);inside++;}
        t.frame(end,7*MS,true);inside++;                   // last frame: one interval after the end of the animation
        t.frame(end+1,40*MS,true);                         // after the window
        t.frame(-5,50*MS,true);                            // no vsync
        String l=line(t.summary(),"Buka drawer");
        check(l!=null&&number(l,": ")==1&&number(l,"· ")==inside,"frames inside the window: "+l);
        check(l.contains("deadline terlewat 1 ")&&l.contains("terburuk 7.0 ms")&&l.contains("jeda frame pertama 0.0 ms (median)"),"missed, worst and delay: "+l);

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

    /** A frame counts for every transition whose window holds it, also two of one kind. */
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
        TransitionStats none=new TransitionStats(FRAME);none.begin(TransitionStats.PAGE,T0,400*MS);none.frame(T0-1,5*MS,false);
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
