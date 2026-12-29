package id.dot.launcher;

/**
 * Hiasan Kosmik on the clock glass (Efek kaca pada jam) of the space palettes, as data painted by ClockGlassDrawable over
 * the plain glass and under the clock: Kosmos a blue edge glow and a few stars, Nebula a purple and magenta haze with star
 * dust, Mars a red planet horizon along the bottom edge, Black Hole a golden edge glow, Sun a warm corner light, Earth a blue
 * planet horizon. Static, nothing animates. Glow x and y are fractions of the panel's
 * width and height, radii fractions of its width, sizes in dp, colours ARGB unless noted. The text zone is the panel inside
 * its padding, where the date and time sit: only faint layers reach it, so the clock text keeps 4.5:1 (ClockGlassTest). Pure.
 */
final class ClockGlassStyle {
    /**
     * A planet's top rising from the bottom edge: a disc radius (a fraction of the width) wide whose highest point is depthDp
     * above the bottom, never more than DEPTH_SHARE of the bottom padding, so disc and rim stay below the text zone. lit is the
     * disc at its edge, dark deeper down, rim a thin edge of rimDp, halo the atmosphere fading out haloDp above the edge.
     */
    static final class Horizon {
        final float radius,depthDp,rimDp,haloDp;final int lit,dark,rim,halo;
        Horizon(float radius,float depthDp,float rimDp,float haloDp,int lit,int dark,int rim,int halo){
            this.radius=radius;this.depthDp=depthDp;this.rimDp=rimDp;this.haloDp=haloDp;this.lit=lit;this.dark=dark;this.rim=rim;this.halo=halo;
        }
    }
    /** Padding of the glass around the clock, in dp: HomeScreen.clockGlass sets it, the text zone is inside it. */
    static final int PAD_X=18,PAD_Y=16;
    static final float DEPTH_SHARE=.8f;
    /** Kosmos's edge glow (EdgeGlowDrawable, as on the Dock) uses a stroke of EDGE_DP and reaches 4 strokes in: the padding. */
    static final float EDGE_DP=1.2f;
    /** A star fully inside the padding keeps this share of its glow, 0 to 255; one that touches the text zone at most textStar. */
    final int edgeStar,textStar;
    /** Haze under the whole panel. */
    final SkyStyle.Glow[] haze;
    /** Edge glow colour as RGB, 0 for none. */
    final int edge;
    final int stars;final long seed;final float starScale;
    /** Star core and halo colours as RGB; each star brings its own alpha. */
    final int starColor,haloColor;
    /** null: no horizon. */
    final Horizon horizon;
    private ClockGlassStyle(SkyStyle.Glow[] haze,int edge,int stars,long seed,float starScale,int starColor,int haloColor,int edgeStar,int textStar,Horizon horizon){
        this.haze=haze;this.edge=edge&0xFFFFFF;this.stars=stars;this.seed=seed;this.starScale=starScale;this.starColor=starColor&0xFFFFFF;this.haloColor=haloColor&0xFFFFFF;
        this.edgeStar=Math.max(0,Math.min(255,edgeStar));this.textStar=Math.max(0,Math.min(255,textStar));this.horizon=horizon;
    }

    /** Kosmos: the Dock's blue edge glow, a faint wash under the top edge, a few small stars. */
    static final ClockGlassStyle KOSMOS=new ClockGlassStyle(new SkyStyle.Glow[]{
            new SkyStyle.Glow(.5f,0f,.62f,0x1C7CC4FF,.32f,0f),
            new SkyStyle.Glow(.9f,.12f,.3f,0x142A5BB8)},
        0x7CC4FF,22,2207L,1.5f,0xE2EEFF,0x7CC4FF,220,20,null);
    /** Nebula: a purple cloud at the upper left, magenta at the lower right, a pink core between them, a faint dust band, star dust. */
    static final ClockGlassStyle NEBULA=new ClockGlassStyle(new SkyStyle.Glow[]{
            new SkyStyle.Glow(.14f,.22f,.5f,0x226B3CC9),
            new SkyStyle.Glow(.9f,.82f,.46f,0x20C2409E),
            new SkyStyle.Glow(.58f,.42f,.26f,0x10F07AD0),
            new SkyStyle.Glow(.5f,.55f,.7f,0x0CE8D8FF,.16f,-14f)},
        0,44,1054L,1f,0xE4EAFF,0xBEA6FF,180,14,null);
    /** Mars: a warm glow from below and the red-orange horizon of a large planet with a thin bright rim. */
    static final ClockGlassStyle MARS=new ClockGlassStyle(new SkyStyle.Glow[]{
            new SkyStyle.Glow(.5f,1.08f,.7f,0x1AFF5A2A,.42f,0f)},
        0,0,0L,1f,0,0,0,0,
        new Horizon(2.6f,12f,1.3f,14f,0xB04A1E10,0x90140907,0xD8FF7A59,0x38FF6A3D));

