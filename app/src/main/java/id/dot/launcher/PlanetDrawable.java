package id.dot.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Folder planet. The back layer draws the far half of the ring and the sphere; the front layer draws the near half. */
final class PlanetDrawable extends Drawable {
    private final int light,dark,ring;private final boolean front;private final float stroke;
    private final Paint sphere=new Paint(Paint.ANTI_ALIAS_FLAG),line=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF orbit=new RectF();
    PlanetDrawable(int light,int dark,int ring,boolean front,float stroke){
        this.light=light;this.dark=dark;this.ring=ring;this.front=front;this.stroke=stroke;
        line.setStyle(Paint.Style.STROKE);line.setStrokeWidth(stroke);line.setColor(ring);line.setStrokeCap(Paint.Cap.ROUND);
        // The near half passes over the mini icons; a faint stroke keeps them readable.
        if(front)line.setAlpha(Math.min(line.getAlpha(),0x50));
    }
    @Override protected void onBoundsChange(Rect b){
        float r=Math.min(b.width(),b.height())/2f;
        sphere.setShader(new RadialGradient(b.exactCenterX()-r*.35f,b.exactCenterY()-r*.4f,Math.max(1,r*1.5f),light,dark,Shader.TileMode.CLAMP));
        orbit.set(b.left+stroke,b.exactCenterY()-r*.34f,b.right-stroke,b.exactCenterY()+r*.34f);
    }
    @Override public void draw(Canvas canvas){
        Rect b=getBounds();if(b.isEmpty())return;float cx=b.exactCenterX(),cy=b.exactCenterY(),r=Math.min(b.width(),b.height())/2f;
        if(!front){
            if(ring!=0)arc(canvas,cx,cy,180);
            canvas.drawCircle(cx,cy,r,sphere);
        }else if(ring!=0)arc(canvas,cx,cy,0);
    }
    private void arc(Canvas canvas,float cx,float cy,float start){canvas.save();canvas.rotate(-16,cx,cy);canvas.drawArc(orbit,start,180,false,line);canvas.restore();}
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
