package id.dot.launcher;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/**
 * Dari foto: the palette made from the user's photo, kept in pref photo_palette (LauncherPalette.format) and in
 * LauncherPalette while Dot runs. A new photo's colours are computed with it on the documents thread and saved on the main
 * thread (Wallpapers.setWallpaper); a photo saved before the palette existed gets one the first time WARNA shows, from the
 * file decoded small. Removing the photo keeps the palette, so Dari foto stays available.
 */
final class PhotoPalette extends Ui {
    PhotoPalette(MainActivity activity){super(activity);}
    static final String PREF="photo_palette";
    /** The pref text, or null when it is missing or not text. */
    static String text(SharedPreferences prefs){try{return prefs.getString(PREF,null);}catch(ClassCastException e){return null;}}
    static void save(SharedPreferences prefs,LauncherPalette colors){prefs.edit().putString(PREF,LauncherPalette.format(colors)).apply();}
    /** Reads the pref into LauncherPalette. True when the colours on screen change: they did and Warna is Dari foto. */
    boolean load(){return LauncherPalette.usePhoto(text(activity.prefs))&&activity.themeMode==LauncherPalette.PHOTO;}
    /**
     * Whether load() would change the colours on screen: Warna is Dari foto and the pref holds other colours. Changes
     * nothing, so the recolor can wait (Wallpapers.refreshWallpaperUi) with the old colours still in effect everywhere.
     */
    boolean recolors(){return activity.themeMode==LauncherPalette.PHOTO&&LauncherPalette.photoDiffers(text(activity.prefs));}

    /** The colours of image, read from a copy scaled down by WallpaperColors.sampleSize; null when that fails. Any thread. */
    static LauncherPalette of(Bitmap image,int fallbackAccent){
        try{
            int width=image.getWidth(),height=image.getHeight(),step=WallpaperColors.sampleSize(width,height);
            return colorsOf(step>1?Bitmap.createScaledBitmap(image,Math.max(1,width/step),Math.max(1,height/step),true):image,fallbackAccent);
        }catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Photo colours unavailable",e);return null;}
    }
    /** The colours of a saved photo, decoded with inSampleSize (never at full size); null when it cannot be read. Any thread. */
    static LauncherPalette fromFile(java.io.File file,int fallbackAccent){
        try{
            BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(file.getPath(),bounds);
            if(bounds.outWidth<=0||bounds.outHeight<=0)return null;
            BitmapFactory.Options small=new BitmapFactory.Options();small.inSampleSize=WallpaperColors.sampleSize(bounds.outWidth,bounds.outHeight);
            Bitmap image=BitmapFactory.decodeFile(file.getPath(),small);
            return image==null?null:colorsOf(image,fallbackAccent);
        }catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Photo colours unavailable",e);return null;}
    }
    private static LauncherPalette colorsOf(Bitmap small,int fallbackAccent){
        int width=small.getWidth(),height=small.getHeight();int[] pixels=new int[width*height];
        small.getPixels(pixels,0,width,0,0,width,height);
        return WallpaperColors.fromWallpaper(pixels,width,height,fallbackAccent);
    }

    /**
     * A palette is being computed from the saved file; failed: the last compute gave no palette (the file could not be
     * read, or its colours failed the contrast rules). A failed compute is tried again only on a tap on the Dari foto row
     * or the next visit to Tampilan, so a file that cannot be read is not read on every redraw.
     */
    private boolean computing,failed;
    boolean computing(){return computing;}
    boolean failed(){return failed;}
    /**
     * WARNA shows: a saved photo without a photo palette gets one now, on the documents thread, with the accent in use as
     * the fallback. visit: Tampilan was just opened, not drawn again in place, so a failed compute is tried again. Saved on
     * the main thread unless a new photo's palette came first. Dari foto in use takes it through the recolor guards;
     * otherwise only the Dari foto row changes, in place.
     */
    void ensure(boolean visit){
        if(computing||!activity.photoSaved||LauncherPalette.photo()!=null||failed&&!visit)return;
        failed=false;computing=true;
        final java.io.File file=activity.wallpapers.photoFile();final int fallback=accent();
        try{
            activity.documents.execute(()->{
                final LauncherPalette found=fromFile(file,fallback);
                activity.runOnUiThread(()->{
                    computing=false;
                    if(activity.isFinishing()||activity.isDestroyed()||activity.startupFailed)return;
                    if(found!=null&&LauncherPalette.photo()==null){save(activity.prefs,found);if(recolors()){activity.wallpapers.recolor();return;}load();}
                    failed=LauncherPalette.photo()==null;
                    if(failed)android.util.Log.w("DotLauncher","Photo colours could not be computed from the saved photo");
                    activity.settingsScreen.photoRowChanged();
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException e){computing=false;}
    }
    /** A tap on the Dari foto row after a failed compute: computed again now. */
    void retry(){if(failed&&!computing){ensure(true);activity.settingsScreen.photoRowChanged();}}
}
