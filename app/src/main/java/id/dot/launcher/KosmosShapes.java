package id.dot.launcher;

/** Pure sizes for Kosmos decorations, in dp. */
final class KosmosShapes {
    private KosmosShapes(){}
    /** Largest mini icon whose 2x2 grid (1 dp margins) still fits inside the planet's circle. */
    static int miniIcon(int plateDp){return Math.max(8,(int)Math.floor(plateDp/(2*Math.sqrt(2))-2));}
    /** A drawer folder planet is wider than tall so its ring can reach past the sphere. */
    static int planetWidth(int plateDp){return Math.round(plateDp*1.3f);}
}
