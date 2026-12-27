package id.dot.launcher;

import java.util.*;

public final class WallpaperColorsTest {
    private static int n;
    private static final int FALLBACK=0xFFB7CCFF;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    // Independent of WallpaperColors: WCAG 2 relative luminance as in LauncherUxTest.
    private static double channel(int c){double f=c/255.0;return f<=.04045?f/12.92:Math.pow((f+.055)/1.055,2.4);}
    private static double lum(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    private static double contrast(int a,int b){double x=lum(a),y=lum(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    private static int chroma(int c){int r=(c>>16)&255,g=(c>>8)&255,b=c&255;return Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));}
    private static double hue(int c){
        double r=((c>>16)&255),g=((c>>8)&255),b=(c&255),max=Math.max(r,Math.max(g,b)),d=max-Math.min(r,Math.min(g,b));
        if(d==0)return 0;
        double h=max==r?60*((g-b)/d):max==g?60*((b-r)/d+2):60*((r-g)/d+4);
        return (h+360)%360;
    }
    private static double hueDistance(double a,double b){double d=Math.abs(a-b)%360;return Math.min(d,360-d);}
    private static int rgb(int r,int g,int b){return 0xFF000000|Math.max(0,Math.min(255,r))<<16|Math.max(0,Math.min(255,g))<<8|Math.max(0,Math.min(255,b));}
    private static int[] solid(int color,int w,int h){int[] p=new int[w*h];Arrays.fill(p,color);return p;}
    /** Every contrast rule of the launcher palettes, plus opacity of all seven colors. */
    private static void rules(LauncherPalette p,String desc){
        check(contrast(p.primary,p.surface)>=4.5,"primary vs surface "+desc);
        check(contrast(p.primary,p.panel)>=4.5,"primary vs panel "+desc);
        check(contrast(p.secondary,p.card)>=4.5,"secondary vs card "+desc);
        check(contrast(p.secondary,p.panel)>=4.5,"secondary vs panel "+desc);
        check(contrast(p.accent,p.card)>=4.5,"accent vs card "+desc);
        check(contrast(0xFF10131C,p.accent)>=4.5,"selected label vs accent "+desc);
        check(contrast(p.accent,p.surface)>=4.5,"accent vs surface "+desc);
        check(contrast(p.primary,p.card)>=4.5,"primary vs card "+desc);
        check(contrast(p.secondary,p.surface)>=4.5,"secondary vs surface "+desc);
        boolean opaque=true;for(int c:new int[]{p.surface,p.card,p.panel,p.stroke,p.primary,p.secondary,p.accent})opaque&=(c>>>24)==255;
        check(opaque,"opaque "+desc);
    }
    public static void main(String[] args){
        sampling();
        accents();
        palettes();
        sweep();
        System.out.println("WallpaperColors: "+n+" checks passed");
    }

    private static void sampling(){
        check(WallpaperColors.sample(null,10,10).length==0&&WallpaperColors.sample(new int[0],0,0).length==0,"missing pixels");
        check(WallpaperColors.sample(new int[99],10,10).length==0&&WallpaperColors.sample(new int[10],-2,-5).length==0&&WallpaperColors.sample(new int[10],10,0).length==0,"short array or bad size");
        int[] tiny={1,2,3,4,5,6};
        check(Arrays.equals(WallpaperColors.sample(tiny,3,2),tiny)&&WallpaperColors.sample(new int[]{7},1,1).length==1,"small images are read whole");
        int[] phone=new int[1080*2400];
        int count=WallpaperColors.sample(phone,1080,2400).length;
        check(count<=64*64&&count>=60*60,"phone wallpaper sampled at about 64x64: "+count);
        check(WallpaperColors.sample(new int[4000],4000,1).length<=64&&WallpaperColors.sample(new int[4000],1,4000).length<=64,"long strips capped");
        check(WallpaperColors.sample(new int[65*65],65,65).length<=64*64,"just over the sample size");
        // The lattice sits in the middle of each step, so a fine checkerboard is read from its odd cells only.
        int[] grid=new int[128*128];for(int y=0;y<128;y++)for(int x=0;x<128;x++)grid[y*128+x]=x%2==1&&y%2==1?0xFFFF0000:0xFF000000;
        boolean red=true;for(int c:WallpaperColors.sample(grid,128,128))red&=c==0xFFFF0000;
        check(red,"lattice centered in each step");
    }

    private static void accents(){
        int blue=WallpaperColors.accent(solid(0xFF0000FF,100,100),100,100,FALLBACK);
        int red=WallpaperColors.accent(solid(0xFFFF0000,100,100),100,100,FALLBACK);
        int green=WallpaperColors.accent(solid(0xFF00FF00,100,100),100,100,FALLBACK);
        check(blue==0xFF0000FF&&red==0xFFFF0000&&green==0xFF00FF00,"pure colors picked as they are");
        check(WallpaperColors.accent(new int[]{0xFFFF0000},1,1,FALLBACK)==0xFFFF0000,"single pixel");
        check(WallpaperColors.accent(new int[]{0xFF808080},1,1,FALLBACK)==FALLBACK,"single grey pixel");
        check(WallpaperColors.accent(new int[0],0,0,FALLBACK)==FALLBACK&&WallpaperColors.accent(null,5,5,FALLBACK)==FALLBACK&&WallpaperColors.accent(new int[3],5,5,FALLBACK)==FALLBACK,"empty, missing or short input");
        Random rnd=new Random(11);
        int[] grey=new int[200*150];for(int i=0;i<grey.length;i++){int v=20+rnd.nextInt(220),d=rnd.nextInt(30);grey[i]=rgb(v,v+d/2,v+d);}
        check(WallpaperColors.accent(grey,200,150,FALLBACK)==FALLBACK,"grey only falls back");
        check(WallpaperColors.accent(grey,200,150,0x12345678)==0x12345678,"fallback returned unchanged");
        int[] black=new int[64*64];for(int i=0;i<black.length;i++)black[i]=rgb(rnd.nextInt(48),0,rnd.nextInt(30));
        check(WallpaperColors.accent(solid(0xFF000000,64,64),64,64,FALLBACK)==FALLBACK&&WallpaperColors.accent(black,64,64,FALLBACK)==FALLBACK,"black and near-black fall back");
        int[] white=new int[64*64];for(int i=0;i<white.length;i++)white[i]=rgb(255,218+rnd.nextInt(38),218+rnd.nextInt(38));
        check(WallpaperColors.accent(solid(0xFFFFFFFF,64,64),64,64,FALLBACK)==FALLBACK&&WallpaperColors.accent(white,64,64,FALLBACK)==FALLBACK,"white and near-white fall back");
        check(WallpaperColors.accent(solid(0x00FF0000,32,32),32,32,FALLBACK)==FALLBACK&&WallpaperColors.accent(solid(0x7FFF0000,32,32),32,32,FALLBACK)==FALLBACK,"transparent pixels ignored");
        check(WallpaperColors.accent(solid(0x80FF0000,32,32),32,32,FALLBACK)==0xFFFF0000,"mostly opaque pixels count, accent is opaque");

        // Photo-like sunset: noisy blue sky gradient, orange horizon, dark ground.
        int w=240,h=400;int[] sky=new int[w*h],dusk=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int nr=rnd.nextInt(25)-12,ng=rnd.nextInt(25)-12,nb=rnd.nextInt(25)-12;double t=y/240.0,u=(y-240)/40.0,v=y/100.0,s=(y-100)/300.0;
            sky[y*w+x]=y<240?rgb((int)(25+95*t)+nr,(int)(45+115*t)+ng,(int)(110+110*t)+nb):y<280?rgb(240+(int)(10*u)+nr,140+(int)(40*u)+ng,60+(int)(30*u)+nb):rgb(25+nr/2,20+ng/2,15+nb/2);
            dusk[y*w+x]=y<100?rgb((int)(25+95*v)+nr,(int)(45+115*v)+ng,(int)(110+110*v)+nb):rgb(235+(int)(15*s)+nr,120+(int)(60*s)+ng,50+(int)(30*s)+nb);
        }
        int skyAccent=WallpaperColors.accent(sky,w,h,FALLBACK),duskAccent=WallpaperColors.accent(dusk,w,h,FALLBACK);
        check(skyAccent!=FALLBACK&&hueDistance(hue(skyAccent),221)<=8&&chroma(skyAccent)>=60,"sky dominates the sunset: "+Integer.toHexString(skyAccent));
        check(duskAccent!=FALLBACK&&hueDistance(hue(duskAccent),30)<=8&&chroma(duskAccent)>=120,"large orange area wins: "+Integer.toHexString(duskAccent));
        check(WallpaperColors.accent(sky,w,h,FALLBACK)==skyAccent,"same picture, same accent");
        rules(WallpaperColors.fromWallpaper(sky,w,h,FALLBACK),"sky");rules(WallpaperColors.fromWallpaper(dusk,w,h,FALLBACK),"dusk");

        // Saturation and population both weigh in; a speck of color is not enough.
        int vivid=rgb(220,30,30),muted=rgb(100,110,150);
        check(hueDistance(hue(WallpaperColors.accent(mix(vivid,muted,40),64,64,FALLBACK)),0)<=3,"vivid 40% beats muted 60%");
        check(hueDistance(hue(WallpaperColors.accent(mix(vivid,muted,10),64,64,FALLBACK)),hue(muted))<=3,"muted 90% beats vivid 10%");
        int grey50=0xFF808080;
        check(WallpaperColors.accent(mix(vivid,grey50,0.5),64,64,FALLBACK)==FALLBACK,"0.5% color on grey falls back");
        check(hueDistance(hue(WallpaperColors.accent(mix(vivid,grey50,5),64,64,FALLBACK)),0)<=3,"5% color on grey is picked");
        // Hues near 0/360 are averaged on the circle.
        int[] wrap=new int[64*64];for(int i=0;i<wrap.length;i++)wrap[i]=i%2==0?rgb(255,0,40):rgb(255,40,0);
        double wrapHue=hue(WallpaperColors.accent(wrap,64,64,FALLBACK));
        check(hueDistance(wrapHue,0)<=2,"red across the hue seam: "+wrapHue);
    }
    /** 64x64 image with the given percentage of a, spread evenly, the rest b. */
    private static int[] mix(int a,int b,double percent){
        int[] p=new int[64*64];int count=(int)Math.round(p.length*percent/100);
        for(int i=0;i<p.length;i++)p[i]=b;
        for(int k=0;k<count;k++)p[(int)((long)k*p.length/count)]=a;
        return p;
    }

