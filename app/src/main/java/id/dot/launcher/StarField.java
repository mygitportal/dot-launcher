package id.dot.launcher;

import java.util.Random;

/** Deterministic star positions in 0..1 coordinates, so the sky looks the same after every start. */
final class StarField {
    static final class Star {final float x,y,size,glow;Star(float x,float y,float size,float glow){this.x=x;this.y=y;this.size=size;this.glow=glow;}}
    private StarField(){}
    /** Size is in dp. Most stars are faint pinpoints; a few are larger. */
    static Star[] generate(int count,long seed){
        Random r=new Random(seed);Star[] stars=new Star[Math.max(0,count)];
        for(int i=0;i<stars.length;i++){
            float x=r.nextFloat(),y=r.nextFloat(),rare=r.nextFloat();
            float size=rare>.96f?1.3f+r.nextFloat()*.5f:.35f+r.nextFloat()*.55f;
            stars[i]=new Star(x,y,size,.25f+r.nextFloat()*(rare>.96f?.75f:.5f));
        }
        return stars;
    }
}
