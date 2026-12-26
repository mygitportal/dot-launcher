package id.dot.launcher;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Today's moon. Recomputed whenever Home becomes visible; it has no timer of its own. */
final class MoonView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path lit=new Path();
    private final int light,dark;
    MoonView(Context c,int light,int dark){super(c);this.light=light;this.dark=dark;}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(visibility==VISIBLE)invalidate();}
    @Override protected void onDraw(Canvas canvas){
        float r=Math.min(getWidth(),getHeight())/2f*.92f,x=getWidth()/2f,y=getHeight()/2f;if(r<=0)return;
        double f=MoonPhase.fraction(System.currentTimeMillis());
        paint.setColor(dark);canvas.drawCircle(x,y,r,paint);
        // Lit half of the disc, closed by the elliptical terminator. Waxing is lit on the right.
        float side=f<.5?1f:-1f,edge=(float)Math.cos(2*Math.PI*f)*r;
        RectF disc=new RectF(x-r,y-r,x+r,y+r),terminator=new RectF(x-Math.abs(edge),y-r,x+Math.abs(edge),y+r);
        lit.reset();lit.arcTo(disc,-90,180*side,true);
        lit.arcTo(terminator,90,(edge>0?-180:180)*side);lit.close();
        paint.setColor(light);canvas.drawPath(lit,paint);
    }
}
