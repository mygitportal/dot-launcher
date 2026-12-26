package id.dot.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Center-cropped wallpaper with a black scrim. Static: it costs nothing while the screen is idle. */
final class WallpaperDrawable extends Drawable {
    private final Bitmap bitmap;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG),scrim=new Paint();
    private final Rect source=new Rect(),target=new Rect();
    private int fullWidth,fullHeight;
    private float zoom=1f,shift;
    WallpaperDrawable(Bitmap bitmap,int dim){this.bitmap=bitmap;setDim(dim);}
    Bitmap bitmap(){return bitmap;}
    void setZoom(float value){if(zoom!=value){zoom=value;shift=0;invalidateSelf();}}
    void setParallax(float translationPx){
        float next=WallpaperPolicy.parallax(translationPx,fullHeight,zoom);
        if(next!=shift){shift=next;invalidateSelf();}
    }
    void setDim(int percent){scrim.setColor(Color.argb(WallpaperPolicy.alpha(percent),0,0,0));invalidateSelf();}
    @Override protected void onBoundsChange(Rect bounds){
        // Keep the tallest size seen at this width so an open keyboard clips the image instead of re-cropping it.
        if(bounds.width()!=fullWidth){fullWidth=bounds.width();fullHeight=bounds.height();}else fullHeight=Math.max(fullHeight,bounds.height());
        target.set(bounds.left,bounds.top,bounds.right,bounds.top+fullHeight);
        int[] r=WallpaperPolicy.cropRect(bitmap.getWidth(),bitmap.getHeight(),target.width(),target.height());
        source.set(r[0],r[1],r[0]+r[2],r[1]+r[3]);
    }
    @Override public void draw(Canvas canvas){
        Rect bounds=getBounds();if(bounds.isEmpty())return;
        canvas.save();canvas.clipRect(bounds);canvas.translate(0,shift);if(zoom!=1f)canvas.scale(zoom,zoom,target.exactCenterX(),target.exactCenterY());canvas.drawBitmap(bitmap,source,target,paint);canvas.restore();canvas.drawRect(bounds,scrim);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
