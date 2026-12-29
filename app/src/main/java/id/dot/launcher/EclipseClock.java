package id.dot.launcher;

import android.content.Context;
import android.graphics.*;
import android.widget.TextClock;
import java.util.Calendar;

/**
 * A total eclipse: a dark disc with the time inside, a glowing corona around it and the bright "diamond ring" bead on
 * the rim at the minute. TextClock redraws it each minute and supplies accessibility.
 */
final class EclipseClock extends TextClock {
    private final Paint corona=new Paint(Paint.ANTI_ALIAS_FLAG),paint=new Paint(Paint.ANTI_ALIAS_FLAG),digits=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent,disc;
    private float x,y,r,dr;
    EclipseClock(Context c,int accent,int disc){
        super(c);this.accent=accent|0xFF000000;this.disc=disc|0xFF000000;
        digits.setTypeface(Typeface.create("sans-serif-thin",Typeface.NORMAL));digits.setTextAlign(Paint.Align.CENTER);
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);r=Math.min(w,h)/2f;x=w/2f;y=h/2f;dr=r*.6f;if(r<=0)return;
        int glow=DockLayout.opaqueBlend(accent,0xFFFFF4DC,45)&0xFFFFFF;float edge=dr/r;
        corona.setShader(new RadialGradient(x,y,r,new int[]{glow,0xF0000000|glow,0x70000000|(accent&0xFFFFFF),0x1C000000|(accent&0xFFFFFF),accent&0xFFFFFF},
            new float[]{edge*.97f,edge,edge+.1f,edge+.26f,1},Shader.TileMode.CLAMP));
        digits.setTextSize(dr*.5f);
    }
    @Override protected void onDraw(Canvas canvas){
        if(r<=0)return;
        canvas.drawCircle(x,y,r,corona);
        paint.setStyle(Paint.Style.FILL);paint.setColor(disc);canvas.drawCircle(x,y,dr,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,r*.012f));paint.setColor(0x99FFFFFF);canvas.drawCircle(x,y,dr,paint);
        paint.setStyle(Paint.Style.FILL);
        double a=Math.PI*Calendar.getInstance().get(Calendar.MINUTE)/30.0;
        float bx=x+(float)Math.sin(a)*dr,by=y-(float)Math.cos(a)*dr;
        paint.setColor(0x33FFFFFF);canvas.drawCircle(bx,by,r*.13f,paint);
        paint.setColor(0x80FFFFFF);canvas.drawCircle(bx,by,r*.07f,paint);
        paint.setColor(0xFFFFFFFF);canvas.drawCircle(bx,by,r*.035f,paint);
        CharSequence value=getText();
        if(value!=null&&value.length()>0){digits.setColor(getCurrentTextColor());canvas.drawText(value,0,value.length(),x,y-(digits.ascent()+digits.descent())/2,digits);}
    }
}
