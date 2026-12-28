package id.dot.launcher;

final class LauncherPalette {
    /** Stored in preferences (theme_mode): only append, never renumber. PHOTO is Dari foto, the colours of the user's photo. */
    static final int MIDNIGHT=0, FOREST=1, MONO=2, AMOLED=3, KOSMOS=4, NEBULA=5, MARS=6, PHOTO=7, BLACK_HOLE=8, SUN=9, EARTH=10;
    /** The one list of palette names, in value order. Proper names, except Dari foto, which is shown through Lang.t. */
    static final String[] NAMES={"Midnight","Forest","Dot Mono","AMOLED","Kosmos","Nebula","Mars",Lang.key("Dari foto"),"Black Hole","Sun","Earth"};
    /** Every fixed palette value, in the order Warna lists them; Dari foto comes after them. */
    static final int[] FIXED={MIDNIGHT,FOREST,MONO,AMOLED,KOSMOS,NEBULA,MARS,BLACK_HOLE,SUN,EARTH};
    /** The fixed palettes MIDNIGHT to MARS by value; get() also has BLACK_HOLE to EARTH. Dari foto is none of them: get(PHOTO) reads the photo palette. */
    static final LauncherPalette[] THEMES={
        new LauncherPalette(0xFF10131C,0xFF171E2C,0xFF20283A,0xFF313B50,0xFFF5F7FF,0xFFA6B1C6,0xFFB7CCFF),
        new LauncherPalette(0xFF101C1C,0xFF172725,0xFF20332F,0xFF334842,0xFFF5F7FF,0xFFA6B1C6,0xFFB8E8D0),
        new LauncherPalette(0xFF101010,0xFF1B1B1B,0xFF292929,0xFF424242,0xFFF5F5F5,0xFFBDBDBD,0xFFFF666B),
        new LauncherPalette(0xFF000000,0xFF111111,0xFF181818,0xFF393939,0xFFF5F5F5,0xFFC0C0C0,0xFFB8DAFF),
        new LauncherPalette(0xFF050914,0xFF0D1526,0xFF152038,0xFF2A3B5E,0xFFF2F6FF,0xFFA9B8D6,0xFF7CC4FF),
        // Nebula: deep violet surfaces, lavender-grey text and a light pink-violet accent.
        new LauncherPalette(0xFF0C0716,0xFF160E26,0xFF201536,0xFF3A2A58,0xFFF6F0FF,0xFFB9AED0,0xFFEDA4F2),
        // Mars: warm near-black and dark warm greys, white and grey text, a red-orange accent.
        new LauncherPalette(0xFF0D0B0A,0xFF1A1716,0xFF252120,0xFF3D3735,0xFFFFFFFF,0xFFB5AFAB,0xFFFF7A59)
    };
    /** The fixed palettes after Dari foto, by value from BLACK_HOLE: get() reads them. */
    private static final LauncherPalette[] LATER={
        // Black Hole: near-black surfaces, warm white and sand text, a golden accretion-disk accent.
        new LauncherPalette(0xFF060505,0xFF120F0D,0xFF1C1713,0xFF392F27,0xFFFFF7EE,0xFFBDAE9F,0xFFFFC36B),
        // Sun: dark warm browns, cream text, a sunlight yellow accent.
        new LauncherPalette(0xFF0F0A05,0xFF1B130B,0xFF261B10,0xFF433220,0xFFFFF9EC,0xFFC9B79C,0xFFFFDA57),
        // Earth: deep ocean blues, cool white text, a green-teal accent.
        new LauncherPalette(0xFF040B12,0xFF0B1622,0xFF122131,0xFF25394F,0xFFF0F7FF,0xFFA3B6C9,0xFF66D9A6)
    };
    final int surface,card,panel,stroke,primary,secondary,accent;
    private LauncherPalette(int surface,int card,int panel,int stroke,int primary,int secondary,int accent){
        this.surface=surface;this.card=card;this.panel=panel;this.stroke=stroke;this.primary=primary;this.secondary=secondary;this.accent=accent;
    }
    static LauncherPalette custom(int surface,int card,int panel,int stroke,int primary,int secondary,int accent){return new LauncherPalette(surface,card,panel,stroke,primary,secondary,accent);}
    static int sanitize(int value){return value>=MIDNIGHT&&value<=EARTH?value:MIDNIGHT;}
    /** The colours of a palette value. Dari foto has the photo palette's, or Midnight's while there is none. */
    static LauncherPalette get(int value){
        int v=sanitize(value);if(v>=BLACK_HOLE)return LATER[v-BLACK_HOLE];if(v!=PHOTO)return THEMES[v];
        LauncherPalette p=photo;return p!=null?p:THEMES[MIDNIGHT];
    }
    static int migrate(int saved, boolean oldForest){return saved<0?(oldForest?FOREST:MIDNIGHT):sanitize(saved);}
    /** The space palettes: their derived defaults are the sky backdrop, the cosmic decorations and the orbit clock. */
    static boolean cosmic(int value){return value==KOSMOS||value==NEBULA||value==MARS||value>=BLACK_HOLE&&value<=EARTH;}

