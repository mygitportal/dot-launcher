package id.dot.launcher;

import android.app.*;
import android.app.role.RoleManager;
import android.appwidget.*;
import android.graphics.Rect;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Bitmap;
import java.lang.ref.WeakReference;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import static id.dot.launcher.Ui.GREEN;
import static id.dot.launcher.Ui.INK;
import static id.dot.launcher.Ui.MATCH;
import static id.dot.launcher.Ui.MUTE;
import static id.dot.launcher.Ui.WHITE;
import static id.dot.launcher.Ui.WRAP;
import id.dot.launcher.AppIcons.Tile;
import id.dot.launcher.DockBar.DockDrag;
import id.dot.launcher.DrawerScreen.AppAdapter;

public class MainActivity extends Activity {
    // Launcher parts. Shared state stays in this activity; each part reads it through its activity field.
    final Ui ui=new Ui(this);
    final BackupFiles backupFiles=new BackupFiles(this);
    final Wallpapers wallpapers=new Wallpapers(this);
    final Widgets widgets=new Widgets(this);
    final AppIcons appIcons=new AppIcons(this);
    final AppCatalog catalog=new AppCatalog(this);
    final SettingsScreen settingsScreen=new SettingsScreen(this);
    final ThemePackSettings themePacks=new ThemePackSettings(this);
    final PhotoPalette photoPalette=new PhotoPalette(this);
    final LookPreviews lookPreviews=new LookPreviews(this);
    final FolderSheets folderSheets=new FolderSheets(this);
    final DockBar dockBar=new DockBar(this);
    final DrawerScreen drawerScreen=new DrawerScreen(this);
    final HomeScreen homeScreen=new HomeScreen(this);
    final HomeGridScreen gridHome=new HomeGridScreen(this);
    final HomeGridDrag homeDrag=new HomeGridDrag(this);
    final Gestures gestures=new Gestures(this);
    final Diagnostics diagnostics=new Diagnostics(this);
    final AppActions appActions=new AppActions(this);
    /** The Drawer search's search key and TalkBack summary. */
    final DrawerSearch drawerSearch=new DrawerSearch(this);
    /** Apps with a Dual Apps clone open without HyperOS's chooser where it can (DualLaunch). */
    final DualApps dualApps=new DualApps(this);final ColdStart coldStart=new ColdStart(this);
    /** Swipe turun buka notifikasi: opens the notification panel from Home. */
    final NotificationShade shade=new NotificationShade(this);
    LinearLayout root, screen, dock, pins, recentRow, homeRoot, drawerRoot;
    FrameLayout screenHost;
    String lastFavoriteRender="",lastRecentRender="",lastDockRender="";
    final DockModel homeDock=new DockModel();boolean dockInitialized,dockLabels=false,dockLeft=false,dockEdit=false,dockSecondary=false,dockVertical;
    int requestedDockSlots=DockLayout.DEFAULT,dockIconSize=52;
    final HashMap<String,String> dockSwipeActions=new HashMap<>();App dockSwipeTarget;
    final HashSet<String> updatingPackages=new HashSet<>();
    final ArrayList<View> dockSlotViews=new ArrayList<>(DockModel.SIZE);
    App heldDrawerApp;String heldDockEntry;View heldDrawerSource;boolean drawerTouchDown,homeDockTouchDown,dragAttempted;
    /** Grid Home item held by a long press, and whether the current touch started on the grid. */
    HomeGrid.Item heldHomeItem;boolean homeGridTouchDown;
    DockDrag activeDockDrag;int highlightedDockSlot=-1;
    boolean drawerDataDirty=true;
    volatile boolean visible=false;
    boolean returnHomeOnResume=false, defaultHomeKnown=false, defaultHome=false;
    volatile int workEpoch;
    boolean extraSaver=false,systemSaver=false;
    int abortedScans=0;
    long backgroundIconCancelled=0;
    final java.util.concurrent.atomic.AtomicLong iconDecodes=new java.util.concurrent.atomic.AtomicLong();
    final Runnable retryIconLoads=()->{if(visible&&!this.startupFailed&&!isDestroyed()){appIcons.resumeVisibleIcons(root);appIcons.resumeSheetIcons();}};
    long lastScanMillis=0; int memoryTrims=0,scanFailures=0;
    private long prefsResetEpoch;
    final Runnable delayedScan=()->{if(visible)catalog.refreshApps();};
    int homeBuilds=0, drawerBuilds=0, appScans=0, lastSurface=-1;
    long iconHits=0,iconMisses=0,iconCancelled=0,iconRetained=0;
    final Handler mainHandler=new Handler(Looper.getMainLooper());
    ScrollView homeScroll,settingsScroll;
    boolean reduceMotion, gestureCandidate, gestureDragging, consumeGesture, verticalCandidate, tabCandidate, tabDragging, pageCandidate, pageDragging;
    /** HomeGridScreen.KLASIK or GRID (pref home_layout). */
    int homeLayout=HomeGridScreen.GRID;
    boolean showShortcuts=true,showRecents=true,monoIcons=true,homeSearchEnabled=true,drawerSearchEnabled=true;
    /** Tampilkan Dual Apps (pref show_dual_apps): app lists (Drawer, folder pickers) show additional profiles' apps. Off still resolves them, so the ones in the Dock, folders and Home keep working. */
    boolean showDualApps=true;
    /** Swipe turun buka notifikasi (pref notification_swipe): off until chosen, so Home behaves as before the setting. */
    boolean notificationSwipe=false;
    boolean showClock=true,drawerLabels=true,recordHistory=true;int savedClockStyle=-1;
    int drawerIconMode=LauncherOptions.NORMAL;
    int drawerAccess=DrawerAccess.BOTH;
    int themeMode=LauncherPalette.MIDNIGHT,tabDirection;
    final DrawerTabs tabPositions=new DrawerTabs();
    final android.view.animation.Interpolator motionEase=new android.view.animation.PathInterpolator(.20f,.78f,.20f,1f);
    int motionTransitions=0, motionSettles=0, gestureOpens=0,gestureCloses=0,tabSwipes=0;
    final LinkedHashSet<String> recent=new LinkedHashSet<>();
    final LinkedHashSet<String> hidden=new LinkedHashSet<>();
    Widgets.Host widgetHost; AppWidgetManager widgetManager;
    int widgetId=-1,pendingWidgetId=-1,widgetHeight=140;
    static final int REQ_WIDGET_BIND=71,REQ_WIDGET_CONFIG=72,HOST_ID=181;
    boolean widgetsReady=false;
    int widgetPickerRequest; Dialog widgetPickerDialog;
    final ArrayList<TextView> filterChips=new ArrayList<>();
    final ArrayList<Integer> filterIds=new ArrayList<>();
    int drawerFilter=0, drawerTabMask=DrawerTabs.DEFAULT_MASK,selectedCategory=AppCategories.ALL,settingsPage=0;
    TextView categoryPicker;
    final HashMap<String,Integer> categoryOverrides=new HashMap<>();
    final LaunchStats launchStats=new LaunchStats();private LauncherApps launcherService;int visibleProfileCount=1,additionalProfileApps=0,profileFailures=0;
    private boolean profileCallbackRegistered;
    boolean settingsOpen=false, settingsFromDrawer=false;
    EditText search;LinearLayout searchShell;View searchGap;
    GridView grid;FrameLayout drawerPage;TextView emptyState,jumpButton;ScrollRail scrollRail;boolean drawerScrolling;
    TextView resultCount;
    AppAdapter adapter;
    final DrawerFolders drawerFolders=new DrawerFolders();
    final ArrayList<DrawerFolders.Folder> folderTiles=new ArrayList<>();String folderSignature="";
    final ArrayList<App> apps=new ArrayList<>(), filtered=new ArrayList<>();
    final HashMap<String,App> appByKey=new HashMap<>();
    final LinkedHashSet<String> favorites=new LinkedHashSet<>();
    final ExecutorService loader=Executors.newSingleThreadExecutor();
    // Backup and image files may come from slow providers; they must not hold up app scans.
    final ExecutorService documents=Executors.newSingleThreadExecutor();
    static WeakReference<MainActivity> latest;
    final ThreadPoolExecutor iconLoader=new ThreadPoolExecutor(2,2,30,TimeUnit.SECONDS,new LinkedBlockingQueue<Runnable>(96));
    final HashMap<String,Future<?>> pendingLoads=new HashMap<>();
    static final int MIB=1024*1024;
    volatile IconPack iconPack;
    int cacheLimit=24*MIB;
    final android.util.LruCache<String,Bitmap> iconCache=new android.util.LruCache<String,Bitmap>(24*MIB){
        @Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}
    };
    final HashMap<String,ArrayList<WeakReference<ImageView>>> pendingIcons=new HashMap<>();
    boolean appsDirty=true, loadingApps=false, receiverRegistered=false, appsLoaded=false;
    long lastAppScan=0;
    int iconGeneration=0;
    android.content.SharedPreferences prefs;
    boolean drawer=false, showLabels=true, initialized=false, defaultAtRender=false, startupFailed=false;
    int columns=4, loadGeneration=0;
    String lastQuery="";

    @Override public void onCreate(Bundle b){
        super.onCreate(b);Lang.use(getResources().getConfiguration().getLocales().get(0).getLanguage());latest=new WeakReference<>(this);if(b!=null)gridHome.page=b.getInt("home_page",0);
        try { initialize();registerBack();try{LauncherApps svc=launcherApps();if(svc!=null){svc.registerCallback(catalog.profileCallback,mainHandler);profileCallbackRegistered=true;}}catch(RuntimeException ignored){} } catch(RuntimeException|LinkageError ex) { showFailure(ex); }
    }
    /** API 33+: the manifest opts in to OnBackInvokedCallback, so Back arrives through BackNavigation, not onBackPressed. */
    BackNavigation backNavigation;
    /**
     * True while a previewed Back commits: the screen it goes to gets BackNavigation's entrance instead of enterMotion,
     * and the screen switch leaves the card to BackNavigation, which restores it right after.
     */
    boolean backCommit;
    private void registerBack(){
        if(Build.VERSION.SDK_INT<33)return;
        try{backNavigation=BackNavigation.register(this);}catch(RuntimeException|LinkageError e){android.util.Log.w("DotLauncher","Back callback unavailable",e);}
    }
    private void unregisterBack(){BackNavigation back=backNavigation;backNavigation=null;if(back!=null)back.unregister();}
    /** A dialog or sheet opened: the screen's back preview ends now, and a gesture under way no longer navigates. */
    void endBackPreview(){if(backNavigation!=null)backNavigation.interrupt(true);}
    private void initialize(){
        prefs=getSharedPreferences("dot_home", MODE_PRIVATE);
        prefsResetEpoch=prefs.getLong("reset_epoch",0);extraSaver=prefs.getBoolean("extra_saver",false);dualApps.load();showDualApps=prefs.getBoolean("show_dual_apps",true);notificationSwipe=prefs.getBoolean("notification_swipe",false);
        showClock=prefs.getBoolean("show_clock",true);drawerLabels=prefs.getBoolean("drawer_labels",true);recordHistory=prefs.getBoolean("record_history",true);drawerIconMode=LauncherOptions.sizeMode(prefs.getInt("drawer_icon_mode",LauncherOptions.NORMAL));
        // The Drawer search finds apps only: the saved searches of an earlier build and their switch go; no write once gone.
        if(prefs.contains("search_history")||prefs.contains("record_searches"))prefs.edit().remove("search_history").remove("record_searches").apply();
        ActivityManager am=getSystemService(ActivityManager.class);
        if(am!=null){cacheLimit=am.isLowRamDevice()?8*MIB:Math.max(8*MIB,Math.min(32*MIB,(int)Math.min(32L*MIB,(long)am.getMemoryClass()*MIB/8)));iconCache.resize(cacheLimit);}
        iconLoader.allowCoreThreadTimeOut(true);
        showLabels=prefs.getBoolean("labels",true);readLook();photoSaved=wallpapers.photoFile().exists();
        showShortcuts=prefs.getBoolean("show_shortcuts",true);showRecents=prefs.getBoolean("show_recents",true);monoIcons=prefs.getBoolean("mono_icons",true);reduceMotion=prefs.getBoolean("reduce_motion",false);
        drawerAccess=DrawerAccess.sanitize(prefs.getInt("drawer_access",DrawerAccess.BOTH));homeSearchEnabled=prefs.getBoolean("home_search",true);drawerSearchEnabled=prefs.getBoolean("drawer_search",true);
        drawerTabMask=DrawerTabs.sanitize(prefs.getInt("drawer_tabs",DrawerTabs.DEFAULT_MASK));
        selectedCategory=prefs.getInt("selected_category",AppCategories.ALL);if(selectedCategory<AppCategories.ALL||selectedCategory>=AppCategories.COUNT)selectedCategory=AppCategories.ALL;
        try{JSONObject saved=new JSONObject(prefs.getString("category_overrides","{}"));Iterator<String> keys=saved.keys();while(keys.hasNext()){String key=keys.next();int c=saved.optInt(key,-1);if(c>=0&&c<AppCategories.COUNT)categoryOverrides.put(key,c);}}catch(JSONException ignored){}
        columns=prefs.getInt("columns",4)==5?5:4;
        homeLayout=HomeGridScreen.sanitize(prefs.getInt("home_layout",HomeGridScreen.GRID));gridHome.applyOrientation();
        haptics=prefs.getBoolean("haptics",true);
        smoothMotion=prefs.getBoolean("smooth_motion",true);parallaxEnabled=prefs.getBoolean("parallax",true);clockGlass=prefs.getBoolean("clock_glass",false);wallpaperDim=WallpaperPolicy.clampDim(prefs.getInt("wallpaper_dim",WallpaperPolicy.DEFAULT_DIM));wallpaperInDrawer=prefs.getBoolean("wallpaper_drawer",false);String packName=prefs.getString("icon_pack","");iconPack=packName.isEmpty()?null:new IconPack(this,packName);
        initialized=prefs.getBoolean("fav_initialized",false);
        try{JSONArray a=new JSONArray(prefs.getString("favorites","[]"));for(int i=0;i<a.length()&&favorites.size()<8;i++)favorites.add(a.getString(i));}catch(JSONException ignored){}
        try{JSONArray a=new JSONArray(prefs.getString("recent","[]"));for(int i=0;i<a.length()&&recent.size()<12;i++)recent.add(a.getString(i));}catch(JSONException ignored){}
        try{JSONArray a=new JSONArray(prefs.getString("hidden","[]"));for(int i=0;i<a.length();i++)hidden.add(a.getString(i));}catch(JSONException ignored){}
        requestedDockSlots=Math.max(4,Math.min(DockModel.SIZE,prefs.getInt("dock_count",DockLayout.DEFAULT)));dockLabels=prefs.getBoolean("dock_labels",false);dockLeft=prefs.getBoolean("dock_left",false);dockSecondary=prefs.getBoolean("dock_secondary",false);
        dockBar.computeDockLayout();
        try{JSONObject map=new JSONObject(prefs.getString("dock_swipe_actions","{}"));Iterator<String> keys=map.keys();while(keys.hasNext()){String k=keys.next(),v=map.optString(k,"");if(!v.isEmpty())dockSwipeActions.put(k,v);}}catch(JSONException ignored){}
        dockInitialized=prefs.contains("dock_slots");
        if(dockInitialized){try{JSONArray values=new JSONArray(prefs.getString("dock_slots","[]"));String[] keys=new String[DockModel.SIZE];for(int i=0;i<keys.length;i++)keys[i]=values.optString(i,"");homeDock.restore(keys);}catch(JSONException ignored){}}
        else if(initialized){dockBar.initializeDockFromFavorites();}
        try{JSONObject data=new JSONObject(prefs.getString("dock_folders","{}"));Iterator<String> ids=data.keys();while(ids.hasNext()){String id=ids.next();JSONObject entry=data.optJSONObject(id);if(entry==null)continue;JSONArray members=entry.optJSONArray("apps");ArrayList<String> keys=new ArrayList<>();if(members!=null)for(int i=0;i<members.length();i++)keys.add(members.optString(i,""));homeDock.restoreFolder(id,entry.optString("name","Folder"),keys);}}catch(JSONException ignored){}
        homeDock.pruneOrphanFolders();
        try{JSONArray list=new JSONArray(prefs.getString("drawer_folders","[]"));for(int i=0;i<list.length();i++){JSONObject f=list.optJSONObject(i);if(f==null)continue;JSONArray members=f.optJSONArray("apps");if(members!=null)for(int j=0;j<members.length();j++)drawerFolders.add(f.optString("id",""),f.optString("name",""),members.optString(j,""));}}catch(JSONException ignored){}
        widgetId=prefs.getInt("widget_id",-1);pendingWidgetId=prefs.getInt("pending_widget",-1);widgetHeight=Math.min(260,Math.max(96,prefs.getInt("widget_height",140)));
        try{widgetManager=AppWidgetManager.getInstance(this);widgetHost=new Widgets.Host(this,HOST_ID);widgetsReady=widgetManager!=null;}catch(RuntimeException e){android.util.Log.w("DotLauncher","Widget service unavailable",e);}
        // Fully opaque surface: never request wallpaper/translucent backing or a preview snapshot.
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        getWindow().setBackgroundDrawable(new ColorDrawable(INK));
        getWindow().setWindowAnimations(0);
        if(prefs.contains("wallpaper")||prefs.contains("shade"))prefs.edit().remove("wallpaper").remove("shade").apply();
        screenHost=new FrameLayout(this);screenHost.setBackgroundColor(ui.surface());screenHost.setLayoutTransition(null);screenHost.setOnDragListener(dockBar::handleDockDrag);wallpapers.loadWallpaperAsync();

        setContentView(screenHost);
        drawBehindSystemBars();
        coldStart.load();
        homeScreen.showHome();
        // Settings search: the index is built once per process off the main thread; a query typed sooner runs when it is ready.
        SettingsIndex.prepare(()->mainHandler.post(settingsScreen::indexReady));
        IntentFilter changes=new IntentFilter();
        changes.addAction(Intent.ACTION_PACKAGE_ADDED);changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changes.addAction(Intent.ACTION_PACKAGE_CHANGED);changes.addAction(Intent.ACTION_PACKAGE_REPLACED);changes.addDataScheme("package");
        try {
            if(Build.VERSION.SDK_INT>=33)registerReceiver(catalog.packageChanges,changes,Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(catalog.packageChanges,changes);
            receiverRegistered=true;
        }catch(RuntimeException ex){android.util.Log.w("DotLauncher","Package receiver unavailable; resume TTL remains enabled",ex);}
    }
    void showFailure(Throwable ex){
        startupFailed=true;unregisterBack();
        android.util.Log.e("DotLauncher","Launcher failed",ex);
        String message=android.util.Log.getStackTraceString(ex);
        try{getSharedPreferences("dot_home",MODE_PRIVATE).edit().putString("last_error",message).apply();}catch(Exception ignored){}
        ScrollView sc=new ScrollView(this);LinearLayout body=ui.vertical();body.setPadding(ui.dp(24),ui.dp(32),ui.dp(24),ui.dp(24));body.setBackgroundColor(INK);
        body.addView(ui.text(Lang.t("Dot Launcher tidak dapat dimuat"),24,WHITE,true),ui.lp(MATCH,WRAP));ui.gap(body,12);
        body.addView(ui.text(Lang.t("Kirim detail ini untuk perbaikan. Pengaturan launcher bawaan tetap dapat dibuka."),15,MUTE,false),ui.lp(MATCH,WRAP));ui.gap(body,12);
        TextView details=ui.text(message,13,WHITE,false);details.setTextIsSelectable(true);body.addView(details,ui.lp(MATCH,WRAP));ui.gap(body,18);
        body.addView(ui.pill(Lang.t("Salin detail"),INK,GREEN,()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot Launcher error",message));ui.toast(Lang.t("Detail disalin"));}),ui.lp(MATCH,WRAP));ui.gap(body,12);
        body.addView(ui.pill(Lang.t("Pilih launcher sistem"),WHITE,0xFF20283A,()->{try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(Exception e){openSettings();}}),ui.lp(MATCH,WRAP));
        sc.addView(body);if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(true);else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);getWindow().setStatusBarColor(INK);getWindow().setNavigationBarColor(INK);setContentView(sc);
    }
    @Override protected void onResume(){
        super.onResume();if(prefs!=null&&prefs.getLong("reset_epoch",0)!=prefsResetEpoch){if(!startupFailed)dualApps.restore();recreate();return;}if(startupFailed)return;
        try {
            // The display may have changed modes or its mode list while Dot was away: the first touch chooses again.
            refreshChoice.clear();
            visible=true;PowerManager power=getSystemService(PowerManager.class);systemSaver=power!=null&&power.isPowerSaveMode();boolean zoomChanged=wallpapers.refreshParallaxZoom();launchStats.resetGate();mainHandler.removeCallbacks(delayedScan);defaultHomeKnown=false;
            boolean now=isDefault();if(defaultAtRender!=now)appsDirty=true;
            wallpapers.resumeDeferredRefresh();
            if(returnHomeOnResume){returnHomeOnResume=false;homeScreen.showHomeContent();}
            else if(root!=null&&!drawer&&!settingsOpen&&(defaultAtRender!=now||zoomChanged))homeScreen.showHome();
            else if(drawer&&drawerDataDirty)drawerScreen.applyFilter(lastQuery);
            else if(!drawer&&!settingsOpen)homeScreen.renderFavorites();
            appIcons.resumeVisibleIcons(root);catalog.refreshApps();drawerScreen.prebuildDrawer();themePacks.resumeClock();dualApps.resumed();
        }
        catch(RuntimeException|LinkageError ex){showFailure(ex);}
    }
    @Override protected void onStart(){super.onStart();if(widgetsReady)try{widgetHost.startListening();}catch(RuntimeException e){android.util.Log.w("DotLauncher","Widget host cannot listen",e);}}
    @Override protected void onPause(){if(backNavigation!=null)backNavigation.interrupt(true);visible=false;workEpoch++;ui.dismissSheet();mainHandler.removeCallbacks(relaxRefreshRate);applyRefreshRate(0);widgetPickerRequest++;if(widgetPickerDialog!=null)widgetPickerDialog.dismiss();mainHandler.removeCallbacks(delayedScan);mainHandler.removeCallbacks(retryIconLoads);wallpapers.cancelDeferredRefresh();themePacks.stopClock();diagnostics.stopIdleTest(false);if(diagnostics.metricListener!=null)diagnostics.stopFrameCapture(false);appIcons.suspendIconWork();dockBar.clearHeld();dockBar.highlightDock(-1);if(activeDockDrag!=null){dockEdit=false;lastDockRender="";}activeDockDrag=null;gestures.resetGesture();resetMotion(screen);resetMotion(drawerPage);super.onPause();}
    @Override protected void onStop(){visible=false;if(!startupFailed){drawerScreen.resetDrawerSearch();gridHome.leaveEdit();coldStart.save();}mainHandler.removeCallbacks(delayedScan);if(widgetsReady)try{widgetHost.stopListening();}catch(RuntimeException ignored){}super.onStop();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(startupFailed)return;
        if(request==50){defaultHomeKnown=false;homeScreen.showHome();return;}
        if(request==REQ_WALLPAPER){if(result==RESULT_OK&&data!=null&&data.getData()!=null)wallpapers.setWallpaper(data.getData());return;}
        if(request==REQ_BACKUP_SAVE||request==REQ_BACKUP_OPEN){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null){if(request==REQ_BACKUP_SAVE)backupFiles.writeBackup(data.getData());else backupFiles.readBackup(data.getData());}
            return;
        }
        if(request==REQ_WIDGET_BIND||request==REQ_WIDGET_CONFIG){
            if(pendingWidgetId<0)return;
            if(result!=RESULT_OK){widgets.cancelPendingWidget();return;}
            if(request==REQ_WIDGET_BIND)widgets.configurePendingWidget();else widgets.finishPendingWidget();
        }
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(backNavigation!=null)backNavigation.interrupt(true);returnHomeOnResume=false;gestures.resetGesture();ui.dismissSheet();if(dockEdit){dockEdit=false;lastDockRender="";}gridHome.leaveEdit();if(root!=null&&!startupFailed){if(drawer||settingsOpen)homeScreen.showHomeContent();else homeScreen.renderFavorites();}}
    @Override protected void onDestroy(){unregisterBack();if(profileCallbackRegistered)try{LauncherApps svc=getSystemService(LauncherApps.class);if(svc!=null)svc.unregisterCallback(catalog.profileCallback);}catch(RuntimeException ignored){}if(receiverRegistered)try{unregisterReceiver(catalog.packageChanges);}catch(IllegalArgumentException ignored){}mainHandler.removeCallbacks(delayedScan);mainHandler.removeCallbacks(retryIconLoads);wallpapers.cancelDeferredRefresh();diagnostics.stopIdleTest(false);loader.shutdownNow();documents.shutdown();iconLoader.shutdownNow();pendingIcons.clear();pendingLoads.clear();iconCache.evictAll();diagnostics.stopFrameCapture(false);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("home_page",gridHome.page);}
    /** API < 33. With the manifest opt-in, API 33+ sends Back to BackNavigation instead. */
    @Override public void onBackPressed(){backInvoked();}
    /** A Back without a preview, or the commit of one: a touch still down ends first when Back changes something. */
    void backInvoked(){if(!startupFailed&&BackProgress.changesState(backTarget()))gestures.yieldToBack();handleBack();}
    /** Where Back goes now; see BackProgress.target. */
    int backTarget(){return BackProgress.target(startupFailed,activeDockDrag!=null,settingsOpen,settingsPage,settingsFromDrawer,drawer,gridHome.editing(),dockEdit,this::isDefault);}
    /** What onBackPressed did, in the same order; a Back during a drag and drop is now dropped (BackProgress.BUSY). */
    void handleBack(){
        switch(backTarget()){
            case BackProgress.SYSTEM:super.onBackPressed();break;
            case BackProgress.SETTINGS_PAGE:case BackProgress.SETTINGS_TO_DRAWER:case BackProgress.SETTINGS_TO_HOME:settingsScreen.backSettings();break;
            case BackProgress.DRAWER_TO_HOME:homeScreen.showHome();break;
            case BackProgress.EXIT_GRID_EDIT:gridHome.exitEdit();break;
            case BackProgress.EXIT_DOCK_EDIT:dockBar.setDockEdit(false);break;
            case BackProgress.FINISH:finish();break;
            default:break;
        }
    }
    Dialog activeSheet;
    void activateScreen(LinearLayout next,boolean isDrawer){
        if(backNavigation!=null)backNavigation.screenSwitched();
        if(!isDrawer){dockBar.clearHeld();drawerScreen.resetDrawerSearch();}if(isDrawer||rendersSettings)gridHome.leaveEdit();resetMotion(screen);resetMotion(drawerPage);
        drawer=isDrawer;settingsOpen=false;root=next;screen=(LinearLayout)next.getChildAt(0);resetMotion(screen);padHost(lastInsets);
        if(!rendersSettings){themePacks.release();lookPreviews.release();settingsScreen.closed();}
        // Atomic one-surface switch: no crossfade, transparent windows, or simultaneous children.
        if(screenHost.getChildCount()!=1||screenHost.getChildAt(0)!=next){
            // Do not keep downloading/decoding icons for a detached surface.
            if(screenHost.getChildCount()>0)appIcons.releaseTileRequests(screenHost.getChildAt(0));
            mainHandler.removeCallbacks(retryIconLoads);
            screenHost.removeAllViews();
            if(next.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)next.getParent()).removeView(next);
            screenHost.addView(next,new FrameLayout.LayoutParams(MATCH,MATCH));screenHost.requestLayout();
        }
        wallpapers.applyBackdrop(next);
        if(lastSurface!=ui.surface()){lastSurface=ui.surface();getWindow().setBackgroundDrawable(new ColorDrawable(lastSurface));}
        next.setAlpha(1f);next.setVisibility(View.VISIBLE);next.requestFocus();if(visible)appIcons.resumeVisibleIcons(next);
    }
    void setScreen(boolean isDrawer){
        // With a wallpaper, Home (and optionally the Drawer) is transparent over the host's backdrop. Still one attached screen.
        int fill=wallpapers.transparentLayers(isDrawer)?Color.TRANSPARENT:ui.surface();
        LinearLayout next=ui.vertical();next.setFocusableInTouchMode(true);next.setLayoutTransition(null);next.setBackgroundColor(fill);
        LinearLayout layer=ui.vertical();layer.setAlpha(1f);layer.setBackgroundColor(fill);layer.setPadding(ui.dp(18),ui.dp(12),ui.dp(18),ui.dp(10));
        next.addView(layer,new LinearLayout.LayoutParams(MATCH,MATCH));
        // A prebuilt screen is populated while detached; activateScreen attaches it later.
        if(prebuilding){drawer=isDrawer;root=next;screen=layer;return;}
        activateScreen(next,isDrawer);
    }
    void invalidateHome(){gridHome.invalidate();appIcons.releaseTileRequests(pins);appIcons.releaseTileRequests(dock);appIcons.releaseTileRequests(recentRow);homeRoot=null;pins=null;dock=null;recentRow=null;homeScroll=null;lastFavoriteRender="";lastRecentRender="";lastDockRender="";dockSlotViews.clear();}
    void invalidateDrawer(){
        if(grid!=null&&lastQuery.trim().isEmpty())tabPositions.save(drawerFilter,grid.getFirstVisiblePosition());
        appIcons.releaseTileRequests(drawerRoot);resetMotion(drawerPage);drawerRoot=null;drawerDataDirty=true;filterChips.clear();filterIds.clear();categoryPicker=null;scrollRail=null;jumpButton=null;search=null;searchShell=null;searchGap=null;grid=null;drawerPage=null;emptyState=null;adapter=null;resultCount=null;
        drawerSearch.invalidate();
    }
    void invalidateBoth(){invalidateHome();invalidateDrawer();}
    boolean isDefault(){
        if(!defaultHomeKnown){defaultHome=checkDefault();defaultHomeKnown=true;}return defaultHome;
    }
    private boolean checkDefault(){
        try {
            if(Build.VERSION.SDK_INT>=29){RoleManager rm=getSystemService(RoleManager.class);if(rm!=null&&rm.isRoleAvailable(RoleManager.ROLE_HOME))return rm.isRoleHeld(RoleManager.ROLE_HOME);}
            Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri=getPackageManager().resolveActivity(i,PackageManager.MATCH_DEFAULT_ONLY);
            return ri!=null&&ri.activityInfo!=null&&getPackageName().equals(ri.activityInfo.packageName);
        }catch(RuntimeException|LinkageError ex){android.util.Log.w("DotLauncher","Home role check unavailable",ex);return false;}
    }
    void chooseHome(){
        try{
            if(Build.VERSION.SDK_INT>=29){RoleManager rm=getSystemService(RoleManager.class);if(rm!=null&&rm.isRoleAvailable(RoleManager.ROLE_HOME)&&!rm.isRoleHeld(RoleManager.ROLE_HOME)){startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME),50);return;}}
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        }catch(Exception e){openSettings();}
    }
    void openSettings(){try{startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(Exception e){ui.toast(Lang.t("Buka Pengaturan secara manual."));}}
    boolean motionEnabled(){return BatteryPolicy.animations(reduceMotion,extraSaver,systemSaver,android.animation.ValueAnimator.areAnimatorsEnabled());}
    void resetMotion(View layer){if(layer!=null){layer.animate().cancel();if(layer.getAlpha()!=1f)layer.setAlpha(1f);if(layer.getScaleX()!=1f){layer.setScaleX(1f);layer.setScaleY(1f);}if(layer.getTranslationY()!=0)layer.setTranslationY(0);if(layer.getTranslationX()!=0)layer.setTranslationX(0);if(layer==screen)wallpapers.syncParallax();}}
    void settleMotion(){
        if(screen==null)return;
        if(!motionEnabled()){resetMotion(screen);return;}
        if(screen.getTranslationY()!=0){motionSettles++;ui.spring(screen,.82f,450,0).translationY(0).setUpdateListener(parallaxUpdate).start();}
        if(screen.getTranslationY()!=0)diagnostics.transition(TransitionStats.SETTLE,screen.animate().getDuration()); // the spring just started, still at its start
    }
    float releaseSpeed;
    void enterMotion(int direction){
        if(backCommit)return;
        if(!motionEnabled()||screen==null||!visible)return;
        // Translate only the incoming layer, while a single opaque root stays attached.
        resetMotion(screen);screen.setTranslationY(direction*ui.dp(96));screen.setAlpha(0f);
        // Kosmik decorations: the drawer lifts off, rising and coming into focus while the sky drifts behind it.
        boolean launch=direction>0&&ui.cosmicDecor();if(launch){screen.setScaleX(.94f);screen.setScaleY(.94f);}
        ViewPropertyAnimator motion=ui.spring(screen,.86f,380,Math.abs(releaseSpeed)/96f).translationY(0).alpha(1f).setUpdateListener(parallaxUpdate).withLayer();
        if(launch)motion.scaleX(1f).scaleY(1f);
        diagnostics.transition(direction>0?TransitionStats.DRAWER_OPEN:TransitionStats.HOME_RETURN,motion.getDuration());
        motionTransitions++;motion.start();
    }
    boolean parallaxEnabled=true;
    private final android.animation.ValueAnimator.AnimatorUpdateListener parallaxUpdate=a->wallpapers.syncParallax();
    App find(String key){return appByKey.get(key);}
    /** Whether an app list (Drawer, folder pickers) shows a: not hidden, and not another profile's while Tampilkan Dual Apps is off. */
    boolean listed(App a){return a!=null&&!hidden.contains(a.key())&&(showDualApps||!a.additional);}
    int categoryOf(App app){Integer override=categoryOverrides.get(app.key());return override==null?app.category:override;}
    void saveCategories(){
        JSONObject data=new JSONObject();try{for(Map.Entry<String,Integer> e:categoryOverrides.entrySet())data.put(e.getKey(),e.getValue());}catch(JSONException ignored){}
        prefs.edit().putString("category_overrides",data.toString()).apply();
    }
    void saveFavorites(){JSONArray j=new JSONArray();for(String s:favorites)j.put(s);prefs.edit().putString("favorites",j.toString()).putBoolean("fav_initialized",true).apply();}
    boolean launch(App a){return launch(a,null);}
    LauncherApps launcherApps(){
        if(launcherService==null)launcherService=getSystemService(LauncherApps.class);return launcherService;
    }
    /** Starts a; true when Android took the start, false for a repeated tap or a failure (which says why). */
    boolean launch(App a,View source){
        if(!launchStats.allow(a.key(),SystemClock.uptimeMillis()))return false;
        final long started=System.nanoTime();boolean nativePath=false;int way=DualLaunch.PLAIN;
        try{
            // Retain actual source icon for Android/OEM transition. Avoid extra animations or UI rebuilds.
            ui.hideKeyboard();
            View anchor=source;if(source!=null&&source.getTag() instanceof Tile)anchor=((Tile)source.getTag()).icon;
            Rect bounds=null;if(anchor!=null&&anchor.isAttachedToWindow()){Rect r=new Rect();if(anchor.getGlobalVisibleRect(r)&&!r.isEmpty())bounds=r;}
            // A package with a Dual Apps clone opens another way where it can; PLAIN, and every app without a clone, as before.
            way=dualApps.start(a,bounds);nativePath=way==DualLaunch.AUTO_PICK;
            if(way==DualLaunch.PLAIN)try{
                LauncherApps service=launcherApps();
                if(service!=null){service.startMainActivity(a.component,a.user,bounds,null);nativePath=true;}
            }catch(RuntimeException e){launcherService=null;android.util.Log.w("DotLauncher","Native launch unavailable; fallback to explicit launcher intent");}
            if(way==DualLaunch.PLAIN&&!nativePath){
                if(a.additional)throw new SecurityException("Profile unavailable; no fallback to original app");
                Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                if(bounds!=null)i.setSourceBounds(bounds);startActivity(i);
            }
        }catch(RuntimeException e){dualApps.launched(a,way,false);launchStats.record(System.nanoTime()-started,nativePath,false);ui.toast(a.additional?Lang.t("Profil aplikasi tidak dapat dibuka oleh sistem."):Lang.t("Aplikasi tidak dapat dibuka."));appsDirty=true;mainHandler.removeCallbacks(delayedScan);if(visible)mainHandler.postDelayed(delayedScan,350);return false;}
        dualApps.launched(a,way,true);launchStats.record(System.nanoTime()-started,nativePath,true);
        // Reopening the same app needs no preference write or home-row invalidation.
        if(recordHistory&&(recent.isEmpty()||!recent.iterator().next().equals(a.key()))){
            LinkedHashSet<String> ordered=new LinkedHashSet<>();ordered.add(a.key());ordered.addAll(recent);recent.clear();
            for(String key:ordered){if(recent.size()>=12)break;recent.add(key);}
            saveHistory();drawerDataDirty=true;lastRecentRender="";
        }
        returnHomeOnResume=drawer;
        return true;
    }
    void refreshVisible(){drawerDataDirty=true;if(drawer)drawerScreen.applyFilter(lastQuery);else if(!settingsOpen)homeScreen.renderFavorites();}
    void saveHidden(){JSONArray j=new JSONArray();for(String key:hidden)j.put(key);prefs.edit().putString("hidden",j.toString()).apply();}
    void saveHistory(){JSONArray j=new JSONArray();for(String key:recent)j.put(key);prefs.edit().putString("recent",j.toString()).apply();}
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        // UI_HIDDEN alone is not pressure: preserve cached icons across normal app launches.
        int target=BatteryPolicy.cacheTarget(level,cacheLimit);
        if(target<cacheLimit){memoryTrims++;iconCache.trimToSize(target);}
    }
    static final int REQ_BACKUP_SAVE=73,REQ_BACKUP_OPEN=74;
    static final int REQ_WALLPAPER=75;
    Bitmap wallpaperBitmap;WallpaperDrawable backdrop;int wallpaperDim=WallpaperPolicy.DEFAULT_DIM;boolean wallpaperInDrawer,rendersSettings;
    /** Transparent status and navigation bars; the host is padded so content and keyboard stay clear of them. */
    private void drawBehindSystemBars(){
        Window window=getWindow();window.setStatusBarColor(Color.TRANSPARENT);window.setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT>=29){window.setStatusBarContrastEnforced(false);window.setNavigationBarContrastEnforced(false);}
        if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);
        else window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        screenHost.setOnApplyWindowInsetsListener((v,insets)->{lastInsets=insets;padHost(insets);gestures.backZones(insets);return insets;});
        screenHost.requestApplyInsets();
    }
    /** The insets screenHost last received; a screen switch applies the keyboard rule to them without waiting for new ones. */
    private WindowInsets lastInsets;
    /** Pads screenHost for the bars and the cutout, and for the keyboard where HomeGridLayout.padsForIme says so. */
    private void padHost(WindowInsets insets){
        if(insets==null||screenHost==null)return;
        if(Build.VERSION.SDK_INT>=30){
            int types=WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout();
            // With the grid Home only the Drawer's and the Settings hub's search sit in the window; dialogs make their own room for the keyboard.
            if(HomeGridLayout.padsForIme(drawer||(settingsOpen||rendersSettings)&&settingsPage==0,gridHome.active()))types|=WindowInsets.Type.ime();
            android.graphics.Insets in=insets.getInsets(types);
            screenHost.setPadding(in.left,in.top,in.right,in.bottom);
        }else screenHost.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
    }
    boolean drawerWallpaperStale;
    boolean dockGlass,clockGlass;int dockTransparency;
    /** Raw Latar and Hiasan choices (prefs backdrop_mode and decor); -1 while the pref is absent and the derived default applies. */
    int savedBackdrop=-1,savedDecor=-1;
    /** Gaya gerak (pref motion_style), sanitized: Standar when the pref is absent. */
    int motionStyle=MotionStyle.STANDARD;
    /** A picked photo is saved (files/wallpaper.jpg), loaded or not; the derived Latar reads it. */
    boolean photoSaved;
    /** Latar in effect: the saved choice, or the default derived from the photo file and the palette. */
    int backdropMode(){return WallpaperPolicy.backdrop(savedBackdrop,photoSaved,themeMode);}
    /** Hiasan in effect: the saved choice, or the palette's default. */
    int decor(){return Decor.resolve(savedDecor,themeMode);}
    /**
     * The look a theme pack sets, from the preferences: theme_mode, clock_style, backdrop_mode, decor, dock_glass,
     * dock_transparency and motion_style, and Dari foto's colours (photo_palette). Read at start and again after an undo.
     */
    void readLook(){
        LauncherPalette.usePhoto(PhotoPalette.text(prefs));
        themeMode=LauncherPalette.migrate(prefs.getInt("theme_mode",-1),prefs.getBoolean("alternate_theme",false));
        savedClockStyle=prefs.getInt("clock_style",-1);
        savedBackdrop=prefs.getInt("backdrop_mode",-1);savedDecor=prefs.getInt("decor",-1);
        dockGlass=prefs.getBoolean("dock_glass",false);dockTransparency=Math.max(0,Math.min(100,prefs.getInt("dock_transparency",0)));
        motionStyle=MotionStyle.sanitize(prefs.getInt("motion_style",-1));
    }
    /** After a change of palette, Latar or Hiasan, or a whole look: Home and the Drawer are rebuilt and the backdrop follows. */
    void lookChanged(){invalidateBoth();wallpapers.lookChanged();}
    boolean smoothMotion=true;
    /** Getaran sentuh (pref haptics): Dot's own touch feedback through Ui.haptic. */
    boolean haptics=true;
    /** How long the high refresh rate stays requested after a touch ends. Every post of relaxRefreshRate uses it. */
    static final long RELAX_REFRESH_MS=3000;
    final Runnable relaxRefreshRate=()->applyRefreshRate(0);
    /** Highest refresh rate at the current resolution, or 0 when the request should not be made. */
    float smoothRate(){
        if(!smoothMotion||!motionEnabled())return 0;
        // With the current mode unknown this is the highest rate of any mode, which applyRefreshRate asks for on its own.
        float rate=currentRefreshChoice().rate;
        return rate>RefreshRates.MIN_HIGH_HZ?rate:0;
    }
    /**
     * The mode request, kept between touches (RefreshRates.Choice). A touch reads only the current mode; the mode list is
     * read again when the display runs a mode the choice was not made for, and after a resume.
     */
    private final RefreshRates.Choice refreshChoice=new RefreshRates.Choice();
    private RefreshRates.Choice currentRefreshChoice(){
        Display display=getWindowManager().getDefaultDisplay();
        Display.Mode current=display.getMode();
        int id=current==null?-1:current.getModeId();
        if(refreshChoice.holds(id))return refreshChoice;
        Display.Mode[] modes=display.getSupportedModes();int n=modes==null?0:modes.length;
        int[] ids=new int[n],widths=new int[n],heights=new int[n];float[] rates=new float[n];
        for(int i=0;i<n;i++){Display.Mode m=modes[i];ids[i]=m.getModeId();widths[i]=m.getPhysicalWidth();heights[i]=m.getPhysicalHeight();rates[i]=m.getRefreshRate();}
        refreshChoice.choose(ids,widths,heights,rates,id,current==null?0:current.getPhysicalWidth(),current==null?0:current.getPhysicalHeight());
        return refreshChoice;
    }
    void applyRefreshRate(float rate){applyRefreshRate(getWindow(),rate);}
    /**
     * Asks for rate in window with the display mode of that rate at the current resolution, or with the rate alone when
     * that mode cannot be determined; 0 withdraws the request. A window that already asks for exactly this is not updated.
     */
    void applyRefreshRate(Window window,float rate){
        if(window==null)return;
        int modeId=0;
        if(rate>0){
            // smoothRate's rate: the cached choice names its mode. Any other rate looks its mode up.
            RefreshRates.Choice choice=currentRefreshChoice();
            if(choice.rate==rate)modeId=choice.modeId;
            else{Display.Mode mode=matchingMode(getWindowManager().getDefaultDisplay(),rate);if(mode!=null)modeId=mode.getModeId();}
        }
        WindowManager.LayoutParams attrs=window.getAttributes();
        if(attrs.preferredDisplayModeId==modeId&&attrs.preferredRefreshRate==rate)return;
        attrs.preferredDisplayModeId=modeId;attrs.preferredRefreshRate=rate;window.setAttributes(attrs);
    }
    /** The mode of this rate with the current mode's physical size, the current mode on a tie; null when there is none. */
    private static Display.Mode matchingMode(Display display,float rate){
        Display.Mode current=display.getMode();Display.Mode[] modes=display.getSupportedModes();
        if(current==null||modes==null||modes.length==0)return null;
        int n=modes.length,preferred=-1;int[] widths=new int[n],heights=new int[n];float[] rates=new float[n];
        for(int i=0;i<n;i++){Display.Mode m=modes[i];widths[i]=m.getPhysicalWidth();heights[i]=m.getPhysicalHeight();rates[i]=m.getRefreshRate();if(m.getModeId()==current.getModeId())preferred=i;}
        int pick=RefreshRates.matching(widths,heights,rates,current.getPhysicalWidth(),current.getPhysicalHeight(),rate,preferred);
        return pick<0?null:modes[pick];
    }
    boolean prebuilding;
    @Override public boolean dispatchTouchEvent(MotionEvent e){return gestures.dispatchTouchEvent(e);}
    /** The activity's own dispatch to the views, for the gesture handler to pass events on. */
    boolean dotSuperDispatchTouchEvent(MotionEvent e){return super.dispatchTouchEvent(e);}
}
