package id.dot.launcher;

import android.content.Context;
import android.graphics.*;
import android.widget.TextClock;
import java.util.Calendar;

/**
 * A ringed planet beside the digits; a small moon travels the ring with the minutes, behind the planet on the far side.
 * TextClock redraws it each minute; it is decoration, so TalkBack reads the digits next to it instead.
 */
final class SaturnClock extends TextClock {
    private static final float TILT=-16;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG),body=new Paint(Paint.ANTI_ALIAS_FLAG),ringPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent,moon;
    private final Path disc=new Path();private final RectF ringOval=new RectF(),innerOval=new RectF();
    private float x,y,pr,rx,ry;
    SaturnClock(Context c,int accent,int moon){
        super(c);this.accent=accent|0xFF000000;this.moon=moon;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ringPaint.setStyle(Paint.Style.STROKE);
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);x=w/2f;y=h/2f;
        // The ring is about 2.1 planet radii wide; the view's width decides the size.
        pr=Math.min(h*.34f,w/4.6f);rx=pr*2.1f;ry=rx*.27f;if(pr<=0)return;
        body.setShader(new LinearGradient(x-pr,y-pr,x+pr,y+pr,DockLayout.opaqueBlend(accent,0xFFFFFFFF,62),DockLayout.opaqueBlend(accent,0xFF000000,45),Shader.TileMode.CLAMP));
        disc.reset();disc.addCircle(x,y,pr,Path.Direction.CW);
        ringOval.set(x-rx,y-ry,x+rx,y+ry);innerOval.set(x-rx*.8f,y-ry*.8f,x+rx*.8f,y+ry*.8f);
    }
    @Override protected void onDraw(Canvas canvas){
        if(pr<=0)return;
        int m=Calendar.getInstance().get(Calendar.MINUTE);double a=Math.PI*m/30.0;
        // In the ring's own frame: the far side is the top half of the ellipse.
        float mx=x+(float)Math.sin(a)*rx,my=y-(float)Math.cos(a)*ry;boolean far=my<y;
        canvas.save();canvas.rotate(TILT,x,y);
        ring(canvas,180);if(far)moon(canvas,mx,my);
        canvas.restore();
        canvas.drawCircle(x,y,pr,body);
        // Two faint cloud bands, cut to the disc.
        canvas.save();canvas.clipPath(disc);canvas.rotate(TILT,x,y);
        paint.setColor(0x26000000);canvas.drawRect(x-pr,y-pr*.42f,x+pr,y-pr*.22f,paint);canvas.drawRect(x-pr,y+pr*.18f,x+pr,y+pr*.3f,paint);
        canvas.restore();
        canvas.save();canvas.rotate(TILT,x,y);
        ring(canvas,0);if(!far)moon(canvas,mx,my);
        canvas.restore();
    }
    /** The half of both ring bands that starts at angle start (0 near, 180 far). */
    private void ring(Canvas canvas,float start){
        ringPaint.setStrokeWidth(pr*.15f);ringPaint.setColor(0xC0000000|(DockLayout.opaqueBlend(accent,0xFFFFFFFF,40)&0xFFFFFF));canvas.drawArc(ringOval,start,180,false,ringPaint);
        ringPaint.setStrokeWidth(pr*.06f);ringPaint.setColor(0x80000000|(accent&0xFFFFFF));canvas.drawArc(innerOval,start,180,false,ringPaint);
    }
    private void moon(Canvas canvas,float mx,float my){
        paint.setColor(0x40000000|(accent&0xFFFFFF));canvas.drawCircle(mx,my,pr*.32f,paint);
        paint.setColor(moon);canvas.drawCircle(mx,my,pr*.17f,paint);
    }
}
