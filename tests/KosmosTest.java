package id.dot.launcher;

public final class KosmosTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static long utc(String iso){return java.time.Instant.parse(iso).toEpochMilli();}
    public static void main(String[] args){
        check(MoonPhase.illumination(MoonPhase.fraction(utc("2024-01-25T17:54:00Z")))>.97,"known full moon");
        check(MoonPhase.illumination(MoonPhase.fraction(utc("2024-01-11T11:57:00Z")))<.03,"known new moon");
        check(MoonPhase.name(MoonPhase.fraction(utc("2024-01-25T17:54:00Z"))).equals("Purnama"),"full name");
        check(MoonPhase.name(0).equals("Bulan baru")&&MoonPhase.name(.99).equals("Bulan baru")&&MoonPhase.name(.25).equals("Paruh awal")&&MoonPhase.name(.75).equals("Paruh akhir"),"names");
        double old=MoonPhase.fraction(utc("1990-05-05T00:00:00Z"));check(old>=0&&old<1,"dates before the reference");
        StarField.Star[] a=StarField.generate(320,1977L),b=StarField.generate(320,1977L);
        boolean same=a.length==320,inside=true;
        for(int i=0;i<a.length;i++){same&=a[i].x==b[i].x&&a[i].y==b[i].y;inside&=a[i].x>=0&&a[i].x<1&&a[i].y>=0&&a[i].y<1&&a[i].size>0&&a[i].glow>0&&a[i].glow<=1;}
        check(same,"same sky every start");check(inside,"stars on screen");check(StarField.generate(-1,0).length==0,"negative count");
        check(ClockStyle.resolve(-1,false,true)==ClockStyle.ORBIT,"Kosmos defaults to orbit");
        check(ClockStyle.resolve(ClockStyle.DOTS,false,true)==ClockStyle.DOTS,"saved clock kept");
        check(ClockStyle.NAMES.length==13&&ClockStyle.resolve(ClockStyle.MOON,false,false)==ClockStyle.MOON&&ClockStyle.resolve(ClockStyle.ECLIPSE,false,true)==ClockStyle.ECLIPSE&&ClockStyle.resolve(13,false,false)==ClockStyle.CLASSIC,"new styles valid, numbers only appended");
        check(LauncherPalette.sanitize(LauncherPalette.KOSMOS)==LauncherPalette.KOSMOS&&LauncherPalette.sanitize(LauncherPalette.MARS)==LauncherPalette.MARS&&LauncherPalette.sanitize(LauncherPalette.PHOTO)==LauncherPalette.PHOTO&&LauncherPalette.sanitize(LauncherPalette.EARTH)==LauncherPalette.EARTH&&LauncherPalette.sanitize(LauncherPalette.EARTH+1)==0,"theme range");
        check(ClockStyle.resolve(-1,false,LauncherPalette.cosmic(LauncherPalette.NEBULA))==ClockStyle.ORBIT&&ClockStyle.resolve(-1,false,LauncherPalette.cosmic(LauncherPalette.MARS))==ClockStyle.ORBIT,"space palettes default to orbit");
        System.out.println("Kosmos: "+n+" checks passed");
    }
}
