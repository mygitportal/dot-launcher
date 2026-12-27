package id.dot.launcher;
import java.util.*;

/** Dari foto: the palette value, the photo palette's pref text, which palettes are readable enough, and the dialog style it borrows. */
public final class PhotoPaletteTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    // Independent of WallpaperColors and LauncherPalette: WCAG 2 contrast and hue, as in the other tests.
    private static double channel(int c){double f=c/255.0;return f<=.04045?f/12.92:Math.pow((f+.055)/1.055,2.4);}
    private static double lum(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    private static double contrast(int a,int b){double x=lum(a),y=lum(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    private static double hue(int c){
        double r=(c>>16)&255,g=(c>>8)&255,b=c&255,max=Math.max(r,Math.max(g,b)),d=max-Math.min(r,Math.min(g,b));
        if(d==0)return -1;
        double h=max==r?60*((g-b)/d):max==g?60*((b-r)/d+2):60*((r-g)/d+4);
        return (h+360)%360;
    }
    private static double distance(double a,double b){double d=Math.abs(a-b)%360;return Math.min(d,360-d);}
    private static int rgb(int r,int g,int b){return 0xFF000000|Math.max(0,Math.min(255,r))<<16|Math.max(0,Math.min(255,g))<<8|Math.max(0,Math.min(255,b));}
    /** The rules of LauncherUxTest, UiOverhaulTest and WallpaperColorsTest together. */
    private static boolean rules(LauncherPalette p){
        for(int c:new int[]{p.surface,p.card,p.panel,p.stroke,p.primary,p.secondary,p.accent})if((c>>>24)!=255)return false;
        for(int text:new int[]{p.primary,p.secondary})for(int bg:new int[]{p.surface,p.card,p.panel})if(contrast(text,bg)<4.5)return false;
        return contrast(p.accent,p.surface)>=4.5&&contrast(p.accent,p.card)>=4.5&&contrast(0xFF10131C,p.accent)>=4.5&&contrast(p.accent,p.panel)>=3;
    }
    public static void main(String[] args){
        model();
        text();
        legibility();
        sampling();
        dialogs();
        System.out.println("PhotoPalette: "+n+" checks passed");
    }

    private static void model(){
        int photo=LauncherPalette.PHOTO;LauncherPalette midnight=LauncherPalette.THEMES[LauncherPalette.MIDNIGHT];
        // Without a photo palette Dari foto is still a valid value: Midnight's colours, and the derived look of a plain palette.
        check(LauncherPalette.photo()==null&&LauncherPalette.get(photo).sameColors(midnight),"no photo palette: Midnight's colours");
        check(!LauncherPalette.cosmic(photo)&&Decor.resolve(-1,photo)==Decor.PLAIN&&ClockStyle.resolve(-1,false,LauncherPalette.cosmic(photo))==ClockStyle.CLASSIC,"a plain palette's Hiasan and clock");
        check(WallpaperPolicy.backdrop(-1,false,photo)==WallpaperPolicy.BACKDROP_THEME&&WallpaperPolicy.backdrop(-1,true,photo)==WallpaperPolicy.BACKDROP_PHOTO,"a plain palette's Latar");
        for(int i=0;i<LauncherPalette.THEMES.length;i++)check(LauncherPalette.colorsVersion(i)==0,"fixed colours never change "+i);
        int before=LauncherPalette.colorsVersion(photo);
        LauncherPalette sky=WallpaperColors.palette(0xFF3D7BE0),dusk=WallpaperColors.palette(0xFFF08A3C);
        check(LauncherPalette.setPhoto(sky),"a first photo palette is a change");
        check(LauncherPalette.photo()==sky&&LauncherPalette.get(photo)==sky,"get(PHOTO) is the photo palette");
        int first=LauncherPalette.colorsVersion(photo);
        check(first!=before,"the colours version moves with it");
        check(!LauncherPalette.setPhoto(LauncherPalette.parse(LauncherPalette.format(sky)))&&LauncherPalette.colorsVersion(photo)==first,"the same colours again are no change");
        check(LauncherPalette.setPhoto(dusk)&&LauncherPalette.get(photo)==dusk&&LauncherPalette.colorsVersion(photo)!=first,"new colours are a change");
        for(int i=0;i<LauncherPalette.THEMES.length;i++)check(LauncherPalette.get(i)==LauncherPalette.THEMES[i]&&LauncherPalette.colorsVersion(i)==0,"the fixed palettes are untouched "+i);
        check(LauncherPalette.setPhoto(null)&&LauncherPalette.photo()==null&&LauncherPalette.get(photo).sameColors(midnight),"none again: Midnight's colours");
        check(!LauncherPalette.setPhoto(null),"none twice is no change");
        LauncherPalette copy=LauncherPalette.custom(sky.surface,sky.card,sky.panel,sky.stroke,sky.primary,sky.secondary,sky.accent);
        check(copy.sameColors(sky)&&!copy.sameColors(dusk)&&!copy.sameColors(null),"sameColors compares the seven colours");
    }

    private static void text(){
        check(LauncherPalette.format(LauncherPalette.THEMES[LauncherPalette.MIDNIGHT]).equals("#FF10131C,#FF171E2C,#FF20283A,#FF313B50,#FFF5F7FF,#FFA6B1C6,#FFB7CCFF"),"Midnight as text, in field order");
        for(LauncherPalette p:LauncherPalette.THEMES){
            String t=LauncherPalette.format(p);
            check(t.matches("(#FF[0-9A-F]{6},){6}#FF[0-9A-F]{6}"),"seven opaque colours: "+t);
            check(LauncherPalette.parse(t).sameColors(p),"round trip "+t);
        }
        Random rnd=new Random(7);
        for(int i=0;i<2000;i++){
            LauncherPalette p=WallpaperColors.palette(rnd.nextInt());
            check(LauncherPalette.parse(LauncherPalette.format(p)).sameColors(p),"round trip of a photo palette");
        }
        check(LauncherPalette.parse("#ff10131c,#ff171e2c,#ff20283a,#ff313b50,#fff5f7ff,#ffa6b1c6,#ffb7ccff").sameColors(LauncherPalette.THEMES[0]),"lower-case digits read too");
        String good="#FF10131C,#FF171E2C,#FF20283A,#FF313B50,#FFF5F7FF,#FFA6B1C6,#FFB7CCFF";
        for(String bad:new String[]{null,"","garbage",good+",",","+good,good+",#FF000000",good.substring(10),good.replace("#FFB7CCFF","#7FB7CCFF"),good.replace("#FF10131C","#0010131C"),
                good.replace("#FF10131C","FF10131C"),good.replace("#FF10131C","#10131C"),good.replace("#FF10131C","#FF10131G"),good.replace("#FF10131C","#FF10131C0"),
                good.replace("#FF10131C"," #FF10131C"),good.replace(',',';'),good.replace("#FF10131C","#+F10131C"),"#FF10131C,,#FF20283A,#FF313B50,#FFF5F7FF,#FFA6B1C6,#FFB7CCFF"})
            check(LauncherPalette.parse(bad)==null,"not a palette: "+bad);
        // The pref reader: invalid text, or colours that are not readable enough, mean no photo palette.
        LauncherPalette sky=WallpaperColors.palette(0xFF3D7BE0);
        check(LauncherPalette.usePhoto(LauncherPalette.format(sky))&&LauncherPalette.get(LauncherPalette.PHOTO).sameColors(sky),"a saved palette is used");
        check(!LauncherPalette.usePhoto(LauncherPalette.format(sky)),"reading it again changes nothing");
        check(LauncherPalette.usePhoto("garbage")&&LauncherPalette.photo()==null,"an invalid text is none");
        check(!LauncherPalette.usePhoto(null)&&LauncherPalette.photo()==null,"a missing pref is none");
        LauncherPalette grey=LauncherPalette.custom(0xFF202020,0xFF242424,0xFF282828,0xFF303030,0xFF505050,0xFF404040,0xFF606060);
        check(!LauncherPalette.usePhoto(LauncherPalette.format(grey))&&LauncherPalette.photo()==null,"an unreadable palette is none");
    }

    private static void legibility(){
        for(LauncherPalette p:LauncherPalette.THEMES)check(WallpaperColors.legible(p)&&rules(p),"fixed palette readable");
        Random rnd=new Random(19);
        for(int i=0;i<20000;i++){
            int accent=rnd.nextInt();LauncherPalette p=WallpaperColors.palette(accent);
            check(WallpaperColors.legible(p)&&rules(p),"photo palette readable "+Integer.toHexString(accent));
        }
        // Hand-made palettes on both sides of the thresholds: legible agrees with the rules, computed independently.
        int passed=0,failed=0;
        for(int i=0;i<40000;i++){
            int base=rnd.nextInt(70),step=rnd.nextInt(12);
            int surface=rgb(base,base+rnd.nextInt(8),base+rnd.nextInt(16)),card=rgb(base+step,base+step,base+step+4),panel=rgb(base+2*step,base+2*step,base+2*step+6);
            int primary=rgb(150+rnd.nextInt(106),150+rnd.nextInt(106),150+rnd.nextInt(106)),secondary=rgb(90+rnd.nextInt(130),90+rnd.nextInt(130),90+rnd.nextInt(130));
            int accent=rgb(60+rnd.nextInt(196),60+rnd.nextInt(196),60+rnd.nextInt(196)),stroke=rgb(base+3*step,base+3*step,base+3*step);
            if(rnd.nextInt(40)==0)accent&=0x7FFFFFFF;
            LauncherPalette p=LauncherPalette.custom(surface,card,panel,stroke,primary,secondary,accent);
            boolean expected=rules(p);check(WallpaperColors.legible(p)==expected,"legible agrees with the rules "+LauncherPalette.format(p));
            if(expected)passed++;else failed++;
        }
        check(passed>1000&&failed>1000,"both outcomes covered: "+passed+" readable, "+failed+" not");
        check(!WallpaperColors.legible(null),"no palette");
    }

    /** The small decode for a photo's colours: the short side stays at least WallpaperColors.SAMPLE. */
    private static void sampling(){
        check(WallpaperColors.sampleSize(1220,2712)==16&&WallpaperColors.sampleSize(1280,2772)==16,"a phone-sized photo decodes at 1/16");
        check(WallpaperColors.sampleSize(64,64)==1&&WallpaperColors.sampleSize(127,4000)==1&&WallpaperColors.sampleSize(128,128)==2,"small images are read whole or halved");
        check(WallpaperColors.sampleSize(0,0)==1&&WallpaperColors.sampleSize(-5,100)==1&&WallpaperColors.sampleSize(10,-1)==1,"no size");
        for(int w=1;w<6000;w+=37)for(int h:new int[]{1,63,64,65,500,2712,9000}){
            int s=WallpaperColors.sampleSize(w,h),shortSide=Math.min(w,h);
            check(Integer.bitCount(s)==1&&s<=1024,"a power of two "+w+"x"+h);
            check(s==1?shortSide/2<WallpaperColors.SAMPLE:shortSide/s>=WallpaperColors.SAMPLE&&shortSide/(s*2)<WallpaperColors.SAMPLE,"as small as possible, never under the sample "+w+"x"+h+": "+s);
        }
    }

    private static void dialogs(){
        int photo=LauncherPalette.PHOTO;
        for(int i=0;i<LauncherPalette.THEMES.length;i++){
            check(LauncherPalette.dialogTheme(i)==i,"a fixed palette keeps its own style "+i);
            check(LauncherPalette.closestHue(LauncherPalette.THEMES[i].accent)==i,"each accent is closest to itself "+i);
        }
        for(int bad:new int[]{-1,8,99})check(LauncherPalette.dialogTheme(bad)==LauncherPalette.MIDNIGHT,"invalid value "+bad);
        LauncherPalette.setPhoto(null);
        check(LauncherPalette.dialogTheme(photo)==LauncherPalette.MIDNIGHT,"no photo palette: Midnight's style, as its colours");
        for(int grey:new int[]{0xFF000000,0xFF808080,0xFFFFFFFF,0xFF3A3A3A})check(LauncherPalette.closestHue(grey)==LauncherPalette.MIDNIGHT,"a grey has no hue: Midnight");
        // Every hue: the style whose accent hue is nearest around the circle, the first on a tie; near-ties are skipped.
        int checked=0;
        for(int h=0;h<360;h++)for(int[] c:new int[][]{hsl(h,.75,.62),hsl(h,.4,.5),hsl(h,1,.85)}){
            int color=rgb(c[0],c[1],c[2]);double own=hue(color);if(own<0)continue;
            int expected=-1;double nearest=999,second=999;
            for(int i=0;i<LauncherPalette.THEMES.length;i++){
                double d=distance(own,hue(LauncherPalette.THEMES[i].accent));
                if(d<nearest){second=nearest;nearest=d;expected=i;}else if(d<second)second=d;
            }
            if(second-nearest<.01)continue;
            check(LauncherPalette.closestHue(color)==expected,"hue "+h+" picks "+expected);
            LauncherPalette.setPhoto(WallpaperColors.palette(color));
            check(LauncherPalette.dialogTheme(photo)==LauncherPalette.closestHue(LauncherPalette.get(photo).accent),"Dari foto's style follows the photo accent "+h);
            checked++;
        }
        check(checked>900,"hues checked: "+checked);
        // A few photos by name: red is Dot Mono's, orange Mars', green Forest's, sky blue AMOLED's, violet Nebula's.
        int[][] named={{0xFFE53935,LauncherPalette.MONO},{0xFFF57C00,LauncherPalette.MARS},{0xFF43A047,LauncherPalette.FOREST},{0xFF3D8FE0,LauncherPalette.AMOLED},{0xFFA040E0,LauncherPalette.NEBULA},{0xFF5C6BC0,LauncherPalette.MIDNIGHT}};
        for(int[] c:named){LauncherPalette.setPhoto(WallpaperColors.palette(c[0]));check(LauncherPalette.dialogTheme(photo)==c[1],"photo "+Integer.toHexString(c[0])+" borrows style "+c[1]+", got "+LauncherPalette.dialogTheme(photo));}
        LauncherPalette.setPhoto(null);
    }
    /** Test-side HSL to RGB channels. */
    private static int[] hsl(double h,double s,double l){
        double q=l<.5?l*(1+s):l+s-l*s,p=2*l-q;
        return new int[]{(int)Math.round(255*part(p,q,h/360+1/3.0)),(int)Math.round(255*part(p,q,h/360)),(int)Math.round(255*part(p,q,h/360-1/3.0))};
    }
    private static double part(double p,double q,double t){
        if(t<0)t+=1;if(t>1)t-=1;
        return t<1/6.0?p+(q-p)*6*t:t<.5?q:t<2/3.0?p+(q-p)*(2/3.0-t)*6:p;
    }
}
