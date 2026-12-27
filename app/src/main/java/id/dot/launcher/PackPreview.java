package id.dot.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/**
 * A look (Look) as a mini Home, drawn without views: its backdrop (the surface colour, a small sky for Langit, or a
 * thumbnail of the photo), a clock of the look's clock family at the current time, one folder and a Dock with four app
 * dots, inside a rounded clip. Geometry is in units of the 96 x 168 dp card, so the sheet's larger preview and Tampilan's
 * are the same drawing scaled. A pack's small sky is painted off the main thread (paintSky), Tampilan's thumbnails too
 * (LookPreviews), and either is handed over with setBackdrop; until then the surface shows the sky's two strongest glows.
 * Everything is prepared in the constructor, the setters and onBoundsChange; draw allocates nothing.
 */
final class PackPreview extends Drawable {
    final Look look;private final LauncherPalette p;private final float density;private final boolean hour24,cosmic,sky;
    private final int dockFill,folderPlate,planetRing,miniColors[];
    /** The app dots as drawn: miniColors, or their greys with Ikon monokrom. */
    private final int[] dots;
    /** Kegelapan over a photo thumbnail, as Home draws it; packs never show a photo. */
    private final Paint scrim=new Paint();private boolean dimmed;
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG),line=new Paint(Paint.ANTI_ALIAS_FLAG),text=new Paint(Paint.ANTI_ALIAS_FLAG),
        image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG),sphere=new Paint(Paint.ANTI_ALIAS_FLAG),edge=new Paint(Paint.ANTI_ALIAS_FLAG),halo=new Paint(Paint.ANTI_ALIAS_FLAG),border=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface light=Typeface.create("sans-serif-light",Typeface.NORMAL),thin=Typeface.create("sans-serif-thin",Typeface.NORMAL),
        black=Typeface.create("sans-serif-black",Typeface.NORMAL),medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private final Path clip=new Path(),lit=new Path();
    private final RectF frame=new RectF(),box=new RectF(),dock=new RectF(),glow=new RectF(),orbit=new RectF(),disc=new RectF(),terminator=new RectF();
    private final Rect source=new Rect();
    private final char[] digits=new char[5];
    private final java.util.TimeZone zone=java.util.TimeZone.getDefault();
    private Bitmap backdrop;
    /** The stand-in for a sky not painted yet: two glows, their paints and, per glow, centre x, centre y and radius. */
    private final SkyStyle.Glow[] glows;private final Paint[] glowPaints;private final float[] glowAt;
    /** One unit: a dp of the 96 dp wide card. */
    private float u,markWidth;

    PackPreview(Look look,float density,boolean hour24){
        this.look=look;this.density=density;this.hour24=hour24;p=look.colors;
        cosmic=look.cosmic();sky=look.sky();
        // Over a backdrop the Dock is as translucent as the look sets it; over the plain surface it reads as solid.
        int base=DockLayout.opaqueBlend(p.panel,p.surface,80);
        dockFill=(base&0xFFFFFF)|((100-Math.max(0,Math.min(100,look.transparency)))*255/100<<24);
        folderPlate=DockLayout.opaqueBlend(p.accent,p.panel,14);
        planetRing=(p.accent&0xFFFFFF)|0x99000000;
        miniColors=new int[]{p.accent,DockLayout.opaqueBlend(p.accent,p.primary,45),DockLayout.opaqueBlend(p.secondary,p.panel,80),DockLayout.opaqueBlend(p.primary,p.accent,70)};
        dots=miniColors.clone();
        line.setStyle(Paint.Style.STROKE);line.setStrokeCap(Paint.Cap.ROUND);edge.setStyle(Paint.Style.STROKE);halo.setStyle(Paint.Style.STROKE);border.setStyle(Paint.Style.STROKE);
        border.setColor(p.stroke);
        glows=sky?SkyStyle.forPalette(look.palette).strongest(2):new SkyStyle.Glow[0];glowPaints=new Paint[glows.length];glowAt=new float[glows.length*3];
        for(int i=0;i<glows.length;i++){glowPaints[i]=new Paint(Paint.ANTI_ALIAS_FLAG);glowPaints[i].setDither(true);}
    }

    /** The small sky of a Langit pack at width x height px, or null when it cannot be painted. Any thread: Tampilan paints it on the loader. */
    static Bitmap paintSky(ThemePacks.Pack pack,int width,int height,float density){
        try{
            // Stars a little larger than a true miniature, so the small sky still reads as one.
            return SpaceBackdrop.create(width,height,density*.45f,SkyStyle.forPalette(pack.palette),LauncherPalette.get(pack.palette).surface);
        }catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Pack preview sky unavailable",e);return null;}
    }
    /** A painted small sky or a photo thumbnail at the preview's shape, drawn scaled into it from now on; none for the theme colour. */
    void setBackdrop(Bitmap image){
        if(look.backdrop==WallpaperPolicy.BACKDROP_THEME||image==null)return;
        backdrop=image;source.set(0,0,image.getWidth(),image.getHeight());invalidateSelf();
    }
    /** Kegelapan in percent: a photo thumbnail is dimmed as Home dims the photo. */
    void setDim(int percent){
        int alpha=WallpaperPolicy.alpha(percent);scrim.setColor(alpha<<24);
        dimmed=look.backdrop==WallpaperPolicy.BACKDROP_PHOTO&&alpha>0;invalidateSelf();
    }
    /** Ikon monokrom: the app dots in grey, as Home shows the icons. */
    void setGreyIcons(boolean grey){
        for(int i=0;i<dots.length;i++)dots[i]=grey?Look.grey(miniColors[i]):miniColors[i];
        invalidateSelf();
    }

    @Override protected void onBoundsChange(Rect b){
        if(b.isEmpty())return;
        u=b.width()/96f;frame.set(b);
        clip.reset();clip.addRoundRect(frame,14*u,14*u,Path.Direction.CW);
        // The stand-in glows, where the painted sky of this size has them.
        for(int i=0;i<glows.length;i++){
            SkyStyle.Glow g=glows[i];float x=b.left+b.width()*g.x,y=b.top+b.height()*g.y,r=Math.max(1,b.width()*g.radius);
            glowPaints[i].setShader(new RadialGradient(x,y,r,g.color,g.color&0x00FFFFFF,Shader.TileMode.CLAMP));
            glowAt[i*3]=x;glowAt[i*3+1]=y;glowAt[i*3+2]=r;
        }
        border.setStrokeWidth(Math.max(1,density*.75f));
        text.setTypeface(medium);text.setTextSize(8*u);markWidth=text.measureText("dot");
        // Dock: x 8 to 88, y 138 to 158 units, with the Kosmik edge glow brightest along its top.
        dock.set(b.left+8*u,b.top+138*u,b.left+88*u,b.top+158*u);
        float stroke=Math.max(1,1.1f*u*.5f);int accent=p.accent&0xFFFFFF;
        edge.setStrokeWidth(stroke);halo.setStrokeWidth(stroke*4);
        edge.setShader(new LinearGradient(0,dock.top,0,dock.bottom,0xCC000000|accent,0x18000000|accent,Shader.TileMode.CLAMP));
        halo.setShader(new LinearGradient(0,dock.top,0,dock.top+dock.height()*.5f,0x30000000|accent,accent,Shader.TileMode.CLAMP));
        // Folder: a 22 unit plate at x 10, y 104; with Kosmik decorations a planet whose ring reaches past it.
        float cx=b.left+21*u,cy=b.top+115*u,r=11*u;
        sphere.setShader(new RadialGradient(cx-r*.35f,cy-r*.4f,Math.max(1,r*1.5f),DockLayout.opaqueBlend(p.accent,p.panel,55),DockLayout.opaqueBlend(p.accent,p.surface,12),Shader.TileMode.CLAMP));
        orbit.set(cx-r*1.3f,cy-r*.34f,cx+r*1.3f,cy+r*.34f);
    }

    @Override public void draw(Canvas c){
        Rect b=getBounds();if(b.isEmpty()||u<=0)return;
        c.save();c.clipPath(clip);
        if(backdrop!=null){c.drawBitmap(backdrop,source,frame,image);if(dimmed)c.drawRect(frame,scrim);}
        else{
            fill.setColor(p.surface);c.drawRect(frame,fill);
            for(int i=0;i<glows.length;i++)c.drawCircle(glowAt[i*3],glowAt[i*3+1],glowAt[i*3+2],glowPaints[i]);
        }
        float left=b.left,top=b.top;
        // Wordmark "dot." and the date line.
        text.setTypeface(medium);text.setTextSize(8*u);text.setTextAlign(Paint.Align.LEFT);
        text.setColor(p.primary);c.drawText("dot",left+8*u,top+15*u,text);text.setColor(p.accent);c.drawText(".",left+8*u+markWidth,top+15*u,text);
        long now=System.currentTimeMillis();
        int minutes=(int)((((now+zone.getOffset(now))/60000)%1440+1440)%1440),h24=minutes/60,m=minutes%60;
        int count=time(h24,m);
        clock(c,left,top,count,h24,m,now);
        folder(c);
        dockBar(c);
        c.restore();
        box.set(frame);box.inset(border.getStrokeWidth()/2,border.getStrokeWidth()/2);c.drawRoundRect(box,14*u,14*u,border);
    }
    /** The time into digits, 24-hour or 12-hour as Android is set; the length written. */
    private int time(int h24,int m){
        int h=hour24?h24:(h24%12==0?12:h24%12),n=0;
        if(hour24||h>=10)digits[n++]=(char)('0'+h/10);
        digits[n++]=(char)('0'+h%10);digits[n++]=':';digits[n++]=(char)('0'+m/10);digits[n++]=(char)('0'+m%10);
        return n;
    }
    private void dateLine(Canvas c,float x,float y,float width){
        fill.setColor((p.secondary&0xFFFFFF)|0x99000000);box.set(x,y,x+width,y+2.4f*u);c.drawRoundRect(box,1.2f*u,1.2f*u,fill);
    }
    private void clock(Canvas c,float left,float top,int count,int h24,int m,long now){
        int style=look.clock;
        if(style==ClockStyle.ORBIT){
            float x=left+48*u,y=top+58*u,r=21*u;
            dateLine(c,x-17*u,top+26*u,34*u);
            line.setStrokeWidth(Math.max(1,r*.012f));line.setColor((p.secondary&0xFFFFFF)|0x66000000);
            c.drawCircle(x,y,r*.52f,line);c.drawCircle(x,y,r*.86f,line);
            fill.setColor(0x33FFD27A);c.drawCircle(x,y,r*.25f,fill);fill.setColor(0xFFFFD27A);c.drawCircle(x,y,r*.15f,fill);
            double hour=Math.PI*(h24%12+m/60.0)/6,minute=Math.PI*m/30.0;
            fill.setColor(p.accent);c.drawCircle(x+(float)Math.sin(hour)*r*.52f,y-(float)Math.cos(hour)*r*.52f,r*.11f,fill);
            fill.setColor(p.primary);c.drawCircle(x+(float)Math.sin(minute)*r*.86f,y-(float)Math.cos(minute)*r*.86f,r*.085f,fill);
            text.setTypeface(light);text.setTextSize(10*u);text.setTextAlign(Paint.Align.CENTER);text.setColor(p.primary);
            c.drawText(digits,0,count,x,top+94*u,text);
            return;
        }
        dateLine(c,left+8*u,top+26*u,34*u);
        if(style==ClockStyle.DOTS){
            float unit=2.2f*u,x=left+8*u,y=top+35*u,dot=unit*.37f;fill.setColor(p.primary);
            for(int i=0;i<count;i++){
                char ch=digits[i];
                if(ch==':'){c.drawCircle(x+unit,y+2.5f*unit,dot,fill);c.drawCircle(x+unit,y+4.5f*unit,dot,fill);x+=3*unit;continue;}
                int[] rows=DotMatrixClock.DIGITS[ch-'0'];
                for(int row=0;row<7;row++)for(int col=0;col<5;col++)if((rows[row]&(1<<(4-col)))!=0)c.drawCircle(x+(col+.5f)*unit,y+(row+.5f)*unit,dot,fill);
                x+=6*unit;
            }
            fill.setColor(p.accent);box.set(left+8*u,y+7*unit+4*u,left+16*u,y+7*unit+5.2f*u);c.drawRoundRect(box,.6f*u,.6f*u,fill);
            return;
        }
        text.setTextAlign(Paint.Align.LEFT);text.setTextSize(24*u);
        text.setTypeface(style==ClockStyle.BOLD?black:style==ClockStyle.MOON?thin:light);
        text.setColor(style==ClockStyle.BOLD?p.accent:p.primary);
        c.drawText(digits,0,count,left+7*u,top+56*u,text);
        if(style==ClockStyle.MOON){
            // Today's moon: dark disc, lit part closed by the terminator, waxing lit on the right, as MoonView draws it.
            float x=left+80*u,y=top+46*u,r=7.5f*u;double f=MoonPhase.fraction(now);
            fill.setColor(DockLayout.opaqueBlend(p.secondary,p.surface,22));c.drawCircle(x,y,r,fill);
            float side=f<.5?1f:-1f,edgeX=(float)Math.cos(2*Math.PI*f)*r;
            disc.set(x-r,y-r,x+r,y+r);terminator.set(x-Math.abs(edgeX),y-r,x+Math.abs(edgeX),y+r);
            lit.reset();lit.arcTo(disc,-90,180*side,true);lit.arcTo(terminator,90,(edgeX>0?-180:180)*side);lit.close();
            fill.setColor(0xFFE8EEF8);c.drawPath(lit,fill);
        }
    }
    private void folder(Canvas c){
        float cx=orbit.centerX(),cy=orbit.centerY(),r=11*u;
        if(cosmic){
            line.setStrokeWidth(Math.max(1,1.2f*u*.6f));line.setColor(planetRing);
            c.save();c.rotate(-16,cx,cy);c.drawArc(orbit,180,180,false,line);c.restore();
            c.drawCircle(cx,cy,r,sphere);
        }else{fill.setColor(folderPlate);box.set(cx-r,cy-r,cx+r,cy+r);c.drawRoundRect(box,6*u,6*u,fill);}
        // Four app minis, smaller inside the planet so they stay within the sphere.
        float step=cosmic?3.6f*u:4.6f*u,dot=cosmic?2.4f*u:3f*u;
        for(int i=0;i<4;i++){fill.setColor(dots[i]);c.drawCircle(cx+(i%2==0?-step:step),cy+(i<2?-step:step),dot,fill);}
        if(cosmic){
            line.setColor((planetRing&0xFFFFFF)|0x50000000);
            c.save();c.rotate(-16,cx,cy);c.drawArc(orbit,0,180,false,line);c.restore();
        }
        fill.setColor((p.secondary&0xFFFFFF)|0x80000000);box.set(cx-7*u,cy+r+4*u,cx+7*u,cy+r+5.8f*u);c.drawRoundRect(box,.9f*u,.9f*u,fill);
    }
    private void dockBar(Canvas c){
        float radius=10*u;
        fill.setColor(dockFill);c.drawRoundRect(dock,radius,radius,fill);
        if(look.glass){line.setStrokeWidth(Math.max(1,density*.5f));line.setColor(0x40FFFFFF);box.set(dock);box.inset(.5f,.5f);c.drawRoundRect(box,radius,radius,line);}
        if(cosmic){
            float s=edge.getStrokeWidth();
            glow.set(dock);glow.inset(s*2,s*2);c.drawRoundRect(glow,radius,radius,halo);
            glow.set(dock);glow.inset(s/2,s/2);c.drawRoundRect(glow,radius,radius,edge);
        }
        for(int i=0;i<4;i++){fill.setColor(dots[i]);c.drawCircle(dock.left+dock.width()*(i+.5f)/4,dock.centerY(),4.6f*u,fill);}
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
