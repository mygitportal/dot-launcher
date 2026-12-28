package id.dot.launcher;

import java.util.Arrays;

/**
 * Theme colors derived offline from wallpaper pixels: an accent, then a dark palette tinted toward its hue.
 * Contrast is the WCAG 2 ratio of relative luminances. No Android dependencies.
 */
final class WallpaperColors {
    static final int SAMPLE=64,BUCKETS=36,INK=0xFF10131C;
    static final double MIN_CONTRAST=4.5,MIN_SHARE=.01;
    private WallpaperColors(){}

    /** Pixels on an even lattice, at most SAMPLE x SAMPLE; empty when the array is missing or shorter than width*height. */
    static int[] sample(int[] argb,int width,int height){
        if(argb==null||width<=0||height<=0||(long)width*height>argb.length)return new int[0];
        int stepX=1+(width-1)/SAMPLE,stepY=1+(height-1)/SAMPLE;
        int[] out=new int[(1+(width-1)/stepX)*(1+(height-1)/stepY)];int n=0;
        for(int y=stepY/2;y<height;y+=stepY)for(int x=stepX/2;x<width;x+=stepX)out[n++]=argb[y*width+x];
        return n==out.length?out:Arrays.copyOf(out,n);
    }
    /**
     * The wallpaper's most prominent vivid color, or fallback unchanged when it has none.
     * Transparent, near-black, near-white and grey pixels are ignored. The rest are bucketed by hue, each adding its chroma
     * (saturation independent of lightness), so area and vividness both count. The best three adjacent buckets must hold
     * at least MIN_SHARE of the opaque samples; their weighted mean hue, saturation and lightness form the accent.
     */
    static int accent(int[] argb,int width,int height,int fallback){
        double[] weight=new double[BUCKETS],cos=new double[BUCKETS],sin=new double[BUCKETS],sat=new double[BUCKETS],light=new double[BUCKETS];
        int opaque=0;
        for(int c:sample(argb,width,height)){
            if((c>>>24)<128)continue;
            opaque++;
            int r=(c>>16)&255,g=(c>>8)&255,b=c&255,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
            if(max<48||min>217||max-min<38)continue;
            float[] hsl=hsl(c);double w=(max-min)/255.0,angle=Math.toRadians(hsl[0]);
            int k=Math.min(BUCKETS-1,(int)(hsl[0]*BUCKETS/360));
            weight[k]+=w;cos[k]+=w*Math.cos(angle);sin[k]+=w*Math.sin(angle);sat[k]+=w*hsl[1];light[k]+=w*hsl[2];
        }
        int best=-1;double score=0;
        for(int k=0;k<BUCKETS;k++){
            double s=weight[(k+BUCKETS-1)%BUCKETS]+weight[k]+weight[(k+1)%BUCKETS];
            if(s>score){score=s;best=k;}
        }
        if(best<0||score<MIN_SHARE*opaque)return fallback;
        double w=0,x=0,y=0,s=0,l=0;
        for(int d=-1;d<=1;d++){int k=(best+d+BUCKETS)%BUCKETS;w+=weight[k];x+=cos[k];y+=sin[k];s+=sat[k];l+=light[k];}
        return fromHsl((float)((Math.toDegrees(Math.atan2(y,x))+360)%360),(float)(s/w),(float)(l/w));
    }
    /**
     * Opaque dark palette whose surfaces, stroke and text carry a slight tint of the accent's hue. Primary and secondary text
     * reach MIN_CONTRAST on surface, card and panel; the accent reaches it on surface and card and under INK labels.
     * A color that falls short keeps its hue and saturation and gets lighter in small steps until every rule holds.
     */
    static LauncherPalette palette(int accent){
        float[] a=hsl(accent);float h=a[0],tint=Math.min(.25f,a[1]*.35f);
        int surface=fromHsl(h,tint,.08f),card=fromHsl(h,tint,.12f),panel=fromHsl(h,tint,.17f),stroke=fromHsl(h,tint*.9f,.26f);
        int primary=lift(fromHsl(h,tint*2,.96f),surface,card,panel),secondary=lift(fromHsl(h,tint*.8f,.72f),surface,card,panel);
        return LauncherPalette.custom(surface,card,panel,stroke,primary,secondary,lift(accent|0xFF000000,surface,card,INK));
    }
    static LauncherPalette fromWallpaper(int[] argb,int width,int height,int fallbackAccent){return palette(accent(argb,width,height,fallbackAccent));}
    /** WCAG 2 contrast ratio of two opaque colors, from 1 to 21. */
    static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    /**
     * Every contrast rule the launcher palettes meet, so a palette from elsewhere (a backup, a pref) is shown only if it is
     * as readable: all seven colors opaque; primary and secondary text MIN_CONTRAST on surface, card and panel; the accent
     * MIN_CONTRAST on surface and card and under INK labels, and 3 on panel badges. palette() always passes.
     */
    static boolean legible(LauncherPalette p){
        if(p==null)return false;
        for(int c:new int[]{p.surface,p.card,p.panel,p.stroke,p.primary,p.secondary,p.accent})if((c>>>24)!=255)return false;
        return contrasts(p.primary,p.surface,p.card,p.panel)&&contrasts(p.secondary,p.surface,p.card,p.panel)
            &&contrasts(p.accent,p.surface,p.card,INK)&&contrast(p.accent,p.panel)>=3;
    }
    /** The decoder's inSampleSize for reading a width x height image small: a power of two that keeps the short side at least SAMPLE, 1 for small images. */
    static int sampleSize(int width,int height){
        int shortSide=Math.min(width,height),s=1;
        while(s<1024&&shortSide/(s*2)>=SAMPLE)s*=2;
        return s;
    }

