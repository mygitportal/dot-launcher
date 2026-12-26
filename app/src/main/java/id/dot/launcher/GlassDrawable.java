package id.dot.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewParent;

/**
 * Frosted panel: the matching region of a pre-blurred wallpaper, the wallpaper dim, a tint and a light edge.
 * Position comes from layout, not from translation, so it is correct once a transition has settled.
 */
final class GlassDrawable extends Drawable {
    private final View owner,host;
    private final Bitmap blurred;
    private final float radius,stroke;
    private final Paint image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG),shade=new Paint(Paint.ANTI_ALIAS_FLAG),edge=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private final Matrix matrix=new Matrix();
    private final int tint,dim;
    private final float zoom;
    GlassDrawable(View owner,View host,Bitmap blurred,int tint,int dim,float radius,float stroke,float zoom){
        this.zoom=zoom;this.owner=owner;this.host=host;this.blurred=blurred;this.tint=tint;this.dim=dim;this.radius=radius;this.stroke=stroke;
        if(blurred!=null)image.setShader(new BitmapShader(blurred,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
        edge.setStyle(Paint.Style.STROKE);edge.setStrokeWidth(stroke);edge.setColor(0x40FFFFFF);
    }
    @Override public void draw(Canvas canvas){
        rect.set(getBounds());if(rect.isEmpty())return;
        float x=0,y=0;View view=owner;boolean found=false;
        while(view!=null){
            if(view==host){found=true;break;}
            ViewParent parent=view.getParent();if(!(parent instanceof View))break;
            x+=view.getLeft()-((View)parent).getScrollX();y+=view.getTop()-((View)parent).getScrollY();view=(View)parent;
        }
        if(blurred!=null&&found&&host.getWidth()>0&&host.getHeight()>0){
            int[] crop=WallpaperPolicy.cropRect(blurred.getWidth(),blurred.getHeight(),host.getWidth(),host.getHeight());
            float scale=(float)host.getWidth()/crop[2];
            matrix.setScale(scale,(float)host.getHeight()/crop[3]);matrix.postTranslate(-crop[0]*scale-x,-crop[1]*((float)host.getHeight()/crop[3])-y);
            if(zoom!=1f)matrix.postScale(zoom,zoom,host.getWidth()/2f-x,host.getHeight()/2f-y);
            image.getShader().setLocalMatrix(matrix);canvas.drawRoundRect(rect,radius,radius,image);
            shade.setColor(Color.argb(WallpaperPolicy.alpha(dim),0,0,0));canvas.drawRoundRect(rect,radius,radius,shade);
        }
        shade.setColor(tint);canvas.drawRoundRect(rect,radius,radius,shade);
        rect.inset(stroke/2,stroke/2);canvas.drawRoundRect(rect,radius,radius,edge);
    }
    @Override public void getOutline(Outline outline){outline.setRoundRect(getBounds(),radius);}
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
