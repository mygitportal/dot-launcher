package id.dot.launcher;

import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;
import id.dot.launcher.AppIcons.Tile;

/** The Dock: slots, folders, edit mode, swipe-up actions and drag and drop from Home and the Drawer. */
final class DockBar extends Ui {
    DockBar(MainActivity activity){super(activity);}
    private static final int DOCK_MOVE_LEFT=R.id.action_dock_move_left,DOCK_MOVE_RIGHT=R.id.action_dock_move_right;
    static final class DockDrag {final String key;final boolean fromDrawer;boolean dropped;int oldSlot=-1,targetSlot=-1;DockDrag(String key,boolean fromDrawer){this.key=key;this.fromDrawer=fromDrawer;}
        /** The grid Home item being dragged, or null for drags from the Drawer and the Dock. */
        HomeGrid.Item homeItem;}
    void computeDockLayout(){
        android.content.res.Configuration c=activity.getResources().getConfiguration();
        activity.dockVertical=c.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE&&c.smallestScreenWidthDp<600;
        activity.homeDock.limit(visibleSlots());
        int extent=activity.dockVertical?Math.max(192,c.screenHeightDp-32):DockLayout.dockWidth(c.screenWidthDp)-12;
        activity.dockIconSize=DockLayout.iconSize(extent,DockLayout.occupiedCells(activity.homeDock.limit(),DrawerAccess.button(activity.drawerAccess)));
    }
    /** The app slots Home's Dock shows with the settings now (DockLayout.visibleSlots); changes nothing. The Dock strip draws them. */
    int visibleSlots(){
        android.content.res.Configuration c=activity.getResources().getConfiguration();
        return DockLayout.visibleSlots(activity.requestedDockSlots,c.screenWidthDp,c.screenHeightDp,c.smallestScreenWidthDp,activity.dockVertical,activity.dockLabels,DrawerAccess.button(activity.drawerAccess));
    }
    void initializeDockFromFavorites(){
        if(activity.dockInitialized)return;ArrayList<String> eligible=new ArrayList<>();for(String key:activity.favorites)if(!activity.hidden.contains(key))eligible.add(key);
        int limit=activity.homeDock.limit();activity.homeDock.limit(4);activity.homeDock.seed(eligible);activity.homeDock.limit(limit);activity.dockInitialized=true;saveDock();
    }
    void saveDock(){
        JSONArray j=new JSONArray();for(String key:activity.homeDock.snapshot())j.put(key);JSONObject folders=new JSONObject(),swipes=new JSONObject();
        try{for(DockModel.Folder f:activity.homeDock.allFolders()){JSONObject v=new JSONObject();v.put("name",f.name);v.put("apps",new JSONArray(f.apps));folders.put(f.id,v);}for(Map.Entry<String,String> e:activity.dockSwipeActions.entrySet())swipes.put(e.getKey(),e.getValue());}catch(JSONException ignored){}
        activity.prefs.edit().putString("dock_slots",j.toString()).putString("dock_folders",folders.toString()).putString("dock_swipe_actions",swipes.toString()).apply();activity.lastDockRender="";
    }
    private String dockLabel(int slot){
        String key=activity.homeDock.get(slot);if(key.isEmpty())return Lang.t("Kosong");DockModel.Folder folder=activity.homeDock.folder(key);if(folder!=null)return folder.name;App app=activity.find(key);return app!=null?app.label:activity.appsLoaded?Lang.t("Tidak tersedia"):Lang.t("Aplikasi");
    }
    void setDockEdit(boolean enabled){
        activity.dockEdit=enabled;activity.lastDockRender="";renderDock();
        if(enabled)toast(Lang.t("Mode edit Dock · pilih slot kosong, tekan Back untuk selesai."));
    }
    void openDockEdit(){activity.homeScreen.showHomeContent();setDockEdit(true);}
    void renderDock(){
        if(activity.drawer||activity.settingsOpen||activity.dock==null)return;
        ArrayList<App> appsInDock=new ArrayList<>();for(String key:activity.homeDock.snapshot()){App a=activity.find(key);if(a!=null&&!activity.hidden.contains(key))appsInDock.add(a);DockModel.Folder f=activity.homeDock.folder(key);if(f!=null)for(String member:f.apps){App m=activity.find(member);if(m!=null)appsInDock.add(m);}}
        String signature=activity.homeDock.signature()+activity.homeScreen.appSignature(appsInDock)+activity.dockEdit+activity.dockLabels+activity.homeDock.limit()+activity.updatingPackages;
        if(signature.equals(activity.lastDockRender))return;activity.lastDockRender=signature;
        activity.appIcons.releaseTileRequests(activity.dock);activity.dock.removeAllViews();activity.dockSlotViews.clear();activity.highlightedDockSlot=-1;
        for(int i=0;i<activity.homeDock.limit();i++){
            if(DrawerAccess.button(activity.drawerAccess)&&i==DockLayout.buttonInsertion(activity.homeDock.limit()))addDrawerSlot();
            App a=activity.find(activity.homeDock.get(i));if(a!=null&&activity.hidden.contains(a.key()))a=null;addDockSlot(i,a);
        }

    }
    private void addDockSlot(int index,App a){
        String entry=activity.homeDock.get(index);DockModel.Folder folder=activity.homeDock.folder(entry);
        LinearLayout slot=vertical();slot.setGravity(Gravity.CENTER);slot.setPadding(dp(1),dp(2),dp(1),dp(2));
        final boolean labels=activity.dockLabels&&!activity.dockVertical;
        if(entry.isEmpty()){
            if(activity.dockEdit){FrameLayout plus=new FrameLayout(activity);GradientDrawable dash=rounded(card(),R_MD);dash.setStroke(dp(1),secondary(),dp(4),dp(3));plus.setBackground(dash);plus.addView(emptySlotMark(),new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER));slot.addView(plus,lp(activity.dockIconSize,activity.dockIconSize));press(slot,()->chooseAppForDockSlot(index));slot.setContentDescription(Lang.f("Slot Dock kosong %d dari %d",index+1,activity.homeDock.limit()));}
            else{slot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        }else{
            View icon;
            if(folder!=null){
                LinearLayout folderIcon=vertical();folderIcon.setGravity(Gravity.CENTER);folderIcon.setBackground(cosmicDecor()?planet(false,false):rounded(folderPlate(),18));
                for(int row=0;row<2;row++){LinearLayout pair=horizontal();pair.setGravity(Gravity.CENTER);
                    for(int col=0;col<2;col++){int n=row*2+col;ImageView mini=new ImageView(activity);mini.setScaleType(ImageView.ScaleType.FIT_CENTER);mini.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                        int size=cosmicDecor()?KosmosShapes.miniIcon(activity.dockIconSize):Math.max(12,(activity.dockIconSize-10)/2);pair.addView(mini,lp(size,size));if(n<folder.apps.size()){App m=activity.find(folder.apps.get(n));if(m!=null&&!activity.hidden.contains(m.key()))activity.appIcons.bindIcon(mini,m);}}
                    folderIcon.addView(pair,lp(WRAP,WRAP));}
                icon=folderIcon;
            }else if(a!=null){
                ImageView image=new ImageView(activity);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                boolean updating=activity.updatingPackages.contains(a.component.getPackageName());
                if(updating||activity.themeMode==LauncherPalette.MONO&&activity.monoIcons)image.setColorFilter(GRAYSCALE);
                if(updating)image.setAlpha(.55f);activity.appIcons.bindIcon(image,a);
                if(updating){FrameLayout box=new FrameLayout(activity);box.addView(image,new FrameLayout.LayoutParams(MATCH,MATCH));ProgressBar busy=new ProgressBar(activity,null,android.R.attr.progressBarStyleSmall);busy.setIndeterminate(true);busy.setIndeterminateTintList(ColorStateList.valueOf(accent()));busy.setBackground(rounded(card(),9));busy.setPadding(dp(2),dp(2),dp(2),dp(2));FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(18),dp(18),Gravity.BOTTOM|Gravity.RIGHT);box.addView(busy,bp);icon=box;}else icon=image;
            }else if(!activity.appsLoaded){
                // A cold start (HyperOS Clear all kills Dot): the app list is still loading, so the icon's blank tile, not "?".
                View waiting=new View(activity);waiting.setBackground(rounded(panel(),13));icon=waiting;
            }else{TextView unavailable=text("?",22,MUTE,true);unavailable.setGravity(Gravity.CENTER);unavailable.setBackground(rounded(card(),R_MD));icon=unavailable;}
            slot.addView(icon,lp(activity.dockIconSize,activity.dockIconSize));String name=dockLabel(index);
            if(labels){TextView title=text(a==null&&folder==null&&!activity.appsLoaded?"":name,11,WHITE,false);title.setGravity(Gravity.CENTER);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);title.setPadding(0,dp(4),0,0);slot.addView(title,lp(MATCH,WRAP));}
            slot.setContentDescription(Lang.f("%s, posisi %d dari %d",name,index+1,activity.homeDock.limit())+(a!=null&&activity.updatingPackages.contains(a.component.getPackageName())?Lang.t(", sedang diperbarui"):""));
            press(slot,()->{if(folder!=null)activity.folderSheets.openFolder(folder,icon);else if(a!=null)activity.launch(a,icon);else toast(Lang.t("Aplikasi belum tersedia"));});
            slot.setOnTouchListener((v,e)->{
                if(activity.motionEnabled()){
                    int action=e.getActionMasked();float scale=action==MotionEvent.ACTION_DOWN?.92f:action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL?1f:-1;
                    if(scale>0)v.animate().scaleX(scale).scaleY(scale).setDuration(ms(100)).setInterpolator(activity.motionEase).start();
                }return false;
            });
            longPress(slot,v->{if(activity.homeDockTouchDown){activity.heldDockEntry=entry;activity.heldDrawerApp=a;activity.heldDrawerSource=icon;activity.dragAttempted=false;scaleTo(icon,1.22f);}else if(folder!=null)activity.folderSheets.folderMenu(folder);else if(a!=null)activity.appActions.appMenu(a);else manageDock();return true;});
            slot.setAccessibilityDelegate(new View.AccessibilityDelegate(){
                @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                    super.onInitializeAccessibilityNodeInfo(host,info);if(index>0)info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(DOCK_MOVE_LEFT,Lang.f("Pindah ke posisi %d",index)));if(index+1<activity.homeDock.limit())info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(DOCK_MOVE_RIGHT,Lang.f("Pindah ke posisi %d",index+2)));
                }
                @Override public boolean performAccessibilityAction(View host,int action,Bundle args){
                    if(action==DOCK_MOVE_LEFT||action==DOCK_MOVE_RIGHT){moveDockEntry(entry,index+(action==DOCK_MOVE_LEFT?-1:1));return true;}return super.performAccessibilityAction(host,action,args);
                }
            });
        }
        activity.dockSlotViews.add(slot);activity.dock.addView(slot,activity.dockVertical?new LinearLayout.LayoutParams(MATCH,0,1):new LinearLayout.LayoutParams(0,MATCH,1));
    }
    void moveDockEntry(String entry,int target){
        int old=activity.homeDock.indexOf(entry);if(!activity.homeDock.valid(target)||old<0||old==target)return;
        if(activity.homeDock.place(entry,target,false)){dockChanged();animateDockMove(old,target);}
    }
    private void animateDockMove(int old,int target){
        if(!activity.motionEnabled()||activity.dock==null||old<0||target<0||old>=activity.dockSlotViews.size()||target>=activity.dockSlotViews.size())return;
        View from=activity.dockSlotViews.get(old),to=activity.dockSlotViews.get(target);
        to.post(()->{if(!activity.motionEnabled()||!to.isAttachedToWindow()||!from.isAttachedToWindow())return;
            float delta=activity.dockVertical?from.getTop()-to.getTop():from.getLeft()-to.getLeft();
            if(activity.dockVertical){to.setTranslationY(delta);spring(to,.75f,420,0).translationY(0).start();}
            else{to.setTranslationX(delta);spring(to,.75f,420,0).translationX(0).start();}
        });
    }
    private void chooseAppForDockSlot(int slot){
        activity.folderSheets.pickApp(Lang.f("Aplikasi untuk Dock slot %d",slot+1),null,app->putDockApp(app,slot));
    }
    void manageDock(){
        String[] slots=new String[activity.homeDock.limit()];for(int i=0;i<slots.length;i++)slots[i]="Slot "+(i+1)+" · "+dockLabel(i);
        dialog().setTitle(Lang.t("Kelola Dock")).setItems(slots,(d,slot)->{
            if(activity.homeDock.get(slot).isEmpty()){chooseAppForDockSlot(slot);return;}DockModel.Folder f=activity.homeDock.folder(activity.homeDock.get(slot));if(f!=null){activity.folderSheets.folderMenu(f);return;}
            dialog().setTitle(dockLabel(slot)).setItems(new String[]{Lang.t("Ganti aplikasi"),Lang.t("Hapus dari Dock")},(dialog,action)->{
                if(action==0)chooseAppForDockSlot(slot);else{activity.homeDock.remove(activity.homeDock.get(slot));dockChanged();toast(Lang.t("Dihapus dari Dock"));}
            }).setNegativeButton(Lang.t("Batal"),null).show();
        }).setNegativeButton(Lang.t("Tutup"),null).show();
    }
    void addToDock(App app){
        if(activity.homeDock.containsApp(app.key())){toast(Lang.t("Sudah ada di Dock"));return;}
        int free=activity.homeDock.firstEmpty();if(free>=0){putDockApp(app,free);return;}
        toast(Lang.t("Dock penuh. Kosongkan slot atau seret ikon ke ikon untuk folder."));
    }
    private void putDockApp(App app,int slot){
        if(app==null||!activity.homeDock.valid(slot)||activity.hidden.contains(app.key())||activity.find(app.key())==null){toast(Lang.t("Aplikasi tidak tersedia"));return;}
        int existing=activity.homeDock.indexOf(app.key());
        if(existing==slot){toast(Lang.t("Sudah di slot ini"));return;}
        if(existing<0&&!activity.homeDock.get(slot).isEmpty()){
            String previous=activity.homeDock.get(slot);dialog().setTitle(Lang.f("Ganti %s?",dockLabel(slot)))
                    .setMessage(Lang.f("Tempatkan %s di Dock slot %d. Favorit dan aplikasi lain tidak dihapus.",app.label,slot+1))
                    .setNegativeButton(Lang.t("Batal"),null).setPositiveButton(Lang.t("Ganti"),(d,w)->{if(previous.equals(activity.homeDock.get(slot))&&activity.find(app.key())!=null&&!activity.hidden.contains(app.key())){if(activity.homeDock.place(app.key(),slot,true)){dockChanged();toast(Lang.t("Dock diperbarui"));}}}).show();
        }else if(activity.homeDock.place(app.key(),slot,false)){dockChanged();toast(Lang.t("Dock diperbarui"));}
    }
    void dockChanged(){activity.dockInitialized=true;saveDock();activity.refreshVisible();}
    /** Reused on every drag location event (main thread only). */
    private final int[] hostPos=new int[2],slotPos=new int[2];
    private int dockSlotAt(float x,float y){
        if(activity.screenHost==null)return -1;activity.screenHost.getLocationOnScreen(hostPos);return dockSlotAtRaw(x+hostPos[0],y+hostPos[1]);
    }
    int dockSlotAtRaw(float rawX,float rawY){
        if(activity.dock==null||activity.drawer||activity.settingsOpen||activity.screenHost==null)return -1;
        for(int i=0;i<activity.dockSlotViews.size();i++){View slot=activity.dockSlotViews.get(i);if(!slot.isAttachedToWindow())continue;slot.getLocationOnScreen(slotPos);
            if(rawX>=slotPos[0]&&rawX<slotPos[0]+slot.getWidth()&&rawY>=slotPos[1]&&rawY<slotPos[1]+slot.getHeight())return i;}
        return -1;
    }
    void highlightDock(int index){highlightDock(index,-1);}
    /**
     * Highlights the slot at index (-1: none) with a HOVER tick, except on quiet: the dragged entry's own slot, where a
     * drop changes nothing. So the first drag move after the long press, still over that slot, does not tick.
     */
    private void highlightDock(int index,int quiet){
        if(activity.highlightedDockSlot==index)return;
        if(activity.highlightedDockSlot>=0&&activity.highlightedDockSlot<activity.dockSlotViews.size()){activity.dockSlotViews.get(activity.highlightedDockSlot).setBackground(null);scaleTo(slotIcon(activity.highlightedDockSlot),1f);}
        activity.highlightedDockSlot=index;if(index>=0&&index<activity.dockSlotViews.size()){GradientDrawable highlight=rounded(0x337C94B8,R_MD);highlight.setStroke(dp(1),accent());activity.dockSlotViews.get(index).setBackground(highlight);scaleTo(slotIcon(index),1.18f);if(index!=quiet)haptic(activity.dockSlotViews.get(index),Haptics.HOVER);}
    }
    View liftView(View source){return source!=null&&source.getTag() instanceof Tile?((Tile)source.getTag()).icon:source;}
    void clearHeld(){if(activity.heldDrawerSource!=null)scaleTo(liftView(activity.heldDrawerSource),1f);activity.heldDrawerApp=null;activity.heldDockEntry=null;activity.heldDrawerSource=null;activity.drawerTouchDown=false;activity.homeDockTouchDown=false;activity.dragAttempted=false;activity.heldHomeItem=null;activity.homeGridTouchDown=false;}
    boolean startDockDrag(){
        App app=activity.heldDrawerApp;View source=activity.heldDrawerSource;String entry=activity.heldDockEntry!=null?activity.heldDockEntry:app==null?null:app.key();
        if(entry==null||source==null||!source.isAttachedToWindow()||activity.settingsOpen||(activity.find(entry)==null&&activity.homeDock.folder(entry)==null))return false;
        boolean fromDrawer=activity.drawer;DockDrag drag=new DockDrag(entry,fromDrawer);activity.activeDockDrag=drag;activity.dragAttempted=true;
        View shadow=source.getTag() instanceof Tile?((Tile)source.getTag()).icon:source;
        try{
            if(!activity.screenHost.startDragAndDrop(ClipData.newPlainText("Dot Dock",""),new LiftShadow(shadow),drag,0)){activity.activeDockDrag=null;return false;}
        }catch(RuntimeException e){activity.activeDockDrag=null;return false;}
        clearHeld();activity.gestures.resetGesture();if(fromDrawer)activity.homeScreen.showHomeContent();activity.dockEdit=true;activity.lastDockRender="";renderDock();
        // Fade only: translating Home would move the drop targets while the finger is over them.
        if(fromDrawer&&activity.motionEnabled()&&activity.screen!=null){activity.screen.setAlpha(.3f);activity.screen.animate().setUpdateListener(null).alpha(1f).setStartDelay(0).setDuration(ms(220)).setInterpolator(activity.motionEase).start();}
        int from=activity.homeDock.indexOf(entry);if(from>=0&&from<activity.dockSlotViews.size()){View child=slotIcon(from);if(child!=null)child.setAlpha(.3f);}
        return true;
    }
    /** Enlarged drag shadow held slightly above the finger so the icon stays visible. */
    static final class LiftShadow extends View.DragShadowBuilder {
        private static final float SCALE=1.25f;
        LiftShadow(View v){super(v);}
        @Override public void onProvideShadowMetrics(android.graphics.Point size,android.graphics.Point touch){
            View v=getView();int w=Math.max(1,Math.round(v.getWidth()*SCALE)),h=Math.max(1,Math.round(v.getHeight()*SCALE));
            size.set(w,h);touch.set(w/2,Math.round(h*.75f));
        }
        @Override public void onDrawShadow(Canvas canvas){canvas.scale(SCALE,SCALE);getView().draw(canvas);}
    }
    private View slotIcon(int index){
        if(index<0||index>=activity.dockSlotViews.size())return null;View slot=activity.dockSlotViews.get(index);
        return slot instanceof ViewGroup&&((ViewGroup)slot).getChildCount()>0?((ViewGroup)slot).getChildAt(0):null;
    }
    /** Drag listener of screenHost. The grid Home handles drops on its cells and passes the rest to dockDrag. */
    boolean handleDockDrag(View view,DragEvent event){return activity.gridHome.active()?activity.homeDrag.onDrag(view,event):dockDrag(view,event);}
    boolean dockDrag(View view,DragEvent event){
        Object token=event.getLocalState();
        // The OS may omit local state on an ENDED event. Clear any accepted local session safely.
        if(event.getAction()==DragEvent.ACTION_DRAG_ENDED&&token==null&&activity.activeDockDrag!=null)token=activity.activeDockDrag;
        if(!(token instanceof DockDrag)||token!=activity.activeDockDrag)return false;DockDrag drag=(DockDrag)token;
        switch(event.getAction()){
            case DragEvent.ACTION_DRAG_STARTED:return true;
            case DragEvent.ACTION_DRAG_LOCATION:highlightDock(dockSlotAt(event.getX(),event.getY()),activity.homeDock.indexOf(drag.key));return true;
            case DragEvent.ACTION_DRAG_EXITED:highlightDock(-1);return true;
            case DragEvent.ACTION_DROP:
                int slot=dockSlotAt(event.getX(),event.getY());App app=activity.find(drag.key);highlightDock(-1);
                // Released away from the Dock: no target, so no feedback either.
                if(slot<0)return false;
                if((app==null&&activity.homeDock.folder(drag.key)==null)||activity.hidden.contains(drag.key)){haptic(view,Haptics.DROP_REJECT);return false;}
                String occupant=activity.homeDock.get(slot);int old=activity.homeDock.indexOf(drag.key);
                // Put back on its own slot: nothing changed, nothing to feel.
                if(old==slot){drag.dropped=true;return true;}
                boolean changed=false;
                if(occupant.isEmpty())changed=activity.homeDock.place(drag.key,slot,false);
                else if(app!=null&&isIconDrop(slot,event.getX(),event.getY()))changed=activity.homeDock.folderDrop(drag.key,slot);
                if(!changed){toast(Lang.t("Slot penuh. Geser ke slot kosong atau tepat ke ikon untuk folder."));haptic(view,Haptics.DROP_REJECT);return false;}
                drag.dropped=true;drag.oldSlot=old;drag.targetSlot=slot;dockChanged();haptic(view,Haptics.DROP_OK);return true;
            case DragEvent.ACTION_DRAG_ENDED:
                highlightDock(-1);activity.activeDockDrag=null;clearHeld();activity.gestures.resetGesture();
                activity.dockEdit=false;activity.lastDockRender="";if(activity.visible&&!activity.drawer&&!activity.settingsOpen){renderDock();if(drag.dropped&&drag.oldSlot>=0)animateDockMove(drag.oldSlot,drag.targetSlot);else if(drag.dropped)popIn(slotIcon(drag.targetSlot),1.3f);}
                if(!drag.dropped&&drag.fromDrawer&&activity.visible&&!activity.drawer&&!activity.settingsOpen&&!activity.isFinishing())activity.drawerScreen.showDrawer(false);
                return true;
            default:return true;
        }
    }
    private boolean isIconDrop(int index,float x,float y){
        if(index<0||index>=activity.dockSlotViews.size())return false;
        View slot=activity.dockSlotViews.get(index);if(!(slot instanceof LinearLayout)||((LinearLayout)slot).getChildCount()==0)return false;
        View icon=((LinearLayout)slot).getChildAt(0);int[] host=new int[2],pos=new int[2];activity.screenHost.getLocationOnScreen(host);icon.getLocationOnScreen(pos);
        float rx=x+host[0],ry=y+host[1];return rx>=pos[0]&&rx<pos[0]+icon.getWidth()&&ry>=pos[1]&&ry<pos[1]+icon.getHeight();
    }
    private void addDrawerSlot(){
        LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(1),dp(2),dp(1),dp(2));
        DrawerGlyph glyph=new DrawerGlyph(activity,accent(),surface());tile.addView(glyph,lp(activity.dockIconSize,activity.dockIconSize));
        if(activity.dockLabels&&!activity.dockVertical){TextView label=text(Lang.t("Aplikasi"),11,WHITE,false);label.setGravity(Gravity.CENTER);label.setMaxLines(1);label.setEllipsize(TextUtils.TruncateAt.END);label.setPadding(0,dp(4),0,0);tile.addView(label,lp(MATCH,WRAP));}
        tile.setContentDescription(Lang.t("Buka laci aplikasi"));press(tile,()->activity.drawerScreen.showDrawer(false));
        // Dedicated action, deliberately excluded from dockSlotViews and drop targets.
        activity.dock.addView(tile,activity.dockVertical?new LinearLayout.LayoutParams(MATCH,0,1):new LinearLayout.LayoutParams(0,MATCH,1));
    }
    void configureDockSwipe(App source){
        activity.folderSheets.pickApp(Lang.f("Swipe up pada %s",source.label),Lang.t("Nonaktif"),app->{
            if(app==null)activity.dockSwipeActions.remove(source.key());else activity.dockSwipeActions.put(source.key(),app.key());
            saveDock();toast(app==null?Lang.t("Aksi ikon dinonaktifkan"):Lang.t("Aksi tersimpan; aktifkan Swipe up ikon di Home & Dock."));
        });
    }
}