    /** Black Hole: a golden edge glow like the photon ring, a warm light at the upper right, a faint disk band, a few warm stars. */
    static final ClockGlassStyle BLACK_HOLE=new ClockGlassStyle(new SkyStyle.Glow[]{
            new SkyStyle.Glow(.94f,.08f,.42f,0x0CFFA54A),
            new SkyStyle.Glow(.5f,1f,.8f,0x0AFFB257,.14f,-6f)},
        0xFFC36B,14,6011L,1.2f,0xFFF1E0,0xFFC36B,200,16,null);
    /** Sun: warm sunlight spilling in from the upper right corner. */
    static final ClockGlassStyle SUN=new ClockGlassStyle(new SkyStyle.Glow[]{
            new SkyStyle.Glow(1f,0f,.75f,0x0CFFB12E),
            new SkyStyle.Glow(.96f,.04f,.28f,0x0AFFF0C0)},
        0,0,0L,1f,0,0,0,0,null);
    /** Earth: a cool glow from below and the blue horizon of the planet with a thin bright atmosphere. */
    static final ClockGlassStyle EARTH=new ClockGlassStyle(new SkyStyle.Glow[]{
            new SkyStyle.Glow(.5f,1.08f,.7f,0x1A4FA8FF,.42f,0f)},
        0,0,0L,1f,0,0,0,0,
        new Horizon(2.6f,12f,1.3f,14f,0xB01D5C9E,0x90061325,0xD88FD3FF,0x384FA8FF));

    /** The decoration for the clock glass now: only with the glass on, Hiasan Kosmik and a space palette; else null, the plain glass. */
    static ClockGlassStyle forLook(boolean glass,int decor,int palette){
        if(!glass||decor!=Decor.COSMIC)return null;
        switch(palette){
            case LauncherPalette.KOSMOS:return KOSMOS;
            case LauncherPalette.NEBULA:return NEBULA;
            case LauncherPalette.MARS:return MARS;
            case LauncherPalette.BLACK_HOLE:return BLACK_HOLE;
            case LauncherPalette.SUN:return SUN;
            case LauncherPalette.EARTH:return EARTH;
            default:return null;
        }
    }

    /** How far the horizon's top sits above the bottom edge, in pixels: depthDp, kept inside the bottom padding. */
    float horizonDepth(float density,float bottomPad){return horizon==null?0:Math.max(0,Math.min(horizon.depthDp*density,bottomPad*DEPTH_SHARE));}
    /** A star on the panel, in pixels from its top left: core and halo radius (0: none) and their ARGB colours. */
    static final class Spot {
        final float x,y,core,halo;final int color,haloColor;
        Spot(float x,float y,float core,float halo,int color,int haloColor){this.x=x;this.y=y;this.core=core;this.halo=halo;this.color=color;this.haloColor=haloColor;}
    }
    /**
     * The stars of a w x h panel with rounded corners of corner and padding padX, padY, all in pixels: StarField's fixed
     * seed, so the same every start. A star that would cross the rounded edge is left out; one that touches the text zone
     * is capped at textStar.
     */
    Spot[] stars(float w,float h,float density,float corner,float padX,float padY){
        java.util.ArrayList<Spot> spots=new java.util.ArrayList<>();
        for(StarField.Star s:StarField.generate(stars,seed)){
            float core=s.size*starScale*density*.75f,halo=s.size>1.2f?s.size*starScale*density*2.6f:0,reach=Math.max(core,halo),x=s.x*w,y=s.y*h;
            if(!inShape(x,y,reach+density,w,h,corner))continue;
            int alpha=starAlpha(s.glow,inText(x,y,reach,w,h,padX,padY));
            spots.add(new Spot(x,y,core,halo,alpha<<24|starColor,halo>0?haloAlpha(alpha)<<24|haloColor:0));
        }
        return spots.toArray(new Spot[0]);
    }
    /** Alpha of a star of glow 0..1: its share for the padding, capped at textStar when it reaches into the text zone. */
    int starAlpha(float glow,boolean inText){int a=Math.round(Math.max(0,Math.min(1,glow))*edgeStar);return inText?Math.min(a,textStar):a;}
    /** A star's halo (only the rare large ones have one) is a sixth of its core's alpha. */
    static int haloAlpha(int starAlpha){return starAlpha/6;}
    /** Whether a circle at (x, y) of radius r touches the text zone: the w x h panel inside padX and padY. Pixels. */
    static boolean inText(float x,float y,float r,float w,float h,float padX,float padY){return x+r>padX&&x-r<w-padX&&y+r>padY&&y-r<h-padY;}
    /** Whether a circle at (x, y) of radius r lies inside the w x h panel with rounded corners of the given radius. Pixels. */
    static boolean inShape(float x,float y,float r,float w,float h,float corner){
        if(x-r<0||y-r<0||x+r>w||y+r>h)return false;
        float c=Math.max(0,Math.min(corner,Math.min(w,h)/2)),cx=Math.max(c,Math.min(w-c,x)),cy=Math.max(c,Math.min(h-c,y)),dx=x-cx,dy=y-cy;
        return dx==0||dy==0||Math.sqrt(dx*dx+dy*dy)+r<=c;
    }

