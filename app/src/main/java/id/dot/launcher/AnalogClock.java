package id.dot.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.TextClock;
import java.util.Calendar;

/** Analog face without a second hand. TextClock redraws it once a minute and supplies accessibility. */
final class AnalogClock extends TextClock {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int hand,minuteHand,tick;
    AnalogClock(Context c,int hand,int minuteHand,int tick){super(c);this.hand=hand;this.minuteHand=minuteHand;this.tick=tick;paint.setStrokeCap(Paint.Cap.ROUND);}
    @Override protected void onDraw(Canvas canvas){
        float radius=Math.min(getWidth(),getHeight())/2f;if(radius<=0)return;
        float x=radius,y=getHeight()/2f;
        paint.setColor(tick);
        for(int i=0;i<12;i++){
            double a=Math.PI*i/6;float inner=radius*(i%3==0?.82f:.88f);paint.setStrokeWidth(radius*(i%3==0?.035f:.018f));
            canvas.drawLine(x+(float)Math.sin(a)*inner,y-(float)Math.cos(a)*inner,x+(float)Math.sin(a)*radius*.95f,y-(float)Math.cos(a)*radius*.95f,paint);
        }
        Calendar now=Calendar.getInstance();
        int minute=now.get(Calendar.MINUTE);
        hand(canvas,x,y,Math.PI*(now.get(Calendar.HOUR)+minute/60.0)/6,radius*.5f,radius*.075f,hand);
        hand(canvas,x,y,Math.PI*minute/30.0,radius*.74f,radius*.045f,minuteHand);
        paint.setColor(minuteHand);canvas.drawCircle(x,y,radius*.06f,paint);
    }
    private void hand(Canvas canvas,float x,float y,double angle,float length,float width,int color){
        paint.setColor(color);paint.setStrokeWidth(width);
        canvas.drawLine(x,y,x+(float)Math.sin(angle)*length,y-(float)Math.cos(angle)*length,paint);
    }
}
