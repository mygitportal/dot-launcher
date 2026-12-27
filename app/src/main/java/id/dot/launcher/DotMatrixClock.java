package id.dot.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.TextClock;

/** Original 5x7 dot glyphs. TextClock supplies time, locale, accessibility and lifecycle. */
final class DotMatrixClock extends TextClock {
    /** 5x7 glyphs, one row per entry with the leftmost dot in bit 4. PackPreview draws the same digits. */
    static final int[][] DIGITS={
        {14,17,19,21,25,17,14},{4,12,4,4,4,4,14},{14,17,1,2,4,8,31},
        {30,1,1,14,1,1,30},{2,6,10,18,31,2,2},{31,16,16,30,1,1,30},
        {14,16,16,30,17,17,14},{31,1,2,4,8,8,8},
        {14,17,17,14,17,17,14},{14,17,17,15,1,1,14}
    };
    private final Paint dots=new Paint(Paint.ANTI_ALIAS_FLAG);
    DotMatrixClock(Context c){super(c);}
    @Override protected void onDraw(Canvas canvas){
        CharSequence value=getText();if(value==null||value.length()==0)return;
        int columns=0;
        for(int i=0;i<value.length();i++){
            char ch=value.charAt(i);if(Character.digit(ch,10)>=0)columns+=6;
            else if(ch==':')columns+=3;else if(Character.isWhitespace(ch))columns+=2;else{super.onDraw(canvas);return;}
        }
        float availableWidth=getWidth()-getPaddingLeft()-getPaddingRight();
        float availableHeight=getHeight()-getPaddingTop()-getPaddingBottom();
        float unit=Math.min(availableWidth/Math.max(1,columns-1),availableHeight/7.5f);
        if(unit<=0)return;
        float x=getPaddingLeft(), y=getPaddingTop()+(availableHeight-7*unit)/2;
        dots.setColor(getCurrentTextColor());float radius=unit*.37f;
        for(int i=0;i<value.length();i++){
            char ch=value.charAt(i);int digit=Character.digit(ch,10);
            if(digit>=0){
                for(int row=0;row<7;row++)for(int col=0;col<5;col++)
                    if((DIGITS[digit][row]&(1<<(4-col)))!=0)canvas.drawCircle(x+(col+.5f)*unit,y+(row+.5f)*unit,radius,dots);
                x+=6*unit;
            }else if(ch==':'){
                canvas.drawCircle(x+unit,y+2.5f*unit,radius,dots);canvas.drawCircle(x+unit,y+4.5f*unit,radius,dots);x+=3*unit;
            }else x+=2*unit;
        }
    }
}