    /**
     * The colour at (x, y) of a w x h panel, in pixels, once haze and horizon lie over the opaque glass colour under them:
     * the gradients ClockGlassDrawable draws, worked out by hand. Stars and the edge glow are not included.
     */
    int at(int glass,float x,float y,float w,float h,float density,float padY){
        int c=glass;
        for(SkyStyle.Glow g:haze){
            double dx=x-w*g.x,dy=y-h*g.y,t=Math.toRadians(-g.angle),rx=dx*Math.cos(t)-dy*Math.sin(t),ry=(dx*Math.sin(t)+dy*Math.cos(t))/g.squash;
            c=over(c,fade(g.color,1-Math.sqrt(rx*rx+ry*ry)/Math.max(1,w*g.radius)));
        }
        float[] stops=horizonStops(w,density,padY);
        if(stops==null)return c;
        float depth=horizonDepth(density,padY),r=w*horizon.radius;double d=Math.hypot(x-w/2,y-(h-depth+r));
        int[] colors=horizonColors();
        for(int i=1;i<stops.length;i++)if(d<=stops[i]){
            float span=stops[i]-stops[i-1];return over(c,lerp(colors[i-1],colors[i],span<=0?1:(float)((d-stops[i-1])/span)));
        }
        return c;
    }
    /** The horizon gradient's stops in pixels from the disc's centre, for a panel w wide; null for none or a panel too narrow. */
    float[] horizonStops(float w,float density,float padY){
        if(horizon==null)return null;
        float r=w*horizon.radius,rim=Math.max(1,horizon.rimDp*density),deep=r-Math.max(horizonDepth(density,padY),rim+2);
        if(deep<=0)return null;
        return new float[]{0,deep,r-rim-1,r-rim,r,r+1,r+Math.max(1,horizon.haloDp*density)};
    }
    /** The colours at horizonStops: dark deep down, lit at the edge, the rim, the atmosphere fading out. */
    int[] horizonColors(){return new int[]{horizon.dark,horizon.dark,horizon.lit,horizon.rim,horizon.rim,horizon.halo,horizon.halo&0x00FFFFFF};}
    /** A star at its text zone cap with its halo, over c: the most a star adds where the clock is. */
    int starOver(int c){return stars>0?over(over(c,haloAlpha(textStar)<<24|haloColor),textStar<<24|starColor):c;}

    /** src drawn over the opaque dst with source-over blending, as the canvas does: an opaque colour. */
    static int over(int dst,int src){
        int a=src>>>24;if(a==0)return dst|0xFF000000;
        int r=mix((dst>>16)&255,(src>>16)&255,a),g=mix((dst>>8)&255,(src>>8)&255,a),b=mix(dst&255,src&255,a);
        return 0xFF000000|r<<16|g<<8|b;
    }
    private static int mix(int d,int s,int a){return Math.round(d+(s-d)*a/255f);}
    /** c with its alpha times share, 0 to 1. */
    static int fade(int c,double share){return (int)Math.round((c>>>24)*Math.max(0,Math.min(1,share)))<<24|(c&0xFFFFFF);}
    /** ARGB a to b by t, 0 to 1, each channel apart, as gradients interpolate. */
    static int lerp(int a,int b,float t){
        float u=Math.max(0,Math.min(1,t));int out=0;
        for(int shift=24;shift>=0;shift-=8){int x=(a>>>shift)&255,y=(b>>>shift)&255;out|=Math.round(x+(y-x)*u)<<shift;}
        return out;
    }
}
