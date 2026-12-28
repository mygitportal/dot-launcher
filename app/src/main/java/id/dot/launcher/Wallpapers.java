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
    /** The zoom the backdrop gets for parallax now; LookPreviews maps the Dock onto the photo with it. */
    float parallaxZoom(){return activity.parallaxEnabled&&activity.motionEnabled()?WallpaperPolicy.PARALLAX_ZOOM:1f;}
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
    /** The one generated sky and its blur, for the key skies.installed() names; SkyRequests decides when one is painted. */
    private Bitmap spaceSky,spaceBlur;
    private final SkyRequests skies=new SkyRequests();
    /** The key of the palette's sky, in its colours now, at the screen's portrait size. */
    private long skyKeyNow(){
        android.util.DisplayMetrics m=activity.getResources().getDisplayMetrics();
        return SkyRequests.key(activity.themeMode,LauncherPalette.colorsVersion(activity.themeMode),Math.min(m.widthPixels,m.heightPixels),Math.max(m.widthPixels,m.heightPixels));
    }
    /**
     * What the backdrop shows now (WallpaperPolicy.shown): Foto saya's photo once it is loaded, else a space palette's sky
     * or the theme colour. A sky that could not be painted shows the theme colour.
     */
    int shown(){
        int shown=WallpaperPolicy.shown(activity.backdropMode(),activity.wallpaperBitmap!=null,activity.themeMode);
        return shown==WallpaperPolicy.BACKDROP_SKY&&skies.failed(skyKeyNow())?WallpaperPolicy.BACKDROP_THEME:shown;
    }
    /** The backdrop shown now: the loaded photo, the sky (Langit, or Foto saya on a space palette until its photo is loaded), or none. */
    private Bitmap backdropBitmap(){
        int shown=shown();
        return shown==WallpaperPolicy.BACKDROP_PHOTO?activity.wallpaperBitmap:shown==WallpaperPolicy.BACKDROP_SKY?sky():null;
    }
    /** Latar shows a photo or a sky now, so glass has something to blur. Paints nothing: Settings asks. */
    boolean showsBackdrop(){return shown()!=WallpaperPolicy.BACKDROP_THEME;}
    /**
     * The image the backdrop shows now, for the Settings previews (LookPreviews): the loaded photo, or the installed sky in
     * the colours in effect; null for the theme colour and for a sky not painted yet. Paints nothing.
     */
    Bitmap previewImage(){
        int shown=shown();
        if(shown==WallpaperPolicy.BACKDROP_PHOTO)return activity.wallpaperBitmap;
        return shown==WallpaperPolicy.BACKDROP_SKY&&spaceSky!=null&&skies.installed()==skyKeyNow()?spaceSky:null;
    }
    private Bitmap blurOf(Bitmap shown){return shown==null?null:shown==activity.wallpaperBitmap?wallpaperBlur:shown==spaceSky?spaceBlur:null;}
    /** The dim slider darkens the photo only. */
    private int dimOf(Bitmap shown){return shown!=null&&shown==activity.wallpaperBitmap?activity.wallpaperDim:0;}
    /**
     * The palette's sky at the screen's portrait size, for a screen that shows it now. A sky that is not ready is painted
     * here on the main thread, as Dot always did, so Home never shows the theme colour or another palette's sky in its
     * place; a head start (requestSky) usually has it ready. null after a failed paint, until the palette changes or Dot
     * resumes. Only one sky and its blur are kept.
     */
    private Bitmap sky(){
        android.util.DisplayMetrics m=activity.getResources().getDisplayMetrics();
        int width=Math.min(m.widthPixels,m.heightPixels),height=Math.max(m.widthPixels,m.heightPixels),palette=activity.themeMode;
        long key=SkyRequests.key(palette,LauncherPalette.colorsVersion(palette),width,height);
        int action=skies.show(key);
        if(action==SkyRequests.SHOW)return spaceSky;
        if(action==SkyRequests.FAILED)return null;
        dropSky();
        Bitmap[] made=paintSky(width,height,m.density,SkyStyle.forPalette(palette),LauncherPalette.get(palette).surface);
        skies.painted(key,made!=null);
        if(made!=null){spaceSky=made[0];spaceBlur=made[1];}
        return spaceSky;
    }
    /**
     * A head start while no screen shows the sky yet (Settings is open): it is painted on the loader thread and installed
     * only if SkyRequests.landed agrees. Otherwise the screen that shows the sky paints it.
     */
    private void requestSky(){
        android.util.DisplayMetrics m=activity.getResources().getDisplayMetrics();
        final int width=Math.min(m.widthPixels,m.heightPixels),height=Math.max(m.widthPixels,m.heightPixels),palette=activity.themeMode;
        final float density=m.density;final long key=SkyRequests.key(palette,LauncherPalette.colorsVersion(palette),width,height);
        final int number=skies.headStart(key);
        if(number==0)return;
        // The colours are read here, so the sky painted is the one the key names even if Dari foto changes meanwhile.
        final SkyStyle style=SkyStyle.forPalette(palette);final int surface=LauncherPalette.get(palette).surface;
        try{
            activity.loader.execute(()->{
                if(!skies.running(number))return;
                final Bitmap[] made=paintSky(width,height,density,style,surface);
                activity.runOnUiThread(()->{
                    boolean usable=made!=null&&!activity.isFinishing()&&!activity.isDestroyed()&&!activity.startupFailed;
                    if(!skies.landed(number,key,usable,skyKeyNow(),shown()==WallpaperPolicy.BACKDROP_SKY))return;
                    dropSky();spaceSky=made[0];spaceBlur=made[1];refreshWallpaperUi(false);
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException e){skies.cancel();}
    }
    /** The sky and its blur (null when the blur failed), or null when the sky cannot be painted. Any thread. */
    private static Bitmap[] paintSky(int width,int height,float density,SkyStyle style,int surface){
        Bitmap sky=null,blur=null;
        try{sky=SpaceBackdrop.create(width,height,density,style,surface);blur=blurredCopy(sky);}
        catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Sky backdrop unavailable",e);}
        return sky==null?null:new Bitmap[]{sky,blur};
    }
    private void dropSky(){Bitmap gone=spaceSky;spaceSky=null;spaceBlur=null;forget(gone);}
    /** activity.backdrop lets go of a bitmap that is no longer kept; the next image shown gets a new drawable. */
    private void forget(Bitmap gone){if(gone!=null&&activity.backdrop!=null&&activity.backdrop.bitmap()==gone)activity.backdrop=null;}
    /** Leaving Foto saya: the decoded photo, its blur and the drawable that showed it go. The file stays for Foto saya. */
    private void dropPhoto(){Bitmap gone=activity.wallpaperBitmap;activity.wallpaperBitmap=null;wallpaperBlur=null;forget(gone);}
    /** The sky no longer shows: none is kept or painted. One that failed is tried again only after a palette change or a resume. */
    private void releaseSky(){skies.release();dropSky();}
    /**
     * After a change of palette, Latar or the photo. Foto saya decodes its photo and any other Latar lets it go. The
     * attached screen follows at once (one that shows the sky paints it now); while none shows the sky yet, as in
     * Settings, it gets a head start on the loader thread.
     */
    void lookChanged(){
        if(activity.backdropMode()!=WallpaperPolicy.BACKDROP_PHOTO)dropPhoto();
        else if(activity.wallpaperBitmap==null)loadWallpaperAsync();
        skies.paletteNow(activity.themeMode);
        applyBackdrop(activity.root);
        if(shown()==WallpaperPolicy.BACKDROP_SKY)requestSky();else releaseSky();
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
    /** The only refresh ever posted: it retries every 500 ms while a Dock drag runs, or while typing holds back new colours. */
    private final Runnable deferredRefresh=()->refreshWallpaperUi(false);
    /** A drag held back a refresh that has not run yet, and whether that refresh also redraws Tampilan or Jam, or every screen in new colours. */
    private boolean refreshOwed,settingsOwed,colorsOwed;
    private void refreshWallpaperUi(boolean settings){refreshWallpaperUi(settings,false);}
    /** Typing in the Drawer search: the Drawer shows and its field has focus. */
    private boolean drawerTyping(){return activity.drawer&&activity.search!=null&&activity.search.hasFocus();}
    /**
     * What holds Dari foto's new colours back: a Dock drag, typing in the Drawer search, or the Settings hub's search
     * field in focus. Until none does, the old colours stay in effect everywhere: the palette, the backdrop, the sky, the
     * bars and every screen.
     */
    private boolean recolorHeld(){return activity.activeDockDrag!=null||drawerTyping()||activity.settingsScreen.hubTyping();}
    /**
     * Rebuilds only what shows the backdrop, and never under a drag or a search being typed. settings: Tampilan and Jam
     * show the photo, so a new photo redraws them; a new sky does not. colors: Dari foto in use has new colours in its
     * pref. They are taken here (the palette, then the backdrop, the sky and the bars through lookChanged) together with
     * the rebuild of Home, the Drawer and any Settings page, once recolorHeld() is false: retried every 500 ms, and taken
     * by the next screen shown (beforeScreen).
     */
    private void refreshWallpaperUi(boolean settings,boolean colors){
        activity.mainHandler.removeCallbacks(deferredRefresh);settings|=settingsOwed;colors|=colorsOwed;refreshOwed=false;settingsOwed=false;colorsOwed=false;
        if(activity.isFinishing()||activity.isDestroyed()||activity.startupFailed)return;
        if(activity.activeDockDrag!=null||colors&&recolorHeld()){refreshOwed=true;settingsOwed=settings;colorsOwed=colors;activity.mainHandler.postDelayed(deferredRefresh,500);return;}
        if(colors){activity.photoPalette.load();lookChanged();}
        applyBackdrop(activity.root);
        boolean typing=drawerTyping();
        // The Drawer has no glass: it needs a rebuild only when it starts or stops showing the backdrop, or for new colours.
        // Nothing is painted here, as this may run under Settings: the Drawer paints a sky that is not ready when it is shown.
        boolean drawerChanges=activity.drawerRoot!=null&&(colors||transparent(activity.drawerRoot)!=WallpaperPolicy.throughLayers(shown(),true,activity.wallpaperInDrawer));
        if(drawerChanges&&!typing)activity.invalidateDrawer();else if(drawerChanges)activity.drawerWallpaperStale=true;
        activity.invalidateHome();
        // The Settings previews take a new photo or sky in place.
        if(activity.settingsOpen){if(colors||settings&&(activity.settingsPage==3||activity.settingsPage==6))activity.settingsScreen.redisplaySettings();activity.lookPreviews.backdropChanged();}
        else if(!activity.drawer)activity.homeScreen.showHomeContent();
        else if(drawerChanges&&!typing)activity.drawerScreen.showDrawerContent(false);
    }
    /**
     * Home, the Drawer or a Settings page is about to be built or shown. New colours held back only by the search field of
     * the screen being left are taken now, so the next screen is built and drawn in them in the same step. A drag still
     * holds them, so does typing in a Drawer that is shown again, and a Drawer prebuilt out of sight takes nothing.
     */
    void beforeScreen(boolean drawerNext){
        if(!colorsOwed||activity.activeDockDrag!=null||activity.prebuilding||drawerNext&&drawerTyping())return;
        activity.mainHandler.removeCallbacks(deferredRefresh);refreshOwed=false;settingsOwed=false;colorsOwed=false;
        activity.photoPalette.load();lookChanged();activity.invalidateBoth();
    }
    /** onPause and onDestroy: nothing stays posted. A refresh still owed waits for the next resume. */
    void cancelDeferredRefresh(){activity.mainHandler.removeCallbacks(deferredRefresh);}
    /** onResume: onPause ended any drag, so a refresh it held back runs now; a sky that could not be painted is tried once more. */
    void resumeDeferredRefresh(){
        if(skies.resumed()&&shown()==WallpaperPolicy.BACKDROP_SKY)refreshOwed=true;
        if(refreshOwed)refreshWallpaperUi(false);
    }
    /** Counts changes of the photo file (picked, removed), so a decode of an older file is dropped when it comes back. */
    private int photoGeneration;
    /** The generation being decoded on the loader thread (-1: none), so one file is not decoded twice at once. */
    private int loadingPhoto=-1;
    /** Foto saya's photo is being decoded now (Settings search waits for the rows that come with it). */
    boolean photoLoading(){return loadingPhoto>=0;}
    /** Decodes the saved photo on the loader thread, only while Latar is Foto saya; it replaces the sky or colour shown meanwhile. */
    void loadWallpaperAsync(){
        final java.io.File file=photoFile();
        if(!file.exists()||activity.backdropMode()!=WallpaperPolicy.BACKDROP_PHOTO||loadingPhoto==photoGeneration)return;
        final int generation=photoGeneration;loadingPhoto=generation;
        try{
            activity.loader.execute(()->{
                Bitmap loaded=null,soft=null;
                try{loaded=android.graphics.BitmapFactory.decodeFile(file.getPath());if(loaded!=null)soft=blurredCopy(loaded);}catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Wallpaper unavailable",e);}
                final Bitmap result=loaded,blur=soft;
                activity.runOnUiThread(()->{
                    if(loadingPhoto==generation)loadingPhoto=-1;
                    // A newer file, or a Latar other than Foto saya, came meanwhile: nothing is kept.
                    if(result==null||generation!=photoGeneration||activity.backdropMode()!=WallpaperPolicy.BACKDROP_PHOTO||activity.isFinishing()||activity.isDestroyed()||activity.startupFailed)return;
                    Bitmap old=activity.wallpaperBitmap;activity.wallpaperBitmap=result;wallpaperBlur=blur;forget(old);
                    refreshWallpaperUi(true);
                    // The sky shown while the photo loaded is let go.
                    if(shown()!=WallpaperPolicy.BACKDROP_SKY)releaseSky();
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException e){loadingPhoto=-1;}
    }
    /**
     * Latar choices made in this process: a Latar segment, a pack applied or undone, the photo removed, a restore. A photo
     * still being processed switches Latar to Foto saya only if none was made since its pick started (pickStamp). Static,
     * as the pick may end in an activity created meanwhile (a rotation).
     */
    private static int latarChanges,pickStamp=-1;
    /** Every write of the Latar pref outside a pick calls this. */
    static void latarChanged(){latarChanges++;}
    void pickWallpaper(){
        pickStamp=latarChanges;
        try{activity.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),REQ_WALLPAPER);}
        catch(RuntimeException e){toast(Lang.t("Pemilih gambar tidak tersedia."));}
    }
    /** The photo goes, and so does the saved Latar: the derived default applies again (the sky on a space palette). Dari foto keeps its palette. */
    void removeWallpaper(){
        photoFile().delete();activity.photoSaved=photoFile().exists();photoGeneration++;dropPhoto();
        activity.savedBackdrop=-1;activity.prefs.edit().remove("backdrop_mode").apply();latarChanged();
        lookChanged();refreshWallpaperUi(true);toast(Lang.t("Wallpaper dihapus"));
    }
    /**
     * Reads the picked image off the main thread, crops it to the screen shape and keeps a private copy. Sets Foto saya
     * unless another Latar was chosen while the pick ran; the photo then waits for Foto saya.
     */
    void setWallpaper(Uri uri){
        // A pick started before the process was recreated counts from now.
        final int stamp=pickStamp>=0?pickStamp:latarChanges;
        final android.util.DisplayMetrics metrics=activity.getResources().getDisplayMetrics();
        final int shortSide=Math.min(metrics.widthPixels,metrics.heightPixels),longSide=Math.max(metrics.widthPixels,metrics.heightPixels);
        // A photo without a vivid colour of its own gets the accent in use.
        final int fallback=accent();
        toast(Lang.t("Memproses gambar…"));
        activity.documents.execute(()->{
            Bitmap result=null,soft=null;LauncherPalette colors=null;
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
                result=cropped;
                // The colours come before the blur, so a blur that fails cannot leave the previous photo's palette in place.
                // The photo in memory first, else the file just written; when both fail the previous palette stays.
                colors=PhotoPalette.of(cropped,fallback);
                if(colors==null)colors=PhotoPalette.fromFile(photoFile(),fallback);
                if(colors==null)android.util.Log.w("DotLauncher","Photo colours unavailable for the new photo; the previous photo palette stays");
                soft=blurredCopy(cropped);
            }catch(Exception|OutOfMemoryError e){android.util.Log.w("DotLauncher","Wallpaper failed",e);}
            final Bitmap saved=result,blur=soft;final LauncherPalette found=colors;
            activity.runOnUiThread(()->{
                // Foto saya only if no Latar was chosen since the pick started. Saved first, so an activity created
                // meanwhile, and the next start, open on it too; so are the photo's colours, for Dari foto.
                boolean choose=saved!=null&&latarChanges==stamp;
                if(choose)activity.prefs.edit().putInt("backdrop_mode",WallpaperPolicy.BACKDROP_PHOTO).apply();
                if(saved!=null&&found!=null)PhotoPalette.save(activity.prefs,found);
                if(activity.isDestroyed()){
                    // Rotated while processing: let the current screen pick up the new file.
                    MainActivity now=latest==null?null:latest.get();
                    if(saved!=null&&now!=null&&now!=activity&&!now.isDestroyed()&&!now.startupFailed)now.wallpapers.photoReplaced(choose);
                    return;
                }
                if(activity.isFinishing()||activity.startupFailed)return;
                if(saved==null){toast(Lang.t("Gambar tidak bisa dipakai. Coba gambar lain."));return;}
                photoGeneration++;activity.photoSaved=true;
                if(choose)activity.savedBackdrop=WallpaperPolicy.BACKDROP_PHOTO;
                // Decoded pixels are kept only for Foto saya; otherwise the file waits for it.
                boolean shows=activity.backdropMode()==WallpaperPolicy.BACKDROP_PHOTO;
                Bitmap old=activity.wallpaperBitmap;activity.wallpaperBitmap=shows?saved:null;wallpaperBlur=shows?blur:null;forget(old);
                // Dari foto in use takes the new colours, and the new photo with them, in one step once nothing holds them
                // back; with another palette the photo palette changes out of sight and the photo shows at once.
                if(activity.photoPalette.recolors())refreshWallpaperUi(true,true);
                else{activity.photoPalette.load();lookChanged();refreshWallpaperUi(true,false);}
                toast(shows?Lang.t("Wallpaper dipasang"):Lang.t("Foto disimpan untuk Foto saya"));
            });
        });
    }
    /** A pick that ended in an earlier activity (rotated meanwhile) saved a new file: Foto saya if chosen, and the file is decoded for it. */
    void photoReplaced(boolean choose){
        photoGeneration++;activity.photoSaved=photoFile().exists();
        if(choose&&activity.photoSaved)activity.savedBackdrop=WallpaperPolicy.BACKDROP_PHOTO;
        // The photo on screen, if any, stays until the new one is decoded. Dari foto in use takes the new colours in one step.
        loadWallpaperAsync();
        if(activity.photoPalette.recolors())refreshWallpaperUi(false,true);
        else{activity.photoPalette.load();lookChanged();}
    }
    /** Dari foto got new colours in its pref while it is the palette: every screen is built again in them, now or once nothing holds them back. */
    void recolor(){refreshWallpaperUi(false,true);}
    /** Small blurred copy used behind glass panels, and behind the Dock strip's glass. Built once per backdrop on a background thread. */
    static Bitmap blurredCopy(Bitmap source){
        int w=Math.max(1,source.getWidth()/8),h=Math.max(1,source.getHeight()/8);
        Bitmap small=Bitmap.createScaledBitmap(source,w,h,true);int[] pixels=new int[w*h];small.getPixels(pixels,0,w,0,0,w,h);
        BoxBlur.blur(pixels,w,h,3);return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
    }
    private Bitmap wallpaperBlur;
}
