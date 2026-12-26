package id.dot.launcher;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.view.View;

/** Lightweight original 3x3 app-grid glyph. */
final class DrawerGlyph extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    DrawerGlyph(Context c,int color){super(c);paint.setColor(color);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float step=Math.min(getWidth(),getHeight())*.18f, x=getWidth()*.5f, y=getHeight()*.5f;
        for(int row=-1;row<=1;row++)for(int col=-1;col<=1;col++)
            canvas.drawCircle(x+col*step,y+row*step,step*.30f,paint);
    }
}
