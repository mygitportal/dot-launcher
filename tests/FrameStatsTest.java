package id.dot.launcher;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
public final class FrameStatsTest {
 private static void check(boolean pass,String name){if(!pass)throw new AssertionError(name);System.out.println("PASS: "+name);}
 private static long number(String report,String label){
   Matcher m=Pattern.compile(Pattern.quote(label)+"(\\d+)").matcher(report);if(!m.find())throw new AssertionError("no "+label+" in "+report);return Long.parseLong(m.group(1));
 }
 private static void await(AtomicLong counter,long target,Thread writer){
   long deadline=System.nanoTime()+30_000_000_000L;
   while(counter.get()<target){if(!writer.isAlive()||System.nanoTime()>deadline)throw new AssertionError("writer thread stalled");Thread.yield();}
 }
 public static void main(String[] args)throws InterruptedException{
   FrameStats empty=new FrameStats();check(empty.summary().contains("Sampel frame kosong"),"empty report");
   FrameStats f=new FrameStats();
   f.add(5_000_000,0);f.add(10_000_000,2);f.add(20_000_000,0);f.add(40_000_000,0);
   String r=f.summary();check(r.contains("Frame: 4")&&r.contains("callback terlewat: 2"),"counts");
   check(r.contains("P50: 10.00 ms")&&r.contains("P95: 40.00 ms"),"percentiles");
   check(r.contains(">8.33 ms: 3")&&r.contains(">16.67 ms: 2")&&r.contains(">33.33 ms: 1"),"thresholds");
   FrameStats bounded=new FrameStats();for(int i=0;i<4100;i++)bounded.add(9_000_000,0);
   check(bounded.summary().contains("Frame: 4096")&&bounded.summary().contains("sampel berlebih: 4"),"bounded samples");
   FrameStats invalid=new FrameStats();invalid.add(-1,1);check(invalid.summary().contains("Sampel frame kosong"),"invalid duration ignored");

   // Diagnostics.stopFrameCapture relies on this: after finish() no frame, dropped count or detail changes the report.
   FrameStats ended=new FrameStats();ended.addDetailed(20_000_000,1,16_000_000,false,1_000_000,2_000_000,3_000_000);ended.finish();String fixed=ended.summary();
   ended.add(5_000_000,3);ended.addDetailed(40_000_000,2,16_000_000,false,1_000_000,2_000_000,3_000_000);ended.addDetailed(9_000_000,0,-1,true,1,1,1);ended.finish();
   check(fixed.contains("Frame: 1")&&fixed.contains("callback terlewat: 1")&&ended.summary().equals(fixed),"frames after finish are ignored");

   // The metrics thread can still deliver frames while and after the main thread finishes the sample.
   final FrameStats racing=new FrameStats();final AtomicLong attempts=new AtomicLong();final AtomicBoolean stop=new AtomicBoolean();
   Thread writer=new Thread(()->{while(!stop.get()){racing.addDetailed(20_000_000,1,10_000_000,false,1_000_000,2_000_000,3_000_000);attempts.incrementAndGet();}},"metrics");
   writer.setDaemon(true);writer.start();
   await(attempts,1000,writer);
   racing.finish();String report=racing.summary();long atFinish=attempts.get();
   await(attempts,atFinish+1000,writer);
   stop.set(true);writer.join();
   check(racing.summary().equals(report),"frames from another thread after finish are ignored");
   long frames=number(report,"Frame: "),overflow=number(report,"sampel berlebih: "),missed=number(report,"callback terlewat: ");
   check(frames+overflow>=1000&&frames+overflow<=atFinish+1&&missed==frames+overflow,"every frame before finish counted exactly once");
   check(number(report,">8.33 ms: ")==frames&&number(report,">16.67 ms: ")==frames&&number(report,">33.33 ms: ")==0,"thresholds match the frame count");
   check(number(report,"Deadline terlewat: ")==frames&&number(report,"Deadline terlewat: "+frames+"/")==frames,"deadline details match the frame count");
 }
}
