package id.dot.launcher;

import android.Manifest;
import android.content.*;
import android.content.pm.*;
import android.graphics.Rect;
import android.os.*;
import android.provider.Settings;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Launches of apps with a Dual Apps clone (HyperOS XSpace) without HyperOS's "which app" chooser; DualLaunch decides the
 * order. The original opens through an intent marked as from history, which the chooser lets through. The clone opens
 * directly with INTERACT_ACROSS_USERS once hidden_api_policy allows startActivityAsUser, else with WRITE_SECURE_SETTINGS
 * by setting the chooser's choice to the dual app for that start; the old choice comes back when Dot resumes. Both are
 * granted once over ADB by the owner (Aplikasi & data, Buka clone tanpa pemilih).
 */
final class DualApps extends Ui {
    DualApps(MainActivity activity){super(activity);}
    /** Choices Dot set that wait to be put back (DualLaunch.format). Not backed up: it describes this phone at this moment. */
    static final String RESTORE="xspace_restore";
    /** Packages of Dot's profile that have an app in an additional profile, from the last catalog scan (AppCatalog). */
    Set<String> clones=Collections.emptySet();
    private final LinkedHashMap<String,String> pending=new LinkedHashMap<>();
    /** The last launch of a clone or of an original with a clone, for the diagnostics; memory only. */
    private int lastWay=-1;private boolean lastClone,lastOk;
    /** Buka clone tanpa pemilih's subtitle as the page showed it; a resume with another status draws the page again. */
    private String shownStatus;
    /** Activity.startActivityAsUser, looked up once per process: hidden_api_policy is read when the process starts. */
    private static Method asUser;private static boolean looked;

