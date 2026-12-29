package id.dot.launcher;

/**
 * A generated sky as data, painted once by SpaceBackdrop: soft glows, a deterministic star field, optional Kosmos orbit
 * lines, an optional dot (a planet on the inner orbit or a moon of its own), an optional planet limb rising from the
 * bottom edge, and an optional black hole. x and y are fractions of the width and height, radii fractions of the width, sizes in dp, colours ARGB
 * unless noted. Every palette has one, Dari foto included, so the Langit backdrop works with any of them. Pure, so the
 * JVM tests pin it.
 */
final class SkyStyle {
    /** A radial glow fading to transparent. squash below 1 flattens it into an ellipse turned by angle degrees: a band. */
    static final class Glow {
        final float x,y,radius,squash,angle;final int color;
        Glow(float x,float y,float radius,int color){this(x,y,radius,color,1f,0f);}
        Glow(float x,float y,float radius,int color,float squash,float angle){this.x=x;this.y=y;this.radius=radius;this.color=color;this.squash=squash;this.angle=angle;}
        boolean round(){return squash==1f&&angle==0f;}
    }
    /**
     * The top of a large planet: a disc centred at x whose highest point sits at top (a fraction of the height), so its
     * centre is radius below that. lit is the disc at the limb and dark lower down; rim is a thin edge of rimDp and halo the
     * atmosphere, haloWidth (a fraction of the width) beyond the edge.
     */
    static final class Limb {
        final float x,top,radius,haloWidth,rimDp;final int lit,dark,rim,halo;
        Limb(float x,float top,float radius,float haloWidth,float rimDp,int lit,int dark,int rim,int halo){
            this.x=x;this.top=top;this.radius=radius;this.haloWidth=haloWidth;this.rimDp=rimDp;this.lit=lit;this.dark=dark;this.rim=rim;this.halo=halo;
        }
    }
    /**
     * A black hole at (x, y): a shadow of radius (a fraction of the width) in shadow, a lensed glow around it fading out at
     * haloScale radii, a photon ring of ringDp just outside the shadow, and a tilted accretion disk: a soft band diskRadius
     * wide (a fraction of the width) and thin streaks (bright lines at fixed multiples of the radius, and the disk's far side
     * lensed into an arc over the shadow), flattened to diskSquash and turned angle degrees; its near half crosses in front
     * of the shadow. Colours ARGB.
     */
    static final class Hole {
        final float x,y,radius,haloScale,ringDp,diskRadius,diskSquash,angle;final int shadow,halo,ring,disk,streak;
        Hole(float x,float y,float radius,float haloScale,float ringDp,float diskRadius,float diskSquash,float angle,int shadow,int halo,int ring,int disk,int streak){
            this.x=x;this.y=y;this.radius=radius;this.haloScale=haloScale;this.ringDp=ringDp;this.diskRadius=diskRadius;this.diskSquash=diskSquash;this.angle=angle;
            this.shadow=shadow;this.halo=halo;this.ring=ring;this.disk=disk;this.streak=streak;
        }
    }

    final Glow[] glows;
    final int stars;final long seed;
    /** Star core and halo colours as RGB (each star brings its own alpha), and the share of that alpha kept, 0 to 255. */
    final int starColor,haloColor,starAlpha;
    /** The Kosmos orbit lines, inner and outer; 0 for none. */
    final int innerOrbit,outerOrbit;
    /** The dot: on the inner orbit at KosmosShapes.PLANET_ANGLE when onOrbit, else at (dotX, dotY). Colour 0: no dot. */
    final int dotColor;final float dotRadius,dotX,dotY;final boolean onOrbit;
    /** A lit dot (the Sun, the Moon): dotColor at its centre to dotEdge at its rim, over the stars; 0 for a plain dot under them. */
    final int dotEdge;
    /** null: no planet limb. */
    final Limb limb;
    /** null: no black hole. */
    final Hole hole;


