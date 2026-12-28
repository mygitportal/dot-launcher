package id.dot.launcher;

import android.graphics.*;

/** An original sky (SkyStyle), painted once into a bitmap: no assets and no running animation. */
final class SpaceBackdrop {
    private SpaceBackdrop(){}
    static Bitmap create(int width,int height,float density,SkyStyle sky,int surface){
        Bitmap bitmap=Bitmap.createBitmap(Math.max(1,width),Math.max(1,height),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bitmap);c.drawColor(surface);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setDither(true);
        float w=bitmap.getWidth(),h=bitmap.getHeight();
        for(SkyStyle.Glow g:sky.glows)glow(c,p,w,h,g);
        p.setShader(null);
        if(sky.orbits()){
            // Two faint orbits across the upper sky; the dot can sit on the inner one.
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,density));
            c.save();c.rotate(-18,w*.7f,h*.3f);
            if(sky.innerOrbit!=0){p.setColor(sky.innerOrbit);c.drawOval(w*-.05f,h*.18f,w*1.45f,h*.42f,p);}
            if(sky.outerOrbit!=0){p.setColor(sky.outerOrbit);c.drawOval(w*-.35f,h*.1f,w*1.75f,h*.5f,p);}
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
        if(sky.dotColor!=0){float[] dot=sky.dot(w,h);p.setColor(sky.dotColor);c.drawCircle(dot[0],dot[1],sky.dotRadius*density,p);}
        int sr=(sky.starColor>>16)&255,sg=(sky.starColor>>8)&255,sb=sky.starColor&255,hr=(sky.haloColor>>16)&255,hg=(sky.haloColor>>8)&255,hb=sky.haloColor&255;
        for(StarField.Star s:StarField.generate(sky.stars,sky.seed)){
            int alpha=Math.round(s.glow*255);if(sky.starAlpha!=255)alpha=alpha*sky.starAlpha/255;
            if(s.size>1.2f){p.setColor(Color.argb(alpha/6,hr,hg,hb));c.drawCircle(s.x*w,s.y*h,s.size*density*2.6f,p);}
            p.setColor(Color.argb(alpha,sr,sg,sb));c.drawCircle(s.x*w,s.y*h,s.size*density*.75f,p);
        }
        // Last, so the planet hides the stars behind it.
        if(sky.limb!=null)limb(c,p,w,h,density,sky.limb);
        return bitmap;
    }
    private static void glow(Canvas c,Paint p,float w,float h,SkyStyle.Glow g){
        float x=w*g.x,y=h*g.y,radius=w*g.radius;
        p.setShader(new RadialGradient(x,y,radius,g.color,g.color&0x00FFFFFF,Shader.TileMode.CLAMP));
        if(g.round()){c.drawCircle(x,y,radius,p);return;}
        c.save();c.rotate(g.angle,x,y);c.scale(1f,g.squash,x,y);c.drawCircle(x,y,radius,p);c.restore();
    }
    /** Atmosphere just outside the edge, the disc lit at its top and darker lower down, then a thin bright rim. */
    private static void limb(Canvas c,Paint p,float w,float h,float density,SkyStyle.Limb l){
        float r=w*l.radius,x=w*l.x,top=h*l.top,y=top+r,outer=r+w*l.haloWidth;
        int clear=l.halo&0x00FFFFFF;
        p.setShader(new RadialGradient(x,y,outer,new int[]{clear,clear,l.halo,clear},new float[]{0,Math.max(0,(r-w*.03f)/outer),r/outer,1},Shader.TileMode.CLAMP));
        c.drawCircle(x,y,outer,p);
        p.setShader(new LinearGradient(0,top,0,top+Math.max(1,h-top),l.lit,l.dark,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,r,p);
        p.setShader(new LinearGradient(0,top,0,top+Math.max(1,(h-top)*.7f),l.rim,l.rim&0x00FFFFFF,Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,l.rimDp*density));
        c.drawCircle(x,y,r,p);
        p.setStyle(Paint.Style.FILL);p.setShader(null);
    }
}
