package id.dot.launcher;

import android.view.*;

/** Touch handling for Home and the Drawer: open and close swipes, tab swipes, dock swipe-up actions and drag starts. */
final class Gestures extends Ui {
    Gestures(MainActivity activity){super(activity);}
    /** How long the refresh-rate boost outlasts a touch; BackNavigation uses it after a back gesture. */
    static final long RELAX_DELAY_MS=1500;
    private int gestureDirection;private VelocityTracker gestureVelocity;
    private final int[] touchLocation=new int[2];
    private float downX, downY;
    private long downTime;
    /** A finger is down; yielded: Back took over this touch, so the rest of it passes through untouched. */
    private boolean touching,yielded;
    private boolean eligibleGesture(MotionEvent e){
        if(activity.startupFailed||activity.settingsOpen||!activity.visible||activity.screen==null)return false;
        if(activity.drawer){
            // Header always accepts a downward swipe. Grid accepts it only at rest at its top;
            // preserve native fling and scrolling.
            if(activity.grid==null||activity.drawerPage==null||!activity.drawerPage.isAttachedToWindow())return false;
            activity.drawerPage.getLocationOnScreen(touchLocation);
            if(e.getRawY()<touchLocation[1])return true;
            return !activity.drawerScrolling&&!activity.grid.canScrollVertically(-1)
                    &&e.getRawY()<touchLocation[1]+activity.drawerPage.getHeight()
                    &&e.getRawX()<touchLocation[0]+activity.drawerPage.getWidth()-dp(5);
        }
        if(!DrawerAccess.swipe(activity.drawerAccess)||!activity.gridHome.swipeUpAllowed(e.getRawX(),e.getRawY()))return false;
        if(activity.homeScroll!=null&&(activity.homeScroll.canScrollVertically(1)||activity.homeScroll.canScrollVertically(-1)||activity.widgetId>=0)){
            activity.homeScroll.getLocationOnScreen(touchLocation);
            if(e.getRawY()>=touchLocation[1]&&e.getRawY()<touchLocation[1]+activity.homeScroll.getHeight())return false;
        }
        return true;
    }
    private boolean eligibleTabGesture(MotionEvent e){
        if(activity.startupFailed||activity.settingsOpen||!activity.visible||!activity.drawer||DrawerTabs.visible(activity.drawerTabMask).length<=1||activity.drawerPage==null||!activity.drawerPage.isAttachedToWindow())return false;
        activity.drawerPage.getLocationOnScreen(touchLocation);
        // Header + grid only; never take over the search field or the passive rail.
        return e.getRawY()<touchLocation[1] || (e.getRawY()<touchLocation[1]+activity.drawerPage.getHeight()
                &&e.getRawX()<touchLocation[0]+activity.drawerPage.getWidth()-dp(5));
    }
    void resetGesture(){
        if(activity.pageDragging){activity.pageDragging=false;activity.gridHome.cancelPageDrag();}
        activity.pageCandidate=false;
        activity.gestureCandidate=false;activity.gestureDragging=false;activity.consumeGesture=false;activity.verticalCandidate=false;activity.tabCandidate=false;activity.tabDragging=false;
        if(gestureVelocity!=null){gestureVelocity.recycle();gestureVelocity=null;}
    }
    private void cancelChildTouch(MotionEvent e){
        MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
        activity.dotSuperDispatchTouchEvent(cancel);cancel.recycle();
    }
    /**
     * Back takes over while a finger is down: a back gesture started (Android 15+ keeps sending its moves to the window,
     * where DecorView reads the progress), or a back key changes the screen. The touch ends here as a cancel would end it
     * (swipes settle, a held icon drops, a resize handle saves) and the rest of it passes through untouched.
     */
    void yieldToBack(){
        if(!touching||yielded)return;
        MotionEvent cancel=MotionEvent.obtain(downTime,android.os.SystemClock.uptimeMillis(),MotionEvent.ACTION_CANCEL,downX,downY,0);
        cancel.setSource(InputDevice.SOURCE_TOUCHSCREEN);dispatchTouchEvent(cancel);cancel.recycle();
        touching=true;yielded=true;
    }
    /** MainActivity.dispatchTouchEvent hands every event to this method. */
    boolean dispatchTouchEvent(MotionEvent e){
        final int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){activity.mainHandler.removeCallbacks(activity.relaxRefreshRate);float rate=activity.smoothRate();if(rate>0)activity.applyRefreshRate(rate);}
        else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){activity.mainHandler.removeCallbacks(activity.relaxRefreshRate);activity.mainHandler.postDelayed(activity.relaxRefreshRate,RELAX_DELAY_MS);}
        if(action==MotionEvent.ACTION_DOWN){touching=true;yielded=false;}
        else if(yielded){if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){touching=false;yielded=false;}return activity.dotSuperDispatchTouchEvent(e);}
        else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)touching=false;
        if(action==MotionEvent.ACTION_DOWN){
            activity.diagnostics.stopIdleTest(true);
            if(activity.activeDockDrag!=null){activity.dockBar.highlightDock(-1);activity.activeDockDrag=null;}
            activity.dockBar.clearHeld();activity.drawerTouchDown=activity.drawer&&!activity.settingsOpen&&activity.grid!=null;int dockAt=activity.dockBar.dockSlotAtRaw(e.getRawX(),e.getRawY());activity.homeDockTouchDown=dockAt>=0;activity.homeGridTouchDown=!activity.drawer&&activity.gridHome.inGrid(e.getRawX(),e.getRawY());
            activity.dockSwipeTarget=null;if(activity.homeDockTouchDown&&activity.dockSecondary){String target=activity.dockSwipeActions.get(activity.homeDock.get(dockAt));if(target!=null&&!activity.hidden.contains(target))activity.dockSwipeTarget=activity.find(target);}
            resetGesture();activity.resetMotion(activity.screen);activity.resetMotion(activity.drawerPage);
            gestureDirection=activity.drawer?1:-1;
            activity.verticalCandidate=eligibleGesture(e)||activity.dockSwipeTarget!=null;activity.tabCandidate=eligibleTabGesture(e);
            activity.pageCandidate=!activity.drawer&&!activity.homeDockTouchDown&&activity.gridHome.pageSwipe(e.getRawX(),e.getRawY());
            activity.gestureCandidate=activity.verticalCandidate||activity.tabCandidate||activity.pageCandidate;
            downX=e.getX();downY=e.getY();downTime=e.getEventTime();
            if(activity.gestureCandidate){gestureVelocity=VelocityTracker.obtain();gestureVelocity.addMovement(e);}
            return activity.dotSuperDispatchTouchEvent(e);
        }
        if(activity.activeDockDrag!=null)return true;
        if((activity.heldDrawerApp!=null||activity.heldDockEntry!=null||activity.heldHomeItem!=null)&&action==MotionEvent.ACTION_MOVE){
            float dx=e.getX()-downX,dy=e.getY()-downY,slop=dp(14);
            if(!activity.dragAttempted&&dx*dx+dy*dy>slop*slop&&(activity.heldHomeItem!=null?activity.homeDrag.start():activity.dockBar.startDockDrag()))return true;
            return activity.dotSuperDispatchTouchEvent(e);
        }
        if((activity.heldDrawerApp!=null||activity.heldDockEntry!=null||activity.heldHomeItem!=null)&&action==MotionEvent.ACTION_UP){
            App app=activity.heldDrawerApp;String entry=activity.heldDockEntry;HomeGrid.Item item=activity.heldHomeItem;View source=activity.heldDrawerSource;activity.dockBar.clearHeld();resetGesture();cancelChildTouch(e);
            if(!activity.settingsOpen){if(item!=null)activity.gridHome.itemMenu(item,source);else if(entry!=null&&activity.homeDock.folder(entry)!=null)activity.folderSheets.folderMenu(activity.homeDock.folder(entry));else if(app!=null&&activity.find(app.key())!=null)activity.appActions.appMenu(app);}return true;
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN){
            activity.dockBar.clearHeld();boolean swallowed=activity.gestureDragging||activity.consumeGesture;
            if(activity.gestureDragging){if(activity.tabDragging)activity.drawerScreen.settleTab();else if(!activity.pageDragging)activity.settleMotion();}
            resetGesture();activity.consumeGesture=swallowed;
            return swallowed||activity.dotSuperDispatchTouchEvent(e);
        }
        if(activity.consumeGesture){
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){activity.dockBar.clearHeld();resetGesture();}
            return true;
        }
        if(action==MotionEvent.ACTION_CANCEL){
            activity.dockBar.clearHeld();boolean swallowed=activity.gestureDragging;if(swallowed){if(activity.tabDragging)activity.drawerScreen.settleTab();else if(!activity.pageDragging)activity.settleMotion();}
            resetGesture();return swallowed||activity.dotSuperDispatchTouchEvent(e);
        }
        if(activity.gestureCandidate&&(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)){
            if(gestureVelocity!=null)gestureVelocity.addMovement(e);
            float density=activity.getResources().getDisplayMetrics().density;
            float dx=(e.getX()-downX)/density,dy=(e.getY()-downY)/density;
            float slop=Math.max(10f,ViewConfiguration.get(activity).getScaledTouchSlop()/density);
            if(!activity.gestureDragging){
                if(e.getEventTime()-downTime>ViewConfiguration.getLongPressTimeout()){
                    resetGesture();return activity.dotSuperDispatchTouchEvent(e);
                }
                if(activity.tabCandidate&&MotionPolicy.vertical(dy,Math.abs(dx),1,slop)){
                    activity.tabDragging=true;activity.tabDirection=dx<0?-1:1;activity.gestureDragging=true;cancelChildTouch(e);
                }else if(activity.pageCandidate&&MotionPolicy.vertical(dy,Math.abs(dx),1,slop)){
                    // Home pages lock horizontally the same way the drawer tabs do.
                    activity.pageDragging=true;activity.gestureDragging=true;cancelChildTouch(e);activity.gridHome.beginPageDrag();
                }else if(activity.verticalCandidate&&MotionPolicy.vertical(dx,dy,gestureDirection,slop)){
                    activity.gestureDragging=true;cancelChildTouch(e);
                }else if((Math.abs(dy)>slop&&Math.abs(dy)>=Math.abs(dx))
                        ||(!activity.tabCandidate&&!activity.pageCandidate&&MotionPolicy.reject(dx,dy,gestureDirection,slop))){
                    // Lock to native vertical scrolling when the gesture is not a valid screen swipe.
                    resetGesture();return activity.dotSuperDispatchTouchEvent(e);
                }
            }
            if(activity.gestureDragging){
                if(action==MotionEvent.ACTION_MOVE){
                    if(activity.motionEnabled()){
                        if(activity.pageDragging)activity.gridHome.dragPages(e.getX()-downX);
                        else if(activity.tabDragging&&activity.drawerPage!=null){
                            float offset=MotionPolicy.dragOffset(dx,activity.tabDirection)*density;
                            if(DrawerTabs.next(activity.drawerFilter,activity.tabDirection,activity.drawerTabMask)==activity.drawerFilter)offset*=.45f;
                            activity.drawerPage.setTranslationX(offset);
                        }else if(activity.screen!=null){activity.screen.setTranslationY(MotionPolicy.dragOffset(dy,gestureDirection)*density);activity.wallpapers.syncParallax();}
                    }
                }else if(activity.pageDragging){
                    float speedX=0;
                    if(gestureVelocity!=null){gestureVelocity.computeCurrentVelocity(1000);speedX=gestureVelocity.getXVelocity();}
                    activity.pageDragging=false;activity.dockBar.clearHeld();resetGesture();
                    activity.gridHome.endPageDrag(e.getX()-downX,speedX);
                }else{
                    float speed=0;
                    if(gestureVelocity!=null){gestureVelocity.computeCurrentVelocity(1000);speed=(activity.tabDragging?gestureVelocity.getXVelocity():gestureVelocity.getYVelocity())/density;}
                    boolean tab=activity.tabDragging;int direction=tab?activity.tabDirection:gestureDirection;
                    boolean commit=tab?MotionPolicy.commit(dy,dx,direction,speed):MotionPolicy.commit(dx,dy,direction,speed);
                    activity.dockBar.clearHeld();resetGesture();
                    if(tab){if(commit)activity.drawerScreen.swipeTab(direction);else activity.drawerScreen.settleTab();}
                    else if(commit){
                        if(direction<0){if(activity.dockSwipeTarget!=null){App target=activity.dockSwipeTarget;activity.dockSwipeTarget=null;activity.resetMotion(activity.screen);activity.launch(target);}else{activity.gestureOpens++;activity.releaseSpeed=speed;activity.drawerScreen.showDrawer(false);activity.releaseSpeed=0;}}
                        else{activity.gestureCloses++;activity.releaseSpeed=speed;activity.homeScreen.showHome();activity.releaseSpeed=0;}
                    }else activity.settleMotion();
                }
                return true;
            }
        }
        if(action==MotionEvent.ACTION_UP){activity.dockBar.clearHeld();resetGesture();}
        return activity.dotSuperDispatchTouchEvent(e);
    }
}
