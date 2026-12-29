package id.dot.launcher;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** The Dock's drawer button: a spiral galaxy on a tile shaped like the phone's app icons, so it matches the icons next to it. */
final class DrawerGlyph extends View {
    private final Art art;
    DrawerGlyph(Context c,int accent,int surface){super(c);art=new Art(accent,surface);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){art.set(Math.min(w,h));}
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);art.draw(canvas,(getWidth()-art.size)/2f,(getHeight()-art.size)/2f);}

    /** The tile and its picture at one size. set() prepares everything, so draw() allocates nothing (DockPreview draws it every frame). */
    static final class Art {
        /** HyperOS icons on the POCO F7 round their corners at about 0.29 of their width (measured on a screenshot). */
        private static final float CORNER=.29f;
        private final int accent,surface;
        float size;
        private final Paint tile=new Paint(Paint.ANTI_ALIAS_FLAG),gloss=new Paint(Paint.ANTI_ALIAS_FLAG),glow=new Paint(Paint.ANTI_ALIAS_FLAG),
            arm=new Paint(Paint.ANTI_ALIAS_FLAG),dot=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip=new Path(),armPath=new Path();
        /** Dots as x, y, radius and colour, in pixels of the tile. */
        private float[] dots=new float[0];private int[] dotColors=new int[0];
        private float glowX,glowY,glowR,headR;

        Art(int accent,int surface){this.accent=accent|0xFF000000;this.surface=surface|0xFF000000;arm.setStyle(Paint.Style.STROKE);arm.setStrokeCap(Paint.Cap.ROUND);arm.setStrokeJoin(Paint.Join.ROUND);}

        void set(float s){
            if(s<=0||s==size)return;
            size=s;
            clip.reset();clip.addRoundRect(new RectF(0,0,s,s),s*CORNER,s*CORNER,Path.Direction.CW);
            // A deeper shade of the accent rather than a mix with the surface, which turns grey for a green or blue accent.
            tile.setShader(new LinearGradient(0,0,s,s,DockLayout.opaqueBlend(accent,0xFF000000,42),DockLayout.opaqueBlend(accent,surface,8),Shader.TileMode.CLAMP));
            gloss.setShader(new LinearGradient(0,0,0,s*.55f,0x26FFFFFF,0x00FFFFFF,Shader.TileMode.CLAMP));
            int rgb=accent&0xFFFFFF;
            galaxy(s,rgb);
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
        }
        void draw(Canvas c,float left,float top){
            if(size<=0)return;
            c.save();c.translate(left,top);c.clipPath(clip);
            c.drawRect(0,0,size,size,tile);c.drawRect(0,0,size,size,gloss);
            c.drawPath(armPath,arm);
            for(int i=0;i<dotColors.length;i++){dot.setColor(dotColors[i]);c.drawCircle(dots[i*3],dots[i*3+1],dots[i*3+2],dot);}
            c.drawCircle(glowX,glowY,glowR,glow);
            dot.setColor(0xFFFFFFFF);c.drawCircle(glowX,glowY,headR,dot);
            c.restore();
        }
    }
}
