package id.dot.launcher;

import android.content.ClipData;
import android.os.SystemClock;
import android.view.*;
import id.dot.launcher.DockBar.DockDrag;

/**
 * Drag and drop on the grid Home. Starts drags of held Home items, shows where a drop would land, flips the page after
 * hovering at a side edge and applies drops from Home, the Drawer and the Dock. Whatever happens over a Dock slot goes
 * to DockBar.dockDrag, so the Dock behaves as before; an app dropped there leaves Home.
 */
final class HomeGridDrag extends Ui {
    HomeGridDrag(MainActivity activity){super(activity);}
    private final HomeGridScreen.Target target=new HomeGridScreen.Target();
    private final HomeGridLayout.EdgeDwell dwell=new HomeGridLayout.EdgeDwell();
    private final int[] host=new int[2];
    private final Runnable flip=this::flipNow;
    private DockDrag flipping;

    /** Starts dragging the held Home item once the finger has moved past the slop; called by Gestures. */
    boolean start(){
        HomeGrid.Item item=activity.heldHomeItem;View source=activity.heldDrawerSource;
        if(item==null||source==null||!source.isAttachedToWindow()||activity.settingsOpen||activity.drawer)return false;
        DockDrag drag=new DockDrag(item.kind==HomeGrid.APP||item.kind==HomeGrid.FOLDER?item.key:"",false);drag.homeItem=item;
        activity.activeDockDrag=drag;activity.dragAttempted=true;
        View shadow=activity.dockBar.liftView(source);
        // Icons ride above the finger like Dock and Drawer drags; blocks are held at their centre.
        View.DragShadowBuilder builder=item.resizable()?new View.DragShadowBuilder(shadow):new DockBar.LiftShadow(shadow);
        try{
            if(!activity.screenHost.startDragAndDrop(ClipData.newPlainText("Dot Home",""),builder,drag,0)){activity.activeDockDrag=null;return false;}
        }catch(RuntimeException e){activity.activeDockDrag=null;return false;}
        activity.dockBar.clearHeld();activity.gestures.resetGesture();
        // An app can also go to the Dock: its empty slots show as targets, as during a drag from the Drawer.
        if(item.kind==HomeGrid.APP&&activity.find(item.key)!=null){activity.dockEdit=true;activity.lastDockRender="";activity.dockBar.renderDock();}
        activity.gridHome.dragStarted(item);
        return true;
    }
    private boolean homeShowing(){return activity.visible&&!activity.drawer&&!activity.settingsOpen;}
    /** screenHost's drag listener while the grid is active. */
    boolean onDrag(View view,DragEvent event){
        Object token=event.getLocalState();
        if(event.getAction()==DragEvent.ACTION_DRAG_ENDED&&token==null&&activity.activeDockDrag!=null)token=activity.activeDockDrag;
        if(!(token instanceof DockDrag)||token!=activity.activeDockDrag)return activity.dockBar.dockDrag(view,event);
        DockDrag drag=(DockDrag)token;
        activity.screenHost.getLocationOnScreen(host);
        float rawX=event.getX()+host[0],rawY=event.getY()+host[1];
        boolean dockable=activity.find(drag.key)!=null||activity.homeDock.folder(drag.key)!=null;
        switch(event.getAction()){
            case DragEvent.ACTION_DRAG_STARTED:
                if(drag.homeItem==null)activity.gridHome.dragStarted(null);
                return activity.dockBar.dockDrag(view,event);
            case DragEvent.ACTION_DRAG_LOCATION:
                if(!homeShowing()||activity.dockBar.dockSlotAtRaw(rawX,rawY)>=0){hover(0);activity.gridHome.highlight(null);}
                else{
                    hover(activity.gridHome.inGrid(rawX,rawY)?activity.gridHome.edge(rawX):0);
                    // A tick for each new footprint or folder target; the Dock ticks for its own slots.
                    if(activity.gridHome.highlight(activity.gridHome.target(drag,rawX,rawY,target)?target:null))haptic(view,Haptics.HOVER);
                }
                return !dockable||activity.dockBar.dockDrag(view,event);
            case DragEvent.ACTION_DRAG_EXITED:
                hover(0);activity.gridHome.highlight(null);
                return activity.dockBar.dockDrag(view,event);
            case DragEvent.ACTION_DROP:{
                hover(0);activity.gridHome.highlight(null);
                if(activity.dockBar.dockSlotAtRaw(rawX,rawY)>=0){
                    // Widgets, the clock, recents and Home folders cannot go into the Dock. DockBar gives the feedback otherwise.
                    if(!dockable){haptic(view,Haptics.DROP_REJECT);return false;}
                    boolean ok=activity.dockBar.dockDrag(view,event);
                    if(ok&&drag.dropped&&drag.homeItem!=null)activity.gridHome.droppedOnDock(drag.homeItem);
                    return ok;
                }
                if(!homeShowing())return false;
                // Released while an edge flip still slides: the drop goes to the page the flip brings.
                activity.gridHome.settleNow();
                // Off the grid there is no target: the drag just ends.
                if(!activity.gridHome.target(drag,rawX,rawY,target))return false;
                boolean same=target.kind==HomeGridScreen.SAME,ok=activity.gridHome.drop(drag,target);
                if(ok)drag.dropped=true;
                // Put back where it was: nothing changed, nothing to feel.
                if(!same)haptic(view,ok?Haptics.DROP_OK:Haptics.DROP_REJECT);
                return ok;
            }
            case DragEvent.ACTION_DRAG_ENDED:{
                hover(0);flipping=null;
                // The Dock ends the session first (and reopens the Drawer for an undropped Drawer drag).
                boolean result=activity.dockBar.dockDrag(view,event);
                activity.gridHome.dragEnded();
                return result;
            }
            default:return activity.dockBar.dockDrag(view,event);
        }
    }
    /** Hovering at a side edge for EDGE_DWELL_MS flips the page; leaving the edge cancels. */
    private void hover(int side){
        if(!dwell.hover(side,SystemClock.uptimeMillis()))return;
        activity.mainHandler.removeCallbacks(flip);
        if(side!=0){flipping=activity.activeDockDrag;activity.mainHandler.postDelayed(flip,HomeGridLayout.EDGE_DWELL_MS);}
    }
    private void flipNow(){
        if(activity.activeDockDrag==null||activity.activeDockDrag!=flipping||!homeShowing()){dwell.clear();return;}
        long now=SystemClock.uptimeMillis();int side=dwell.due(now);
        if(side==0)return;
        if(activity.gridHome.flip(side))haptic(activity.screenHost,Haptics.PAGE);
        dwell.restart(now);
        activity.mainHandler.postDelayed(flip,HomeGridLayout.EDGE_DWELL_MS);
    }
}
