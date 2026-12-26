package id.dot.launcher;
public final class LauncherUxTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static double channel(int c){double f=c/255.0;return f<=.04045?f/12.92:Math.pow((f+.055)/1.055,2.4);}
    private static double lum(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    private static double contrast(int a,int b){double x=lum(a),y=lum(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    public static void main(String[] args){
        check(DrawerTabs.next(0,-1)==1,"all to fav");check(DrawerTabs.next(1,-1)==2,"fav to recent");
        check(DrawerTabs.next(2,-1)==2,"right bound");check(DrawerTabs.next(2,1)==1,"recent to fav");check(DrawerTabs.next(1,1)==0,"fav to all");
        check(DrawerTabs.next(0,1)==0,"left bound");check(DrawerTabs.next(1,0)==1,"no gesture");
        DrawerTabs tabs=new DrawerTabs();tabs.save(0,100);tabs.save(1,4);
        check(tabs.restore(0,293)==100,"all scroll restored");check(tabs.restore(1,8)==4,"fav independent");
        check(tabs.restore(0,8)==7,"list shrinks");check(tabs.restore(0,0)==0,"empty");
        tabs.clear();check(tabs.restore(0,293)==0,"query reset");
        check(MotionPolicy.commit(2,-80,-1,0),"horizontal left");check(MotionPolicy.commit(3,35,1,900),"horizontal flick right");
        check(!MotionPolicy.commit(80,-40,-1,-1200),"vertical dominates");check(!MotionPolicy.commit(0,-20,-1,-1600),"tiny swipe rejected");
        check(LauncherPalette.migrate(-1,true)==LauncherPalette.FOREST,"legacy forest");check(LauncherPalette.migrate(-1,false)==LauncherPalette.MIDNIGHT,"legacy midnight");check(LauncherPalette.migrate(2,true)==LauncherPalette.MONO,"mono persisted");check(LauncherPalette.sanitize(99)==0,"invalid theme fallback");
        for(int i=0;i<LauncherPalette.THEMES.length;i++){
            LauncherPalette p=LauncherPalette.get(i);
            check(contrast(p.primary,p.surface)>=4.5,"primary vs surface "+i);
            check(contrast(p.primary,p.panel)>=4.5,"primary vs panel "+i);
            check(contrast(p.secondary,p.card)>=4.5,"secondary vs card "+i);
            check(contrast(p.secondary,p.panel)>=4.5,"secondary vs panel "+i);
            check(contrast(p.accent,p.card)>=4.5,"accent vs card "+i);
            check(contrast(0xFF10131C,p.accent)>=4.5,"selected label vs accent "+i);
            check((p.surface>>>24)==255&&(p.card>>>24)==255&&(p.panel>>>24)==255,"opaque "+i);
        }
        System.out.println("LauncherUx: "+n+" checks passed");
    }
}
