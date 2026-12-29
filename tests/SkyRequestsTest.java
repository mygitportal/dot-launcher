package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/**
 * The one cached sky: which sky shows, when it is painted on the spot, which head start may land, and when a failed paint
 * is tried again. Run from the repository root.
 */
public final class SkyRequestsTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    private static final int W=1280,H=2772;
    private static final long KOSMOS=SkyRequests.key(LauncherPalette.KOSMOS,W,H),NEBULA=SkyRequests.key(LauncherPalette.NEBULA,W,H),MARS=SkyRequests.key(LauncherPalette.MARS,W,H);
    /** A sky shown at once, as a cold start or a screen attached with nothing ready does. */
    private static SkyRequests showing(long key){
        SkyRequests s=new SkyRequests();
        check(s.show(key)==SkyRequests.PAINT,"nothing installed: paint now");s.painted(key,true);
        check(s.installed()==key&&s.show(key)==SkyRequests.SHOW,"then it shows");
        return s;
    }
    public static void main(String[] args)throws Exception{
        // Keys: palette and portrait size, and the palette read back.
        for(int p=0;p<LauncherPalette.THEMES.length;p++)for(int[] d:new int[][]{{1280,2772},{1220,2712},{1080,2400},{1,1},{(1<<24)-1,(1<<24)-1}}){
            long key=SkyRequests.key(p,d[0],d[1]);
            check(key>=0&&key!=SkyRequests.NONE&&SkyRequests.palette(key)==p,"palette of key "+p+" "+d[0]+"x"+d[1]);
        }
        check(SkyRequests.key(4,W,H)!=SkyRequests.key(4,W,H+1)&&SkyRequests.key(4,W,H)!=SkyRequests.key(4,W+1,H)&&SkyRequests.key(4,W,H)!=SkyRequests.key(5,W,H),"palette and size both count");

        // Finding 1: back on the installed sky before a head start lands; the other palette's sky is never installed.
        SkyRequests s=showing(NEBULA);
        int kosmos=s.headStart(KOSMOS);
        check(kosmos!=0&&s.running(kosmos),"a head start for Kosmos");
        check(s.headStart(NEBULA)==0,"Nebula is installed: nothing to paint");
        check(!s.running(kosmos),"going back cancels the Kosmos request, so the loader skips it");
        check(!s.landed(kosmos,KOSMOS,true,NEBULA,true)&&s.installed()==NEBULA,"a cancelled request never lands");
        check(s.show(NEBULA)==SkyRequests.SHOW,"Home shows Nebula's sky");
        // The callback checks the key in effect too: a live request for a palette no longer in effect is dropped.
        int stale=s.headStart(KOSMOS);
        check(!s.landed(stale,KOSMOS,true,MARS,true)&&s.installed()==NEBULA,"the palette changed without a new request: dropped");
        check(!s.running(stale),"and it is no longer live");
        // Nor when the sky stopped showing meanwhile (Latar left Langit).
        int hidden=s.headStart(MARS);
        check(!s.landed(hidden,MARS,true,MARS,false)&&s.installed()==NEBULA,"Latar without the sky: dropped");

        // A head start that lands in time is installed, and the screen then shows it without painting.
        s=showing(KOSMOS);
        int mars=s.headStart(MARS);
        check(s.headStart(MARS)==0&&s.running(mars),"no second request for the same sky");
        check(s.landed(mars,MARS,true,MARS,true)&&s.installed()==MARS&&!s.running(mars),"Mars lands while Settings is open");
        check(s.show(MARS)==SkyRequests.SHOW,"leaving Settings shows it without a paint");

        // Findings 4 and 5: leaving Settings before the head start lands paints the sky now, never the old palette's sky
        // or the theme colour, and the late result does not replace it.
        s=showing(KOSMOS);
        mars=s.headStart(MARS);
        check(s.installed()==KOSMOS,"the shown sky stays installed while Mars paints, but only for Kosmos");
        check(s.show(MARS)==SkyRequests.PAINT,"Home attached first: Mars is painted now");
        check(s.installed()==SkyRequests.NONE&&!s.running(mars),"the Kosmos sky goes first and the head start is moot");
        s.painted(MARS,true);
        check(!s.landed(mars,MARS,true,MARS,true)&&s.installed()==MARS,"the late head start is dropped");
        // A new request after a cancel gets a new number: an old one still queued paints nothing.
        s=showing(KOSMOS);
        int first=s.headStart(MARS);s.headStart(KOSMOS);int second=s.headStart(MARS);
        check(first!=0&&second!=0&&first!=second&&!s.running(first)&&s.running(second),"requests are numbered");
        check(!s.landed(first,MARS,true,MARS,true)&&s.landed(second,MARS,true,MARS,true),"only the live one lands");

        // Finding 17: a failed head start leaves the paint to the next screen; a failed paint shows the theme colour and
        // is tried again only after a palette change or a resume, never on every Home build.
        s=showing(KOSMOS);
        int failing=s.headStart(MARS);
        check(!s.landed(failing,MARS,false,MARS,true)&&!s.failed(MARS),"a failed head start is not a failure");
        check(s.show(MARS)==SkyRequests.PAINT,"the next screen paints it");
        s.painted(MARS,false);
        check(s.failed(MARS)&&s.installed()==SkyRequests.NONE,"a failed paint: theme colour, and no other palette's sky");
        for(int i=0;i<3;i++)check(s.show(MARS)==SkyRequests.FAILED,"no retry on Home build "+i);
        check(s.headStart(MARS)==0,"no head start for it either");
        s.paletteNow(LauncherPalette.MARS);
        check(s.failed(MARS),"a look change on the same palette does not retry");
        s.release();
        check(s.failed(MARS)&&s.show(MARS)==SkyRequests.FAILED,"Latar leaving and coming back does not retry");
        s.paletteNow(LauncherPalette.KOSMOS);
        check(!s.failed(MARS)&&s.show(MARS)==SkyRequests.PAINT,"a palette change retries");
        s.painted(MARS,false);
        check(s.resumed()&&!s.failed(MARS)&&!s.resumed(),"a resume retries once");
        check(s.show(MARS)==SkyRequests.PAINT,"and the next screen paints it");
        s.painted(MARS,true);
        check(s.installed()==MARS&&!s.failed(MARS),"painted at last");

        // Release: nothing kept or live.
        s=showing(NEBULA);
        int pending=s.headStart(KOSMOS);s.release();
        check(s.installed()==SkyRequests.NONE&&!s.running(pending)&&!s.landed(pending,KOSMOS,true,KOSMOS,true),"released");
        check(!s.running(0)&&!s.landed(0,KOSMOS,true,KOSMOS,true),"0 is never a request");
        // A size change is another sky.
        s=showing(KOSMOS);
        check(s.show(SkyRequests.key(LauncherPalette.KOSMOS,1080,2400))==SkyRequests.PAINT,"another size is painted");

        // Wiring: Wallpapers paints at the screen and starts head starts only from lookChanged; the result goes through landed.
        String walls=read("app/src/main/java/id/dot/launcher/Wallpapers.java");
        check(walls.contains("int action=skies.show(key);")&&walls.contains("skies.painted(key,made!=null);"),"the screen paints through show and painted");
        check(walls.contains("if(!skies.running(number))return;")&&walls.contains("if(!skies.landed(number,key,usable,skyKeyNow(),shown()==WallpaperPolicy.BACKDROP_SKY))return;"),"the loader result goes through running and landed");
        check(walls.split("requestSky\\(\\)",-1).length==3,"one head start call besides its declaration");
        check(walls.contains("if(skies.resumed()&&shown()==WallpaperPolicy.BACKDROP_SKY)refreshOwed=true;")&&walls.contains("skies.paletteNow(activity.themeMode);"),"retries on resume and on a palette change");
        check(!walls.contains("activity.visible"),"painting does not depend on visibility");
        System.out.println("SkyRequests: "+n+" checks passed");
    }
}