    private static void palettes(){
        for(int[] c:new int[][]{{0xFF0000FF,240},{0xFFFF0000,0},{0xFF00FF00,120}}){
            LauncherPalette p=WallpaperColors.fromWallpaper(solid(c[0],50,50),50,50,FALLBACK);
            rules(p,Integer.toHexString(c[0]));
            check(hueDistance(hue(p.accent),c[1])<=3&&hueDistance(hue(p.panel),c[1])<=8&&hueDistance(hue(p.secondary),c[1])<=8,"palette tinted toward "+c[1]);
            check(chroma(p.surface)<=16&&chroma(p.panel)<=30&&chroma(p.panel)>0,"tint is slight "+c[1]);
            check(lum(p.surface)<lum(p.card)&&lum(p.card)<lum(p.panel)&&lum(p.panel)<lum(p.stroke)&&lum(p.secondary)<lum(p.primary),"surfaces get lighter, primary brightest "+c[1]);
        }
        check(WallpaperColors.fromWallpaper(solid(0xFF0000FF,8,8),8,8,FALLBACK).accent!=0xFF0000FF,"dark blue accent lifted");
        LauncherPalette fallback=WallpaperColors.fromWallpaper(solid(0xFF777777,8,8),8,8,FALLBACK);
        check(fallback.accent==FALLBACK&&hueDistance(hue(fallback.panel),hue(FALLBACK))<=8,"fallback accent kept and used for the tint");
        rules(fallback,"fallback");
        LauncherPalette neutral=WallpaperColors.palette(0xFF999999);
        check(chroma(neutral.surface)==0&&chroma(neutral.panel)==0&&chroma(neutral.primary)==0,"grey accent gives neutral surfaces");
        rules(neutral,"grey accent");
        rules(WallpaperColors.palette(0x00000000),"transparent black accent");
        for(int i=0;i<LauncherPalette.THEMES.length;i++){
            LauncherPalette t=LauncherPalette.get(i),p=WallpaperColors.palette(t.accent);
            rules(p,"theme accent "+i);
            check(p.accent==t.accent,"theme accent "+i+" already passes and is kept");
        }
        LauncherPalette custom=LauncherPalette.custom(1,2,3,4,5,6,7);
        check(custom.surface==1&&custom.card==2&&custom.panel==3&&custom.stroke==4&&custom.primary==5&&custom.secondary==6&&custom.accent==7,"custom keeps the field order");
        check(LauncherPalette.THEMES.length==7&&LauncherPalette.get(0).surface==0xFF10131C&&LauncherPalette.get(LauncherPalette.KOSMOS).accent==0xFF7CC4FF,"built-in themes untouched");
        Random rnd=new Random(3);boolean same=true;
        for(int i=0;i<2000;i++){int a=rnd.nextInt()|0xFF000000,b=rnd.nextInt()|0xFF000000;same&=Math.abs(WallpaperColors.contrast(a,b)-contrast(a,b))<1e-9;}
        check(same&&Math.abs(WallpaperColors.contrast(0xFF000000,0xFFFFFFFF)-21)<1e-9&&WallpaperColors.contrast(0xFF336699,0xFF336699)==1,"contrast matches WCAG");
    }

