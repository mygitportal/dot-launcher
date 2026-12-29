package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/**
 * Full-screen bitmaps are kept only while they can show: the photo while Latar is Foto saya, the sky while it shows,
 * and activity.backdrop lets go of either with it. Source checks of the wiring; run from the repository root.
 */
public final class BackdropMemoryTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    /** The text of the method that starts with head, up to the next method at the same indent. */
    private static String method(String code,String head){
        int a=code.indexOf(head);check(a>=0,"found "+head);
        int b=code.indexOf("\n    }",a);check(b>a,"end of "+head);
        return code.substring(a,b);
    }
    private static int count(String code,String what){return code.split(java.util.regex.Pattern.quote(what),-1).length-1;}
    public static void main(String[] args)throws Exception{
        String w=read("app/src/main/java/id/dot/launcher/Wallpapers.java"),main=read("app/src/main/java/id/dot/launcher/MainActivity.java");
        // The photo is decoded only for Foto saya, at start or when Latar switches to it, and dropped when Latar leaves it.
        String load=method(w,"void loadWallpaperAsync(){");
        check(load.contains("if(!file.exists()||activity.backdropMode()!=WallpaperPolicy.BACKDROP_PHOTO||loadingPhoto==photoGeneration)return;"),"decoded only for Foto saya, once at a time");
        check(load.contains("generation!=photoGeneration||activity.backdropMode()!=WallpaperPolicy.BACKDROP_PHOTO"),"a decode of an older file, or one that ends after Latar left Foto saya, is not kept");
        check(load.contains("if(shown()!=WallpaperPolicy.BACKDROP_SKY)releaseSky();"),"the sky shown while the photo loaded goes");
        String look=method(w,"void lookChanged(){");
        check(look.contains("if(activity.backdropMode()!=WallpaperPolicy.BACKDROP_PHOTO)dropPhoto();")&&look.contains("else if(activity.wallpaperBitmap==null)loadWallpaperAsync();"),"Latar leaving Foto saya drops the photo; switching to it decodes it");
        check(main.contains("wallpapers.loadWallpaperAsync();"),"started at launch, where loadWallpaperAsync checks Latar");
        // Clearing goes through dropPhoto and dropSky, and both let activity.backdrop go when it shows the bitmap.
        check(count(w,"activity.wallpaperBitmap=null")==1&&method(w,"private void dropPhoto(){").contains("wallpaperBlur=null;forget(gone);"),"the photo and its blur are cleared in one place");
        check(count(w,"spaceSky=null")==1&&method(w,"private void dropSky(){").contains("spaceBlur=null;forget(gone);"),"the sky and its blur are cleared in one place");
        check(method(w,"private void forget(Bitmap gone){").contains("activity.backdrop.bitmap()==gone)activity.backdrop=null;"),"the drawable of a dropped bitmap goes");
        check(method(w,"void removeWallpaper(){").contains("photoGeneration++;dropPhoto();"),"removing the photo drops it and its drawable");
        // Replacing a decoded photo lets the old drawable go too.
        check(count(w,"forget(old);")==2,"a new photo replaces the old one's drawable");
        System.out.println("BackdropMemory: "+n+" checks passed");
    }
}
