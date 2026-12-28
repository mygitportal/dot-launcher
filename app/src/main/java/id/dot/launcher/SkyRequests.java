package id.dot.launcher;

/**
 * The bookkeeping of Wallpapers' one generated sky, without the bitmaps, so the JVM tests can run it. A key names a
 * palette, the version of its colours (LauncherPalette.colorsVersion: Dari foto's change with its photo, the fixed
 * palettes' never do) and a portrait size, so new photo colours are another sky. A screen that shows the sky uses the
 * installed one or has it painted on the spot (show);
 * while no screen shows it, as in Settings, the loader thread gets a head start (headStart, landed). A head start is
 * installed only while it is the live request, for the palette and size in effect, while the sky still shows, and never
 * over a newer sky. A synchronous paint that failed is not repeated until the palette changes or Dot resumes. Main
 * thread only, except running(), which the loader thread reads.
 */
final class SkyRequests {
    static final long NONE=-1;
    /** What a screen that shows the sky does now: use the installed sky, paint it there, or show the theme colour. */
    static final int SHOW=0,PAINT=1,FAILED=2;
    private long installed=NONE,requested=NONE,failed=NONE;
    /** The live head start's number, 0 for none. The loader thread reads it to skip a request cancelled before it ran. */
    private volatile int live;
    private int numbers;

    /** The key of a fixed palette's sky, whose colours never change. */
    static long key(int palette,int width,int height){return key(palette,0,width,height);}
    /** Colours version in bits 56 to 62 (it wraps at 128), palette in bits 48 to 55, then width and height. */
    static long key(int palette,int colors,int width,int height){return (long)(colors&0x7F)<<56|(long)(palette&0xFF)<<48|(long)width<<24|height;}
    static int palette(long key){return (int)(key>>>48)&0xFF;}

    long installed(){return installed;}
    boolean failed(long key){return key!=NONE&&key==failed;}
    /**
     * A screen shows the sky of key now. PAINT: paint it there and report it with painted(); any head start is moot, and
     * the installed sky (another palette or size) is let go before the paint.
     */
    int show(long key){
        if(key==installed)return SHOW;
        if(key==failed)return FAILED;
        cancel();installed=NONE;return PAINT;
    }
    /** The result of a PAINT: installed, or failed until paletteNow or resumed clears it. */
    void painted(long key,boolean ok){if(ok)installed=key;else failed=key;}
    /**
     * A head start for key while no screen shows the sky: the number of a new loader request, or 0 when none is needed
     * (installed, failed or already requested). Back on the installed sky, a request still live is cancelled, so the sky
     * of the palette left meanwhile cannot replace it.
     */
    int headStart(long key){
        if(key==installed){cancel();return 0;}
        if(key==failed||live!=0&&requested==key)return 0;
        if(++numbers==0)numbers=1;
        requested=key;live=numbers;return numbers;
    }
    /** On the loader thread, before painting: false when that request was cancelled or replaced meanwhile. */
    boolean running(int number){return number!=0&&number==live;}
    /**
     * A head start came back (ok: it painted). True when its sky is to be installed: it is still the live request, its key
     * is the one in effect (current), the sky still shows, and no other sky came first. A head start that failed leaves
     * the synchronous paint to the next screen that shows the sky.
     */
    boolean landed(int number,long key,boolean ok,long current,boolean skyShown){
        if(number==0||number!=live)return false;
        cancel();
        if(!ok||key!=current||!skyShown||key==installed)return false;
        installed=key;return true;
    }
    /** No head start is live any more. */
    void cancel(){live=0;requested=NONE;}
    /** The sky no longer shows: nothing is kept or requested. A failure is kept. */
    void release(){cancel();installed=NONE;}
    /** After a look change: a sky that failed for another palette may be painted again. */
    void paletteNow(int palette){if(failed!=NONE&&palette(failed)!=palette)failed=NONE;}
    /** onResume: a sky that failed is tried again; true when there was one. */
    boolean resumed(){boolean had=failed!=NONE;failed=NONE;return had;}
}
