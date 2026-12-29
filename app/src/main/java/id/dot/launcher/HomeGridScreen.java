package id.dot.launcher;

import android.appwidget.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import android.widget.*;
import java.util.*;
import id.dot.launcher.AppIcons.Tile;
import id.dot.launcher.DockBar.DockDrag;
import id.dot.launcher.HomePages.Cell;
import id.dot.launcher.HomePages.Page;

/**
 * Free-placement Home (pref home_layout = GRID): loads, migrates and saves the grid, builds the pages and their dots
 * between the fixed Home chrome, swipes between pages, renders apps, folders, widgets, the clock and recents, and runs
 * edit mode, item menus and Home folders. Only the current page is attached, except while a swipe shows its neighbour.
 */
final class HomeGridScreen extends Ui {
    static final int KLASIK=0,GRID=1;
    HomeGridScreen(MainActivity activity){super(activity);}

    private HomeGrid grid;private boolean migrationPending;
    /** Current page; restored from the saved instance state. */
    int page;
    private FrameLayout frame,strip;private HomePages.Dots dots;private View topRow;private LinearLayout editBar;private int topHeight;
    private final Page[] pages=new Page[HomeGrid.MAX_PAGES];
    private String layoutSignature="";
    private final HashMap<Integer,AppWidgetHostView> widgetViews=new HashMap<>();
    private final HashMap<Integer,Long> widgetSizes=new HashMap<>();
    /**
     * Provider info per widget id (null for a widget without a provider) and its label, read once instead of over binder for
     * every accessibility query; package broadcasts (iconGeneration) clear them. The primary-profile provider package of
     * each widget outlives them, so an uninstall can still be matched after the system has deleted the widget.
     */
    private final HashMap<Integer,AppWidgetProviderInfo> providers=new HashMap<>();
    private final HashMap<Integer,String> widgetLabels=new HashMap<>(),widgetPackages=new HashMap<>();
    private int providerGeneration;
    private final int[] at=new int[2],childAt=new int[2];
    private boolean swiping,settling,editing,dragging;private int settleTarget=-1;private float swipeBase;
    private Drawable mark;private View dimmed;private HomeGrid.Item resizing;
    /** A widget bound before Home was laid out, placed once the cell size is known; -1 when none. */
    private int deferredWidget=-1;
    private final Runnable placeDeferred=()->{int id=deferredWidget;if(id>=0&&!activity.isDestroyed()&&measuredCell()!=null){deferredWidget=-1;placeWidget(id);}};

    boolean active(){return activity.homeLayout==GRID&&!activity.startupFailed;}
    static int sanitize(int layout){return layout==KLASIK?KLASIK:GRID;}

    /** The grid, read from home_grid or migrated once from the Klasik Home. Klasik preferences are only read. */
    HomeGrid model(){
        if(grid!=null){if(completeMigration())save();return grid;}
        HomeGrid saved=null;
        try{saved=HomeGrid.parse(activity.prefs.getString("home_grid",null));}catch(ClassCastException ignored){}
        if(saved==null){
            grid=migrate();
            // A fresh install has no favorites until the first scan seeds them; they are added once it has run.
            migrationPending=!activity.initialized||!activity.dockInitialized;
            if(!migrationPending)save();
        }else{
            grid=saved;int before=grid.pages();
            // The restored page counts the stored pages; it keeps showing the same content.
            page=grid.dropEmptyPagesKeeping(page);boolean changed=grid.pages()!=before;
            changed|=grid.removeApps(activity.hidden::contains)>0;
            changed|=remapApps();
            if(changed)save();
        }
        page=Math.max(0,Math.min(grid.pages()-1,page));
        // Each widget's provider package is known before an uninstall can delete the widget.
        for(HomeGrid.Item i:grid.items())if(i.kind==HomeGrid.WIDGET)providerInfo(i.widgetId);
        return grid;
    }
    /** Klasik favorites for the grid: not hidden and not in the Dock (Klasik hid those too), and only if Pintasan was shown. */
    private ArrayList<String> legacyFavorites(){
        ArrayList<String> favorites=new ArrayList<>();
        if(activity.showShortcuts)for(String key:activity.favorites)if(!activity.hidden.contains(key)&&!activity.homeDock.containsApp(key))favorites.add(key);
        return favorites;
    }
    /** Today's Home as a grid: the favorites above, clock, widget and recents. */
    private HomeGrid migrate(){
        return HomeGrid.fromLegacy(legacyFavorites(),activity.showClock,activity.widgetId,activity.widgetHeight,activity.showRecents,4,6);
    }
    /**
     * Adds the favorites a fresh install seeds with its first scan to a grid migrated before them, keeping any change made
     * since. True when it ran now; it waits until the favorites and the Dock are initialized.
     */
    private boolean completeMigration(){
        if(!migrationPending||grid==null||!activity.initialized||!activity.dockInitialized)return false;
        migrationPending=false;grid.addLegacyFavorites(legacyFavorites());
        return true;
    }
    void save(){
        if(grid==null)return;
        completeMigration();
        activity.prefs.edit().putString("home_grid",grid.serialize()).apply();
    }
    /** Removes empty pages and keeps the screen on the same content; true when pages went. Callers save. */
    private boolean compact(){
        if(grid==null)return false;
        int before=grid.pages();page=grid.dropEmptyPagesKeeping(page);
        return grid.pages()!=before;
    }
    /** Switches between Klasik and the grid. Neither layout's data is changed, so switching back restores it. */
    void setLayout(int layout){
        int next=sanitize(layout);if(next==activity.homeLayout)return;
        leaveEdit();activity.homeLayout=next;activity.prefs.edit().putInt("home_layout",next).apply();
        // The hidden layout's widget views stop receiving updates; the next render creates views for the shown one.
        if(activity.widgetHost!=null)activity.widgetHost.forgetViews();
        activity.widgets.forgetView();widgetViews.clear();widgetSizes.clear();
        if(next==GRID)model();
        activity.invalidateHome();applyOrientation();
    }
    /** The grid is laid out for portrait only, so Dot stays portrait while it is active; Klasik follows the manifest again. */
    void applyOrientation(){
        try{
            int now=activity.getRequestedOrientation(),portrait=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
            if(active()){if(now!=portrait)activity.setRequestedOrientation(portrait);return;}
            if(now!=portrait)return;
            int declared=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            try{declared=activity.getPackageManager().getActivityInfo(activity.getComponentName(),0).screenOrientation;}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
            if(declared!=now)activity.setRequestedOrientation(declared);
        }catch(RuntimeException e){android.util.Log.w("DotLauncher","Orientation not applied",e);}
    }
    /**
     * After a successful scan: a Home key whose activity went but whose package now has exactly one launchable activity
     * points to it, keeping its cell or folder (icon alias switches, renamed activities). Other keys stay and show as
     * unavailable; keys of additional profiles are never changed here.
     */
    void afterScan(){if(grid!=null&&remapApps()){save();refresh();}}
    private boolean remapApps(){
        if(grid==null||!activity.appsLoaded||activity.appByKey.isEmpty())return false;
        boolean changed=false;
        for(Map.Entry<String,String> e:HomeGrid.remaps(grid.allApps(),activity.appByKey.keySet(),activity.updatingPackages,activity.hidden).entrySet())changed|=grid.replaceApp(e.getKey(),e.getValue());
        return changed;
    }
    private boolean onGrid(HomeGrid.Item item){return grid!=null&&grid.contains(item);}
    /** Renders again when Home is showing; otherwise the next visit does. */
    private void refresh(){
        if(editing)ensureTrailingPage();
        if(frame!=null&&!activity.drawer&&!activity.settingsOpen)render();
    }

    // Settings: Home & Dock, card TATA LETAK HOME.
    void settingsRows(LinearLayout card){
        gap(card,6);
        LinearLayout track=segmentTrack();
        styleSegment(segment(track,Lang.t("Grid bebas"),()->{setLayout(GRID);activity.settingsScreen.redisplaySettings();}),active());
        styleSegment(segment(track,Lang.t("Klasik"),()->{setLayout(KLASIK);activity.settingsScreen.redisplaySettings();}),!active());
        card.addView(track,lp(MATCH,48));gap(card,8);
        if(active()){
            HomeGrid g=model();int pageCount=g.pages();
            settingRow(card,Lang.t("Ukuran grid"),Lang.f("%d kolom · %d baris",g.columns(),g.rows())+" · "+Lang.n(pageCount,"%d halaman"),this::showSizeDialog);
            card.addView(toggle(Lang.t("Tampilkan blok Terakhir dibuka"),hasBlock(HomeGrid.RECENTS),(b,v)->{if(!setBlock(HomeGrid.RECENTS,v))b.setChecked(!v);}),lp(MATCH,WRAP));
            settingRow(card,"Edit Home",Lang.t("Pindahkan ikon, folder dan widget; tambah halaman"),()->{activity.homeScreen.showHome();enterEdit();});
        }
        card.addView(text(active()?Lang.t("Susun aplikasi, folder, widget, jam dan Terakhir dibuka bebas di beberapa halaman. Tahan area kosong di Home untuk mengedit."):Lang.t("Tampilan lama: jam, widget, Pintasan dan Terakhir dibuka. Beralih tidak menghapus susunan Grid bebas."),12,MUTE,false));
    }
    private void showSizeDialog(){
        HomeGrid g=model();final int[] choice={g.columns(),g.rows()};
        LinearLayout body=vertical();body.setPadding(dp(24),dp(8),dp(24),0);
        body.addView(text(Lang.t("Kolom"),14,MUTE,true));gap(body,8);
        LinearLayout cols=segmentTrack(),rows=segmentTrack();
        final TextView[] colViews=new TextView[HomeGrid.MAX_COLUMNS-HomeGrid.MIN_COLUMNS+1],rowViews=new TextView[HomeGrid.MAX_ROWS-HomeGrid.MIN_ROWS+1];
        final Runnable restyle=()->{for(int i=0;i<colViews.length;i++)styleSegment(colViews[i],choice[0]==HomeGrid.MIN_COLUMNS+i);for(int i=0;i<rowViews.length;i++)styleSegment(rowViews[i],choice[1]==HomeGrid.MIN_ROWS+i);};
        for(int i=0;i<colViews.length;i++){final int c=HomeGrid.MIN_COLUMNS+i;colViews[i]=segment(cols,String.valueOf(c),()->{choice[0]=c;restyle.run();});colViews[i].setContentDescription(Lang.f("%d kolom",c));}
        for(int i=0;i<rowViews.length;i++){final int r=HomeGrid.MIN_ROWS+i;rowViews[i]=segment(rows,String.valueOf(r),()->{choice[1]=r;restyle.run();});rowViews[i].setContentDescription(Lang.f("%d baris",r));}
        restyle.run();
        body.addView(cols,lp(MATCH,48));gap(body,16);body.addView(text(Lang.t("Baris"),14,MUTE,true));gap(body,8);body.addView(rows,lp(MATCH,48));gap(body,12);
        body.addView(text(Lang.t("Item tetap berurutan; yang tidak muat pindah ke tempat kosong berikutnya."),12,MUTE,false));
        dialog().setTitle(Lang.t("Ukuran grid")).setView(body).setNegativeButton(Lang.t("Batal"),null).setPositiveButton(Lang.t("Terapkan"),(d,w)->applySize(choice[0],choice[1])).show();
    }
    private void applySize(int columns,int rows){
        HomeGrid g=model();
        if(columns==g.columns()&&rows==g.rows())return;
        if(!g.setSize(columns,rows)){toast(Lang.f("Tidak muat: item akan melebihi %d halaman. Pilih ukuran lebih besar.",HomeGrid.MAX_PAGES));return;}
        save();activity.invalidateHome();toast(Lang.f("Grid %d kolom · %d baris",columns,rows));
        if(activity.settingsOpen)activity.settingsScreen.redisplaySettings();
    }

