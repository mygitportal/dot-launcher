package id.dot.launcher;

import android.graphics.*;

/** Original Kosmos sky, painted once into a bitmap: no assets and no running animation. */
final class SpaceBackdrop {
    private SpaceBackdrop(){}
    static Bitmap create(int width,int height,float density,int surface){
        Bitmap bitmap=Bitmap.createBitmap(Math.max(1,width),Math.max(1,height),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bitmap);c.drawColor(surface);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setDither(true);
        float w=bitmap.getWidth(),h=bitmap.getHeight();
        glow(c,p,w*.92f,h*.14f,w*.85f,0x302A5BB8);
        glow(c,p,w*.05f,h*.58f,w*.9f,0x221C7FA6);
        glow(c,p,w*.6f,h*1.04f,w*1.1f,0x48357FD0);
        p.setShader(null);
        // Two faint orbits across the upper sky; a small planet sits on the inner one.
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,density));
        c.save();c.rotate(-18,w*.7f,h*.3f);
        p.setColor(0x2E7CC4FF);c.drawOval(w*-.05f,h*.18f,w*1.45f,h*.42f,p);
        p.setColor(0x1C7CC4FF);c.drawOval(w*-.35f,h*.1f,w*1.75f,h*.5f,p);
        c.restore();
        float[] planet=KosmosShapes.orbitPoint(w,h,KosmosShapes.PLANET_ANGLE);
        p.setStyle(Paint.Style.FILL);p.setColor(0x997CC4FF);c.drawCircle(planet[0],planet[1],3*density,p);
        for(StarField.Star s:StarField.generate(320,1977L)){
            int alpha=Math.round(s.glow*255);
            if(s.size>1.2f){p.setColor(Color.argb(alpha/6,124,196,255));c.drawCircle(s.x*w,s.y*h,s.size*density*2.6f,p);}
            p.setColor(Color.argb(alpha,226,238,255));c.drawCircle(s.x*w,s.y*h,s.size*density*.75f,p);
        }
        return bitmap;
    }
    private static void glow(Canvas c,Paint p,float x,float y,float radius,int color){
        p.setShader(new RadialGradient(x,y,radius,color,color&0x00FFFFFF,Shader.TileMode.CLAMP));c.drawCircle(x,y,radius,p);
    }
}
