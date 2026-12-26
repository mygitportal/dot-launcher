package id.dot.launcher;

public final class KosmosPhase35Test {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        for(int size=30;size<=80;size++){
            int m=KosmosShapes.miniIcon(size);
            check(Math.sqrt(2)*(m+2)<=size/2.0+1e-9||m==8,"2x2 icons fit inside the planet at "+size);
            check(KosmosShapes.planetWidth(size)>size,"ring reaches past the sphere at "+size);
        }
        check(WallpaperPolicy.parallax(0,2712,WallpaperPolicy.PARALLAX_ZOOM)==0,"no movement at rest");
        float limit=WallpaperPolicy.parallaxLimit(2712,WallpaperPolicy.PARALLAX_ZOOM);
        check(limit>0&&WallpaperPolicy.parallax(100000,2712,WallpaperPolicy.PARALLAX_ZOOM)==limit&&WallpaperPolicy.parallax(-100000,2712,WallpaperPolicy.PARALLAX_ZOOM)==-limit,"clamped inside the overscan");
        check(WallpaperPolicy.parallax(100,2712,WallpaperPolicy.PARALLAX_ZOOM)==100*WallpaperPolicy.PARALLAX_FACTOR,"slower than the content");
        check(WallpaperPolicy.parallax(100,2712,1f)==0,"no overscan, no parallax");
        check(BackupRules.type("parallax")=='b',"setting is backed up");
        for(int[] d:new int[][]{{1220,2712},{1080,2400},{1080,1920},{720,1600}}){
            float[] pt=KosmosShapes.orbitPoint(d[0],d[1],KosmosShapes.PLANET_ANGLE);
            check(pt[0]>d[0]*.05f&&pt[0]<d[0]*.95f&&pt[1]>0&&pt[1]<d[1]*.3f,"sky planet on screen at "+d[0]+"x"+d[1]);
        }
        for(int width:new int[]{320,360,393,412})for(int columns:new int[]{4,5})for(int mode=0;mode<3;mode++){
            int icon=LauncherOptions.iconDp(mode,columns,width),column=LauncherOptions.columnContentDp(columns,width),planet=KosmosShapes.planetWidth(icon,column);
            check(planet>=icon&&(planet<=column||planet==icon),"planet fits the column "+width+"/"+columns+"/"+mode);
        }
        check(LauncherOptions.iconDp(1,4,393)==52&&LauncherOptions.iconDp(1,5,393)==43,"icon sizes unchanged");
        System.out.println("KosmosPhase35: "+n+" checks passed");
    }
}
