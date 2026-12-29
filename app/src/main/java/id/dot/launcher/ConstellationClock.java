package id.dot.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.TextClock;

/**
 * Digits drawn as constellations: a seven-segment figure whose corners are stars joined by faint lines. TextClock
 * supplies the time, locale, accessibility and the once-a-minute redraw.
 */
final class ConstellationClock extends TextClock {
    /** Seven-segment digits, a (top) to g (middle) as bits 0 to 6. */
    static final int[] SEGMENTS={0x3F,0x06,0x5B,0x4F,0x66,0x6D,0x7D,0x07,0x7F,0x6F};
    /** Each segment's two stars: 0 top left, 1 top right, 2 middle left, 3 middle right, 4 bottom left, 5 bottom right. */
    static final int[][] ENDS={{0,1},{1,3},{3,5},{4,5},{2,4},{0,2},{2,3}};
    private static final float[] NODE_X={0,1,0,1,0,1},NODE_Y={0,0,.5f,.5f,1,1};
    /** Small offsets in units, so the stars do not sit on a ruler. */
    private static final float[] JX={.12f,-.1f,-.14f,.1f,.08f,-.12f},JY={.1f,-.08f,.06f,-.1f,-.06f,.08f};
    private static final float WIDTH=3.4f,HEIGHT=7,STEP=5.4f,COLON=2.6f,SPACE=1.6f;
    private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG),star=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent;
    ConstellationClock(Context c,int accent){super(c);this.accent=accent;line.setStrokeCap(Paint.Cap.ROUND);}
    @Override protected void onDraw(Canvas canvas){
        CharSequence value=getText();if(value==null||value.length()==0)return;
        float columns=0;
        for(int i=0;i<value.length();i++){
            char ch=value.charAt(i);
            if(Character.digit(ch,10)>=0)columns+=STEP;else if(ch==':')columns+=COLON;else if(Character.isWhitespace(ch))columns+=SPACE;else{super.onDraw(canvas);return;}
        }
        columns-=STEP-WIDTH;
        float w=getWidth()-getPaddingLeft()-getPaddingRight(),h=getHeight()-getPaddingTop()-getPaddingBottom();
        // A unit of margin above and below keeps the stars' glow inside the view.
        float u=Math.min(w/Math.max(1,columns+2),h/(HEIGHT+2));if(u<=0)return;
        float x=getPaddingLeft()+u,top=getPaddingTop()+(h-HEIGHT*u)/2;int color=getCurrentTextColor();
        line.setStrokeWidth(Math.max(1,u*.14f));line.setColor((color&0xFFFFFF)|0x8C000000);
        for(int i=0;i<value.length();i++){
            char ch=value.charAt(i);int digit=Character.digit(ch,10);
            if(digit>=0){
                int lit=SEGMENTS[digit],used=0;
                for(int s=0;s<7;s++)if((lit&(1<<s))!=0){
                    int p=ENDS[s][0],q=ENDS[s][1];used|=(1<<p)|(1<<q);
                    canvas.drawLine(nx(x,u,p),ny(top,u,p),nx(x,u,q),ny(top,u,q),line);
                }
                for(int p=0;p<6;p++)if((used&(1<<p))!=0)star(canvas,nx(x,u,p),ny(top,u,p),u*((p+i)%3==0?.42f:.3f),color);
                x+=STEP*u;
            }else if(ch==':'){
                star(canvas,x+u*.7f,top+HEIGHT*u*.33f,u*.32f,accent);star(canvas,x+u*.7f,top+HEIGHT*u*.67f,u*.32f,accent);x+=COLON*u;
            }else x+=SPACE*u;
        }
    }
    private static float nx(float x,float u,int p){return x+(NODE_X[p]*WIDTH+JX[p])*u;}
    private static float ny(float top,float u,int p){return top+(NODE_Y[p]*HEIGHT+JY[p])*u;}
    private void star(Canvas canvas,float sx,float sy,float size,int color){
        star.setColor(0x24000000|(accent&0xFFFFFF));canvas.drawCircle(sx,sy,size*2f,star);
        star.setColor(color);canvas.drawCircle(sx,sy,size,star);
    }
}
