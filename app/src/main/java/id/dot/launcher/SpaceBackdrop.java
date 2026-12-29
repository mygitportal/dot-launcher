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
        if(sky.dotColor!=0&&sky.dotEdge==0){float[] dot=sky.dot(w,h);p.setColor(sky.dotColor);c.drawCircle(dot[0],dot[1],sky.dotRadius*density,p);}
        int sr=(sky.starColor>>16)&255,sg=(sky.starColor>>8)&255,sb=sky.starColor&255,hr=(sky.haloColor>>16)&255,hg=(sky.haloColor>>8)&255,hb=sky.haloColor&255;
        for(StarField.Star s:StarField.generate(sky.stars,sky.seed)){
            int alpha=Math.round(s.glow*255);if(sky.starAlpha!=255)alpha=alpha*sky.starAlpha/255;
            if(s.size>1.2f){p.setColor(Color.argb(alpha/6,hr,hg,hb));c.drawCircle(s.x*w,s.y*h,s.size*density*2.6f,p);}
            p.setColor(Color.argb(alpha,sr,sg,sb));c.drawCircle(s.x*w,s.y*h,s.size*density*.75f,p);
        }
        // Last, so a sun, the black hole and the planet hide the stars behind them. The last star left its alpha on the
        // paint, and a shader is drawn at that alpha: opaque again.
        p.setColor(Color.BLACK);
        if(sky.dotColor!=0&&sky.dotEdge!=0){
            float[] dot=sky.dot(w,h);float r=Math.max(1,sky.dotRadius*density);
            p.setShader(new RadialGradient(dot[0],dot[1],r,new int[]{sky.dotColor,sky.dotColor,sky.dotEdge},new float[]{0,.5f,1},Shader.TileMode.CLAMP));
            c.drawCircle(dot[0],dot[1],r,p);p.setShader(null);
        }
        if(sky.hole!=null)hole(c,p,w,h,density,sky.hole);
        if(sky.limb!=null)limb(c,p,w,h,density,sky.limb);
        return bitmap;
    }
    private static void glow(Canvas c,Paint p,float w,float h,SkyStyle.Glow g){
        float x=w*g.x,y=h*g.y,radius=w*g.radius;
        p.setShader(new RadialGradient(x,y,radius,g.color,g.color&0x00FFFFFF,Shader.TileMode.CLAMP));
        if(g.round()){c.drawCircle(x,y,radius,p);return;}
        c.save();c.rotate(g.angle,x,y);c.scale(1f,g.squash,x,y);c.drawCircle(x,y,radius,p);c.restore();
    }

    /** The lensed glow, the disk's far half, the shadow over it, the photon ring, then the disk's near half in front. */
    private static void hole(Canvas c,Paint p,float w,float h,float density,SkyStyle.Hole o){
        float x=w*o.x,y=h*o.y,r=w*o.radius,outer=Math.max(r+1,r*o.haloScale),disk=Math.max(r+1,w*o.diskRadius);
        p.setShader(new RadialGradient(x,y,outer,new int[]{o.halo,o.halo,o.halo&0x00FFFFFF},new float[]{0,r/outer,1},Shader.TileMode.CLAMP));
        c.drawCircle(x,y,outer,p);
        // The disk is brightest where it meets the shadow and fades outwards.
        Shader band=new RadialGradient(x,y,disk,new int[]{o.disk,o.disk,o.disk&0x00FFFFFF},new float[]{0,r/disk,1},Shader.TileMode.CLAMP);
        p.setShader(band);diskBand(c,p,x,y,disk,o,false);p.setShader(null);
        streaks(c,p,x,y,r,density,o,false);
        // The disk's far side, bent by the hole's gravity into an arc over the shadow.
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(Math.max(1,2.2f*density));p.setColor(fadeTo(o.streak,.55f));
        float lens=r*1.32f;c.drawArc(x-lens,y-lens,x+lens,y+lens,200,140,false,p);
        p.setStyle(Paint.Style.FILL);p.setColor(o.shadow);c.drawCircle(x,y,r,p);
        float ring=Math.max(1,o.ringDp*density);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(ring);p.setColor(o.ring);c.drawCircle(x,y,r+ring/2,p);p.setStyle(Paint.Style.FILL);
        p.setShader(band);diskBand(c,p,x,y,disk,o,true);p.setShader(null);
        streaks(c,p,x,y,r,density,o,true);
        p.setStrokeCap(Paint.Cap.BUTT);
    }
    /** Fine bright lines of the disk at 1.5, 2 and 2.6 shadow radii, fainter outwards: the near or the far half. */
    private static void streaks(Canvas c,Paint p,float x,float y,float r,float density,SkyStyle.Hole o,boolean near){
        c.save();c.rotate(o.angle,x,y);p.setStyle(Paint.Style.STROKE);
        float[] scale={1.5f,2f,2.6f},width={2.4f,1.6f,1.1f},share={1f,.6f,.35f};
        for(int i=0;i<scale.length;i++){
            float rx=r*scale[i],ry=rx*o.diskSquash;p.setStrokeWidth(Math.max(1,width[i]*density));p.setColor(fadeTo(o.streak,share[i]));
            c.drawArc(x-rx,y-ry,x+rx,y+ry,near?0:180,180,false,p);
        }
        p.setStyle(Paint.Style.FILL);c.restore();
    }
    private static int fadeTo(int c,float share){return Math.round((c>>>24)*share)<<24|(c&0xFFFFFF);}
    /** Half the flattened, tilted disk: the near half below its axis, which passes in front of the shadow, or the far half above it. */
    private static void diskBand(Canvas c,Paint p,float x,float y,float disk,SkyStyle.Hole o,boolean near){
        c.save();c.rotate(o.angle,x,y);
        if(near)c.clipRect(x-disk,y,x+disk,y+disk);else c.clipRect(x-disk,y-disk,x+disk,y);
        c.scale(1f,o.diskSquash,x,y);c.drawCircle(x,y,disk,p);c.restore();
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
