package id.dot.launcher;

final class LauncherPalette {
    /** Stored in preferences (theme_mode): only append, never renumber. */
    static final int MIDNIGHT=0, FOREST=1, MONO=2, AMOLED=3, KOSMOS=4, NEBULA=5, MARS=6;
    /** The one list of palette names, in value order. */
    static final String[] NAMES={"Midnight","Forest","Dot Mono","AMOLED","Kosmos","Nebula","Mars"};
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
    final int surface,card,panel,stroke,primary,secondary,accent;
    private LauncherPalette(int surface,int card,int panel,int stroke,int primary,int secondary,int accent){
        this.surface=surface;this.card=card;this.panel=panel;this.stroke=stroke;this.primary=primary;this.secondary=secondary;this.accent=accent;
    }
    static LauncherPalette custom(int surface,int card,int panel,int stroke,int primary,int secondary,int accent){return new LauncherPalette(surface,card,panel,stroke,primary,secondary,accent);}
    static int sanitize(int value){return value>=MIDNIGHT&&value<=MARS?value:MIDNIGHT;}
    static LauncherPalette get(int value){return THEMES[sanitize(value)];}
    static int migrate(int saved, boolean oldForest){return saved<0?(oldForest?FOREST:MIDNIGHT):sanitize(saved);}
    /** The space palettes: their derived defaults are the sky backdrop, the cosmic decorations and the orbit clock. */
    static boolean cosmic(int value){return value==KOSMOS||value==NEBULA||value==MARS;}
}
