package id.dot.launcher;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.UserHandle;
import android.os.UserManager;
import android.widget.ImageView;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.RejectedExecutionException;

/**
 * App shortcuts for the Drawer's search: every profile's enabled dynamic and manifest shortcuts, read on the loader
 * thread while Dot is the default launcher, each with its SearchIndex, and their icons in a small cache of their own.
 * They load when the Drawer's search becomes active (DrawerSearch.searching) the first time, after a change and when the
 * last set is stale. A change (onShortcutsChanged, a package change, a profile locked or unlocked) reloads them
 * CHANGE_DELAY_MS later while the search is active, else it only marks them for the next search; Home and an idle Drawer
 * never load them. Typing only matches what is loaded.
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
            super(key(serial,info.getPackage(),info.getId()),label(info),text(info.getLongLabel()),info.getRank(),order);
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
    /** A shortcut's key, unique across profiles: user serial, package and shortcut id. */
    static String key(long serial,String pkg,String id){return serial+"/"+pkg+"/"+id;}

    /** A row's icon, in dp. */
    static final int ICON_DP=32;
    /** Bytes of shortcut icons kept: about forty at 32 dp on the F7. */
    private static final int ICON_BYTES=2*MainActivity.MIB;
    /** How long a change waits for more changes before the reload, as package changes wait before an app scan. */
    private static final long CHANGE_DELAY_MS=350;
    /** How long a draw the full icon threads refused waits before it is asked again, as app icons wait. */
    private static final long ICON_RETRY_MS=180;

    private List<Entry> entries=Collections.emptyList();
    /**
     * loaded: entries came from a load as the default launcher; dirty: a change came after the last load started;
     * stale: the current profile could not be read, or Dot's home role changed, so the next search loads again.
     */
    private boolean loaded,dirty,loading,stale;
    /** isDefault() at the last resume; null before the first. */
    private Boolean role;
    /** Counts loads and releases; a load's result applies only while it is the latest. */
    private int generation;
    /** The entries and the app scan (MainActivity.lastAppScan) appKey was last bound to. */
    private List<Entry> boundEntries;private long boundScan=-1;
    private final Runnable reload=()->{if(searching())load();};
    private final Runnable retryIcons=this::resumeIcons;
    private final android.util.LruCache<String,Bitmap> icons=new android.util.LruCache<String,Bitmap>(ICON_BYTES){
        @Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}
    };
    /** A view that waits for an icon (the latest bound to it) and the shortcut it shows. */
    private static final class Pending {
        final WeakReference<ImageView> view;final Entry entry;
        Pending(ImageView view,Entry entry){this.view=new WeakReference<>(view);this.entry=entry;}
    }
    /**
     * The views waiting for their icon, until it shows: a placeholder bound while Dot was paused, a draw skipped because
     * Dot paused or refused by the full icon threads, or a draw that failed, which the next load tries again.
     */
    private final HashMap<String,Pending> waiting=new HashMap<>();
    /** The icons being drawn; the shortcuts that have no icon; those whose draw failed, until the next load. */
    private final HashSet<String> drawing=new HashSet<>(),noIcon=new HashSet<>(),failed=new HashSet<>();
    /** A profile locked, unlocked, paused or resumed: its shortcuts appear, go or cannot start, so the set is stale. */
    private final BroadcastReceiver profiles=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){if(!activity.isDestroyed()&&!activity.startupFailed)changed();}
    };
    private boolean listening;

    /**
     * The Drawer's search became active: the shortcuts load the first time, after a change and when stale, as the
     * default launcher only. With both search bars off nothing ever loads.
     */
    void activate(){
        if(!activity.homeSearchEnabled&&!activity.drawerSearchEnabled)return;
        if(!activity.isDefault()){if(loaded||loading||!entries.isEmpty())release();return;}
        if(!loading&&(!loaded||dirty||stale))load();
    }
    /** Shortcuts, packages or profiles changed: a reload CHANGE_DELAY_MS later while the search is active, else at the next. */
    void changed(){
        dirty=true;activity.mainHandler.removeCallbacks(reload);
        if(searching())activity.mainHandler.postDelayed(reload,CHANGE_DELAY_MS);
    }
    /**
     * onResume, with isDefault(): Android sends shortcut changes to the default launcher only, so after the role went and
     * came back the set may be old; losing the role drops it.
     */
    void roleChecked(boolean isDefault){
        Boolean before=role;role=isDefault;
        if(before==null||before==isDefault)return;
        if(isDefault)stale=true;else release();
    }
    private boolean searching(){return !activity.isDestroyed()&&!activity.startupFailed&&activity.drawerSearch.searching();}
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
        if(!activity.homeSearchEnabled&&!activity.drawerSearchEnabled)return;
        final LauncherApps service=activity.launcherApps();final UserManager users=activity.getSystemService(UserManager.class);
        if(service==null||users==null)return;
        listen();
        final int gen=++generation,epoch=activity.workEpoch;final String self=activity.getPackageName();
        loading=true;dirty=false;stale=false;
        try{activity.loader.execute(()->{
            ArrayList<Entry> list=new ArrayList<>();boolean allowed=false,cancelled=false,complete=true;
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                if(!BatteryPolicy.activeEpoch(activity.visible,activity.workEpoch,epoch))throw new CancellationException();
                allowed=service.hasShortcutHostPermission();
                if(allowed)complete=read(service,users,self,list);
            }catch(CancellationException stop){cancelled=true;}
            catch(RuntimeException e){android.util.Log.w("DotLauncher","Shortcuts unavailable",e);allowed=false;}
            final boolean ok=allowed,stopped=cancelled,whole=complete;
            activity.runOnUiThread(()->loaded(gen,ok,stopped,whole,list));
        });}catch(RejectedExecutionException closed){loading=false;dirty=true;}
    }
    /**
     * Every profile's enabled dynamic and manifest shortcuts, Dot's own left out, in the order Android lists them. False
     * when the current profile's could not be read: the set is partial.
     */
    private static boolean read(LauncherApps service,UserManager users,String self,List<Entry> out){
        List<UserHandle> profiles=service.getProfiles();if(profiles==null)return false;
        UserHandle me=android.os.Process.myUserHandle();boolean complete=true;
        for(UserHandle user:profiles){
            if(user==null)continue;
            boolean primary=user.equals(me);
            try{
                long serial=users.getSerialNumberForUser(user);if(serial<0)continue;
                LauncherApps.ShortcutQuery query=new LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
                List<ShortcutInfo> found=service.getShortcuts(query,user);if(found==null)continue;
                for(ShortcutInfo info:found)if(info!=null&&info.isEnabled()&&!self.equals(info.getPackage()))out.add(new Entry(info,user,serial,primary,out.size()));
            }catch(RuntimeException unavailable){
                // A locked or paused profile, or one Android does not let Dot read: the others still load. The receiver
                // reports a profile coming back; the current profile failing marks the set for the next search.
                if(primary)complete=false;
            }
        }
        return complete;
    }
    private void loaded(int gen,boolean ok,boolean cancelled,boolean complete,List<Entry> list){
        if(activity.isDestroyed()||activity.startupFailed||gen!=generation)return;
        loading=false;
        if(cancelled)dirty=true;
        else{
            entries=ok?Collections.unmodifiableList(list):Collections.<Entry>emptyList();loaded=ok;boundEntries=null;
            // Tried again at the next search, not now: a profile that keeps failing must not reload in a loop.
            if(ok&&!complete)stale=true;
            // A new load draws again the icons whose draw failed.
            if(ok)failed.clear();
        }
        if(dirty&&loaded&&searching()){activity.mainHandler.removeCallbacks(reload);activity.mainHandler.postDelayed(reload,CHANGE_DELAY_MS);}
        activity.drawerSearch.shortcutsChanged();
        if(ok&&!cancelled)resumeIcons();
    }
    /** Listens for profiles being locked or unlocked while shortcuts are loaded; the profile broadcasts come from the system. */
    private void listen(){
        if(listening)return;
        IntentFilter filter=new IntentFilter();
        filter.addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE);filter.addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE);filter.addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED);
        if(Build.VERSION.SDK_INT>=31){filter.addAction(Intent.ACTION_PROFILE_ACCESSIBLE);filter.addAction(Intent.ACTION_PROFILE_INACCESSIBLE);}
        if(Build.VERSION.SDK_INT>=35){filter.addAction(Intent.ACTION_PROFILE_AVAILABLE);filter.addAction(Intent.ACTION_PROFILE_UNAVAILABLE);}
        try{
            if(Build.VERSION.SDK_INT>=33)activity.registerReceiver(profiles,filter,Context.RECEIVER_NOT_EXPORTED);
            else activity.registerReceiver(profiles,filter);
            listening=true;
        }catch(RuntimeException e){android.util.Log.w("DotLauncher","Profile changes unavailable",e);}
    }
    private void unlisten(){
        if(!listening)return;
        listening=false;
        try{activity.unregisterReceiver(profiles);}catch(IllegalArgumentException ignored){}
    }

    /** Shows e's icon in view: from the cache, else a placeholder until the icon threads have drawn it (while Dot is visible). */
    void bindIcon(ImageView view,Entry e){
        final String key=e.iconKey;view.setTag(key);
        if(noIcon.contains(key)){glyph(view);return;}
        Bitmap hit=icons.get(key);
        if(hit!=null){view.setImageTintList(null);view.setImageBitmap(hit);return;}
        waiting.put(key,new Pending(view,e));
        // A failed draw shows the bolt until the next load tries it again.
        if(failed.contains(key)){glyph(view);return;}
        view.setImageTintList(null);view.setImageDrawable(rounded(panel(),R_SM));
        draw(key);
    }
    /** Draws the icon a view waits for, on the icon threads, while Dot is visible. */
    private void draw(final String key){
        Pending pending=waiting.get(key);
        if(pending==null||drawing.contains(key)||!activity.visible)return;
        final LauncherApps service=activity.launcherApps();if(service==null)return;
        final Entry e=pending.entry;
        final int size=dp(ICON_DP),density=activity.getResources().getDisplayMetrics().densityDpi,epoch=activity.workEpoch;
        drawing.add(key);
        try{activity.iconLoader.execute(()->{
            Bitmap bitmap=null;boolean drawn=BatteryPolicy.activeEpoch(activity.visible,activity.workEpoch,epoch),threw=false;
            if(drawn)try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                Drawable d=e.primary?service.getShortcutIconDrawable(e.info,density):service.getShortcutBadgedIconDrawable(e.info,density);
                if(d!=null)bitmap=draw(d,size);
            }catch(RuntimeException unavailable){threw=true;}
            final Bitmap result=bitmap;final boolean done=drawn,failure=threw;
            activity.runOnUiThread(()->iconDone(key,result,done,failure));
        });}catch(RejectedExecutionException full){
            drawing.remove(key);
            activity.mainHandler.removeCallbacks(retryIcons);if(activity.visible)activity.mainHandler.postDelayed(retryIcons,ICON_RETRY_MS);
        }
    }
    private static Bitmap draw(Drawable d,int size){
        Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
        int w=Math.max(1,d.getIntrinsicWidth()),h=Math.max(1,d.getIntrinsicHeight());float scale=Math.min((float)size/w,(float)size/h);
        int dw=Math.round(w*scale),dh=Math.round(h*scale);d.setBounds((size-dw)/2,(size-dh)/2,(size+dw)/2,(size+dh)/2);d.draw(canvas);
        return bitmap;
    }
    /**
     * drawn false: skipped because Dot went away; the view keeps its placeholder and waits for resumeIcons. threw: the draw
     * failed (a profile paused meanwhile): the bolt shows and the next load tries again. A null drawable has no icon.
     */
    private void iconDone(String key,Bitmap bitmap,boolean drawn,boolean threw){
        drawing.remove(key);
        if(activity.isDestroyed()||!drawn)return;
        if(threw)failed.add(key);else if(bitmap!=null)icons.put(key,bitmap);else noIcon.add(key);
        Pending pending=threw?waiting.get(key):waiting.remove(key);ImageView view=pending==null?null:pending.view.get();
        if(view==null||!key.equals(view.getTag())){if(threw)waiting.remove(key);return;}
        if(bitmap!=null){view.setImageTintList(null);view.setImageBitmap(bitmap);}else glyph(view);
    }
    /**
     * Draws the icons still waiting, for views still showing their shortcut: after a pause (onResume, as the grid's icons
     * are), when the Drawer shows again, after a load and a moment after the icon threads were full.
     */
    void resumeIcons(){
        activity.mainHandler.removeCallbacks(retryIcons);
        if(!activity.visible||waiting.isEmpty())return;
        ArrayList<String> ready=new ArrayList<>();
        for(Iterator<Map.Entry<String,Pending>> it=waiting.entrySet().iterator();it.hasNext();){
            Map.Entry<String,Pending> w=it.next();ImageView view=w.getValue().view.get();String key=w.getKey();
            if(view==null||!key.equals(view.getTag())){it.remove();continue;}
            // Only rows on screen: a GONE panel's rows stay attached, and an idle Drawer draws nothing.
            if(view.isShown()&&!failed.contains(key)&&!drawing.contains(key))ready.add(key);
        }
        for(String key:ready)draw(key);
    }
    /** A shortcut without an icon shows the bolt the app sheet uses for shortcuts. */
    private void glyph(ImageView view){view.setImageResource(R.drawable.ic_bolt);view.setImageTintList(ColorStateList.valueOf(secondary()));}

    /** Memory pressure: the icons shrink as the app icon cache does (BatteryPolicy.cacheTarget). */
    void trim(int level){int target=BatteryPolicy.cacheTarget(level,ICON_BYTES);if(target<ICON_BYTES)icons.trimToSize(target);}
    /** Drops the shortcuts and their icons: Dot is not the default launcher now, or the activity ends. */
    void release(){
        generation++;loading=false;loaded=false;dirty=false;stale=false;entries=Collections.emptyList();boundEntries=null;
        activity.mainHandler.removeCallbacks(reload);activity.mainHandler.removeCallbacks(retryIcons);
        icons.evictAll();waiting.clear();drawing.clear();noIcon.clear();failed.clear();unlisten();
    }
}