    /** At start: the choices a previous process left to put back, which are put back now. */
    void load(){
        String text;try{text=activity.prefs.getString(RESTORE,null);}catch(ClassCastException wrongType){text=null;}
        pending.putAll(DualLaunch.parse(text));
        if(pending.isEmpty()&&text!=null)activity.prefs.edit().remove(RESTORE).apply();
        else restore();
    }
    /** Dot resumed: the clone has been started, so the chooser's old choices go back; Settings shows a status that changed. */
    void resumed(){
        restore();
        if(activity.settingsOpen&&activity.settingsPage==4&&shownStatus!=null&&!shownStatus.equals(status()))activity.settingsScreen.redisplaySettings();
    }
    boolean hasClone(App a){return !a.additional&&clones.contains(a.component.getPackageName());}
    /** Hidden in the SDK, so by name; both are granted with adb shell pm grant (protection level development). */
    private static final String ACROSS_USERS="android.permission.INTERACT_ACROSS_USERS",SECURE_SETTINGS=Manifest.permission.WRITE_SECURE_SETTINGS;
    private boolean granted(String permission){return activity.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED;}
    boolean directReady(){return granted(ACROSS_USERS)&&method()!=null;}
    boolean autoPickReady(){return granted(SECURE_SETTINGS);}
    private static synchronized Method method(){
        if(!looked){looked=true;try{asUser=android.app.Activity.class.getMethod("startActivityAsUser",Intent.class,Bundle.class,UserHandle.class);}catch(NoSuchMethodException|RuntimeException|LinkageError blocked){asUser=null;}}
        return asUser;
    }
    /** The row's subtitle now; Settings calls it while it builds the page. */
    String status(){shownStatus=DualLaunch.status(directReady(),autoPickReady());return shownStatus;}
    String lastLaunch(){return DualLaunch.last(lastClone,lastWay,lastOk);}
    /**
     * Starts a another way when its package has a clone, trying DualLaunch.order; the way that started it, or PLAIN when
     * MainActivity.launch should start it as before (always for apps without a clone).
     */
    int start(App a,Rect bounds){
        boolean clone=a.additional,cloned=hasClone(a);
        if(!clone&&!cloned)return DualLaunch.PLAIN;
        for(int way:DualLaunch.order(clone,cloned,clone&&directReady(),clone&&autoPickReady())){
            try{
                if(way==DualLaunch.ORIGINAL)activity.startActivity(fromHistory(a,bounds));
                else if(way==DualLaunch.DIRECT)startAsUser(a,bounds);
                else if(way==DualLaunch.AUTO_PICK)autoPick(a,bounds);
                return way;
            }catch(RuntimeException|LinkageError failed){
                android.util.Log.w("DotLauncher","Dual Apps launch "+DualLaunch.NAMES[way]+" failed",failed);
                // The choice may already say dual app; nothing started, so it goes back now instead of at the next resume.
                if(way==DualLaunch.AUTO_PICK)restore();
            }
        }
        return DualLaunch.PLAIN;
    }
    /** After MainActivity.launch: the way it took and whether Android took the start. Apps without a clone are not noted. */
    void launched(App a,int way,boolean ok){if(a.additional||hasClone(a)){lastClone=a.additional;lastWay=way;lastOk=ok;}}
    /** The launcher intent marked as from history, so HyperOS's XSpace check lets it through to the chosen profile. */
    private static Intent fromHistory(App a,Rect bounds){
        Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED|Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY);
        if(bounds!=null)i.setSourceBounds(bounds);return i;
    }
    private void startAsUser(App a,Rect bounds){
        Method m=method();if(m==null)throw new IllegalStateException("startActivityAsUser unavailable");
        try{m.invoke(activity,fromHistory(a,bounds),null,a.user);}
        catch(InvocationTargetException e){Throwable cause=e.getCause();if(cause instanceof RuntimeException)throw (RuntimeException)cause;if(cause instanceof Error)throw (Error)cause;throw new IllegalStateException(cause);}
        catch(IllegalAccessException e){throw new IllegalStateException(e);}
    }
    /** Sets the chooser's choice for a's activity (and an alias's target) to the dual app, noting the old one first, then starts a. */
    private void autoPick(App a,Rect bounds){
        LauncherApps service=activity.launcherApps();if(service==null)throw new IllegalStateException("LauncherApps unavailable");
        String target=null;
        if(Build.VERSION.SDK_INT>=31&&a.profileInfo!=null){ActivityInfo info=a.profileInfo.getActivityInfo();if(info!=null)target=info.targetActivity;}
        ContentResolver resolver=activity.getContentResolver();boolean noted=false;
        for(String key:DualLaunch.keys(a.component.getClassName(),target)){
            String old;try{old=Settings.Secure.getString(resolver,key);}catch(RuntimeException unreadable){old=null;}
            if(!DualLaunch.needsWrite(old))continue;
            boolean known=pending.containsKey(key);
            if(!DualLaunch.remember(pending,key,old))continue;
            // Saved before the write, so a process that dies in between still puts the old choice back at its next start.
            if(!known){save();noted=true;}
            try{Settings.Secure.putString(resolver,key,DualLaunch.DUAL);}
            catch(RuntimeException refused){if(!known){pending.remove(key);save();}throw refused;}
        }
        if(noted)android.util.Log.i("DotLauncher","Dual Apps choice set for this start; restored when Dot resumes");
        service.startMainActivity(a.component,a.user,bounds,null);
    }
    /**
     * Puts back every choice Dot set: the old value, or ASK where there was none. Without the permission (revoked) they
     * wait, as does a key that cannot be written. The rest is saved again, so a reset of Dot's preferences (which
     * recreates the activity right after this) keeps them.
     */
    void restore(){
        if(pending.isEmpty())return;
        if(autoPickReady()){
            ContentResolver resolver=activity.getContentResolver();
            for(Iterator<Map.Entry<String,String>> it=pending.entrySet().iterator();it.hasNext();){
                Map.Entry<String,String> e=it.next();
                try{Settings.Secure.putString(resolver,e.getKey(),DualLaunch.restoreValue(e.getValue()));it.remove();}
                catch(RuntimeException refused){android.util.Log.w("DotLauncher","Dual Apps choice not restored",refused);}
            }
        }
        save();
    }
    private void save(){
        if(pending.isEmpty())activity.prefs.edit().remove(RESTORE).apply();
        else activity.prefs.edit().putString(RESTORE,DualLaunch.format(pending)).apply();
    }
    /** Buka clone tanpa pemilih: what each way does, what it needs, and the ADB commands for this package with a copy button. */
    void explain(){
        String commands=DualLaunch.commands(activity.getPackageName(),ACROSS_USERS,SECURE_SETTINGS);
        // Choices still set to the dual app (the permission was revoked, or a write failed): said, so they are not forgotten.
        int held=pending.size();
        String waiting=held==0?"":"\n"+Lang.n(held,"%d pilihan HyperOS masih disetel ke aplikasi ganda dan dikembalikan begitu izin pengaturan aman ada.");
        String message="Status: "+status()+waiting+"\n\n"
            +Lang.t("Langsung: Dot membuka clone sendiri, tanpa pemilih. Perlu izin lintas pengguna dan hidden_api_policy 1.")+"\n\n"
            +Lang.t("Pilih otomatis: Dot menyetel pilihan HyperOS ke aplikasi ganda sesaat, lalu mengembalikannya saat Dot dibuka lagi. Pemilih berkedip sebentar. Perlu izin pengaturan aman.")+"\n\n"
            +Lang.t("Perintah ADB dijalankan sekali dari PC. Di Xiaomi, nyalakan juga \"USB debugging (Security settings)\" di Opsi pengembang.")+"\n\n"
            +Lang.t("hidden_api_policy 1 berlaku untuk semua aplikasi: semuanya boleh memakai fungsi internal Android yang biasanya diblokir. Izin Android tetap diperiksa seperti biasa, tapi aplikasi lain bisa berperilaku berbeda. Google menyediakannya untuk perangkat pengembangan. Batalkan dengan:")+"\nadb shell settings delete global hidden_api_policy\n\n"
            +Lang.t("Perintah terakhir memulai ulang Dot supaya kebijakan baru terbaca.")+"\n\n"
            +commands+"\n\n"
            +Lang.t("Ikon asli aplikasi selalu dibuka tanpa pemilih, apa pun pilihan di sini.");
        dialog().setTitle(Lang.t("Buka clone tanpa pemilih")).setMessage(message).setNegativeButton(Lang.t("Tutup"),null).setPositiveButton(Lang.t("Salin perintah"),(d,w)->{
            try{ClipboardManager clip=(ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE);clip.setPrimaryClip(ClipData.newPlainText("Perintah ADB Dot",commands));toast(Lang.t("Perintah disalin"));}
            catch(RuntimeException unavailable){toast(Lang.t("Tidak bisa menyalin perintah"));}
        }).show();
    }
}
