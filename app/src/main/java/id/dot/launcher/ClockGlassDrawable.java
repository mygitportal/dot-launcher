package id.dot.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/**
 * A ClockGlassStyle painted over the clock glass and under the clock: haze, the horizon, stars, then the edge glow. Shaders
 * and star positions are made when the bounds change; draw only paints, and nothing invalidates it.
 */
final class ClockGlassDrawable extends Drawable {
    private final ClockGlassStyle style;private final float density,radius,padX,padY;
    private final Paint[] haze;private final Paint horizon=new Paint(Paint.ANTI_ALIAS_FLAG),dot=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final EdgeGlowDrawable edge;
    private final RectF rect=new RectF();
    private ClockGlassStyle.Spot[] stars=new ClockGlassStyle.Spot[0];private float left,top;
    /** radius is the glass's corner and padX, padY its padding, in pixels. */
    ClockGlassDrawable(ClockGlassStyle style,float density,float radius,float padX,float padY){
        this.style=style;this.density=density;this.radius=radius;this.padX=padX;this.padY=padY;
        haze=new Paint[style.haze.length];for(int i=0;i<haze.length;i++){haze[i]=new Paint(Paint.ANTI_ALIAS_FLAG);haze[i].setDither(true);}
        horizon.setDither(true);
        edge=style.edge!=0?new EdgeGlowDrawable(style.edge,radius,Math.max(1,Math.round(ClockGlassStyle.EDGE_DP*density))):null;
    }
    @Override protected void onBoundsChange(Rect b){
        float w=b.width(),h=b.height();
        for(int i=0;i<haze.length;i++){
            SkyStyle.Glow g=style.haze[i];float x=b.left+w*g.x,y=b.top+h*g.y;
            RadialGradient shader=new RadialGradient(x,y,Math.max(1,w*g.radius),g.color,g.color&0x00FFFFFF,Shader.TileMode.CLAMP);
            if(!g.round()){Matrix m=new Matrix();m.setScale(1f,g.squash,x,y);m.postRotate(g.angle,x,y);shader.setLocalMatrix(m);}
            haze[i].setShader(shader);
        }
        // One radial gradient from the disc's centre: dark deep down, lit at the edge, the rim, then the fading atmosphere.
        float[] stops=style.horizonStops(w,density,padY);
        if(stops!=null){
            float outer=stops[stops.length-1];float[] at=new float[stops.length];for(int i=0;i<at.length;i++)at[i]=stops[i]/outer;
            horizon.setShader(new RadialGradient(b.exactCenterX(),b.bottom-style.horizonDepth(density,padY)+w*style.horizon.radius,outer,style.horizonColors(),at,Shader.TileMode.CLAMP));
        }else horizon.setShader(null);
        stars=style.stars(w,h,density,radius,padX,padY);left=b.left;top=b.top;
        if(edge!=null)edge.setBounds(b);
    }
    @Override public void draw(Canvas canvas){
        rect.set(getBounds());if(rect.isEmpty())return;
        for(Paint p:haze)canvas.drawRoundRect(rect,radius,radius,p);
        if(horizon.getShader()!=null)canvas.drawRoundRect(rect,radius,radius,horizon);
        for(ClockGlassStyle.Spot s:stars){
            if(s.halo>0){dot.setColor(s.haloColor);canvas.drawCircle(left+s.x,top+s.y,s.halo,dot);}
            dot.setColor(s.color);canvas.drawCircle(left+s.x,top+s.y,s.core,dot);
        }
        if(edge!=null)edge.draw(canvas);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