    /** The color itself when it already contrasts with every background, else the first lighter step that does; white always does. */
    private static int lift(int color,int... backgrounds){
        if(contrasts(color,backgrounds))return color;
        float[] hsl=hsl(color);
        for(float l=hsl[2];l<1;l+=.01f){int c=fromHsl(hsl[0],hsl[1],l);if(contrasts(c,backgrounds))return c;}
        return 0xFFFFFFFF;
    }
    private static boolean contrasts(int color,int... backgrounds){
        for(int b:backgrounds)if(contrast(color,b)<MIN_CONTRAST)return false;
        return true;
    }
    private static double luminance(int c){return .2126*linear((c>>16)&255)+.7152*linear((c>>8)&255)+.0722*linear(c&255);}
    private static double linear(int channel){double f=channel/255.0;return f<=.04045?f/12.92:Math.pow((f+.055)/1.055,2.4);}
    /** {hue 0..360, saturation 0..1, lightness 0..1}; alpha is ignored. */
    private static float[] hsl(int c){
        float r=((c>>16)&255)/255f,g=((c>>8)&255)/255f,b=(c&255)/255f;
        float max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b)),l=(max+min)/2,d=max-min;
        if(d==0)return new float[]{0,0,l};
        float h=max==r?(g-b)/d:max==g?(b-r)/d+2:(r-g)/d+4;
        return new float[]{(h*60+360)%360,Math.min(1,d/(1-Math.abs(2*l-1))),l};
    }
    /** Opaque color; lightness 0 is black and 1 is white for any hue and saturation. */
    private static int fromHsl(float h,float s,float l){
        float c=(1-Math.abs(2*l-1))*s,p=(h%360+360)%360/60,x=c*(1-Math.abs(p%2-1)),m=l-c/2,r,g,b;
        if(p<1){r=c;g=x;b=0;}else if(p<2){r=x;g=c;b=0;}else if(p<3){r=0;g=c;b=x;}
        else if(p<4){r=0;g=x;b=c;}else if(p<5){r=x;g=0;b=c;}else{r=c;g=0;b=x;}
        return 0xFF000000|channel(r+m)<<16|channel(g+m)<<8|channel(b+m);
    }
    private static int channel(float v){return Math.max(0,Math.min(255,Math.round(v*255)));}
}
