package id.dot.launcher;

import android.content.Context;
import android.graphics.*;
import android.widget.TextClock;
import java.util.Calendar;

/** Planets as hands: the inner one shows the hour, the outer one the minute. TextClock redraws it each minute. */
final class OrbitClock extends TextClock {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int sun,hour,minute,ring;
    OrbitClock(Context c,int sun,int hour,int minute,int ring){super(c);this.sun=sun;this.hour=hour;this.minute=minute;this.ring=ring;}
    @Override protected void onDraw(Canvas canvas){
        float r=Math.min(getWidth(),getHeight())/2f,x=getWidth()/2f,y=getHeight()/2f;if(r<=0)return;
        float inner=r*.52f,outer=r*.86f;
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,r*.012f));paint.setColor(ring);
        canvas.drawCircle(x,y,inner,paint);canvas.drawCircle(x,y,outer,paint);
        // Twelve faint markers keep the positions readable.
        paint.setStyle(Paint.Style.FILL);
        for(int i=0;i<12;i++){double a=Math.PI*i/6;canvas.drawCircle(x+(float)Math.sin(a)*outer,y-(float)Math.cos(a)*outer,r*(i%3==0?.028f:.015f),paint);}
        paint.setColor((sun&0x00FFFFFF)|0x33000000);canvas.drawCircle(x,y,r*.25f,paint);
        paint.setColor(sun);canvas.drawCircle(x,y,r*.15f,paint);
        Calendar now=Calendar.getInstance();int m=now.get(Calendar.MINUTE);
        planet(canvas,x,y,inner,Math.PI*(now.get(Calendar.HOUR)+m/60.0)/6,r*.11f,hour);
        planet(canvas,x,y,outer,Math.PI*m/30.0,r*.085f,minute);
    }
    private void planet(Canvas canvas,float x,float y,float orbit,double angle,float size,int color){
        paint.setColor(color);canvas.drawCircle(x+(float)Math.sin(angle)*orbit,y-(float)Math.cos(angle)*orbit,size,paint);
    }
}