    private SkyStyle(Glow[] glows,int stars,long seed,int starColor,int haloColor,int starAlpha,int innerOrbit,int outerOrbit,
                     int dotColor,float dotRadius,float dotX,float dotY,boolean onOrbit,Limb limb){
        this(glows,stars,seed,starColor,haloColor,starAlpha,innerOrbit,outerOrbit,dotColor,dotRadius,dotX,dotY,onOrbit,limb,null,0);
    }
    private SkyStyle(Glow[] glows,int stars,long seed,int starColor,int haloColor,int starAlpha,int innerOrbit,int outerOrbit,
                     int dotColor,float dotRadius,float dotX,float dotY,boolean onOrbit,Limb limb,Hole hole,int dotEdge){
        this.hole=hole;this.dotEdge=dotEdge;
        this.glows=glows;this.stars=stars;this.seed=seed;this.starColor=starColor&0xFFFFFF;this.haloColor=haloColor&0xFFFFFF;this.starAlpha=Math.max(0,Math.min(255,starAlpha));
        this.innerOrbit=innerOrbit;this.outerOrbit=outerOrbit;this.dotColor=dotColor;this.dotRadius=dotRadius;this.dotX=dotX;this.dotY=dotY;this.onOrbit=onOrbit;this.limb=limb;
    }
    boolean orbits(){return innerOrbit!=0||outerOrbit!=0;}
    /** Up to count round glows, the most opaque first (the earlier on a tie): a cheap stand-in while the sky is painted. */
    Glow[] strongest(int count){
        java.util.ArrayList<Glow> round=new java.util.ArrayList<>();
        for(Glow g:glows)if(g.round())round.add(g);
        // A stable sort, so equal glows keep their order.
        java.util.Collections.sort(round,(a,b)->Integer.compare(b.color>>>24,a.color>>>24));
        return round.subList(0,Math.max(0,Math.min(count,round.size()))).toArray(new Glow[0]);
    }
    /** Where the dot sits in a width x height sky, in pixels. */
    float[] dot(float width,float height){return onOrbit?KosmosShapes.orbitPoint(width,height,KosmosShapes.PLANET_ANGLE):new float[]{width*dotX,height*dotY};}