    // Building
    /** Adds the pages and their dots to Home between the banner and the swipe hint or Dock; the edit bar can replace top. */
    void build(LinearLayout homeContent,View top){
        HomeGrid g=model();
        boolean edgeToEdge=!activity.dockVertical;int side=edgeToEdge?dp(16):0;
        topRow=top;editBar=editBar();homeContent.addView(editBar,0,lp(MATCH,48));
        frame=new FrameLayout(activity);strip=new FrameLayout(activity);frame.addView(strip,new FrameLayout.LayoutParams(MATCH,MATCH));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(MATCH,0,1);
        if(edgeToEdge){
            // Pages slide across the whole screen; the cells keep the screen's 16 dp side padding.
            params.leftMargin=-side;params.rightMargin=-side;homeContent.setClipChildren(false);activity.screen.setClipToPadding(false);activity.screen.setClipChildren(false);
        }
        homeContent.addView(frame,params);
        dots=new HomePages.Dots(activity,accent(),secondary(),activity.getResources().getDisplayMetrics().density);
        dots.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        dots.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View host,AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(host,info);
                if(grid!=null&&page<grid.pages()-1)info.addAction(AccessibilityAction.ACTION_SCROLL_FORWARD);
                if(page>0)info.addAction(AccessibilityAction.ACTION_SCROLL_BACKWARD);
            }
            @Override public boolean performAccessibilityAction(View host,int action,Bundle args){
                if(action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD){showPage(page+1,true);return true;}
                if(action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD){showPage(page-1,true);return true;}
                return super.performAccessibilityAction(host,action,args);
            }
        });
        homeContent.addView(dots,lp(MATCH,18));
        frame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)placePages();if(deferredWidget>=0)activity.mainHandler.post(placeDeferred);});
        // Empty Home enters edit mode; the wordmark keeps its Settings long press.
        longPress(homeContent,this::emptyLongPress);longPress(activity.screen,this::emptyLongPress);
        layoutSignature="";page=Math.max(0,Math.min(g.pages()-1,page));mark=null;
        for(int i=0;i<pages.length;i++)pages[i]=null;
        applyEditUi();
    }
    /** Drops the page views; Home builds new ones. Widget views are kept and moved to the new pages. */
    void invalidate(){
        if(strip!=null)strip.animate().cancel();
        for(int i=0;i<pages.length;i++)if(pages[i]!=null){activity.appIcons.releaseTileRequests(pages[i]);pages[i]=null;}
        frame=null;strip=null;dots=null;topRow=null;editBar=null;dimmed=null;layoutSignature="";swiping=false;settling=false;settleTarget=-1;
    }
    /** Called on every Home render; cheap when nothing changed. */
    void render(){
        lastKey=Integer.MIN_VALUE;
        if(frame==null||strip==null)return;
        // model() also adds the favorites of a migration that waited for the first scan.
        HomeGrid g=model();
        // A drag that ended while Dot was paused never sent its end to us.
        if(dragging&&activity.activeDockDrag==null){dragging=false;if(dimmed!=null){dimmed.setAlpha(1f);dimmed=null;}clearHighlight();if(!editing&&compact())save();}
        if(editing)ensureTrailingPage();
        String layout=g.columns()+"x"+g.rows()+"|"+activity.iconGeneration+"|"+activity.showLabels+"|"+activity.themeMode+"|"+activity.decor()+"|"+activity.monoIcons;
        boolean rebuilt=!layout.equals(layoutSignature);
        if(rebuilt){layoutSignature=layout;dropPages();}
        page=Math.max(0,Math.min(g.pages()-1,page));
        if(!swiping&&!settling)attachOnly(page);
        else if(rebuilt)attachMoving();
        for(int i=0;i<strip.getChildCount();i++){View v=strip.getChildAt(i);if(v instanceof Page)fill((Page)v);}
        updateDots();applyEditUi();
    }
    /** New pages for a strip that is moving: the page, its neighbours while the finger drags, the target while it settles. */
    private void attachMoving(){
        attach(page);
        if(swiping){if(page>0)attach(page-1);if(page<grid.pages()-1)attach(page+1);}
        else if(settleTarget>=0&&settleTarget<grid.pages()&&settleTarget!=page)attach(settleTarget);
    }
    private void dropPages(){
        if(strip!=null)strip.removeAllViews();
        for(int i=0;i<pages.length;i++)if(pages[i]!=null){activity.appIcons.releaseTileRequests(pages[i]);pages[i]=null;}
    }
    private Page pageView(int index){
        Page v=pages[index];
        if(v==null||v.columns!=grid.columns()||v.rows!=grid.rows()){
            v=new Page(activity,index,grid.columns(),grid.rows(),accent(),secondary(),activity.getResources().getDisplayMetrics().density);
            if(!activity.dockVertical)v.setPadding(dp(16),0,dp(16),0);
            longPress(v,this::emptyLongPress);v.setAccessibilityDelegate(pageActions);
            pages[index]=v;
        }
        return v;
    }
    /** Attaches the page if needed, placed relative to the current page. */
    private Page attach(int index){
        Page v=pageView(index);
        if(v.getParent()!=strip){
            if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);
            strip.addView(v,new FrameLayout.LayoutParams(MATCH,MATCH));fill(v);
            if(activity.visible)activity.appIcons.resumeVisibleIcons(v);
        }
        v.setTranslationX((index-page)*(float)strip.getWidth());
        return v;
    }
    /** Keeps only this page attached; detached pages stop their icon loads. */
    private void attachOnly(int index){
        for(int i=strip.getChildCount()-1;i>=0;i--){
            View v=strip.getChildAt(i);
            if(!(v instanceof Page)||((Page)v).index!=index){strip.removeViewAt(i);activity.appIcons.releaseTileRequests(v);}
        }
        attach(index).setTranslationX(0);
    }
    private void placePages(){
        if(strip==null)return;
        float width=strip.getWidth();
        for(int i=0;i<strip.getChildCount();i++){View v=strip.getChildAt(i);if(v instanceof Page)v.setTranslationX((((Page)v).index-page)*width);}
    }
    private Page currentPage(){
        Page v=page>=0&&page<pages.length?pages[page]:null;
        return v!=null&&strip!=null&&v.getParent()==strip?v:null;
    }
    private void updateDots(){
        if(dots==null||grid==null)return;
        int count=grid.pages();dots.set(count,page);
        dots.setVisibility(count>1?View.VISIBLE:View.INVISIBLE);
        String description=Lang.f("Halaman %d dari %d",page+1,count);
        if(!description.contentEquals(dots.getContentDescription()==null?"":dots.getContentDescription()))dots.setContentDescription(description);
    }
    /** Changes the page, sliding with a spring unless motion is off. */
    void showPage(int target,boolean animate){
        if(grid==null||strip==null)return;
        int to=Math.max(0,Math.min(grid.pages()-1,target));
        if(to==page&&!swiping&&!settling)return;
        if(!animate||!activity.motionEnabled()||!activity.visible||strip.getWidth()==0){strip.animate().cancel();finishSettle(to);return;}
        beginPageDrag();swiping=false;settleTo(to,0);
    }

    // Page swipes. Gestures decides when a touch is a horizontal swipe; these methods move the pages.
    /** Whether the touch is on the grid area of Home. */
    boolean inGrid(float rawX,float rawY){
        if(!active()||frame==null||!frame.isAttachedToWindow()||activity.drawer||activity.settingsOpen)return false;
        frame.getLocationOnScreen(at);
        return rawX>=at[0]&&rawY>=at[1]&&rawX<at[0]+frame.getWidth()&&rawY<at[1]+frame.getHeight();
    }
    /** -1 or 1 when x is in the drag flip zone at the left or right edge of the grid. */
    int edge(float rawX){
        if(frame==null)return 0;
        frame.getLocationOnScreen(at);
        return HomeGridLayout.edge(rawX-at[0],frame.getWidth(),dp(HomeGridLayout.EDGE_DP));
    }
    /** Whether a touch may start a page swipe: on the grid, not on a widget, with more than one page. */
    boolean pageSwipe(float rawX,float rawY){
        return grid!=null&&grid.pages()>1&&inGrid(rawX,rawY)&&!onBlock(rawX,rawY,editing());
    }
    /** Whether a swipe up to the drawer may start here: not on a widget, and not on the grid while editing. */
    boolean swipeUpAllowed(float rawX,float rawY){
        if(!active()||frame==null)return true;
        return !(editing&&inGrid(rawX,rawY))&&!onBlock(rawX,rawY,false);
    }
    /** Whether the touch is on a widget, or on any block when every block counts. */
    private boolean onBlock(float rawX,float rawY,boolean anyBlock){
        Page v=currentPage();
        if(v==null||!v.isAttachedToWindow())return false;
        v.getLocationOnScreen(childAt);
        for(int i=0;i<v.getChildCount();i++){
            View c=v.getChildAt(i);Cell cell=(Cell)c.getLayoutParams();
            if(cell.item==null||!(cell.item.kind==HomeGrid.WIDGET||anyBlock&&cell.item.resizable()))continue;
            float x=rawX-childAt[0]-c.getLeft(),y=rawY-childAt[1]-c.getTop();
            if(x>=0&&y>=0&&x<c.getWidth()&&y<c.getHeight())return true;
        }
        return false;
    }
    void beginPageDrag(){
        if(strip==null||grid==null)return;
        swipeBase=0;
        if(settling){
            // Catch the page mid-settle: keep it where it is on screen and continue from there.
            strip.animate().cancel();settling=false;int target=settleTarget;settleTarget=-1;
            swipeBase=strip.getTranslationX()+(target-page)*(float)strip.getWidth();page=target;
            strip.setTranslationX(swipeBase);placePages();
        }
        swiping=true;
        if(page>0)attach(page-1);
        if(page<grid.pages()-1)attach(page+1);
    }
    void dragPages(float dx){
        if(!swiping||strip==null||grid==null)return;
        strip.setTranslationX(swipeBase+HomeGridLayout.dragOffset(dx,page,grid.pages(),strip.getWidth()));
    }
    void endPageDrag(float dx,float velocityX){
        if(!swiping||strip==null||grid==null){swiping=false;return;}
        swiping=false;
        float density=activity.getResources().getDisplayMetrics().density;
        settleTo(HomeGridLayout.settlePage(page,grid.pages(),dx+swipeBase,velocityX,strip.getWidth(),density),velocityX);
    }
    void cancelPageDrag(){
        if(!swiping)return;
        swiping=false;settleTo(page,0);
    }
    private void settleTo(int target,float velocityX){
        if(strip==null)return;
        if(grid!=null&&target!=page&&target>=0&&target<grid.pages())attach(target);
        float to=-(target-page)*(float)strip.getWidth(),distance=Math.abs(to-strip.getTranslationX());
        if(!activity.motionEnabled()||!activity.visible||distance<1){strip.animate().cancel();finishSettle(target);return;}
        settling=true;settleTarget=target;
        ViewPropertyAnimator motion=spring(strip,.86f,400,Math.min(12f,Math.abs(velocityX)/Math.max(1f,distance))).translationX(to).withEndAction(()->{if(settling&&settleTarget==target)finishSettle(target);});
        // A swipe, a flip while dragging or TalkBack's scroll that lands on another page is PAGE; a swipe that springs back
        // to the page it started on is SETTLE, like a Drawer tab or a vertical swipe that falls short.
        activity.diagnostics.transition(target!=page?TransitionStats.PAGE:TransitionStats.SETTLE,motion.getDuration());motion.start();
    }
    private void finishSettle(int target){
        settling=false;settleTarget=-1;swiping=false;lastKey=Integer.MIN_VALUE;
        if(strip==null)return;
        page=Math.max(0,Math.min(grid==null?0:grid.pages()-1,target));
        strip.setTranslationX(0);attachOnly(page);updateDots();
    }

    // Edit mode
    boolean editing(){return editing&&active();}
    void enterEdit(){
        if(!active()||activity.drawer||activity.settingsOpen)return;
        model();
        if(!editing){editing=true;ensureTrailingPage();}
        if(frame!=null)render();
    }
    /** Selesai: leaves edit mode and shows the result. */
    void exitEdit(){if(!editing)return;leaveEdit();refresh();}
    /** Leaves edit mode without rendering: empty pages go. Back, Home, Selesai and leaving Home call it. */
    void leaveEdit(){
        if(!editing)return;
        editing=false;
        if(compact())save();
        applyEditUi();
    }
    /** Edit mode always offers one empty page after the last used one. */
    private void ensureTrailingPage(){if(grid!=null&&editing&&!grid.pageEmpty(grid.pages()-1))grid.addPage();}
    private boolean emptyLongPress(View v){
        if(!active()||activity.drawer||activity.settingsOpen||!activity.visible||!v.isAttachedToWindow()||activity.activeDockDrag!=null)return false;
        activity.dockBar.clearHeld();activity.gestures.resetGesture();
        // The release of this hold must not press anything in the edit bar.
        activity.consumeGesture=true;
        enterEdit();return true;
    }
    private LinearLayout editBar(){
        LinearLayout bar=horizontal();bar.setBackground(rounded(panel(),R_PILL));bar.setPadding(dp(4),dp(4),dp(4),dp(4));
        barButton(bar,R.drawable.ic_layers,"Widget",false,this::pickWidget);
        barButton(bar,R.drawable.ic_palette,"Wallpaper",false,activity.wallpapers::pickWallpaper);
        barButton(bar,R.drawable.ic_tune,Lang.t("Pengaturan"),false,()->{leaveEdit();activity.settingsScreen.showOptions();});
        barButton(bar,R.drawable.ic_check,Lang.t("Selesai"),true,this::exitEdit);
        bar.setVisibility(View.GONE);return bar;
    }
    private void barButton(LinearLayout bar,int res,String label,boolean primary,Runnable action){
        LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER);
        cell.addView(icon(res,primary?INK:primary()),lp(18,18));
        TextView t=text(label,11,primary?INK:WHITE,true);t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);t.setPadding(0,dp(3),0,0);cell.addView(t,lp(MATCH,WRAP));
        if(primary)cell.setBackground(rounded(accent(),R_PILL));
        cell.setContentDescription(label);press(cell,R_PILL,action);
        bar.addView(cell,new LinearLayout.LayoutParams(0,MATCH,1));
    }
    /** The edit bar takes the wordmark row's place at the same height, so the cells do not move. */
    private void applyEditUi(){
        boolean on=editing();
        if(editBar!=null&&topRow!=null){
            if(topRow.getHeight()>0)topHeight=topRow.getHeight();
            if(on){ViewGroup.LayoutParams p=editBar.getLayoutParams();int h=topHeight>0?topHeight:dp(48);if(p.height!=h){p.height=h;editBar.setLayoutParams(p);}}
            int bar=on?View.VISIBLE:View.GONE,top=on?View.GONE:View.VISIBLE;
            if(editBar.getVisibility()!=bar)editBar.setVisibility(bar);
            if(topRow.getVisibility()!=top)topRow.setVisibility(top);
        }
        if(strip!=null)for(int i=0;i<strip.getChildCount();i++){
            View v=strip.getChildAt(i);if(!(v instanceof Page))continue;
            Page p=(Page)v;marks(p);
            for(int j=0;j<p.getChildCount();j++){View c=p.getChildAt(j);if(c instanceof HomePages.Hold)((HomePages.Hold)c).setEditing(on);}
        }
    }
    private void marks(Page v){
        if(grid==null)return;
        if(!(editing()||dragging)){v.setMarks(false,null,0,null);return;}
        if(mark==null){mark=activity.getDrawable(cosmicDecor()?R.drawable.ic_sparkle:R.drawable.ic_plus).mutate();mark.setTint(cosmicDecor()?(accent()&0xFFFFFF)|0x80000000:(secondary()&0xFFFFFF)|0x59000000);}
        boolean[] used=new boolean[grid.columns()*grid.rows()];
        for(HomeGrid.Item i:grid.items(v.index))for(int y=i.y();y<i.y()+i.spanY();y++)for(int x=i.x();x<i.x()+i.spanX();x++)used[y*grid.columns()+x]=true;
        v.setMarks(true,mark,dp(cosmicDecor()?12:14),used);
    }

    // Items: tap, hold, menus
    /**
     * Long press on a Home item. With a finger down it is held: moving starts a drag (HomeGridDrag), releasing opens the
     * menu. Without one (TalkBack, keyboard) the menu opens now.
     */
    private boolean hold(HomeGrid.Item item,View source){
        if(activity.drawer||activity.settingsOpen||!activity.visible||activity.activeDockDrag!=null||!onGrid(item))return false;
        if(activity.homeGridTouchDown){activity.heldHomeItem=item;activity.heldDrawerSource=source;activity.dragAttempted=false;scaleTo(activity.dockBar.liftView(source),item.resizable()?1.04f:1.22f);}
        else itemMenu(item,source);
        return true;
    }
    /** Menu after a long press is released: the app sheet, the folder menu, the block menu or the unavailable tile's menu. */
    void itemMenu(HomeGrid.Item item,View source){
        if(!onGrid(item))return;
        if(missing(item))missingMenu(item);
        else if(item.kind==HomeGrid.APP){App a=visibleApp(item.key);if(a!=null)activity.appActions.appMenu(a);}
        else if(item.kind==HomeGrid.FOLDER)folderMenu(item);
        else blockMenu(item);
    }
    /** An app icon whose app does not open, or a folder none of whose apps does, once the catalog has loaded. */
    private boolean missing(HomeGrid.Item item){
        if(!activity.appsLoaded)return false;
        if(item.kind==HomeGrid.APP)return visibleApp(item.key)==null;
        if(item.kind!=HomeGrid.FOLDER)return false;
        for(String key:item.apps())if(visibleApp(key)!=null)return false;
        return true;
    }
    /** Hapus dari Home and Ganti aplikasi for an unavailable tile. */
    private void missingMenu(HomeGrid.Item item){
        boolean folder=item.kind==HomeGrid.FOLDER;
        LinearLayout body=vertical();TextView title=text(folder?"Folder "+item.name():Lang.t("Aplikasi tidak tersedia"),20,WHITE,true);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);body.addView(title,lp(MATCH,WRAP));gap(body,6);
        body.addView(text(folder?Lang.t("Aplikasi di folder ini tidak tersedia lagi."):Lang.t("Aplikasi ini sudah tidak bisa dibuka. Mungkin dinonaktifkan, dihapus dari profil lain atau ikonnya diganti."),13,MUTE,false),lp(MATCH,WRAP));gap(body,10);
        sheetRow(body,R.drawable.ic_apps,Lang.t("Ganti aplikasi"),()->replaceMissing(item));
        sheetRow(body,R.drawable.ic_close,Lang.t("Hapus dari Home"),()->{if(item.kind==HomeGrid.APP)removeFromHome(item.key);else removeItem(item);});
        sheet(Lang.t("Tidak tersedia"),body,false);
    }
    /** The chosen app takes the unavailable icon's cell; for a folder the chosen apps become its members. */
    private void replaceMissing(HomeGrid.Item item){
        if(!onGrid(item))return;
        boolean folder=item.kind==HomeGrid.FOLDER;
        activity.folderSheets.pickApps(Lang.t("Ganti aplikasi"),folder?Lang.t("Simpan"):Lang.t("Ganti"),null,Collections.<String>emptyList(),folder?HomeGrid.MAX_FOLDER:1,(name,keys)->{
            if(!onGrid(item)||keys.isEmpty())return;
            boolean ok=folder?grid.setFolderApps(item,keys):grid.replaceApp(item.key,keys.get(0));
            if(!ok){toast(Lang.t("Tidak dapat diganti"));return;}
            // The chosen app may have left the only cell of another page.
            if(!editing)compact();
            save();refresh();
        });
    }
    /** Rows for the app sheet while the grid is active. */
    void appRows(LinearLayout body,App a){
        if(!active())return;
        boolean on=model().find(a.key())!=null;
        sheetRow(body,on?R.drawable.ic_close:R.drawable.ic_home,on?Lang.t("Hapus dari Home"):Lang.t("Tambah ke Home"),()->{if(on)removeFromHome(a.key());else addToHome(a);});
    }
    private void addToHome(App a){
        HomeGrid g=model();
        if(g.find(a.key())!=null){toast(Lang.t("Sudah ada di Home"));return;}
        HomeGrid.Item item=HomeGrid.app(a.key());
        if(item==null||!g.add(item)){toast(Lang.t("Home penuh. Hapus ikon atau perkecil widget dulu."));return;}
        save();toast(Lang.f("Ditambahkan ke Home · halaman %d",item.page()+1));refresh();
    }
    private void removeFromHome(String key){
        HomeGrid g=model();
        if(!g.removeApp(key))return;
        if(!editing)compact();
        save();toast(Lang.t("Dihapus dari Home"));refresh();
    }
    /** Hiding an app also takes it off Home. */
    void forgetApp(String key){removeApp(key);}
    /** App keys on the loaded grid, for the catalog's prune of apps uninstalled while Dot was not running. */
    List<String> appKeys(){return grid==null?Collections.<String>emptyList():grid.allApps();}
    void removeApp(String key){if(grid!=null&&grid.removeApp(key)){if(!editing)compact();save();}}
    /**
     * An uninstalled package leaves Home: its primary-profile apps and the widgets it provided go (the system deletes those
     * widgets; a provider that is missing while its package stays keeps its unavailable card). With the grid not loaded
     * (Klasik) the stored grid is cleaned too, so switching to it later shows no gaps.
     */
    void removePackage(String pkg){
        if(pkg==null)return;
        java.util.function.Predicate<String> ofPackage=key->!ProfileKey.additional(key)&&pkg.equals(HomeGrid.packageOf(key));
        if(grid==null){
            HomeGrid stored=null;
            try{stored=HomeGrid.parse(activity.prefs.getString("home_grid",null));}catch(ClassCastException ignored){}
            if(stored==null)return;
            boolean changed=stored.removeApps(ofPackage)>0;
            for(HomeGrid.Item i:stored.items())if(i.kind==HomeGrid.WIDGET&&pkg.equals(widgetPackage(i.widgetId))){stored.remove(i);forgetWidget(i.widgetId);changed=true;}
            if(changed){stored.dropEmptyPages();activity.prefs.edit().putString("home_grid",stored.serialize()).apply();}
            return;
        }
        boolean changed=grid.removeApps(ofPackage)>0;
        for(HomeGrid.Item i:grid.items())if(i.kind==HomeGrid.WIDGET&&pkg.equals(widgetPackage(i.widgetId))){grid.remove(i);forgetWidget(i.widgetId);changed=true;}
        if(changed){if(!editing)compact();save();}
    }
    /** A restore replaces home_grid without widgets; the current grid's widget ids are released first. */
    void releaseWidgetsForRestore(){
        HomeGrid g=grid;
        if(g==null)try{g=HomeGrid.parse(activity.prefs.getString("home_grid",null));}catch(ClassCastException ignored){}
        if(g==null)return;
        for(HomeGrid.Item i:g.items())if(i.kind==HomeGrid.WIDGET)releaseWidget(i.widgetId);
    }
    private void openFolder(HomeGrid.Item folder,View origin){
        if(!onGrid(folder))return;
        activity.folderSheets.showFolderPopup(folder.name(),visibleApps(folder.apps()),origin,
            name->{if(!name.isEmpty()&&onGrid(folder)&&grid.rename(folder,name)){save();refresh();}},
            ()->editFolder(folder),()->folderMenu(folder));
    }
    private void editFolder(HomeGrid.Item folder){
        if(!onGrid(folder))return;
        activity.folderSheets.pickApps(Lang.t("Atur aplikasi"),Lang.t("Simpan"),null,folder.apps(),HomeGrid.MAX_FOLDER,(name,keys)->{
            if(!onGrid(folder))return;
            if(grid.setFolderApps(folder,keys)){if(!editing)compact();save();refresh();}
            if(onGrid(folder))openFolder(folder,null);
        });
    }
    private void folderMenu(HomeGrid.Item folder){
        if(!onGrid(folder))return;
        activity.folderSheets.folderActions(folder.name(),()->openFolder(folder,null),()->editFolder(folder),
            ()->activity.folderSheets.askFolderName(Lang.t("Ubah nama folder"),folder.name(),name->{if(onGrid(folder)&&grid.rename(folder,name)){save();refresh();}}),
            ()->confirmRemove(folder));
    }
    private void confirmRemove(HomeGrid.Item item){
        String name=item.kind==HomeGrid.FOLDER?"folder "+item.name():blockName(item).toLowerCase(Locale.ROOT);
        dialog().setTitle(Lang.f("Hapus %s?",name)).setMessage(item.kind==HomeGrid.FOLDER?Lang.t("Folder hilang dari Home. Aplikasinya tetap terpasang dan ada di laci."):Lang.t("Hanya dihapus dari Home."))
            .setNegativeButton(Lang.t("Batal"),null).setPositiveButton(Lang.t("Hapus"),(d,w)->removeItem(item)).show();
    }
    private void blockMenu(HomeGrid.Item item){
        LinearLayout body=vertical();TextView title=text(blockName(item),20,WHITE,true);body.addView(title,lp(MATCH,WRAP));gap(body,10);
        sheetRow(body,R.drawable.ic_expand,Lang.t("Ubah ukuran"),()->resizeDialog(item));
        sheetRow(body,R.drawable.ic_close,Lang.t("Hapus"),()->removeItem(item));
        sheet(blockName(item),body,false);
    }
    private String blockName(HomeGrid.Item item){return item.kind==HomeGrid.CLOCK?Lang.t("Jam dan tanggal"):item.kind==HomeGrid.RECENTS?Lang.t("Terakhir dibuka"):"Widget";}
    /** What TalkBack calls a block: a widget by its provider's label. */
    private String spokenName(HomeGrid.Item item){
        if(item.kind!=HomeGrid.WIDGET)return blockName(item);
        String label=widgetLabel(item.widgetId);
        return label!=null?"Widget "+label:providerInfo(item.widgetId)==null?Lang.t("Widget tidak tersedia"):"Widget";
    }
    /** Takes an item off Home. A widget's id is deleted unless the Klasik Home still shows it. */
    void removeItem(HomeGrid.Item item){
        if(!onGrid(item))return;
        grid.remove(item);
        if(item.kind==HomeGrid.WIDGET)releaseWidget(item.widgetId);
        if(!editing)compact();
        save();refresh();
    }
    private void releaseWidget(int id){
        forgetWidget(id);
        if(id!=activity.widgetId&&activity.widgetHost!=null)try{activity.widgetHost.deleteAppWidgetId(id);}catch(RuntimeException ignored){}
    }
    /** Drops what Dot keeps for a widget that left Home; its id is left to the caller. */
    private void forgetWidget(int id){
        AppWidgetHostView view=widgetViews.remove(id);widgetSizes.remove(id);providers.remove(id);widgetLabels.remove(id);widgetPackages.remove(id);
        if(view!=null&&view.getParent() instanceof ViewGroup)((ViewGroup)view.getParent()).removeView(view);
    }

    // Drag and drop support for HomeGridDrag.
    static final int NONE=0,FREE=1,MERGE=2,JOIN=3,SAME=4,BLOCKED=5;
    /** Where a drop would land: a free footprint, an icon to merge with, a folder to join, or nowhere. */
    static final class Target {int kind,page,x,y,spanX=1,spanY=1;HomeGrid.Item over;}
    /** The last answer of target(), reused while the finger stays over the same cells: drag events come every frame. */
    private final Target lastTarget=new Target();private DockDrag lastDrag;private int lastKey=Integer.MIN_VALUE;
    /** The app a drag carries: a Home icon, a Drawer app or a Dock app; null for folders, blocks and unavailable icons. */
    String draggedApp(DockDrag drag){
        if(drag.homeItem!=null)return drag.homeItem.kind==HomeGrid.APP&&visibleApp(drag.homeItem.key)!=null?drag.homeItem.key:null;
        return activity.find(drag.key)!=null?drag.key:null;
    }
    /** Fills out where a drop at raw screen coordinates would land on the current page; false off the grid. */
    boolean target(DockDrag drag,float rawX,float rawY,Target out){
        out.kind=NONE;out.over=null;
        Page v=currentPage();
        if(grid==null||v==null||!v.isAttachedToWindow()||swiping||settling)return false;
        v.getLocationOnScreen(childAt);
        if(rawX<childAt[0]||rawY<childAt[1]||rawX>=childAt[0]+v.getWidth()||rawY>=childAt[1]+v.getHeight())return false;
        HomeGrid.Item item=drag.homeItem;
        int sx=item==null?1:item.spanX(),sy=item==null?1:item.spanY(),w=v.areaWidth(),h=v.areaHeight();
        // Icon shadows ride above the finger; blocks are held at their centre.
        float lift=item==null||!item.resizable()?dp(16):0;
        float px=Math.max(0,Math.min(w-1,rawX-childAt[0]-v.getPaddingLeft())),py=Math.max(0,Math.min(h-1,rawY-lift-childAt[1]-v.getPaddingTop()));
        int x=HomeGridLayout.footprint(px,w,grid.columns(),sx),y=HomeGridLayout.footprint(py,h,grid.rows(),sy),cx=HomeGridLayout.cellAt(px,w,grid.columns()),cy=HomeGridLayout.cellAt(py,h,grid.rows());
        int key=(((v.index*8+x)*8+y)*8+cx)*8+cy;
        if(drag==lastDrag&&key==lastKey){copy(lastTarget,out);return true;}
        out.page=v.index;out.spanX=sx;out.spanY=sy;out.x=x;out.y=y;
        if(grid.canPlace(v.index,x,y,sx,sy,item))out.kind=item!=null&&item.page()==v.index&&item.x()==x&&item.y()==y?SAME:FREE;
        else{
            String app=draggedApp(drag);HomeGrid.Item over=grid.cellAt(v.index,cx,cy);
            // An unavailable tile is no folder target: its menu replaces or removes it.
            if(app!=null&&over!=null&&over!=item&&(over.kind==HomeGrid.APP||over.kind==HomeGrid.FOLDER)&&!missing(over)){
                out.over=over;out.x=over.x();out.y=over.y();out.spanX=1;out.spanY=1;
                if(over.kind==HomeGrid.APP)out.kind=over.key.equals(app)?SAME:MERGE;
                else out.kind=over.apps().contains(app)?SAME:over.apps().size()<HomeGrid.MAX_FOLDER?JOIN:BLOCKED;
            }else out.kind=BLOCKED;
        }
        lastDrag=drag;lastKey=key;copy(out,lastTarget);
        return true;
    }
    private static void copy(Target from,Target to){to.kind=from.kind;to.page=from.page;to.x=from.x;to.y=from.y;to.spanX=from.spanX;to.spanY=from.spanY;to.over=from.over;}
    /** Shows where a drop would land; true when that is a new footprint or folder target, false when unchanged or cleared. */
    boolean highlight(Target t){
        Page v=currentPage();if(v==null)return false;
        if(t==null||t.kind==NONE||t.kind==SAME){v.clearHighlight();return false;}
        return v.setHighlight(t.x,t.y,t.spanX,t.spanY,t.kind==FREE?Page.FREE:t.kind==BLOCKED?Page.BLOCKED:Page.TARGET);
    }
    void clearHighlight(){if(strip!=null)for(int i=0;i<strip.getChildCount();i++){View v=strip.getChildAt(i);if(v instanceof Page)((Page)v).clearHighlight();}}
    /** Applies a drop; false leaves Home, the Drawer and the Dock as they were. */
    boolean drop(DockDrag drag,Target t){
        if(grid==null||t==null||t.kind==NONE)return false;
        if(t.kind==SAME)return true;
        if(t.kind==BLOCKED){toast(Lang.t("Tidak muat di sini"));return false;}
        HomeGrid.Item item=drag.homeItem;String key=draggedApp(drag);
        boolean fromDock=item==null&&!drag.fromDrawer&&activity.homeDock.indexOf(drag.key)>=0,ok=false;
        if(t.kind==MERGE&&key!=null)ok=grid.merge(t.over,key,"home:"+UUID.randomUUID(),folderName(t.over.key,key))!=null;
        else if(t.kind==JOIN&&key!=null)ok=grid.addToFolder(t.over,key);
        else if(t.kind==FREE&&item!=null)ok=grid.move(item,t.page,t.x,t.y);
        // These check the cell and the budget before an app leaves its folder or a Dock folder's apps leave Home.
        else if(t.kind==FREE&&key!=null)ok=grid.placeApp(key,t.page,t.x,t.y);
        else if(t.kind==FREE){
            DockModel.Folder folder=activity.homeDock.folder(drag.key);
            if(folder!=null){HomeGrid.Item f=HomeGrid.folder("home:"+UUID.randomUUID(),folder.name,folder.apps);ok=grid.placeFolder(f,t.page,t.x,t.y);}
        }
        if(!ok){toast(Lang.t("Tidak muat di sini"));return false;}
        if(fromDock){activity.homeDock.remove(drag.key);activity.dockBar.dockChanged();}
        save();refresh();return true;
    }
    /** A Home icon dropped on the Dock leaves Home. */
    void droppedOnDock(HomeGrid.Item item){if(onGrid(item)){grid.remove(item);if(!editing)compact();save();refresh();}}
    /** A drop during a page flip lands on the page the flip goes to. */
    void settleNow(){if(settling&&strip!=null){strip.animate().cancel();finishSettle(settleTarget);}}
    private String folderName(String a,String b){
        App x=activity.find(a),y=activity.find(b);
        if(x!=null&&y!=null){int c=activity.categoryOf(x);if(c==activity.categoryOf(y)&&c!=AppCategories.OTHER)return AppCategories.label(c);}
        return "Folder";
    }
    /** Edge hover while dragging: the next or previous page, adding one after the last up to the limit. True when it flipped. */
    boolean flip(int side){
        if(grid==null||strip==null||swiping||settling)return false;
        int target=page+side;
        if(target<0||target>=grid.pages()&&grid.addPage()<0)return false;
        clearHighlight();showPage(target,true);updateDots();
        return true;
    }
    void dragStarted(HomeGrid.Item item){
        dragging=true;
        // The drag takes the touch, so the tile never hears its release; the same view moves to the new cell.
        if(item!=null){View v=viewOf(item);if(v!=null){v.setPressed(false);v.setAlpha(.3f);dimmed=v;}}
        applyEditUi();
    }
    void dragEnded(){
        dragging=false;lastDrag=null;lastKey=Integer.MIN_VALUE;
        if(dimmed!=null){dimmed.setAlpha(1f);dimmed=null;}
        clearHighlight();
        // Edit mode keeps empty pages until it ends, like every other edit.
        if(!editing&&compact())save();
        refresh();applyEditUi();
    }
    private View viewOf(HomeGrid.Item item){
        if(strip==null)return null;
        for(int i=0;i<strip.getChildCount();i++){
            View v=strip.getChildAt(i);if(!(v instanceof Page))continue;Page p=(Page)v;
            for(int j=0;j<p.getChildCount();j++)if(((Cell)p.getChildAt(j).getLayoutParams()).item==item)return p.getChildAt(j);
        }
        return null;
    }

    // Accessibility: every item can move a page and leave Home; the page can enter edit mode.
    private HomeGrid.Item itemOf(View host){
        View v=host;
        while(v!=null&&!(v.getParent() instanceof Page))v=v.getParent() instanceof View?(View)v.getParent():null;
        return v==null||!(v.getLayoutParams() instanceof Cell)?null:((Cell)v.getLayoutParams()).item;
    }
    private final View.AccessibilityDelegate itemActions=new View.AccessibilityDelegate(){
        @Override public void onInitializeAccessibilityNodeInfo(View host,AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(host,info);HomeGrid.Item item=itemOf(host);
            if(item==null||!onGrid(item))return;
            if(grid.canNudge(item,-1,0))info.addAction(new AccessibilityAction(R.id.action_home_left,Lang.t("Geser ke kiri")));
            if(grid.canNudge(item,1,0))info.addAction(new AccessibilityAction(R.id.action_home_right,Lang.t("Geser ke kanan")));
            if(grid.canNudge(item,0,-1))info.addAction(new AccessibilityAction(R.id.action_home_up,Lang.t("Geser ke atas")));
            if(grid.canNudge(item,0,1))info.addAction(new AccessibilityAction(R.id.action_home_down,Lang.t("Geser ke bawah")));
            if(item.page()+1<HomeGrid.MAX_PAGES)info.addAction(new AccessibilityAction(R.id.action_home_next_page,Lang.t("Pindah ke halaman berikutnya")));
            if(item.page()>0)info.addAction(new AccessibilityAction(R.id.action_home_previous_page,Lang.t("Pindah ke halaman sebelumnya")));
            if(item.kind==HomeGrid.APP&&!missing(item))info.addAction(new AccessibilityAction(R.id.action_home_folder,Lang.t("Masukkan ke folder Home")));
            info.addAction(new AccessibilityAction(R.id.action_home_remove,Lang.t("Hapus dari Home")));
            int[] lim=item.resizable()?limits(item):null;
            if(lim!=null){
                if(item.spanX()<lim[1]&&grid.canResize(item,item.spanX()+1,item.spanY()))info.addAction(new AccessibilityAction(R.id.action_home_wider,Lang.t("Lebarkan")));
                if(item.spanX()>lim[0]&&grid.canResize(item,item.spanX()-1,item.spanY()))info.addAction(new AccessibilityAction(R.id.action_home_narrower,Lang.t("Sempitkan")));
                if(item.spanY()<lim[3]&&grid.canResize(item,item.spanX(),item.spanY()+1))info.addAction(new AccessibilityAction(R.id.action_home_taller,Lang.t("Tinggikan")));
                if(item.spanY()>lim[2]&&grid.canResize(item,item.spanX(),item.spanY()-1))info.addAction(new AccessibilityAction(R.id.action_home_shorter,Lang.t("Pendekkan")));
            }
        }
        @Override public boolean performAccessibilityAction(View host,int action,Bundle args){
            HomeGrid.Item item=itemOf(host);
            if(item!=null&&onGrid(item)){
                int sx=action==R.id.action_home_left?-1:action==R.id.action_home_right?1:0,sy=action==R.id.action_home_up?-1:action==R.id.action_home_down?1:0;
                if(sx!=0||sy!=0){
                    if(grid.nudge(item,sx,sy)){save();refresh();toast(Lang.f("Baris %d, kolom %d",item.y()+1,item.x()+1));}
                    else toast(Lang.t("Tidak bisa digeser ke sana"));
                    return true;
                }
                if(action==R.id.action_home_next_page||action==R.id.action_home_previous_page){movePage(item,item.page()+(action==R.id.action_home_next_page?1:-1));return true;}
                if(action==R.id.action_home_folder){chooseHomeFolder(item);return true;}
                if(action==R.id.action_home_remove){if(item.kind==HomeGrid.APP)removeFromHome(item.key);else confirmRemove(item);return true;}
                int dx=action==R.id.action_home_wider?1:action==R.id.action_home_narrower?-1:0,dy=action==R.id.action_home_taller?1:action==R.id.action_home_shorter?-1:0;
                if(dx!=0||dy!=0){
                    if(grid.resize(item,item.spanX()+dx,item.spanY()+dy)){save();relayout(item);finishResize(item);toast(Lang.f("Lebar %d, tinggi %d",item.spanX(),item.spanY()));}
                    else toast(Lang.t("Tidak muat"));
                    return true;
                }
            }
            return super.performAccessibilityAction(host,action,args);
        }
    };
    private final View.AccessibilityDelegate pageActions=new View.AccessibilityDelegate(){
        @Override public void onInitializeAccessibilityNodeInfo(View host,AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(host,info);
            if(!editing())info.addAction(new AccessibilityAction(R.id.action_home_edit,"Edit Home"));
        }
        @Override public boolean performAccessibilityAction(View host,int action,Bundle args){
            if(action==R.id.action_home_edit){enterEdit();return true;}
            return super.performAccessibilityAction(host,action,args);
        }
    };
    private void movePage(HomeGrid.Item item,int target){
        if(target<0||target>=HomeGrid.MAX_PAGES)return;
        boolean added=target>=grid.pages();
        if(added&&grid.addPage()<0)return;
        // Only the page added for this move goes again; edit mode keeps its other empty pages.
        if(!grid.moveToPage(item,target)){if(added&&!editing)compact();toast(Lang.f("Halaman %d penuh",target+1));return;}
        if(!editing)grid.dropEmptyPages();
        save();page=item.page();refresh();toast(Lang.f("Dipindah ke halaman %d",item.page()+1));
    }
    /** TalkBack's way into a Home folder: an existing one, or a new one in the icon's cell. */
    private void chooseHomeFolder(HomeGrid.Item icon){
        App app=visibleApp(icon.key);
        if(app==null||!onGrid(icon))return;
        ArrayList<HomeGrid.Item> folders=new ArrayList<>();
        for(HomeGrid.Item i:grid.items())if(i.kind==HomeGrid.FOLDER)folders.add(i);
        if(folders.isEmpty()){newHomeFolder(icon,app);return;}
        LinearLayout body=vertical();body.addView(text(Lang.t("Masukkan ke folder Home"),20,WHITE,true),lp(MATCH,WRAP));gap(body,10);
        sheetRow(body,R.drawable.ic_plus,Lang.t("Folder baru"),()->newHomeFolder(icon,app));body.addView(divider(),lp(MATCH,1));
        for(HomeGrid.Item f:folders){int count=visibleApps(f.apps()).size();sheetRow(body,R.drawable.ic_folder,f.name()+" · "+Lang.n(count,"%d aplikasi"),()->{
            if(!onGrid(f)||!onGrid(icon))return;
            if(!grid.addToFolder(f,icon.key)){toast(Lang.t("Folder penuh."));return;}
            if(!editing)compact();
            save();refresh();toast(Lang.f("Masuk ke %s",f.name()));
        });}
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);sheet(Lang.t("Masukkan ke folder Home"),scroll,false);
    }
    private void newHomeFolder(HomeGrid.Item icon,App app){
        int category=activity.categoryOf(app);
        activity.folderSheets.pickApps(Lang.t("Folder baru"),Lang.t("Buat"),category==AppCategories.OTHER?"Folder":AppCategories.label(category),Collections.singletonList(icon.key),HomeGrid.MAX_FOLDER,(name,keys)->{
            if(!onGrid(icon))return;
            HomeGrid.Item f=grid.makeFolder(icon,"home:"+UUID.randomUUID(),name,keys);
            if(f==null){toast(Lang.t("Folder tidak dapat dibuat"));return;}
            if(!editing)compact();
            save();refresh();toast(Lang.f("Folder %s dibuat",f.name()));
        });
    }

    // Rendering
    /** Brings a page's views in line with the grid: unchanged items keep their views, moved ones only relayout. */
    private void fill(Page v){
        if(grid==null)return;
        List<HomeGrid.Item> items=grid.items(v.index);
        for(int i=v.getChildCount()-1;i>=0;i--){
            View child=v.getChildAt(i);Cell cell=(Cell)child.getLayoutParams();
            if(!items.contains(cell.item)||!cell.signature.equals(signature(cell.item))){if(child==dimmed)dimmed=null;v.removeViewAt(i);activity.appIcons.releaseTileRequests(child);}
        }
        boolean moved=false;
        for(HomeGrid.Item item:items){
            View existing=null;
            for(int i=0;i<v.getChildCount();i++)if(((Cell)v.getChildAt(i).getLayoutParams()).item==item){existing=v.getChildAt(i);break;}
            if(existing==null){
                View view=itemView(item);if(view==null)continue;
                Cell cell=new Cell();cell.item=item;cell.signature=signature(item);place(cell,item);v.addView(view,cell);describe(view,item);
            }else{
                Cell cell=(Cell)existing.getLayoutParams();
                if(cell.x!=item.x()||cell.y!=item.y()||cell.spanX!=item.spanX()||cell.spanY!=item.spanY()){place(cell,item);describe(existing,item);moved=true;}
            }
        }
        if(moved)v.requestLayout();
        v.setContentDescription(Lang.f("Home, halaman %d dari %d",v.index+1,grid.pages())+(editing()?Lang.t(", mode edit"):""));
        marks(v);
    }
    private void place(Cell cell,HomeGrid.Item item){
        cell.x=item.x();cell.y=item.y();cell.spanX=item.spanX();cell.spanY=item.spanY();cell.inset=item.resizable()?dp(4):0;
    }
    /** What an item's view shows; a different signature rebuilds the view. Position is not part of it. */
    private String signature(HomeGrid.Item item){
        if(item==null)return "";
        StringBuilder b=new StringBuilder().append(item.kind);
        switch(item.kind){
            case HomeGrid.APP:appPart(b,item.key);break;
            case HomeGrid.FOLDER:b.append(item.name());for(String key:item.apps())appPart(b,key);break;
            case HomeGrid.WIDGET:b.append(item.widgetId).append(widgetViews.containsKey(item.widgetId));break;
            case HomeGrid.CLOCK:b.append(activity.homeScreen.clockStyle()).append(activity.clockGlass).append(activity.themeMode).append(':').append(LauncherPalette.colorsVersion(activity.themeMode)).append(activity.decor());break;
            default:b.append(item.spanX()).append(activity.recordHistory);for(App a:recentApps(item.spanX()))b.append('|').append(a.key()).append(a.label).append(a.stub()?"~":"");
        }
        return b.toString();
    }
    private void appPart(StringBuilder b,String key){App a=visibleApp(key);b.append('|').append(key).append(':').append(a==null?"-":a.stub()?a.label+"~":a.label);}
    private App visibleApp(String key){App a=activity.find(key);return a==null||activity.hidden.contains(key)?null:a;}
    private ArrayList<App> visibleApps(List<String> keys){ArrayList<App> list=new ArrayList<>();for(String k:keys){App a=visibleApp(k);if(a!=null)list.add(a);}return list;}
    private ArrayList<App> recentApps(int count){
        ArrayList<App> list=new ArrayList<>();
        for(String key:activity.recent){if(list.size()>=count)break;App a=visibleApp(key);if(a!=null)list.add(a);}
        return list;
    }
    /** The item's view; null while the catalog loads for an app or folder that does not resolve yet. */
    private View itemView(HomeGrid.Item item){
        switch(item.kind){
            case HomeGrid.APP:{App a=visibleApp(item.key);return a!=null?appCell(a,item):activity.appsLoaded?missingCell(item):null;}
            case HomeGrid.FOLDER:{ArrayList<App> members=visibleApps(item.apps());return !members.isEmpty()?folderCell(item,members):activity.appsLoaded?missingCell(item):null;}
            case HomeGrid.WIDGET:return widgetCell(item);
            case HomeGrid.CLOCK:return clockCell(item);
            default:return recentsCell(item);
        }
    }
    private HomePages.IconCell tileCell(Tile t){
        HomePages.IconCell cell=new HomePages.IconCell(activity,activity.showLabels,52,(icon,width)->{ViewGroup.LayoutParams p=t.icon.getLayoutParams();p.width=icon;p.height=icon;});
        cell.addView(t.view,new FrameLayout.LayoutParams(MATCH,MATCH));return cell;
    }
    /** Edit mode moves and arranges; an app tap there does nothing, so Home never stays in edit mode behind an app. */
    private void open(App a,View source){if(!editing())activity.launch(a,source);}
    private View appCell(App a,HomeGrid.Item item){
        Tile t=activity.appIcons.createTile(true);activity.appIcons.bindTile(t,a);
        press(t.view,()->open(a,t.view));
        longPress(t.view,v->hold(item,t.view));
        return tileCell(t);
    }
    /**
     * An app that no longer opens, or a folder whose apps all went: a "?" tile like the Dock's, held and moved like any icon,
     * whose tap opens Ganti aplikasi and Hapus dari Home.
     */
    private View missingCell(HomeGrid.Item item){
        LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(2),dp(4),dp(2),dp(3));
        TextView mark=text("?",22,MUTE,true);mark.setGravity(Gravity.CENTER);mark.setBackground(rounded(card(),R_MD));mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(mark,lp(52,52));
        TextView title=text(Lang.t("Tidak tersedia"),12,MUTE,false);title.setGravity(Gravity.CENTER);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);title.setPadding(dp(1),dp(7),dp(1),0);title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if(!activity.showLabels)title.setVisibility(View.GONE);
        tile.addView(title,lp(MATCH,WRAP));pressScale(tile);
        press(tile,()->missingMenu(item));longPress(tile,v->hold(item,mark));
        HomePages.IconCell cell=new HomePages.IconCell(activity,activity.showLabels,52,(icon,width)->{ViewGroup.LayoutParams p=mark.getLayoutParams();p.width=icon;p.height=icon;});
        cell.addView(tile,new FrameLayout.LayoutParams(MATCH,MATCH));
        return cell;
    }
    /** Drawer folder style: a plate (a planet with Kosmik decorations) with four minis and the name below. */
    private View folderCell(HomeGrid.Item item,ArrayList<App> members){
        LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(2),dp(4),dp(2),dp(3));
        LinearLayout plate=vertical();plate.setGravity(Gravity.CENTER);
        if(cosmicDecor()){plate.setBackground(planet(false,true));plate.setForeground(planet(true,true));}else plate.setBackground(rounded(folderPlate(),18));
        ImageView[] minis=new ImageView[4];
        for(int row=0;row<2;row++){
            LinearLayout pair=horizontal();pair.setGravity(Gravity.CENTER);
            for(int col=0;col<2;col++){
                int n=row*2+col;ImageView image=new ImageView(activity);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                if(activity.themeMode==LauncherPalette.MONO&&activity.monoIcons)image.setColorFilter(GRAYSCALE);
                minis[n]=image;LinearLayout.LayoutParams ip=lp(20,20);ip.setMargins(dp(1),dp(1),dp(1),dp(1));
                if(n==3&&members.size()>4){FrameLayout last=new FrameLayout(activity);last.addView(image,new FrameLayout.LayoutParams(MATCH,MATCH));TextView more=text("+"+(members.size()-3),10,WHITE,true);more.setGravity(Gravity.CENTER);last.addView(more,new FrameLayout.LayoutParams(MATCH,MATCH));pair.addView(last,ip);}
                else pair.addView(image,ip);
                if(n<members.size()&&!(n==3&&members.size()>4))activity.appIcons.bindIcon(image,members.get(n));
            }
            plate.addView(pair,lp(WRAP,WRAP));
        }
        tile.addView(plate,lp(52,52));
        TextView title=text(item.name(),12,WHITE,false);title.setGravity(Gravity.CENTER);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);title.setPadding(dp(1),dp(7),dp(1),0);
        if(!activity.showLabels)title.setVisibility(View.GONE);
        tile.addView(title,lp(MATCH,WRAP));pressScale(tile);
        press(tile,()->openFolder(item,plate));longPress(tile,v->hold(item,plate));
        final float density=activity.getResources().getDisplayMetrics().density;
        HomePages.IconCell cell=new HomePages.IconCell(activity,activity.showLabels,52,(icon,width)->{
            int iconDp=Math.round(icon/density),miniDp=cosmicDecor()?KosmosShapes.miniIcon(iconDp):Math.max(10,(iconDp-12)/2);
            ViewGroup.LayoutParams p=plate.getLayoutParams();p.height=icon;p.width=cosmicDecor()?dp(KosmosShapes.planetWidth(iconDp,Math.round(width/density)-4)):icon;
            for(ImageView m:minis){View box=m.getParent() instanceof FrameLayout?(View)m.getParent():m;ViewGroup.LayoutParams mp=box.getLayoutParams();mp.width=dp(miniDp);mp.height=dp(miniDp);}
        });
        cell.addView(tile,new FrameLayout.LayoutParams(MATCH,MATCH));
        return cell;
    }
    /**
     * Widgets, the clock and recents sit in a Hold: a long press holds the block, and edit mode adds an outline, resize
     * handles at the right and bottom edges for the axes the block may grow on, and a menu button.
     */
    private HomePages.Hold blockCell(HomeGrid.Item item,View content){
        HomePages.Hold box=new HomePages.Hold(activity);
        box.addView(content,new FrameLayout.LayoutParams(MATCH,MATCH));
        // Like a long click, the hold vibrates only when it is taken; TalkBack's long click below goes through longPress.
        box.onHold=()->{if(hold(item,box))haptic(box,Haptics.LONG_PRESS);};longPress(box,v->{itemMenu(item,box);return true;});
        GradientDrawable outline=rounded(android.graphics.Color.TRANSPARENT,R_LG);outline.setStroke(Math.max(1,dp(1.5f)),accent(),dp(6),dp(4));
        ArrayList<View> handles=new ArrayList<>();int[] lim=limits(item);
        if(lim==null||lim[0]<lim[1]){View right=handle(item,true);box.addView(right,new FrameLayout.LayoutParams(dp(32),dp(48),Gravity.END|Gravity.CENTER_VERTICAL));handles.add(right);}
        if(lim==null||lim[2]<lim[3]){View bottom=handle(item,false);box.addView(bottom,new FrameLayout.LayoutParams(dp(48),dp(32),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));handles.add(bottom);}
        FrameLayout menu=iconButton(R.drawable.ic_tune,"Menu "+spokenName(item),primary(),()->blockMenu(item));
        GradientDrawable bubble=new GradientDrawable();bubble.setShape(GradientDrawable.OVAL);bubble.setColor(panel());bubble.setStroke(Math.max(1,dp(1)),accent());menu.setBackground(bubble);
        box.addView(menu,new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.TOP|Gravity.END));
        box.setOverlays(outline,handles.toArray(new View[0]),menu);box.setEditing(editing());
        return box;
    }
    /** A resize handle owns the current touch: Gestures never lets it go to the system's back swipe early. */
    boolean resizeTouch(){return resizing!=null;}
    /** A resize handle: dragging it snaps the span to whole cells; HomeGrid.resize decides what fits. */
    private View handle(HomeGrid.Item item,boolean horizontal){
        FrameLayout touch=new FrameLayout(activity);View pill=new View(activity);pill.setBackground(rounded(accent(),3));
        touch.addView(pill,new FrameLayout.LayoutParams(horizontal?dp(6):dp(28),horizontal?dp(28):dp(6),Gravity.CENTER));
        touch.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        final float[] down=new float[1];final int[] range=new int[3];
        touch.setOnTouchListener((v,e)->{
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:{
                    int[] lim=onGrid(item)&&editing()?limits(item):null;
                    if(lim==null||currentPage()==null)return false;
                    down[0]=horizontal?e.getRawX():e.getRawY();range[0]=horizontal?item.spanX():item.spanY();range[1]=horizontal?lim[0]:lim[2];range[2]=horizontal?lim[1]:lim[3];
                    if(v.getParent()!=null)v.getParent().requestDisallowInterceptTouchEvent(true);
                    resizing=item;return true;
                }
                case MotionEvent.ACTION_MOVE:{
                    Page p=currentPage();
                    if(resizing!=item||p==null||!onGrid(item))return true;
                    float cell=horizontal?p.areaWidth()/(float)grid.columns():p.areaHeight()/(float)grid.rows();
                    int want=HomeGridLayout.resizeSpan(range[0],(horizontal?e.getRawX():e.getRawY())-down[0],cell,range[1],range[2]),now=horizontal?item.spanX():item.spanY();
                    // A fast drag may skip cells: take the largest step toward the finger that still fits.
                    for(int n=want;n!=now;n+=want>now?-1:1){
                        if(grid.resize(item,horizontal?n:item.spanX(),horizontal?item.spanY():n)){relayout(item);haptic(v,Haptics.RESIZE);break;}
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
                    if(resizing==item){resizing=null;save();finishResize(item);}
                    return true;
                default:return true;
            }
        });
        return touch;
    }
    /** {minX,maxX,minY,maxY} spans a block may take; a widget follows its provider's resize mode and limits. */
    private int[] limits(HomeGrid.Item item){
        if(grid==null||!item.resizable())return null;
        int cols=grid.columns(),rows=grid.rows();
        int[] lim=item.kind==HomeGrid.CLOCK?new int[]{2,cols,1,rows}:new int[]{1,cols,1,rows};
        AppWidgetProviderInfo info=item.kind==HomeGrid.WIDGET?providerInfo(item.widgetId):null;
        if(info!=null){
            float density=activity.getResources().getDisplayMetrics().density;float[] cell=cellDp();
            boolean h=(info.resizeMode&AppWidgetProviderInfo.RESIZE_HORIZONTAL)!=0,v=(info.resizeMode&AppWidgetProviderInfo.RESIZE_VERTICAL)!=0;
            int minW=info.minResizeWidth>0&&info.minResizeWidth<=info.minWidth?info.minResizeWidth:info.minWidth,minH=info.minResizeHeight>0&&info.minResizeHeight<=info.minHeight?info.minResizeHeight:info.minHeight;
            int maxW=Build.VERSION.SDK_INT>=31?info.maxResizeWidth:0,maxH=Build.VERSION.SDK_INT>=31?info.maxResizeHeight:0;
            lim[0]=h?HomeGridLayout.span(minW/density,cell[0],cols):item.spanX();lim[1]=h?HomeGridLayout.maxSpan(maxW/density,cell[0],cols):item.spanX();
            lim[2]=v?HomeGridLayout.span(minH/density,cell[1],rows):item.spanY();lim[3]=v?HomeGridLayout.maxSpan(maxH/density,cell[1],rows):item.spanY();
        }
        // The current size always stays allowed, so a block placed outside the range can still be resized back.
        lim[0]=Math.min(lim[0],item.spanX());lim[1]=Math.max(lim[1],item.spanX());lim[2]=Math.min(lim[2],item.spanY());lim[3]=Math.max(lim[3],item.spanY());
        return lim;
    }
    /** The widget's provider, cached per id until the next package change; null when it has none. */
    private AppWidgetProviderInfo providerInfo(int id){
        if(!activity.widgetsReady)return null;
        if(providerGeneration!=activity.iconGeneration){providerGeneration=activity.iconGeneration;providers.clear();widgetLabels.clear();}
        if(providers.containsKey(id))return providers.get(id);
        AppWidgetProviderInfo info;
        try{info=activity.widgetManager.getAppWidgetInfo(id);}catch(RuntimeException e){return null;}
        providers.put(id,info);
        if(info!=null&&info.provider!=null&&android.os.Process.myUserHandle().equals(info.getProfile()))widgetPackages.put(id,info.provider.getPackageName());
        return info;
    }
    /** The package of the widget's provider in this profile, as last known; null when unknown or in another profile. */
    private String widgetPackage(int id){
        if(!widgetPackages.containsKey(id))providerInfo(id);
        return widgetPackages.get(id);
    }
    /** The provider's label for the widget, or null. */
    private String widgetLabel(int id){
        AppWidgetProviderInfo info=providerInfo(id);
        if(info==null)return null;
        if(!widgetLabels.containsKey(id)){
            String label=null;
            try{CharSequence l=info.loadLabel(activity.getPackageManager());if(l!=null&&l.length()>0)label=l.toString();}catch(RuntimeException ignored){}
            widgetLabels.put(id,label);
        }
        return widgetLabels.get(id);
    }
    /** Cell size in dp: measured from the shown page, or estimated from the screen before Home has been laid out. */
    private float[] cellDp(){
        float[] measured=measuredCell();
        if(measured!=null)return measured;
        android.content.res.Configuration c=activity.getResources().getConfiguration();
        return new float[]{HomeGridLayout.estimateCellDp(c.screenWidthDp,32,grid.columns()),HomeGridLayout.estimateCellDp(c.screenHeightDp,330,grid.rows())};
    }
    /** Cell size in dp of a page that has been laid out, or null before the first layout. */
    private float[] measuredCell(){
        if(grid==null)return null;
        float density=activity.getResources().getDisplayMetrics().density;
        for(Page v:pages)if(v!=null&&v.areaWidth()>0&&v.areaHeight()>0)return new float[]{v.areaWidth()/density/grid.columns(),v.areaHeight()/density/grid.rows()};
        return null;
    }
    /** Moves the item's view to its new cells without rebuilding it. */
    private void relayout(HomeGrid.Item item){
        View v=viewOf(item);if(v==null)return;
        place((Cell)v.getLayoutParams(),item);describe(v,item);
        if(v.getParent() instanceof View)((View)v.getParent()).requestLayout();
    }
    /** After a resize: a widget hears its new size once laid out, and recents shows one app per column again. */
    private void finishResize(HomeGrid.Item item){
        View v=viewOf(item);
        if(item.kind==HomeGrid.WIDGET&&v!=null){final int id=item.widgetId;v.post(()->sizeWidget(id,v.getWidth(),v.getHeight()));}
        refresh();
    }
    /** Ubah ukuran: width and height in cells, within what the block allows. */
    private void resizeDialog(HomeGrid.Item item){
        int[] lim=onGrid(item)?limits(item):null;
        if(lim==null)return;
        if(lim[0]==lim[1]&&lim[2]==lim[3]){toast(Lang.t("Ukuran widget ini tidak dapat diubah."));return;}
        final int[] choice={item.spanX(),item.spanY()};
        LinearLayout body=vertical();body.setPadding(dp(24),dp(8),dp(24),0);
        final TextView[] widths=new TextView[lim[1]-lim[0]+1],heights=new TextView[lim[3]-lim[2]+1];
        final Runnable restyle=()->{for(int i=0;i<widths.length;i++)styleSegment(widths[i],choice[0]==lim[0]+i);for(int i=0;i<heights.length;i++)styleSegment(heights[i],choice[1]==lim[2]+i);};
        LinearLayout across=segmentTrack(),down=segmentTrack();
        for(int i=0;i<widths.length;i++){final int n=lim[0]+i;widths[i]=segment(across,String.valueOf(n),()->{choice[0]=n;restyle.run();});widths[i].setContentDescription(Lang.n(n,"Lebar %d kolom"));}
        for(int i=0;i<heights.length;i++){final int n=lim[2]+i;heights[i]=segment(down,String.valueOf(n),()->{choice[1]=n;restyle.run();});heights[i].setContentDescription(Lang.n(n,"Tinggi %d baris"));}
        restyle.run();
        body.addView(text(Lang.t("Lebar (kolom)"),14,MUTE,true));gap(body,8);body.addView(across,lp(MATCH,48));gap(body,16);
        body.addView(text(Lang.t("Tinggi (baris)"),14,MUTE,true));gap(body,8);body.addView(down,lp(MATCH,48));gap(body,8);
        dialog().setTitle(Lang.f("Ukuran %s",blockName(item).toLowerCase(Locale.ROOT))).setView(body).setNegativeButton(Lang.t("Batal"),null).setPositiveButton(Lang.t("Terapkan"),(d,w)->{
            if(!onGrid(item)||choice[0]==item.spanX()&&choice[1]==item.spanY())return;
            if(grid.resize(item,choice[0],choice[1])){save();relayout(item);finishResize(item);}
            else toast(Lang.t("Tidak muat: ada item lain di sebelahnya. Pindahkan dulu atau pilih ukuran lain."));
        }).show();
    }

    // Clock and recents blocks
    boolean hasBlock(int kind){return active()&&model().block(kind)!=null;}
    /** Adds the block (the clock at the top of page 0 when free) or removes it; false when Home has no room. */
    boolean setBlock(int kind,boolean on){
        HomeGrid g=model();HomeGrid.Item current=g.block(kind);
        if(on==(current!=null))return true;
        if(!on){g.remove(current);if(!editing)g.dropEmptyPages();save();activity.invalidateHome();return true;}
        HomeGrid.Item item=kind==HomeGrid.CLOCK?HomeGrid.clock(g.columns(),2):HomeGrid.recents(g.columns(),1);
        if(!(kind==HomeGrid.CLOCK&&g.place(item,0,0,0))&&!g.add(item)){toast(Lang.t("Home penuh. Kosongkan tempat dulu."));return false;}
        save();activity.invalidateHome();toast(kind==HomeGrid.CLOCK?Lang.f("Jam ada di halaman %d",item.page()+1):Lang.f("Terakhir dibuka ada di halaman %d",item.page()+1));
        return true;
    }

    // Widgets in the grid
    /** Opens the widget picker; the bound widget lands in the first free area (Widgets.finishPendingWidget). */
    void pickWidget(){
        if(!activity.widgetsReady){toast(Lang.t("Layanan widget tidak tersedia"));return;}
        activity.widgets.selectWidget();
    }
    /**
     * A newly bound widget: its span comes from the provider's size and the measured cell size, bounded by the grid, and it
     * goes to the current page when there is room. Before Home has been laid out (a configure activity that outlived Dot's
     * process) it waits for the first layout, because an estimate would get the rows wrong.
     */
    void placeWidget(int id){
        HomeGrid g=model();AppWidgetProviderInfo info=providerInfo(id);
        if(info==null){deleteWidgetId(id);toast(Lang.t("Widget tidak terikat."));return;}
        float[] cell=measuredCell();
        if(cell==null&&deferredWidget<0){deferredWidget=id;activity.homeScreen.showHome();return;}
        // A second widget while one still waits takes the estimate rather than replacing the first.
        if(cell==null)cell=cellDp();
        float density=activity.getResources().getDisplayMetrics().density;
        int sx=HomeGridLayout.widgetSpan(Build.VERSION.SDK_INT>=31?info.targetCellWidth:0,Math.round(info.minWidth/density),cell[0],g.columns());
        int sy=HomeGridLayout.widgetSpan(Build.VERSION.SDK_INT>=31?info.targetCellHeight:0,Math.round(info.minHeight/density),cell[1],g.rows());
        HomeGrid.Item item=HomeGrid.widget(id,sx,sy);
        if(item==null||!g.add(item,page)){deleteWidgetId(id);toast(Lang.t("Home penuh. Tidak ada tempat untuk widget ini."));return;}
        save();page=item.page();toast(Lang.f("Widget ditambahkan · halaman %d",item.page()+1));
        activity.homeScreen.showHome();
    }
    private void deleteWidgetId(int id){if(activity.widgetHost!=null&&id!=activity.widgetId)try{activity.widgetHost.deleteAppWidgetId(id);}catch(RuntimeException ignored){}}
    private View widgetCell(HomeGrid.Item item){
        AppWidgetHostView view=hostView(item.widgetId);
        if(view==null){
            // The provider is gone: a small card that can take the widget off Home.
            LinearLayout card=vertical();card.setGravity(Gravity.CENTER);card.setBackground(rounded(card(),R_LG));card.setPadding(dp(8),dp(6),dp(8),dp(6));
            TextView note=text(Lang.t("Widget tidak tersedia"),12,MUTE,false);note.setGravity(Gravity.CENTER);note.setMaxLines(2);note.setEllipsize(TextUtils.TruncateAt.END);card.addView(note,lp(MATCH,WRAP));
            TextView remove=text(Lang.t("Hapus"),13,accent(),true);remove.setGravity(Gravity.CENTER);remove.setPadding(dp(12),0,dp(12),0);remove.setMinHeight(dp(40));remove.setContentDescription(Lang.t("Hapus widget yang tidak tersedia"));press(remove,R_PILL,()->removeItem(item));
            card.addView(remove,lp(WRAP,WRAP));
            return blockCell(item,card);
        }
        ViewParent old=view.getParent();if(old instanceof ViewGroup)((ViewGroup)old).removeView(view);
        view.setBackground(rounded(card(),R_LG));view.setClipToOutline(true);
        HomePages.Hold box=blockCell(item,view);
        final int id=item.widgetId;
        box.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)sizeWidget(id,r-l,b-t);});
        return box;
    }
    private AppWidgetHostView hostView(int id){
        AppWidgetProviderInfo info=providerInfo(id);
        if(info==null)return null;
        AppWidgetHostView view=widgetViews.get(id);
        if(view==null||view.getAppWidgetId()!=id){
            try{view=activity.widgetHost.createView(activity,id,info);}catch(RuntimeException e){android.util.Log.w("DotLauncher","Widget view unavailable",e);return null;}
            widgetViews.put(id,view);
        }
        return view;
    }
    /** Tells the provider the widget's size in dp once it changes. */
    private void sizeWidget(int id,int widthPx,int heightPx){
        float density=activity.getResources().getDisplayMetrics().density;
        int w=Math.round(widthPx/density),h=Math.round(heightPx/density);
        if(w<=0||h<=0||resizing!=null&&resizing.widgetId==id)return;
        long packed=((long)w<<32)|h;Long sent=widgetSizes.get(id);
        if(sent!=null&&sent==packed)return;
        widgetSizes.put(id,packed);
        activity.mainHandler.post(()->{
            if(!activity.widgetsReady||activity.isDestroyed())return;
            // The system broadcasts and stores every update, so a size it already has is not sent again (cold starts, layout switches).
            Bundle current=null;
            try{current=activity.widgetManager.getAppWidgetOptions(id);}catch(RuntimeException ignored){}
            if(hasSize(current,w,h))return;
            Bundle options=new Bundle();
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,w);options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,w);
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,h);options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,h);
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);
            if(Build.VERSION.SDK_INT>=31){ArrayList<android.util.SizeF> sizes=new ArrayList<>();sizes.add(new android.util.SizeF(w,h));options.putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES,sizes);}
            try{activity.widgetManager.updateAppWidgetOptions(id,options);}catch(RuntimeException e){android.util.Log.w("DotLauncher","Widget options not updated",e);}
        });
    }
    /** Whether stored widget options already hold exactly what sizeWidget would send for w by h dp. */
    private static boolean hasSize(Bundle o,int w,int h){
        if(o==null||o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,-1)!=w||o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,-1)!=w
            ||o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,-1)!=h||o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,-1)!=h
            ||o.getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,-1)!=AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)return false;
        if(Build.VERSION.SDK_INT<31)return true;
        ArrayList<android.util.SizeF> sizes=o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
        return sizes!=null&&sizes.size()==1&&new android.util.SizeF(w,h).equals(sizes.get(0));
    }
    private View clockCell(HomeGrid.Item item){
        HomePages.Fit fit=new HomePages.Fit(activity);
        LinearLayout block=activity.homeScreen.clockBlock(activity.homeScreen.clockStyle(),false);
        if(activity.clockGlass)activity.homeScreen.clockGlass(fit);
        else fit.setPadding(dp(4),dp(4),dp(4),dp(4));
        fit.addView(block,new FrameLayout.LayoutParams(MATCH,WRAP));
        return blockCell(item,fit);
    }
    /** One recent app per column of the block; a hint card when there is none yet. */
    private View recentsCell(HomeGrid.Item item){
        LinearLayout row=horizontal();row.setGravity(Gravity.CENTER);
        ArrayList<App> list=recentApps(item.spanX());
        if(list.isEmpty()){
            TextView hint=text(activity.recordHistory?Lang.t("Aplikasi yang dibuka lewat Dot muncul di sini."):Lang.t("Pencatatan riwayat nonaktif. Aktifkan di Aplikasi & data."),13,MUTE,false);
            hint.setGravity(Gravity.CENTER_VERTICAL);hint.setPadding(dp(16),dp(8),dp(16),dp(8));hint.setBackground(rounded(card(),R_MD));
            row.addView(hint,new LinearLayout.LayoutParams(0,MATCH,1));return blockCell(item,row);
        }
        for(int i=0;i<item.spanX();i++){
            if(i>=list.size()){row.addView(new View(activity),new LinearLayout.LayoutParams(0,MATCH,1));continue;}
            App a=list.get(i);Tile t=activity.appIcons.createTile(true);activity.appIcons.bindTile(t,a);
            // A long press on a recent app holds the whole block (its Hold), like any other spot of it.
            press(t.view,()->open(a,t.view));t.view.setLongClickable(false);
            row.addView(tileCell(t),new LinearLayout.LayoutParams(0,MATCH,1));
        }
        return blockCell(item,row);
    }
    /** Spoken position: page, row and column, counted from one; the item's actions come with it. */
    private void describe(View view,HomeGrid.Item item){
        String name;
        switch(item.kind){
            case HomeGrid.APP:{App a=visibleApp(item.key);name=a!=null?a.label:activity.appsLoaded?Lang.t("Aplikasi tidak tersedia"):Lang.t("Aplikasi");break;}
            case HomeGrid.FOLDER:{int n=visibleApps(item.apps()).size();name="Folder "+item.name()+", "+(n==0&&activity.appsLoaded?Lang.t("aplikasinya tidak tersedia"):Lang.n(n,"%d aplikasi"));break;}
            default:name=spokenName(item);
        }
        String where=Lang.f(", halaman %d, baris %d, kolom %d",item.page()+1,item.y()+1,item.x()+1)+(item.resizable()?Lang.f(", lebar %d, tinggi %d",item.spanX(),item.spanY()):"");
        View target=view instanceof HomePages.IconCell&&((ViewGroup)view).getChildCount()>0?((ViewGroup)view).getChildAt(0):view;
        target.setContentDescription(name+where);target.setAccessibilityDelegate(itemActions);
    }
}
