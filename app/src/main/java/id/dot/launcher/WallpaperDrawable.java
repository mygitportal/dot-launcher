package id.dot.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Center-cropped wallpaper with a black scrim. Static: it costs nothing while the screen is idle. */
final class WallpaperDrawable extends Drawable {
    private final Bitmap bitmap;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG),scrim=new Paint();
    private final Rect source=new Rect();
    WallpaperDrawable(Bitmap bitmap,int dim){this.bitmap=bitmap;setDim(dim);}
    Bitmap bitmap(){return bitmap;}
    void setDim(int percent){scrim.setColor(Color.argb(WallpaperPolicy.alpha(percent),0,0,0));invalidateSelf();}
    @Override protected void onBoundsChange(Rect bounds){
        int[] r=WallpaperPolicy.cropRect(bitmap.getWidth(),bitmap.getHeight(),bounds.width(),bounds.height());
        source.set(r[0],r[1],r[0]+r[2],r[1]+r[3]);
    }
    @Override public void draw(Canvas canvas){
        Rect bounds=getBounds();if(bounds.isEmpty())return;
        canvas.drawBitmap(bitmap,source,bounds,paint);canvas.drawRect(bounds,scrim);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
