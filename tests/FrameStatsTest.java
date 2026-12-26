package id.dot.launcher;
public final class FrameStatsTest {
 private static void check(boolean pass,String name){if(!pass)throw new AssertionError(name);System.out.println("PASS: "+name);}
 public static void main(String[] args){
   FrameStats empty=new FrameStats();check(empty.summary().contains("Sampel frame kosong"),"empty report");
   FrameStats f=new FrameStats();
   f.add(5_000_000,0);f.add(10_000_000,2);f.add(20_000_000,0);f.add(40_000_000,0);
   String r=f.summary();check(r.contains("Frame: 4")&&r.contains("callback terlewat: 2"),"counts");
   check(r.contains("P50: 10.00 ms")&&r.contains("P95: 40.00 ms"),"percentiles");
   check(r.contains(">8.33 ms: 3")&&r.contains(">16.67 ms: 2")&&r.contains(">33.33 ms: 1"),"thresholds");
   FrameStats bounded=new FrameStats();for(int i=0;i<4100;i++)bounded.add(9_000_000,0);
   check(bounded.summary().contains("Frame: 4096")&&bounded.summary().contains("sampel berlebih: 4"),"bounded samples");
   FrameStats invalid=new FrameStats();invalid.add(-1,1);check(invalid.summary().contains("Sampel frame kosong"),"invalid duration ignored");
 }
}
