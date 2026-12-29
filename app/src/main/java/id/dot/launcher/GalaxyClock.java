package id.dot.launcher;

import android.content.Context;
import android.graphics.*;
import android.widget.TextClock;
import java.util.Calendar;

/**
 * A spiral galaxy as the face: the hour is a bright star on the inner orbit, the minute a star with a fading trail on the
 * rim. TextClock redraws it each minute; shapes and shaders are made when the size changes, so drawing allocates nothing.
 */
final class GalaxyClock extends TextClock {
    private static final int ARM=18;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG),glow=new Paint(Paint.ANTI_ALIAS_FLAG),core=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent,minuteColor,ring;
    /** Arm dots as x, y and radius, and their colours. */
    private final float[] dots=new float[ARM*2*3];private final int[] colors=new int[ARM*2];
    private float x,y,r;
    GalaxyClock(Context c,int accent,int minute,int ring){super(c);this.accent=accent|0xFF000000;minuteColor=minute;this.ring=ring;}
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);r=Math.min(w,h)/2f;x=w/2f;y=h/2f;if(r<=0)return;
        int rgb=accent&0xFFFFFF;
        glow.setShader(new RadialGradient(x,y,r*.72f,new int[]{0x55000000|rgb,0x1E000000|rgb,rgb},new float[]{0,.5f,1},Shader.TileMode.CLAMP));
        core.setShader(new RadialGradient(x,y,r*.16f,new int[]{0xFFFFFFFF,0xB0000000|rgb,rgb},new float[]{0,.35f,1},Shader.TileMode.CLAMP));
        // Two arms winding out, squashed and tilted like a disc seen at an angle.
        double tilt=-.42,cos=Math.cos(tilt),sin=Math.sin(tilt);int n=0;
        for(int a=0;a<2;a++)for(int i=0;i<ARM;i++){
            float t=(i+1f)/ARM;double d=.07+.55*t,th=a*Math.PI+t*3.5,px=d*Math.cos(th),py=d*Math.sin(th)*.6;
            dots[n*3]=x+(float)(px*cos-py*sin)*r;dots[n*3+1]=y+(float)(px*sin+py*cos)*r;dots[n*3+2]=r*(.04f-.022f*t);
            colors[n]=(Math.round(235-130*t)<<24)|(DockLayout.opaqueBlend(accent,0xFFFFFFFF,Math.round(25+70*t))&0xFFFFFF);n++;
        }
    }
    @Override protected void onDraw(Canvas canvas){
        if(r<=0)return;
        canvas.drawCircle(x,y,r*.72f,glow);
        for(int i=0;i<colors.length;i++){paint.setColor(colors[i]);canvas.drawCircle(dots[i*3],dots[i*3+1],dots[i*3+2],paint);}
        canvas.drawCircle(x,y,r*.16f,core);
        float rim=r*.88f,inner=r*.42f;
        paint.setColor(ring);
        for(int i=0;i<12;i++){double a=Math.PI*i/6;canvas.drawCircle(x+(float)Math.sin(a)*rim,y-(float)Math.cos(a)*rim,r*(i%3==0?.024f:.013f),paint);}
        Calendar now=Calendar.getInstance();int m=now.get(Calendar.MINUTE);
        double minute=Math.PI*m/30.0,hour=Math.PI*(now.get(Calendar.HOUR)+m/60.0)/6;
        // The minute star's trail: dots fading behind it along the rim.
        for(int i=6;i>=1;i--){
            double a=minute-i*.07;paint.setColor((Math.round(150-22*i)<<24)|(minuteColor&0xFFFFFF));
            canvas.drawCircle(x+(float)Math.sin(a)*rim,y-(float)Math.cos(a)*rim,r*(.05f-.005f*i),paint);
        }
        star(canvas,x+(float)Math.sin(minute)*rim,y-(float)Math.cos(minute)*rim,r*.055f,minuteColor);
        star(canvas,x+(float)Math.sin(hour)*inner,y-(float)Math.cos(hour)*inner,r*.07f,0xFFFFFFFF);
    }
    private void star(Canvas canvas,float sx,float sy,float size,int color){
        paint.setColor(0x40000000|(accent&0xFFFFFF));canvas.drawCircle(sx,sy,size*2.2f,paint);
        paint.setColor(color);canvas.drawCircle(sx,sy,size,paint);
    }
}
