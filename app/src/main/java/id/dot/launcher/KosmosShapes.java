package id.dot.launcher;

/** Pure sizes for the Kosmik decorations (Hiasan), in dp. */
final class KosmosShapes {
    private KosmosShapes(){}
    /** Largest mini icon whose 2x2 grid (1 dp margins) still fits inside the planet's circle. */
    static int miniIcon(int plateDp){return Math.max(8,(int)Math.floor(plateDp/(2*Math.sqrt(2))-2));}
    /** A drawer folder planet is wider than tall so its ring can reach past the sphere. */
    static int planetWidth(int plateDp){return Math.round(plateDp*1.3f);}
    /** Ring width that still fits the drawer column; never narrower than the sphere. */
    static int planetWidth(int plateDp,int columnDp){return Math.max(plateDp,Math.min(planetWidth(plateDp),columnDp));}
    /** A point on the sky's first orbit after its -18 degree tilt, in pixels. */
    static float[] orbitPoint(float w,float h,double degrees){
        double t=Math.toRadians(degrees),tilt=Math.toRadians(-18);
        double dx=w*.75*Math.cos(t),dy=h*.12*Math.sin(t);
        return new float[]{(float)(w*.7+dx*Math.cos(tilt)-dy*Math.sin(tilt)),(float)(h*.3+dx*Math.sin(tilt)+dy*Math.cos(tilt))};
    }
    static final double PLANET_ANGLE=280;
}
