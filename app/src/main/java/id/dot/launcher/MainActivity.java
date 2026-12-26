package id.dot.launcher;

import android.app.*;
import android.app.role.RoleManager;
import android.appwidget.*;
import android.graphics.Rect;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import java.lang.ref.WeakReference;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class MainActivity extends Activity {
    private static final int INK=0xFF10131C, WHITE=0xFFF5F7FF, MUTE=0xFFA6B1C6, GREEN=0xFFB7CCFF;
    private static final int MATCH=-1, WRAP=-2;
    private LinearLayout root, screen, dock, pins, recentRow, homeRoot, drawerRoot;
    private FrameLayout screenHost;
    private String lastFavoriteRender="",lastRecentRender="",lastDockRender="";
    private final DockModel homeDock=new DockModel();private boolean dockInitialized,dockLabels=false,dockLeft=false,dockEdit=false,dockSecondary=false,dockVertical;
    private int requestedDockSlots=DockLayout.DEFAULT,dockIconSize=52;
    private final HashMap<String,String> dockSwipeActions=new HashMap<>();private App dockSwipeTarget;
    private final HashSet<String> updatingPackages=new HashSet<>();
    private static final int DOCK_MOVE_LEFT=R.id.action_dock_move_left,DOCK_MOVE_RIGHT=R.id.action_dock_move_right;
    private final ArrayList<View> dockSlotViews=new ArrayList<>(DockModel.SIZE);
    private App heldDrawerApp;private String heldDockEntry;private View heldDrawerSource;private boolean drawerTouchDown,homeDockTouchDown,dragAttempted;
    private DockDrag activeDockDrag;private int highlightedDockSlot=-1;
    private static final class DockDrag {final String key;final boolean fromDrawer;boolean dropped;int oldSlot=-1,targetSlot=-1;DockDrag(String key,boolean fromDrawer){this.key=key;this.fromDrawer=fromDrawer;}}
    private boolean drawerDataDirty=true;
    private volatile boolean visible=false;
    private boolean returnHomeOnResume=false, defaultHomeKnown=false, defaultHome=false;
    private volatile int workEpoch;
    private boolean extraSaver=false,systemSaver=false;
    private int abortedScans=0;
    private long backgroundIconCancelled=0;
    private final java.util.concurrent.atomic.AtomicLong iconDecodes=new java.util.concurrent.atomic.AtomicLong();
    private long idleStart=-1,idleCpu,idleDecodes;
    private int idleScans;
    private final Runnable retryIconLoads=()->{if(visible&&!this.startupFailed&&!isDestroyed()){resumeVisibleIcons(root);resumeSheetIcons();}};
    private final Runnable idleEnd=()->finishIdleTest();
    private long lastScanMillis=0; private int memoryTrims=0,scanFailures=0;
    private long prefsResetEpoch;
    private final Runnable delayedScan=()->{if(visible)refreshApps();};
    private int homeBuilds=0, drawerBuilds=0, appScans=0, lastSurface=-1;
    private long iconHits=0,iconMisses=0,iconCancelled=0,iconRetained=0;
    private FrameStats captureStats; private HandlerThread metricThread; private Window.OnFrameMetricsAvailableListener metricListener;
    private final Handler mainHandler=new Handler(Looper.getMainLooper());
    private ScrollView homeScroll,settingsScroll;
    private boolean reduceMotion, gestureCandidate, gestureDragging, consumeGesture, verticalCandidate, tabCandidate, tabDragging;
    private boolean showShortcuts=true,showRecents=true,monoIcons=true,homeSearchEnabled=true,drawerSearchEnabled=true;
    private boolean showClock=true,drawerLabels=true,recordHistory=true;private int savedClockStyle=-1;
    private int drawerIconMode=LauncherOptions.NORMAL;
    private int drawerAccess=DrawerAccess.BOTH;
    private int themeMode=LauncherPalette.MIDNIGHT,tabDirection;
    private final DrawerTabs tabPositions=new DrawerTabs();
    private static final android.graphics.ColorMatrixColorFilter GRAYSCALE=grayFilter();
    private int gestureDirection;private VelocityTracker gestureVelocity;
    private final int[] touchLocation=new int[2];
    private final android.view.animation.Interpolator motionEase=new android.view.animation.PathInterpolator(.20f,.78f,.20f,1f);
    private int motionTransitions=0, motionSettles=0, gestureOpens=0,gestureCloses=0,tabSwipes=0;
    private final LinkedHashSet<String> recent=new LinkedHashSet<>();
    private final LinkedHashSet<String> hidden=new LinkedHashSet<>();
    private AppWidgetHost widgetHost; private AppWidgetManager widgetManager;
    private AppWidgetHostView widgetView; private int widgetId=-1,pendingWidgetId=-1,widgetHeight=140;
    private static final int REQ_WIDGET_BIND=71,REQ_WIDGET_CONFIG=72,HOST_ID=181;
    private boolean widgetsReady=false;
    private int widgetPickerRequest; private Dialog widgetPickerDialog;
    private final ArrayList<TextView> filterChips=new ArrayList<>();
    private final ArrayList<Integer> filterIds=new ArrayList<>();
    private int drawerFilter=0, drawerTabMask=DrawerTabs.DEFAULT_MASK,selectedCategory=AppCategories.ALL,settingsPage=0;
    private TextView categoryPicker;
    private final HashMap<String,Integer> categoryOverrides=new HashMap<>();
    private final LaunchStats launchStats=new LaunchStats();private LauncherApps launcherService;private int visibleProfileCount=1,additionalProfileApps=0,profileFailures=0;
    private boolean profileCallbackRegistered;
    private final LauncherApps.Callback profileCallback=new LauncherApps.Callback(){
        @Override public void onPackageRemoved(String p,UserHandle u){onProfilePackageChange(p,u);}
        @Override public void onPackageAdded(String p,UserHandle u){onProfilePackageChange(p,u);}
        @Override public void onPackageChanged(String p,UserHandle u){onProfilePackageChange(p,u);}
        @Override public void onPackagesAvailable(String[] packages,UserHandle u,boolean replacing){onProfilePackageChange(null,u);}
        @Override public void onPackagesUnavailable(String[] packages,UserHandle u,boolean replacing){onProfilePackageChange(null,u);}
    };
    private void onProfilePackageChange(String pkg,UserHandle user){
        if(startupFailed||isDestroyed()||user==null||user.equals(android.os.Process.myUserHandle()))return;
        appsDirty=true;iconGeneration++;drawerDataDirty=true;invalidatePackageIcons(pkg);
        mainHandler.removeCallbacks(delayedScan);if(visible)mainHandler.postDelayed(delayedScan,350);
    }
    private boolean settingsOpen=false, settingsFromDrawer=false;
    private EditText search;private LinearLayout searchShell;private View searchGap;
    private GridView grid;private FrameLayout drawerPage;private TextView emptyState,jumpButton,calcRow;private ScrollRail scrollRail;private boolean drawerScrolling;
    private TextView resultCount;
    private AppAdapter adapter;
    private final DrawerFolders drawerFolders=new DrawerFolders();
    private final ArrayList<DrawerFolders.Folder> folderTiles=new ArrayList<>();private String folderSignature="";
    private final ArrayList<App> apps=new ArrayList<>(), filtered=new ArrayList<>();
    private final HashMap<String,App> appByKey=new HashMap<>();
    private final LinkedHashSet<String> favorites=new LinkedHashSet<>();
    private final ExecutorService loader=Executors.newSingleThreadExecutor();
    // Backup and image files may come from slow providers; they must not hold up app scans.
    private final ExecutorService documents=Executors.newSingleThreadExecutor();
    private static WeakReference<MainActivity> latest;
    private final ThreadPoolExecutor iconLoader=new ThreadPoolExecutor(2,2,30,TimeUnit.SECONDS,new LinkedBlockingQueue<Runnable>(96));
    private final HashMap<String,Future<?>> pendingLoads=new HashMap<>();
    private static final int MIB=1024*1024;
    private volatile IconPack iconPack;
    private int cacheLimit=24*MIB;
    private final android.util.LruCache<String,Bitmap> iconCache=new android.util.LruCache<String,Bitmap>(24*MIB){
        @Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}
    };
    private final HashMap<String,ArrayList<WeakReference<ImageView>>> pendingIcons=new HashMap<>();
    private boolean appsDirty=true, loadingApps=false, receiverRegistered=false, appsLoaded=false;
    private long lastAppScan=0;
    private int iconGeneration=0;
    private final BroadcastReceiver packageChanges=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(startupFailed||isDestroyed())return;
            appsDirty=true;iconGeneration++;drawerDataDirty=true;
            String pkg=i.getData()==null?null:i.getData().getSchemeSpecificPart();
            // A changed icon pack affects every icon; a new instance drops its cached mapping.
            IconPack pack=iconPack;if(pack!=null&&pack.pkg.equals(pkg)){iconPack=new IconPack(MainActivity.this,pkg);invalidatePackageIcons(null);}
            else invalidatePackageIcons(pkg);
            if(pkg!=null){
                if(Intent.ACTION_PACKAGE_REMOVED.equals(i.getAction())){
                    if(i.getBooleanExtra(Intent.EXTRA_REPLACING,false))updatingPackages.add(pkg);else removeUninstalledDockApps(pkg);
                }else if(Intent.ACTION_PACKAGE_ADDED.equals(i.getAction())||Intent.ACTION_PACKAGE_REPLACED.equals(i.getAction()))updatingPackages.remove(pkg);
                lastDockRender="";if(visible&&!drawer&&!settingsOpen)renderFavorites();
            }
            // Package replacement sends a burst of broadcasts. Coalesce before scanning.
            mainHandler.removeCallbacks(delayedScan);if(visible)mainHandler.postDelayed(delayedScan,350);
        }
    };
    private android.content.SharedPreferences prefs;
    private boolean drawer=false, showLabels=true, initialized=false, defaultAtRender=false, startupFailed=false;
    private int columns=4, loadGeneration=0;
    private float downX, downY;
    private long downTime;
    private String lastQuery="";
    private static final class App {
        final ComponentName component; final String label,key; final SearchIndex searchable; final ResolveInfo info;final LauncherActivityInfo profileInfo;final UserHandle user;final boolean additional;final int category;
        App(ComponentName c,String l,ResolveInfo ri){component=c;label=l;info=ri;profileInfo=null;user=android.os.Process.myUserHandle();additional=false;key=ProfileKey.key(c.flattenToString(),true,0);searchable=new SearchIndex(l,c.getPackageName());category=AppCategories.androidCategory(ri.activityInfo!=null&&ri.activityInfo.applicationInfo!=null?ri.activityInfo.applicationInfo.category:-1,c.getPackageName());}
        App(LauncherActivityInfo item,long serial){
            component=item.getComponentName();user=item.getUser();additional=!user.equals(android.os.Process.myUserHandle());profileInfo=item;info=null;
            key=ProfileKey.key(component.flattenToString(),!additional,serial);CharSequence rawLabel=item.getLabel();label=(rawLabel==null?component.getPackageName():rawLabel.toString())+(additional?" · P"+serial:"");searchable=new SearchIndex(label,component.getPackageName());
            ApplicationInfo a=item.getApplicationInfo();category=AppCategories.androidCategory(a==null?-1:a.category,component.getPackageName());
        }
        String key(){return key;}
    }

    @Override public void onCreate(Bundle b){
        super.onCreate(b);latest=new WeakReference<>(this);
        try { initialize();try{LauncherApps svc=launcherApps();if(svc!=null){svc.registerCallback(profileCallback,mainHandler);profileCallbackRegistered=true;}}catch(RuntimeException ignored){} } catch(RuntimeException|LinkageError ex) { showFailure(ex); }
    }
    private void initialize(){
        prefs=getSharedPreferences("dot_home", MODE_PRIVATE);
        prefsResetEpoch=prefs.getLong("reset_epoch",0);extraSaver=prefs.getBoolean("extra_saver",false);
        showClock=prefs.getBoolean("show_clock",true);savedClockStyle=prefs.getInt("clock_style",-1);drawerLabels=prefs.getBoolean("drawer_labels",true);recordHistory=prefs.getBoolean("record_history",true);drawerIconMode=LauncherOptions.sizeMode(prefs.getInt("drawer_icon_mode",LauncherOptions.NORMAL));
        ActivityManager am=getSystemService(ActivityManager.class);
        if(am!=null){cacheLimit=am.isLowRamDevice()?8*MIB:Math.max(8*MIB,Math.min(32*MIB,(int)Math.min(32L*MIB,(long)am.getMemoryClass()*MIB/8)));iconCache.resize(cacheLimit);}
        iconLoader.allowCoreThreadTimeOut(true);
        showLabels=prefs.getBoolean("labels",true);themeMode=LauncherPalette.migrate(prefs.getInt("theme_mode",-1),prefs.getBoolean("alternate_theme",false));
        showShortcuts=prefs.getBoolean("show_shortcuts",true);showRecents=prefs.getBoolean("show_recents",true);monoIcons=prefs.getBoolean("mono_icons",true);reduceMotion=prefs.getBoolean("reduce_motion",false);
        drawerAccess=DrawerAccess.sanitize(prefs.getInt("drawer_access",DrawerAccess.BOTH));homeSearchEnabled=prefs.getBoolean("home_search",true);drawerSearchEnabled=prefs.getBoolean("drawer_search",true);
        drawerTabMask=DrawerTabs.sanitize(prefs.getInt("drawer_tabs",DrawerTabs.DEFAULT_MASK));
        selectedCategory=prefs.getInt("selected_category",AppCategories.ALL);if(selectedCategory<AppCategories.ALL||selectedCategory>=AppCategories.COUNT)selectedCategory=AppCategories.ALL;
        try{JSONObject saved=new JSONObject(prefs.getString("category_overrides","{}"));Iterator<String> keys=saved.keys();while(keys.hasNext()){String key=keys.next();int c=saved.optInt(key,-1);if(c>=0&&c<AppCategories.COUNT)categoryOverrides.put(key,c);}}catch(JSONException ignored){}
        columns=prefs.getInt("columns",4)==5?5:4;
        smoothMotion=prefs.getBoolean("smooth_motion",true);parallaxEnabled=prefs.getBoolean("parallax",true);dockGlass=prefs.getBoolean("dock_glass",false);clockGlass=prefs.getBoolean("clock_glass",false);dockTransparency=Math.max(0,Math.min(100,prefs.getInt("dock_transparency",0)));wallpaperDim=WallpaperPolicy.clampDim(prefs.getInt("wallpaper_dim",WallpaperPolicy.DEFAULT_DIM));wallpaperInDrawer=prefs.getBoolean("wallpaper_drawer",false);String packName=prefs.getString("icon_pack","");iconPack=packName.isEmpty()?null:new IconPack(this,packName);
        initialized=prefs.getBoolean("fav_initialized",false);
        try{JSONArray a=new JSONArray(prefs.getString("favorites","[]"));for(int i=0;i<a.length()&&favorites.size()<8;i++)favorites.add(a.getString(i));}catch(JSONException ignored){}
        try{JSONArray a=new JSONArray(prefs.getString("recent","[]"));for(int i=0;i<a.length()&&recent.size()<12;i++)recent.add(a.getString(i));}catch(JSONException ignored){}
        try{JSONArray a=new JSONArray(prefs.getString("hidden","[]"));for(int i=0;i<a.length();i++)hidden.add(a.getString(i));}catch(JSONException ignored){}
        requestedDockSlots=Math.max(4,Math.min(DockModel.SIZE,prefs.getInt("dock_count",DockLayout.DEFAULT)));dockLabels=prefs.getBoolean("dock_labels",false);dockLeft=prefs.getBoolean("dock_left",false);dockSecondary=prefs.getBoolean("dock_secondary",false);
        computeDockLayout();
        try{JSONObject map=new JSONObject(prefs.getString("dock_swipe_actions","{}"));Iterator<String> keys=map.keys();while(keys.hasNext()){String k=keys.next(),v=map.optString(k,"");if(!v.isEmpty())dockSwipeActions.put(k,v);}}catch(JSONException ignored){}
        dockInitialized=prefs.contains("dock_slots");
        if(dockInitialized){try{JSONArray values=new JSONArray(prefs.getString("dock_slots","[]"));String[] keys=new String[DockModel.SIZE];for(int i=0;i<keys.length;i++)keys[i]=values.optString(i,"");homeDock.restore(keys);}catch(JSONException ignored){}}
        else if(initialized){initializeDockFromFavorites();}
        try{JSONObject data=new JSONObject(prefs.getString("dock_folders","{}"));Iterator<String> ids=data.keys();while(ids.hasNext()){String id=ids.next();JSONObject entry=data.optJSONObject(id);if(entry==null)continue;JSONArray members=entry.optJSONArray("apps");ArrayList<String> keys=new ArrayList<>();if(members!=null)for(int i=0;i<members.length();i++)keys.add(members.optString(i,""));homeDock.restoreFolder(id,entry.optString("name","Folder"),keys);}}catch(JSONException ignored){}
        homeDock.pruneOrphanFolders();
        try{JSONArray list=new JSONArray(prefs.getString("drawer_folders","[]"));for(int i=0;i<list.length();i++){JSONObject f=list.optJSONObject(i);if(f==null)continue;JSONArray members=f.optJSONArray("apps");if(members!=null)for(int j=0;j<members.length();j++)drawerFolders.add(f.optString("id",""),f.optString("name",""),members.optString(j,""));}}catch(JSONException ignored){}
        widgetId=prefs.getInt("widget_id",-1);pendingWidgetId=prefs.getInt("pending_widget",-1);widgetHeight=Math.min(260,Math.max(96,prefs.getInt("widget_height",140)));
        try{widgetManager=AppWidgetManager.getInstance(this);widgetHost=new AppWidgetHost(this,HOST_ID);widgetsReady=widgetManager!=null;}catch(RuntimeException e){android.util.Log.w("DotLauncher","Widget service unavailable",e);}
        // Fully opaque surface: never request wallpaper/translucent backing or a preview snapshot.
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        getWindow().setBackgroundDrawable(new ColorDrawable(INK));
        getWindow().setWindowAnimations(0);
        if(prefs.contains("wallpaper")||prefs.contains("shade"))prefs.edit().remove("wallpaper").remove("shade").apply();
        screenHost=new FrameLayout(this);screenHost.setBackgroundColor(surface());screenHost.setLayoutTransition(null);screenHost.setOnDragListener(this::handleDockDrag);loadWallpaperAsync();

        setContentView(screenHost);
        drawBehindSystemBars();
        showHome();
        IntentFilter changes=new IntentFilter();
        changes.addAction(Intent.ACTION_PACKAGE_ADDED);changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changes.addAction(Intent.ACTION_PACKAGE_CHANGED);changes.addAction(Intent.ACTION_PACKAGE_REPLACED);changes.addDataScheme("package");
        try {
            if(Build.VERSION.SDK_INT>=33)registerReceiver(packageChanges,changes,Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(packageChanges,changes);
            receiverRegistered=true;
        }catch(RuntimeException ex){android.util.Log.w("DotLauncher","Package receiver unavailable; resume TTL remains enabled",ex);}
    }
    private void showFailure(Throwable ex){
        startupFailed=true;
        android.util.Log.e("DotLauncher","Launcher failed",ex);
        String message=android.util.Log.getStackTraceString(ex);
        try{getSharedPreferences("dot_home",MODE_PRIVATE).edit().putString("last_error",message).apply();}catch(Exception ignored){}
        ScrollView sc=new ScrollView(this);LinearLayout body=vertical();body.setPadding(dp(24),dp(32),dp(24),dp(24));body.setBackgroundColor(INK);
        body.addView(text("Dot Launcher tidak dapat dimuat",24,WHITE,true),lp(MATCH,WRAP));gap(body,12);
        body.addView(text("Kirim detail ini untuk perbaikan. Pengaturan launcher bawaan tetap dapat dibuka.",15,MUTE,false),lp(MATCH,WRAP));gap(body,12);
        TextView details=text(message,13,WHITE,false);details.setTextIsSelectable(true);body.addView(details,lp(MATCH,WRAP));gap(body,18);
        body.addView(pill("Salin detail",INK,GREEN,()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot Launcher error",message));toast("Detail disalin");}),lp(MATCH,WRAP));gap(body,12);
        body.addView(pill("Pilih launcher sistem",WHITE,0xFF20283A,()->{try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(Exception e){openSettings();}}),lp(MATCH,WRAP));
        sc.addView(body);if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(true);else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);getWindow().setStatusBarColor(INK);getWindow().setNavigationBarColor(INK);setContentView(sc);
    }
    @Override protected void onResume(){
        super.onResume();if(prefs!=null&&prefs.getLong("reset_epoch",0)!=prefsResetEpoch){recreate();return;}if(startupFailed)return;
        try {
            visible=true;PowerManager power=getSystemService(PowerManager.class);systemSaver=power!=null&&power.isPowerSaveMode();boolean zoomChanged=refreshParallaxZoom();launchStats.resetGate();mainHandler.removeCallbacks(delayedScan);defaultHomeKnown=false;
            boolean now=isDefault();if(defaultAtRender!=now)appsDirty=true;
            if(returnHomeOnResume){returnHomeOnResume=false;showHomeContent();}
            else if(root!=null&&!drawer&&!settingsOpen&&(defaultAtRender!=now||zoomChanged))showHome();
            else if(drawer&&drawerDataDirty)applyFilter(lastQuery);
            else if(!drawer&&!settingsOpen)renderFavorites();
            resumeVisibleIcons(root);refreshApps();prebuildDrawer();
        }
        catch(RuntimeException|LinkageError ex){showFailure(ex);}
    }
    @Override protected void onStart(){super.onStart();if(widgetsReady)try{widgetHost.startListening();}catch(RuntimeException e){android.util.Log.w("DotLauncher","Widget host cannot listen",e);}}
    @Override protected void onPause(){visible=false;workEpoch++;dismissSheet();mainHandler.removeCallbacks(relaxRefreshRate);applyRefreshRate(0);widgetPickerRequest++;if(widgetPickerDialog!=null)widgetPickerDialog.dismiss();mainHandler.removeCallbacks(delayedScan);mainHandler.removeCallbacks(retryIconLoads);stopIdleTest(false);if(metricListener!=null)stopFrameCapture(false);suspendIconWork();clearHeld();highlightDock(-1);if(activeDockDrag!=null){dockEdit=false;lastDockRender="";}activeDockDrag=null;resetGesture();resetMotion(screen);resetMotion(drawerPage);super.onPause();}
    @Override protected void onStop(){visible=false;if(!startupFailed)resetDrawerSearch();mainHandler.removeCallbacks(delayedScan);if(widgetsReady)try{widgetHost.stopListening();}catch(RuntimeException ignored){}super.onStop();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(startupFailed)return;
        if(request==50){defaultHomeKnown=false;showHome();return;}
        if(request==REQ_WALLPAPER){if(result==RESULT_OK&&data!=null&&data.getData()!=null)setWallpaper(data.getData());return;}
        if(request==REQ_BACKUP_SAVE||request==REQ_BACKUP_OPEN){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null){if(request==REQ_BACKUP_SAVE)writeBackup(data.getData());else readBackup(data.getData());}
            return;
        }
        if(request==REQ_WIDGET_BIND||request==REQ_WIDGET_CONFIG){
            if(pendingWidgetId<0)return;
            if(result!=RESULT_OK){cancelPendingWidget();return;}
            if(request==REQ_WIDGET_BIND)configurePendingWidget();else finishPendingWidget();
        }
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);returnHomeOnResume=false;resetGesture();dismissSheet();if(dockEdit){dockEdit=false;lastDockRender="";}if(root!=null&&!startupFailed){if(drawer||settingsOpen)showHomeContent();else renderFavorites();}}
    @Override protected void onDestroy(){if(profileCallbackRegistered)try{LauncherApps svc=getSystemService(LauncherApps.class);if(svc!=null)svc.unregisterCallback(profileCallback);}catch(RuntimeException ignored){}if(receiverRegistered)try{unregisterReceiver(packageChanges);}catch(IllegalArgumentException ignored){}mainHandler.removeCallbacks(delayedScan);mainHandler.removeCallbacks(retryIconLoads);stopIdleTest(false);loader.shutdownNow();documents.shutdown();iconLoader.shutdownNow();pendingIcons.clear();pendingLoads.clear();iconCache.evictAll();stopFrameCapture(false);super.onDestroy();}
    @Override public void onBackPressed(){if(startupFailed){super.onBackPressed();return;}if(settingsOpen){backSettings();}else if(drawer)showHome();else if(dockEdit)setDockEdit(false);else if(!isDefault())finish();}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private GradientDrawable rounded(int color,float radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    private LauncherPalette palette(){return LauncherPalette.get(themeMode);}
    private int accent(){return palette().accent;}
    private int surface(){return palette().surface;}
    private int panel(){return palette().panel;}
    private int card(){return palette().card;}
    private int primary(){return palette().primary;}
    private int secondary(){return palette().secondary;}
    private static android.graphics.ColorMatrixColorFilter grayFilter(){android.graphics.ColorMatrix m=new android.graphics.ColorMatrix();m.setSaturation(0);return new android.graphics.ColorMatrixColorFilter(m);}
    private void selectTheme(int theme){
        if(themeMode==theme)return;themeMode=LauncherPalette.sanitize(theme);
        prefs.edit().putInt("theme_mode",themeMode).apply();invalidateBoth();redisplaySettings();
    }
    // Design tokens. Every surface uses one of these radii; touch targets stay at least 48 dp.
    private static final int R_SM=12,R_MD=16,R_LG=24,R_PILL=24;
    private TextView sectionTitle(String title){TextView v=text(title,11,MUTE,true);v.setLetterSpacing(.12f);return v;}
    private ImageView icon(int res,int color){ImageView v=new ImageView(this);v.setImageResource(res);v.setImageTintList(ColorStateList.valueOf(color));v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return v;}
    private FrameLayout iconButton(int res,String desc,int color,Runnable r){
        FrameLayout b=new FrameLayout(this);b.addView(icon(res,color),new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER));b.setContentDescription(desc);press(b,24,r);return b;
    }
    private void cornerBtn(LinearLayout row,int res,String desc,Runnable r){row.addView(iconButton(res,desc,primary(),r),lp(48,48));}
    private void endIcon(TextView v,int res,int color){Drawable d=getDrawable(res).mutate();d.setTint(color);d.setBounds(0,0,dp(18),dp(18));v.setCompoundDrawablesRelative(null,null,d,null);v.setCompoundDrawablePadding(dp(6));}
    private View divider(){View v=new View(this);v.setBackgroundColor(palette().stroke);return v;}
    private GradientDrawable topRounded(int color,float radius){GradientDrawable g=new GradientDrawable();g.setColor(color);float r=dp(radius);g.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});return g;}
    /** Section label with an optional trailing text action, used on Home for Widget / Pintasan / Terakhir. */
    private LinearLayout sectionHeader(String title,String action,Runnable run){
        LinearLayout row=horizontal();TextView t=text(title,14,MUTE,true);row.addView(t,new LinearLayout.LayoutParams(0,WRAP,1));
        if(action!=null){TextView a=text(action,13,accent(),true);a.setGravity(Gravity.CENTER);a.setPadding(dp(12),0,dp(12),0);press(a,R_PILL,run);row.addView(a,lp(WRAP,48));}
        else row.setMinimumHeight(dp(36));
        return row;
    }
    private static final class SearchBox {final LinearLayout shell;final EditText field;SearchBox(LinearLayout s,EditText f){shell=s;field=f;}}
    /** One search field style for Drawer, widget and app pickers. The clear button appears only with text. */
    private SearchBox searchBox(String hint){
        LinearLayout shell=horizontal();shell.setBackground(rounded(panel(),R_PILL));shell.setPadding(dp(16),0,dp(4),0);
        shell.addView(icon(R.drawable.ic_search,secondary()),lp(20,20));
        EditText field=new EditText(this);field.setSingleLine(true);field.setTextSize(16);field.setTextColor(primary());field.setHintTextColor(secondary());field.setHint(hint);field.setContentDescription(hint);
        field.setPadding(dp(12),0,dp(8),0);field.setBackgroundColor(Color.TRANSPARENT);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT);field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        shell.addView(field,new LinearLayout.LayoutParams(0,dp(52),1));
        FrameLayout clear=iconButton(R.drawable.ic_close,"Hapus pencarian",secondary(),()->field.setText(""));clear.setVisibility(View.INVISIBLE);shell.addView(clear,lp(48,48));
        field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable e){int v=e.length()>0?View.VISIBLE:View.INVISIBLE;if(clear.getVisibility()!=v)clear.setVisibility(v);}});
        return new SearchBox(shell,field);
    }
    /** Segmented control: a panel track with the selected segment filled by the accent. */
    private LinearLayout segmentTrack(){LinearLayout track=horizontal();track.setBackground(rounded(panel(),R_PILL));return track;}
    private TextView segment(LinearLayout track,String label,Runnable r){
        TextView v=text(label,13,MUTE,true);v.setGravity(Gravity.CENTER);v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);v.setPadding(dp(6),0,dp(6),0);press(v,R_PILL,r);
        track.addView(v,new LinearLayout.LayoutParams(0,dp(48),1));return v;
    }
    private void styleSegment(TextView v,boolean selected){v.setBackground(selected?rounded(accent(),R_PILL):null);v.setTextColor(selected?INK:secondary());v.setSelected(selected);}
    /** AlertDialog tinted with the active palette instead of the stock Material grey. */
    private final class DotDialog extends AlertDialog.Builder {
        DotDialog(){super(MainActivity.this,dialogStyle(themeMode));}
        @Override public AlertDialog create(){AlertDialog d=super.create();d.setOnShowListener(x->styleDialog(d));return d;}
    }
    static int dialogStyle(int theme){return new int[]{R.style.DotDialog_Midnight,R.style.DotDialog_Forest,R.style.DotDialog_Mono,R.style.DotDialog_Amoled,R.style.DotDialog_Kosmos}[LauncherPalette.sanitize(theme)];}
    private AlertDialog.Builder dialog(){return new DotDialog();}
    private void styleDialog(AlertDialog d){
        Window w=d.getWindow();if(w!=null)w.setBackgroundDrawable(new InsetDrawable(rounded(card(),R_LG),dp(16)));
        for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){Button b=d.getButton(which);if(b!=null)b.setTextColor(accent());}
    }
    /** Animates with a spring; velocity carries the gesture speed into the motion. */
    private ViewPropertyAnimator spring(View v,float damping,float stiffness,float velocity){
        SpringCurve curve=new SpringCurve(damping,stiffness,velocity);
        return v.animate().setStartDelay(0).setUpdateListener(null).setDuration(curve.durationMs()).setInterpolator(curve::interpolate);
    }
    private void scaleTo(View v,float scale){
        if(v==null)return;
        if(!motionEnabled()){v.animate().cancel();v.setScaleX(1f);v.setScaleY(1f);return;}
        spring(v,.6f,600,0).scaleX(scale).scaleY(scale).start();
    }
    private void popIn(View v,float from){if(v!=null&&motionEnabled()){v.setScaleX(from);v.setScaleY(from);scaleTo(v,1f);}}
    /** Tiles shrink while pressed. StateListAnimator follows the pressed state GridView already sets. */
    private void pressScale(View v){
        if(!motionEnabled()){v.setStateListAnimator(null);return;}
        android.animation.StateListAnimator states=new android.animation.StateListAnimator();
        for(boolean pressed:new boolean[]{true,false}){
            float to=pressed?.92f:1f;android.animation.AnimatorSet set=new android.animation.AnimatorSet();
            set.playTogether(android.animation.ObjectAnimator.ofFloat(null,View.SCALE_X,to),android.animation.ObjectAnimator.ofFloat(null,View.SCALE_Y,to));
            set.setDuration(pressed?90:220);set.setInterpolator(pressed?motionEase:new android.view.animation.OvershootInterpolator(2f));
            states.addState(pressed?new int[]{android.R.attr.state_pressed}:new int[0],set);
        }
        v.setStateListAnimator(states);
    }
    /** Bottom sheet that springs in, follows a downward drag on its top bar and slides out on close. */
    private final class SheetDialog extends Dialog {
        View box;private boolean closing,popup;private float originX,originY;Runnable onClose;
        SheetDialog(){super(MainActivity.this);}
        @Override public void cancel(){
            if(closing)return;
            if(box==null||!isShowing()||!motionEnabled()){super.cancel();return;}
            closing=true;
            if(popup){box.animate().setStartDelay(0).translationX(originX).translationY(originY).scaleX(.5f).scaleY(.5f).alpha(0f).setDuration(160).setInterpolator(new android.view.animation.AccelerateInterpolator(1.2f)).withEndAction(()->{if(isShowing())super.cancel();}).withLayer().start();return;}
            box.animate().setStartDelay(0).translationY(box.getHeight()).setDuration(170).setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f)).withEndAction(()->{if(isShowing())super.cancel();}).start();
        }
        void dragWith(View bar){
            final float[] down=new float[1];final VelocityTracker[] tracker=new VelocityTracker[1];
            bar.setOnTouchListener((v,e)->{
                if(closing)return true;
                MotionEvent raw=MotionEvent.obtain(e);raw.setLocation(e.getRawX(),e.getRawY());
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:box.animate().cancel();down[0]=e.getRawY()-box.getTranslationY();tracker[0]=VelocityTracker.obtain();tracker[0].addMovement(raw);break;
                    case MotionEvent.ACTION_MOVE:if(tracker[0]!=null)tracker[0].addMovement(raw);box.setTranslationY(Math.max(0,e.getRawY()-down[0]));break;
                    case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
                        float speed=0;if(tracker[0]!=null){tracker[0].computeCurrentVelocity(1000);speed=tracker[0].getYVelocity();tracker[0].recycle();tracker[0]=null;}
                        if(e.getActionMasked()==MotionEvent.ACTION_UP&&(box.getTranslationY()>box.getHeight()/4f||speed>dp(700)))cancel();
                        else if(motionEnabled())spring(box,.8f,500,0).translationY(0).start();else box.setTranslationY(0);
                        break;
                }
                raw.recycle();return true;
            });
        }
    }
    private Dialog activeSheet;
    private void dismissSheet(){
        Dialog d=activeSheet;activeSheet=null;if(d==null)return;
        // Dismiss listeners are posted; save pending edits now so a recreated activity reads them.
        if(d instanceof SheetDialog&&((SheetDialog)d).onClose!=null)((SheetDialog)d).onClose.run();
        if(d.isShowing())d.dismiss();
    }
    private Runnable dismissThen(Runnable r){return ()->{dismissSheet();r.run();};}
    /** Bottom sheet anchored above the navigation bar. Tall sheets get a fixed height so lists can scroll. */
    private Dialog sheet(String title,View content,boolean tall){
        dismissSheet();
        SheetDialog d=new SheetDialog();d.requestWindowFeature(Window.FEATURE_NO_TITLE);d.setTitle(title);
        LinearLayout box=vertical();box.setBackground(topRounded(card(),R_LG+4));box.setPadding(dp(20),dp(2),dp(20),dp(16));
        FrameLayout bar=new FrameLayout(this);View handle=new View(this);handle.setBackground(rounded(palette().stroke,2));
        FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(dp(36),dp(4),Gravity.TOP|Gravity.CENTER_HORIZONTAL);hp.topMargin=dp(8);bar.addView(handle,hp);
        bar.addView(iconButton(R.drawable.ic_close,"Tutup",secondary(),d::cancel),new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.END));box.addView(bar,lp(MATCH,48));
        boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int height=tall?Math.round(getResources().getDisplayMetrics().heightPixels*(landscape?.95f:.72f)):WRAP;
        box.addView(content,new LinearLayout.LayoutParams(MATCH,tall?0:WRAP,tall?1:0));
        d.setContentView(box);d.box=box;d.dragWith(bar);
        Window w=d.getWindow();
        if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setLayout(MATCH,height);w.setGravity(Gravity.BOTTOM);w.setDimAmount(.5f);
            w.setWindowAnimations(motionEnabled()?R.style.DotSheetFade:0);if(smoothRate()>0){WindowManager.LayoutParams attrs=w.getAttributes();attrs.preferredRefreshRate=smoothRate();w.setAttributes(attrs);}w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
        d.setOnDismissListener(x->{releaseTileRequests(box);if(activeSheet==d)activeSheet=null;});
        activeSheet=d;
        // Start on the first laid-out frame: the height is known and building the window cannot eat into the motion.
        if(motionEnabled()){
            box.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){
                @Override public boolean onPreDraw(){
                    box.getViewTreeObserver().removeOnPreDrawListener(this);
                    box.setTranslationY(box.getHeight());
                    box.animate().setStartDelay(0).translationY(0).setDuration(320).setInterpolator(new android.view.animation.PathInterpolator(.05f,.7f,.1f,1f)).withLayer().start();
                    return false;
                }
            });
        }
        d.show();return d;
    }
    private void sheetRow(LinearLayout body,int res,String label,Runnable action){
        LinearLayout row=horizontal();row.setPadding(dp(4),0,dp(4),0);row.addView(icon(res,secondary()),lp(22,22));
        TextView t=text(label,16,WHITE,false);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,WRAP,1);tp.leftMargin=dp(16);row.addView(t,tp);
        row.setMinimumHeight(dp(52));row.setPadding(dp(4),dp(8),dp(4),dp(8));row.setContentDescription(label);press(row,R_SM,dismissThen(action));body.addView(row,lp(MATCH,WRAP));
    }
    private void quickAction(LinearLayout row,int res,String label,Runnable action){
        LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER_HORIZONTAL);cell.setPadding(0,dp(6),0,dp(6));
        FrameLayout bubble=new FrameLayout(this);bubble.setBackground(rounded(panel(),R_MD));bubble.addView(icon(res,primary()),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));cell.addView(bubble,lp(52,44));
        TextView t=text(label,12,MUTE,false);t.setGravity(Gravity.CENTER);t.setMaxLines(2);t.setPadding(dp(2),dp(6),dp(2),0);cell.addView(t,lp(MATCH,WRAP));
        cell.setContentDescription(label);press(cell,R_MD,dismissThen(action));row.addView(cell,new LinearLayout.LayoutParams(0,WRAP,1));
    }
    private TextView text(String s,float size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color==WHITE?primary():color==MUTE?secondary():color);v.setIncludeFontPadding(false);if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return v;}
    private void press(View v,Runnable click){press(v,R_MD,click);}
    private void press(View v,int radius,Runnable click){v.setClickable(true);v.setFocusable(true);v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,radius)));v.setOnClickListener(x->click.run());}
    private TextView pill(String s,int fg,int bg,Runnable click){
        TextView v=text(s,14,fg,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(18),dp(12),dp(18),dp(12));v.setBackground(rounded(bg,R_PILL));v.setMinHeight(dp(48));press(v,R_PILL,click);return v;
    }
    private void gap(LinearLayout l,int height){l.addView(new View(this),lp(MATCH,height));}
    /** A search is a one-off: the next visit to the drawer starts from the full list. */
    private void resetDrawerSearch(){
        if(search!=null&&search.length()>0){search.setText("");search.clearFocus();}
        else if(!lastQuery.isEmpty()){lastQuery="";drawerDataDirty=true;}
    }
    private void activateScreen(LinearLayout next,boolean isDrawer){
        if(!isDrawer){clearHeld();resetDrawerSearch();}resetMotion(screen);resetMotion(drawerPage);
        drawer=isDrawer;settingsOpen=false;root=next;screen=(LinearLayout)next.getChildAt(0);resetMotion(screen);
        // Atomic one-surface switch: no crossfade, transparent windows, or simultaneous children.
        if(screenHost.getChildCount()!=1||screenHost.getChildAt(0)!=next){
            // Do not keep downloading/decoding icons for a detached surface.
            if(screenHost.getChildCount()>0)releaseTileRequests(screenHost.getChildAt(0));
            mainHandler.removeCallbacks(retryIconLoads);
            screenHost.removeAllViews();
            if(next.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)next.getParent()).removeView(next);
            screenHost.addView(next,new FrameLayout.LayoutParams(MATCH,MATCH));screenHost.requestLayout();
        }
        applyBackdrop(next);
        if(lastSurface!=surface()){lastSurface=surface();getWindow().setBackgroundDrawable(new ColorDrawable(lastSurface));}
        next.setAlpha(1f);next.setVisibility(View.VISIBLE);next.requestFocus();if(visible)resumeVisibleIcons(next);
    }
    private void setScreen(boolean isDrawer){
        // With a wallpaper, Home (and optionally the Drawer) is transparent over the host's backdrop. Still one attached screen.
        int fill=transparentLayers(isDrawer)?Color.TRANSPARENT:surface();
        LinearLayout next=vertical();next.setFocusableInTouchMode(true);next.setLayoutTransition(null);next.setBackgroundColor(fill);
        LinearLayout layer=vertical();layer.setAlpha(1f);layer.setBackgroundColor(fill);layer.setPadding(dp(18),dp(12),dp(18),dp(10));
        next.addView(layer,new LinearLayout.LayoutParams(MATCH,MATCH));
        // A prebuilt screen is populated while detached; activateScreen attaches it later.
        if(prebuilding){drawer=isDrawer;root=next;screen=layer;return;}
        activateScreen(next,isDrawer);
    }
    private void invalidateHome(){releaseTileRequests(pins);releaseTileRequests(dock);releaseTileRequests(recentRow);homeRoot=null;pins=null;dock=null;recentRow=null;homeScroll=null;lastFavoriteRender="";lastRecentRender="";lastDockRender="";dockSlotViews.clear();}
    private void invalidateDrawer(){
        if(grid!=null&&lastQuery.trim().isEmpty())tabPositions.save(drawerFilter,grid.getFirstVisiblePosition());
        releaseTileRequests(drawerRoot);resetMotion(drawerPage);drawerRoot=null;drawerDataDirty=true;filterChips.clear();filterIds.clear();categoryPicker=null;scrollRail=null;jumpButton=null;search=null;searchShell=null;searchGap=null;grid=null;drawerPage=null;emptyState=null;calcRow=null;adapter=null;resultCount=null;
    }
    private void invalidateBoth(){invalidateHome();invalidateDrawer();}
    private boolean isDefault(){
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
    private void chooseHome(){
        try{
            if(Build.VERSION.SDK_INT>=29){RoleManager rm=getSystemService(RoleManager.class);if(rm!=null&&rm.isRoleAvailable(RoleManager.ROLE_HOME)&&!rm.isRoleHeld(RoleManager.ROLE_HOME)){startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME),50);return;}}
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        }catch(Exception e){openSettings();}
    }
    private void openSettings(){try{startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(Exception e){toast("Buka Pengaturan secara manual.");}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void hideKeyboard(){View focus=getCurrentFocus();if(focus!=null&&focus.onCheckIsTextEditor()){InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(imm!=null)imm.hideSoftInputFromWindow(focus.getWindowToken(),0);}}
    private boolean motionEnabled(){return BatteryPolicy.animations(reduceMotion,extraSaver,systemSaver,android.animation.ValueAnimator.areAnimatorsEnabled());}
    private void resetMotion(View layer){if(layer!=null){layer.animate().cancel();if(layer.getAlpha()!=1f)layer.setAlpha(1f);if(layer.getScaleX()!=1f){layer.setScaleX(1f);layer.setScaleY(1f);}if(layer.getTranslationY()!=0)layer.setTranslationY(0);if(layer.getTranslationX()!=0)layer.setTranslationX(0);if(layer==screen)syncParallax();}}
    private void settleMotion(){
        if(screen==null)return;
        if(!motionEnabled()){resetMotion(screen);return;}
        if(screen.getTranslationY()!=0){motionSettles++;spring(screen,.82f,450,0).translationY(0).setUpdateListener(parallaxUpdate).start();}
    }
    private float releaseSpeed;
    private void enterMotion(int direction){
        if(!motionEnabled()||screen==null||!visible)return;
        // Translate only the incoming layer, while a single opaque root stays attached.
        resetMotion(screen);screen.setTranslationY(direction*dp(96));screen.setAlpha(0f);
        // Kosmos: the drawer lifts off, rising and coming into focus while the sky drifts behind it.
        boolean launch=direction>0&&kosmos();if(launch){screen.setScaleX(.94f);screen.setScaleY(.94f);}
        ViewPropertyAnimator motion=spring(screen,.86f,380,Math.abs(releaseSpeed)/96f).translationY(0).alpha(1f).setUpdateListener(parallaxUpdate).withLayer();
        if(launch)motion.scaleX(1f).scaleY(1f);
        motionTransitions++;motion.start();
    }
    private boolean parallaxEnabled=true;
    private final android.animation.ValueAnimator.AnimatorUpdateListener parallaxUpdate=a->syncParallax();
    private boolean kosmos(){return themeMode==LauncherPalette.KOSMOS;}
    private float parallaxZoom(){return parallaxEnabled&&motionEnabled()?WallpaperPolicy.PARALLAX_ZOOM:1f;}
    private float appliedZoom=-1;
    /** Zoom exists only for parallax. Glass reads it when Home is built, so a change rebuilds Home. */
    private boolean refreshParallaxZoom(){
        float zoom=parallaxZoom();if(zoom==appliedZoom)return false;
        boolean first=appliedZoom<0;appliedZoom=zoom;
        if(backdrop!=null)backdrop.setZoom(zoom);
        if(!first){invalidateHome();syncParallax();}
        return !first;
    }
    /** The sky follows the moving screen at a quarter of its speed; at rest it is exactly in place. */
    private void syncParallax(){
        if(backdrop==null)return;
        backdrop.setParallax(parallaxEnabled&&motionEnabled()&&screen!=null?screen.getTranslationY():0);
    }
    private void showHome(){
        boolean animate=drawer&&!settingsOpen&&visible;
        showHomeContent();if(animate)enterMotion(-1);
    }
    private void computeDockLayout(){
        android.content.res.Configuration c=getResources().getConfiguration();
        dockVertical=c.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE&&c.smallestScreenWidthDp<600;
        homeDock.limit(DockLayout.visibleSlots(requestedDockSlots,c.screenWidthDp,c.screenHeightDp,c.smallestScreenWidthDp,dockVertical,dockLabels,DrawerAccess.button(drawerAccess)));
        int extent=dockVertical?Math.max(192,c.screenHeightDp-32):DockLayout.dockWidth(c.screenWidthDp)-12;
        dockIconSize=DockLayout.iconSize(extent,DockLayout.occupiedCells(homeDock.limit(),DrawerAccess.button(drawerAccess)));
    }
    // Native long click uses Android's hold timeout and cancels on scroll or movement.
    // Only non-interactive Home backgrounds receive this listener; app/widget actions win.
    private void bindHomeSettingsLongPress(View background){
        background.setOnLongClickListener(v->{
            if(startupFailed||drawer||settingsOpen||!visible||!v.isAttachedToWindow()||activeDockDrag!=null)return false;
            clearHeld();resetGesture();
            // Do not let the release/move from this hold activate a Settings row.
            consumeGesture=true;
            showOptions();
            return true;
        });
    }
    private int clockStyle(){return ClockStyle.resolve(savedClockStyle,themeMode==LauncherPalette.MONO,themeMode==LauncherPalette.KOSMOS);}
    private TextClock clockText(TextClock view,String format12,String format24,float size,int color){
        view.setFormat12Hour(format12);view.setFormat24Hour(format24);view.setTextSize(size);view.setTextColor(color);view.setIncludeFontPadding(false);return view;
    }
    /** Date and time for Home, or a smaller copy used as the preview in settings. */
    private LinearLayout clockBlock(int style,boolean preview){
        float scale=preview?.55f:dockVertical?.7f:1f;
        LinearLayout block=vertical();block.setPadding(dp(4),0,dp(4),0);
        boolean centered=style==ClockStyle.CENTER||style==ClockStyle.ANALOG||style==ClockStyle.ORBIT;
        if(centered)block.setGravity(Gravity.CENTER_HORIZONTAL);
        TextClock date=clockText(new TextClock(this),"EEEE, d MMMM","EEEE, d MMMM",preview?12:15,secondary());
        if(centered)date.setGravity(Gravity.CENTER);
        TextClock time;
        if(style==ClockStyle.ANALOG){
            time=clockText(new AnalogClock(this,primary(),accent(),secondary()),"h:mm","HH:mm",1,primary());
            int size=Math.round(160*scale);block.addView(time,lp(size,size));gap(block,10);block.addView(date,lp(MATCH,WRAP));
            return block;
        }
        if(style==ClockStyle.ORBIT){
            int size=Math.round(184*scale);block.addView(clockText(new OrbitClock(this,0xFFFFD27A,accent(),primary(),secondary()&0x00FFFFFF|0x66000000),"h:mm","HH:mm",1,primary()),lp(size,size));gap(block,10);
            // Digits under the orbits so the time can be read at a glance.
            time=clockText(new TextClock(this),"h:mm","HH:mm",preview?18:28,primary());time.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));time.setGravity(Gravity.CENTER);block.addView(time,lp(MATCH,WRAP));gap(block,6);block.addView(date,lp(MATCH,WRAP));
            return block;
        }
        if(style==ClockStyle.MOON){
            block.addView(date,lp(MATCH,WRAP));gap(block,8);LinearLayout row=horizontal();
            time=clockText(new TextClock(this),"h:mm","HH:mm",64*scale,primary());time.setTypeface(Typeface.create("sans-serif-thin",Typeface.NORMAL));row.addView(time,new LinearLayout.LayoutParams(0,WRAP,1));
            double phase=MoonPhase.fraction(System.currentTimeMillis());MoonView moon=new MoonView(this,0xFFE8EEF8,DockLayout.opaqueBlend(secondary(),surface(),22));
            String phaseName=MoonPhase.name(phase)+" · "+Math.round(MoonPhase.illumination(phase)*100)+"%";moon.setContentDescription(phaseName);
            int size=Math.round(64*scale);row.addView(moon,lp(size,size));block.addView(row,lp(MATCH,WRAP));gap(block,6);
            TextView label=text(phaseName,preview?11:13,MUTE,false);label.setGravity(Gravity.END);block.addView(label,lp(MATCH,WRAP));
            return block;
        }
        if(style==ClockStyle.COMPACT){
            time=clockText(new TextClock(this),"h:mm","HH:mm",36*Math.max(.8f,scale),primary());time.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            LinearLayout row=horizontal();row.addView(time,lp(WRAP,WRAP));LinearLayout.LayoutParams dateParams=new LinearLayout.LayoutParams(0,WRAP,1);dateParams.leftMargin=dp(14);row.addView(date,dateParams);block.addView(row,lp(MATCH,WRAP));
            return block;
        }
        block.addView(date,lp(MATCH,WRAP));gap(block,8);
        if(style==ClockStyle.STACKED){
            time=clockText(new TextClock(this),"hh\nmm","HH\nmm",72*scale,primary());time.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));time.setLineSpacing(0,.9f);
        }else{
            time=clockText(style==ClockStyle.DOTS?new DotMatrixClock(this):new TextClock(this),"h:mm","HH:mm",(style==ClockStyle.BOLD?72:64)*scale,style==ClockStyle.BOLD?accent():primary());
            time.setTypeface(Typeface.create(style==ClockStyle.BOLD?"sans-serif-black":style==ClockStyle.CENTER?"sans-serif-thin":"sans-serif-light",Typeface.NORMAL));
            if(centered)time.setGravity(Gravity.CENTER);
        }
        block.addView(time,lp(MATCH,WRAP));
        if(style==ClockStyle.DOTS){gap(block,8);View markLine=new View(this);markLine.setBackground(rounded(accent(),2));block.addView(markLine,lp(28,3));}
        return block;
    }
    private Drawable glassOrFill(View owner,int color,int transparency,boolean glass,int corner){
        int fill=(color&0xFFFFFF)|((100-transparency)*255/100<<24);
        if(!glass)return rounded(fill,corner);
        owner.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->v.invalidate());
        return new GlassDrawable(owner,screenHost,wallpaperBitmap!=null?wallpaperBlur:backdropBitmap()!=null?spaceBlur:null,fill,backdropDim(),dp(corner),Math.max(1,dp(1)),parallaxZoom());
    }
    private void showHomeContent(){
        hideKeyboard();computeDockLayout();
        boolean defaultNow=isDefault();
        if(homeRoot!=null&&defaultAtRender==defaultNow){activateScreen(homeRoot,false);renderFavorites();return;}
        invalidateHome();setScreen(false);homeRoot=root;homeBuilds++;lastFavoriteRender="";lastRecentRender="";lastDockRender="";dockSlotViews.clear();
        screen.setPadding(dp(16),dp(10),dp(16),dp(8));
        LinearLayout homeContent=vertical(),dockColumn=null;
        bindHomeSettingsLongPress(screen);bindHomeSettingsLongPress(homeContent);
        if(dockVertical){
            LinearLayout landscape=horizontal();landscape.setGravity(Gravity.TOP);
            dockColumn=vertical();dockColumn.setGravity(Gravity.CENTER);LinearLayout.LayoutParams side=lp(96,MATCH);
            if(dockLeft){side.rightMargin=dp(10);landscape.addView(dockColumn,side);landscape.addView(homeContent,new LinearLayout.LayoutParams(0,MATCH,1));}
            else{landscape.addView(homeContent,new LinearLayout.LayoutParams(0,MATCH,1));side.leftMargin=dp(10);landscape.addView(dockColumn,side);}
            screen.addView(landscape,lp(MATCH,MATCH));
        }else screen.addView(homeContent,lp(MATCH,MATCH));
        LinearLayout top=horizontal();
        LinearLayout wordmark=vertical();TextView mark=text("",22,WHITE,true);mark.setLetterSpacing(-.04f);
        SpannableString word=new SpannableString("dot.");word.setSpan(new android.text.style.ForegroundColorSpan(accent()),3,4,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);mark.setText(word);wordmark.addView(mark);
        wordmark.setMinimumHeight(dp(48));wordmark.setGravity(Gravity.CENTER_VERTICAL);
        wordmark.setContentDescription("Dot Launcher. Tahan untuk membuka pengaturan launcher");
        bindHomeSettingsLongPress(wordmark);bindHomeSettingsLongPress(top);
        top.addView(wordmark,new LinearLayout.LayoutParams(0,WRAP,1));homeContent.addView(top,lp(MATCH,WRAP));
        if(showClock){
            gap(homeContent,16);
            LinearLayout timeBlock=clockBlock(clockStyle(),false);
            if(clockGlass){timeBlock.setPadding(dp(18),dp(16),dp(18),dp(16));timeBlock.setBackground(glassOrFill(timeBlock,card(),65,true,R_LG+4));}
            bindHomeSettingsLongPress(timeBlock);homeContent.addView(timeBlock,lp(MATCH,WRAP));gap(homeContent,20);
        }else gap(homeContent,12);
        defaultAtRender=defaultNow;
        if(!defaultAtRender){
            LinearLayout banner=horizontal();banner.setBackground(rounded(card(),R_MD));banner.setPadding(dp(16),dp(8),dp(8),dp(8));
            // Stack on narrow screens or large text so neither the note nor the button is cut off.
            android.content.res.Configuration config=getResources().getConfiguration();boolean stacked=config.fontScale>1.15f||config.screenWidthDp<360;
            TextView note=text("Dot belum jadi launcher utama",14,WHITE,false);TextView choose=pill("Jadikan utama",INK,accent(),this::chooseHome);choose.setTextSize(13);
            if(stacked){banner.setOrientation(LinearLayout.VERTICAL);banner.setPadding(dp(16),dp(12),dp(16),dp(8));banner.addView(note,lp(MATCH,WRAP));gap(banner,8);banner.addView(choose,lp(MATCH,WRAP));}
            else{banner.addView(note,new LinearLayout.LayoutParams(0,WRAP,1));banner.addView(choose,lp(WRAP,WRAP));}
            homeContent.addView(banner,lp(MATCH,WRAP));gap(homeContent,12);
        }
        // Weighted central area keeps the dock and search at thumb height, even at large font scales.
        ScrollView content=new ScrollView(this);homeScroll=content;content.setFillViewport(true);content.setVerticalScrollBarEnabled(false);LinearLayout body=vertical();
        if(widgetId>=0)renderWidget(body);
        pins=null;recentRow=null;
        if(showShortcuts){
            body.addView(sectionHeader("Pintasan","Kelola",()->openDrawerFilter(1)),lp(MATCH,WRAP));
            pins=vertical();body.addView(pins,lp(MATCH,WRAP));if(showRecents)gap(body,16);
        }
        if(showRecents){
            boolean recentTab=DrawerTabs.enabled(drawerTabMask,DrawerTabs.RECENT);
            body.addView(sectionHeader("Terakhir dibuka",recentTab?"Lihat semua":null,()->openDrawerFilter(2)),lp(MATCH,WRAP));
            recentRow=horizontal();body.addView(recentRow,lp(MATCH,WRAP));
        }
        // fillViewport makes the body cover the otherwise empty middle of Home.
        bindHomeSettingsLongPress(body);
        content.addView(body);homeContent.addView(content,new LinearLayout.LayoutParams(MATCH,0,1));
        gap(homeContent,8);
        if(DrawerAccess.swipe(drawerAccess)&&!homeSearchEnabled&&!DrawerAccess.button(drawerAccess)){
            TextView hint=text("Geser ke atas untuk aplikasi",12,MUTE,false);hint.setGravity(Gravity.CENTER);endIcon(hint,R.drawable.ic_arrow_up,secondary());hint.setContentDescription("Geser ke atas untuk membuka laci aplikasi");hint.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            hint.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(host,info);info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(R.id.action_open_drawer,"Buka laci aplikasi"));}@Override public boolean performAccessibilityAction(View host,int action,Bundle args){if(action==R.id.action_open_drawer){showDrawer(false);return true;}return super.performAccessibilityAction(host,action,args);}});
            hint.setGravity(Gravity.CENTER);LinearLayout.LayoutParams hintParams=lp(WRAP,36);hintParams.gravity=Gravity.CENTER_HORIZONTAL;homeContent.addView(hint,hintParams);
        }
        LinearLayout dockArea=dockVertical?dockColumn:homeContent;
        dock=dockVertical?vertical():horizontal();dock.setGravity(Gravity.CENTER);dock.setPadding(dp(6),dp(4),dp(6),dp(4));
        dock.setBackground(glassOrFill(dock,DockLayout.opaqueBlend(panel(),surface(),80),dockTransparency,dockGlass,28));
        if(kosmos())dock.setForeground(new EdgeGlowDrawable(accent(),dp(28),Math.max(1,dp(1.2f))));
        // Keep Home minimal. A background long press or Settings can enter edit mode.
        dock.setOnLongClickListener(v->{setDockEdit(!dockEdit);return true;});
        if(dockVertical){dockArea.addView(dock,new LinearLayout.LayoutParams(MATCH,0,1));}
        else{
            LinearLayout.LayoutParams dockParams=lp(DockLayout.dockWidth(getResources().getConfiguration().screenWidthDp),DockLayout.dockHeight(dockLabels));dockParams.gravity=Gravity.CENTER_HORIZONTAL;
            dockArea.addView(dock,dockParams);
        }
        gap(homeContent,8);
        // Search belongs below the dock. The optional drawer icon is in the dock row itself.
        if(homeSearchEnabled){
            LinearLayout finder=horizontal();finder.setGravity(Gravity.CENTER_VERTICAL);finder.setBackground(rounded(card(),R_PILL+4));finder.setPadding(dp(18),0,dp(16),0);
            finder.addView(icon(R.drawable.ic_search,secondary()),lp(20,20));
            TextView find=text("Cari aplikasi",15,MUTE,false);find.setGravity(Gravity.CENTER_VERTICAL);find.setPadding(dp(12),0,0,0);finder.addView(find,new LinearLayout.LayoutParams(0,dp(56),1));
            finder.setContentDescription("Cari aplikasi");press(finder,R_PILL+4,()->showDrawer(true));homeContent.addView(finder,lp(MATCH,56));
        }
        renderFavorites();
    }
    private void openDrawerFilter(int filter){showDrawer(false);if(search!=null&&!lastQuery.isEmpty())search.setText("");setFilter(filter);}
    private App find(String key){return appByKey.get(key);}
    private int categoryOf(App app){Integer override=categoryOverrides.get(app.key());return override==null?app.category:override;}
    private void saveCategories(){
        JSONObject data=new JSONObject();try{for(Map.Entry<String,Integer> e:categoryOverrides.entrySet())data.put(e.getKey(),e.getValue());}catch(JSONException ignored){}
        prefs.edit().putString("category_overrides",data.toString()).apply();
    }
    private void changeCategory(App app){
        String[] labels=new String[AppCategories.COUNT+1];labels[0]="Otomatis ("+AppCategories.label(app.category)+")";
        for(int i=0;i<AppCategories.COUNT;i++)labels[i+1]=AppCategories.label(i);
        int selected=categoryOverrides.containsKey(app.key())?categoryOverrides.get(app.key())+1:0;
        dialog().setTitle("Kategori "+app.label).setSingleChoiceItems(labels,selected,(d,which)->{
            if(which==0)categoryOverrides.remove(app.key());else categoryOverrides.put(app.key(),which-1);
            saveCategories();refreshVisible();d.dismiss();
        }).setNegativeButton("Batal",null).show();
    }
    private void selectCategory(){
        int[] counts=new int[AppCategories.COUNT];int total=0;
        for(App a:apps)if(!hidden.contains(a.key())){counts[categoryOf(a)]++;total++;}
        String[] options=new String[AppCategories.COUNT+1];options[0]="Semua kategori ("+total+")";
        for(int i=0;i<AppCategories.COUNT;i++)options[i+1]=AppCategories.label(i)+" ("+counts[i]+")";
        dialog().setTitle("Pilih kategori").setSingleChoiceItems(options,selectedCategory+1,(d,which)->{
            selectedCategory=which-1;prefs.edit().putInt("selected_category",selectedCategory).apply();
            applyFilter(lastQuery);if(grid!=null)grid.setSelection(0);d.dismiss();
        }).setNegativeButton("Batal",null).show();
    }
    private String appSignature(ArrayList<App> items){
        StringBuilder b=new StringBuilder().append(iconGeneration).append('|').append(showLabels);
        for(App a:items)b.append('|').append(a.key()).append(':').append(a.label);return b.toString();
    }
    private void renderFavorites(){
        if(drawer||settingsOpen||dock==null)return;
        ArrayList<App> selected=new ArrayList<>();
        for(String k:favorites){App a=find(k);if(a!=null&&!hidden.contains(k)&&!homeDock.containsApp(k))selected.add(a);}
        String favoriteSignature=appSignature(selected);
        if(!favoriteSignature.equals(lastFavoriteRender)){
            lastFavoriteRender=favoriteSignature;
            releaseTileRequests(pins);
            if(pins!=null){pins.removeAllViews();int rows=selected.size()>4?2:1;
                for(int row=0;row<rows;row++){LinearLayout favoritesRow=horizontal();for(int col=0;col<4;col++){int i=row*4+col;addHomeSlot(favoritesRow,i<selected.size()?selected.get(i):null);}pins.addView(favoritesRow,lp(MATCH,WRAP));}}
        }
        renderDock();
        if(recentRow==null)return;
        ArrayList<App> recents=new ArrayList<>();
        for(String k:recent){App a=find(k);if(a!=null&&!hidden.contains(k)){recents.add(a);if(recents.size()==4)break;}}
        String recentSignature=appSignature(recents);
        if(recentSignature.equals(lastRecentRender))return;
        lastRecentRender=recentSignature;releaseTileRequests(recentRow);recentRow.removeAllViews();
        int n=0;for(App a:recents){addHomeSlot(recentRow,a);n++;}
        if(n==0){TextView hint=text(recordHistory?"Aplikasi yang dibuka lewat Dot muncul di sini.":"Pencatatan riwayat nonaktif. Aktifkan di Aplikasi & data.",13,MUTE,false);hint.setPadding(dp(16),dp(14),dp(16),dp(14));hint.setBackground(rounded(card(),R_MD));recentRow.addView(hint,lp(MATCH,WRAP));}
        else while(n++<4)recentRow.addView(new View(this),new LinearLayout.LayoutParams(0,tileHeight(true),1));
    }
    private void initializeDockFromFavorites(){
        if(dockInitialized)return;ArrayList<String> eligible=new ArrayList<>();for(String key:favorites)if(!hidden.contains(key))eligible.add(key);
        int limit=homeDock.limit();homeDock.limit(4);homeDock.seed(eligible);homeDock.limit(limit);dockInitialized=true;saveDock();
    }
    private void saveDock(){
        JSONArray j=new JSONArray();for(String key:homeDock.snapshot())j.put(key);JSONObject folders=new JSONObject(),swipes=new JSONObject();
        try{for(DockModel.Folder f:homeDock.allFolders()){JSONObject v=new JSONObject();v.put("name",f.name);v.put("apps",new JSONArray(f.apps));folders.put(f.id,v);}for(Map.Entry<String,String> e:dockSwipeActions.entrySet())swipes.put(e.getKey(),e.getValue());}catch(JSONException ignored){}
        prefs.edit().putString("dock_slots",j.toString()).putString("dock_folders",folders.toString()).putString("dock_swipe_actions",swipes.toString()).apply();lastDockRender="";
    }
    private String dockLabel(int slot){
        String key=homeDock.get(slot);if(key.isEmpty())return "Kosong";DockModel.Folder folder=homeDock.folder(key);if(folder!=null)return folder.name;App app=find(key);return app==null?"Tidak tersedia":app.label;
    }
    private void setDockEdit(boolean enabled){
        dockEdit=enabled;lastDockRender="";renderDock();
        if(enabled)toast("Mode edit Dock · pilih slot kosong, tekan Back untuk selesai.");
    }
    private void openDockEdit(){showHomeContent();setDockEdit(true);}
    private void renderDock(){
        if(drawer||settingsOpen||dock==null)return;
        ArrayList<App> appsInDock=new ArrayList<>();for(String key:homeDock.snapshot()){App a=find(key);if(a!=null&&!hidden.contains(key))appsInDock.add(a);DockModel.Folder f=homeDock.folder(key);if(f!=null)for(String member:f.apps){App m=find(member);if(m!=null)appsInDock.add(m);}}
        String signature=homeDock.signature()+appSignature(appsInDock)+dockEdit+dockLabels+homeDock.limit()+updatingPackages;
        if(signature.equals(lastDockRender))return;lastDockRender=signature;
        releaseTileRequests(dock);dock.removeAllViews();dockSlotViews.clear();highlightedDockSlot=-1;
        for(int i=0;i<homeDock.limit();i++){
            if(DrawerAccess.button(drawerAccess)&&i==DockLayout.buttonInsertion(homeDock.limit()))addDrawerSlot();
            App a=find(homeDock.get(i));if(a!=null&&hidden.contains(a.key()))a=null;addDockSlot(i,a);
        }

    }
    private void addDockSlot(int index,App a){
        String entry=homeDock.get(index);DockModel.Folder folder=homeDock.folder(entry);
        LinearLayout slot=vertical();slot.setGravity(Gravity.CENTER);slot.setPadding(dp(1),dp(2),dp(1),dp(2));
        final boolean labels=dockLabels&&!dockVertical;
        if(entry.isEmpty()){
            if(dockEdit){FrameLayout plus=new FrameLayout(this);GradientDrawable dash=rounded(card(),R_MD);dash.setStroke(dp(1),secondary(),dp(4),dp(3));plus.setBackground(dash);plus.addView(emptySlotMark(),new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER));slot.addView(plus,lp(dockIconSize,dockIconSize));press(slot,()->chooseAppForDockSlot(index));slot.setContentDescription("Slot Dock kosong "+(index+1)+" dari "+homeDock.limit());}
            else{slot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        }else{
            View icon;
            if(folder!=null){
                LinearLayout folderIcon=vertical();folderIcon.setGravity(Gravity.CENTER);folderIcon.setBackground(kosmos()?planet(false,false):rounded(folderPlate(),18));
                for(int row=0;row<2;row++){LinearLayout pair=horizontal();pair.setGravity(Gravity.CENTER);
                    for(int col=0;col<2;col++){int n=row*2+col;ImageView mini=new ImageView(this);mini.setScaleType(ImageView.ScaleType.FIT_CENTER);mini.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                        int size=kosmos()?KosmosShapes.miniIcon(dockIconSize):Math.max(12,(dockIconSize-10)/2);pair.addView(mini,lp(size,size));if(n<folder.apps.size()){App m=find(folder.apps.get(n));if(m!=null&&!hidden.contains(m.key()))bindIcon(mini,m);}}
                    folderIcon.addView(pair,lp(WRAP,WRAP));}
                icon=folderIcon;
            }else if(a!=null){
                ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                boolean updating=updatingPackages.contains(a.component.getPackageName());
                if(updating||themeMode==LauncherPalette.MONO&&monoIcons)image.setColorFilter(GRAYSCALE);
                if(updating)image.setAlpha(.55f);bindIcon(image,a);
                if(updating){FrameLayout box=new FrameLayout(this);box.addView(image,new FrameLayout.LayoutParams(MATCH,MATCH));ProgressBar busy=new ProgressBar(this,null,android.R.attr.progressBarStyleSmall);busy.setIndeterminate(true);busy.setIndeterminateTintList(ColorStateList.valueOf(accent()));busy.setBackground(rounded(card(),9));busy.setPadding(dp(2),dp(2),dp(2),dp(2));FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(18),dp(18),Gravity.BOTTOM|Gravity.RIGHT);box.addView(busy,bp);icon=box;}else icon=image;
            }else{TextView unavailable=text("?",22,MUTE,true);unavailable.setGravity(Gravity.CENTER);unavailable.setBackground(rounded(card(),R_MD));icon=unavailable;}
            slot.addView(icon,lp(dockIconSize,dockIconSize));String name=dockLabel(index);
            if(labels){TextView title=text(name,11,WHITE,false);title.setGravity(Gravity.CENTER);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);title.setPadding(0,dp(4),0,0);slot.addView(title,lp(MATCH,WRAP));}
            slot.setContentDescription(name+", posisi "+(index+1)+" dari "+homeDock.limit()+(a!=null&&updatingPackages.contains(a.component.getPackageName())?", sedang diperbarui":""));
            press(slot,()->{if(folder!=null)openFolder(folder,icon);else if(a!=null)launch(a,icon);else toast("Aplikasi belum tersedia");});
            slot.setOnTouchListener((v,e)->{
                if(motionEnabled()){
                    int action=e.getActionMasked();float scale=action==MotionEvent.ACTION_DOWN?.92f:action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL?1f:-1;
                    if(scale>0)v.animate().scaleX(scale).scaleY(scale).setDuration(100).setInterpolator(motionEase).start();
                }return false;
            });
            slot.setOnLongClickListener(v->{if(homeDockTouchDown){heldDockEntry=entry;heldDrawerApp=a;heldDrawerSource=icon;dragAttempted=false;scaleTo(icon,1.22f);}else if(folder!=null)folderMenu(folder);else if(a!=null)appMenu(a);else manageDock();return true;});
            slot.setAccessibilityDelegate(new View.AccessibilityDelegate(){
                @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                    super.onInitializeAccessibilityNodeInfo(host,info);if(index>0)info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(DOCK_MOVE_LEFT,"Pindah ke posisi "+index));if(index+1<homeDock.limit())info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(DOCK_MOVE_RIGHT,"Pindah ke posisi "+(index+2)));
                }
                @Override public boolean performAccessibilityAction(View host,int action,Bundle args){
                    if(action==DOCK_MOVE_LEFT||action==DOCK_MOVE_RIGHT){moveDockEntry(entry,index+(action==DOCK_MOVE_LEFT?-1:1));return true;}return super.performAccessibilityAction(host,action,args);
                }
            });
        }
        dockSlotViews.add(slot);dock.addView(slot,dockVertical?new LinearLayout.LayoutParams(MATCH,0,1):new LinearLayout.LayoutParams(0,MATCH,1));
    }
    private void removeUninstalledDockApps(String pkg){
        boolean changed=false;ArrayList<String> keys=new ArrayList<>();Collections.addAll(keys,homeDock.snapshot());for(DockModel.Folder f:homeDock.allFolders())keys.addAll(f.apps);
        for(String key:keys){ComponentName c=ComponentName.unflattenFromString(ProfileKey.component(key));if(!ProfileKey.additional(key)&&c!=null&&pkg.equals(c.getPackageName())){changed|=homeDock.remove(key);dockSwipeActions.remove(key);}}
        if(changed)saveDock();
        boolean foldersTouched=false;ArrayList<String> members=new ArrayList<>();for(DrawerFolders.Folder f:drawerFolders.all())members.addAll(f.apps);
        for(String key:members){ComponentName c=ComponentName.unflattenFromString(ProfileKey.component(key));if(!ProfileKey.additional(key)&&c!=null&&pkg.equals(c.getPackageName()))foldersTouched|=drawerFolders.remove(key);}
        if(foldersTouched)saveFolders();
    }
    /** Drops folder members uninstalled while Dot was not running. Other profiles may simply not be visible yet. */
    private void pruneFolderMembers(){
        ArrayList<String> members=new ArrayList<>();for(DrawerFolders.Folder f:drawerFolders.all())members.addAll(f.apps);for(DockModel.Folder f:homeDock.allFolders())members.addAll(f.apps);
        boolean drawerTouched=false,dockTouched=false;
        for(String key:members){
            if(ProfileKey.additional(key)||appByKey.containsKey(key))continue;
            ComponentName c=ComponentName.unflattenFromString(ProfileKey.component(key));if(c==null)continue;
            try{getPackageManager().getPackageInfo(c.getPackageName(),0);}
            catch(PackageManager.NameNotFoundException gone){
                if(updatingPackages.contains(c.getPackageName()))continue;
                drawerTouched|=drawerFolders.remove(key);
                if(homeDock.indexOf(key)<0)dockTouched|=homeDock.remove(key);
            }catch(RuntimeException ignored){}
        }
        if(drawerTouched){saveFolders();drawerDataDirty=true;}
        if(dockTouched){saveDock();drawerDataDirty=true;}
    }
    private void openFolder(DockModel.Folder folder){openFolder(folder,null);}
    private ArrayList<App> visibleApps(Collection<String> keys){
        ArrayList<App> list=new ArrayList<>();for(String key:keys){App a=find(key);if(a!=null&&!hidden.contains(key))list.add(a);}return list;
    }
    private void openFolder(DockModel.Folder folder,View origin){
        showFolderPopup(folder.name,visibleApps(folder.apps),origin,
            name->{if(!name.isEmpty()&&!name.equals(folder.name)){folder.name=name.substring(0,Math.min(DrawerFolders.MAX_NAME,name.length()));dockChanged();}},
            ()->editDockFolder(folder.id),()->folderMenu(folder));
    }
    private void editDockFolder(String id){
        DockModel.Folder folder=homeDock.folder(id);if(folder==null)return;
        pickApps("Atur aplikasi","Simpan",null,folder.apps,DockModel.MAX_FOLDER,(name,keys)->{
            homeDock.setFolderApps(id,keys);dockChanged();DockModel.Folder now=homeDock.folder(id);if(now!=null)openFolder(now,null);
        });
    }
    private void folderMenu(DockModel.Folder folder){
        folderActions(folder.name,()->openFolder(folder,null),()->editDockFolder(folder.id),
            ()->askFolderName("Ubah nama folder",folder.name,name->{folder.name=DrawerFolders.clean(name);dockChanged();}),
            ()->dialog().setTitle("Hapus folder "+folder.name+"?").setMessage("Hanya menghapus pintasan Dock, bukan aplikasinya.").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,w)->{homeDock.remove(folder.id);dockChanged();}).show());
    }
    private void moveDockEntry(String entry,int target){
        int old=homeDock.indexOf(entry);if(!homeDock.valid(target)||old<0||old==target)return;
        if(homeDock.place(entry,target,false)){dockChanged();animateDockMove(old,target);}
    }
    private void animateDockMove(int old,int target){
        if(!motionEnabled()||dock==null||old<0||target<0||old>=dockSlotViews.size()||target>=dockSlotViews.size())return;
        View from=dockSlotViews.get(old),to=dockSlotViews.get(target);
        to.post(()->{if(!motionEnabled()||!to.isAttachedToWindow()||!from.isAttachedToWindow())return;
            float delta=dockVertical?from.getTop()-to.getTop():from.getLeft()-to.getLeft();
            if(dockVertical){to.setTranslationY(delta);spring(to,.75f,420,0).translationY(0).start();}
            else{to.setTranslationX(delta);spring(to,.75f,420,0).translationX(0).start();}
        });
    }
    private void chooseAppForDockSlot(int slot){
        pickApp("Aplikasi untuk Dock slot "+(slot+1),null,app->putDockApp(app,slot));
    }
    private void manageDock(){
        String[] slots=new String[homeDock.limit()];for(int i=0;i<slots.length;i++)slots[i]="Slot "+(i+1)+" · "+dockLabel(i);
        dialog().setTitle("Kelola Dock").setItems(slots,(d,slot)->{
            if(homeDock.get(slot).isEmpty()){chooseAppForDockSlot(slot);return;}DockModel.Folder f=homeDock.folder(homeDock.get(slot));if(f!=null){folderMenu(f);return;}
            dialog().setTitle(dockLabel(slot)).setItems(new String[]{"Ganti aplikasi","Hapus dari Dock"},(dialog,action)->{
                if(action==0)chooseAppForDockSlot(slot);else{homeDock.remove(homeDock.get(slot));dockChanged();toast("Dihapus dari Dock");}
            }).setNegativeButton("Batal",null).show();
        }).setNegativeButton("Tutup",null).show();
    }
    private void addToDock(App app){
        if(homeDock.containsApp(app.key())){toast("Sudah ada di Dock");return;}
        int free=homeDock.firstEmpty();if(free>=0){putDockApp(app,free);return;}
        toast("Dock penuh. Kosongkan slot atau seret ikon ke ikon untuk folder.");
    }
    private void putDockApp(App app,int slot){
        if(app==null||!homeDock.valid(slot)||hidden.contains(app.key())||find(app.key())==null){toast("Aplikasi tidak tersedia");return;}
        int existing=homeDock.indexOf(app.key());
        if(existing==slot){toast("Sudah di slot ini");return;}
        if(existing<0&&!homeDock.get(slot).isEmpty()){
            String previous=homeDock.get(slot);dialog().setTitle("Ganti "+dockLabel(slot)+"?")
                    .setMessage("Tempatkan "+app.label+" di Dock slot "+(slot+1)+". Favorit dan aplikasi lain tidak dihapus.")
                    .setNegativeButton("Batal",null).setPositiveButton("Ganti",(d,w)->{if(previous.equals(homeDock.get(slot))&&find(app.key())!=null&&!hidden.contains(app.key())){if(homeDock.place(app.key(),slot,true)){dockChanged();toast("Dock diperbarui");}}}).show();
        }else if(homeDock.place(app.key(),slot,false)){dockChanged();toast("Dock diperbarui");}
    }
    private void dockChanged(){dockInitialized=true;saveDock();refreshVisible();}
    private int dockSlotAt(float x,float y){
        if(screenHost==null)return -1;int[] host=new int[2];screenHost.getLocationOnScreen(host);return dockSlotAtRaw(x+host[0],y+host[1]);
    }
    private int dockSlotAtRaw(float rawX,float rawY){
        if(dock==null||drawer||settingsOpen||screenHost==null)return -1;
        int[] slotPos=new int[2];
        for(int i=0;i<dockSlotViews.size();i++){View slot=dockSlotViews.get(i);if(!slot.isAttachedToWindow())continue;slot.getLocationOnScreen(slotPos);
            if(rawX>=slotPos[0]&&rawX<slotPos[0]+slot.getWidth()&&rawY>=slotPos[1]&&rawY<slotPos[1]+slot.getHeight())return i;}
        return -1;
    }
    private void highlightDock(int index){
        if(highlightedDockSlot==index)return;
        if(highlightedDockSlot>=0&&highlightedDockSlot<dockSlotViews.size()){dockSlotViews.get(highlightedDockSlot).setBackground(null);scaleTo(slotIcon(highlightedDockSlot),1f);}
        highlightedDockSlot=index;if(index>=0&&index<dockSlotViews.size()){GradientDrawable highlight=rounded(0x337C94B8,R_MD);highlight.setStroke(dp(1),accent());dockSlotViews.get(index).setBackground(highlight);scaleTo(slotIcon(index),1.18f);dockSlotViews.get(index).performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);}
    }
    private View liftView(View source){return source!=null&&source.getTag() instanceof Tile?((Tile)source.getTag()).icon:source;}
    private void clearHeld(){if(heldDrawerSource!=null)scaleTo(liftView(heldDrawerSource),1f);heldDrawerApp=null;heldDockEntry=null;heldDrawerSource=null;drawerTouchDown=false;homeDockTouchDown=false;dragAttempted=false;}
    private boolean startDockDrag(){
        App app=heldDrawerApp;View source=heldDrawerSource;String entry=heldDockEntry!=null?heldDockEntry:app==null?null:app.key();
        if(entry==null||source==null||!source.isAttachedToWindow()||settingsOpen||(find(entry)==null&&homeDock.folder(entry)==null))return false;
        boolean fromDrawer=drawer;DockDrag drag=new DockDrag(entry,fromDrawer);activeDockDrag=drag;dragAttempted=true;
        View shadow=source.getTag() instanceof Tile?((Tile)source.getTag()).icon:source;
        try{
            if(!screenHost.startDragAndDrop(ClipData.newPlainText("Dot Dock",""),new LiftShadow(shadow),drag,0)){activeDockDrag=null;return false;}
        }catch(RuntimeException e){activeDockDrag=null;return false;}
        clearHeld();resetGesture();if(fromDrawer)showHomeContent();dockEdit=true;lastDockRender="";renderDock();
        // Fade only: translating Home would move the drop targets while the finger is over them.
        if(fromDrawer&&motionEnabled()&&screen!=null){screen.setAlpha(.3f);screen.animate().setUpdateListener(null).alpha(1f).setStartDelay(0).setDuration(220).setInterpolator(motionEase).start();}
        int from=homeDock.indexOf(entry);if(from>=0&&from<dockSlotViews.size()){View child=slotIcon(from);if(child!=null)child.setAlpha(.3f);}
        return true;
    }
    /** Enlarged drag shadow held slightly above the finger so the icon stays visible. */
    private static final class LiftShadow extends View.DragShadowBuilder {
        private static final float SCALE=1.25f;
        LiftShadow(View v){super(v);}
        @Override public void onProvideShadowMetrics(android.graphics.Point size,android.graphics.Point touch){
            View v=getView();int w=Math.max(1,Math.round(v.getWidth()*SCALE)),h=Math.max(1,Math.round(v.getHeight()*SCALE));
            size.set(w,h);touch.set(w/2,Math.round(h*.75f));
        }
        @Override public void onDrawShadow(Canvas canvas){canvas.scale(SCALE,SCALE);getView().draw(canvas);}
    }
    private View slotIcon(int index){
        if(index<0||index>=dockSlotViews.size())return null;View slot=dockSlotViews.get(index);
        return slot instanceof ViewGroup&&((ViewGroup)slot).getChildCount()>0?((ViewGroup)slot).getChildAt(0):null;
    }
    private boolean handleDockDrag(View view,DragEvent event){
        Object token=event.getLocalState();
        // The OS may omit local state on an ENDED event. Clear any accepted local session safely.
        if(event.getAction()==DragEvent.ACTION_DRAG_ENDED&&token==null&&activeDockDrag!=null)token=activeDockDrag;
        if(!(token instanceof DockDrag)||token!=activeDockDrag)return false;DockDrag drag=(DockDrag)token;
        switch(event.getAction()){
            case DragEvent.ACTION_DRAG_STARTED:return true;
            case DragEvent.ACTION_DRAG_LOCATION:highlightDock(dockSlotAt(event.getX(),event.getY()));return true;
            case DragEvent.ACTION_DRAG_EXITED:highlightDock(-1);return true;
            case DragEvent.ACTION_DROP:
                int slot=dockSlotAt(event.getX(),event.getY());App app=find(drag.key);highlightDock(-1);
                if(slot<0||(app==null&&homeDock.folder(drag.key)==null)||hidden.contains(drag.key))return false;
                String occupant=homeDock.get(slot);int old=homeDock.indexOf(drag.key);
                if(old==slot){drag.dropped=true;return true;}
                boolean changed=false;
                if(occupant.isEmpty())changed=homeDock.place(drag.key,slot,false);
                else if(app!=null&&isIconDrop(slot,event.getX(),event.getY()))changed=homeDock.folderDrop(drag.key,slot);
                if(!changed){toast("Slot penuh. Geser ke slot kosong atau tepat ke ikon untuk folder.");return false;}
                drag.dropped=true;drag.oldSlot=old;drag.targetSlot=slot;dockChanged();return true;
            case DragEvent.ACTION_DRAG_ENDED:
                highlightDock(-1);activeDockDrag=null;clearHeld();resetGesture();
                dockEdit=false;lastDockRender="";if(visible&&!drawer&&!settingsOpen){renderDock();if(drag.dropped&&drag.oldSlot>=0)animateDockMove(drag.oldSlot,drag.targetSlot);else if(drag.dropped)popIn(slotIcon(drag.targetSlot),1.3f);}
                if(!drag.dropped&&drag.fromDrawer&&visible&&!drawer&&!settingsOpen&&!isFinishing())showDrawer(false);
                return true;
            default:return true;
        }
    }
    private boolean isIconDrop(int index,float x,float y){
        if(index<0||index>=dockSlotViews.size())return false;
        View slot=dockSlotViews.get(index);if(!(slot instanceof LinearLayout)||((LinearLayout)slot).getChildCount()==0)return false;
        View icon=((LinearLayout)slot).getChildAt(0);int[] host=new int[2],pos=new int[2];screenHost.getLocationOnScreen(host);icon.getLocationOnScreen(pos);
        float rx=x+host[0],ry=y+host[1];return rx>=pos[0]&&rx<pos[0]+icon.getWidth()&&ry>=pos[1]&&ry<pos[1]+icon.getHeight();
    }
    private void addDrawerSlot(){
        LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(1),dp(2),dp(1),dp(2));
        DrawerGlyph glyph=new DrawerGlyph(this,accent());glyph.setBackground(rounded(card(),R_MD));tile.addView(glyph,lp(dockIconSize,dockIconSize));
        if(dockLabels&&!dockVertical){TextView label=text("Aplikasi",11,WHITE,false);label.setGravity(Gravity.CENTER);label.setMaxLines(1);label.setEllipsize(TextUtils.TruncateAt.END);label.setPadding(0,dp(4),0,0);tile.addView(label,lp(MATCH,WRAP));}
        tile.setContentDescription("Buka laci aplikasi");press(tile,()->showDrawer(false));
        // Dedicated action, deliberately excluded from dockSlotViews and drop targets.
        dock.addView(tile,dockVertical?new LinearLayout.LayoutParams(MATCH,0,1):new LinearLayout.LayoutParams(0,MATCH,1));
    }
    /** Empty slots show a plus, or a small star on Kosmos. The action is the same. */
    private ImageView emptySlotMark(){return kosmos()?icon(R.drawable.ic_sparkle,accent()):icon(R.drawable.ic_plus,secondary());}
    private PlanetDrawable planet(boolean front,boolean ring){
        return new PlanetDrawable(DockLayout.opaqueBlend(accent(),panel(),55),DockLayout.opaqueBlend(accent(),surface(),12),ring?(accent()&0xFFFFFF)|0x99000000:0,front,Math.max(1,dp(1.2f)));
    }
    private void addHomeSlot(LinearLayout row,App a){
        View v;
        if(a==null){
            // Subtle dashed placeholder instead of a filled button, so empty slots do not compete with icons.
            FrameLayout plus=new FrameLayout(this);GradientDrawable dash=new GradientDrawable();dash.setShape(GradientDrawable.OVAL);dash.setStroke(dp(1),palette().stroke,dp(4),dp(3));plus.setBackground(dash);
            plus.addView(emptySlotMark(),new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER));plus.setContentDescription("Tambah aplikasi favorit");press(plus,24,()->openDrawerFilter(0));
            LinearLayout wrap=vertical();wrap.setGravity(Gravity.CENTER);wrap.addView(plus,lp(48,48));v=wrap;}
        else {v=appTile(a,true);press(v,()->launch(a,v));v.setOnLongClickListener(x->{appMenu(a);return true;});}
        row.addView(v,new LinearLayout.LayoutParams(0,tileHeight(true),1));
    }
    private int drawerIconDp(){return LauncherOptions.iconDp(drawerIconMode,columns,getResources().getConfiguration().screenWidthDp);}
    private int tileHeight(boolean home){
        float font=getResources().getConfiguration().fontScale;
        if(home)return dp(!showLabels?63:84+14*Math.max(0f,font-1f));
        return dp(LauncherOptions.tileDp(drawerIconDp(),drawerLabels,font));
    }
    private void showDrawer(boolean keyboard){
        if(dockEdit&&activeDockDrag==null){dockEdit=false;lastDockRender="";}
        boolean animate=!drawer&&!settingsOpen&&!keyboard&&visible;
        showDrawerContent(keyboard);if(animate)enterMotion(1);
    }
    private void showDrawerContent(boolean keyboard){
        if(drawerWallpaperStale){drawerWallpaperStale=false;invalidateDrawer();}
        if(drawerRoot!=null){
            activateScreen(drawerRoot,true);setDrawerSearchVisible(DrawerAccess.searchVisible(drawerSearchEnabled,keyboard));
            if(drawerDataDirty)applyFilter(lastQuery);
            if(keyboard){if(search!=null&&!lastQuery.isEmpty())search.setText("");if(drawerFilter!=0)setFilter(0);focusDrawerSearch();}
            return;
        }
        int restoreFilter=keyboard?0:DrawerTabs.fallback(drawerTabMask,drawerFilter);String restoreQuery=DrawerAccess.visibleQuery(drawerSearchEnabled,keyboard,lastQuery);
        setScreen(true);drawerRoot=root;drawerBuilds++;drawerFilter=restoreFilter;drawerDataDirty=true;filterChips.clear();filterIds.clear();
        LinearLayout top=horizontal();cornerBtn(top,R.drawable.ic_back,"Kembali ke home",this::showHome);
        LinearLayout heading=vertical();TextView title=text("Aplikasi",24,WHITE,true);heading.addView(title);gap(heading,4);resultCount=text("",12,MUTE,false);heading.addView(resultCount);
        LinearLayout.LayoutParams t=new LinearLayout.LayoutParams(0,WRAP,1);t.leftMargin=dp(8);top.addView(heading,t);
        jumpButton=pill("A–Z",primary(),panel(),this::showAlphabetJump);jumpButton.setPadding(dp(14),0,dp(14),0);jumpButton.setTextSize(13);jumpButton.setContentDescription("Lompat ke huruf aplikasi");
        jumpButton.setMinWidth(dp(48));top.addView(jumpButton,lp(WRAP,WRAP));
        screen.addView(top);
        gap(screen,14);
        String[] names={"Semua","Favorit","Terakhir","Kategori"};int[] enabledTabs=DrawerTabs.visible(drawerTabMask);
        if(enabledTabs.length>1){
            LinearLayout chips=segmentTrack();
            for(int i=0;i<enabledTabs.length;i++){final int f=enabledTabs[i];TextView chip=segment(chips,names[f],()->setFilter(f));if(enabledTabs.length==4)chip.setTextSize(12);
                chip.setContentDescription(names[f]+", tab "+(i+1)+" dari "+enabledTabs.length);filterChips.add(chip);filterIds.add(f);}
            screen.addView(chips,lp(MATCH,48));gap(screen,8);
        }
        categoryPicker=text("Semua kategori",14,WHITE,true);categoryPicker.setGravity(Gravity.CENTER_VERTICAL);categoryPicker.setPadding(dp(16),0,dp(14),0);categoryPicker.setBackground(rounded(card(),R_PILL));endIcon(categoryPicker,R.drawable.ic_expand,secondary());press(categoryPicker,R_PILL,this::selectCategory);
        categoryPicker.setContentDescription("Pilih kategori aplikasi");categoryPicker.setMinHeight(dp(48));LinearLayout.LayoutParams pickerParams=lp(WRAP,WRAP);screen.addView(categoryPicker,pickerParams);categoryPicker.setVisibility(View.GONE);gap(screen,4);
        calcRow=text("",22,WHITE,true);calcRow.setPadding(dp(16),dp(14),dp(16),dp(14));calcRow.setBackground(rounded(card(),R_MD));press(calcRow,R_MD,this::copyCalculation);calcRow.setVisibility(View.GONE);screen.addView(calcRow,lp(MATCH,WRAP));
        grid=new GridView(this);grid.setContentDescription("Daftar aplikasi, geser kiri atau kanan untuk pindah tab");grid.setNumColumns(columns);grid.setVerticalSpacing(dp(6));grid.setHorizontalSpacing(dp(4));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setClipToPadding(false);grid.setPadding(0,dp(4),dp(3),dp(9));grid.setSelector(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,R_MD)));grid.setDrawSelectorOnTop(true);grid.setFastScrollEnabled(false);grid.setFastScrollAlwaysVisible(false);grid.setVerticalScrollBarEnabled(false);
        adapter=new AppAdapter();grid.setAdapter(adapter);
        drawerScrolling=false;
        grid.setOnScrollListener(new AbsListView.OnScrollListener(){
            @Override public void onScrollStateChanged(AbsListView view,int state){if(view==grid)drawerScrolling=state!=SCROLL_STATE_IDLE;}
            @Override public void onScroll(AbsListView view,int first,int visibleCount,int total){if(view==grid&&scrollRail!=null)scrollRail.update(first,visibleCount,total);}
        });
        grid.setOnItemClickListener((parent,view,pos,id)->{
            if(pos<folderTiles.size()){openDrawerFolder(folderTiles.get(pos).id,view);return;}
            int i=pos-folderTiles.size();if(i<filtered.size())launch(filtered.get(i),view);
        });
        grid.setOnItemLongClickListener((parent,view,pos,id)->{
            if(pos>=0&&pos<folderTiles.size()){drawerFolderMenu(folderTiles.get(pos).id);return true;}
            int index=pos-folderTiles.size();if(index<0||index>=filtered.size())return false;
            App app=filtered.get(index);
            if(drawerTouchDown){heldDrawerApp=app;heldDrawerSource=view;dragAttempted=false;scaleTo(liftView(view),1.22f);}
            else appMenu(app); // TalkBack/keyboard long-click has no touch release.
            return true;
        });
        drawerPage=new FrameLayout(this);drawerPage.setClipChildren(true);
        // The rail is genuinely outside the GridView, never an overlay on rightmost app icons.
        LinearLayout gridRow=horizontal();gridRow.setGravity(Gravity.TOP);
        gridRow.addView(grid,new LinearLayout.LayoutParams(0,MATCH,1));
        scrollRail=new ScrollRail(this,secondary());gridRow.addView(scrollRail,lp(5,MATCH));
        drawerPage.addView(gridRow,new FrameLayout.LayoutParams(MATCH,MATCH));
        emptyState=text("",15,MUTE,false);emptyState.setGravity(Gravity.CENTER);emptyState.setPadding(dp(24),dp(10),dp(24),dp(10));
        drawerPage.addView(emptyState,new FrameLayout.LayoutParams(MATCH,MATCH));grid.setEmptyView(emptyState);
        screen.addView(drawerPage,new LinearLayout.LayoutParams(MATCH,0,1));
        searchGap=new View(this);screen.addView(searchGap,lp(MATCH,8));
        SearchBox box=searchBox("Cari aplikasi");searchShell=box.shell;search=box.field;screen.addView(searchShell,lp(MATCH,52));

        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){tabPositions.clear();applyFilter(s.toString());if(grid!=null)grid.setSelection(0);}public void afterTextChanged(Editable e){}});
        search.setOnEditorActionListener((v,id,event)->{if(!filtered.isEmpty()&&!new SearchIndex.Query(lastQuery).empty())launch(filtered.get(0));else hideKeyboard();return true;});
        lastQuery=restoreQuery;setFilter(restoreFilter);
        if(!restoreQuery.isEmpty())search.setText(restoreQuery);
        else if(grid!=null)grid.setSelection(tabPositions.restore(restoreFilter,gridCount()));
        setDrawerSearchVisible(DrawerAccess.searchVisible(drawerSearchEnabled,keyboard));
        if(keyboard)focusDrawerSearch();
    }
    private void setDrawerSearchVisible(boolean show){
        if(searchShell==null||searchGap==null)return;
        if(!show&&search!=null){
            if(search.hasFocus()){hideKeyboard();search.clearFocus();}
            // A hidden bar must never leave a hidden query filtering the app list.
            if(search.length()>0)search.setText("");
            else if(!lastQuery.isEmpty()){tabPositions.clear();applyFilter("");if(grid!=null)grid.setSelection(0);}
        }
        int visibility=show?View.VISIBLE:View.GONE;
        if(searchShell.getVisibility()!=visibility)searchShell.setVisibility(visibility);
        if(searchGap.getVisibility()!=visibility)searchGap.setVisibility(visibility);
    }
    private void focusDrawerSearch(){
        final EditText field=search;if(field==null||searchShell==null||searchShell.getVisibility()!=View.VISIBLE)return;field.requestFocus();
        field.postDelayed(()->{if(drawer&&search==field&&field.hasFocus()&&field.isAttachedToWindow()&&searchShell!=null&&searchShell.getVisibility()==View.VISIBLE)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);},80);
    }
    private void setFilter(int f){
        f=DrawerTabs.fallback(drawerTabMask,f);int previous=drawerFilter;boolean changed=previous!=f;
        if(changed&&grid!=null){if(lastQuery.trim().isEmpty())tabPositions.save(previous,grid.getFirstVisiblePosition());grid.smoothScrollBy(0,0);drawerScrolling=false;}
        drawerFilter=f;
        for(int i=0;i<filterChips.size();i++){TextView chip=filterChips.get(i);boolean selected=filterIds.get(i)==f;styleSegment(chip,selected);}
        if(categoryPicker!=null)categoryPicker.setVisibility(f==DrawerTabs.CATEGORIES?View.VISIBLE:View.GONE);
        applyFilter(lastQuery);
        if(changed&&grid!=null)grid.setSelection(lastQuery.trim().isEmpty()?tabPositions.restore(f,gridCount()):0);
    }
    private void swipeTab(int fingerDirection){
        int previous=drawerFilter,next=DrawerTabs.next(previous,fingerDirection,drawerTabMask);
        if(next==previous){settleTab();return;}
        tabSwipes++;resetMotion(drawerPage);setFilter(next);
        if(drawerPage!=null&&motionEnabled()){
            drawerPage.setTranslationX(-fingerDirection*dp(72));drawerPage.setAlpha(.2f);spring(drawerPage,.86f,400,0).translationX(0).alpha(1f).withLayer().start();
        }
    }
    private void settleTab(){
        if(drawerPage==null)return;if(!motionEnabled()){resetMotion(drawerPage);return;}
        if(drawerPage.getTranslationX()!=0)spring(drawerPage,.82f,450,0).translationX(0).start();
    }
    private void applyFilter(String q){
        lastQuery=q;ArrayList<App> next=new ArrayList<>();SearchIndex.Query query=new SearchIndex.Query(q);
        // Ordered by score; within a score the catalog order is kept, recent apps first while searching.
        TreeMap<Integer,ArrayList<App>> buckets=new TreeMap<>();
        if(drawerFilter==2){for(String key:recent)collectMatch(find(key),query,buckets);}
        else for(App a:apps)if(drawerFilter==DrawerTabs.ALL
                ||drawerFilter==DrawerTabs.FAVORITES&&favorites.contains(a.key())
                ||drawerFilter==DrawerTabs.CATEGORIES&&AppCategories.matches(selectedCategory,categoryOf(a)))collectMatch(a,query,buckets);
        List<String> used=new ArrayList<>(recent);
        for(ArrayList<App> group:buckets.values()){
            if(!query.empty())group.sort((x,y)->Integer.compare(usageRank(used,x),usageRank(used,y)));
            next.addAll(group);
        }
        ArrayList<DrawerFolders.Folder> tiles=new ArrayList<>();int foldered=0;StringBuilder signature=new StringBuilder();
        if(drawerFilter==DrawerTabs.ALL&&query.empty()){
            for(DrawerFolders.Folder f:drawerFolders.all()){
                ArrayList<App> members=folderApps(f);if(members.isEmpty())continue;
                tiles.add(f);signature.append(f.id).append(f.name);for(App a:members)signature.append(a.key());
            }
            for(int i=next.size()-1;i>=0;i--)if(drawerFolders.of(next.get(i).key())!=null){next.remove(i);foldered++;}
        }
        if(jumpButton!=null){
            boolean alphabetic=(drawerFilter==DrawerTabs.ALL||drawerFilter==DrawerTabs.CATEGORIES||drawerFilter==DrawerTabs.FAVORITES)&&query.empty();
            jumpButton.setVisibility(alphabetic?View.VISIBLE:View.GONE);
        }
        boolean changed=drawerDataDirty||next.size()!=filtered.size()||!signature.toString().equals(folderSignature);
        if(!changed)for(int i=0;i<next.size();i++){App a=filtered.get(i),b=next.get(i);if(!a.key().equals(b.key())||!a.label.equals(b.label)){changed=true;break;}}
        if(changed){folderSignature=signature.toString();folderTiles.clear();folderTiles.addAll(tiles);filtered.clear();filtered.addAll(next);if(adapter!=null){adapter.rebuildSections();adapter.notifyDataSetChanged();}if(scrollRail!=null&&gridCount()==0)scrollRail.update(0,0,0);}
        drawerDataDirty=false;
        String calculated=Calculator.evaluate(q);
        if(calcRow!=null){calcRow.setVisibility(calculated==null?View.GONE:View.VISIBLE);if(calculated!=null){calcRow.setText("= "+calculated);calcRow.setContentDescription("Hasil "+calculated+". Ketuk untuk menyalin");}}
        if(resultCount!=null){
            int total=filtered.size()+foldered;
            String detail=total==0?(query.empty()&&!appsLoaded?"Memuat aplikasi…":"0 aplikasi"):total+" aplikasi"+(tiles.isEmpty()?"":" · "+tiles.size()+" folder");
            if(!detail.contentEquals(resultCount.getText()))resultCount.setText(detail);
        }
        if(emptyState!=null&&filtered.isEmpty()){
            String message=!appsLoaded?"Memuat aplikasi…":!query.empty()?"Tidak ada hasil.\nCoba nama atau kata kunci lain."
                    :drawerFilter==1?"Belum ada favorit.\nTahan ikon di tab Semua, lalu tambah ke favorit."
                    :drawerFilter==2?"Belum ada riwayat.\nBuka aplikasi melalui Dot untuk melihatnya di sini.":"Tidak ada aplikasi.\nCoba refresh di Pengaturan.";
            if(drawerFilter==DrawerTabs.CATEGORIES&&query.empty()&&appsLoaded)message="Tidak ada aplikasi di kategori ini.\nPilih kategori lain atau ubah kategori lewat menu ikon.";
            if(calculated!=null)message="Ketuk hasil untuk menyalin.";
            if(!message.contentEquals(emptyState.getText()))emptyState.setText(message);
        }
        if(categoryPicker!=null&&drawerFilter==DrawerTabs.CATEGORIES){String label=AppCategories.label(selectedCategory);if(!label.contentEquals(categoryPicker.getText()))categoryPicker.setText(label);}
    }
    private void copyCalculation(){
        String result=Calculator.evaluate(lastQuery);if(result==null)return;
        ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot",result));toast("Disalin: "+result);
    }
    private int gridCount(){return folderTiles.size()+filtered.size();}
    private ArrayList<App> folderApps(DrawerFolders.Folder folder){
        ArrayList<App> list=new ArrayList<>();for(String key:folder.apps){App a=find(key);if(a!=null&&!hidden.contains(key))list.add(a);}
        list.sort((x,y)->x.label.compareToIgnoreCase(y.label));return list;
    }
    private void saveFolders(){
        JSONArray list=new JSONArray();
        try{for(DrawerFolders.Folder f:drawerFolders.all())list.put(new JSONObject().put("id",f.id).put("name",f.name).put("apps",new JSONArray(f.apps)));}catch(JSONException ignored){}
        prefs.edit().putString("drawer_folders",list.toString()).apply();
    }
    private void foldersChanged(){saveFolders();refreshVisible();}
    private static final class FolderTile {final ImageView[] icons=new ImageView[4];TextView title,more;}
    private View folderView(DrawerFolders.Folder folder,View old){
        LinearLayout cell;FolderTile tile;
        if(old!=null&&old.getTag() instanceof FolderTile){cell=(LinearLayout)old;tile=(FolderTile)old.getTag();}
        else{
            tile=new FolderTile();cell=vertical();cell.setGravity(Gravity.CENTER);cell.setPadding(dp(2),dp(4),dp(2),dp(3));
            int size=drawerIconDp(),mini=kosmos()?KosmosShapes.miniIcon(size):Math.max(10,(size-12)/2);
            LinearLayout plate=vertical();plate.setGravity(Gravity.CENTER);
            if(kosmos()){plate.setBackground(planet(false,true));plate.setForeground(planet(true,true));}else plate.setBackground(rounded(folderPlate(),18));
            for(int row=0;row<2;row++){LinearLayout pair=horizontal();pair.setGravity(Gravity.CENTER);
                for(int col=0;col<2;col++){ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);if(themeMode==LauncherPalette.MONO&&monoIcons)image.setColorFilter(GRAYSCALE);tile.icons[row*2+col]=image;LinearLayout.LayoutParams ip=lp(mini,mini);ip.setMargins(dp(1),dp(1),dp(1),dp(1));
                    if(row==1&&col==1){FrameLayout last=new FrameLayout(this);last.addView(image,new FrameLayout.LayoutParams(MATCH,MATCH));tile.more=text("",10,WHITE,true);tile.more.setGravity(Gravity.CENTER);last.addView(tile.more,new FrameLayout.LayoutParams(MATCH,MATCH));pair.addView(last,ip);}
                    else pair.addView(image,ip);}
                plate.addView(pair,lp(WRAP,WRAP));}
            cell.addView(plate,lp(kosmos()?KosmosShapes.planetWidth(size,LauncherOptions.columnContentDp(columns,getResources().getConfiguration().screenWidthDp)):size,size));
            tile.title=text("",columns==5?11:12,WHITE,false);tile.title.setGravity(Gravity.CENTER);tile.title.setMaxLines(1);tile.title.setEllipsize(TextUtils.TruncateAt.END);tile.title.setPadding(dp(1),dp(7),dp(1),0);cell.addView(tile.title,lp(MATCH,WRAP));
            if(!drawerLabels)tile.title.setVisibility(View.GONE);
            cell.setTag(tile);pressScale(cell);cell.setLayoutParams(new AbsListView.LayoutParams(MATCH,tileHeight(false)));
        }
        ArrayList<App> members=folderApps(folder);
        for(int i=0;i<4;i++){
            if(i<members.size()&&!(i==3&&members.size()>4))bindIcon(tile.icons[i],members.get(i));
            else{releaseIconRequest(tile.icons[i]);tile.icons[i].setTag(null);tile.icons[i].setImageDrawable(null);}
        }
        tile.more.setText(members.size()>4?"+"+(members.size()-3):"");tile.title.setText(folder.name);cell.setContentDescription("Folder "+folder.name+", "+members.size()+" aplikasi");return cell;
    }
    private void openDrawerFolder(String id){openDrawerFolder(id,null);}
    private void openDrawerFolder(String id,View origin){
        DrawerFolders.Folder folder=drawerFolders.get(id);if(folder==null)return;
        showFolderPopup(folder.name,folderApps(folder),origin,
            name->{if(!name.isEmpty()&&!name.equals(folder.name)){drawerFolders.rename(id,name);foldersChanged();}},
            ()->editDrawerFolder(id),()->drawerFolderMenu(id));
    }
    private void editDrawerFolder(String id){
        DrawerFolders.Folder folder=drawerFolders.get(id);if(folder==null)return;
        pickApps("Atur aplikasi","Simpan",null,folder.apps,DrawerFolders.MAX_APPS,(name,keys)->{drawerFolders.set(id,folder.name,keys);foldersChanged();openDrawerFolder(id,null);});
    }
    private void drawerFolderMenu(String id){
        DrawerFolders.Folder folder=drawerFolders.get(id);if(folder==null)return;
        folderActions(folder.name,()->openDrawerFolder(id,null),()->editDrawerFolder(id),
            ()->askFolderName("Ubah nama folder",folder.name,name->{drawerFolders.rename(id,name);foldersChanged();}),
            ()->dialog().setTitle("Hapus folder "+folder.name+"?").setMessage("Aplikasinya kembali ke daftar. Tidak ada aplikasi yang dihapus.").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,w)->{drawerFolders.delete(id);foldersChanged();}).show());
    }
    private void folderActions(String name,Runnable open,Runnable edit,Runnable rename,Runnable delete){
        LinearLayout body=vertical();TextView title=text(name,20,WHITE,true);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);body.addView(title,lp(MATCH,WRAP));gap(body,10);
        sheetRow(body,R.drawable.ic_folder,"Buka folder",open);
        sheetRow(body,R.drawable.ic_plus,"Atur aplikasi",edit);
        sheetRow(body,R.drawable.ic_edit,"Ubah nama",rename);
        sheetRow(body,R.drawable.ic_close,"Hapus folder",delete);
        sheet(name,body,false);
    }
    private int folderPlate(){return DockLayout.opaqueBlend(accent(),panel(),14);}
    /** Centered folder card that grows out of the tapped icon. The title is editable in place. */
    private void showFolderPopup(String name,ArrayList<App> members,View origin,java.util.function.Consumer<String> rename,Runnable addApps,Runnable more){
        dismissSheet();
        SheetDialog d=new SheetDialog();d.popup=true;d.requestWindowFeature(Window.FEATURE_NO_TITLE);d.setTitle(name);
        LinearLayout box=vertical();box.setBackground(rounded(card(),28));box.setPadding(dp(14),dp(12),dp(14),dp(14));box.setFocusableInTouchMode(true);
        LinearLayout head=horizontal();
        EditText title=new EditText(this);title.setText(name);title.setSingleLine(true);title.setTextSize(20);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));title.setTextColor(primary());title.setBackgroundColor(Color.TRANSPARENT);title.setPadding(dp(8),0,dp(8),0);
        title.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);title.setContentDescription("Nama folder, ketuk untuk mengubah");
        final Runnable commit=()->rename.accept(title.getText().toString().trim());
        title.setOnEditorActionListener((v,id,event)->{InputMethodManager ime=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(v.getWindowToken(),0);box.requestFocus();commit.run();return true;});
        head.addView(title,new LinearLayout.LayoutParams(0,WRAP,1));
        head.addView(iconButton(R.drawable.ic_tune,"Opsi folder",secondary(),()->{commit.run();dismissSheet();more.run();}),lp(48,48));
        box.addView(head,lp(MATCH,WRAP));gap(box,6);
        android.content.res.Configuration config=getResources().getConfiguration();float font=config.fontScale;
        int columns=config.screenWidthDp<340||font>1.3f?3:4,cellHeight=dp(90+16*Math.max(0f,font-1f)),cells=members.size()+1,rows=(cells+columns-1)/columns;
        LinearLayout list=vertical();
        for(int r=0;r<rows;r++){
            LinearLayout row=horizontal();
            for(int c=0;c<columns;c++){
                int i=r*columns+c;View cell;
                if(i<members.size()){
                    App a=members.get(i);Tile t=createTile(true);t.title.setVisibility(View.VISIBLE);bindTile(t,a);cell=t.view;
                    press(cell,()->{commit.run();dismissSheet();launch(a);});cell.setOnLongClickListener(x->{commit.run();dismissSheet();appMenu(a);return true;});
                }else if(i==members.size()){
                    LinearLayout add=vertical();add.setGravity(Gravity.CENTER);
                    FrameLayout circle=new FrameLayout(this);GradientDrawable dash=rounded(Color.TRANSPARENT,R_MD);dash.setStroke(dp(1),secondary(),dp(4),dp(3));circle.setBackground(dash);circle.addView(icon(R.drawable.ic_plus,accent()),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));add.addView(circle,lp(52,52));
                    TextView label=text("Tambah",12,MUTE,false);label.setGravity(Gravity.CENTER);label.setPadding(0,dp(7),0,0);add.addView(label,lp(MATCH,WRAP));
                    add.setContentDescription("Tambah aplikasi ke folder");pressScale(add);press(add,()->{commit.run();dismissSheet();addApps.run();});cell=add;
                }else cell=new View(this);
                row.addView(cell,new LinearLayout.LayoutParams(0,cellHeight,1));
            }
            list.addView(row,lp(MATCH,WRAP));
        }
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.addView(list);
        int screenWidth=getResources().getDisplayMetrics().widthPixels,screenHeight=getResources().getDisplayMetrics().heightPixels;
        box.addView(scroll,new LinearLayout.LayoutParams(MATCH,Math.min(rows*cellHeight,Math.max(cellHeight,Math.round(screenHeight*.6f)-dp(80)))));
        d.setContentView(box);d.box=box;
        if(origin!=null&&origin.isAttachedToWindow()){int[] at=new int[2];origin.getLocationOnScreen(at);d.originX=(at[0]+origin.getWidth()/2f-screenWidth/2f)*.6f;d.originY=(at[1]+origin.getHeight()/2f-screenHeight/2f)*.6f;}
        Window w=d.getWindow();
        if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setLayout(Math.min(screenWidth-dp(40),dp(420)),WRAP);w.setGravity(Gravity.CENTER);w.setDimAmount(.62f);
            w.setWindowAnimations(motionEnabled()?R.style.DotSheetFade:0);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
        d.onClose=commit;d.setOnDismissListener(x->{commit.run();releaseTileRequests(box);if(activeSheet==d)activeSheet=null;});
        activeSheet=d;
        if(motionEnabled())box.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                box.getViewTreeObserver().removeOnPreDrawListener(this);
                box.setTranslationX(d.originX);box.setTranslationY(d.originY);box.setScaleX(.5f);box.setScaleY(.5f);box.setAlpha(0f);
                box.animate().setStartDelay(0).translationX(0).translationY(0).scaleX(1f).scaleY(1f).alpha(1f).setDuration(300).setInterpolator(new android.view.animation.PathInterpolator(.05f,.7f,.1f,1f)).withLayer().start();
                return false;
            }
        });
        d.show();
    }
    /** Searchable multi-select. With a suggested name it also asks for the folder name. */
    private void pickApps(String heading,String verb,String suggestedName,Collection<String> preselected,int max,java.util.function.BiConsumer<String,ArrayList<String>> onDone){
        final LinkedHashSet<String> selected=new LinkedHashSet<>(preselected);
        ArrayList<App> all=new ArrayList<>();for(App app:apps)if(!hidden.contains(app.key()))all.add(app);
        all.sort((x,y)->{int c=Boolean.compare(selected.contains(y.key()),selected.contains(x.key()));return c!=0?c:x.label.compareToIgnoreCase(y.label);});
        LinearLayout body=vertical(),head=horizontal();
        TextView title=text(heading,20,WHITE,true);head.addView(title,new LinearLayout.LayoutParams(0,WRAP,1));
        final EditText nameField=suggestedName==null?null:new EditText(this);
        TextView done=pill(verb,INK,accent(),()->{
            if(selected.isEmpty()){toast("Pilih minimal satu aplikasi.");return;}
            String name=nameField==null?"":nameField.getText().toString();dismissSheet();onDone.accept(name,new ArrayList<>(selected));
        });
        final Runnable count=()->done.setText(verb+" ("+selected.size()+")");count.run();head.addView(done,lp(WRAP,WRAP));body.addView(head,lp(MATCH,WRAP));gap(body,12);
        if(nameField!=null){
            nameField.setText(suggestedName);nameField.setHint("Nama folder");nameField.setSingleLine(true);nameField.setSelectAllOnFocus(true);nameField.setTextSize(16);nameField.setTextColor(primary());nameField.setHintTextColor(secondary());nameField.setBackground(rounded(panel(),R_MD));nameField.setPadding(dp(16),dp(14),dp(16),dp(14));
            body.addView(nameField,lp(MATCH,WRAP));gap(body,8);
        }
        SearchBox search=searchBox("Cari aplikasi");body.addView(search.shell,lp(MATCH,52));gap(body,8);
        ArrayList<App> matches=new ArrayList<>(all);
        ListView list=new ListView(this);list.setDivider(null);list.setVerticalScrollBarEnabled(false);list.setSelector(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,R_SM)));
        BaseAdapter rows=new BaseAdapter(){
            public int getCount(){return matches.size();}public Object getItem(int i){return matches.get(i);}public long getItemId(int i){return i;}
            public View getView(int i,View old,ViewGroup parent){
                LinearLayout row;
                if(old instanceof LinearLayout)row=(LinearLayout)old;
                else{
                    row=horizontal();row.setPadding(dp(4),0,dp(4),0);row.setMinimumHeight(dp(56));
                    ImageView image=new ImageView(MainActivity.this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);if(themeMode==LauncherPalette.MONO&&monoIcons)image.setColorFilter(GRAYSCALE);row.addView(image,lp(36,36));
                    TextView label=text("",16,WHITE,false);label.setSingleLine(true);label.setEllipsize(TextUtils.TruncateAt.END);LinearLayout.LayoutParams lpText=new LinearLayout.LayoutParams(0,WRAP,1);lpText.leftMargin=dp(14);lpText.rightMargin=dp(8);row.addView(label,lpText);
                    row.addView(icon(R.drawable.ic_check,INK),lp(24,24));
                }
                App app=matches.get(i);boolean on=selected.contains(app.key());
                bindIcon((ImageView)row.getChildAt(0),app);((TextView)row.getChildAt(1)).setText(app.label);
                ImageView check=(ImageView)row.getChildAt(2);GradientDrawable ring=new GradientDrawable();ring.setShape(GradientDrawable.OVAL);
                if(on)ring.setColor(accent());else ring.setStroke(dp(2),palette().stroke);check.setBackground(ring);check.setPadding(dp(4),dp(4),dp(4),dp(4));check.setImageAlpha(on?255:0);
                row.setContentDescription(app.label+(on?", dipilih":""));return row;
            }
        };
        list.setAdapter(rows);
        list.setOnItemClickListener((parent,view,i,id)->{
            if(i<0||i>=matches.size())return;String key=matches.get(i).key();
            if(!selected.remove(key)){if(selected.size()>=max){toast("Maksimal "+max+" aplikasi per folder.");return;}selected.add(key);}
            count.run();rows.notifyDataSetChanged();
        });
        search.field.setOnEditorActionListener((v,id,event)->{InputMethodManager ime=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(v.getWindowToken(),0);return true;});
        search.field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence c,int a,int b,int d){}public void afterTextChanged(Editable e){}
            public void onTextChanged(CharSequence c,int a,int b,int d){
                SearchIndex.Query q=new SearchIndex.Query(c.toString());matches.clear();
                if(q.empty())matches.addAll(all);
                else{TreeMap<Integer,ArrayList<App>> ranked=new TreeMap<>();for(App app:all){int score=app.searchable.score(q);if(score>=0)ranked.computeIfAbsent(score,k->new ArrayList<>()).add(app);}for(ArrayList<App> bucket:ranked.values())matches.addAll(bucket);}
                rows.notifyDataSetChanged();list.setSelection(0);
            }});
        body.addView(list,new LinearLayout.LayoutParams(MATCH,0,1));
        sheet(heading,body,true);
    }
    private void createFolder(App app){
        String suggestion=categoryOf(app)==AppCategories.OTHER?"Folder":AppCategories.label(categoryOf(app));
        pickApps("Folder baru","Buat",suggestion,Collections.singletonList(app.key()),DrawerFolders.MAX_APPS,(name,keys)->{
            String id=java.util.UUID.randomUUID().toString();drawerFolders.set(id,name,keys);foldersChanged();openDrawerFolder(id,null);
        });
    }
    private void chooseFolder(App app){
        ArrayList<DrawerFolders.Folder> list=drawerFolders.all();
        if(list.isEmpty()){createFolder(app);return;}
        LinearLayout body=vertical();body.addView(text("Masukkan ke folder",20,WHITE,true),lp(MATCH,WRAP));gap(body,10);
        sheetRow(body,R.drawable.ic_plus,"Folder baru",()->createFolder(app));body.addView(divider(),lp(MATCH,1));
        for(DrawerFolders.Folder folder:list){
            boolean current=folder.apps.contains(app.key());
            sheetRow(body,current?R.drawable.ic_check:R.drawable.ic_folder,folder.name+" · "+folderApps(folder).size(),()->{
                if(!drawerFolders.add(folder.id,folder.name,app.key())){toast("Folder penuh.");return;}
                foldersChanged();toast("Masuk ke "+folder.name);
            });
        }
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);sheet("Masukkan ke folder",scroll,false);
    }
    private void askFolderName(String title,String initial,java.util.function.Consumer<String> onName){
        EditText field=new EditText(this);field.setSingleLine(true);field.setText(initial);field.setHint("Nama folder");field.setTextColor(primary());field.setHintTextColor(secondary());
        dialog().setTitle(title).setView(field).setNegativeButton("Batal",null).setPositiveButton("Simpan",(d,w)->onName.accept(field.getText().toString())).show();
    }
    private int usageRank(List<String> used,App a){int i=used.indexOf(a.key());return i>=0?i:favorites.contains(a.key())?used.size():used.size()+1;}
    private void collectMatch(App a,SearchIndex.Query q,TreeMap<Integer,ArrayList<App>> buckets){
        if(a==null||hidden.contains(a.key()))return;
        int score=a.searchable.score(q);if(score>=0)buckets.computeIfAbsent(score,k->new ArrayList<>()).add(a);
    }
    private static final class IconState {
        final String key;final int generation;boolean loaded;
        IconState(String k,int g){key=k;generation=g;}
    }
    private static final class Tile {
        final LinearLayout view; final ImageView icon; final TextView title;
        Tile(LinearLayout v,ImageView i,TextView t){view=v;icon=i;title=t;}
    }
    private Tile createTile(boolean home){
        LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER);cell.setPadding(dp(2),dp(4),dp(2),dp(3));
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setContentDescription(null);
        int size=home?52:drawerIconDp();cell.addView(image,lp(size,size));
        if(themeMode==LauncherPalette.MONO&&monoIcons)image.setColorFilter(GRAYSCALE);
        TextView title=text("",columns==5&&!home?11:12,WHITE,false);title.setGravity(Gravity.CENTER);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);title.setPadding(dp(1),dp(7),dp(1),0);cell.addView(title,lp(MATCH,WRAP));
        if(home?!showLabels:!drawerLabels)title.setVisibility(View.GONE);
        pressScale(cell);Tile tile=new Tile(cell,image,title);cell.setTag(tile);return tile;
    }
    private void bindTile(Tile t,App a){
        if(!a.label.contentEquals(t.title.getText()))t.title.setText(a.label);
        String desc=a.label+(favorites.contains(a.key())?", favorit":"");if(!desc.contentEquals(t.view.getContentDescription()==null?"":t.view.getContentDescription()))t.view.setContentDescription(desc);
        bindIcon(t.icon,a);
    }
    private View appTile(App a,boolean home){
        Tile t=createTile(home);bindTile(t,a);return t.view;
    }
    private void invalidatePackageIcons(String pkg){
        for(String key:new ArrayList<>(iconCache.snapshot().keySet()))if(pkg==null||key.startsWith(pkg+"/"))iconCache.remove(key);
        for(String key:new ArrayList<>(pendingIcons.keySet()))if(pkg==null||key.startsWith(pkg+"/")){
            pendingIcons.remove(key);Future<?> task=pendingLoads.remove(key);if(task!=null&&task.cancel(false))iconCancelled++;
        }
        iconLoader.purge();
        if(activeSheet!=null&&visible){mainHandler.removeCallbacks(retryIconLoads);mainHandler.postDelayed(retryIconLoads,180);}
    }
    private void resumeSheetIcons(){
        Dialog d=activeSheet;if(d!=null&&d.isShowing()&&d.getWindow()!=null)resumeVisibleIcons(d.getWindow().getDecorView());
    }
    private void releaseTileRequests(View v){
        if(v instanceof ImageView)releaseIconRequest((ImageView)v);
        else if(v instanceof android.view.ViewGroup){android.view.ViewGroup vg=(android.view.ViewGroup)v;for(int i=0;i<vg.getChildCount();i++)releaseTileRequests(vg.getChildAt(i));}
    }
    private void releaseIconRequest(ImageView view){
        Object old=view.getTag();if(!(old instanceof IconState))return;
        String key=((IconState)old).key;
        ArrayList<WeakReference<ImageView>> waiting=pendingIcons.get(key);
        if(waiting==null)return;
        waiting.removeIf(r->r.get()==null||r.get()==view);
        if(waiting.isEmpty()){pendingIcons.remove(key);Future<?> task=pendingLoads.remove(key);if(task!=null&&task.cancel(false)){iconCancelled++;iconLoader.purge();}}
    }
    private void suspendIconWork(){
        for(Future<?> task:pendingLoads.values())if(task.cancel(false)){iconCancelled++;backgroundIconCancelled++;}
        pendingLoads.clear();pendingIcons.clear();iconLoader.purge();
    }
    private void resumeVisibleIcons(View view){
        if(!visible||view==null||!view.isAttachedToWindow())return;
        if(view instanceof ImageView){
            Object tag=view.getTag();if(!(tag instanceof IconState))return;
            IconState state=(IconState)tag;
            if(!state.loaded||state.generation!=iconGeneration){
                App app=find(state.key);if(app!=null&&!hidden.contains(state.key))bindIcon((ImageView)view,app);
            }
        }else if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)resumeVisibleIcons(group.getChildAt(i));
        }
    }
    private void bindIcon(ImageView view,App a){
        final String key=a.key();Object previous=view.getTag();
        IconState old=previous instanceof IconState?(IconState)previous:null;
        if(old!=null&&(!key.equals(old.key)||old.generation!=iconGeneration))releaseIconRequest(view);
        // Keep an already-rendered icon after LRU eviction; only recycled / invalidated tiles reload.
        if(old!=null&&key.equals(old.key)&&old.generation==iconGeneration&&old.loaded&&view.getDrawable()!=null){
            iconCache.get(key);iconRetained++;return;
        }
        IconState state=new IconState(key,iconGeneration);view.setTag(state);
        Bitmap hit=iconCache.get(key);
        if(hit!=null){iconHits++;state.loaded=true;Drawable existing=view.getDrawable();if(!(existing instanceof BitmapDrawable)||((BitmapDrawable)existing).getBitmap()!=hit)view.setImageBitmap(hit);return;}
        if(!visible){view.setImageDrawable(rounded(panel(),13));return;}
        ArrayList<WeakReference<ImageView>> waiting=pendingIcons.get(key);
        if(waiting!=null){
            for(WeakReference<ImageView> ref:waiting)if(ref.get()==view)return;
            view.setImageDrawable(rounded(panel(),13));waiting.add(new WeakReference<>(view));return;
        }
        iconMisses++;view.setImageDrawable(rounded(panel(),13));
        waiting=new ArrayList<>();waiting.add(new WeakReference<>(view));pendingIcons.put(key,waiting);
        final ArrayList<WeakReference<ImageView>> requests=waiting;
        final int size=Math.max(96,Math.min(160,dp(59)));final int epoch=workEpoch;final IconPack pack=iconPack;
        try {Future<?> task=iconLoader.submit(()->{
            Bitmap bitmap=null;
            if(!BatteryPolicy.activeEpoch(visible,workEpoch,epoch))return;
            iconDecodes.incrementAndGet();
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                Drawable d=a.profileInfo!=null?a.profileInfo.getBadgedIcon(getResources().getDisplayMetrics().densityDpi):a.info.loadIcon(getPackageManager());if(d==null)d=getPackageManager().getDefaultActivityIcon();
                if(pack!=null)try{bitmap=pack.render(a.component.flattenToString(),d,size);}
                catch(OutOfMemoryError|StackOverflowError broken){android.util.Log.w("DotLauncher","Icon pack entry unusable",broken);bitmap=null;}
                Canvas canvas;
                if(bitmap!=null)canvas=new Canvas(bitmap);
                else{
                    bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);canvas=new Canvas(bitmap);
                    int iw=Math.max(1,d.getIntrinsicWidth()),ih=Math.max(1,d.getIntrinsicHeight());float scale=Math.min((float)size/iw,(float)size/ih);
                    int w=Math.round(iw*scale),h=Math.round(ih*scale);d.setBounds((size-w)/2,(size-h)/2,(size+w)/2,(size+h)/2);d.draw(canvas);
                }
                if(a.additional){android.graphics.Paint badge=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);float radius=size*.14f;badge.setColor(0xFF336CB8);canvas.drawCircle(size-radius,size-radius,radius,badge);badge.setColor(0xFFFFFFFF);badge.setTextAlign(android.graphics.Paint.Align.CENTER);badge.setTextSize(radius*1.2f);badge.setTypeface(Typeface.DEFAULT_BOLD);canvas.drawText("P",size-radius,size-radius-(badge.ascent()+badge.descent())/2,badge);}
            }catch(RuntimeException ex){android.util.Log.w("DotLauncher","Icon unavailable",ex);bitmap=null;}
            final Bitmap result=bitmap;
            runOnUiThread(()->{
                if(isDestroyed()||startupFailed||pendingIcons.get(key)!=requests)return;
                pendingIcons.remove(key);pendingLoads.remove(key);
                if(result!=null)iconCache.put(key,result);
                for(WeakReference<ImageView> ref:requests){
                    ImageView target=ref.get();if(target==null||!(target.getTag() instanceof IconState))continue;
                    IconState current=(IconState)target.getTag();if(!key.equals(current.key))continue;
                    if(result!=null){current.loaded=true;target.setImageBitmap(result);}
                    else{current.loaded=true;target.setImageResource(android.R.drawable.sym_def_app_icon);}
                }
            });
        });pendingLoads.put(key,task);}catch(RejectedExecutionException ignored){pendingIcons.remove(key);pendingLoads.remove(key);if(visible){mainHandler.removeCallbacks(retryIconLoads);mainHandler.postDelayed(retryIconLoads,180);}}
    }
    /** Letter grid instead of a long dialog list: every available letter is one tap away. */
    private void showAlphabetJump(){
        if(!drawer||settingsOpen||adapter==null||grid==null)return;
        final AppAdapter current=adapter;final GridView target=grid;String[] letters=current.sectionSnapshot.clone();
        if(letters.length==0){toast("Belum ada aplikasi");return;}
        LinearLayout body=vertical();body.addView(text("Lompat ke huruf",20,WHITE,true),lp(MATCH,WRAP));gap(body,14);
        final int perRow=6;
        final ConstellationLayout sky=kosmos()?new ConstellationLayout(this,(accent()&0xFFFFFF)|0x55000000,Math.max(1,dp(1))):null;
        LinearLayout rows=sky!=null?sky:body;
        for(int start=0;start<letters.length;start+=perRow){
            LinearLayout row=horizontal();if(sky!=null)sky.startRow();
            for(int col=0;col<perRow;col++){
                int i=start+col;LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(52),1);cp.setMargins(dp(3),dp(3),dp(3),dp(3));
                if(i>=letters.length){row.addView(new View(this),cp);continue;}
                String letter=letters[i];
                TextView cell=text(letter,18,WHITE,true);cell.setGravity(Gravity.CENTER);cell.setContentDescription("Huruf "+letter);
                if(sky!=null){cell.setBackground(ConstellationLayout.star(panel(),(accent()&0xFFFFFF)|0x88000000,Math.max(1,dp(1))));sky.addStar(cell);}else cell.setBackground(rounded(panel(),R_SM));
                press(cell,sky!=null?26:R_SM,dismissThen(()->{
                    if(!drawer||settingsOpen||adapter!=current||grid!=target)return;
                    for(int n=0;n<current.sectionSnapshot.length;n++)if(letter.equals(current.sectionSnapshot[n])){int position=current.getPositionForSection(n);if(position<current.getCount())target.setSelection(position);break;}
                }));
                row.addView(cell,cp);
            }
            rows.addView(row,lp(MATCH,WRAP));
        }
        if(sky!=null)body.addView(sky,lp(MATCH,WRAP));
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);sheet("Lompat ke huruf",scroll,false);
    }
    private final class AppAdapter extends BaseAdapter implements SectionIndexer {
        private final ArrayList<String> sections=new ArrayList<>();
        private final ArrayList<Integer> positions=new ArrayList<>();private String[] sectionSnapshot=new String[0];
        void rebuildSections(){
            sections.clear();positions.clear();HashSet<String> seen=new HashSet<>();
            for(int i=0;i<filtered.size();i++){
                String name=SearchIndex.normalize(filtered.get(i).label).toUpperCase(Locale.ROOT);
                String letter=name.isEmpty()?"#":new String(Character.toChars(name.codePointAt(0)));
                if(!Character.isLetter(letter.codePointAt(0)))letter="#";
                if(seen.add(letter)){sections.add(letter);positions.add(i);}
            }
            sectionSnapshot=sections.toArray(new String[0]);
        }
        public Object[] getSections(){return sectionSnapshot;}
        public int getPositionForSection(int section){return positions.isEmpty()?0:folderTiles.size()+positions.get(Math.max(0,Math.min(section,positions.size()-1)));}
        public int getSectionForPosition(int p){for(int i=positions.size()-1;i>=0;i--)if(positions.get(i)<=p-folderTiles.size())return i;return 0;}
        public int getCount(){return gridCount();}public Object getItem(int i){return i<folderTiles.size()?folderTiles.get(i):filtered.get(i-folderTiles.size());}public long getItemId(int i){return i;}
        @Override public int getViewTypeCount(){return 2;}
        @Override public int getItemViewType(int i){return i<folderTiles.size()?1:0;}
        public View getView(int p,View old,android.view.ViewGroup parent){
            if(p<folderTiles.size())return folderView(folderTiles.get(p),old);
            Tile tile=old!=null&&old.getTag() instanceof Tile?(Tile)old.getTag():createTile(false);
            if(tile.view.getLayoutParams()==null)tile.view.setLayoutParams(new AbsListView.LayoutParams(MATCH,tileHeight(false)));
            bindTile(tile,filtered.get(p-folderTiles.size()));return tile.view;
        }
    }
    private void checkScanEpoch(int epoch){
        if(!BatteryPolicy.activeEpoch(visible,workEpoch,epoch)||Thread.currentThread().isInterrupted())throw new CancellationException();
    }
    private void refreshApps(){
        if(startupFailed)return;
        long now=SystemClock.elapsedRealtime();
        // Freshness fallback runs ONLY on resume or foreground events; no periodic wake-up.
        if(!BatteryPolicy.shouldScan(visible,loadingApps,appsDirty,appsLoaded,now-lastAppScan,extraSaver,systemSaver))return;
        loadingApps=true;appsDirty=false;appScans++;final int gen=++loadGeneration,epoch=workEpoch;final long started=SystemClock.elapsedRealtime();
        try {loader.execute(()->{
            ArrayList<App> list=new ArrayList<>();boolean ok=true,aborted=false;int profiles=1,profileErrors=0;
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                checkScanEpoch(epoch);
                Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> ris=getPackageManager().queryIntentActivities(i,0);
                if(ris==null)throw new IllegalStateException("Package catalog unavailable");
                HashSet<String> seen=new HashSet<>();
                for(ResolveInfo r:ris){
                    checkScanEpoch(epoch);
                    if(r.activityInfo==null||getPackageName().equals(r.activityInfo.packageName))continue;
                    ComponentName c=new ComponentName(r.activityInfo.packageName,r.activityInfo.name);
                    if(!seen.add(c.flattenToString()))continue;
                    CharSequence label;try{label=r.loadLabel(getPackageManager());}catch(RuntimeException invalidLabel){label=c.getPackageName();}
                    list.add(new App(c,label==null?c.getPackageName():label.toString(),r));
                }
                // Keep current-profile PM behavior, add only associated profiles exposed by public LauncherApps.
                try{
                    LauncherApps svc=getSystemService(LauncherApps.class);UserManager um=getSystemService(UserManager.class);
                    if(svc!=null&&um!=null){
                        List<UserHandle> users=svc.getProfiles();if(users!=null){profiles=Math.max(1,users.size());
                            for(UserHandle user:users){
                                checkScanEpoch(epoch);
                                if(user==null||user.equals(android.os.Process.myUserHandle()))continue;
                                try{long serial=um.getSerialNumberForUser(user);if(serial<0){profileErrors++;continue;}
                                    List<LauncherActivityInfo> items=svc.getActivityList(null,user);
                                    if(items!=null)for(LauncherActivityInfo item:items){
                                        checkScanEpoch(epoch);
                                        if(item==null||item.getComponentName()==null||getPackageName().equals(item.getComponentName().getPackageName())||!user.equals(item.getUser()))continue;
                                        App entry=new App(item,serial);if(!entry.key().isEmpty()&&seen.add(entry.key()))list.add(entry);
                                    }
                                }catch(CancellationException cancel){throw cancel;}catch(RuntimeException restricted){profileErrors++;}
                            }
                        }
                    }
                }catch(CancellationException cancel){throw cancel;}catch(RuntimeException unavailable){profileErrors++;}
                checkScanEpoch(epoch);Collator coll=Collator.getInstance();list.sort((a,b)->{int c=coll.compare(a.label,b.label);return c!=0?c:a.key.compareTo(b.key);});
            }catch(CancellationException cancel){aborted=true;ok=false;}catch(Exception e){android.util.Log.w("DotLauncher","Cannot load apps",e);ok=false;}
            final boolean loaded=ok,cancelled=aborted;final int reportedProfiles=profiles,reportedFailures=profileErrors;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||startupFailed||gen!=loadGeneration)return;
                loadingApps=false;lastScanMillis=SystemClock.elapsedRealtime()-started;
                if(cancelled||!BatteryPolicy.activeEpoch(visible,workEpoch,epoch)){
                    abortedScans++;appsDirty=true;
                    if(visible){mainHandler.removeCallbacks(delayedScan);mainHandler.postDelayed(delayedScan,350);}
                    return;
                }
                if(!loaded){
                    appsDirty=true;scanFailures=Math.min(4,scanFailures+1);
                    if(!appsLoaded&&scanFailures==1&&visible)toast("Daftar aplikasi gagal dimuat. Mencoba lagi.");
                    long retry=LauncherOptions.retryDelay(scanFailures);
                    if(visible&&retry>0){mainHandler.removeCallbacks(delayedScan);mainHandler.postDelayed(delayedScan,retry);}
                    return;
                }
                scanFailures=0;
                try {
                    boolean changed=!appsLoaded||apps.size()!=list.size();
                    if(!changed)for(int i=0;i<list.size();i++){App a=apps.get(i),b=list.get(i);if(!a.key().equals(b.key())||!a.label.equals(b.label)||a.category!=b.category){changed=true;break;}}
                    appsLoaded=true;lastAppScan=SystemClock.elapsedRealtime();
                    apps.clear();apps.addAll(list);appByKey.clear();visibleProfileCount=reportedProfiles;profileFailures=reportedFailures;additionalProfileApps=0;for(App app:list){appByKey.put(app.key(),app);if(app.additional)additionalProfileApps++;}
                    if(!apps.isEmpty())pruneFolderMembers();
                    if(!initialized&&!apps.isEmpty()){initialized=true;seedFavorites();saveFavorites();changed=true;}
                    if(!dockInitialized&&initialized){initializeDockFromFavorites();changed=true;}
                    if(visible)prebuildDrawer();
                    // Cache survives the ordinary resume and TTL scan.
                    if(changed||drawerDataDirty||pendingIcons.isEmpty()&&iconCache.size()==0){
                        drawerDataDirty=true;
                        if(visible){if(drawer)applyFilter(lastQuery);else if(!settingsOpen)renderFavorites();}
                    }
                    if(appsDirty&&visible){mainHandler.removeCallbacks(delayedScan);mainHandler.postDelayed(delayedScan,350);}
                }catch(RuntimeException|LinkageError ex){showFailure(ex);}
            });
        });}catch(RejectedExecutionException ignored){loadingApps=false;}
    }
    private void seedFavorites(){
        String[][] defaults={{"com.google.android.dialer","com.android.contacts","com.android.dialer"},{"com.google.android.apps.messaging","com.android.mms"},{"com.android.chrome","com.mi.globalbrowser","com.android.browser"},{"com.android.camera","com.google.android.GoogleCamera"},{"com.android.settings"},{"com.google.android.documentsui","com.android.documentsui","com.mi.android.globalFileexplorer"},{"com.android.vending"},{"com.google.android.gm","com.android.email"}};
        for(String[] choices:defaults){outer:for(String pkg:choices)for(App a:apps)if(!a.additional&&a.component.getPackageName().equals(pkg)&&!hidden.contains(a.key())){favorites.add(a.key());break outer;}}
    }
    private void saveFavorites(){JSONArray j=new JSONArray();for(String s:favorites)j.put(s);prefs.edit().putString("favorites",j.toString()).putBoolean("fav_initialized",true).apply();}
    private void launch(App a){launch(a,null);}
    private LauncherApps launcherApps(){
        if(launcherService==null)launcherService=getSystemService(LauncherApps.class);return launcherService;
    }
    private void launch(App a,View source){
        if(!launchStats.allow(a.key(),SystemClock.uptimeMillis()))return;
        final long started=System.nanoTime();boolean nativePath=false;
        try{
            // Retain actual source icon for Android/OEM transition. Avoid extra animations or UI rebuilds.
            hideKeyboard();
            View anchor=source;if(source!=null&&source.getTag() instanceof Tile)anchor=((Tile)source.getTag()).icon;
            Rect bounds=null;if(anchor!=null&&anchor.isAttachedToWindow()){Rect r=new Rect();if(anchor.getGlobalVisibleRect(r)&&!r.isEmpty())bounds=r;}
            try{
                LauncherApps service=launcherApps();
                if(service!=null){service.startMainActivity(a.component,a.user,bounds,null);nativePath=true;}
            }catch(RuntimeException e){launcherService=null;android.util.Log.w("DotLauncher","Native launch unavailable; fallback to explicit launcher intent");}
            if(!nativePath){
                if(a.additional)throw new SecurityException("Profile unavailable; no fallback to original app");
                Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                if(bounds!=null)i.setSourceBounds(bounds);startActivity(i);
            }
        }catch(RuntimeException e){launchStats.record(System.nanoTime()-started,nativePath,false);toast(a.additional?"Profil aplikasi tidak dapat dibuka oleh sistem.":"Aplikasi tidak dapat dibuka.");appsDirty=true;mainHandler.removeCallbacks(delayedScan);if(visible)mainHandler.postDelayed(delayedScan,350);return;}
        launchStats.record(System.nanoTime()-started,nativePath,true);
        // Reopening the same app needs no preference write or home-row invalidation.
        if(recordHistory&&(recent.isEmpty()||!recent.iterator().next().equals(a.key()))){
            LinkedHashSet<String> ordered=new LinkedHashSet<>();ordered.add(a.key());ordered.addAll(recent);recent.clear();
            for(String key:ordered){if(recent.size()>=12)break;recent.add(key);}
            saveHistory();drawerDataDirty=true;lastRecentRender="";
        }
        returnHomeOnResume=drawer;
    }
    /** Long-press sheet: identity header, four primary actions, then secondary actions as rows. */
    private void appMenu(App a){
        boolean pinned=favorites.contains(a.key()),docked=homeDock.containsApp(a.key());int dockIndex=homeDock.indexOf(a.key());
        LinearLayout body=vertical();
        LinearLayout head=horizontal();
        ImageView img=new ImageView(this);img.setScaleType(ImageView.ScaleType.FIT_CENTER);img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);if(themeMode==LauncherPalette.MONO&&monoIcons)img.setColorFilter(GRAYSCALE);bindIcon(img,a);head.addView(img,lp(48,48));
        LinearLayout words=vertical();TextView name=text(a.label,18,WHITE,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);words.addView(name);gap(words,4);
        words.addView(text(AppCategories.label(categoryOf(a))+(a.additional?" · profil tambahan":"")+(pinned?" · favorit":""),13,MUTE,false));
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,WRAP,1);wp.leftMargin=dp(14);wp.rightMargin=dp(8);head.addView(words,wp);
        TextView open=pill("Buka",INK,accent(),dismissThen(()->launch(a)));open.setContentDescription("Buka "+a.label);head.addView(open,lp(WRAP,WRAP));
        body.addView(head,lp(MATCH,WRAP));gap(body,18);
        TextView probe=text("Sembunyikan",12,MUTE,false);
        int quickColumns=probe.getPaint().measureText("Sembunyikan")+dp(8)>(getResources().getDisplayMetrics().widthPixels-dp(40))/4f?2:4;
        LinearLayout quick=horizontal();quick.setGravity(Gravity.TOP);LinearLayout second=quickColumns==2?horizontal():quick;second.setGravity(Gravity.TOP);
        quickAction(quick,pinned?R.drawable.ic_star_filled:R.drawable.ic_star,pinned?"Hapus favorit":"Favorit",()->toggleFavorite(a));
        quickAction(quick,R.drawable.ic_dock,docked?"Lepas Dock":"Ke Dock",()->{if(docked){homeDock.remove(a.key());dockChanged();toast("Dihapus dari Dock");}else addToDock(a);});
        quickAction(second,R.drawable.ic_info,"Info",()->openAppInfo(a));
        quickAction(second,R.drawable.ic_hide,"Sembunyikan",()->confirmHide(a));
        body.addView(quick,lp(MATCH,WRAP));if(second!=quick)body.addView(second,lp(MATCH,WRAP));gap(body,10);body.addView(divider(),lp(MATCH,1));gap(body,6);
        addShortcutRows(body,a);
        sheetRow(body,R.drawable.ic_tag,"Ubah kategori",()->changeCategory(a));
        DrawerFolders.Folder current=drawerFolders.of(a.key());
        sheetRow(body,R.drawable.ic_folder,current==null?"Masukkan ke folder":"Pindah folder",()->chooseFolder(a));
        if(current!=null)sheetRow(body,R.drawable.ic_close,"Keluarkan dari "+current.name,()->{drawerFolders.remove(a.key());foldersChanged();});
        if(pinned){sheetRow(body,R.drawable.ic_chevron_left,"Geser favorit ke kiri",()->moveFavorite(a,-1));sheetRow(body,R.drawable.ic_chevron_right,"Geser favorit ke kanan",()->moveFavorite(a,1));}
        if(docked){
            if(dockIndex>0)sheetRow(body,R.drawable.ic_chevron_left,"Geser di Dock ke kiri",()->moveDockEntry(a.key(),dockIndex-1));
            if(dockIndex>=0&&dockIndex<homeDock.limit()-1)sheetRow(body,R.drawable.ic_chevron_right,"Geser di Dock ke kanan",()->moveDockEntry(a.key(),dockIndex+1));
            if(dockIndex>=0){sheetRow(body,R.drawable.ic_arrow_up,"Aksi swipe up ikon",()->configureDockSwipe(a));if(!drawer&&!settingsOpen)sheetRow(body,R.drawable.ic_edit,dockEdit?"Selesai edit Dock":"Edit Dock",()->setDockEdit(!dockEdit));}
        }
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);sheet(a.label,scroll,false);
    }
    /** Up to four app shortcuts, read before the sheet is built so it never resizes while animating in. */
    private void addShortcutRows(LinearLayout body,App a){
        ArrayList<ShortcutInfo> items=new ArrayList<>();LauncherApps service=launcherApps();boolean allowed=false;
        try{
            allowed=service!=null&&service.hasShortcutHostPermission();
            if(allowed){
                LauncherApps.ShortcutQuery q=new LauncherApps.ShortcutQuery().setPackage(a.component.getPackageName()).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST|LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
                List<ShortcutInfo> result=service.getShortcuts(q,a.user);if(result!=null)for(ShortcutInfo item:result)if(item.isEnabled())items.add(item);
            }
        }catch(RuntimeException e){android.util.Log.w("DotLauncher","Shortcuts unavailable",e);}
        // Without the Home role Android hides shortcuts; the old row explains that.
        if(!allowed){sheetRow(body,R.drawable.ic_bolt,"Shortcut aplikasi",()->showAppShortcuts(a));return;}
        items.sort((x,y)->x.getRank()-y.getRank());
        for(int i=0;i<Math.min(4,items.size());i++){
            ShortcutInfo item=items.get(i);CharSequence label=item.getShortLabel();
            sheetRow(body,R.drawable.ic_bolt,label==null?item.getId():label.toString(),()->{try{service.startShortcut(a.component.getPackageName(),item.getId(),null,null,a.user);returnHomeOnResume=drawer;}catch(RuntimeException ex){toast("Shortcut tidak bisa dibuka.");}});
            try{
                Drawable drawable=service.getShortcutIconDrawable(item,getResources().getDisplayMetrics().densityDpi);
                if(drawable!=null){ImageView view=(ImageView)((ViewGroup)body.getChildAt(body.getChildCount()-1)).getChildAt(0);view.setImageTintList(null);view.setImageDrawable(drawable);}
            }catch(RuntimeException ignored){}
        }
        if(items.size()>4)sheetRow(body,R.drawable.ic_chevron_right,"Semua shortcut",()->showAppShortcuts(a));
    }
    private void toggleFavorite(App a){
        if(favorites.contains(a.key()))favorites.remove(a.key());
        else if(favorites.size()<8)favorites.add(a.key());
        else{toast("Maksimum 8 favorit. Hapus salah satu dulu.");return;}
        saveFavorites();refreshVisible();
    }
    private void confirmHide(App a){
        dialog().setTitle("Sembunyikan "+a.label+"?").setMessage("Hanya disembunyikan dari tampilan Dot, bukan dihapus dan bukan pengunci aplikasi. Bisa ditampilkan lagi lewat Pengaturan.").setNegativeButton("Batal",null).setPositiveButton("Sembunyikan",(d,w)->{hidden.add(a.key());favorites.remove(a.key());recent.remove(a.key());if(homeDock.remove(a.key()))saveDock();saveFavorites();saveHidden();saveHistory();refreshVisible();}).show();
    }
    private void openAppInfo(App a){
        try{if(a.additional){LauncherApps svc=launcherApps();if(svc==null)throw new IllegalStateException();svc.startAppDetailsActivity(a.component,a.user,null,null);}else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.component.getPackageName())));}catch(Exception e){toast("Info aplikasi tidak tersedia.");}
    }
    private void configureDockSwipe(App source){
        pickApp("Swipe up pada "+source.label,"Nonaktif",app->{
            if(app==null)dockSwipeActions.remove(source.key());else dockSwipeActions.put(source.key(),app.key());
            saveDock();toast(app==null?"Aksi ikon dinonaktifkan":"Aksi tersimpan; aktifkan Swipe up ikon di Home & Dock.");
        });
    }
    /** Searchable app list with icons. A non-null noneLabel adds a first row that returns null. */
    private void pickApp(String title,String noneLabel,java.util.function.Consumer<App> onPick){
        ArrayList<App> all=new ArrayList<>();for(App app:apps)if(!hidden.contains(app.key()))all.add(app);
        if(all.isEmpty()){toast("Belum ada aplikasi");return;}
        LinearLayout body=vertical();body.addView(text(title,20,WHITE,true),lp(MATCH,WRAP));gap(body,14);
        SearchBox box=searchBox("Cari aplikasi");body.addView(box.shell,lp(MATCH,52));gap(body,8);
        if(noneLabel!=null){sheetRow(body,R.drawable.ic_close,noneLabel,()->onPick.accept(null));body.addView(divider(),lp(MATCH,1));}
        ArrayList<App> matches=new ArrayList<>(all);
        ListView list=new ListView(this);list.setDivider(null);list.setVerticalScrollBarEnabled(false);list.setSelector(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,R_SM)));
        TextView empty=text("Tidak ada aplikasi yang cocok.",14,MUTE,false);empty.setGravity(Gravity.CENTER);
        FrameLayout results=new FrameLayout(this);results.addView(list,new FrameLayout.LayoutParams(MATCH,MATCH));results.addView(empty,new FrameLayout.LayoutParams(MATCH,MATCH));list.setEmptyView(empty);
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return matches.size();}public Object getItem(int i){return matches.get(i);}public long getItemId(int i){return i;}
            public View getView(int i,View old,ViewGroup parent){
                LinearLayout row;ImageView img;TextView label;
                if(old instanceof LinearLayout&&old.getTag()instanceof TextView){row=(LinearLayout)old;img=(ImageView)row.getChildAt(0);label=(TextView)old.getTag();}
                else{row=horizontal();row.setPadding(dp(4),0,dp(4),0);row.setMinimumHeight(dp(56));img=new ImageView(MainActivity.this);img.setScaleType(ImageView.ScaleType.FIT_CENTER);img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);if(themeMode==LauncherPalette.MONO&&monoIcons)img.setColorFilter(GRAYSCALE);row.addView(img,lp(36,36));
                    label=text("",16,WHITE,false);label.setSingleLine(true);label.setEllipsize(TextUtils.TruncateAt.END);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,WRAP,1);p.leftMargin=dp(14);row.addView(label,p);row.setTag(label);}
                App app=matches.get(i);label.setText(app.label);row.setContentDescription(app.label);bindIcon(img,app);return row;
            }
        };
        list.setAdapter(adapter);
        box.field.setOnEditorActionListener((v,id,event)->{InputMethodManager ime=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(v.getWindowToken(),0);return true;});
        box.field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence c,int a,int b,int d){}public void afterTextChanged(Editable e){}
            public void onTextChanged(CharSequence c,int a,int b,int d){
                SearchIndex.Query q=new SearchIndex.Query(c.toString());matches.clear();
                if(q.empty())matches.addAll(all);
                else{TreeMap<Integer,ArrayList<App>> ranked=new TreeMap<>();for(App app:all){int score=app.searchable.score(q);if(score>=0)ranked.computeIfAbsent(score,k->new ArrayList<>()).add(app);}for(ArrayList<App> bucket:ranked.values())matches.addAll(bucket);}
                adapter.notifyDataSetChanged();list.setSelection(0);
            }});
        list.setOnItemClickListener((parent,view,i,id)->{if(i<0||i>=matches.size())return;App app=matches.get(i);dismissSheet();onPick.accept(app);});
        body.addView(results,new LinearLayout.LayoutParams(MATCH,0,1));
        sheet(title,body,true);
    }
    private void refreshVisible(){drawerDataDirty=true;if(drawer)applyFilter(lastQuery);else if(!settingsOpen)renderFavorites();}
    private void saveHidden(){JSONArray j=new JSONArray();for(String key:hidden)j.put(key);prefs.edit().putString("hidden",j.toString()).apply();}
    private void saveHistory(){JSONArray j=new JSONArray();for(String key:recent)j.put(key);prefs.edit().putString("recent",j.toString()).apply();}
    private void moveFavorite(App a,int direction){
        ArrayList<String> keys=new ArrayList<>(favorites);int from=keys.indexOf(a.key()),to=from+direction;if(from<0||to<0||to>=keys.size()){toast("Sudah di posisi paling ujung");return;}
        Collections.swap(keys,from,to);favorites.clear();favorites.addAll(keys);saveFavorites();refreshVisible();
    }
    private void manageHidden(){
        if(hidden.isEmpty()){toast("Tidak ada aplikasi tersembunyi");return;}
        ArrayList<String> keys=new ArrayList<>(hidden);String[] labels=new String[keys.size()];boolean[] checked=new boolean[keys.size()];
        for(int i=0;i<keys.size();i++){App app=find(keys.get(i));labels[i]=app!=null?app.label:keys.get(i);checked[i]=true;}
        dialog().setTitle("Aplikasi tersembunyi").setMultiChoiceItems(labels,checked,(d,i,b)->checked[i]=b).setNegativeButton("Batal",null).setPositiveButton("Simpan",(d,w)->{for(int i=0;i<keys.size();i++)if(!checked[i])hidden.remove(keys.get(i));saveHidden();drawerDataDirty=true;toast("Daftar tersembunyi diperbarui");}).show();
    }
    private void showAppShortcuts(App a){
        try{
            LauncherApps service=getSystemService(LauncherApps.class);
            if(service==null||!service.hasShortcutHostPermission()){toast("Jadikan Dot sebagai launcher default untuk menggunakan shortcut.");return;}
            loader.execute(()->{
                ArrayList<ShortcutInfo> items=new ArrayList<>();
                try{
                    LauncherApps.ShortcutQuery q=new LauncherApps.ShortcutQuery().setPackage(a.component.getPackageName()).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST|LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
                    List<ShortcutInfo> result=service.getShortcuts(q,a.user);if(result!=null)for(ShortcutInfo item:result)if(item.isEnabled())items.add(item);
                }catch(RuntimeException ignored){}
                runOnUiThread(()->{if(isFinishing()||isDestroyed())return;if(items.isEmpty()){toast("Aplikasi tidak menyediakan shortcut yang tersedia.");return;}
                    String[] names=new String[items.size()];for(int i=0;i<names.length;i++){CharSequence label=items.get(i).getShortLabel();names[i]=label==null?items.get(i).getId():label.toString();}
                    dialog().setTitle(a.label+" • Shortcut").setItems(names,(d,n)->{try{service.startShortcut(a.component.getPackageName(),items.get(n).getId(),null,null,a.user);returnHomeOnResume=drawer;}catch(RuntimeException ex){toast("Shortcut tidak bisa dibuka.");}}).show();
                });
            });
        }catch(RuntimeException ex){toast("Shortcut tidak tersedia pada konfigurasi ini.");}
    }
    private Bundle widgetOptions(){
        Bundle opts=new Bundle();int width=(int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density)-48;
        opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,Math.max(100,width));opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,Math.max(100,width));
        opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,widgetHeight);opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,widgetHeight);opts.putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);return opts;
    }
    private void renderWidget(LinearLayout body){
        body.addView(sectionHeader("Widget","Kelola",this::manageWidget),lp(MATCH,WRAP));
        try{
            if(!widgetsReady)throw new IllegalStateException("Widget service unavailable");
            AppWidgetProviderInfo info=widgetManager.getAppWidgetInfo(widgetId);if(info==null)throw new IllegalStateException("Widget provider unavailable");
            if(widgetView==null||widgetView.getAppWidgetId()!=widgetId){widgetView=widgetHost.createView(this,widgetId,info);}
            android.view.ViewParent old=widgetView.getParent();if(old instanceof android.view.ViewGroup)((android.view.ViewGroup)old).removeView(widgetView);
            widgetView.setBackground(rounded(card(),R_LG));widgetView.setClipToOutline(true);body.addView(widgetView,lp(MATCH,widgetHeight));
            Bundle desired=widgetOptions(), current=widgetManager.getAppWidgetOptions(widgetId);
            if(current==null||current.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,-1)!=desired.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)||current.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,-1)!=desired.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT))widgetManager.updateAppWidgetOptions(widgetId,desired);
        }catch(RuntimeException ex){TextView error=text("Widget tidak tersedia. Ketuk Kelola untuk menghapus atau mengganti.",13,MUTE,false);error.setPadding(dp(16),dp(14),dp(16),dp(14));error.setBackground(rounded(card(),R_MD));body.addView(error,lp(MATCH,WRAP));android.util.Log.w("DotLauncher","Widget display unavailable",ex);}
        gap(body,16);
    }
    private void manageWidget(){
        if(!widgetsReady){toast("Layanan widget tidak tersedia");return;}
        if(widgetId<0){selectWidget();return;}
        String[] actions={"Tinggi 120 dp","Tinggi 180 dp","Tinggi 240 dp","Hapus widget"};
        dialog().setTitle("Widget home").setItems(actions,(d,n)->{
            if(n==3){try{widgetHost.deleteAppWidgetId(widgetId);}catch(RuntimeException ignored){}widgetId=-1;widgetView=null;invalidateHome();prefs.edit().remove("widget_id").apply();toast("Widget dihapus");if(!settingsOpen)showHome();}
            else{widgetHeight=new int[]{120,180,240}[n];prefs.edit().putInt("widget_height",widgetHeight).apply();invalidateHome();if(!settingsOpen)showHome();}
        }).show();
    }
    private static final class WidgetChoice {
        final AppWidgetProviderInfo provider;
        final String title,app,pkg;
        final WidgetSearchIndex index;
        WidgetChoice(AppWidgetProviderInfo provider,String title,String app,String pkg){
            this.provider=provider;this.title=title;this.app=app;this.pkg=pkg;
            index=new WidgetSearchIndex(title,app,pkg);
        }
    }
    private void selectWidget(){
        if(!visible||!widgetsReady)return;
        if(pendingWidgetId>=0)cancelPendingWidget();
        final int request=++widgetPickerRequest,epoch=workEpoch;
        final View source=root;
        if(widgetPickerDialog!=null&&widgetPickerDialog.isShowing())widgetPickerDialog.dismiss();
        try{loader.execute(()->{
            ArrayList<WidgetChoice> choices=new ArrayList<>();
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                checkScanEpoch(epoch);
                PackageManager pm=getPackageManager();
                HashMap<String,String> appsByPackage=new HashMap<>();
                List<AppWidgetProviderInfo> providers=widgetManager.getInstalledProviders();
                if(providers!=null)for(AppWidgetProviderInfo info:providers){
                    checkScanEpoch(epoch);
                    if(info==null||info.provider==null)continue;
                    String pkg=info.provider.getPackageName(),app=appsByPackage.get(pkg);
                    if(app==null){
                        try{CharSequence label=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0));app=label==null?pkg:label.toString();}
                        catch(PackageManager.NameNotFoundException|RuntimeException unavailable){app=pkg;}
                        appsByPackage.put(pkg,app);
                    }
                    String title;
                    try{CharSequence label=info.loadLabel(pm);title=label==null?app:label.toString();}
                    catch(RuntimeException unavailable){title=app;}
                    choices.add(new WidgetChoice(info,title,app,pkg));
                }
                Collator coll=Collator.getInstance();
                choices.sort((x,y)->{int c=coll.compare(x.app,y.app);if(c==0)c=coll.compare(x.title,y.title);return c!=0?c:x.provider.provider.flattenToString().compareTo(y.provider.provider.flattenToString());});
            }catch(CancellationException cancel){return;}catch(RuntimeException ex){android.util.Log.w("DotLauncher","Widget catalog unavailable",ex);}
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||startupFailed||!BatteryPolicy.activeEpoch(visible,workEpoch,epoch)||request!=widgetPickerRequest||root!=source)return;
                if(choices.isEmpty()){toast("Tidak ada widget yang dapat dipilih");return;}
                showWidgetPicker(choices);
            });
        });}catch(RejectedExecutionException ignored){toast("Pemilih widget tidak tersedia");}
    }
    private void showWidgetPicker(ArrayList<WidgetChoice> choices){
        Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout page=vertical();page.setFocusableInTouchMode(true);page.setBackgroundColor(surface());page.setPadding(dp(18),dp(14),dp(18),dp(10));
        LinearLayout header=horizontal();cornerBtn(header,R.drawable.ic_close,"Tutup pemilih widget",dialog::dismiss);
        TextView heading=text("Pilih widget",24,WHITE,true);LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(0,WRAP,1);hp.leftMargin=dp(8);header.addView(heading,hp);page.addView(header,lp(MATCH,WRAP));gap(page,14);
        SearchBox searchBox=searchBox("Cari aplikasi atau widget");EditText field=searchBox.field;page.addView(searchBox.shell,lp(MATCH,52));gap(page,8);
        TextView count=text("",13,MUTE,false);count.setPadding(dp(4),dp(5),0,dp(7));page.addView(count,lp(MATCH,WRAP));
        FrameLayout results=new FrameLayout(this);ListView list=new ListView(this);list.setDivider(new ColorDrawable(LauncherPalette.get(themeMode).stroke));list.setDividerHeight(dp(1));list.setSelector(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,R_SM)));list.setContentDescription("Daftar widget yang tersedia");
        results.addView(list,new FrameLayout.LayoutParams(MATCH,MATCH));
        TextView empty=text("Tidak ada widget yang cocok.\nCoba kata kunci lain.",15,MUTE,false);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(20),dp(12),dp(20),dp(12));results.addView(empty,new FrameLayout.LayoutParams(MATCH,MATCH));list.setEmptyView(empty);
        page.addView(results,new LinearLayout.LayoutParams(MATCH,0,1));
        ArrayList<WidgetChoice> matches=new ArrayList<>(choices);
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return matches.size();}
            public Object getItem(int position){return matches.get(position);}
            public long getItemId(int position){return position;}
            public View getView(int position,View old,ViewGroup parent){
                LinearLayout row;
                if(old instanceof LinearLayout&&old.getTag() instanceof TextView[]){row=(LinearLayout)old;}
                else{
                    row=vertical();row.setPadding(dp(6),dp(12),dp(6),dp(12));row.setMinimumHeight(dp(68));
                    TextView title=text("",16,WHITE,true);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);row.addView(title,lp(MATCH,WRAP));gap(row,4);
                    TextView detail=text("",12,MUTE,false);detail.setMaxLines(2);detail.setEllipsize(TextUtils.TruncateAt.END);row.addView(detail,lp(MATCH,WRAP));row.setTag(new TextView[]{title,detail});
                }
                WidgetChoice choice=matches.get(position);TextView[] labels=(TextView[])row.getTag();
                labels[0].setText(choice.title);labels[1].setText(choice.app.equals(choice.pkg)?choice.pkg:choice.app+" · "+choice.pkg);
                row.setContentDescription(choice.title+", "+choice.app);return row;
            }
        };
        list.setAdapter(adapter);count.setText(matches.size()+" widget");
        field.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int c,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int c){
                SearchIndex.Query q=new SearchIndex.Query(s.toString());matches.clear();
                if(q.empty())matches.addAll(choices);
                else{
                    TreeMap<Integer,ArrayList<WidgetChoice>> ranked=new TreeMap<>();
                    for(WidgetChoice choice:choices){int rank=choice.index.score(q);if(rank>=0)ranked.computeIfAbsent(rank,k->new ArrayList<>()).add(choice);}
                    for(ArrayList<WidgetChoice> bucket:ranked.values())matches.addAll(bucket);
                }
                adapter.notifyDataSetChanged();list.setSelection(0);count.setText(matches.size()+" dari "+choices.size()+" widget");
            }
            public void afterTextChanged(Editable e){}
        });
        field.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){InputMethodManager ime=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(field.getWindowToken(),0);return true;}return false;});
        list.setOnItemClickListener((parent,view,position,id)->{
            if(position<0||position>=matches.size()||!visible)return;
            WidgetChoice chosen=matches.get(position);
            dialog.dismiss();bindWidget(chosen.provider);
        });
        dialog.setContentView(page);dialog.setOnDismissListener(d->{if(widgetPickerDialog==dialog)widgetPickerDialog=null;});
        widgetPickerDialog=dialog;dialog.show();
        Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawable(new ColorDrawable(surface()));window.setLayout(MATCH,MATCH);window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
        page.requestFocus();
    }
    private void bindWidget(AppWidgetProviderInfo info){
        try{
            pendingWidgetId=widgetHost.allocateAppWidgetId();prefs.edit().putInt("pending_widget",pendingWidgetId).apply();
            if(widgetManager.bindAppWidgetIdIfAllowed(pendingWidgetId,info.getProfile(),info.provider,widgetOptions()))configurePendingWidget();
            else{
                Intent request=new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
                request.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,pendingWidgetId);request.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,info.provider);request.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE,info.getProfile());request.putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS,widgetOptions());
                startActivityForResult(request,REQ_WIDGET_BIND);
            }
        }catch(RuntimeException ex){cancelPendingWidget();toast("HyperOS belum mengizinkan widget ini.");}
    }
    private void configurePendingWidget(){
        try{AppWidgetProviderInfo info=widgetManager.getAppWidgetInfo(pendingWidgetId);if(info==null){cancelPendingWidget();toast("Binding widget gagal");return;}
            if(info.configure!=null)widgetHost.startAppWidgetConfigureActivityForResult(this,pendingWidgetId,0,REQ_WIDGET_CONFIG,null);
            else finishPendingWidget();
        }catch(RuntimeException ex){cancelPendingWidget();toast("Konfigurasi widget tidak tersedia.");}
    }
    private void finishPendingWidget(){
        if(pendingWidgetId<0)return;
        try{if(widgetManager.getAppWidgetInfo(pendingWidgetId)==null){cancelPendingWidget();toast("Widget tidak terikat.");return;}}catch(RuntimeException ex){cancelPendingWidget();toast("Widget gagal dimuat.");return;}
        widgetId=pendingWidgetId;pendingWidgetId=-1;widgetView=null;invalidateHome();prefs.edit().putInt("widget_id",widgetId).remove("pending_widget").apply();showHome();
    }
    private void cancelPendingWidget(){if(pendingWidgetId>=0){try{if(widgetHost!=null)widgetHost.deleteAppWidgetId(pendingWidgetId);}catch(RuntimeException ignored){}pendingWidgetId=-1;prefs.edit().remove("pending_widget").apply();}}
    private static final String[] PAGE_TITLES={"Pengaturan","Home & Dock","App Drawer","Tampilan","Aplikasi & data","Sistem & performa","Jam"};
    private static final String[] PAGE_SUBTITLES={"Personalisasi launcher","Pintasan, search, dock dan cara membuka drawer","Tab, kategori, grid dan search","Tema, ikon dan gerakan","Widget, aplikasi tersembunyi, riwayat","Kompatibilitas, pengukuran dan diagnostik","Model jam dan tanggal di Home"};
    private void showOptions(){
        settingsFromDrawer=drawer;if(dockEdit){dockEdit=false;lastDockRender="";}hideKeyboard();renderSettingsPage(0,0);
    }
    private void backSettings(){
        if(settingsPage!=0){renderSettingsPage(0,0);return;}
        if(settingsFromDrawer)showDrawer(false);else showHome();
    }
    private LinearLayout settingsCard(LinearLayout body,String section){
        if(section!=null&&!section.isEmpty()){TextView t=sectionTitle(section);t.setPadding(dp(4),0,0,0);body.addView(t);gap(body,8);}
        LinearLayout group=vertical();group.setPadding(dp(16),dp(8),dp(16),dp(12));group.setBackground(rounded(card(),R_LG));body.addView(group,lp(MATCH,WRAP));gap(body,20);return group;
    }
    private void renderSettingsPage(int page,int restoreY){
        settingsPage=Math.max(0,Math.min(PAGE_TITLES.length-1,page));rendersSettings=true;setScreen(false);rendersSettings=false;settingsOpen=true;
        LinearLayout top=horizontal();cornerBtn(top,R.drawable.ic_back,"Kembali",this::backSettings);
        LinearLayout heading=vertical();heading.addView(text(PAGE_TITLES[settingsPage],24,WHITE,true));gap(heading,4);heading.addView(text(PAGE_SUBTITLES[settingsPage],13,MUTE,false));
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(0,WRAP,1);titleParams.leftMargin=dp(8);top.addView(heading,titleParams);screen.addView(top,lp(MATCH,WRAP));gap(screen,16);
        ScrollView sc=new ScrollView(this);settingsScroll=sc;sc.setVerticalScrollBarEnabled(false);sc.setFillViewport(true);LinearLayout body=vertical();
        if(settingsPage==0){
            LinearLayout banner=vertical();banner.setPadding(dp(20),dp(18),dp(20),dp(18));banner.setBackground(rounded(panel(),R_LG));
            SpannableString word=new SpannableString("dot.");word.setSpan(new android.text.style.ForegroundColorSpan(accent()),3,4,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            TextView mark=text("",28,WHITE,true);mark.setText(word);banner.addView(mark);gap(banner,8);
            banner.addView(text("Versi 3.9 beta · Native Android · Offline",13,MUTE,false));gap(banner,4);
            banner.addView(text((appsLoaded?apps.size()+" aplikasi":"Memuat aplikasi…")+" · Tema "+(new String[]{"Midnight","Forest","Dot Mono","AMOLED","Kosmos"}[LauncherPalette.sanitize(themeMode)]),13,MUTE,false));
            body.addView(banner,lp(MATCH,WRAP));gap(body,20);
            int[] icons={0,R.drawable.ic_home,R.drawable.ic_apps,R.drawable.ic_palette,R.drawable.ic_layers,R.drawable.ic_tune,R.drawable.ic_clock};
            LinearLayout hub=vertical();hub.setBackground(rounded(card(),R_LG));hub.setPadding(dp(8),dp(6),dp(8),dp(6));
            for(int i:new int[]{1,2,3,6,4,5}){
                final int next=i;LinearLayout item=horizontal();item.setPadding(dp(8),dp(12),dp(8),dp(12));
                FrameLayout badge=new FrameLayout(this);badge.setBackground(rounded(panel(),R_SM));badge.addView(icon(icons[i],accent()),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));item.addView(badge,lp(44,44));
                LinearLayout words=vertical();words.addView(text(PAGE_TITLES[i],16,WHITE,true));gap(words,4);TextView sub=text(PAGE_SUBTITLES[i],13,MUTE,false);sub.setMaxLines(2);words.addView(sub);LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,WRAP,1);wp.leftMargin=dp(14);wp.rightMargin=dp(8);item.addView(words,wp);
                item.addView(icon(R.drawable.ic_chevron_right,secondary()),lp(20,20));item.setContentDescription(PAGE_TITLES[i]+". "+PAGE_SUBTITLES[i]);press(item,R_MD,()->renderSettingsPage(next,0));hub.addView(item,lp(MATCH,WRAP));
            }
            body.addView(hub,lp(MATCH,WRAP));gap(body,12);
            TextView tip=text("Tip: tahan area kosong di Home untuk membuka pengaturan ini.",12,MUTE,false);tip.setPadding(dp(4),0,dp(4),0);body.addView(tip,lp(MATCH,WRAP));
        }else if(settingsPage==1){
            LinearLayout home=settingsCard(body,"AREA HOME");
            home.addView(toggle("Tampilkan Pintasan",showShortcuts,(b,v)->{showShortcuts=v;prefs.edit().putBoolean("show_shortcuts",v).apply();invalidateHome();}),lp(MATCH,WRAP));
            home.addView(toggle("Tampilkan Terakhir Dibuka",showRecents,(b,v)->{showRecents=v;prefs.edit().putBoolean("show_recents",v).apply();invalidateHome();}),lp(MATCH,WRAP));
            home.addView(toggle("Search bar Home",homeSearchEnabled,(b,v)->{homeSearchEnabled=v;prefs.edit().putBoolean("home_search",v).apply();invalidateHome();}),lp(MATCH,WRAP));
            home.addView(toggle("Nama ikon pintasan Home",showLabels,(b,v)->{showLabels=v;prefs.edit().putBoolean("labels",v).apply();invalidateBoth();}),lp(MATCH,WRAP));
            home.addView(text("Favorit, riwayat dan Dock terpisah. Menyembunyikan bagian Home tidak menghapus datanya.",12,MUTE,false));
            LinearLayout dockSettings=settingsCard(body,"DOCK");
            int max=DockLayout.maxSlots(getResources().getConfiguration().screenWidthDp,getResources().getConfiguration().smallestScreenWidthDp,dockVertical);
            settingRow(dockSettings,"Jumlah slot",""+requestedDockSlots+" slot · "+homeDock.limit()+" terlihat",()->{String[] values=new String[max-3];for(int j=0;j<values.length;j++)values[j]=(j+4)+" slot";dialog().setTitle("Jumlah slot Dock").setSingleChoiceItems(values,Math.max(0,Math.min(values.length-1,requestedDockSlots-4)),(d,idx)->{requestedDockSlots=idx+4;prefs.edit().putInt("dock_count",requestedDockSlots).apply();computeDockLayout();invalidateHome();d.dismiss();redisplaySettings();}).setNegativeButton("Batal",null).show();});
            final TextView dockLevel=text("Transparansi Dock "+dockTransparency+"%",15,WHITE,false);dockLevel.setPadding(0,dp(12),0,0);dockSettings.addView(dockLevel,lp(MATCH,WRAP));
            dockSettings.addView(slider("Transparansi Dock",100,dockTransparency,value->dockLevel.setText("Transparansi Dock "+value+"%"),value->{dockTransparency=value;prefs.edit().putInt("dock_transparency",value).apply();invalidateHome();}),lp(MATCH,WRAP));
            dockSettings.addView(toggle("Efek kaca Dock",dockGlass,(b,v)->{
                dockGlass=v;SharedPreferences.Editor edit=prefs.edit().putBoolean("dock_glass",v);
                // A fully opaque dock would hide the glass, so start from a visible level.
                if(v&&dockTransparency==0){dockTransparency=55;edit.putInt("dock_transparency",dockTransparency);}
                edit.apply();invalidateHome();redisplaySettings();}),lp(MATCH,WRAP));
            dockSettings.addView(toggle("Label ikon Dock",dockLabels,(b,v)->{dockLabels=v;prefs.edit().putBoolean("dock_labels",v).apply();invalidateHome();}),lp(MATCH,WRAP));
            dockSettings.addView(toggle("Dock landscape di kiri",dockLeft,(b,v)->{dockLeft=v;prefs.edit().putBoolean("dock_left",v).apply();invalidateHome();}),lp(MATCH,WRAP));
            dockSettings.addView(toggle("Aksi kedua swipe up ikon",dockSecondary,(b,v)->{dockSecondary=v;prefs.edit().putBoolean("dock_secondary",v).apply();}),lp(MATCH,WRAP));
            settingRow(dockSettings,"Kelola aplikasi Dock","Slot independen, tambah / ganti / hapus",this::manageDock);
            settingRow(dockSettings,"Edit Dock di Home","Tampilkan slot kosong; tekan Back untuk selesai",this::openDockEdit);
            dockSettings.addView(text("Di Drawer: tahan ikon lalu lepas untuk menu Tambahkan ke Dock, atau tahan dan geser ke slot Dock.",12,MUTE,false));
            LinearLayout accessCard=settingsCard(body,"BUKA DRAWER");
            RadioGroup access=new RadioGroup(this);access.setOrientation(LinearLayout.VERTICAL);
            String[] names={"Swipe up","Tombol drawer di dock","Swipe up + tombol drawer"};
            for(int i=0;i<names.length;i++){
                RadioButton option=new RadioButton(this);option.setId(View.generateViewId());option.setText(names[i]);option.setTextColor(primary());option.setTextSize(15);option.setMinHeight(dp(48));option.setTag(i);
                option.setButtonTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent(),secondary()}));access.addView(option,new RadioGroup.LayoutParams(MATCH,WRAP));if(i==drawerAccess)access.check(option.getId());
            }
            access.setOnCheckedChangeListener((group,id)->{View choice=group.findViewById(id);if(choice==null||!(choice.getTag() instanceof Integer))return;drawerAccess=DrawerAccess.sanitize((Integer)choice.getTag());prefs.edit().putInt("drawer_access",drawerAccess).apply();invalidateHome();});
            accessCard.addView(access,lp(MATCH,WRAP));settingRow(accessCard,"Buka laci sekarang","Akses cadangan dari pengaturan",()->openDrawerFilter(0));
        }else if(settingsPage==2){
            LinearLayout tabs=settingsCard(body,"TAB DRAWER");
            TextView always=text("Semua  ·  selalu aktif",15,MUTE,true);always.setMinHeight(dp(48));always.setGravity(Gravity.CENTER_VERTICAL);tabs.addView(always,lp(MATCH,WRAP));
            String[] labels={"","Favorit","Terakhir","Kategori"};
            for(int i=1;i<DrawerTabs.COUNT;i++){final int tab=i;tabs.addView(toggle("Tampilkan "+labels[tab],DrawerTabs.enabled(drawerTabMask,tab),(b,v)->{drawerTabMask=DrawerTabs.toggle(drawerTabMask,tab,v);prefs.edit().putInt("drawer_tabs",drawerTabMask).apply();invalidateDrawer();invalidateHome();}),lp(MATCH,WRAP));}
            tabs.addView(text("Geser horizontal hanya melalui tab yang aktif. Data tetap tersimpan meskipun tab disembunyikan.",12,MUTE,false));
            LinearLayout layout=settingsCard(body,"LAYOUT DRAWER");
            gap(layout,6);layout.addView(text("Kolom grid",16,WHITE,true));gap(layout,10);LinearLayout col=segmentTrack();
            for(int n:new int[]{4,5}){TextView choice=segment(col,n+" kolom",()->{if(columns!=n){columns=n;prefs.edit().putInt("columns",n).apply();invalidateDrawer();redisplaySettings();}});styleSegment(choice,columns==n);}layout.addView(col,lp(MATCH,48));gap(layout,8);
            settingRow(layout,"Ukuran ikon Drawer",new String[]{"Kecil","Normal","Besar"}[drawerIconMode],()->dialog().setTitle("Ukuran ikon Drawer").setSingleChoiceItems(new String[]{"Kecil","Normal","Besar"},drawerIconMode,(d,n)->{drawerIconMode=n;prefs.edit().putInt("drawer_icon_mode",n).apply();invalidateDrawer();d.dismiss();redisplaySettings();}).setNegativeButton("Batal",null).show());
            layout.addView(toggle("Nama ikon Drawer",drawerLabels,(b,v)->{drawerLabels=v;prefs.edit().putBoolean("drawer_labels",v).apply();invalidateDrawer();}),lp(MATCH,WRAP));
            layout.addView(toggle("Search bar Drawer",drawerSearchEnabled,(b,v)->{drawerSearchEnabled=v;prefs.edit().putBoolean("drawer_search",v).apply();if(!v){lastQuery="";tabPositions.clear();}invalidateDrawer();}),lp(MATCH,WRAP));
            layout.addView(text("Dock tetap di Home. Indikator scroll tipis tidak interaktif; tombol A–Z membawa ke huruf aplikasi.",12,MUTE,false));
            LinearLayout cats=settingsCard(body,"KATEGORI APLIKASI");
            cats.addView(text("Kategori otomatis menggunakan metadata Android. Untuk menyesuaikan, tahan ikon aplikasi lalu pilih Ubah kategori. Aplikasi tanpa kategori masuk Lainnya.",13,MUTE,false));gap(cats,8);
            settingRow(cats,"Reset kategori manual","Kembali ke kategori otomatis",()->dialog().setTitle("Reset kategori manual?").setMessage("Aplikasi dan favorit tetap ada.").setNegativeButton("Batal",null).setPositiveButton("Reset",(d,w)->{categoryOverrides.clear();saveCategories();drawerDataDirty=true;toast("Kategori direset");}).show());
        }else if(settingsPage==3){
            LinearLayout themes=settingsCard(body,"TEMA");
            String[] names={"Midnight","Forest","Dot Mono · Nothing-inspired","AMOLED · Pure Black","Kosmos · Biru angkasa"};
            for(int i=0;i<names.length;i++){
                final int value=i;LauncherPalette preview=LauncherPalette.get(i);LinearLayout row=horizontal();row.setPadding(dp(4),dp(8),dp(4),dp(8));row.setMinimumHeight(dp(56));
                // Swatch previews the real palette: surface, a card stripe and the accent dot.
                FrameLayout swatch=new FrameLayout(this);GradientDrawable base=rounded(preview.surface,R_SM);base.setStroke(dp(1),preview.stroke);swatch.setBackground(base);
                View stripe=new View(this);stripe.setBackground(rounded(preview.card,4));FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(dp(26),dp(8),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);sp.bottomMargin=dp(7);swatch.addView(stripe,sp);
                View dot=new View(this);GradientDrawable dotShape=new GradientDrawable();dotShape.setShape(GradientDrawable.OVAL);dotShape.setColor(preview.accent);dot.setBackground(dotShape);FrameLayout.LayoutParams dpp=new FrameLayout.LayoutParams(dp(12),dp(12),Gravity.TOP|Gravity.CENTER_HORIZONTAL);dpp.topMargin=dp(8);swatch.addView(dot,dpp);
                row.addView(swatch,lp(44,44));
                TextView name=text(names[i],15,WHITE,themeMode==i);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,WRAP,1);np.leftMargin=dp(14);row.addView(name,np);
                ImageView check=icon(R.drawable.ic_check,accent());check.setVisibility(themeMode==i?View.VISIBLE:View.INVISIBLE);row.addView(check,lp(22,22));
                row.setSelected(themeMode==i);row.setContentDescription(names[i]+(themeMode==i?", dipilih":""));press(row,R_SM,()->selectTheme(value));themes.addView(row,lp(MATCH,WRAP));
            }
            if(themeMode==LauncherPalette.MONO)themes.addView(toggle("Ikon monokrom",monoIcons,(b,v)->{monoIcons=v;prefs.edit().putBoolean("mono_icons",v).apply();invalidateBoth();}),lp(MATCH,WRAP));
            LinearLayout wall=settingsCard(body,"WALLPAPER");
            if(wallpaperBitmap!=null){
                View preview=new View(this);final WallpaperDrawable shown=new WallpaperDrawable(wallpaperBitmap,wallpaperDim);preview.setBackground(shown);
                preview.setOutlineProvider(new ViewOutlineProvider(){@Override public void getOutline(View v,android.graphics.Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(R_MD));}});preview.setClipToOutline(true);
                preview.setContentDescription("Pratinjau wallpaper");LinearLayout.LayoutParams previewParams=lp(100,220);previewParams.gravity=Gravity.CENTER_HORIZONTAL;previewParams.topMargin=dp(8);wall.addView(preview,previewParams);gap(wall,12);
                final TextView level=text("Kegelapan "+wallpaperDim+"%",15,WHITE,false);wall.addView(level,lp(MATCH,WRAP));gap(wall,4);
                SeekBar bar=new SeekBar(this);bar.setMax(WallpaperPolicy.MAX_DIM);bar.setProgress(wallpaperDim);bar.setContentDescription("Kegelapan wallpaper");bar.setMinimumHeight(dp(48));
                bar.setProgressTintList(ColorStateList.valueOf(accent()));bar.setThumbTintList(ColorStateList.valueOf(accent()));bar.setProgressBackgroundTintList(ColorStateList.valueOf(palette().stroke));
                bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                    boolean tracking;
                    // TalkBack and arrow keys change the value without start/stop tracking callbacks.
                    @Override public void onProgressChanged(SeekBar b,int value,boolean fromUser){level.setText("Kegelapan "+value+"%");shown.setDim(value);if(backdrop!=null)backdrop.setDim(value);if(fromUser&&!tracking)save(value);}
                    @Override public void onStartTrackingTouch(SeekBar b){tracking=true;}
                    @Override public void onStopTrackingTouch(SeekBar b){tracking=false;save(b.getProgress());}
                    private void save(int value){wallpaperDim=WallpaperPolicy.clampDim(value);prefs.edit().putInt("wallpaper_dim",wallpaperDim).apply();invalidateHome();}
                });
                wall.addView(bar,lp(MATCH,WRAP));
                wall.addView(toggle("Tampilkan di Drawer",wallpaperInDrawer,(b,v)->{wallpaperInDrawer=v;prefs.edit().putBoolean("wallpaper_drawer",v).apply();invalidateDrawer();}),lp(MATCH,WRAP));
            }
            if(themeMode==LauncherPalette.KOSMOS)wall.addView(text(wallpaperBitmap==null?"Tema Kosmos memakai latar bintang bawaan.":"Hapus wallpaper untuk melihat latar bintang Kosmos.",13,MUTE,false),lp(MATCH,WRAP));
            settingRow(wall,wallpaperBitmap==null?"Pilih gambar":"Ganti gambar","Dari galeri; disalin ke penyimpanan Dot saja",this::pickWallpaper);
            if(wallpaperBitmap!=null)settingRow(wall,"Hapus wallpaper","Kembali ke warna tema",this::removeWallpaper);
            wall.addView(text("Berlaku di Home. Wallpaper sistem dan live wallpaper tidak dipakai. Naikkan kegelapan jika teks sulit dibaca.",12,MUTE,false));
            LinearLayout packs=settingsCard(body,"ICON PACK");
            IconPack active=iconPack;String activeName="Ikon bawaan aplikasi";
            if(active!=null){try{activeName=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(active.pkg,0)).toString();}catch(PackageManager.NameNotFoundException e){activeName="Tidak terpasang · memakai ikon bawaan";}}
            settingRow(packs,"Pilih icon pack",activeName,this::chooseIconPack);
            LinearLayout motions=settingsCard(body,"GERAKAN");
            motions.addView(toggle("Gerakan halus (refresh tinggi)",smoothMotion,(b,v)->{smoothMotion=v;prefs.edit().putBoolean("smooth_motion",v).apply();if(!v)applyRefreshRate(0);}),lp(MATCH,WRAP));
            motions.addView(text("Meminta refresh rate tertinggi hanya saat layar disentuh. Nonaktif otomatis saat hemat baterai. Sistem bisa mengabaikan permintaan ini.",12,MUTE,false));
            motions.addView(toggle("Parallax latar",parallaxEnabled,(b,v)->{parallaxEnabled=v;prefs.edit().putBoolean("parallax",v).apply();refreshParallaxZoom();}),lp(MATCH,WRAP));
            motions.addView(text("Wallpaper atau langit Kosmos ikut bergeser pelan saat layar digeser. Gambar diperbesar 6% agar tepinya tidak terlihat; tidak diperbesar saat animasi dikurangi atau hemat baterai.",12,MUTE,false));
            motions.addView(toggle("Kurangi animasi launcher",reduceMotion,(b,v)->{reduceMotion=v;prefs.edit().putBoolean("reduce_motion",v).apply();if(v)resetMotion(screen);invalidateBoth();refreshParallaxZoom();}),lp(MATCH,WRAP));motions.addView(text("Mengikuti pengaturan gerakan Android. Tidak mengubah animasi sistem HyperOS.",12,MUTE,false));
        }else if(settingsPage==4){
            LinearLayout appsCard=settingsCard(body,"APLIKASI & WIDGET");
            settingRow(appsCard,"Widget Home","Atur ukuran, tambah atau hapus widget",this::manageWidget);
            settingRow(appsCard,"Aplikasi tersembunyi","Tampilkan kembali aplikasi dari Dot",this::manageHidden);
            settingRow(appsCard,"Refresh aplikasi","Pindai ulang aplikasi yang terpasang",()->{scanFailures=0;appsDirty=true;refreshApps();toast("Memperbarui aplikasi");});
            LinearLayout backup=settingsCard(body,"BACKUP");
            settingRow(backup,"Simpan backup","Favorit, Dock, folder, kategori dan pengaturan ke file",this::exportBackup);
            settingRow(backup,"Pulihkan backup","Ganti pengaturan dengan isi file backup",this::importBackup);
            backup.addView(text("File berisi daftar aplikasi favorit, tersembunyi dan riwayat. Simpan di tempat pribadi. Widget tidak ikut disimpan.",12,MUTE,false));
            LinearLayout data=settingsCard(body,"DATA LOKAL");
            data.addView(toggle("Catat aplikasi yang dibuka",recordHistory,(b,v)->{recordHistory=v;prefs.edit().putBoolean("record_history",v).apply();lastRecentRender="";invalidateHome();}),lp(MATCH,WRAP));
            data.addView(text("Nonaktifkan untuk berhenti mencatat pembukaan berikutnya. Riwayat lama bisa dihapus terpisah.",12,MUTE,false));
            settingRow(data,"Bersihkan cache ikon","Bangun ulang ikon; Dock dan pengaturan tetap tersimpan",()->{iconGeneration++;invalidatePackageIcons(null);invalidateBoth();drawerDataDirty=true;toast("Cache ikon dibersihkan");});
            settingRow(data,"Reset favorit","Kembalikan daftar favorit awal",()->dialog().setTitle("Reset favorit Dot?").setMessage("Data aplikasi lain tidak berubah.").setNegativeButton("Batal",null).setPositiveButton("Reset",(d,w)->{favorites.clear();seedFavorites();saveFavorites();drawerDataDirty=true;toast("Favorit direset");}).show());
            settingRow(data,"Hapus riwayat","Hanya riwayat yang dicatat Dot",()->dialog().setTitle("Hapus riwayat Dot?").setMessage("Aplikasi dan favorit tidak berubah.").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,w)->{recent.clear();prefs.edit().remove("recent").apply();drawerDataDirty=true;toast("Riwayat Dot dihapus");}).show());
            data.addView(text("Semua data pengaturan, favorit dan riwayat disimpan lokal. Dot tidak memiliki akses Internet.",12,MUTE,false));
        }else if(settingsPage==6){
            LinearLayout general=settingsCard(body,"JAM DI HOME");
            general.addView(toggle("Tampilkan jam dan tanggal",showClock,(b,v)->{showClock=v;prefs.edit().putBoolean("show_clock",v).apply();invalidateHome();}),lp(MATCH,WRAP));
            general.addView(toggle("Efek kaca pada jam",clockGlass,(b,v)->{clockGlass=v;prefs.edit().putBoolean("clock_glass",v).apply();invalidateHome();}),lp(MATCH,WRAP));
            general.addView(text(wallpaperBitmap==null?"Efek kaca paling terlihat setelah memasang wallpaper di Tampilan.":"Berlaku untuk semua model jam di Home.",12,MUTE,false));
            body.addView(sectionTitle("MODEL JAM"));gap(body,8);
            for(int i=0;i<ClockStyle.NAMES.length;i++){
                final int style=i;boolean selected=clockStyle()==i;
                LinearLayout item=vertical();item.setPadding(dp(16),dp(12),dp(16),dp(16));
                GradientDrawable frame=rounded(card(),R_LG);if(selected)frame.setStroke(dp(2),accent());item.setBackground(frame);
                LinearLayout head=horizontal();head.addView(text(ClockStyle.NAMES[i],14,WHITE,true),new LinearLayout.LayoutParams(0,WRAP,1));
                ImageView check=icon(R.drawable.ic_check,accent());check.setVisibility(selected?View.VISIBLE:View.INVISIBLE);head.addView(check,lp(20,20));
                item.addView(head,lp(MATCH,WRAP));gap(item,10);item.addView(clockBlock(style,true),lp(MATCH,WRAP));
                item.setContentDescription("Model jam "+ClockStyle.NAMES[i]+(selected?", dipilih":""));item.setSelected(selected);
                press(item,R_LG,()->{savedClockStyle=style;prefs.edit().putInt("clock_style",style).apply();invalidateHome();redisplaySettings();});
                body.addView(item,lp(MATCH,WRAP));gap(body,10);
            }
        }else{
            LinearLayout compat=settingsCard(body,"KOMPATIBILITAS");
            settingRow(compat,"Launcher default","Pilih Dot atau POCO Launcher",this::chooseHome);
            settingRow(compat,"Pengaturan Android","Pengaturan perangkat",this::openSettings);
            compat.addView(text("Android native · API "+Build.VERSION.SDK_INT+" · "+Build.MODEL,13,MUTE,false));
            settingRow(compat,"Diagnostik Dual Apps / profil","Profil terlihat: "+visibleProfileCount+" · aplikasi tambahan: "+additionalProfileApps,()->dialog().setTitle("Profil Android yang dapat diakses").setMessage("Profil terlihat: "+visibleProfileCount+"\nAplikasi profil tambahan: "+additionalProfileApps+"\nProfil tidak dapat dibaca: "+profileFailures+"\nIkon P menandai profil tambahan yang diizinkan Android. Jika Dual Apps tidak muncul, HyperOS mungkin tidak mengekspos profil tersebut ke launcher pihak ketiga. Jadikan Dot default dan refresh aplikasi.").setPositiveButton("OK",null).show());
            LinearLayout battery=settingsCard(body,"BATERAI");
            battery.addView(toggle("Hemat ekstra",extraSaver,(b,v)->{extraSaver=v;prefs.edit().putBoolean("extra_saver",v).apply();invalidateBoth();refreshParallaxZoom();if(v){resetMotion(screen);resetMotion(drawerPage);}redisplaySettings();}),lp(MATCH,WRAP));
            battery.addView(text("Normal: scan fallback 10 menit saat kembali ke launcher. Hemat ekstra atau Battery Saver Android: 30 menit, animasi launcher nonaktif. Perubahan aplikasi tetap memicu refresh saat aktif.",12,MUTE,false));
            settingRow(battery,"Uji idle 60 detik","Ukur CPU proses Dot tanpa animasi atau interaksi",this::startIdleTest);
            settingRow(battery,"Hasil uji idle","CPU proses, scan, decode ikon; bukan persentase baterai",this::showIdleReport);
            settingRow(battery,"Diagnostik kerja launcher","Scan dibatalkan: "+abortedScans+" · decode ikon: "+iconDecodes.get(),()->dialog().setTitle("Aktivitas launcher").setMessage("Scan dibatalkan saat tidak aktif: "+abortedScans+"\nPermintaan ikon dibatalkan saat pause: "+backgroundIconCancelled+"\nDecode ikon dimulai: "+iconDecodes.get()+"\nAntrean ikon: "+iconLoader.getQueue().size()+"\nCPU proses sejak mulai: "+android.os.Process.getElapsedCpuTime()+" ms\nTidak mengukur mAh atau konsumsi daya perangkat.").setPositiveButton("Tutup",null).show());
            LinearLayout perf=settingsCard(body,"PERFORMA");
            settingRow(perf,"Ukur kelancaran 20 detik","Frame time dan deadline Android",this::startFrameCapture);
            settingRow(perf,"Hasil pengukuran","Laporan frame time, scan dan cache",this::showPerformanceReport);
            settingRow(perf,"Diagnostik katalog","Scan terakhir: "+lastScanMillis+" ms · gagal beruntun: "+scanFailures,()->dialog().setTitle("Katalog aplikasi").setMessage("Aplikasi: "+apps.size()+"\nScan aktif: "+loadingApps+"\nGagal beruntun: "+scanFailures+"\nCache ikon: "+(iconCache.size()/1024)+" KiB\nKatalog sebelumnya dipertahankan jika scan gagal.").setPositiveButton("Tutup",null).show());
            settingRow(perf,"Statistik buka aplikasi","Waktu dispatch ke Android, bukan cold-start aplikasi",()->dialog().setTitle("Dispatch launcher").setMessage(launchStats.summary()).setPositiveButton("Tutup",null).show());
            LinearLayout about=settingsCard(body,"TENTANG DOT");about.addView(text("Dot Launcher 3.9 beta · Native offline",15,WHITE,true));gap(about,8);
            about.addView(text("Tanpa root, Accessibility service, iklan, usage access atau Internet. Panel Recents dan animasi sistem tetap dikontrol POCO / Android. Widget memerlukan persetujuan sistem.",13,MUTE,false));
        }
        gap(body,8);sc.addView(body);screen.addView(sc,new LinearLayout.LayoutParams(MATCH,0,1));
        if(restoreY>0)sc.post(()->{if(settingsOpen&&settingsScroll==sc)sc.scrollTo(0,restoreY);});
    }
    private Switch toggle(String label,boolean checked,android.widget.CompoundButton.OnCheckedChangeListener listener){
        Switch sw=new Switch(this);sw.setText(label);sw.setTextColor(primary());sw.setTextSize(15);sw.setMinHeight(dp(52));sw.setChecked(checked);sw.setSwitchPadding(dp(12));
        int[][] states={new int[]{android.R.attr.state_checked},new int[]{}};
        sw.setThumbTintList(new ColorStateList(states,new int[]{accent(),secondary()}));
        sw.setTrackTintList(new ColorStateList(states,new int[]{DockLayout.opaqueBlend(accent(),card(),45),palette().stroke}));sw.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
        sw.setOnCheckedChangeListener(listener);return sw;
    }
    private void redisplaySettings(){
        int y=settingsScroll==null?0:settingsScroll.getScrollY();renderSettingsPage(settingsPage,y);
    }
    private void settingRow(LinearLayout container,String title,String subtitle,Runnable action){
        LinearLayout row=horizontal();row.setPadding(0,dp(12),0,dp(12));row.setMinimumHeight(dp(56));LinearLayout words=vertical();words.addView(text(title,16,WHITE,false));gap(words,4);TextView small=text(subtitle,13,MUTE,false);small.setMaxLines(2);words.addView(small);LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,WRAP,1);wp.rightMargin=dp(8);row.addView(words,wp);row.addView(icon(R.drawable.ic_chevron_right,secondary()),lp(20,20));row.setContentDescription(title+". "+subtitle);press(row,R_SM,action);container.addView(row,lp(MATCH,WRAP));
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        // UI_HIDDEN alone is not pressure: preserve cached icons across normal app launches.
        int target=BatteryPolicy.cacheTarget(level,cacheLimit);
        if(target<cacheLimit){memoryTrims++;iconCache.trimToSize(target);}
    }
    private static final int REQ_BACKUP_SAVE=73,REQ_BACKUP_OPEN=74;
    private void exportBackup(){
        try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"dot-launcher-backup.json"),REQ_BACKUP_SAVE);}
        catch(RuntimeException e){toast("Pemilih file tidak tersedia.");}
    }
    private void importBackup(){
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),REQ_BACKUP_OPEN);}
        catch(RuntimeException e){toast("Pemilih file tidak tersedia.");}
    }
    private void writeBackup(Uri uri){
        final String content;
        try{
            JSONObject values=new JSONObject();
            for(Map.Entry<String,?> e:prefs.getAll().entrySet())if(BackupRules.type(e.getKey())!=0)values.put(e.getKey(),e.getValue());
            content=new JSONObject().put("format",BackupRules.FORMAT).put("version",BackupRules.VERSION).put("values",values).toString(2);
        }catch(JSONException e){toast("Backup gagal dibuat.");return;}
        if(content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>BackupRules.MAX_BYTES){toast("Data terlalu besar untuk dibackup.");return;}
        documents.execute(()->{
            boolean ok=false;
            try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out!=null){out.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));ok=true;}}
            catch(Exception e){android.util.Log.w("DotLauncher","Backup write failed",e);}
            final boolean saved=ok;runOnUiThread(()->toast(saved?"Backup disimpan":"Backup gagal disimpan."));
        });
    }
    private void readBackup(Uri uri){
        documents.execute(()->{
            JSONObject found=null;
            try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();byte[] buffer=new byte[8192];int count;
                while((count=in.read(buffer))>0){bytes.write(buffer,0,count);if(bytes.size()>BackupRules.MAX_BYTES)throw new java.io.IOException("Backup too large");}
                String content=bytes.toString("UTF-8");if(!BackupRules.shallow(content))throw new java.io.IOException("Backup nested too deeply");
                JSONObject file=new JSONObject(content);
                if(BackupRules.FORMAT.equals(file.optString("format"))&&file.optInt("version")==BackupRules.VERSION){JSONObject values=file.getJSONObject("values");if(validBackup(values))found=values;}
            }catch(Exception e){android.util.Log.w("DotLauncher","Backup read failed",e);}
            final JSONObject values=found;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                if(values==null){toast("Bukan file backup Dot yang valid.");return;}
                dialog().setTitle("Pulihkan backup?").setMessage("Pengaturan yang ada di file akan menggantikan yang sekarang. Yang tidak ada di file tetap.").setNegativeButton("Batal",null).setPositiveButton("Pulihkan",(d,w)->restoreBackup(values)).show();
            });
        });
    }
    /** Every known setting must have the right type and readable content, otherwise nothing is restored. */
    private static boolean validBackup(JSONObject values){
        int known=0;Iterator<String> keys=values.keys();
        while(keys.hasNext()){
            String key=keys.next();Object value=values.opt(key);char type=BackupRules.type(key);
            if(type==0)continue;
            if(type=='b'?!(value instanceof Boolean):type=='i'?!(value instanceof Integer):!(value instanceof String))return false;
            char shape=BackupRules.shape(key);
            if(shape!=0){
                String json=((String)value).trim();
                if(!BackupRules.shallow(json)||json.isEmpty()||json.charAt(0)!=shape)return false;
                try{if(shape=='[')new JSONArray(json);else new JSONObject(json);}catch(JSONException e){return false;}
            }
            known++;
        }
        return known>0;
    }
    private void restoreBackup(JSONObject values){
        SharedPreferences.Editor editor=prefs.edit();
        Iterator<String> keys=values.keys();
        while(keys.hasNext()){
            String key=keys.next();Object value=values.opt(key);char type=BackupRules.type(key);
            if(type=='b')editor.putBoolean(key,(Boolean)value);
            else if(type=='i')editor.putInt(key,(Integer)value);
            else if(type=='s')editor.putString(key,(String)value);
        }
        editor.putLong("reset_epoch",System.currentTimeMillis()).apply();
        toast("Backup dipulihkan");recreate();
    }
    private static final int REQ_WALLPAPER=75;
    private Bitmap wallpaperBitmap;private WallpaperDrawable backdrop;private int wallpaperDim=WallpaperPolicy.DEFAULT_DIM;private boolean wallpaperInDrawer,rendersSettings;
    private boolean transparentLayers(boolean isDrawer){return backdropBitmap()!=null&&!rendersSettings&&(!isDrawer||wallpaperInDrawer||wallpaperBitmap==null);}
    private Bitmap spaceSky,spaceBlur;
    /** The picked image wins; otherwise the Kosmos theme paints its own sky, once. */
    private Bitmap backdropBitmap(){
        if(wallpaperBitmap!=null)return wallpaperBitmap;
        if(themeMode!=LauncherPalette.KOSMOS)return null;
        if(spaceSky==null)try{
            android.util.DisplayMetrics m=getResources().getDisplayMetrics();
            spaceSky=SpaceBackdrop.create(Math.min(m.widthPixels,m.heightPixels),Math.max(m.widthPixels,m.heightPixels),m.density,LauncherPalette.get(LauncherPalette.KOSMOS).surface);
            spaceBlur=blurredCopy(spaceSky);
        }catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Space backdrop unavailable",e);}
        return spaceSky;
    }
    private int backdropDim(){return wallpaperBitmap!=null?wallpaperDim:0;}
    private java.io.File wallpaperFile(){return new java.io.File(getFilesDir(),"wallpaper.jpg");}
    /** The host paints behind the system bars too, so it must match the attached screen: sky or solid. */
    private void applyBackdrop(View attached){
        if(screenHost==null)return;
        boolean see=attached!=null&&attached.getBackground() instanceof ColorDrawable&&((ColorDrawable)attached.getBackground()).getAlpha()==0;
        Bitmap image=see?backdropBitmap():null;
        if(image!=null){
            if(backdrop==null||backdrop.bitmap()!=image)backdrop=new WallpaperDrawable(image,backdropDim());
            appliedZoom=parallaxZoom();backdrop.setZoom(appliedZoom);syncParallax();
            if(screenHost.getBackground()!=backdrop)screenHost.setBackground(backdrop);
        }else screenHost.setBackgroundColor(surface());
    }
    /** Transparent status and navigation bars; the host is padded so content and keyboard stay clear of them. */
    private void drawBehindSystemBars(){
        Window window=getWindow();window.setStatusBarColor(Color.TRANSPARENT);window.setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT>=29){window.setStatusBarContrastEnforced(false);window.setNavigationBarContrastEnforced(false);}
        if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);
        else window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        screenHost.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets in=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(in.left,in.top,in.right,in.bottom);
            }else v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        screenHost.requestApplyInsets();
    }
    /** Rebuilds only what shows the wallpaper, and never under a drag or a search being typed. */
    private void refreshWallpaperUi(){
        if(activeDockDrag!=null){mainHandler.postDelayed(this::refreshWallpaperUi,500);return;}
        applyBackdrop(root);
        boolean typing=drawer&&search!=null&&search.hasFocus();
        if(wallpaperInDrawer&&!typing)invalidateDrawer();else if(wallpaperInDrawer)drawerWallpaperStale=true;
        invalidateHome();
        if(settingsOpen){if(settingsPage==3||settingsPage==6)redisplaySettings();}
        else if(!drawer)showHomeContent();
        else if(wallpaperInDrawer&&!typing)showDrawerContent(false);
    }
    private boolean drawerWallpaperStale;
    private void loadWallpaperAsync(){
        final java.io.File file=wallpaperFile();if(!file.exists())return;
        loader.execute(()->{
            Bitmap loaded=null,soft=null;
            try{loaded=android.graphics.BitmapFactory.decodeFile(file.getPath());if(loaded!=null)soft=blurredCopy(loaded);}catch(RuntimeException|OutOfMemoryError e){android.util.Log.w("DotLauncher","Wallpaper unavailable",e);}
            final Bitmap result=loaded,blur=soft;
            runOnUiThread(()->{if(result==null||isFinishing()||isDestroyed()||startupFailed)return;wallpaperBitmap=result;wallpaperBlur=blur;refreshWallpaperUi();});
        });
    }
    private void pickWallpaper(){
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),REQ_WALLPAPER);}
        catch(RuntimeException e){toast("Pemilih gambar tidak tersedia.");}
    }
    private void removeWallpaper(){
        wallpaperFile().delete();wallpaperBitmap=null;wallpaperBlur=null;refreshWallpaperUi();toast("Wallpaper dihapus");
    }
    /** Reads the picked image off the main thread, crops it to the screen shape and keeps a private copy. */
    private void setWallpaper(Uri uri){
        final android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
        final int shortSide=Math.min(metrics.widthPixels,metrics.heightPixels),longSide=Math.max(metrics.widthPixels,metrics.heightPixels);
        toast("Memproses gambar…");
        documents.execute(()->{
            Bitmap result=null,soft=null;
            try{
                android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){android.graphics.BitmapFactory.decodeStream(in,null,bounds);}
                if(bounds.outWidth<=0||bounds.outHeight<=0)throw new java.io.IOException("Not an image");
                int degrees=0;
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                    int o=new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,android.media.ExifInterface.ORIENTATION_NORMAL);
                    degrees=o==android.media.ExifInterface.ORIENTATION_ROTATE_90?90:o==android.media.ExifInterface.ORIENTATION_ROTATE_180?180:o==android.media.ExifInterface.ORIENTATION_ROTATE_270?270:0;
                }catch(java.io.IOException|RuntimeException ignored){}
                boolean swapped=degrees==90||degrees==270;
                android.graphics.BitmapFactory.Options decode=new android.graphics.BitmapFactory.Options();
                decode.inSampleSize=WallpaperPolicy.sampleSize(swapped?bounds.outHeight:bounds.outWidth,swapped?bounds.outWidth:bounds.outHeight,shortSide,longSide);
                Bitmap source;try(java.io.InputStream in=getContentResolver().openInputStream(uri)){source=android.graphics.BitmapFactory.decodeStream(in,null,decode);}
                if(source==null)throw new java.io.IOException("Cannot decode");
                if(degrees!=0){android.graphics.Matrix turn=new android.graphics.Matrix();turn.postRotate(degrees);source=Bitmap.createBitmap(source,0,0,source.getWidth(),source.getHeight(),turn,true);}
                int[] crop=WallpaperPolicy.cropRect(source.getWidth(),source.getHeight(),shortSide,longSide);
                Bitmap cropped=Bitmap.createBitmap(source,crop[0],crop[1],crop[2],crop[3]);
                if(cropped.getWidth()>shortSide)cropped=Bitmap.createScaledBitmap(cropped,shortSide,longSide,true);
                java.io.File temp=new java.io.File(getFilesDir(),"wallpaper.tmp");
                boolean written;try(java.io.FileOutputStream out=new java.io.FileOutputStream(temp)){written=cropped.compress(Bitmap.CompressFormat.JPEG,90,out);}
                if(!written){temp.delete();throw new java.io.IOException("Cannot write image");}
                if(!temp.renameTo(wallpaperFile()))throw new java.io.IOException("Cannot save");
                result=cropped;soft=blurredCopy(cropped);
            }catch(Exception|OutOfMemoryError e){android.util.Log.w("DotLauncher","Wallpaper failed",e);}
            final Bitmap saved=result,blur=soft;
            runOnUiThread(()->{
                if(isDestroyed()){
                    // Rotated while processing: let the current screen pick up the new file.
                    MainActivity now=latest==null?null:latest.get();if(saved!=null&&now!=null&&now!=this&&!now.isDestroyed()&&!now.startupFailed)now.loadWallpaperAsync();return;
                }
                if(isFinishing()||startupFailed)return;
                if(saved==null){toast("Gambar tidak bisa dipakai. Coba gambar lain.");return;}
                wallpaperBitmap=saved;wallpaperBlur=blur;refreshWallpaperUi();toast("Wallpaper dipasang");
            });
        });
    }
    private SeekBar slider(String description,int max,int value,java.util.function.IntConsumer onMove,java.util.function.IntConsumer onDone){
        SeekBar bar=new SeekBar(this);bar.setMax(max);bar.setProgress(value);bar.setContentDescription(description);bar.setMinimumHeight(dp(48));
        bar.setProgressTintList(ColorStateList.valueOf(accent()));bar.setThumbTintList(ColorStateList.valueOf(accent()));bar.setProgressBackgroundTintList(ColorStateList.valueOf(palette().stroke));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            boolean tracking;
            @Override public void onProgressChanged(SeekBar b,int progress,boolean fromUser){onMove.accept(progress);if(fromUser&&!tracking)onDone.accept(progress);}
            @Override public void onStartTrackingTouch(SeekBar b){tracking=true;}
            @Override public void onStopTrackingTouch(SeekBar b){tracking=false;onDone.accept(b.getProgress());}
        });
        return bar;
    }
    /** Small blurred copy used behind glass panels. Built once per wallpaper on the loader thread. */
    private static Bitmap blurredCopy(Bitmap source){
        int w=Math.max(1,source.getWidth()/8),h=Math.max(1,source.getHeight()/8);
        Bitmap small=Bitmap.createScaledBitmap(source,w,h,true);int[] pixels=new int[w*h];small.getPixels(pixels,0,w,0,0,w,h);
        BoxBlur.blur(pixels,w,h,3);return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
    }
    private Bitmap wallpaperBlur;
    private boolean dockGlass,clockGlass;private int dockTransparency;
    private void chooseIconPack(){
        LinkedHashMap<String,String> installed=IconPack.installed(getPackageManager());
        ArrayList<String> keys=new ArrayList<>(installed.keySet());
        String[] names=new String[keys.size()+1];names[0]="Ikon bawaan aplikasi";for(int i=0;i<keys.size();i++)names[i+1]=installed.get(keys.get(i));
        IconPack active=iconPack;int selected=active==null?0:keys.indexOf(active.pkg)+1;
        AlertDialog.Builder builder=dialog().setTitle("Icon pack").setSingleChoiceItems(names,selected,(d,which)->{
            String pkg=which==0?"":keys.get(which-1);prefs.edit().putString("icon_pack",pkg).apply();
            iconPack=pkg.isEmpty()?null:new IconPack(this,pkg);
            iconGeneration++;invalidatePackageIcons(null);invalidateBoth();d.dismiss();redisplaySettings();
        }).setNegativeButton("Batal",null);
        if(keys.isEmpty())toast("Belum ada icon pack terpasang. Pasang icon pack format Nova/ADW.");
        builder.show();
    }
    private boolean smoothMotion=true;
    private final Runnable relaxRefreshRate=()->applyRefreshRate(0);
    /** Highest refresh rate of the display, or 0 when the request should not be made. */
    private float smoothRate(){
        if(!smoothMotion||!motionEnabled())return 0;
        float best=0;for(Display.Mode mode:getWindowManager().getDefaultDisplay().getSupportedModes())best=Math.max(best,mode.getRefreshRate());
        return best>61?best:0;
    }
    private void applyRefreshRate(float rate){
        WindowManager.LayoutParams attrs=getWindow().getAttributes();
        if(attrs.preferredRefreshRate!=rate){attrs.preferredRefreshRate=rate;getWindow().setAttributes(attrs);}
    }
    /** Builds the drawer while the main thread is idle so the first swipe does not pay for it. */
    private void prebuildDrawer(){
        Looper.myQueue().addIdleHandler(()->{
            if(!visible||startupFailed||isDestroyed()||drawer||settingsOpen||drawerRoot!=null||root==null||!appsLoaded||gestureCandidate||activeDockDrag!=null)return false;
            LinearLayout homeView=root,homeLayer=screen;
            prebuilding=true;
            try{showDrawerContent(false);}
            catch(RuntimeException ex){android.util.Log.w("DotLauncher","Drawer prebuild failed",ex);invalidateDrawer();}
            finally{prebuilding=false;drawer=false;root=homeView;screen=homeLayer;}
            return false;
        });
    }
    private boolean prebuilding;
    private void startIdleTest(){
        if(idleStart>=0||metricListener!=null){toast("Pengukuran sedang berjalan");return;}
        showHome();idleCpu=android.os.Process.getElapsedCpuTime();idleStart=SystemClock.elapsedRealtime();
        idleScans=appScans;idleDecodes=iconDecodes.get();
        toast("Diam di Home selama 60 detik. Sentuhan atau keluar Home membatalkan.");
        mainHandler.postDelayed(idleEnd,60000);
    }
    private void stopIdleTest(boolean notify){
        if(idleStart<0)return;
        idleStart=-1;mainHandler.removeCallbacks(idleEnd);
        if(notify)toast("Uji idle dibatalkan");
    }
    private void finishIdleTest(){
        if(idleStart<0||!visible||drawer||settingsOpen){stopIdleTest(false);return;}
        long wall=SystemClock.elapsedRealtime()-idleStart,cpu=Math.max(0,android.os.Process.getElapsedCpuTime()-idleCpu);
        String report=String.format(Locale.US,"Durasi: %.1f detik%nCPU proses Dot: %d ms (%.2f%% satu core rata-rata)%nScan aplikasi: %d%nDecode ikon: %d%nMode: %s%nIni aktivitas CPU, bukan pengukuran energi atau baterai. Layar dan proses aplikasi lain tidak dihitung.",wall/1000.0,cpu,BatteryPolicy.cpuPercent(cpu,wall),appScans-idleScans,iconDecodes.get()-idleDecodes,extraSaver||systemSaver?"Hemat":"Normal");
        stopIdleTest(false);prefs.edit().putString("idle_report",report).apply();toast("Uji idle selesai. Buka Hasil uji idle.");
    }
    private void showIdleReport(){
        String report=prefs.getString("idle_report","Belum ada hasil. Jalankan uji idle 60 detik.");
        dialog().setTitle("Uji idle Dot").setMessage(report).setPositiveButton("Salin",(d,w)->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot idle",report));toast("Hasil disalin");}).setNegativeButton("Tutup",null).show();
    }
    private int measuredHomeBuilds,measuredDrawerBuilds,measuredScans,measuredMotion,measuredSettles,measuredOpens,measuredCloses,measuredTabs;private long measuredHits,measuredMisses,measuredCancelled,measuredRetained;
    private void startFrameCapture(){
        if(metricListener!=null||idleStart>=0){toast("Pengukuran sedang berjalan");return;}
        try{
            captureStats=new FrameStats();
            measuredHomeBuilds=homeBuilds;measuredDrawerBuilds=drawerBuilds;measuredScans=appScans;measuredHits=iconHits;measuredMisses=iconMisses;measuredCancelled=iconCancelled;measuredRetained=iconRetained;measuredMotion=motionTransitions;measuredSettles=motionSettles;measuredOpens=gestureOpens;measuredCloses=gestureCloses;measuredTabs=tabSwipes;
            metricThread=new HandlerThread("Dot-frame-metrics",android.os.Process.THREAD_PRIORITY_BACKGROUND);metricThread.start();
            final FrameStats current=captureStats;
            final long endAt=SystemClock.elapsedRealtime()+20000;
            metricListener=(window,metrics,dropped)->{
                if(SystemClock.elapsedRealtime()>endAt)return;
                long deadline=Build.VERSION.SDK_INT>=31?metrics.getMetric(FrameMetrics.DEADLINE):-1;
                long gpu=Build.VERSION.SDK_INT>=31?metrics.getMetric(FrameMetrics.GPU_DURATION):-1;
                current.addDetailed(metrics.getMetric(FrameMetrics.TOTAL_DURATION),dropped,deadline,metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME)==1,
                        metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION),metrics.getMetric(FrameMetrics.DRAW_DURATION),gpu);
            };
            getWindow().addOnFrameMetricsAvailableListener(metricListener,new Handler(metricThread.getLooper()));
            showHome();toast("Ukur 20 detik: pindah Home/Drawer dan scroll.");
            mainHandler.postDelayed(captureEnd,20000);
        }catch(RuntimeException ex){stopFrameCapture(false);toast("Pengukuran frame tidak tersedia di perangkat.");}
    }
    private final Runnable captureEnd=()->stopFrameCapture(true);
    private void stopFrameCapture(boolean save){
        mainHandler.removeCallbacks(captureEnd);
        if(metricListener!=null){try{getWindow().removeOnFrameMetricsAvailableListener(metricListener);}catch(RuntimeException ignored){}metricListener=null;}
        if(metricThread!=null){metricThread.quitSafely();metricThread=null;}
        if(save&&captureStats!=null){
            String report=String.format(Locale.US,"%s%nHome dibangun: %d%nDrawer dibangun: %d%nScan aplikasi: %d%nCache hit: %d · miss: %d · dibatalkan: %d%nIkon tetap dipakai: %d%nCache: %.1f MiB / %d MiB%nAplikasi terdeteksi: %d%nScan terakhir: %d ms%nMemory trim: %d%nTransisi: %d · settle: %d%nSwipe buka: %d · tutup: %d%nSwipe tab: %d%nHanya frame milik jendela Dot; bukan FPS sistem atau aplikasi lain.",captureStats.summary(),homeBuilds-measuredHomeBuilds,drawerBuilds-measuredDrawerBuilds,appScans-measuredScans,iconHits-measuredHits,iconMisses-measuredMisses,iconCancelled-measuredCancelled,iconRetained-measuredRetained,iconCache.size()/(double)MIB,cacheLimit/MIB,apps.size(),lastScanMillis,memoryTrims,motionTransitions-measuredMotion,motionSettles-measuredSettles,gestureOpens-measuredOpens,gestureCloses-measuredCloses,tabSwipes-measuredTabs);
            prefs.edit().putString("frame_report",report).apply();toast("Pengukuran selesai. Buka Hasil pengukuran.");
        }
        captureStats=null;
    }
    private void showPerformanceReport(){
        String report=prefs.getString("frame_report","Belum ada hasil. Jalankan ukur kelancaran 20 detik, kemudian scroll dan pindah layar.");
        dialog().setTitle("Performance report").setMessage(report).setPositiveButton("Salin",(d,w)->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot performance",report));toast("Hasil disalin");}).setNegativeButton("Tutup",null).show();
    }
    private boolean eligibleGesture(MotionEvent e){
        if(startupFailed||settingsOpen||!visible||screen==null)return false;
        if(drawer){
            // Header always accepts a downward swipe. Grid accepts it only at rest at its top;
            // preserve native fling and scrolling.
            if(grid==null||drawerPage==null||!drawerPage.isAttachedToWindow())return false;
            drawerPage.getLocationOnScreen(touchLocation);
            if(e.getRawY()<touchLocation[1])return true;
            return !drawerScrolling&&!grid.canScrollVertically(-1)
                    &&e.getRawY()<touchLocation[1]+drawerPage.getHeight()
                    &&e.getRawX()<touchLocation[0]+drawerPage.getWidth()-dp(5);
        }
        if(!DrawerAccess.swipe(drawerAccess))return false;
        if(homeScroll!=null&&(homeScroll.canScrollVertically(1)||homeScroll.canScrollVertically(-1)||widgetId>=0)){
            homeScroll.getLocationOnScreen(touchLocation);
            if(e.getRawY()>=touchLocation[1]&&e.getRawY()<touchLocation[1]+homeScroll.getHeight())return false;
        }
        return true;
    }
    private boolean eligibleTabGesture(MotionEvent e){
        if(startupFailed||settingsOpen||!visible||!drawer||DrawerTabs.visible(drawerTabMask).length<=1||drawerPage==null||!drawerPage.isAttachedToWindow())return false;
        drawerPage.getLocationOnScreen(touchLocation);
        // Header + grid only; never take over the search field or the passive rail.
        return e.getRawY()<touchLocation[1] || (e.getRawY()<touchLocation[1]+drawerPage.getHeight()
                &&e.getRawX()<touchLocation[0]+drawerPage.getWidth()-dp(5));
    }
    private void resetGesture(){
        gestureCandidate=false;gestureDragging=false;consumeGesture=false;verticalCandidate=false;tabCandidate=false;tabDragging=false;
        if(gestureVelocity!=null){gestureVelocity.recycle();gestureVelocity=null;}
    }
    private void cancelChildTouch(MotionEvent e){
        MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(cancel);cancel.recycle();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        final int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){mainHandler.removeCallbacks(relaxRefreshRate);float rate=smoothRate();if(rate>0)applyRefreshRate(rate);}
        else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){mainHandler.removeCallbacks(relaxRefreshRate);mainHandler.postDelayed(relaxRefreshRate,1500);}
        if(action==MotionEvent.ACTION_DOWN){
            stopIdleTest(true);
            if(activeDockDrag!=null){highlightDock(-1);activeDockDrag=null;}
            clearHeld();drawerTouchDown=drawer&&!settingsOpen&&grid!=null;int dockAt=dockSlotAtRaw(e.getRawX(),e.getRawY());homeDockTouchDown=dockAt>=0;
            dockSwipeTarget=null;if(homeDockTouchDown&&dockSecondary){String target=dockSwipeActions.get(homeDock.get(dockAt));if(target!=null&&!hidden.contains(target))dockSwipeTarget=find(target);}
            resetGesture();resetMotion(screen);resetMotion(drawerPage);
            gestureDirection=drawer?1:-1;
            verticalCandidate=eligibleGesture(e)||dockSwipeTarget!=null;tabCandidate=eligibleTabGesture(e);gestureCandidate=verticalCandidate||tabCandidate;
            downX=e.getX();downY=e.getY();downTime=e.getEventTime();
            if(gestureCandidate){gestureVelocity=VelocityTracker.obtain();gestureVelocity.addMovement(e);}
            return super.dispatchTouchEvent(e);
        }
        if(activeDockDrag!=null)return true;
        if((heldDrawerApp!=null||heldDockEntry!=null)&&action==MotionEvent.ACTION_MOVE){
            float dx=e.getX()-downX,dy=e.getY()-downY,slop=dp(14);
            if(!dragAttempted&&dx*dx+dy*dy>slop*slop&&startDockDrag())return true;
            return super.dispatchTouchEvent(e);
        }
        if((heldDrawerApp!=null||heldDockEntry!=null)&&action==MotionEvent.ACTION_UP){
            App app=heldDrawerApp;String entry=heldDockEntry;clearHeld();resetGesture();cancelChildTouch(e);
            if(!settingsOpen){if(entry!=null&&homeDock.folder(entry)!=null)folderMenu(homeDock.folder(entry));else if(app!=null&&find(app.key())!=null)appMenu(app);}return true;
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN){
            clearHeld();boolean swallowed=gestureDragging||consumeGesture;
            if(gestureDragging){if(tabDragging)settleTab();else settleMotion();}
            resetGesture();consumeGesture=swallowed;
            return swallowed||super.dispatchTouchEvent(e);
        }
        if(consumeGesture){
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){clearHeld();resetGesture();}
            return true;
        }
        if(action==MotionEvent.ACTION_CANCEL){
            clearHeld();boolean swallowed=gestureDragging;if(swallowed){if(tabDragging)settleTab();else settleMotion();}
            resetGesture();return swallowed||super.dispatchTouchEvent(e);
        }
        if(gestureCandidate&&(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)){
            if(gestureVelocity!=null)gestureVelocity.addMovement(e);
            float density=getResources().getDisplayMetrics().density;
            float dx=(e.getX()-downX)/density,dy=(e.getY()-downY)/density;
            float slop=Math.max(10f,ViewConfiguration.get(this).getScaledTouchSlop()/density);
            if(!gestureDragging){
                if(e.getEventTime()-downTime>ViewConfiguration.getLongPressTimeout()){
                    resetGesture();return super.dispatchTouchEvent(e);
                }
                if(tabCandidate&&MotionPolicy.vertical(dy,Math.abs(dx),1,slop)){
                    tabDragging=true;tabDirection=dx<0?-1:1;gestureDragging=true;cancelChildTouch(e);
                }else if(verticalCandidate&&MotionPolicy.vertical(dx,dy,gestureDirection,slop)){
                    gestureDragging=true;cancelChildTouch(e);
                }else if((Math.abs(dy)>slop&&Math.abs(dy)>=Math.abs(dx))
                        ||(!tabCandidate&&MotionPolicy.reject(dx,dy,gestureDirection,slop))){
                    // Lock to native vertical scrolling when the gesture is not a valid screen swipe.
                    resetGesture();return super.dispatchTouchEvent(e);
                }
            }
            if(gestureDragging){
                if(action==MotionEvent.ACTION_MOVE){
                    if(motionEnabled()){
                        if(tabDragging&&drawerPage!=null){
                            float offset=MotionPolicy.dragOffset(dx,tabDirection)*density;
                            if(DrawerTabs.next(drawerFilter,tabDirection,drawerTabMask)==drawerFilter)offset*=.45f;
                            drawerPage.setTranslationX(offset);
                        }else if(screen!=null){screen.setTranslationY(MotionPolicy.dragOffset(dy,gestureDirection)*density);syncParallax();}
                    }
                }else{
                    float speed=0;
                    if(gestureVelocity!=null){gestureVelocity.computeCurrentVelocity(1000);speed=(tabDragging?gestureVelocity.getXVelocity():gestureVelocity.getYVelocity())/density;}
                    boolean tab=tabDragging;int direction=tab?tabDirection:gestureDirection;
                    boolean commit=tab?MotionPolicy.commit(dy,dx,direction,speed):MotionPolicy.commit(dx,dy,direction,speed);
                    clearHeld();resetGesture();
                    if(tab){if(commit)swipeTab(direction);else settleTab();}
                    else if(commit){
                        if(direction<0){if(dockSwipeTarget!=null){App target=dockSwipeTarget;dockSwipeTarget=null;resetMotion(screen);launch(target);}else{gestureOpens++;releaseSpeed=speed;showDrawer(false);releaseSpeed=0;}}
                        else{gestureCloses++;releaseSpeed=speed;showHome();releaseSpeed=0;}
                    }else settleMotion();
                }
                return true;
            }
        }
        if(action==MotionEvent.ACTION_UP){clearHeld();resetGesture();}
        return super.dispatchTouchEvent(e);
    }
}
