package id.dot.launcher;

import android.content.*;
import android.content.pm.*;
import android.os.*;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.*;

/** The app catalog: scans launcher activities of every visible profile and reacts to package changes. */
final class AppCatalog extends Ui {
    AppCatalog(MainActivity activity){super(activity);}
    final LauncherApps.Callback profileCallback=new LauncherApps.Callback(){
        @Override public void onPackageRemoved(String p,UserHandle u){onProfilePackageChange(p,u);profilePackageRemoved(p,u);}
        @Override public void onPackageAdded(String p,UserHandle u){onProfilePackageChange(p,u);}
        @Override public void onPackageChanged(String p,UserHandle u){onProfilePackageChange(p,u);}
        @Override public void onPackagesAvailable(String[] packages,UserHandle u,boolean replacing){onProfilePackageChange(null,u);}
        @Override public void onPackagesUnavailable(String[] packages,UserHandle u,boolean replacing){onProfilePackageChange(null,u);}
        // Any profile, Dot's own included; only the default launcher gets it. The list holds key fields only: the cache reloads.
        @Override public void onShortcutsChanged(String p,List<ShortcutInfo> shortcuts,UserHandle u){if(!activity.startupFailed&&!activity.isDestroyed())activity.shortcuts.changed();}
    };
    private void onProfilePackageChange(String pkg,UserHandle user){
        if(activity.startupFailed||activity.isDestroyed()||user==null||user.equals(android.os.Process.myUserHandle()))return;
        activity.appsDirty=true;activity.iconGeneration++;activity.drawerDataDirty=true;activity.appIcons.invalidatePackageIcons(pkg);
        activity.mainHandler.removeCallbacks(activity.delayedScan);if(activity.visible)activity.mainHandler.postDelayed(activity.delayedScan,350);
        activity.shortcuts.changed();
    }
    /** Another profile's package was removed (an update arrives as onPackageChanged): the Drawer searches that led to it go. */
    private void profilePackageRemoved(String pkg,UserHandle user){
        if(pkg==null||activity.startupFailed||activity.isDestroyed()||user==null||user.equals(android.os.Process.myUserHandle()))return;
        try{UserManager users=activity.getSystemService(UserManager.class);long serial=users==null?-1:users.getSerialNumberForUser(user);if(serial>=0)activity.drawerSearch.forgetPackage(pkg,serial);}
        catch(RuntimeException unavailable){android.util.Log.w("DotLauncher","Profile serial unavailable",unavailable);}
    }
    final BroadcastReceiver packageChanges=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(activity.startupFailed||activity.isDestroyed())return;
            activity.appsDirty=true;activity.iconGeneration++;activity.drawerDataDirty=true;
            String pkg=i.getData()==null?null:i.getData().getSchemeSpecificPart();
            // A changed icon pack affects every icon; a new instance drops its cached mapping.
            IconPack pack=activity.iconPack;if(pack!=null&&pack.pkg.equals(pkg)){activity.iconPack=new IconPack(activity,pkg);activity.appIcons.invalidatePackageIcons(null);}
            else activity.appIcons.invalidatePackageIcons(pkg);
            if(pkg!=null){
                if(Intent.ACTION_PACKAGE_REMOVED.equals(i.getAction())){
                    if(i.getBooleanExtra(Intent.EXTRA_REPLACING,false))activity.updatingPackages.add(pkg);else{removeUninstalledDockApps(pkg);activity.gridHome.removePackage(pkg);activity.drawerSearch.forgetPackage(pkg,-1);}
                }else if(Intent.ACTION_PACKAGE_ADDED.equals(i.getAction())||Intent.ACTION_PACKAGE_REPLACED.equals(i.getAction()))activity.updatingPackages.remove(pkg);
                activity.lastDockRender="";if(activity.visible&&!activity.drawer&&!activity.settingsOpen)activity.homeScreen.renderFavorites();
            }
            // Package replacement sends a burst of broadcasts. Coalesce before scanning.
            activity.mainHandler.removeCallbacks(activity.delayedScan);if(activity.visible)activity.mainHandler.postDelayed(activity.delayedScan,350);
            // Its shortcuts and the Drawer's web and Play Store chips may have changed with it.
            activity.shortcuts.changed();activity.drawerSearch.packagesChanged();
        }
    };
    private void removeUninstalledDockApps(String pkg){
        boolean changed=false;ArrayList<String> keys=new ArrayList<>();Collections.addAll(keys,activity.homeDock.snapshot());for(DockModel.Folder f:activity.homeDock.allFolders())keys.addAll(f.apps);
        for(String key:keys){ComponentName c=ComponentName.unflattenFromString(ProfileKey.component(key));if(!ProfileKey.additional(key)&&c!=null&&pkg.equals(c.getPackageName())){changed|=activity.homeDock.remove(key);activity.dockSwipeActions.remove(key);}}
        if(changed)activity.dockBar.saveDock();
        boolean foldersTouched=false;ArrayList<String> members=new ArrayList<>();for(DrawerFolders.Folder f:activity.drawerFolders.all())members.addAll(f.apps);
        for(String key:members){ComponentName c=ComponentName.unflattenFromString(ProfileKey.component(key));if(!ProfileKey.additional(key)&&c!=null&&pkg.equals(c.getPackageName()))foldersTouched|=activity.drawerFolders.remove(key);}
        if(foldersTouched)activity.folderSheets.saveFolders();
    }
    /**
     * Drops folder members uninstalled while Dot was not running. Other profiles may simply not be visible yet.
     * PackageManager is asked on the loader thread, once per package; removals and saves happen back on the main thread.
     */
    private void pruneFolderMembers(){
        LinkedHashSet<String> members=new LinkedHashSet<>();for(DrawerFolders.Folder f:activity.drawerFolders.all())members.addAll(f.apps);for(DockModel.Folder f:activity.homeDock.allFolders())members.addAll(f.apps);
        members.addAll(activity.gridHome.appKeys());
        final HashMap<String,ArrayList<String>> missing=new HashMap<>();
        for(String key:members){
            if(ProfileKey.additional(key)||activity.appByKey.containsKey(key))continue;
            ComponentName c=ComponentName.unflattenFromString(ProfileKey.component(key));if(c==null||activity.updatingPackages.contains(c.getPackageName()))continue;
            missing.computeIfAbsent(c.getPackageName(),p->new ArrayList<>()).add(key);
        }
        if(missing.isEmpty())return;
        final ArrayList<String> packages=new ArrayList<>(missing.keySet());
        // Every package event bumps iconGeneration; if one arrives before the removal, a reinstall may be in flight, so let the next scan decide.
        final int generation=activity.iconGeneration;
        try{activity.loader.execute(()->{
            ArrayList<String> uninstalled=new ArrayList<>();
            for(String pkg:packages){
                try{activity.getPackageManager().getPackageInfo(pkg,0);}
                catch(PackageManager.NameNotFoundException gone){uninstalled.add(pkg);}
                catch(RuntimeException ignored){}
            }
            if(!uninstalled.isEmpty())activity.runOnUiThread(()->{
                if(activity.isFinishing()||activity.isDestroyed()||activity.startupFailed||activity.iconGeneration!=generation)return;
                try{
                boolean drawerTouched=false,dockTouched=false,gridTouched=false;
                for(String pkg:uninstalled){
                    if(activity.updatingPackages.contains(pkg))continue;
                    // The folders may have changed since the scan: each remove only touches a folder that still holds the key, and a key now in a Dock slot stays.
                    for(String key:missing.get(pkg)){
                        drawerTouched|=activity.drawerFolders.remove(key);
                        if(activity.homeDock.indexOf(key)<0)dockTouched|=activity.homeDock.remove(key);
                        if(activity.gridHome.appKeys().contains(key)){activity.gridHome.removeApp(key);gridTouched=true;}
                    }
                }
                if(drawerTouched){activity.folderSheets.saveFolders();activity.drawerDataDirty=true;}
                if(dockTouched){activity.dockBar.saveDock();activity.drawerDataDirty=true;}
                // The scan already rendered; show the removals now.
                if((drawerTouched||dockTouched||gridTouched)&&activity.visible)activity.refreshVisible();
                }catch(RuntimeException|LinkageError ex){activity.showFailure(ex);}
            });
        });}catch(RejectedExecutionException ignored){}
    }
    void checkScanEpoch(int epoch){
        if(!BatteryPolicy.activeEpoch(activity.visible,activity.workEpoch,epoch)||Thread.currentThread().isInterrupted())throw new CancellationException();
    }
    void refreshApps(){
        if(activity.startupFailed)return;
        long now=SystemClock.elapsedRealtime();
        // Freshness fallback runs ONLY on resume or foreground events; no periodic wake-up.
        if(!BatteryPolicy.shouldScan(activity.visible,activity.loadingApps,activity.appsDirty,activity.appsLoaded,now-activity.lastAppScan,activity.extraSaver,activity.systemSaver))return;
        activity.loadingApps=true;activity.appsDirty=false;activity.appScans++;final int gen=++activity.loadGeneration,epoch=activity.workEpoch;final long started=SystemClock.elapsedRealtime();
        // Tampilkan Dual Apps off: additional profiles' apps stay out of the list; their packages still mark the originals that have a clone.
        final boolean withProfiles=activity.showDualApps;
        try {activity.loader.execute(()->{
            ArrayList<App> list=new ArrayList<>();HashSet<String> cloned=new HashSet<>();boolean ok=true,aborted=false;int profiles=1,profileErrors=0;
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                checkScanEpoch(epoch);
                Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> ris=activity.getPackageManager().queryIntentActivities(i,0);
                if(ris==null)throw new IllegalStateException("Package catalog unavailable");
                HashSet<String> seen=new HashSet<>();
                for(ResolveInfo r:ris){
                    checkScanEpoch(epoch);
                    if(r.activityInfo==null||activity.getPackageName().equals(r.activityInfo.packageName))continue;
                    ComponentName c=new ComponentName(r.activityInfo.packageName,r.activityInfo.name);
                    if(!seen.add(c.flattenToString()))continue;
                    CharSequence label;try{label=r.loadLabel(activity.getPackageManager());}catch(RuntimeException invalidLabel){label=c.getPackageName();}
                    list.add(new App(c,label==null?c.getPackageName():label.toString(),r));
                }
                // Keep current-profile PM behavior, add only associated profiles exposed by public LauncherApps.
                try{
                    LauncherApps svc=activity.getSystemService(LauncherApps.class);UserManager um=activity.getSystemService(UserManager.class);
                    if(svc!=null&&um!=null){
                        List<UserHandle> users=svc.getProfiles();if(users!=null){profiles=Math.max(1,users.size());
                            for(UserHandle user:users){
                                checkScanEpoch(epoch);
                                if(user==null||user.equals(android.os.Process.myUserHandle()))continue;
                                try{long serial=um.getSerialNumberForUser(user);if(serial<0){profileErrors++;continue;}
                                    List<LauncherActivityInfo> items=svc.getActivityList(null,user);
                                    if(items!=null)for(LauncherActivityInfo item:items){
                                        checkScanEpoch(epoch);
                                        if(item==null||item.getComponentName()==null||activity.getPackageName().equals(item.getComponentName().getPackageName())||!user.equals(item.getUser()))continue;
                                        cloned.add(item.getComponentName().getPackageName());if(!withProfiles)continue;
                                        App entry=new App(item,serial);if(!entry.key().isEmpty()&&seen.add(entry.key()))list.add(entry);
                                    }
                                }catch(CancellationException cancel){throw cancel;}catch(RuntimeException restricted){profileErrors++;}
                            }
                        }
                    }
                }catch(CancellationException cancel){throw cancel;}catch(RuntimeException unavailable){profileErrors++;}
                checkScanEpoch(epoch);Collator coll=Collator.getInstance();list.sort((a,b)->{int c=coll.compare(a.label,b.label);return c!=0?c:a.key.compareTo(b.key);});
            }catch(CancellationException cancel){aborted=true;ok=false;}catch(Exception e){android.util.Log.w("DotLauncher","Cannot load apps",e);ok=false;}
            final boolean loaded=ok,cancelled=aborted;final int reportedProfiles=profiles,reportedFailures=profileErrors;final Set<String> clonedPackages=Collections.unmodifiableSet(cloned);
            activity.runOnUiThread(()->{
                if(activity.isFinishing()||activity.isDestroyed()||activity.startupFailed||gen!=activity.loadGeneration)return;
                activity.loadingApps=false;activity.lastScanMillis=SystemClock.elapsedRealtime()-started;
                if(cancelled||!BatteryPolicy.activeEpoch(activity.visible,activity.workEpoch,epoch)){
                    activity.abortedScans++;activity.appsDirty=true;
                    if(activity.visible){activity.mainHandler.removeCallbacks(activity.delayedScan);activity.mainHandler.postDelayed(activity.delayedScan,350);}
                    return;
                }
                if(!loaded){
                    activity.appsDirty=true;activity.scanFailures=Math.min(4,activity.scanFailures+1);
                    if(!activity.appsLoaded&&activity.scanFailures==1&&activity.visible)toast("Daftar aplikasi gagal dimuat. Mencoba lagi.");
                    long retry=LauncherOptions.retryDelay(activity.scanFailures);
                    if(activity.visible&&retry>0){activity.mainHandler.removeCallbacks(activity.delayedScan);activity.mainHandler.postDelayed(activity.delayedScan,retry);}
                    return;
                }
                activity.scanFailures=0;
                try {
                    boolean changed=!activity.appsLoaded||activity.apps.size()!=list.size();
                    if(!changed)for(int i=0;i<list.size();i++){App a=activity.apps.get(i),b=list.get(i);if(!a.key().equals(b.key())||!a.label.equals(b.label)||a.category!=b.category){changed=true;break;}}
                    activity.appsLoaded=true;activity.lastAppScan=SystemClock.elapsedRealtime();
                    activity.apps.clear();activity.apps.addAll(list);activity.appByKey.clear();activity.visibleProfileCount=reportedProfiles;activity.profileFailures=reportedFailures;activity.additionalProfileApps=0;for(App app:list){activity.appByKey.put(app.key(),app);if(app.additional)activity.additionalProfileApps++;}activity.dualApps.clones=clonedPackages;
                    if(!activity.apps.isEmpty())pruneFolderMembers();
                    if(!activity.apps.isEmpty())activity.gridHome.afterScan();
                    if(!activity.initialized&&!activity.apps.isEmpty()){activity.initialized=true;seedFavorites();activity.saveFavorites();changed=true;}
                    if(!activity.dockInitialized&&activity.initialized){activity.dockBar.initializeDockFromFavorites();changed=true;}
                    if(activity.visible)activity.drawerScreen.prebuildDrawer();
                    // Cache survives the ordinary resume and TTL scan.
                    if(changed||activity.drawerDataDirty||activity.pendingIcons.isEmpty()&&activity.iconCache.size()==0){
                        activity.drawerDataDirty=true;
                        if(activity.visible){if(activity.drawer)activity.drawerScreen.applyFilter(activity.lastQuery);else if(!activity.settingsOpen)activity.homeScreen.renderFavorites();}
                    }
                    if(activity.appsDirty&&activity.visible){activity.mainHandler.removeCallbacks(activity.delayedScan);activity.mainHandler.postDelayed(activity.delayedScan,350);}
                }catch(RuntimeException|LinkageError ex){activity.showFailure(ex);}
            });
        });}catch(RejectedExecutionException ignored){activity.loadingApps=false;}
    }
    void seedFavorites(){
        String[][] defaults={{"com.google.android.dialer","com.android.contacts","com.android.dialer"},{"com.google.android.apps.messaging","com.android.mms"},{"com.android.chrome","com.mi.globalbrowser","com.android.browser"},{"com.android.camera","com.google.android.GoogleCamera"},{"com.android.settings"},{"com.google.android.documentsui","com.android.documentsui","com.mi.android.globalFileexplorer"},{"com.android.vending"},{"com.google.android.gm","com.android.email"}};
        for(String[] choices:defaults){outer:for(String pkg:choices)for(App a:activity.apps)if(!a.additional&&a.component.getPackageName().equals(pkg)&&!activity.hidden.contains(a.key())){activity.favorites.add(a.key());break outer;}}
    }
}
