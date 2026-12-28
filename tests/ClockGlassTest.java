package id.dot.launcher;

import java.nio.file.*;

/** Hiasan Kosmik on the clock glass: only on Kosmos, Nebula and Mars, static, and the clock text keeps 4.5:1 over it. */
public final class ClockGlassTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static double channel(int c){double f=c/255.0;return f<=.04045?f/12.92:Math.pow((f+.055)/1.055,2.4);}
    private static double lum(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    private static double contrast(int a,int b){double x=lum(a),y=lum(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),java.nio.charset.StandardCharsets.UTF_8));}
    /** Ui.MUTE: the moon phase label of the Fase bulan clock. */
    private static final int MUTE=0xFFA6B1C6;
    /** density, width and height in pixels: Klasik on a 1080 px wide screen, grid clock blocks, another density. */
    private static final float[][] PANELS={{2.75f,1080-88,380},{2.75f,620,300},{2.75f,980,640},{2f,700,260},{3.5f,1300,520},{2.75f,400,330}};
    /** The sky's glows at every 8th pixel of a portrait screen, above the planet limb's atmosphere; the brightest of each channel. */
    private static int brightestSky(SkyStyle sky,int surface){
        int r=0,g=0,b=0;
        for(float[] size:new float[][]{{1080,2400},{1280,2772}}){
            float w=size[0],h=size[1],bottom=sky.limb==null?h:h*sky.limb.top-w*sky.limb.haloWidth;
            for(float y=0;y<=bottom;y+=8)for(float x=0;x<=w;x+=8){
                int c=surface;
                for(SkyStyle.Glow o:sky.glows){
                    double dx=x-w*o.x,dy=y-h*o.y,t=Math.toRadians(-o.angle),rx=dx*Math.cos(t)-dy*Math.sin(t),ry=(dx*Math.sin(t)+dy*Math.cos(t))/o.squash;
                    c=ClockGlassStyle.over(c,ClockGlassStyle.fade(o.color,1-Math.sqrt(rx*rx+ry*ry)/(w*o.radius)));
                }
                // The black hole as SpaceBackdrop paints it: lensed glow, the disk's far half, the shadow, the near half.
                // Its photon ring is a thin line that blurs away like the stars.
                SkyStyle.Hole o=sky.hole;
                if(o!=null){
                    double dx=x-w*o.x,dy=y-h*o.y,hr=w*o.radius,outer=Math.max(hr+1,hr*o.haloScale),disk=Math.max(hr+1,w*o.diskRadius),d=Math.hypot(dx,dy);
                    c=ClockGlassStyle.over(c,d<=hr?o.halo:ClockGlassStyle.fade(o.halo,1-(d-hr)/(outer-hr)));
                    double t=Math.toRadians(-o.angle),lx=dx*Math.cos(t)-dy*Math.sin(t),ly=dx*Math.sin(t)+dy*Math.cos(t),bd=Math.hypot(lx,ly/o.diskSquash);
                    int band=bd<=hr?o.disk:ClockGlassStyle.fade(o.disk,1-(bd-hr)/(disk-hr));
                    if(ly<0)c=ClockGlassStyle.over(c,band);
                    if(d<=hr)c=o.shadow|0xFF000000;
                    if(ly>=0)c=ClockGlassStyle.over(c,band);
                }
                r=Math.max(r,(c>>16)&255);g=Math.max(g,(c>>8)&255);b=Math.max(b,c&255);
            }
        }
        return 0xFF000000|r<<16|g<<8|b;
    }
    public static void main(String[] args)throws Exception{
        // Only glass on, Hiasan Kosmik and a space palette; everything else keeps the plain glass.
        for(int p=0;p<=LauncherPalette.EARTH+1;p++)for(int decor=-1;decor<=2;decor++)for(boolean glass:new boolean[]{false,true}){
            ClockGlassStyle s=ClockGlassStyle.forLook(glass,decor,p);
            boolean expected=glass&&decor==Decor.COSMIC&&LauncherPalette.cosmic(p);
            check((s!=null)==expected,"decoration only for glass, Kosmik and a space palette: palette "+p+" decor "+decor+" glass "+glass);
        }
        check(ClockGlassStyle.forLook(true,Decor.COSMIC,LauncherPalette.KOSMOS)==ClockGlassStyle.KOSMOS&&ClockGlassStyle.forLook(true,Decor.COSMIC,LauncherPalette.NEBULA)==ClockGlassStyle.NEBULA
            &&ClockGlassStyle.forLook(true,Decor.COSMIC,LauncherPalette.MARS)==ClockGlassStyle.MARS&&ClockGlassStyle.forLook(true,Decor.COSMIC,LauncherPalette.BLACK_HOLE)==ClockGlassStyle.BLACK_HOLE
            &&ClockGlassStyle.forLook(true,Decor.COSMIC,LauncherPalette.SUN)==ClockGlassStyle.SUN&&ClockGlassStyle.forLook(true,Decor.COSMIC,LauncherPalette.EARTH)==ClockGlassStyle.EARTH,"each space palette its own decoration");
        ClockGlassStyle k=ClockGlassStyle.KOSMOS,nb=ClockGlassStyle.NEBULA,m=ClockGlassStyle.MARS;
        check(k.edge==(LauncherPalette.get(LauncherPalette.KOSMOS).accent&0xFFFFFF)&&k.stars>0&&k.stars<=24&&k.horizon==null,"Kosmos: the accent edge glow and a few stars");
        check(nb.edge==0&&nb.haze.length>=3&&nb.stars>k.stars&&nb.horizon==null,"Nebula: haze and more numerous star dust");
        check(m.edge==0&&m.stars==0&&m.horizon!=null,"Mars: the horizon");
        ClockGlassStyle bh=ClockGlassStyle.BLACK_HOLE,sun=ClockGlassStyle.SUN,earth=ClockGlassStyle.EARTH;
        check(bh.edge==(LauncherPalette.get(LauncherPalette.BLACK_HOLE).accent&0xFFFFFF)&&bh.stars>0&&bh.stars<=24&&bh.horizon==null,"Black Hole: the golden edge glow and a few stars");
        check(sun.edge==0&&sun.stars==0&&sun.horizon==null&&sun.haze.length>=2,"Sun: warm light only");
        check(earth.edge==0&&earth.stars==0&&earth.horizon!=null,"Earth: the blue horizon");

        // The edge glow (a stroke and a halo 4 strokes wide) and the horizon's disc and rim stay in the padding.
        check(ClockGlassStyle.EDGE_DP*4<Math.min(ClockGlassStyle.PAD_X,ClockGlassStyle.PAD_Y),"edge glow inside the padding");
        for(float density:new float[]{1f,2f,2.75f,3.5f}){
            for(ClockGlassStyle s:new ClockGlassStyle[]{m,earth}){
                float pad=ClockGlassStyle.PAD_Y*density,depth=s.horizonDepth(density,pad);
                check(depth>0&&depth<=pad*ClockGlassStyle.DEPTH_SHARE+1e-3,"horizon top below the text zone at density "+density);
                check(depth>=s.horizon.rimDp*density*2,"the horizon rises above its own rim at density "+density);
            }
        }
        check(m.horizonDepth(2.75f,0)==0&&k.horizonDepth(2.75f,44)==0,"no padding or no horizon: no depth");

        // Stars: the same every start, inside the rounded panel, capped wherever they reach the text zone.
        check(ClockGlassStyle.inText(50,50,1,100,100,18,16)&&!ClockGlassStyle.inText(5,50,1,100,100,18,16)&&!ClockGlassStyle.inText(50,98,1,100,100,18,16)&&ClockGlassStyle.inText(17.5f,50,1,100,100,18,16),"text zone");
        check(ClockGlassStyle.inShape(50,50,1,100,100,28)&&!ClockGlassStyle.inShape(2,2,1,100,100,28)&&ClockGlassStyle.inShape(50,2,1,100,100,28)&&!ClockGlassStyle.inShape(99.5f,50,1,100,100,28),"rounded panel");
        for(ClockGlassStyle s:new ClockGlassStyle[]{k,nb,m,bh,sun,earth}){
            check(s.starAlpha(1,true)<=s.textStar&&s.starAlpha(0,false)==0&&s.starAlpha(1,false)==s.edgeStar&&s.textStar<s.edgeStar||s.stars==0,"text stars fainter");
            // Klasik on a 1080 px wide screen, then grid clock blocks of several sizes.
            for(float[] d:new float[][]{{2.75f,1080-88,380},{2.75f,620,300},{2.75f,980,640},{2f,700,260},{3.5f,1300,520}}){
                float density=d[0],w=d[1],h=d[2],padX=ClockGlassStyle.PAD_X*density,padY=ClockGlassStyle.PAD_Y*density,corner=28*density;
                ClockGlassStyle.Spot[] a=s.stars(w,h,density,corner,padX,padY),b=s.stars(w,h,density,corner,padX,padY);
                check(a.length==b.length&&a.length<=s.stars&&(s.stars==0||a.length>=s.stars/3),"most stars shown "+w+"x"+h);
                for(int i=0;i<a.length;i++){
                    ClockGlassStyle.Spot p=a[i];float reach=Math.max(p.core,p.halo);
                    check(p.x==b[i].x&&p.y==b[i].y&&p.color==b[i].color&&p.core==b[i].core,"deterministic star");
                    check(ClockGlassStyle.inShape(p.x,p.y,reach,w,h,corner),"star inside the rounded panel");
                    check((p.halo>0)==(p.haloColor!=0)&&(p.haloColor>>>24)<=(p.color>>>24)/6,"halo a sixth of the core");
                    if(ClockGlassStyle.inText(p.x,p.y,reach,w,h,padX,padY))check((p.color>>>24)<=s.textStar,"star under the clock capped");
                    check((p.color&0xFFFFFF)==s.starColor,"star colour");
                }
            }
        }

        // Contrast. The glass is the backdrop under a card tint at 35% (glassOrFill(panel,card(),65,...)). Its brightest backdrop:
        // the theme colour, or the palette's sky (its glows as SpaceBackdrop paints them) taken channel by channel at its
        // brightest anywhere above a planet limb, wherever the clock sits; the blur behind glass only lowers it, and stars and
        // orbit lines blur away. Over that, the decoration at every point of the text zone, with a star at its cap on top.
        String home=read("app/src/main/java/id/dot/launcher/HomeScreen.java"),walls=read("app/src/main/java/id/dot/launcher/Wallpapers.java");
        check(home.contains("activity.wallpapers.glassOrFill(panel,card(),65,true,R_LG+4)")&&walls.contains("int fill=(color&0xFFFFFF)|((100-transparency)*255/100<<24);"),"the glass tint the test assumes");
        for(int palette:new int[]{LauncherPalette.KOSMOS,LauncherPalette.NEBULA,LauncherPalette.MARS,LauncherPalette.BLACK_HOLE,LauncherPalette.SUN,LauncherPalette.EARTH}){
            LauncherPalette p=LauncherPalette.get(palette);ClockGlassStyle s=ClockGlassStyle.forLook(true,Decor.COSMIC,palette);
            int tint=(p.card&0xFFFFFF)|((100-65)*255/100<<24),sky=brightestSky(SkyStyle.forPalette(palette),p.surface);
            int[] texts={p.primary,p.secondary,p.accent,MUTE};
            for(int backdrop:new int[]{p.surface,sky}){
                int glass=ClockGlassStyle.over(backdrop,tint);
                for(int text:texts)check(contrast(text,glass)>=4.5,String.format("plain glass %d: %08X on %08X",palette,text,glass));
                for(float[] d:PANELS){
                    float density=d[0],w=d[1],h=d[2],padX=ClockGlassStyle.PAD_X*density,padY=ClockGlassStyle.PAD_Y*density;
                    int worst=glass;
                    for(float y=padY;y<=h-padY;y+=2)for(float x=padX;x<=w-padX;x+=2){int c=s.starOver(s.at(glass,x,y,w,h,density,padY));if(lum(c)>lum(worst))worst=c;}
                    for(int text:texts){double ratio=contrast(text,worst);check(ratio>=4.5,String.format("decorated glass %d at %.0fx%.0f: %08X on %08X is %.2f",palette,w,h,text,worst,ratio));}
                }
            }
        }
        check(ClockGlassStyle.over(0xFF000000,0x80FFFFFF)==0xFF808080&&ClockGlassStyle.over(0xFF123456,0)==0xFF123456&&ClockGlassStyle.over(0xFF123456,0xFFABCDEF)==0xFFABCDEF,"source-over blending");

        // Wiring: both clocks use the one helper, the plain glass stays exactly as before, the grid rebuilds on a new look.
        String grid=read("app/src/main/java/id/dot/launcher/HomeGridScreen.java"),drawable=read("app/src/main/java/id/dot/launcher/ClockGlassDrawable.java");
        check(home.contains("if(activity.clockGlass)clockGlass(timeBlock);")&&grid.contains("if(activity.clockGlass)activity.homeScreen.clockGlass(fit);"),"Klasik and the grid clock block");
        check(home.contains("panel.setBackground(style==null?glass:new LayerDrawable(new Drawable[]{glass,new ClockGlassDrawable("),"plain glass when there is no decoration");
        check(grid.contains("case HomeGrid.CLOCK:b.append(activity.homeScreen.clockStyle()).append(activity.clockGlass).append(activity.themeMode).append(':').append(LauncherPalette.colorsVersion(activity.themeMode)).append(activity.decor());"),"grid clock signature carries palette and Hiasan");
        String draw=drawable.substring(drawable.indexOf("public void draw("),drawable.indexOf("public void setAlpha("));
        check(!draw.contains("new ")&&!draw.contains("invalidate")&&!drawable.contains("Animator")&&!drawable.contains("postDelayed"),"static: draw allocates nothing and schedules nothing");
        System.out.println("ClockGlass: "+n+" checks passed");
    }
}
