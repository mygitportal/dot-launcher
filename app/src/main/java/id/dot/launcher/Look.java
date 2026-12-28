package id.dot.launcher;

import java.util.Locale;

/**
 * A look as the previews draw it (PackPreview): a palette value and its colours, the clock style in effect, what the
 * backdrop shows (a WallpaperPolicy Latar value), Hiasan, and the Dock's glass and transparency. A theme pack builds one
 * from its values; Tampilan builds one from the settings in effect, derived defaults applied. Pure, so the JVM tests pin it.
 */
final class Look {
    /** The pack shown, or null for the look in effect. */
    final ThemePacks.Pack pack;
    final int palette;final LauncherPalette colors;
    final int clock,backdrop,decor,transparency;final boolean glass;
    Look(ThemePacks.Pack pack,int palette,LauncherPalette colors,int clock,int backdrop,int decor,boolean glass,int transparency){
        this.pack=pack;this.palette=LauncherPalette.sanitize(palette);this.colors=colors;this.clock=clock;this.backdrop=backdrop;this.decor=decor;
        this.glass=glass;this.transparency=Math.max(0,Math.min(100,transparency));
    }
    /** A pack's look, in its palette's colours. */
    static Look of(ThemePacks.Pack p){return new Look(p,p.palette,LauncherPalette.get(p.palette),p.clock,p.backdrop,p.decor,p.glass,p.transparency);}
    /** The look in effect: the palette in its colours now, the clock style resolved, what Latar shows now, Hiasan and the Dock. */
    static Look current(int palette,int clock,int shown,int decor,boolean glass,int transparency){
        return new Look(null,palette,LauncherPalette.get(palette),clock,shown,decor,glass,transparency);
    }
    boolean sky(){return backdrop==WallpaperPolicy.BACKDROP_SKY;}
    boolean cosmic(){return decor==Decor.COSMIC;}
    /**
     * Tampilan's line for the look in effect, e.g. "Warna Nebula · Latar langit · Hiasan kosmik · Gerak lembut · Jam Fase
     * bulan". backdrop is the Latar setting; Dari foto reads "Warna dari foto". Values out of range read as their defaults.
     */
    static String summary(int palette,int backdrop,int decor,int motion,int clock){
        int p=LauncherPalette.sanitize(palette),b=backdrop>=0&&backdrop<WallpaperPolicy.BACKDROP_NAMES.length?backdrop:WallpaperPolicy.BACKDROP_THEME;
        int d=decor>=0&&decor<Decor.NAMES.length?decor:Decor.PLAIN,c=clock>=0&&clock<ClockStyle.NAMES.length?clock:ClockStyle.CLASSIC;
        return "Warna "+(p==LauncherPalette.PHOTO?"dari foto":LauncherPalette.NAMES[p])+" · Latar "+lower(WallpaperPolicy.BACKDROP_NAMES[b])
            +" · Hiasan "+lower(Decor.NAMES[d])+" · Gerak "+lower(MotionStyle.NAMES[MotionStyle.sanitize(motion)])+" · Jam "+ClockStyle.NAMES[c];
    }
    private static String lower(String s){return s.toLowerCase(Locale.ROOT);}
    /**
     * The Dock strip for TalkBack, e.g. "Pratinjau Dock, 5 slot dan tombol drawer, transparansi 55%, efek kaca aktif, label
     * ikon nonaktif": what Home's Dock shows with the settings on the page.
     */
    static String dockDescription(int slots,boolean button,int transparency,boolean glass,boolean labels){
        return "Pratinjau Dock, "+slots+" slot"+(button?" dan tombol drawer":"")+", transparansi "+Math.max(0,Math.min(100,transparency))+"%, efek kaca "+(glass?"aktif":"nonaktif")+", label ikon "+(labels?"aktif":"nonaktif");
    }
    /** The colour as Ikon monokrom shows icons (Ui.GRAYSCALE, saturation 0): its luminance in every channel, alpha kept. */
    static int grey(int color){
        int r=(color>>16)&255,g=(color>>8)&255,b=color&255,v=Math.max(0,Math.min(255,Math.round(.213f*r+.715f*g+.072f*b)));
        return (color&0xFF000000)|v<<16|v<<8|v;
    }
}
