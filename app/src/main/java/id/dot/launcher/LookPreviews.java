package id.dot.launcher;

import android.graphics.*;
import android.view.*;
import android.widget.*;

/**
 * Live previews of the look in effect, in Settings only: TAMPILAN SEKARANG at the top of Tampilan (a mini Home drawn by
 * PackPreview, with a one-line summary) and the Dock strip in Home & Dock (DockPreview). For Foto saya they show a
 * thumbnail of the loaded photo, for Langit one of the sky in use. Thumbnails are made on the loader thread, kept per
 * source image while Settings is open and released when it closes; nothing here decodes a photo or paints a sky.
 */
final class LookPreviews extends Ui {
    LookPreviews(MainActivity activity){super(activity);}
    /** TAMPILAN SEKARANG's preview and the Dock strip's height, in dp. */
    static final int LOOK_W=120,LOOK_H=210,STRIP_H=112;
    /** How far the band may sit from the Dock's place, as a fraction of the image's height, before it is cut again. */
    private static final float BAND_SLACK=.002f;
    /**
     * The thumbnails of one backdrop image: TAMPILAN SEKARANG's, the Dock strip's band, and that band blurred for the
     * glass; centre is where the band was cut around, as a fraction of the image's height.
     */
    private static final class Thumbs {
        final Bitmap look,band,blur;final float centre;
        Thumbs(Bitmap look,Bitmap band,Bitmap blur,float centre){this.look=look;this.band=band;this.blur=blur;this.centre=centre;}
    }
    /** By source image while Settings is open; an image Wallpapers lets go takes its thumbnails with it. Main thread only. */
    private final java.util.WeakHashMap<Bitmap,Thumbs> thumbs=new java.util.WeakHashMap<>();
    private final java.util.Set<Bitmap> making=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<Bitmap,Boolean>());
    /** Counts Settings visits (release), so thumbnails made for an earlier visit are not kept. The loader reads it. */
    private volatile int visit;
    /** TAMPILAN SEKARANG's preview and the Dock strip while they are on screen. */
    private PackPreview look;private DockPreview dock;

    /** Leaving Settings: the thumbnails and the previews go. */
    void release(){thumbs.clear();making.clear();look=null;dock=null;visit++;}
    private boolean greyIcons(){return activity.themeMode==LauncherPalette.MONO&&activity.monoIcons;}

    /** TAMPILAN SEKARANG: the look in effect as a mini Home, and what it is made of. Every change on Tampilan draws it again. */
    void card(LinearLayout body){
        LinearLayout group=settingsCard(body,Lang.t("TAMPILAN SEKARANG"));
        int clock=activity.homeScreen.clockStyle();
        Look now=Look.current(activity.themeMode,clock,activity.wallpapers.shown(),activity.decor(),activity.dockGlass,activity.dockTransparency);
        final PackPreview drawn=new PackPreview(now,activity.getResources().getDisplayMetrics().density,android.text.format.DateFormat.is24HourFormat(activity));
        drawn.setDim(activity.wallpaperDim);drawn.setGreyIcons(greyIcons());
        View preview=new View(activity);preview.setBackground(drawn);preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        // The clock advances with the pack previews' minute tick.
        activity.themePacks.keepTime(preview);
        preview.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            @Override public void onViewAttachedToWindow(View v){}
            @Override public void onViewDetachedFromWindow(View v){if(look==drawn)look=null;}
        });
        look=drawn;
        LinearLayout row=horizontal();row.setPadding(0,dp(8),0,dp(4));
        row.addView(preview,lp(LOOK_W,LOOK_H));
        TextView summary=text(wrapAtDots(Look.summary(activity.themeMode,activity.backdropMode(),activity.decor(),activity.motionStyle,clock)),14,WHITE,false);
        summary.setLineSpacing(dp(4),1f);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(0,WRAP,1);sp.leftMargin=dp(16);row.addView(summary,sp);
        group.addView(row,lp(MATCH,WRAP));
        showBackdrop();
    }
    /** The summary keeps each part on one line ("Jam Fase bulan"): its spaces do not break, only the one after each dot does. */
    private static String wrapAtDots(String line){
        StringBuilder b=new StringBuilder(line.length());
        for(String part:line.split(" · ")){if(b.length()>0)b.append("\u00A0· ");b.append(part.replace(' ','\u00A0'));}
        return b.toString();
    }
    /** Kegelapan moved: the preview's photo darkens with it. */
    void setDim(int percent){if(look!=null)look.setDim(percent);}
    /** Ikon monokrom changed. */
    void iconsChanged(){if(look!=null)look.setGreyIcons(greyIcons());}

    /** The Dock strip at the top of the DOCK card, in the look in effect. The caller moves it with the slider and the toggles. */
    DockPreview dockStrip(LinearLayout group){
        final DockPreview drawn=new DockPreview(palette(),activity.getResources().getDisplayMetrics().density,activity.getResources().getConfiguration().screenWidthDp,cosmicDecor(),greyIcons());
        drawn.setSlots(activity.dockBar.visibleSlots());drawn.setTransparency(activity.dockTransparency);drawn.setGlass(activity.dockGlass);drawn.setLabels(activity.dockLabels);drawn.setButton(DrawerAccess.button(activity.drawerAccess));
        final View strip=new View(activity);strip.setBackground(drawn);
        // TalkBack hears what the strip shows; every setter describes it again, in place.
        drawn.onChange=()->strip.setContentDescription(Look.dockDescription(drawn.slots(),drawn.button(),drawn.transparency(),drawn.glass(),drawn.labels()));drawn.onChange.run();
        strip.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            @Override public void onViewAttachedToWindow(View v){}
            @Override public void onViewDetachedFromWindow(View v){if(dock==drawn)dock=null;}
        });
        dock=drawn;
        LinearLayout.LayoutParams sp=lp(MATCH,STRIP_H);sp.topMargin=dp(8);sp.bottomMargin=dp(4);group.addView(strip,sp);
        showBackdrop();
        return drawn;
    }

    /** The backdrop changed while Settings is open (a photo decoded, a sky painted): the previews on screen take its thumbnails. */
    void backdropChanged(){if(activity.settingsOpen)showBackdrop();}
    /** Search bar Home or Label ikon Dock moved Home's Dock: the strip's band follows it. */
    void dockMoved(){if(dock!=null)showBackdrop();}
    /**
     * The previews show the image the backdrop shows now: its thumbnails once made, the surface colour until then. A band
     * cut around another place than where the Dock sits now is cut again.
     */
    private void showBackdrop(){
        if(look==null&&dock==null)return;
        Bitmap source=activity.wallpapers.previewImage();
        if(source==null){if(dock!=null)dock.setBackdrop(null,null,0);return;}
        Thumbs made=thumbs.get(source);float centre=dockCentre(source);
        if(made!=null)show(made);
        if(made==null||dock!=null&&Math.abs(made.centre-centre)>BAND_SLACK)make(source,centre);
    }
    /**
     * Where the middle of Home's Dock falls on source, as a fraction of its height: from the Dock as Home last laid it out,
     * else from Home's layout rules (DockLayout.centreAboveBottom) over the navigation bar. The backdrop centre-crops the
     * image to the screen and zooms it around the middle for parallax (WallpaperDrawable), and the same is done here.
     */
    private float dockCentre(Bitmap source){
        View host=activity.screenHost;int w=host==null?0:host.getWidth(),h=host==null?0:host.getHeight();
        if(w<=0||h<=0||source.getHeight()<=0)return .86f;
        float y=measuredDock();
        if(y<0)y=activity.dockVertical?h/2f:h-barsBottom()-dp(DockLayout.centreAboveBottom(activity.homeSearchEnabled,activity.dockLabels));
        float onImage=h/2f+(y-h/2f)/activity.wallpapers.parallaxZoom();
        int[] crop=WallpaperPolicy.cropRect(source.getWidth(),source.getHeight(),w,h);
        return Math.max(0f,Math.min(1f,(crop[1]+onImage*crop[3]/h)/source.getHeight()));
    }
    /** The middle of Home's Dock in screenHost's coordinates as Home was last laid out; -1 when Home was rebuilt or never laid out since. */
    private float measuredDock(){
        View dockView=activity.dock,home=activity.homeRoot;
        if(dockView==null||home==null||dockView.getHeight()==0||home.getHeight()==0)return -1;
        float y=dockView.getHeight()/2f;View v=dockView;
        while(v!=home){y+=v.getTop();if(!(v.getParent() instanceof View))return -1;v=(View)v.getParent();}
        return y+home.getTop();
    }
    /** The navigation bar's height at the bottom (the system bars' bottom inset), in pixels. */
    private int barsBottom(){
        WindowInsets insets=activity.screenHost.getRootWindowInsets();
        if(insets==null)return 0;
        if(android.os.Build.VERSION.SDK_INT>=30)return insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()).bottom;
        return insets.getSystemWindowInsetBottom();
    }
    private void show(Thumbs made){
        int shown=activity.wallpapers.shown();
        if(look!=null&&look.look.backdrop==shown)look.setBackdrop(made.look);
        if(dock!=null)dock.setBackdrop(made.band,made.blur,shown==WallpaperPolicy.BACKDROP_PHOTO?activity.wallpaperDim:0);
    }
    /** Makes source's thumbnails on the loader thread, once per source and Dock place for this Settings visit. */
    private void make(final Bitmap source,final float centre){
        if(!making.add(source))return;
        final int asked=visit,lookW=dp(LOOK_W),lookH=dp(LOOK_H),bandW=stripWidth(),bandH=dp(STRIP_H);
        try{
            activity.loader.execute(()->{
                if(asked!=visit)return;
                final Thumbs made=thumbnails(source,lookW,lookH,bandW,bandH,centre);
                activity.runOnUiThread(()->{
                    // Settings closed meanwhile: not kept.
                    if(asked!=visit||activity.isDestroyed())return;
                    making.remove(source);
                    if(made==null)return;
                    thumbs.put(source,made);
                    if(activity.wallpapers.previewImage()==source)show(made);
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException e){making.remove(source);}
    }
    /** The strip's width in pixels: the screen less the Settings page's and the card's side padding (18 and 16 dp). */
    private int stripWidth(){return Math.max(1,dp(activity.getResources().getConfiguration().screenWidthDp-68));}

    /** source's three thumbnails, the band cut around centre (a fraction of the height), or null when they cannot be made. Any thread. */
    private static Thumbs thumbnails(Bitmap source,int lookW,int lookH,int bandW,int bandH,float centre){
        try{
            int width=source.getWidth(),height=source.getHeight();
            // TAMPILAN SEKARANG: the middle of the image at the preview's shape, as Home centre-crops it.
            int[] crop=WallpaperPolicy.cropRect(width,height,lookW,lookH);
            Bitmap look=scaled(source,new Rect(crop[0],crop[1],crop[0]+crop[2],crop[1]+crop[3]),lookW,lookH);
            // The Dock strip: the full width, in a band around where the Dock sits on Home.
            int bandHeight=Math.max(1,Math.min(height,Math.round(width*(float)bandH/bandW)));
            int top=Math.max(0,Math.min(height-bandHeight,Math.round(height*centre-bandHeight/2f)));
            Bitmap band=scaled(source,new Rect(0,top,width,top+bandHeight),bandW,bandH);
            return new Thumbs(look,band,Wallpapers.blurredCopy(band),centre);
        }catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Preview thumbnail unavailable",e);return null;}
    }
    /** The region from of source at width x height, halved step by step first so stars and fine detail average out. Any thread. */
    private static Bitmap scaled(Bitmap source,Rect from,int width,int height){
        Paint filter=new Paint(Paint.FILTER_BITMAP_FLAG);
        Bitmap image=source;Rect region=new Rect(from);
        while(region.width()>=width*2&&region.height()>=height*2){
            Bitmap half=Bitmap.createBitmap(Math.max(1,region.width()/2),Math.max(1,region.height()/2),Bitmap.Config.ARGB_8888);
            new Canvas(half).drawBitmap(image,region,new Rect(0,0,half.getWidth(),half.getHeight()),filter);
            image=half;region.set(0,0,half.getWidth(),half.getHeight());
        }
        Bitmap out=Bitmap.createBitmap(Math.max(1,width),Math.max(1,height),Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(image,region,new Rect(0,0,out.getWidth(),out.getHeight()),filter);
        return out;
    }
}
