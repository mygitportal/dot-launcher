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
   hyperos();
 }

 /**
  * HyperOS 3 on the F7 (2712 frames in 20 s, only 1342 with a new vsync; DEADLINE 13.67 ms, then 38, 46, ... 971 ms, median
  * 4151.5 ms): a vsync counts once, and a DEADLINE above four frame intervals gives way to the smallest plausible one.
  */
 private static void hyperos(){
   final long MS=1_000_000L,F120=8_333_333L,T0=9_000_000_000L,D0=13_670_000L;
   // Every frame twice in a row: one frame per vsync, the copy's dropped count still counts.
   FrameStats twice=new FrameStats(F120);long v=T0;
   for(int i=0;i<100;i++){twice.addDetailed(5*MS,0,D0,false,MS,MS,MS,v);twice.addDetailed(5*MS,1,D0,false,MS,MS,MS,v);v+=F120;}
   String s=twice.summary();
   check(s.startsWith("Frame: 100 · callback terlewat: 100 · sampel berlebih: 0 · vsync ganda dilewati: 100\n"),"a repeated vsync counts once: "+s);
   check(twice.refreshSummary().startsWith("Refresh terukur: 120 Hz (jarak vsync median 8.3 ms)\nFrame ≥100 Hz: 100% (99/99)"),"every counted frame has a vsync gap: "+twice.refreshSummary());
   check(number(s,"Deadline terlewat: 0/")==100,"a repeat adds no deadline");
   // Copies out of order (v1 v2 v1 v2) count once too; a new vsync older than the last one still counts.
   FrameStats mixed=new FrameStats(F120);v=T0;
   for(int i=0;i<50;i++){for(int k=0;k<2;k++){mixed.addDetailed(5*MS,0,D0,false,MS,MS,MS,v);mixed.addDetailed(5*MS,0,D0,false,MS,MS,MS,v+F120);}v+=2*F120;}
   check(mixed.summary().startsWith("Frame: 100 · callback terlewat: 0 · sampel berlebih: 0 · vsync ganda dilewati: 100\n"),"interleaved repeats: "+mixed.summary());
   FrameStats late=new FrameStats(F120);late.addDetailed(5*MS,0,D0,false,MS,MS,MS,T0+F120);late.addDetailed(5*MS,0,D0,false,MS,MS,MS,T0);
   check(late.summary().startsWith("Frame: 2 · callback terlewat: 0 · sampel berlebih: 0\n"),"no repeat, no repeat count: "+late.summary());

   // The drawer open as the phone reported it: one plausible 13.67 ms deadline, then 38.7 ms and a frame more per frame.
   FrameStats grown=new FrameStats(F120);v=T0;int slow=0;
   grown.addDetailed(5*MS,0,D0,false,MS,MS,MS,v);
   for(int k=3;k<=117;k++){v+=F120;boolean jank=k%10==0;if(jank)slow++;grown.addDetailed(jank?17_500_000L:5*MS,0,D0+k*F120,false,MS,MS,MS,v);}
   check(slow==11&&number(grown.summary(),"Deadline terlewat: ")==slow&&grown.summary().contains("Deadline terlewat: 11/116 "),"17.5 ms frames miss the 13.67 ms budget: "+grown.summary());
   check(grown.refreshSummary().endsWith("\nAnggaran frame (deadline) median: 13.7 ms · deadline tidak wajar diganti: 115"),"budget line: "+grown.refreshSummary());
   check(!twice.refreshSummary().contains("tidak wajar"),"plausible deadlines: the budget line as before");
   // No plausible deadline yet: two frame intervals.
   FrameStats early=new FrameStats(F120);early.addDetailed(17*MS,0,4151*MS,false,MS,MS,MS,T0);early.addDetailed(15*MS,0,4160*MS,false,MS,MS,MS,T0+F120);
   check(number(early.summary(),"Deadline terlewat: ")==1&&early.refreshSummary().endsWith("Anggaran frame (deadline) median: 16.7 ms · deadline tidak wajar diganti: 2"),"two intervals before a plausible deadline: "+early.refreshSummary());

   // budget(): the rule Diagnostics also gives each transition frame.
   FrameStats b=new FrameStats(F120);
   check(b.budget(-1)==-1&&b.budget(0)==-1,"no deadline, no budget");
   check(b.budget(4*F120+1)==2*F120,"above four intervals before any plausible one");
   check(b.budget(20_500_000L)==20_500_000L&&b.budget(28_800_000L)==28_800_000L&&b.budget(4*F120)==4*F120,"up to four intervals, a buffer-stuffed 28.8 ms too, is trusted");
   check(b.budget(4*F120+1)==20_500_000L&&b.budget(971*MS)==20_500_000L,"above it, the smallest plausible deadline so far");
   check(b.budget(D0)==D0&&b.budget(4151*MS)==D0,"a smaller plausible deadline becomes the fallback");
   FrameStats sixty=new FrameStats();check(sixty.budget(60*MS)==60*MS&&sixty.budget(67*MS)==60*MS,"no display frame known: 60 Hz, four frames 66.7 ms");
   FrameStats fixed=new FrameStats(F120);fixed.budget(20*MS);fixed.finish();fixed.budget(10*MS);
   check(fixed.budget(900*MS)==20*MS,"after finish the fallback stays");
 }

 /**
  * Refresh terukur: the median vsync gap under 50 ms and the share of gaps of 10 ms or less; the median deadline is only
  * the frame budget, since FrameMetrics.DEADLINE is SurfaceFlinger's app work duration and not the frame interval.
  */
 private static void refresh(){
   final long MS=1_000_000L,F120=8_333_333L,F60=16_666_667L,T0=7_000_000_000L,BUDGET=20_500_000L;
   check(new FrameStats().refreshSummary().equals("Refresh terukur: belum ada data. Scroll atau pindah layar selama pengukuran."),"no frames, no rate");

   // The F7 as the review replayed it: 300 frames 8.3 ms apart, each with a 20.5 ms deadline (debug.sf.late.app.duration).
   FrameStats device=new FrameStats();long v=T0;
   for(int i=0;i<300;i++){device.addDetailed(5*MS,0,BUDGET,false,MS,MS,MS,v);v+=F120;}
   String[] lines=device.refreshSummary().split("\n");
   check(lines.length==3,"three refresh lines: "+device.refreshSummary());
   check(lines[0].equals("Refresh terukur: 120 Hz (jarak vsync median 8.3 ms)"),"120 Hz from the vsync gaps, not 49 Hz from the deadline: "+lines[0]);
   check(lines[1].equals("Frame ≥100 Hz: 100% (299/299)"),"every gap is a 120 Hz one: "+lines[1]);
   check(lines[2].equals("Anggaran frame (deadline) median: 20.5 ms"),"the deadline is the frame budget in ms: "+lines[2]);
   check(number(device.summary(),"Deadline terlewat: ")==0,"5 ms frames meet a 20.5 ms budget");
   // A budget of exactly one 120 Hz period changes nothing in the rate.
   FrameStats exact=new FrameStats();v=T0;
   for(int i=0;i<10;i++){exact.addDetailed(5*MS,0,F120,false,MS,MS,MS,v);v+=F120;}
   check(exact.refreshSummary().equals("Refresh terukur: 120 Hz (jarak vsync median 8.3 ms)\nFrame ≥100 Hz: 100% (9/9)\nAnggaran frame (deadline) median: 8.3 ms"),"8.3 ms budget: "+exact.refreshSummary());

   // 120 Hz with a first draw, a pause and two 60 Hz gaps: the pause is no gap, the first draw no deadline.
   FrameStats f=new FrameStats();v=T0;
   f.addDetailed(30*MS,0,F60,true,MS,MS,MS,v);
   for(int i=0;i<9;i++){v+=F120;f.addDetailed(5*MS,0,BUDGET,false,MS,MS,MS,v);}
   v+=400*MS;f.addDetailed(5*MS,0,BUDGET,false,MS,MS,MS,v);
   for(int i=0;i<2;i++){v+=F60;f.addDetailed(5*MS,0,BUDGET,false,MS,MS,MS,v);}
   check(f.refreshSummary().equals("Refresh terukur: 120 Hz (jarak vsync median 8.3 ms)\nFrame ≥100 Hz: 82% (9/11)\nAnggaran frame (deadline) median: 20.5 ms"),"pause and 60 Hz gaps: "+f.refreshSummary());
   check(number(f.summary(),"Deadline terlewat: 0/")==12,"the budget comes from the frames of Deadline terlewat");

   // Mostly 60 Hz gaps: the median follows the majority.
   FrameStats slow=new FrameStats();v=T0;slow.addDetailed(5*MS,0,BUDGET,false,MS,MS,MS,v);
   for(int i=0;i<5;i++){v+=F60;slow.addDetailed(5*MS,0,BUDGET,false,MS,MS,MS,v);}
   for(int i=0;i<4;i++){v+=F120;slow.addDetailed(5*MS,0,BUDGET,false,MS,MS,MS,v);}
   check(slow.refreshSummary().startsWith("Refresh terukur: 60 Hz (jarak vsync median 16.7 ms)\nFrame ≥100 Hz: 44% (4/9)"),"60 Hz majority: "+slow.refreshSummary());

   // Android 11 and older: no deadline and no budget line; gaps of 50 ms or more are pauses.
   FrameStats old=new FrameStats();v=T0;
   old.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);
   for(int i=0;i<6;i++){v+=F60;old.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);}
   v+=50*MS;old.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);
   v+=2*F60;old.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);
   check(old.refreshSummary().equals("Refresh terukur: 60 Hz (jarak vsync median 16.7 ms)\nFrame ≥100 Hz: 0% (0/7)"),"rate from vsync gaps: "+old.refreshSummary());
   // Deadlines but no vsync: no rate, only the budget.
   FrameStats budgetOnly=new FrameStats();for(int i=0;i<3;i++)budgetOnly.addDetailed(5*MS,0,BUDGET,false,MS,MS,MS,-1);
   check(budgetOnly.refreshSummary().equals("Refresh terukur: belum ada data. Scroll atau pindah layar selama pengukuran.\nAnggaran frame (deadline) median: 20.5 ms"),"no vsync: "+budgetOnly.refreshSummary());
   FrameStats same=new FrameStats();same.addDetailed(5*MS,0,-1,false,MS,MS,MS,T0);same.addDetailed(5*MS,0,-1,false,MS,MS,MS,T0);same.addDetailed(5*MS,0,-1,false,MS,MS,MS,T0-F60);
   check(same.refreshSummary().startsWith("Refresh terukur: belum ada data"),"repeated or earlier vsyncs give no gap");
   FrameStats legacy=new FrameStats();legacy.addDetailed(5*MS,0,-1,false,MS,MS,MS);legacy.addDetailed(5*MS,0,-1,false,MS,MS,MS);
   check(legacy.refreshSummary().startsWith("Refresh terukur: belum ada data"),"the seven-argument call has no vsync");

   // 90 Hz and 144 Hz panels round to whole hertz; a gap of exactly 10 ms counts as 100 Hz.
   FrameStats ninety=new FrameStats();ninety.addDetailed(5*MS,0,-1,false,MS,MS,MS,T0);ninety.addDetailed(5*MS,0,-1,false,MS,MS,MS,T0+11_111_111L);
   check(ninety.refreshSummary().equals("Refresh terukur: 90 Hz (jarak vsync median 11.1 ms)\nFrame ≥100 Hz: 0% (0/1)"),"90 Hz: "+ninety.refreshSummary());
   FrameStats fast=new FrameStats();v=T0;fast.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);v+=6_944_444L;fast.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);v+=10*MS;fast.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);v+=6_944_444L;fast.addDetailed(5*MS,0,-1,false,MS,MS,MS,v);
   check(fast.refreshSummary().equals("Refresh terukur: 144 Hz (jarak vsync median 6.9 ms)\nFrame ≥100 Hz: 100% (3/3)"),"144 Hz, and exactly 10 ms counts: "+fast.refreshSummary());
   check(FrameStats.hz(F120)==120&&FrameStats.hz(F60)==60&&FrameStats.hz(0)==0&&FrameStats.hz(-5)==0,"hz");

   // Bounded like the other samples (4096 frames, so 4095 gaps), and fixed once finished.
   FrameStats many=new FrameStats();v=T0;
   for(int i=0;i<5000;i++){v+=F120;many.addDetailed(5*MS,0,BUDGET,false,MS,MS,MS,v);}
   check(many.refreshSummary().equals("Refresh terukur: 120 Hz (jarak vsync median 8.3 ms)\nFrame ≥100 Hz: 100% (4095/4095)\nAnggaran frame (deadline) median: 20.5 ms"),"bounded: "+many.refreshSummary());
   FrameStats ended=new FrameStats();ended.addDetailed(5*MS,0,F120,false,MS,MS,MS,T0);ended.addDetailed(5*MS,0,F120,false,MS,MS,MS,T0+F120);ended.finish();
   String fixed=ended.refreshSummary();ended.addDetailed(5*MS,0,F60,false,MS,MS,MS,T0+F120+F60);ended.addDetailed(5*MS,0,F60,false,MS,MS,MS,T0+F120+2*F60);
   check(fixed.equals(ended.refreshSummary())&&fixed.contains("(1/1)"),"refresh lines fixed after finish");
   check(FrameStats.ms(8_333_333L).equals("8.3")&&FrameStats.ms(20_500_000L).equals("20.5")&&FrameStats.ms(0).equals("0.0"),"decimal point, as the rest of the report");
 }
}
