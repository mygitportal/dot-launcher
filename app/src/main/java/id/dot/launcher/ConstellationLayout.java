package id.dot.launcher;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.LinearLayout;
import java.util.ArrayList;

/** Vertical list of letter rows joined by faint constellation lines. Decoration only; reading order is unchanged. */
final class ConstellationLayout extends LinearLayout {
    private final ArrayList<ArrayList<View>> rows=new ArrayList<>();
    private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect a=new Rect(),b=new Rect();
    ConstellationLayout(Context c,int color,float width){super(c);setOrientation(VERTICAL);line.setColor(color);line.setStrokeWidth(width);}
    void startRow(){rows.add(new ArrayList<>());}
    void addStar(View star){if(rows.isEmpty())startRow();rows.get(rows.size()-1).add(star);}
    @Override protected void dispatchDraw(Canvas canvas){
        // Along each row, then down alternating ends, like a snake through the sky.
        for(int r=0;r<rows.size();r++){
            ArrayList<View> row=rows.get(r);
            for(int i=1;i<row.size();i++)join(canvas,row.get(i-1),row.get(i));
            if(r+1<rows.size()&&!row.isEmpty()&&!rows.get(r+1).isEmpty()){
                ArrayList<View> next=rows.get(r+1);
                if(r%2==0)join(canvas,row.get(row.size()-1),next.get(next.size()-1));else join(canvas,row.get(0),next.get(0));
            }
        }
        super.dispatchDraw(canvas);
    }
    private void join(Canvas canvas,View from,View to){
        if(from.getWidth()==0||to.getWidth()==0)return;
        from.getDrawingRect(a);offsetDescendantRectToMyCoords(from,a);to.getDrawingRect(b);offsetDescendantRectToMyCoords(to,b);
        canvas.drawLine(a.exactCenterX(),a.exactCenterY(),b.exactCenterX(),b.exactCenterY(),line);
    }
    /** Round star cell; stays a circle in any cell shape. */
    static Drawable star(int fill,int ring,float stroke){
        return new Drawable(){
            private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas canvas){
                Rect bounds=getBounds();float r=Math.min(bounds.width(),bounds.height())/2f-stroke;if(r<=0)return;
                p.setStyle(Paint.Style.FILL);p.setColor(fill);canvas.drawCircle(bounds.exactCenterX(),bounds.exactCenterY(),r,p);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setColor(ring);canvas.drawCircle(bounds.exactCenterX(),bounds.exactCenterY(),r,p);
            }
            @Override public void setAlpha(int alpha){}
            @Override public void setColorFilter(ColorFilter filter){}
            @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        };
    }
}
