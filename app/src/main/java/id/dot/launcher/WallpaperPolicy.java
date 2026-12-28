package id.dot.launcher;

/** Pure geometry and limits for the in-app wallpaper. No Android dependencies. */
final class WallpaperPolicy {
    static final int MAX_DIM=80,DEFAULT_DIM=45;
    private WallpaperPolicy(){}
    /** Latar (pref backdrop_mode): the theme colour, the generated sky or the picked photo. Stored, so only append. */
    static final int BACKDROP_THEME=0,BACKDROP_SKY=1,BACKDROP_PHOTO=2;
    /** Indonesian, shown through Lang.t. */
    static final String[] BACKDROP_NAMES={Lang.key("Warna tema"),Lang.key("Langit"),Lang.key("Foto saya")};
    /** The Latar segments: short enough for three to fit at large font scales. TalkBack still reads BACKDROP_NAMES. Shown through Lang.t. */
    static final String[] BACKDROP_LABELS={Lang.key("Warna"),Lang.key("Langit"),Lang.key("Foto")};
    /**
     * Without a saved choice: the photo when one was picked, else the sky on a space palette, else the theme colour.
     * That is what Dot showed before the setting existed.
     */
    static int backdrop(int saved,boolean photoSaved,int palette){
        if(saved>=BACKDROP_THEME&&saved<=BACKDROP_PHOTO)return saved;
        return photoSaved?BACKDROP_PHOTO:LauncherPalette.cosmic(palette)?BACKDROP_SKY:BACKDROP_THEME;
    }
    /**
     * What a Latar mode shows, as a Latar value. Foto saya shows its photo once it is loaded; while it is not (still
     * decoding, missing or undecodable) a space palette shows its sky and the others the theme colour, as Dot showed
     * before the setting existed.
     */
    static int shown(int mode,boolean photoLoaded,int palette){
        if(mode==BACKDROP_PHOTO)return photoLoaded?BACKDROP_PHOTO:LauncherPalette.cosmic(palette)?BACKDROP_SKY:BACKDROP_THEME;
        return mode==BACKDROP_SKY?BACKDROP_SKY:BACKDROP_THEME;
    }
    /** Whether a screen shows the backdrop (shown) through it: Home any image; the Drawer the sky, and the photo with Tampilkan di Drawer. */
    static boolean throughLayers(int shown,boolean drawer,boolean photoInDrawer){
        return shown!=BACKDROP_THEME&&(!drawer||shown!=BACKDROP_PHOTO||photoInDrawer);
    }
    /** The backdrop is drawn slightly enlarged so it can shift without showing an edge. */
    static final float PARALLAX_ZOOM=1.06f,PARALLAX_FACTOR=.25f;
    static float parallaxLimit(int heightPx,float zoom){return Math.max(0,heightPx*(zoom-1)/2f);}
    /** Backdrop shift for a screen translation: same direction, slower, never past the overscan. */
    static float parallax(float translationPx,int heightPx,float zoom){
        float limit=parallaxLimit(heightPx,zoom);return Math.max(-limit,Math.min(limit,translationPx*PARALLAX_FACTOR));
    }
    static int clampDim(int percent){return Math.max(0,Math.min(MAX_DIM,percent));}
    static int alpha(int percent){return clampDim(percent)*255/100;}
    /** Center-crop region {x,y,w,h} of the source that has the destination's aspect ratio. */
    static int[] cropRect(int srcW,int srcH,int dstW,int dstH){
        if(srcW<=0||srcH<=0||dstW<=0||dstH<=0)return new int[]{0,0,Math.max(1,srcW),Math.max(1,srcH)};
        int w,h;
        if((long)srcW*dstH>(long)srcH*dstW){h=srcH;w=(int)Math.max(1,Math.min(srcW,Math.round(srcH*(double)dstW/dstH)));}
        else{w=srcW;h=(int)Math.max(1,Math.min(srcH,Math.round(srcW*(double)dstH/dstW)));}
        return new int[]{(srcW-w)/2,(srcH-h)/2,w,h};
    }
    /** Largest power of two that still leaves the cropped region at least as big as the target. */
    static int sampleSize(int srcW,int srcH,int dstW,int dstH){
        int[] crop=cropRect(srcW,srcH,dstW,dstH);int s=1;
        // The whole image is decoded, so very wide sources are also capped at four screens of pixels.
        while(s<64&&(crop[2]/(s*2)>=dstW&&crop[3]/(s*2)>=dstH||(long)(srcW/s)*(srcH/s)>4L*dstW*dstH))s*=2;
        return s;
    }
}