    /** Every rule for many hues, saturations and lightness values, both as an accent and as a solid wallpaper. */
    private static void sweep(){
        int palettes=0,picked=0;
        for(int h=0;h<360;h+=6)for(int s=0;s<=4;s++)for(int l=0;l<=20;l++){
            float hue=h,sat=s/4f,light=l/20f;int color=hsl(hue,sat,light);String desc=h+"/"+sat+"/"+light;
            LauncherPalette p=WallpaperColors.palette(color);rules(p,"accent "+desc);palettes++;
            if(sat>=.5f&&light>=.15f&&light<=.85f)check(hueDistance(hue(p.accent),hue(color))<=6,"accent keeps its hue "+desc);
            LauncherPalette w=WallpaperColors.fromWallpaper(solid(color,8,8),8,8,FALLBACK);rules(w,"wallpaper "+desc);
            int r=(color>>16)&255,g=(color>>8)&255,b=color&255,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
            boolean vivid=max>=48&&min<=217&&max-min>=38;
            int accent=WallpaperColors.accent(solid(color,8,8),8,8,FALLBACK);
            check(vivid?accent!=FALLBACK&&Math.abs(((accent>>16)&255)-r)<=2&&Math.abs(((accent>>8)&255)-g)<=2&&Math.abs((accent&255)-b)<=2:accent==FALLBACK,"solid wallpaper accent "+desc);
            if(vivid)picked++;
        }
        check(palettes==60*5*21&&picked>2000,"sweep size: "+palettes+" palettes, "+picked+" vivid");
    }
    /** Test-side HSL to RGB, written independently of WallpaperColors. */
    private static int hsl(float h,float s,float l){
        double q=l<.5?l*(1+s):l+s-l*s,p=2*l-q;
        return rgb((int)Math.round(255*part(p,q,h/360.0+1/3.0)),(int)Math.round(255*part(p,q,h/360.0)),(int)Math.round(255*part(p,q,h/360.0-1/3.0)));
    }
    private static double part(double p,double q,double t){
        if(t<0)t+=1;if(t>1)t-=1;
        return t<1/6.0?p+(q-p)*6*t:t<.5?q:t<2/3.0?p+(q-p)*(2/3.0-t)*6:p;
    }
}
