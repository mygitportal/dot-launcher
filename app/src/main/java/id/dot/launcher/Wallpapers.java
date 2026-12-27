package id.dot.launcher;

import android.content.*;
import android.graphics.Bitmap;
import android.graphics.drawable.*;
import android.net.Uri;
import android.view.*;
import static id.dot.launcher.MainActivity.REQ_WALLPAPER;
import static id.dot.launcher.MainActivity.latest;

/**
 * The backdrop behind Home and the Drawer (Latar): the picked photo, the generated sky of the palette, or the theme
 * colour; glass panels over it and its parallax.
 */
final class Wallpapers extends Ui {
    Wallpapers(MainActivity activity){super(activity);}
    private float parallaxZoom(){return activity.parallaxEnabled&&activity.motionEnabled()?WallpaperPolicy.PARALLAX_ZOOM:1f;}
    private float appliedZoom=-1;
    /** Zoom exists only for parallax. Glass reads it when Home is built, so a change rebuilds Home. */
    boolean refreshParallaxZoom(){
        float zoom=parallaxZoom();if(zoom==appliedZoom)return false;
        boolean first=appliedZoom<0;appliedZoom=zoom;
        if(activity.backdrop!=null)activity.backdrop.setZoom(zoom);
        if(!first){activity.invalidateHome();syncParallax();}
        return !first;
    }
    /** The sky follows the moving screen at a quarter of its speed; at rest it is exactly in place. */
    void syncParallax(){
        if(activity.backdrop==null)return;
        activity.backdrop.setParallax(activity.parallaxEnabled&&activity.motionEnabled()&&activity.screen!=null?activity.screen.getTranslationY():0);
    }
    Drawable glassOrFill(View owner,int color,int transparency,boolean glass,int corner){
        int fill=(color&0xFFFFFF)|((100-transparency)*255/100<<24);
        if(!glass)return rounded(fill,corner);
        owner.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->v.invalidate());
        Bitmap shown=backdropBitmap();
        return new GlassDrawable(owner,activity.screenHost,blurOf(shown),fill,dimOf(shown),dp(corner),Math.max(1,dp(1)),parallaxZoom());
    }
    /** Home shows the backdrop through it; the Drawer too for the sky, and for the photo with Tampilkan di Drawer. */
    boolean transparentLayers(boolean isDrawer){
        if(activity.rendersSettings||!WallpaperPolicy.throughLayers(shown(),isDrawer,activity.wallpaperInDrawer))return false;
        return backdropBitmap()!=null;
    }
    /** The one generated sky and its blur; skyKey says which palette and size it shows (-1: none). */
    private Bitmap spaceSky,spaceBlur;
    private long skyKey=-1;
    /** The sky being painted on the loader thread (-1: none), and a sky that could not be painted, so it is not retried. */
    private long pendingSky=-1,failedSky=-1;
    private static long skyKey(int palette,int width,int height){return (long)palette<<48|(long)width<<24|height;}
    /** What the backdrop shows now (WallpaperPolicy.shown): Foto saya's photo once it is loaded, else a space palette's sky or the theme colour. */
    private int shown(){return WallpaperPolicy.shown(activity.backdropMode(),activity.wallpaperBitmap!=null,activity.themeMode);}
    /** The backdrop shown now: the loaded photo, the sky (Langit, or Foto saya on a space palette until its photo is loaded), or none. */
    private Bitmap backdropBitmap(){
        int shown=shown();
        return shown==WallpaperPolicy.BACKDROP_PHOTO?activity.wallpaperBitmap:shown==WallpaperPolicy.BACKDROP_SKY?sky():null;
    }
    /** Latar shows a photo or a sky now, so glass has something to blur. */
    boolean showsBackdrop(){return backdropBitmap()!=null;}
    private Bitmap blurOf(Bitmap shown){return shown==null?null:shown==activity.wallpaperBitmap?wallpaperBlur:shown==spaceSky?spaceBlur:null;}
    /** The dim slider darkens the photo only. */
    private int dimOf(Bitmap shown){return shown!=null&&shown==activity.wallpaperBitmap?activity.wallpaperDim:0;}
    /**
     * The sky of the palette at the screen's portrait size. Before the first frame it is painted here, so a cold start
     * shows it at once as it always did. Later (a new palette or size) it is painted on the loader thread, and the previous
     * sky, or the theme colour, stays until it is ready. Only one sky and its blur are kept.
     */
    private Bitmap sky(){
        android.util.DisplayMetrics m=activity.getResources().getDisplayMetrics();
        final int width=Math.min(m.widthPixels,m.heightPixels),height=Math.max(m.widthPixels,m.heightPixels),palette=activity.themeMode;
        final long key=skyKey(palette,width,height);
        if(key==skyKey&&spaceSky!=null)return spaceSky;
        if(key==failedSky)return null;
        final float density=m.density;final SkyStyle style=SkyStyle.forPalette(palette);final int surface=LauncherPalette.get(palette).surface;
        if(spaceSky==null&&!activity.visible){
            Bitmap sky=null,blur=null;
            try{sky=SpaceBackdrop.create(width,height,density,style,surface);blur=blurredCopy(sky);}
            catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Sky backdrop unavailable",e);}
            installSky(key,sky,blur);
            return spaceSky;
        }
        if(pendingSky!=key){
            pendingSky=key;
            try{
                activity.loader.execute(()->{
                    Bitmap sky=null,blur=null;
                    try{sky=SpaceBackdrop.create(width,height,density,style,surface);blur=blurredCopy(sky);}
                    catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Sky backdrop unavailable",e);}
                    final Bitmap made=sky,soft=blur;
                    activity.runOnUiThread(()->{
                        // A newer palette, or a Latar without the sky, replaced this request meanwhile.
                        if(pendingSky!=key||activity.isFinishing()||activity.isDestroyed()||activity.startupFailed)return;
                        pendingSky=-1;installSky(key,made,soft);refreshWallpaperUi(false);
                    });
                });
            }catch(java.util.concurrent.RejectedExecutionException e){pendingSky=-1;}
        }
        return spaceSky;
    }
    /** Keeps the new sky and lets the old one go. A sky that failed leaves the theme colour rather than another palette's sky. */
    private void installSky(long key,Bitmap sky,Bitmap blur){
        if(sky==null){failedSky=key;spaceSky=null;spaceBlur=null;skyKey=-1;return;}
        spaceSky=sky;spaceBlur=blur;skyKey=key;
    }
    /** No sky is kept or painted while Langit is not the backdrop; choosing it again may retry one that failed. */
    private void releaseSky(){spaceSky=null;spaceBlur=null;skyKey=-1;pendingSky=-1;failedSky=-1;}
    /** After a change of palette or Latar: the sky starts painting now if it shows and needs a new one, and the host is repainted. */
    void lookChanged(){
        if(shown()==WallpaperPolicy.BACKDROP_SKY)sky();else releaseSky();
        applyBackdrop(activity.root);
    }
    java.io.File photoFile(){return new java.io.File(activity.getFilesDir(),"wallpaper.jpg");}
    /** The host paints behind the system bars too, so it must match the attached screen: backdrop or solid. */
    void applyBackdrop(View attached){
        if(activity.screenHost==null)return;
        Bitmap image=transparent(attached)?backdropBitmap():null;
        if(image!=null)showBackdrop(image);
        else activity.screenHost.setBackgroundColor(surface());
    }
    /** A screen root that shows the host's backdrop through it: setScreen gave it a transparent fill. */
    static boolean transparent(View root){
        return root!=null&&root.getBackground() instanceof ColorDrawable&&((ColorDrawable)root.getBackground()).getAlpha()==0;
    }
    /**
     * Predictive back: the host shows the backdrop of the screen Back goes to (Home, or a Drawer showing the backdrop)
     * behind the shrinking card. False when that screen is opaque or there is no backdrop. applyBackdrop restores the host.
     */
    boolean previewBackdrop(boolean drawerTarget){
        if(activity.screenHost==null||!transparentLayers(drawerTarget))return false;
        Bitmap image=backdropBitmap();if(image==null)return false;
        showBackdrop(image);return true;
    }
    private void showBackdrop(Bitmap image){
        // The dim belongs to the photo: a drawable kept for the sky, or moved by the slider, gets the right one back.
        if(activity.backdrop==null||activity.backdrop.bitmap()!=image)activity.backdrop=new WallpaperDrawable(image,dimOf(image));
        else activity.backdrop.setDim(dimOf(image));
        appliedZoom=parallaxZoom();activity.backdrop.setZoom(appliedZoom);syncParallax();
        if(activity.screenHost.getBackground()!=activity.backdrop)activity.screenHost.setBackground(activity.backdrop);
    }
    /** The only refresh ever posted: it retries every 500 ms while a Dock drag runs. */
    private final Runnable deferredRefresh=()->refreshWallpaperUi(false);
    /** A drag held back a refresh that has not run yet, and whether that refresh also redraws Tampilan or Jam. */
    private boolean refreshOwed,settingsOwed;
    /**
     * Rebuilds only what shows the backdrop, and never under a drag or a search being typed. settings: Tampilan and Jam
     * show the photo, so a new photo redraws them; a new sky does not.
     */
    private void refreshWallpaperUi(boolean settings){
        activity.mainHandler.removeCallbacks(deferredRefresh);settings|=settingsOwed;refreshOwed=false;settingsOwed=false;
        if(activity.isFinishing()||activity.isDestroyed()||activity.startupFailed)return;
        if(activity.activeDockDrag!=null){refreshOwed=true;settingsOwed=settings;activity.mainHandler.postDelayed(deferredRefresh,500);return;}
        applyBackdrop(activity.root);
        boolean typing=activity.drawer&&activity.search!=null&&activity.search.hasFocus();
        // The Drawer has no glass: it needs a rebuild only when it starts or stops showing the backdrop.
        boolean drawerChanges=activity.drawerRoot!=null&&transparent(activity.drawerRoot)!=transparentLayers(true);
        if(drawerChanges&&!typing)activity.invalidateDrawer();else if(drawerChanges)activity.drawerWallpaperStale=true;
        activity.invalidateHome();
        if(activity.settingsOpen){if(settings&&(activity.settingsPage==3||activity.settingsPage==6))activity.settingsScreen.redisplaySettings();}
        else if(!activity.drawer)activity.homeScreen.showHomeContent();
        else if(drawerChanges&&!typing)activity.drawerScreen.showDrawerContent(false);
    }
    /** onPause and onDestroy: nothing stays posted. A refresh still owed waits for the next resume. */
    void cancelDeferredRefresh(){activity.mainHandler.removeCallbacks(deferredRefresh);}
    /** onResume: onPause ended any drag, so a refresh it held back runs now. */
    void resumeDeferredRefresh(){if(refreshOwed)refreshWallpaperUi(false);}
    void loadWallpaperAsync(){
        final java.io.File file=photoFile();if(!file.exists())return;
        activity.loader.execute(()->{
            Bitmap loaded=null,soft=null;
            try{loaded=android.graphics.BitmapFactory.decodeFile(file.getPath());if(loaded!=null)soft=blurredCopy(loaded);}catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Wallpaper unavailable",e);}
            final Bitmap result=loaded,blur=soft;
            activity.runOnUiThread(()->{
                if(result==null||activity.isFinishing()||activity.isDestroyed()||activity.startupFailed)return;
                activity.wallpaperBitmap=result;wallpaperBlur=blur;
                // Kept for Foto saya; nothing on screen changes while the sky or the theme colour is the backdrop.
                if(activity.backdropMode()==WallpaperPolicy.BACKDROP_PHOTO)refreshWallpaperUi(true);
            });
        });
    }
    void pickWallpaper(){
        try{activity.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),REQ_WALLPAPER);}
        catch(RuntimeException e){toast("Pemilih gambar tidak tersedia.");}
    }
    /** The photo goes, and so does the saved Latar: the derived default applies again (the sky on a space palette). */
    void removeWallpaper(){
        photoFile().delete();activity.photoSaved=photoFile().exists();activity.wallpaperBitmap=null;wallpaperBlur=null;
        activity.savedBackdrop=-1;activity.prefs.edit().remove("backdrop_mode").apply();
        lookChanged();refreshWallpaperUi(true);toast("Wallpaper dihapus");
    }
    /** Reads the picked image off the main thread, crops it to the screen shape and keeps a private copy. Sets Foto saya. */
    void setWallpaper(Uri uri){
        final android.util.DisplayMetrics metrics=activity.getResources().getDisplayMetrics();
        final int shortSide=Math.min(metrics.widthPixels,metrics.heightPixels),longSide=Math.max(metrics.widthPixels,metrics.heightPixels);
        toast("Memproses gambar…");
        activity.documents.execute(()->{
            Bitmap result=null,soft=null;
            try{
                android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                try(java.io.InputStream in=activity.getContentResolver().openInputStream(uri)){android.graphics.BitmapFactory.decodeStream(in,null,bounds);}
                if(bounds.outWidth<=0||bounds.outHeight<=0)throw new java.io.IOException("Not an image");
                int degrees=0;
                try(java.io.InputStream in=activity.getContentResolver().openInputStream(uri)){
                    int o=new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,android.media.ExifInterface.ORIENTATION_NORMAL);
                    degrees=o==android.media.ExifInterface.ORIENTATION_ROTATE_90?90:o==android.media.ExifInterface.ORIENTATION_ROTATE_180?180:o==android.media.ExifInterface.ORIENTATION_ROTATE_270?270:0;
                }catch(java.io.IOException|RuntimeException ignored){}
                boolean swapped=degrees==90||degrees==270;
                android.graphics.BitmapFactory.Options decode=new android.graphics.BitmapFactory.Options();
                decode.inSampleSize=WallpaperPolicy.sampleSize(swapped?bounds.outHeight:bounds.outWidth,swapped?bounds.outWidth:bounds.outHeight,shortSide,longSide);
                Bitmap source;try(java.io.InputStream in=activity.getContentResolver().openInputStream(uri)){source=android.graphics.BitmapFactory.decodeStream(in,null,decode);}
                if(source==null)throw new java.io.IOException("Cannot decode");
                if(degrees!=0){android.graphics.Matrix turn=new android.graphics.Matrix();turn.postRotate(degrees);source=Bitmap.createBitmap(source,0,0,source.getWidth(),source.getHeight(),turn,true);}
                int[] crop=WallpaperPolicy.cropRect(source.getWidth(),source.getHeight(),shortSide,longSide);
                Bitmap cropped=Bitmap.createBitmap(source,crop[0],crop[1],crop[2],crop[3]);
                if(cropped.getWidth()>shortSide)cropped=Bitmap.createScaledBitmap(cropped,shortSide,longSide,true);
                java.io.File temp=new java.io.File(activity.getFilesDir(),"wallpaper.tmp");
                boolean written;try(java.io.FileOutputStream out=new java.io.FileOutputStream(temp)){written=cropped.compress(Bitmap.CompressFormat.JPEG,90,out);}
                if(!written){temp.delete();throw new java.io.IOException("Cannot write image");}
                if(!temp.renameTo(photoFile()))throw new java.io.IOException("Cannot save");
                // Saved here, so an activity recreated meanwhile starts on Foto saya too.
                activity.prefs.edit().putInt("backdrop_mode",WallpaperPolicy.BACKDROP_PHOTO).apply();
                result=cropped;soft=blurredCopy(cropped);
            }catch(Exception|OutOfMemoryError e){android.util.Log.w("DotLauncher","Wallpaper failed",e);}
            final Bitmap saved=result,blur=soft;
            activity.runOnUiThread(()->{
                if(activity.isDestroyed()){
                    // Rotated while processing: let the current screen pick up the new file.
                    MainActivity now=latest==null?null:latest.get();
                    if(saved!=null&&now!=null&&now!=activity&&!now.isDestroyed()&&!now.startupFailed){now.photoSaved=true;now.savedBackdrop=WallpaperPolicy.BACKDROP_PHOTO;now.wallpapers.lookChanged();now.wallpapers.loadWallpaperAsync();}
                    return;
                }
                if(activity.isFinishing()||activity.startupFailed)return;
                if(saved==null){toast("Gambar tidak bisa dipakai. Coba gambar lain.");return;}
                activity.photoSaved=true;activity.savedBackdrop=WallpaperPolicy.BACKDROP_PHOTO;activity.wallpaperBitmap=saved;wallpaperBlur=blur;
                lookChanged();refreshWallpaperUi(true);toast("Wallpaper dipasang");
            });
        });
    }
    /** Small blurred copy used behind glass panels. Built once per backdrop on a background thread. */
    private static Bitmap blurredCopy(Bitmap source){
        int w=Math.max(1,source.getWidth()/8),h=Math.max(1,source.getHeight()/8);
        Bitmap small=Bitmap.createScaledBitmap(source,w,h,true);int[] pixels=new int[w*h];small.getPixels(pixels,0,w,0,0,w,h);
        BoxBlur.blur(pixels,w,h,3);return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
    }
    private Bitmap wallpaperBlur;
}
