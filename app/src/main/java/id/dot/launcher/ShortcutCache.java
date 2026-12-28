package id.dot.launcher;

import android.content.ComponentName;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import android.os.UserManager;
import android.widget.ImageView;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.RejectedExecutionException;

/**
 * App shortcuts for the Drawer's search: every profile's enabled dynamic and manifest shortcuts, read on the loader
 * thread while Dot is the default launcher, each with its SearchIndex, and their icons in a small cache of their own.
 * The Drawer showing loads them the first time and after a change. A change (onShortcutsChanged, a package change)
 * reloads them CHANGE_DELAY_MS later while Dot is visible, like an app scan, else when the Drawer shows next. Typing only
 * matches what is loaded.
 */
final class ShortcutCache extends Ui {
    ShortcutCache(MainActivity activity){super(activity);}

    /** A shortcut with what starting it and drawing its icon need. */
    static final class Entry extends SearchResults.Shortcut {
        final String pkg,id;
        /** The key its launcher activity has as an App; empty when the shortcut names none. */
        final String activityKey;
        /** Its icon's key in the cache: a shortcut that changes gets a new one. */
        final String iconKey;
        final UserHandle user;
        /** In the current profile; an additional profile's icon gets the system badge. */
        final boolean primary;
        final ShortcutInfo info;
        Entry(ShortcutInfo info,UserHandle user,long serial,boolean primary,int order){
            super(serial+"/"+info.getPackage()+"/"+info.getId(),label(info),text(info.getLongLabel()),info.getRank(),order);
            this.info=info;this.user=user;this.primary=primary;pkg=info.getPackage();id=info.getId();
            ComponentName owner=info.getActivity();
            activityKey=owner==null?"":ProfileKey.key(owner.flattenToString(),primary,serial);
            iconKey=key+"@"+info.getLastChangedTimestamp();
        }
        private static String text(CharSequence s){return s==null?null:s.toString().trim();}
        /** The short label, else the long one, else the id. */
        private static String label(ShortcutInfo info){
            String s=text(info.getShortLabel());if(s!=null&&!s.isEmpty())return s;
            s=text(info.getLongLabel());return s!=null&&!s.isEmpty()?s:info.getId();
        }
    }

    /** A row's icon, in dp. */
    static final int ICON_DP=32;
    /** Bytes of shortcut icons kept: about forty at 32 dp on the F7. */
    private static final int ICON_BYTES=2*MainActivity.MIB;
    /** How long a change waits for more changes before the reload, as package changes wait before an app scan. */
    private static final long CHANGE_DELAY_MS=350;

