package id.dot.launcher;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.os.UserHandle;
import android.os.UserManager;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.RejectedExecutionException;

/**
 * HyperOS Recents' Clear all kills Dot even as the Home app, and the next process then needs about 0.3 s to scan the
 * apps, so Home drew blank tiles before its icons. When Dot stops it saves what Home shows (HomeSnapshot and the icons
 * as PNG files in the cache folder). A new process reads them before Home's first frame: the apps are stand-ins
 * (App.stub) that show the saved icon and decode nothing. The scan replaces them, and the real icons decode as before
 * and are drawn over the saved ones, which look the same.
 */
final class ColdStart extends Ui {
    ColdStart(MainActivity activity){super(activity);}
    /** The saved icons by app key, shown while an icon decodes; cleared when Dot saves again or the icons are reset. */
    private final HashMap<String,Bitmap> saved=new HashMap<>();
    /** The bitmap each icon file holds now, by key, so an unchanged icon is not written again. */
    private final HashMap<String,Bitmap> written=new HashMap<>();
    private String lastIndex="";
    private File folder(){return new File(activity.getCacheDir(),"home-snapshot");}

    /** In initialize, before Home is first drawn: the stand-ins and their icons. */
    void load(){
        long started=SystemClock.elapsedRealtime();File dir=folder();
        String text=read(new File(dir,"index"));if(text==null)return;
        HomeSnapshot.Parsed snapshot=HomeSnapshot.parse(text);
        UserManager users=activity.getSystemService(UserManager.class);UserHandle me=android.os.Process.myUserHandle();int icons=0;
        for(HomeSnapshot.Entry e:snapshot.apps){
            long serial=ProfileKey.serial(e.key);ComponentName c=ComponentName.unflattenFromString(ProfileKey.component(e.key));
            UserHandle user=serial==-1?me:serial>=0&&users!=null?users.getUserForSerialNumber(serial):null;
            if(c==null||user==null)continue;
            activity.appByKey.put(e.key,new App(c,e.label,user,e.key,e.category));
            Bitmap icon;try{icon=BitmapFactory.decodeFile(new File(dir,HomeSnapshot.fileName(e.key)).getPath());}catch(RuntimeException|OutOfMemoryError unreadable){icon=null;}
            if(icon!=null){saved.put(e.key,icon);written.put(e.key,icon);icons++;}
        }
        if(activity.dualApps.clones.isEmpty()&&!snapshot.clones.isEmpty())activity.dualApps.clones=Collections.unmodifiableSet(new HashSet<>(snapshot.clones));
        lastIndex=text;
        android.util.Log.i("DotLauncher","Cold start: "+snapshot.apps.size()+" Home apps and "+icons+" icons in "+(SystemClock.elapsedRealtime()-started)+" ms");
    }
    /** An icon view's picture while its icon decodes: the saved icon, else the blank tile. */
    Drawable placeholder(String key){Bitmap b=saved.get(key);return b!=null?new BitmapDrawable(activity.getResources(),b):rounded(panel(),13);}
    /** Icons rebuilt (icon pack, Bersihkan cache ikon) or a package changed (pkg): its saved icons no longer show, and get written again. */
    void forget(String pkg){
        if(pkg==null){saved.clear();written.clear();return;}
        saved.keySet().removeIf(k->k.startsWith(pkg+"/"));written.keySet().removeIf(k->k.startsWith(pkg+"/"));
    }
    /** When Dot stops: Home's apps and their decoded icons, written off the main thread only when something changed. */
    void save(){
        if(!activity.appsLoaded||activity.startupFailed)return;
        ArrayList<HomeSnapshot.Entry> entries=new ArrayList<>();HashMap<String,Bitmap> changed=new HashMap<>();
        for(String key:homeKeys()){
            App a=activity.find(key);if(a==null||a.stub()||activity.hidden.contains(key))continue;
            entries.add(new HomeSnapshot.Entry(key,a.label,a.category));
            Bitmap icon=activity.iconCache.get(key),old=written.get(key);
            if(icon!=null&&icon!=old){if(old==null||!old.sameAs(icon))changed.put(key,icon);written.put(key,icon);}
            if(entries.size()==HomeSnapshot.MAX)break;
        }
        // The real icons are in the cache now; the saved ones only showed until they were.
        saved.clear();
        final String index=HomeSnapshot.format(entries,activity.dualApps.clones);
        if(index.equals(lastIndex)&&changed.isEmpty())return;
        lastIndex=index;final File dir=folder();
        final HashSet<String> keep=new HashSet<>();keep.add("index");for(HomeSnapshot.Entry e:entries)keep.add(HomeSnapshot.fileName(e.key));
        // shortcut: a failed write is not retried until that icon or Home changes again; the scan still fixes the icon after a cold start.
        try{activity.loader.execute(()->{
            try{
                if(!dir.isDirectory()&&!dir.mkdirs())return;
                for(Map.Entry<String,Bitmap> e:changed.entrySet())write(new File(dir,HomeSnapshot.fileName(e.getKey())),out->e.getValue().compress(Bitmap.CompressFormat.PNG,100,out));
                write(new File(dir,"index"),out->out.write(index.getBytes(StandardCharsets.UTF_8)));
                File[] files=dir.listFiles();if(files!=null)for(File f:files)if(!keep.contains(f.getName())&&!f.delete())android.util.Log.w("DotLauncher","Cannot delete "+f.getName());
            }catch(IOException|RuntimeException failed){android.util.Log.w("DotLauncher","Home snapshot not saved",failed);}
        });}catch(RejectedExecutionException closing){lastIndex="";}
    }
    /** The apps Home shows first: the Dock and its folders, then Home Grid's current page, the other pages or Klasik's rows, then recents. */
    private LinkedHashSet<String> homeKeys(){
        LinkedHashSet<String> keys=new LinkedHashSet<>();
        for(String entry:activity.homeDock.snapshot()){DockModel.Folder f=activity.homeDock.folder(entry);if(f==null)keys.add(entry);else first(keys,f.apps);}
        if(activity.gridHome.active()){
            HomeGrid grid=activity.gridHome.model();
            ArrayList<HomeGrid.Item> items=new ArrayList<>(grid.items(activity.gridHome.page));items.addAll(grid.items());
            for(HomeGrid.Item item:items){if(item.kind==HomeGrid.APP)keys.add(item.key);else if(item.kind==HomeGrid.FOLDER)first(keys,item.apps());}
        }else keys.addAll(activity.favorites);
        int n=0;for(String k:activity.recent){if(n++==4)break;keys.add(k);}
        keys.remove("");return keys;
    }
    /** A folder shows its first four apps. */
    private static void first(Set<String> keys,List<String> apps){for(int i=0;i<apps.size()&&i<4;i++)keys.add(apps.get(i));}
    private interface Body{void to(OutputStream out)throws IOException;}
    /** Through a temporary file, so a process killed mid-write leaves the old file. */
    private static void write(File file,Body body)throws IOException{
        File tmp=new File(file.getPath()+".tmp");
        try(OutputStream out=new BufferedOutputStream(new FileOutputStream(tmp))){body.to(out);}
        if(!tmp.renameTo(file))throw new IOException("Cannot rename "+tmp.getName());
    }
    private static String read(File file){
        if(!file.isFile()||file.length()>256*1024)return null;
        try(InputStream in=new FileInputStream(file)){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int r;while((r=in.read(buf))>0)b.write(buf,0,r);return new String(b.toByteArray(),StandardCharsets.UTF_8);}
        catch(IOException|RuntimeException unreadable){return null;}
    }
}
