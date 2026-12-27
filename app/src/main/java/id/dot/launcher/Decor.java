package id.dot.launcher;

/**
 * Hiasan (pref decor): plain shapes, or the cosmic decorations: planet folders, the glowing Dock edge, star marks for
 * empty slots, the constellation A–Z sheet and the drawer's lift-off. Stored in preferences, so only append.
 */
final class Decor {
    static final int PLAIN=0,COSMIC=1;
    static final String[] NAMES={"Polos","Kosmik"};
    private Decor(){}
    /** Without a saved choice a space palette keeps its decorations and the others stay plain, as before the setting. */
    static int resolve(int saved,int palette){return saved==PLAIN||saved==COSMIC?saved:LauncherPalette.cosmic(palette)?COSMIC:PLAIN;}
}
