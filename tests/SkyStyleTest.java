package id.dot.launcher;

/** The generated skies as data: Kosmos exactly as before, Nebula, Mars and the quiet skies of the other palettes. */
public final class SkyStyleTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static double hue(int c){
        double r=(c>>16)&255,g=(c>>8)&255,b=c&255,max=Math.max(r,Math.max(g,b)),d=max-Math.min(r,Math.min(g,b));
        if(d==0)return -1;
        double h=max==r?60*((g-b)/d):max==g?60*((b-r)/d+2):60*((r-g)/d+4);
        return (h+360)%360;
    }
    private static boolean glow(SkyStyle.Glow g,float x,float y,float radius,int color){return g.x==x&&g.y==y&&g.radius==radius&&g.color==color&&g.round();}
    public static void main(String[] args){
        // Kosmos: every constant of the sky painted before skies became data.
        SkyStyle k=SkyStyle.forPalette(LauncherPalette.KOSMOS);
        check(k==SkyStyle.KOSMOS,"Kosmos palette paints the Kosmos sky");
        check(k.glows.length==3,"three glows");
        check(glow(k.glows[0],.92f,.14f,.85f,0x302A5BB8),"upper right glow");
        check(glow(k.glows[1],.05f,.58f,.9f,0x221C7FA6),"left glow");
        check(glow(k.glows[2],.6f,1.04f,1.1f,0x48357FD0),"low glow");
        check(k.stars==320&&k.seed==1977L,"320 stars, seed 1977");
        check(k.starColor==0xE2EEFF&&k.haloColor==0x7CC4FF&&k.starAlpha==255,"star core 226,238,255 and halo 124,196,255 at full brightness");
        check(k.innerOrbit==0x2E7CC4FF&&k.outerOrbit==0x1C7CC4FF&&k.orbits(),"two orbit lines");
        check(k.dotColor==0x997CC4FF&&k.dotRadius==3f&&k.onOrbit,"planet of 3 dp on the inner orbit");
        check(k.limb==null,"no planet limb");
        for(int[] d:new int[][]{{1220,2712},{1280,2772},{1080,2400},{720,1600}}){
            float[] dot=k.dot(d[0],d[1]),orbit=KosmosShapes.orbitPoint(d[0],d[1],KosmosShapes.PLANET_ANGLE);
            check(dot[0]==orbit[0]&&dot[1]==orbit[1],"planet where it always was at "+d[0]+"x"+d[1]);
        }
        StarField.Star[] a=StarField.generate(k.stars,k.seed),b=StarField.generate(k.stars,k.seed);
        boolean same=a.length==320;for(int i=0;i<a.length;i++)same&=a[i].x==b[i].x&&a[i].y==b[i].y&&a[i].size==b[i].size&&a[i].glow==b[i].glow;
        check(same,"deterministic stars");

        // Every palette has a sky, so Langit works with all of them; invalid values fall back like the palette does.
        for(int i=0;i<LauncherPalette.THEMES.length;i++){
            SkyStyle s=SkyStyle.forPalette(i);
            check(s!=null&&s.glows.length>=2&&s.stars>0,"sky for palette "+i);
            check(s==SkyStyle.forPalette(i),"same sky every time "+i);
            for(SkyStyle.Glow g:s.glows)check(g.radius>0&&(g.color>>>24)>0&&g.squash>0&&g.squash<=1,"visible glow "+i);
            check(s.starAlpha>0&&s.starAlpha<=255,"stars shine "+i);
        }
        check(SkyStyle.forPalette(-1)==SkyStyle.forPalette(LauncherPalette.MIDNIGHT)&&SkyStyle.forPalette(99)==SkyStyle.forPalette(LauncherPalette.MIDNIGHT),"invalid palette");
        for(int i=0;i<LauncherPalette.THEMES.length;i++){
            if(LauncherPalette.cosmic(i))continue;
            SkyStyle s=SkyStyle.forPalette(i);LauncherPalette p=LauncherPalette.get(i);
            check(s.glows.length==2&&s.glows[0].round()&&s.glows[1].round(),"two soft glows "+i);
            check((s.glows[0].color&0xFFFFFF)==(p.accent&0xFFFFFF)&&(s.glows[1].color&0xFFFFFF)==(p.secondary&0xFFFFFF),"glows from accent and secondary "+i);
            check(!s.orbits()&&s.dotColor==0&&s.limb==null,"nothing else in a plain sky "+i);
        }

        // Nebula: overlapping purple and magenta clouds, a faint diagonal band, cool white stars, no orbits.
        SkyStyle neb=SkyStyle.forPalette(LauncherPalette.NEBULA);
        check(neb==SkyStyle.NEBULA&&!neb.orbits()&&neb.dotColor==0&&neb.limb==null,"Nebula has no orbits, dot or limb");
        boolean purple=false,magenta=false,band=false;
        for(SkyStyle.Glow g:neb.glows){
            double h=hue(g.color);
            if(g.round()&&h>=245&&h<290)purple=true;
            if(g.round()&&h>=290&&h<335)magenta=true;
            if(!g.round()&&g.squash<.3f&&Math.abs(g.angle)>=20&&Math.abs(g.angle)<=70&&g.radius>=.7f)band=true;
        }
        check(purple&&magenta,"purple and magenta clouds");
        check(band,"diagonal dust band");
        int cool=neb.starColor;check(((cool>>16)&255)<=(cool&255)&&((cool>>8)&255)<=(cool&255)&&(cool&255)>=0xF0,"cool white stars");

        // Mars: a large red-orange limb at the bottom, sparse warm stars, a tiny moon above it.
        SkyStyle mars=SkyStyle.forPalette(LauncherPalette.MARS);
        check(mars==SkyStyle.MARS&&!mars.orbits(),"Mars has no orbits");
        SkyStyle.Limb limb=mars.limb;
        check(limb!=null&&limb.top>.7f&&limb.top<.95f&&limb.radius>=1f&&limb.x>.3f&&limb.x<.7f,"large planet rising from the bottom edge");
        check(hue(limb.rim)>=0&&hue(limb.rim)<=30&&(limb.rim>>>24)>=0x99,"red-orange rim");
        check(hue(limb.lit)>=0&&hue(limb.lit)<=30&&hue(limb.halo)>=0&&hue(limb.halo)<=30&&(limb.halo>>>24)>0,"red-orange planet and glow");
        check(((limb.lit>>16)&255)>((limb.dark>>16)&255),"lit at the limb, darker below");
        check(mars.stars<k.stars/2&&mars.starAlpha<255,"sparse stars");
        int warm=mars.starColor;check(((warm>>16)&255)>=(warm&255)&&((warm>>16)&255)==0xFF,"warm stars");
        check(mars.dotColor!=0&&!mars.onOrbit&&mars.dotRadius>0&&mars.dotRadius<k.dotRadius,"tiny moon");
        check(mars.dotX>0&&mars.dotX<1&&mars.dotY>0&&mars.dotY<limb.top,"moon in the sky above the planet");
        float[] moon=mars.dot(1000,2000);check(moon[0]==1000*mars.dotX&&moon[1]==2000*mars.dotY,"moon placed by fractions");

        check(k.seed!=neb.seed&&k.seed!=mars.seed&&neb.seed!=mars.seed,"each space sky has its own stars");

        // Black Hole, Sun and Earth: their own skies, after Dari foto in value.
        SkyStyle bh=SkyStyle.forPalette(LauncherPalette.BLACK_HOLE),sun=SkyStyle.forPalette(LauncherPalette.SUN),earth=SkyStyle.forPalette(LauncherPalette.EARTH);
        check(bh==SkyStyle.BLACK_HOLE&&sun==SkyStyle.SUN&&earth==SkyStyle.EARTH,"each later palette its own sky");
        SkyStyle.Hole o=bh.hole;
        check(o!=null&&bh.limb==null&&!bh.orbits()&&bh.dotColor==0,"Black Hole: a black hole and nothing else");
        check(o.x-o.radius*o.haloScale>0&&o.x+o.radius<1&&o.y>.5f&&o.y<.7f,"the hole below the clock, its glow inside the width");
        check((o.shadow>>>24)==0xFF&&(o.shadow&0xFFFFFF)==0,"an opaque black shadow");
        check(o.diskRadius>o.radius*2&&o.diskSquash>0&&o.diskSquash<.3f&&(o.ring>>>24)>=0xCC,"a flat disk wider than the shadow and a bright photon ring");
        check(sun.hole==null&&sun.limb==null&&sun.dotColor!=0&&!sun.onOrbit&&sun.dotRadius>=20,"Sun: a large disc");
        boolean around=true;for(SkyStyle.Glow g:sun.glows)if(g.radius<.5f)around&=g.x==sun.dotX&&g.y==sun.dotY;
        check(around,"the corona centred on the sun");
        check(earth.limb!=null&&earth.hole==null&&earth.dotColor!=0&&earth.dotY<earth.limb.top,"Earth: the planet's limb and the Moon above it");
        check(hue(earth.limb.rim)>=180&&hue(earth.limb.rim)<=240&&hue(earth.limb.lit)>=180&&hue(earth.limb.lit)<=240,"a blue planet and atmosphere");
        for(SkyStyle s:new SkyStyle[]{k,neb,mars})check(s.hole==null,"no black hole elsewhere");
        check(new java.util.HashSet<>(java.util.Arrays.asList(k.seed,neb.seed,mars.seed,bh.seed,sun.seed,earth.seed)).size()==6,"each space sky has its own stars");

        // The stand-in while a pack preview's sky paints: the two most opaque round glows.
        SkyStyle.Glow[] two=k.strongest(2);
        check(two.length==2&&two[0]==k.glows[2]&&two[1]==k.glows[0],"Kosmos: the low glow, then the upper right one");
        two=neb.strongest(2);
        check(two.length==2&&two[0]==neb.glows[3]&&two[1]==neb.glows[0],"Nebula: the low violet cloud, then the purple one");
        two=mars.strongest(2);
        check(two.length==2&&two[0]==mars.glows[0]&&two[1]==mars.glows[1],"Mars: the planet's glow, then the faint one");
        for(int i=0;i<LauncherPalette.THEMES.length;i++){
            SkyStyle s=SkyStyle.forPalette(i);SkyStyle.Glow[] all=s.strongest(99);int round=0;
            for(SkyStyle.Glow g:s.glows)if(g.round())round++;
            check(all.length==round&&s.strongest(0).length==0&&s.strongest(-1).length==0,"counts "+i);
            for(int j=0;j<all.length;j++)check(all[j].round()&&(j==0||(all[j-1].color>>>24)>=(all[j].color>>>24)),"round, most opaque first "+i);
        }
        System.out.println("SkyStyle: "+n+" checks passed");
    }
}
