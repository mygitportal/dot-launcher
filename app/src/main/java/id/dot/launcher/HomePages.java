package id.dot.launcher;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.*;
import android.widget.FrameLayout;

/** Views of the free-placement Home: a page that lays out cells, the page dots and frames that fit content into a cell. */
final class HomePages {
    private HomePages(){}

    /** Where a child of a Page sits, and what it shows. */
    static final class Cell extends ViewGroup.LayoutParams {
        HomeGrid.Item item;String signature="";int x,y,spanX=1,spanY=1,inset;
        Cell(){super(MATCH_PARENT,MATCH_PARENT);}
    }

    /** One Home page. Children fill their cells; edit mode marks free cells; a drag shows the drop footprint. */
    static final class Page extends ViewGroup {
        static final int FREE=1,TARGET=2,BLOCKED=3;
        final int index,columns,rows;
        private boolean[] used=new boolean[0];private boolean marks;private Drawable mark;private int markSize;
        private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG),edge=new Paint(Paint.ANTI_ALIAS_FLAG),dashed=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box=new RectF();private final float radius;
        private int hx=-1,hy,hsx,hsy,style;
        Page(Context context,int index,int columns,int rows,int accent,int muted,float density){
            super(context);this.index=index;this.columns=columns;this.rows=rows;radius=16*density;
            setClipChildren(false);setClipToPadding(false);
            fill.setColor((accent&0xFFFFFF)|0x2E000000);edge.setColor(accent);edge.setStyle(Paint.Style.STROKE);edge.setStrokeWidth(Math.max(1,1.5f*density));
            dashed.setColor(muted);dashed.setStyle(Paint.Style.STROKE);dashed.setStrokeWidth(Math.max(1,density));dashed.setPathEffect(new DashPathEffect(new float[]{4*density,3*density},0));
        }
        int areaWidth(){return Math.max(0,getWidth()-getPaddingLeft()-getPaddingRight());}
        int areaHeight(){return Math.max(0,getHeight()-getPaddingTop()-getPaddingBottom());}
        /** Cell column under x in this page's coordinates, or -1. */
        int column(float x){return HomeGridLayout.cellAt(x-getPaddingLeft(),areaWidth(),columns);}
        int row(float y){return HomeGridLayout.cellAt(y-getPaddingTop(),areaHeight(),rows);}
        /** Faint marks in free cells while editing or dragging; used is indexed y*columns+x. */
        void setMarks(boolean show,Drawable drawable,int size,boolean[] occupied){
            if(!show&&!marks)return;
            marks=show;mark=drawable;markSize=size;used=occupied==null?new boolean[0]:occupied;invalidate();
        }
        /** False when this footprint was already shown. */
        boolean setHighlight(int x,int y,int spanX,int spanY,int kind){
            if(hx==x&&hy==y&&hsx==spanX&&hsy==spanY&&style==kind)return false;
            hx=x;hy=y;hsx=spanX;hsy=spanY;style=kind;invalidate();return true;
        }
        void clearHighlight(){if(hx>=0){hx=-1;invalidate();}}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int width=MeasureSpec.getSize(widthSpec),height=MeasureSpec.getSize(heightSpec);setMeasuredDimension(width,height);
            int w=Math.max(0,width-getPaddingLeft()-getPaddingRight()),h=Math.max(0,height-getPaddingTop()-getPaddingBottom());
            for(int i=0;i<getChildCount();i++){
                View child=getChildAt(i);if(child.getVisibility()==GONE)continue;Cell c=(Cell)child.getLayoutParams();
                int cw=Math.max(0,HomeGridLayout.extent(c.x,c.spanX,w,columns)-2*c.inset),ch=Math.max(0,HomeGridLayout.extent(c.y,c.spanY,h,rows)-2*c.inset);
                child.measure(MeasureSpec.makeMeasureSpec(cw,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(ch,MeasureSpec.EXACTLY));
            }
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            int w=areaWidth(),h=areaHeight();
            for(int i=0;i<getChildCount();i++){
                View child=getChildAt(i);if(child.getVisibility()==GONE)continue;Cell c=(Cell)child.getLayoutParams();
                int left=getPaddingLeft()+HomeGridLayout.start(c.x,w,columns)+c.inset,top=getPaddingTop()+HomeGridLayout.start(c.y,h,rows)+c.inset;
                child.layout(left,top,left+child.getMeasuredWidth(),top+child.getMeasuredHeight());
            }
        }
        @Override protected void dispatchDraw(Canvas canvas){
            int w=areaWidth(),h=areaHeight(),pl=getPaddingLeft(),pt=getPaddingTop();
            if(marks&&mark!=null&&used.length==columns*rows)for(int y=0;y<rows;y++)for(int x=0;x<columns;x++){
                if(used[y*columns+x])continue;
                int cx=pl+HomeGridLayout.start(x,w,columns)+HomeGridLayout.extent(x,1,w,columns)/2,cy=pt+HomeGridLayout.start(y,h,rows)+HomeGridLayout.extent(y,1,h,rows)/2;
                mark.setBounds(cx-markSize/2,cy-markSize/2,cx+markSize/2,cy+markSize/2);mark.draw(canvas);
            }
            if(hx>=0&&hsx>0&&hsy>0){
                float inset=edge.getStrokeWidth()*2;
                box.set(pl+HomeGridLayout.start(hx,w,columns)+inset,pt+HomeGridLayout.start(hy,h,rows)+inset,pl+HomeGridLayout.start(hx+hsx,w,columns)-inset,pt+HomeGridLayout.start(hy+hsy,h,rows)-inset);
                if(style==BLOCKED)canvas.drawRoundRect(box,radius,radius,dashed);
                else{canvas.drawRoundRect(box,radius,radius,fill);if(style==TARGET)canvas.drawRoundRect(box,radius,radius,fill);canvas.drawRoundRect(box,radius,radius,edge);}
            }
            super.dispatchDraw(canvas);
        }
        @Override protected boolean checkLayoutParams(ViewGroup.LayoutParams p){return p instanceof Cell;}
        @Override protected ViewGroup.LayoutParams generateDefaultLayoutParams(){return new Cell();}
        @Override protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p){return new Cell();}
        @Override public ViewGroup.LayoutParams generateLayoutParams(AttributeSet attrs){return new Cell();}
        @Override public boolean shouldDelayChildPressedState(){return false;}
    }

    /** Page indicator: one dot per page, the current one larger in the accent colour. Draws only when it changes. */
    static final class Dots extends View {
        private int count=1,current;
        private final Paint on=new Paint(Paint.ANTI_ALIAS_FLAG),off=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radius,gap;
        Dots(Context context,int accent,int muted,float density){
            super(context);on.setColor(accent);off.setColor((muted&0xFFFFFF)|0x80000000);radius=3*density;gap=8*density;
        }
        /** False when nothing changed. */
        boolean set(int count,int current){
            if(this.count==count&&this.current==current)return false;
            this.count=Math.max(1,count);this.current=current;invalidate();return true;
        }
        @Override protected void onDraw(Canvas canvas){
            float big=radius*1.35f,step=radius*2+gap,total=count*radius*2+(count-1)*gap,x=(getWidth()-total)/2f+radius,y=getHeight()/2f;
            for(int i=0;i<count;i++,x+=step)canvas.drawCircle(x,y,i==current?big:radius,i==current?on:off);
        }
    }

    /** Shows one child at its natural height, scaled down when it is taller than this frame; it fills the width either way. */
    static final class Fit extends FrameLayout {
        private float scale=1f;
        Fit(Context context){super(context);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int width=MeasureSpec.getSize(widthSpec),height=MeasureSpec.getSize(heightSpec);setMeasuredDimension(width,height);
            if(getChildCount()==0)return;
            View child=getChildAt(0);
            int aw=Math.max(1,width-getPaddingLeft()-getPaddingRight()),ah=Math.max(1,height-getPaddingTop()-getPaddingBottom());
            int unbounded=MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED);
            child.measure(MeasureSpec.makeMeasureSpec(aw,MeasureSpec.EXACTLY),unbounded);
            float s=1f;int ch=child.getMeasuredHeight();
            // Scaled down, the child gets more width; measure again so it still fills the frame after scaling.
            if(ch>ah){s=(float)ah/ch;child.measure(MeasureSpec.makeMeasureSpec(Math.round(aw/s),MeasureSpec.EXACTLY),unbounded);s=Math.min(s,(float)ah/Math.max(1,child.getMeasuredHeight()));}
            scale=s;
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            if(getChildCount()==0)return;
            View child=getChildAt(0);int ah=Math.max(1,getHeight()-getPaddingTop()-getPaddingBottom());
            int top=getPaddingTop()+Math.round((ah-child.getMeasuredHeight()*scale)/2f);
            child.layout(getPaddingLeft(),top,getPaddingLeft()+child.getMeasuredWidth(),top+child.getMeasuredHeight());
            child.setPivotX(0);child.setPivotY(0);child.setScaleX(scale);child.setScaleY(scale);
        }
    }

    /**
     * Frame around a widget that notices a long press without taking ordinary touches from the widget: taps, buttons
     * and lists inside keep working, and after the long press the widget gets a cancel.
     */
    static final class Hold extends FrameLayout {
        /** Runs when the long press fires. This timer is not the framework's, so onHold gives the long-press feedback (Ui.haptic). */
        Runnable onHold;
        private boolean fired,editing;private float downX,downY;private final int slop;
        private View[] overlays=new View[0],handles=new View[0];private Drawable outline;
        private final Runnable fire=()->{fired=true;if(onHold!=null)onHold.run();};
        Hold(Context context){super(context);slop=ViewConfiguration.get(context).getScaledTouchSlop();}
        /**
         * Controls shown in edit mode with an outline: the resize handles and the others (the menu button). A touch that
         * starts on one is no long press. While shown, each handle is a system gesture exclusion rect (API 29+), so a
         * handle at the screen edge resizes instead of starting Back; edit mode's end clears them.
         */
        void setOverlays(Drawable frame,View[] resize,View... others){
            outline=frame;handles=resize;overlays=new View[resize.length+others.length];
            System.arraycopy(resize,0,overlays,0,resize.length);System.arraycopy(others,0,overlays,resize.length,others.length);
            applyEditing();
        }
        void setEditing(boolean on){if(editing!=on){editing=on;applyEditing();}}
        private void applyEditing(){
            setForeground(editing?outline:null);
            for(View v:overlays)v.setVisibility(editing?VISIBLE:GONE);
            excludeHandles();
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){super.onLayout(changed,l,t,r,b);if(editing)excludeHandles();}
        /** Each shown and laid-out handle's area, in its own coordinates; nothing while edit mode is off. */
        private void excludeHandles(){
            if(android.os.Build.VERSION.SDK_INT<29)return;
            for(View h:handles){
                if(editing&&h.getWidth()>0&&h.getHeight()>0)h.setSystemGestureExclusionRects(java.util.Collections.singletonList(new Rect(0,0,h.getWidth(),h.getHeight())));
                else if(!h.getSystemGestureExclusionRects().isEmpty())h.setSystemGestureExclusionRects(java.util.Collections.<Rect>emptyList());
            }
        }
        private boolean onOverlay(float x,float y){
            for(View v:overlays)if(v.getVisibility()==VISIBLE&&x>=v.getLeft()&&x<v.getRight()&&y>=v.getTop()&&y<v.getBottom())return true;
            return false;
        }
        private void track(MotionEvent e){
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:fired=false;downX=e.getX();downY=e.getY();removeCallbacks(fire);if(!onOverlay(downX,downY))postDelayed(fire,ViewConfiguration.getLongPressTimeout());break;
                case MotionEvent.ACTION_MOVE:if(Math.abs(e.getX()-downX)>slop||Math.abs(e.getY()-downY)>slop)removeCallbacks(fire);break;
                case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:removeCallbacks(fire);break;
                default:
            }
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e){track(e);return fired;}
        /** Reached when no widget view took the touch, or once the long press has fired. */
        @Override public boolean onTouchEvent(MotionEvent e){if(!fired)track(e);return true;}
        @Override protected void onDetachedFromWindow(){super.onDetachedFromWindow();removeCallbacks(fire);fired=false;}
    }

    /** Sizes an icon to its cell when measured: the Home tile keeps its look on every grid size. */
    interface Sizer {void size(int iconPx,int widthPx);}
    static final class IconCell extends FrameLayout {
        private final Sizer sizer;private final boolean label;private final int preferredDp;private final float font,density;private int lastIcon=-1,lastWidth=-1;
        IconCell(Context context,boolean label,int preferredDp,Sizer sizer){
            super(context);this.sizer=sizer;this.label=label;this.preferredDp=preferredDp;
            density=context.getResources().getDisplayMetrics().density;font=context.getResources().getConfiguration().fontScale;
        }
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int w=MeasureSpec.getSize(widthSpec),h=MeasureSpec.getSize(heightSpec);
            int icon=Math.round(HomeGridLayout.iconDp(w/density,h/density,label,font,preferredDp)*density);
            if(icon!=lastIcon||w!=lastWidth){lastIcon=icon;lastWidth=w;sizer.size(icon,w);}
            super.onMeasure(widthSpec,heightSpec);
        }
    }
}
