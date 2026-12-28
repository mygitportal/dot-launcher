package id.dot.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/**
 * Home & Dock's Dock strip: a band of the backdrop around the Dock (a thumbnail of the photo or the sky, or the surface
 * colour) with the Dock over it as Home draws it: its fill at the chosen transparency, the frosted glass with its light
 * edge, the Kosmik edge glow, one dot per app slot Home shows (DockBar.visibleSlots), the drawer button where
 * DockLayout.buttonInsertion puts it when it is on, and label bars when labels are; icon sizes follow DockLayout.iconSize.
 * The strip is the Home screen's width scaled down, so the Dock keeps its proportions. Each setter changes one value and
 * redraws, so the strip follows the slider while it moves without a new page, and tells its owner (onChange) so the
 * strip's TalkBack description follows too. Everything is prepared in the setters and onBoundsChange; draw allocates
 * nothing.
 */
final class DockPreview extends Drawable {
    private final LauncherPalette p;private final float density;private final int screenDp;private final boolean cosmic;
    private boolean glass,labels,button;private int transparency=-1,dim;
    /** App slots on the strip, as on Home (DockLayout.MIN to DockModel.SIZE); the drawer button sits among them. */
    private int slots=DockLayout.DEFAULT;
    /** Runs after a setter changed a value; LookPreviews describes the strip again. */
    Runnable onChange;
    private Bitmap band,blur;
    private final int[] dots;private final int labelColor,buttonFill,dockBase;
    private int dockFill;
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG),image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG),frost=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG),
        scrim=new Paint(Paint.ANTI_ALIAS_FLAG),edge=new Paint(Paint.ANTI_ALIAS_FLAG),glowEdge=new Paint(Paint.ANTI_ALIAS_FLAG),glowHalo=new Paint(Paint.ANTI_ALIAS_FLAG),border=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip=new Path();
    private final RectF frame=new RectF(),dock=new RectF(),box=new RectF();
    private final Rect source=new Rect();
    private final Matrix matrix=new Matrix();
    /** One Home dp in pixels of the strip, then the Dock's corner, icon size, glass edge, glow stroke and rows, in pixels. */
    private float k,radius,icon,stroke,glowStroke,iconY,labelY,cell,corner;

    DockPreview(LauncherPalette colors,float density,int screenWidthDp,boolean cosmic,boolean grey){
        p=colors;this.density=density;screenDp=Math.max(1,screenWidthDp);this.cosmic=cosmic;
        dots=new int[]{p.accent,DockLayout.opaqueBlend(p.accent,p.primary,45),DockLayout.opaqueBlend(p.secondary,p.panel,80),DockLayout.opaqueBlend(p.primary,p.accent,70),DockLayout.opaqueBlend(p.accent,p.secondary,35)};
        if(grey)for(int i=0;i<dots.length;i++)dots[i]=Look.grey(dots[i]);
        labelColor=(p.primary&0xFFFFFF)|0x99000000;buttonFill=p.card;dockBase=DockLayout.opaqueBlend(p.panel,p.surface,80);
        edge.setStyle(Paint.Style.STROKE);edge.setColor(0x40FFFFFF);glowEdge.setStyle(Paint.Style.STROKE);glowHalo.setStyle(Paint.Style.STROKE);
        border.setStyle(Paint.Style.STROKE);border.setColor(p.stroke);border.setStrokeWidth(Math.max(1,density*.75f));
        setTransparency(0);
    }
    /** Transparansi Dock in percent: the fill Wallpapers.glassOrFill gives the Dock. */
    void setTransparency(int percent){
        int t=Math.max(0,Math.min(100,percent));if(t==transparency)return;
        transparency=t;dockFill=(dockBase&0xFFFFFF)|((100-t)*255/100<<24);invalidateSelf();changed();
    }
    void setGlass(boolean on){if(glass!=on){glass=on;invalidateSelf();changed();}}
    /** Label ikon Dock: a taller Dock with a label bar under every icon. */
    void setLabels(boolean on){if(labels!=on){labels=on;layout();invalidateSelf();changed();}}
    /** Tombol drawer di dock: the drawer button among the app dots. */
    void setButton(boolean on){if(button!=on){button=on;layout();invalidateSelf();changed();}}
    /** The app slots Home shows (DockBar.visibleSlots): the dots, their size and the drawer button's place follow. */
    void setSlots(int count){int n=Math.max(DockLayout.MIN,Math.min(DockModel.SIZE,count));if(slots!=n){slots=n;layout();invalidateSelf();changed();}}
    private void changed(){if(onChange!=null)onChange.run();}
    /** What the strip shows, for its description (Look.dockDescription). */
    int slots(){return slots;}
    int transparency(){return transparency;}
    boolean glass(){return glass;}
    boolean labels(){return labels;}
    boolean button(){return button;}
    /**
     * The backdrop band (a thumbnail at about the strip's shape) and its blur for the glass, with Kegelapan for a photo;
     * band null shows the surface colour.
     */
    void setBackdrop(Bitmap band,Bitmap blur,int dim){
        int d=band==null?0:WallpaperPolicy.clampDim(dim);
        if(this.band==band&&this.blur==blur&&this.dim==d)return;
        this.band=band;this.blur=band==null?null:blur;this.dim=d;
        frost.setShader(this.blur==null?null:new BitmapShader(this.blur,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
        scrim.setColor(WallpaperPolicy.alpha(d)<<24);
        mapBackdrop();invalidateSelf();
    }

    @Override protected void onBoundsChange(Rect b){
        frame.set(b);if(b.isEmpty())return;
        corner=Math.min(b.height()/2f,Ui.R_MD*density);
        clip.reset();clip.addRoundRect(frame,corner,corner,Path.Direction.CW);
        layout();mapBackdrop();
    }
    /** The Dock as Home lays it out (DockLayout), scaled to the strip's width and centred in it. */
    private void layout(){
        if(frame.isEmpty())return;
        k=frame.width()/screenDp;
        float width=DockLayout.dockWidth(screenDp)*k,height=DockLayout.dockHeight(labels)*k;
        dock.set(frame.centerX()-width/2,frame.centerY()-height/2,frame.centerX()+width/2,frame.centerY()+height/2);
        int cells=DockLayout.occupiedCells(slots,button);
        radius=28*k;icon=DockLayout.iconSize(DockLayout.dockWidth(screenDp)-12,cells)*k;cell=(dock.width()-12*k)/cells;
        // An icon, or an icon over a 4 dp gap and a line of 11 sp text, centred in the Dock.
        float stack=labels?icon+17*k:icon;iconY=dock.centerY()-stack/2+icon/2;labelY=iconY+icon/2+9*k;
        stroke=Math.max(1,k);glowStroke=Math.max(1,1.2f*k);
        edge.setStrokeWidth(stroke);glowEdge.setStrokeWidth(glowStroke);glowHalo.setStrokeWidth(glowStroke*4);
        int accent=p.accent&0xFFFFFF;
        glowEdge.setShader(new LinearGradient(0,dock.top,0,dock.bottom,0xCC000000|accent,0x18000000|accent,Shader.TileMode.CLAMP));
        glowHalo.setShader(new LinearGradient(0,dock.top,0,dock.top+dock.height()*.5f,0x30000000|accent,accent,Shader.TileMode.CLAMP));
    }
    /** The band centre-cropped to the strip, and its blur mapped onto the same place for the glass. */
    private void mapBackdrop(){
        if(band==null||frame.isEmpty())return;
        int[] crop=WallpaperPolicy.cropRect(band.getWidth(),band.getHeight(),Math.round(frame.width()),Math.round(frame.height()));
        source.set(crop[0],crop[1],crop[0]+crop[2],crop[1]+crop[3]);
        if(blur==null)return;
        matrix.setScale((float)band.getWidth()/blur.getWidth(),(float)band.getHeight()/blur.getHeight());
        matrix.postTranslate(-crop[0],-crop[1]);matrix.postScale(frame.width()/crop[2],frame.height()/crop[3]);matrix.postTranslate(frame.left,frame.top);
        frost.getShader().setLocalMatrix(matrix);
    }

    @Override public void draw(Canvas c){
        if(frame.isEmpty()||k<=0)return;
        c.save();c.clipPath(clip);
        if(band!=null){c.drawBitmap(band,source,frame,image);if(dim>0)c.drawRect(frame,scrim);}
        else{fill.setColor(p.surface);c.drawRect(frame,fill);}
        // Glass: the blurred backdrop and its dim under the tint, then the light edge (GlassDrawable); else the fill alone.
        if(glass&&blur!=null){c.drawRoundRect(dock,radius,radius,frost);if(dim>0)c.drawRoundRect(dock,radius,radius,scrim);}
        fill.setColor(dockFill);c.drawRoundRect(dock,radius,radius,fill);
        if(glass){box.set(dock);box.inset(stroke/2,stroke/2);c.drawRoundRect(box,radius,radius,edge);}
        // Kosmik: the edge glow, brightest along the top (EdgeGlowDrawable).
        if(cosmic){
            box.set(dock);box.inset(glowStroke*2,glowStroke*2);c.drawRoundRect(box,radius,radius,glowHalo);
            box.set(dock);box.inset(glowStroke/2,glowStroke/2);c.drawRoundRect(box,radius,radius,glowEdge);
        }
        int cells=DockLayout.occupiedCells(slots,button),insert=button?DockLayout.buttonInsertion(slots):-1;
        for(int i=0,app=0;i<cells;i++){
            float x=dock.left+6*k+cell*(i+.5f);
            if(i==insert)drawerButton(c,x);
            else{fill.setColor(dots[app++%dots.length]);c.drawCircle(x,iconY,icon*.46f,fill);}
            if(labels){fill.setColor(labelColor);box.set(x-icon*.32f,labelY,x+icon*.32f,labelY+3*k);c.drawRoundRect(box,1.5f*k,1.5f*k,fill);}
        }
        c.restore();
        box.set(frame);box.inset(border.getStrokeWidth()/2,border.getStrokeWidth()/2);c.drawRoundRect(box,corner,corner,border);
    }
    /** The drawer button: a card-coloured tile with the 3 x 3 accent grid of DrawerGlyph. */
    private void drawerButton(Canvas c,float x){
        float half=icon/2;box.set(x-half,iconY-half,x+half,iconY+half);
        fill.setColor(buttonFill);c.drawRoundRect(box,Ui.R_MD*k,Ui.R_MD*k,fill);
        float step=icon*.18f;fill.setColor(p.accent);
        for(int row=-1;row<=1;row++)for(int col=-1;col<=1;col++)c.drawCircle(x+col*step,iconY+row*step,step*.3f,fill);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
