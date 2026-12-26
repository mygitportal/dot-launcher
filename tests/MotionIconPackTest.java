package id.dot.launcher;

public final class MotionIconPackTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        for(float[] s:new float[][]{{.86f,380,0},{.7f,500,0},{.9f,420,6},{.99f,300,50}}){
            SpringCurve curve=new SpringCurve(s[0],s[1],s[2]);
            check(curve.interpolate(0)==0&&curve.interpolate(1)==1,"endpoints");
            check(curve.durationMs()>=150&&curve.durationMs()<=600,"bounded duration");
            check(Math.abs(curve.at(curve.durationMs()/1000.0)-1)<.02,"settled at the end, no visible jump");
            float max=0;for(int i=0;i<=100;i++)max=Math.max(max,curve.interpolate(i/100f));
            check(max<1.25f,"bounded overshoot");
        }
        check(new SpringCurve(.9f,400,8).interpolate(.1f)>new SpringCurve(.9f,400,0).interpolate(.1f),"fling starts faster");

        check("a.b/a.b.Main".equals(IconPackMap.key("ComponentInfo{a.b/a.b.Main}")),"component");
        check("a.b/a.b.Main".equals(IconPackMap.key("ComponentInfo{a.b/.Main}")),"short class");
        check(IconPackMap.key("ComponentInfo{a.b}")==null&&IconPackMap.key(":BROWSER")==null&&IconPackMap.key(null)==null,"malformed ignored");
        IconPackMap map=new IconPackMap();
        map.add("ComponentInfo{a.b/a.b.Main}","first");map.add("ComponentInfo{a.b/a.b.Main}","second");map.add("bad","x");
        check(map.size()==1&&"first".equals(map.drawable("a.b/a.b.Main")),"first entry wins");
        map.setScale("0.8");check(map.scale==.8f,"scale");map.setScale("9");map.setScale("x");map.setScale(null);check(map.scale==.8f,"invalid scale ignored");
        check(map.back("a")==null,"no plate");map.backs.add("p1");map.backs.add("p2");
        check(map.back("a.b/a.b.Main").equals(map.back("a.b/a.b.Main")),"stable plate");
        check(ClockStyle.resolve(-1,false)==ClockStyle.CLASSIC&&ClockStyle.resolve(-1,true)==ClockStyle.DOTS,"default follows theme");
        check(ClockStyle.resolve(ClockStyle.ANALOG,true)==ClockStyle.ANALOG,"saved choice wins");
        check(ClockStyle.resolve(99,false)==ClockStyle.CLASSIC,"invalid falls back");
        System.out.println("MotionIconPack: "+n+" checks passed");
    }
}
