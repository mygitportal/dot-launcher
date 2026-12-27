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
   refresh();
 }

 /** Refresh terukur: the median deadline on Android 12+, the median vsync gap under 50 ms before, and the cross-checks. */
 private static void refresh(){
   final long MS=1_000_000L,F120=8_333_333L,F60=16_666_667L,T0=7_000_000_000L;
   check(new FrameStats().refreshSummary().startsWith("Refresh terukur: belum ada data"),"no frames, no rate");

   // Android 12+ at 120 Hz with a few 60 Hz frames and a pause: deadlines give the rate, vsync gaps cross-check it.
   FrameStats f=new FrameStats();long v=T0;
   f.addDetailed(30*MS,0,F60,true,MS,MS,MS,v);                                   // first draw: no deadline sample
   for(int i=0;i<9;i++){v+=F120;f.addDetailed(5*MS,0,F120,false,MS,MS,MS,v);}
   v+=400*MS;f.addDetailed(5*MS,0,F60,false,MS,MS,MS,v);                         // after a pause: no gap sample
   for(int i=0;i<2;i++){v+=F60;f.addDetailed(5*MS,0,F60,false,MS,MS,MS,v);}
   String r=f.refreshSummary();String[] lines=r.split("\n");
   check(lines.length==3,"three refresh lines: "+r);
   check(lines[0].equals("Refresh terukur: 120 Hz (deadline median 8,3 ms)"),"rate from the median deadline: "+lines[0]);
   check(lines[1].equals("Frame dengan deadline ≥100 Hz: 75% (9/12)"),"share of 100 Hz deadlines, first draw excluded: "+lines[1]);
   check(lines[2].equals("Jarak vsync median: 8,3 ms (120 Hz)"),"vsync cross-check skips the pause: "+lines[2]);
   check(number(f.summary(),"Deadline terlewat: 0/")==12,"same frames as Deadline terlewat");

   // Mostly 60 Hz deadlines: the median follows the majority.
   FrameStats slow=new FrameStats();
   for(int i=0;i<5;i++)slow.addDetailed(5*MS,0,F60,false,MS,MS,MS,-1);
   for(int i=0;i<4;i++)slow.addDetailed(5*MS,0,F120,false,MS,MS,MS,-1);
   check(slow.refreshSummary().equals("Refresh terukur: 60 Hz (deadline median 16,7 ms)\nFrame dengan deadline ≥100 Hz: 44% (4/9)"),"60 Hz majority, no vsync line without vsyncs: "+slow.refreshSummary());

   // Android 11 and older: no deadline, so the vsync gaps decide; gaps of 50 ms or more are pauses.
   FrameStats old=new FrameStats();v=T0;
   old.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);
   for(int i=0;i<6;i++){v+=F60;old.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);}
   v+=50*MS;old.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);
   v+=2*F60;old.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);
   check(old.refreshSummary().equals("Refresh terukur: 60 Hz (jarak vsync median 16,7 ms)"),"rate from vsync gaps: "+old.refreshSummary());
   FrameStats same=new FrameStats();same.addDetailed(5*MS,0,-1,false,MS,MS,MS,T0);same.addDetailed(5*MS,0,-1,false,MS,MS,MS,T0);same.addDetailed(5*MS,0,-1,false,MS,MS,MS,T0-F60);
   check(same.refreshSummary().startsWith("Refresh terukur: belum ada data"),"repeated or earlier vsyncs give no gap");
   FrameStats legacy=new FrameStats();legacy.addDetailed(5*MS,0,-1,false,MS,MS,MS);legacy.addDetailed(5*MS,0,-1,false,MS,MS,MS);
   check(legacy.refreshSummary().startsWith("Refresh terukur: belum ada data"),"the seven-argument call has no vsync");

   // 90 Hz and 144 Hz panels round to whole hertz.
   FrameStats ninety=new FrameStats();ninety.addDetailed(5*MS,0,11_111_111L,false,MS,MS,MS,-1);
   check(ninety.refreshSummary().startsWith("Refresh terukur: 90 Hz (deadline median 11,1 ms)\nFrame dengan deadline ≥100 Hz: 0% (0/1)"),"90 Hz: "+ninety.refreshSummary());
   FrameStats fast=new FrameStats();fast.addDetailed(5*MS,0,6_944_444L,false,MS,MS,MS,-1);fast.addDetailed(5*MS,0,10_000_000L,false,MS,MS,MS,-1);
   check(fast.refreshSummary().startsWith("Refresh terukur: 144 Hz (deadline median 6,9 ms)\nFrame dengan deadline ≥100 Hz: 100% (2/2)"),"144 Hz, and exactly 10 ms counts as 100 Hz: "+fast.refreshSummary());
   check(FrameStats.hz(F120)==120&&FrameStats.hz(F60)==60&&FrameStats.hz(0)==0&&FrameStats.hz(-5)==0,"hz");

   // Bounded like the other samples, and fixed once finished.
   FrameStats many=new FrameStats();v=T0;
   for(int i=0;i<5000;i++){v+=F120;many.addDetailed(5*MS,0,F120,false,MS,MS,MS,v);}
   check(many.refreshSummary().startsWith("Refresh terukur: 120 Hz (deadline median 8,3 ms)\nFrame dengan deadline ≥100 Hz: 100% (4096/4096)"),"bounded: "+many.refreshSummary());
   FrameStats ended=new FrameStats();ended.addDetailed(5*MS,0,F120,false,MS,MS,MS,T0);ended.addDetailed(5*MS,0,F120,false,MS,MS,MS,T0+F120);ended.finish();
   String fixed=ended.refreshSummary();ended.addDetailed(5*MS,0,F60,false,MS,MS,MS,T0+F120+F60);ended.addDetailed(5*MS,0,F60,false,MS,MS,MS,T0+F120+2*F60);
   check(fixed.equals(ended.refreshSummary())&&fixed.contains("(2/2)"),"refresh lines fixed after finish");
 }
}