    /** Dari foto's colours (pref photo_palette), null while there is none, and a count of their changes. Written on the main thread. */
    private static volatile LauncherPalette photo;
    private static volatile int photoChanges;
    /** The photo palette in effect, or null when there is none. */
    static LauncherPalette photo(){return photo;}
    /** Sets the photo palette; null means none. True when its colours changed. */
    static boolean setPhoto(LauncherPalette p){
        LauncherPalette old=photo;
        if(p==null?old==null:old!=null&&p.sameColors(old))return false;
        photo=p;photoChanges++;return true;
    }
    /** The photo palette from its pref text: a text that does not parse, or colours that fail WallpaperColors.legible, mean none. True when the colours changed. */
    static boolean usePhoto(String text){return setPhoto(readable(text));}
    /** Whether usePhoto(text) would change the photo palette. Changes nothing. */
    static boolean photoDiffers(String text){LauncherPalette p=readable(text),old=photo;return p==null?old!=null:!p.sameColors(old);}
    private static LauncherPalette readable(String text){LauncherPalette p=parse(text);return p!=null&&WallpaperColors.legible(p)?p:null;}
    /** Changes whenever the colours of value change: the photo palette's change count for Dari foto, 0 for the fixed palettes. Sky keys carry it. */
    static int colorsVersion(int value){return sanitize(value)==PHOTO?photoChanges:0;}
    boolean sameColors(LauncherPalette o){
        return o!=null&&o.surface==surface&&o.card==card&&o.panel==panel&&o.stroke==stroke&&o.primary==primary&&o.secondary==secondary&&o.accent==accent;
    }
    /** The pref text of a palette: its seven colours as #AARRGGBB, in field order, separated by commas. */
    static String format(LauncherPalette p){
        StringBuilder b=new StringBuilder(9*7);
        for(int c:new int[]{p.surface,p.card,p.panel,p.stroke,p.primary,p.secondary,p.accent}){
            if(b.length()>0)b.append(',');
            b.append('#');for(int shift=28;shift>=0;shift-=4)b.append(Character.toUpperCase(Character.forDigit((c>>>shift)&15,16)));
        }
        return b.toString();
    }
    /** The palette in a format() text, or null unless it is exactly seven opaque #AARRGGBB colours (hex digits in either case). */
    static LauncherPalette parse(String text){
        if(text==null)return null;
        String[] parts=text.split(",",-1);
        if(parts.length!=7)return null;
        int[] c=new int[7];
        for(int i=0;i<7;i++){
            String part=parts[i];
            if(part.length()!=9||part.charAt(0)!='#')return null;
            int value=0;
            for(int k=1;k<9;k++){int digit=Character.digit(part.charAt(k),16);if(digit<0)return null;value=value<<4|digit;}
            if((value>>>24)!=0xFF)return null;
            c[i]=value;
        }
        return new LauncherPalette(c[0],c[1],c[2],c[3],c[4],c[5],c[6]);
    }
    /** The fixed palette whose dialog style a palette uses (Ui.dialogStyle): itself, or for Dari foto the one whose accent hue is closest to the photo's. */
    static int dialogTheme(int value){int v=sanitize(value);return v==PHOTO?closestHue(get(PHOTO).accent):v;}
    /** The fixed palette whose accent hue is nearest to color's around the colour circle, the first on a tie; Midnight for a grey, which has no hue. */
    static int closestHue(int color){
        float h=hue(color);if(h<0)return MIDNIGHT;
        int best=MIDNIGHT;float nearest=Float.MAX_VALUE;
        // Only MIDNIGHT to MARS: a Dari foto look keeps the dialog style it had before Black Hole, Sun and Earth came.
        for(int i=0;i<THEMES.length;i++){
            float d=Math.abs(hue(THEMES[i].accent)-h);d=Math.min(d,360-d);
            if(d<nearest){nearest=d;best=i;}
        }
        return best;
    }
    /** Hue in degrees, 0 up to 360, or -1 for a grey. Alpha is ignored. */
    private static float hue(int c){
        int r=(c>>16)&255,g=(c>>8)&255,b=c&255,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
        if(max==min)return -1;
        float d=max-min,h=max==r?(g-b)/d:max==g?(b-r)/d+2:(r-g)/d+4;
        return (h*60+360)%360;
    }
}