    /** Kosmos, exactly as it was painted before skies became data: three blue glows, two orbits, a planet, 320 stars. */
    static final SkyStyle KOSMOS=new SkyStyle(new Glow[]{
            new Glow(.92f,.14f,.85f,0x302A5BB8),
            new Glow(.05f,.58f,.9f,0x221C7FA6),
            new Glow(.6f,1.04f,1.1f,0x48357FD0)},
        320,1977L,0xE2EEFF,0x7CC4FF,255,0x2E7CC4FF,0x1C7CC4FF,0x997CC4FF,3f,0,0,true,null);
    /** Nebula: purple and magenta clouds that overlap in a pink core, a faint diagonal dust band with a dark lane, cool stars. */
    static final SkyStyle NEBULA=new SkyStyle(new Glow[]{
            new Glow(.14f,.2f,.95f,0x466B3CC9),
            new Glow(.96f,.44f,.82f,0x3CC2409E),
            new Glow(.64f,.3f,.46f,0x22F07AD0),
            new Glow(.38f,1.04f,1.15f,0x504A2AA8),
            new Glow(.5f,.56f,1.05f,0x1CE8D8FF,.15f,-38f),
            new Glow(.5f,.56f,.85f,0x2A0A0612,.045f,-38f)},
        300,1054L,0xE4EAFF,0xBEA6FF,255,0,0,0,0,0,0,false,null);
    /** Mars: a dark sky, the red-orange limb of a large planet glowing up from the bottom edge, sparse warm stars, a small moon. */
    static final SkyStyle MARS=new SkyStyle(new Glow[]{
            new Glow(.5f,1.02f,1.05f,0x3CFF5A2A),
            new Glow(.86f,.1f,.7f,0x14B8ADA8)},
        150,1877L,0xFFEEDE,0xFFAA82,225,0,0,0xCCD9CFC8,2.2f,.78f,.17f,false,
        new Limb(.5f,.845f,1.35f,.09f,1.6f,0xFF4A1E10,0xFF140907,0xE6FF7A59,0x66FF6A3D));
    /**
     * Black Hole: a near-black sky with a faint warm glow, sparse dim stars, and a black hole below the middle, between the
     * first app row and the Dock: a golden lensed glow, a thin bright photon ring and a tilted accretion disk of fine streaks.
     */
    static final SkyStyle BLACK_HOLE=new SkyStyle(new Glow[]{
            new Glow(.5f,.62f,.95f,0x1AFF9A3C),
            new Glow(.12f,.12f,.9f,0x12B8ADA8)},
        170,6011L,0xFFF1E0,0xFFC36B,200,0,0,0,0,0,0,false,null,
        new Hole(.5f,.62f,.12f,2.3f,1.6f,.62f,.2f,-8f,0xFF000000,0x1CFFA54A,0xF2FFE7C2,0x26FFB257,0xE6FFC47A),0);
    /** Sun: a warm dark sky, a golden sun high on the right with a layered corona, a few faint stars. */
    static final SkyStyle SUN=new SkyStyle(new Glow[]{
            new Glow(.78f,.13f,1.1f,0x16FF8A1E),
            new Glow(.78f,.13f,.32f,0x1EFFB03A),
            new Glow(.78f,.13f,.11f,0x22FFD27A),
            new Glow(.16f,.9f,.9f,0x14FFD27A)},
        70,7013L,0xFFF4E0,0xFFD57A,140,0,0,0xFFFFF3C4,24f,.78f,.13f,false,null,null,0xFFFFA62B);
    /** Earth: the blue limb of the planet glowing up from the bottom edge, a cool star field and the grey Moon. */
    static final SkyStyle EARTH=new SkyStyle(new Glow[]{
            new Glow(.5f,1.02f,1.05f,0x3C3C8CFF),
            new Glow(.1f,.12f,.75f,0x14A8C4E0)},
        260,3014L,0xEAF2FF,0x9CC8FF,235,0,0,0xFFE4E8EE,9f,.84f,.21f,false,
        new Limb(.5f,.745f,1.5f,.07f,1.8f,0xFF1D5C9E,0xFF061325,0xE68FD3FF,0x7A4FA8FF),null,0xFF7E8794);

    private static final SkyStyle[] STYLES=new SkyStyle[LauncherPalette.THEMES.length];
    static{
        for(int i=0;i<STYLES.length;i++)STYLES[i]=i==LauncherPalette.KOSMOS?KOSMOS:i==LauncherPalette.NEBULA?NEBULA:i==LauncherPalette.MARS?MARS:plain(LauncherPalette.get(i),i);
    }
    /** Other palettes: two soft glows from the accent and the secondary colour over a sparse, quiet star field. */
    private static SkyStyle plain(LauncherPalette p,int palette){
        return new SkyStyle(new Glow[]{
                new Glow(.86f,.12f,.95f,(p.accent&0xFFFFFF)|0x2A000000),
                new Glow(.1f,.9f,1.05f,(p.secondary&0xFFFFFF)|0x1C000000)},
            110,4100L+palette,p.primary,p.accent,150,0,0,0,0,0,0,false,null);
    }
    /** Dari foto's sky: the quiet one, in the colours it was last made for; made again when the photo palette changes. */
    private static SkyStyle photoSky;private static LauncherPalette photoSkyColors;
    static SkyStyle forPalette(int palette){
        int value=LauncherPalette.sanitize(palette);
        if(value==LauncherPalette.BLACK_HOLE)return BLACK_HOLE;
        if(value==LauncherPalette.SUN)return SUN;
        if(value==LauncherPalette.EARTH)return EARTH;
        if(value!=LauncherPalette.PHOTO)return STYLES[value];
        LauncherPalette colors=LauncherPalette.get(value);
        synchronized(STYLES){
            if(photoSkyColors!=colors){photoSky=plain(colors,value);photoSkyColors=colors;}
            return photoSky;
        }
    }
}
