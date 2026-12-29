package id.dot.launcher;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/**
 * The Dock's drawer cell: a galaxy of dots for the drawer button, or a comet flying up when Buka Drawer is Swipe up.
 * Both sit on a tile shaped like the phone's app icons, so the cell matches the icons next to it.
 */
final class DrawerGlyph extends View {
    private final Art art;
    DrawerGlyph(Context c,int accent,int surface,boolean comet){super(c);art=new Art(accent,surface);art.comet=comet;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){art.set(Math.min(w,h),art.comet);}
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);art.draw(canvas,(getWidth()-art.size)/2f,(getHeight()-art.size)/2f);}

    /** The tile and its picture at one size. set() prepares everything, so draw() allocates nothing (DockPreview draws it every frame). */
    static final class Art {
        /** HyperOS icons on the POCO F7 round their corners at about 0.29 of their width (measured on a screenshot). */
        private static final float CORNER=.29f;
        private final int accent,surface;
        boolean comet;float size;
        private final Paint tile=new Paint(Paint.ANTI_ALIAS_FLAG),gloss=new Paint(Paint.ANTI_ALIAS_FLAG),glow=new Paint(Paint.ANTI_ALIAS_FLAG),
            tail=new Paint(Paint.ANTI_ALIAS_FLAG),streak=new Paint(Paint.ANTI_ALIAS_FLAG),arm=new Paint(Paint.ANTI_ALIAS_FLAG),dot=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip=new Path(),tailPath=new Path(),streakPath=new Path(),armPath=new Path();
        /** Dots as x, y, radius and colour, in pixels of the tile. */
        private float[] dots=new float[0];private int[] dotColors=new int[0];
        private float glowX,glowY,glowR,headR;

        Art(int accent,int surface){this.accent=accent|0xFF000000;this.surface=surface|0xFF000000;arm.setStyle(Paint.Style.STROKE);arm.setStrokeCap(Paint.Cap.ROUND);arm.setStrokeJoin(Paint.Join.ROUND);}

        void set(float s,boolean comet){
            if(s<=0||s==size&&comet==this.comet&&dots.length>0)return;
            size=s;this.comet=comet;
            clip.reset();clip.addRoundRect(new RectF(0,0,s,s),s*CORNER,s*CORNER,Path.Direction.CW);
            // A deeper shade of the accent rather than a mix with the surface, which turns grey for a green or blue accent.
            tile.setShader(new LinearGradient(0,0,s,s,DockLayout.opaqueBlend(accent,0xFF000000,42),DockLayout.opaqueBlend(accent,surface,8),Shader.TileMode.CLAMP));
            gloss.setShader(new LinearGradient(0,0,0,s*.55f,0x26FFFFFF,0x00FFFFFF,Shader.TileMode.CLAMP));
            int rgb=accent&0xFFFFFF;
            if(comet)comet(s,rgb);else galaxy(s,rgb);
            glow.setShader(new RadialGradient(glowX,glowY,glowR,new int[]{0xF0FFFFFF,0x90000000|rgb,rgb},new float[]{0,.32f,1},Shader.TileMode.CLAMP));
        }
        /** Two spiral arms, a soft band with dots along it, round a bright core, tilted like a disc seen at an angle, with a few stars. */
        private void galaxy(float s,int rgb){
            int steps=14;float[] stars={.17f,.2f,.84f,.15f,.87f,.8f,.13f,.83f,.68f,.9f};
            float[] d=new float[(steps*2+5)*3];int[] col=new int[steps*2+5];int n=0;
            double tilt=-.45,cos=Math.cos(tilt),sin=Math.sin(tilt);
            armPath.reset();
            for(int a=0;a<2;a++)for(int i=0;i<steps;i++){
                float t=(i+1f)/steps;double r=.06+.37*t,th=a*Math.PI+t*3.6;
                double px=r*Math.cos(th),py=r*Math.sin(th)*.62;
                float x=(float)(.5+px*cos-py*sin)*s,y=(float)(.5+px*sin+py*cos)*s;
                if(i==0)armPath.moveTo(.5f*s,.5f*s);armPath.lineTo(x,y);
                d[n*3]=x;d[n*3+1]=y;d[n*3+2]=(.027f-.011f*t)*s;
                col[n]=(Math.round(245-125*t)<<24)|(DockLayout.opaqueBlend(accent,0xFFFFFFFF,Math.round(25+75*t))&0xFFFFFF);n++;
            }
            arm.setStrokeWidth(.09f*s);
            arm.setShader(new RadialGradient(.5f*s,.5f*s,.46f*s,new int[]{0x90000000|rgb,0x48000000|rgb,rgb},new float[]{0,.55f,1},Shader.TileMode.CLAMP));
            for(int i=0;i<5;i++){d[n*3]=stars[i*2]*s;d[n*3+1]=stars[i*2+1]*s;d[n*3+2]=.014f*s;col[n]=0xA0FFFFFF;n++;}
            dots=d;dotColors=col;glowX=glowY=.5f*s;glowR=.3f*s;headR=.075f*s;
            tailPath.reset();streakPath.reset();
        }
        /** A white head with its glow at the upper right and a fading tail with a few dots behind it: it flies up. */
        private void comet(float s,int rgb){
            float hx=.66f*s,hy=.31f*s,ux=-.55f,uy=.835f,nx=.835f,ny=.55f,len=.64f*s;
            float tx=hx+ux*len,ty=hy+uy*len;
            wedge(tailPath,hx,hy,tx,ty,nx,ny,.125f*s);
            tail.setShader(new LinearGradient(hx,hy,tx,ty,0xE0000000|rgb,rgb,Shader.TileMode.CLAMP));
            wedge(streakPath,hx,hy,hx+ux*len*.7f,hy+uy*len*.7f,nx,ny,.045f*s);
            streak.setShader(new LinearGradient(hx,hy,hx+ux*len*.7f,hy+uy*len*.7f,0xC0FFFFFF,0x00FFFFFF,Shader.TileMode.CLAMP));
            float[] along={.4f,.6f,.8f},side={.07f,-.06f,.05f},rad={.03f,.024f,.017f};float[] stars={.22f,.2f,.42f,.1f,.88f,.68f,.8f,.9f};
            float[] d=new float[(3+4)*3];int[] col=new int[3+4];int n=0;
            for(int i=0;i<3;i++){d[n*3]=hx+ux*len*along[i]+nx*side[i]*s;d[n*3+1]=hy+uy*len*along[i]+ny*side[i]*s;d[n*3+2]=rad[i]*s;col[n]=(Math.round(230-50*i)<<24)|(DockLayout.opaqueBlend(accent,0xFFFFFFFF,55)&0xFFFFFF);n++;}
            for(int i=0;i<4;i++){d[n*3]=stars[i*2]*s;d[n*3+1]=stars[i*2+1]*s;d[n*3+2]=.014f*s;col[n]=0xA0FFFFFF;n++;}
            dots=d;dotColors=col;glowX=hx;glowY=hy;glowR=.24f*s;headR=.072f*s;
        }
        /** A tail from the head (half width w across n) narrowing to a point at the end. */
        private static void wedge(Path p,float hx,float hy,float ex,float ey,float nx,float ny,float w){
            float mx=(hx+ex)/2,my=(hy+ey)/2;
            p.reset();p.moveTo(hx+nx*w,hy+ny*w);p.quadTo(mx+nx*w*.45f,my+ny*w*.45f,ex,ey);p.quadTo(mx-nx*w*.45f,my-ny*w*.45f,hx-nx*w,hy-ny*w);p.close();
        }

        void draw(Canvas c,float left,float top){
            if(size<=0)return;
            c.save();c.translate(left,top);c.clipPath(clip);
            c.drawRect(0,0,size,size,tile);c.drawRect(0,0,size,size,gloss);
            if(comet){c.drawPath(tailPath,tail);c.drawPath(streakPath,streak);}else c.drawPath(armPath,arm);
            for(int i=0;i<dotColors.length;i++){dot.setColor(dotColors[i]);c.drawCircle(dots[i*3],dots[i*3+1],dots[i*3+2],dot);}
            c.drawCircle(glowX,glowY,glowR,glow);
            dot.setColor(0xFFFFFFFF);c.drawCircle(glowX,glowY,headR,dot);
            c.restore();
        }
    }
}
