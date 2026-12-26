package id.dot.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Passive indicator occupying a separate layout strip, never a touch target. */
final class ScrollRail extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int first,visible,total;
    private final float density,minThumb;
    ScrollRail(Context context,int color){
        super(context);density=getResources().getDisplayMetrics().density;minThumb=18*density;
        paint.setColor(color);paint.setAlpha(175);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClickable(false);setLongClickable(false);setFocusable(false);
    }
    void update(int first,int visible,int total){
        if(this.first==first&&this.visible==visible&&this.total==total)return;
        this.first=first;this.visible=visible;this.total=total;invalidate();
    }
    @Override protected void onDraw(Canvas canvas){
        if(!ScrollProgress.visible(visible,total))return;
        float track=Math.max(0,getHeight()-8*density),thumb=ScrollProgress.height(track,minThumb,visible,total);
        float top=4*density+ScrollProgress.top(track,thumb,first,visible,total);
        float center=getWidth()/2f,half=Math.min(density,getWidth()/2f);
        if(thumb>0)canvas.drawRoundRect(center-half,top,center+half,top+thumb,half,half,paint);
    }
}