    private List<Entry> entries=Collections.emptyList();
    /** loaded: entries came from a load as the default launcher; dirty: a change came after the last load started. */
    private boolean loaded,dirty,loading;
    /** Counts loads and releases; a load's result applies only while it is the latest. */
    private int generation;
    /** The entries and the app scan (MainActivity.lastAppScan) appKey was last bound to. */
    private List<Entry> boundEntries;private long boundScan=-1;
    private final Runnable reload=()->{if(activity.visible&&!activity.isDestroyed()&&!activity.startupFailed)load();};
    private final android.util.LruCache<String,Bitmap> icons=new android.util.LruCache<String,Bitmap>(ICON_BYTES){
        @Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}
    };
    /** The view each icon goes to, the latest one bound to it; the icons being drawn; the shortcuts without an icon. */
    private final HashMap<String,WeakReference<ImageView>> waiting=new HashMap<>();
    private final HashSet<String> drawing=new HashSet<>(),noIcon=new HashSet<>();

    /** The Drawer shows (not a prebuild): the first time and after a change the shortcuts load, as the default launcher only. */
    void drawerShown(){
        if(!activity.isDefault()){if(loaded||loading||!entries.isEmpty())release();return;}
        if(!loading&&(!loaded||dirty))load();
    }
    /** Shortcuts or packages changed: a reload CHANGE_DELAY_MS later while Dot is visible, else at the next Drawer. */
    void changed(){
        dirty=true;activity.mainHandler.removeCallbacks(reload);
        if(activity.visible&&loaded)activity.mainHandler.postDelayed(reload,CHANGE_DELAY_MS);
    }
    /** The shortcuts to match, each bound to its app in the current catalog; none unless Dot is the default launcher. */
    List<Entry> entries(){
        if(!loaded||!activity.isDefault())return Collections.emptyList();
        if(boundEntries!=entries||boundScan!=activity.lastAppScan)bind();
        return entries;
    }
    /** Each shortcut's app: its own launcher activity, else the first app of its package in its profile, else none. */
    private void bind(){
        boundEntries=entries;boundScan=activity.lastAppScan;
        HashMap<String,App> byPackage=null;
        for(Entry e:entries){
            App app=e.activityKey.isEmpty()?null:activity.find(e.activityKey);
            if(app==null){
                if(byPackage==null){
                    byPackage=new HashMap<>();
                    for(App a:activity.apps){String k=a.component.getPackageName()+"|"+a.user;if(!byPackage.containsKey(k))byPackage.put(k,a);}
                }
                app=byPackage.get(e.pkg+"|"+e.user);
            }
            e.appKey=app==null?"":app.key();
        }
    }
    private void load(){
        activity.mainHandler.removeCallbacks(reload);
        if(loading){dirty=true;return;}
        final LauncherApps service=activity.launcherApps();final UserManager users=activity.getSystemService(UserManager.class);
        if(service==null||users==null)return;
        final int gen=++generation,epoch=activity.workEpoch;final String self=activity.getPackageName();
        loading=true;dirty=false;
        try{activity.loader.execute(()->{
            ArrayList<Entry> list=new ArrayList<>();boolean allowed=false,cancelled=false;
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                if(!BatteryPolicy.activeEpoch(activity.visible,activity.workEpoch,epoch))throw new CancellationException();
                allowed=service.hasShortcutHostPermission();
                if(allowed)read(service,users,self,list);
            }catch(CancellationException stop){cancelled=true;}
            catch(RuntimeException e){android.util.Log.w("DotLauncher","Shortcuts unavailable",e);allowed=false;}
            final boolean ok=allowed,stopped=cancelled;
            activity.runOnUiThread(()->loaded(gen,ok,stopped,list));
        });}catch(RejectedExecutionException closed){loading=false;dirty=true;}
    }
    /** Every profile's enabled dynamic and manifest shortcuts, Dot's own left out, in the order Android lists them. */
    private static void read(LauncherApps service,UserManager users,String self,List<Entry> out){
        List<UserHandle> profiles=service.getProfiles();if(profiles==null)return;
        UserHandle me=android.os.Process.myUserHandle();
        for(UserHandle user:profiles){
            if(user==null)continue;
            try{
                long serial=users.getSerialNumberForUser(user);if(serial<0)continue;
                LauncherApps.ShortcutQuery query=new LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
                List<ShortcutInfo> found=service.getShortcuts(query,user);if(found==null)continue;
                boolean primary=user.equals(me);
                for(ShortcutInfo info:found)if(info!=null&&info.isEnabled()&&!self.equals(info.getPackage()))out.add(new Entry(info,user,serial,primary,out.size()));
            }catch(RuntimeException unavailable){
                // A locked or paused profile, or one Android does not let Dot read: the others still load.
            }
        }
    }
    private void loaded(int gen,boolean ok,boolean cancelled,List<Entry> list){
        if(activity.isDestroyed()||activity.startupFailed||gen!=generation)return;
        loading=false;
        if(cancelled)dirty=true;
        else{entries=ok?Collections.unmodifiableList(list):Collections.<Entry>emptyList();loaded=ok;boundEntries=null;}
        if(dirty&&loaded&&activity.visible){activity.mainHandler.removeCallbacks(reload);activity.mainHandler.postDelayed(reload,CHANGE_DELAY_MS);}
        activity.drawerSearch.shortcutsChanged();
    }

    /** Shows e's icon in view: from the cache, else a placeholder until the icon threads have drawn it (while Dot is visible). */
    void bindIcon(ImageView view,Entry e){
        final String key=e.iconKey;view.setTag(key);
        if(noIcon.contains(key)){glyph(view);return;}
        view.setImageTintList(null);
        Bitmap hit=icons.get(key);
        if(hit!=null){view.setImageBitmap(hit);return;}
        view.setImageDrawable(rounded(panel(),R_SM));
        waiting.put(key,new WeakReference<>(view));
        if(drawing.contains(key)||!activity.visible)return;
        final LauncherApps service=activity.launcherApps();if(service==null)return;
        final int size=dp(ICON_DP),density=activity.getResources().getDisplayMetrics().densityDpi,epoch=activity.workEpoch;
        drawing.add(key);
        try{activity.iconLoader.execute(()->{
            Bitmap bitmap=null;boolean drawn=BatteryPolicy.activeEpoch(activity.visible,activity.workEpoch,epoch);
            if(drawn)try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                Drawable d=e.primary?service.getShortcutIconDrawable(e.info,density):service.getShortcutBadgedIconDrawable(e.info,density);
                if(d!=null)bitmap=draw(d,size);
            }catch(RuntimeException unavailable){bitmap=null;}
            final Bitmap result=bitmap;final boolean done=drawn;
            activity.runOnUiThread(()->iconDone(key,result,done));
        });}catch(RejectedExecutionException full){drawing.remove(key);}
    }
    private static Bitmap draw(Drawable d,int size){
        Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
        int w=Math.max(1,d.getIntrinsicWidth()),h=Math.max(1,d.getIntrinsicHeight());float scale=Math.min((float)size/w,(float)size/h);
        int dw=Math.round(w*scale),dh=Math.round(h*scale);d.setBounds((size-dw)/2,(size-dh)/2,(size+dw)/2,(size+dh)/2);d.draw(canvas);
        return bitmap;
    }
    /** drawn false: skipped because Dot went away; the view keeps its placeholder and the next binding asks again. */
    private void iconDone(String key,Bitmap bitmap,boolean drawn){
        drawing.remove(key);
        if(activity.isDestroyed()||!drawn)return;
        if(bitmap!=null)icons.put(key,bitmap);else noIcon.add(key);
        WeakReference<ImageView> ref=waiting.remove(key);ImageView view=ref==null?null:ref.get();
        if(view==null||!key.equals(view.getTag()))return;
        if(bitmap!=null)view.setImageBitmap(bitmap);else glyph(view);
    }
    /** A shortcut without an icon shows the bolt the app sheet uses for shortcuts. */
    private void glyph(ImageView view){view.setImageResource(R.drawable.ic_bolt);view.setImageTintList(ColorStateList.valueOf(secondary()));}

    /** Memory pressure: the icons shrink as the app icon cache does (BatteryPolicy.cacheTarget). */
    void trim(int level){int target=BatteryPolicy.cacheTarget(level,ICON_BYTES);if(target<ICON_BYTES)icons.trimToSize(target);}
    /** Drops the shortcuts and their icons: Dot is not the default launcher now, or the activity ends. */
    void release(){
        generation++;loading=false;loaded=false;dirty=false;entries=Collections.emptyList();boundEntries=null;
        activity.mainHandler.removeCallbacks(reload);icons.evictAll();waiting.clear();drawing.clear();noIcon.clear();
    }
}
