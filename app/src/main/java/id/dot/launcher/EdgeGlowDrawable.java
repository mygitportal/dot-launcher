package id.dot.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Thin light edge, brightest along the top, drawn over a panel as its foreground. */
final class EdgeGlowDrawable extends Drawable {
    private final int color;private final float radius,stroke;
    private final Paint edge=new Paint(Paint.ANTI_ALIAS_FLAG),halo=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    EdgeGlowDrawable(int color,float radius,float stroke){
        this.color=color&0xFFFFFF;this.radius=radius;this.stroke=stroke;
        edge.setStyle(Paint.Style.STROKE);edge.setStrokeWidth(stroke);halo.setStyle(Paint.Style.STROKE);halo.setStrokeWidth(stroke*4);
    }
    @Override protected void onBoundsChange(Rect b){
        edge.setShader(new LinearGradient(0,b.top,0,b.bottom,0xCC000000|color,0x18000000|color,Shader.TileMode.CLAMP));
        halo.setShader(new LinearGradient(0,b.top,0,b.top+b.height()*.5f,0x30000000|color,0x00000000|color,Shader.TileMode.CLAMP));
    }
    @Override public void draw(Canvas canvas){
        rect.set(getBounds());if(rect.isEmpty())return;
        rect.inset(stroke*2,stroke*2);canvas.drawRoundRect(rect,radius,radius,halo);
        rect.set(getBounds());rect.inset(stroke/2,stroke/2);canvas.drawRoundRect(rect,radius,radius,edge);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
