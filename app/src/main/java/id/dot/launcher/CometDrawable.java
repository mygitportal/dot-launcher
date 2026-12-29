package id.dot.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** The Swipe up hint above the Dock: a small comet flying up, a white head with an accent glow and a fading tail. */
final class CometDrawable extends Drawable {
    private final int rgb;
    private final Paint tail=new Paint(Paint.ANTI_ALIAS_FLAG),streak=new Paint(Paint.ANTI_ALIAS_FLAG),glow=new Paint(Paint.ANTI_ALIAS_FLAG),head=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tailPath=new Path(),streakPath=new Path();
    private float hx,hy,headR,glowR;
    /** Sparks shed along the tail: x, y and radius. */
    private final float[] sparks=new float[9];private final Paint spark=new Paint(Paint.ANTI_ALIAS_FLAG);

    CometDrawable(int accent){rgb=accent&0xFFFFFF;head.setColor(0xFFFFFFFF);spark.setColor(0xB0000000|DockLayout.opaqueBlend(accent,0xFFFFFFFF,55)&0xFFFFFF);}

    @Override protected void onBoundsChange(Rect b){
        float w=b.width(),h=b.height();if(w<=0||h<=0)return;
        // The head at the upper right, the tail down to the lower left: it climbs, as the finger does.
        hx=b.left+.72f*w;hy=b.top+.26f*h;headR=.12f*h;glowR=.34f*h;
        float ex=b.left+.06f*w,ey=b.top+.94f*h;
        float dx=ex-hx,dy=ey-hy,len=(float)Math.hypot(dx,dy),nx=-dy/len,ny=dx/len;
        wedge(tailPath,ex,ey,nx,ny,headR*1.35f,1f);
        wedge(streakPath,ex,ey,nx,ny,headR*.5f,.75f);
        float[] along={.42f,.62f,.82f},side={1.6f,-1.5f,1.1f},rad={.055f,.045f,.035f};
        for(int i=0;i<3;i++){sparks[i*3]=hx+dx*along[i]+nx*side[i]*headR;sparks[i*3+1]=hy+dy*along[i]+ny*side[i]*headR;sparks[i*3+2]=rad[i]*h;}
        tail.setShader(new LinearGradient(hx,hy,ex,ey,0xE0000000|rgb,rgb,Shader.TileMode.CLAMP));
        streak.setShader(new LinearGradient(hx,hy,hx+dx*.7f,hy+dy*.7f,0xD0FFFFFF,0x00FFFFFF,Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(hx,hy,glowR,new int[]{0xE0000000|rgb,0x60000000|rgb,rgb},new float[]{0,.5f,1},Shader.TileMode.CLAMP));
    }
    /** A tail from the head, half width w across (nx, ny), narrowing to a point a share of the way to (ex, ey). */
    private void wedge(Path p,float ex,float ey,float nx,float ny,float w,float share){
        float tx=hx+(ex-hx)*share,ty=hy+(ey-hy)*share,mx=(hx+tx)/2,my=(hy+ty)/2;
        p.reset();p.moveTo(hx+nx*w,hy+ny*w);p.quadTo(mx+nx*w*.4f,my+ny*w*.4f,tx,ty);p.quadTo(mx-nx*w*.4f,my-ny*w*.4f,hx-nx*w,hy-ny*w);p.close();
    }
    @Override public void draw(Canvas c){
        if(glowR<=0)return;
        c.drawPath(tailPath,tail);c.drawPath(streakPath,streak);for(int i=0;i<3;i++)c.drawCircle(sparks[i*3],sparks[i*3+1],sparks[i*3+2],spark);c.drawCircle(hx,hy,glowR,glow);c.drawCircle(hx,hy,headR,head);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
