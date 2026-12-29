package id.dot.launcher;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Dual Apps launches, without Android types. HyperOS (XSpaceManagerServiceImpl.checkXSpaceControl) sends a start from a
 * launcher it does not whitelist, to a package with an XSpace copy, to its "which app" chooser; an intent carrying
 * FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY passes untouched. The chooser also picks by itself when Settings.Secure holds a
 * choice under the activity's class name: 0 ask, 1 main app, 2 dual app. order() says which ways DualApps tries for a tap,
 * status() and last() what Settings says, and the rest keeps the choices Dot writes so it can put the old ones back.
 */
final class DualLaunch {
    private DualLaunch(){}
    /**
     * The ways to start an app. PLAIN: LauncherApps as before (in Dot's profile with its explicit-intent fallback); for a
     * package with a clone HyperOS asks which app. ORIGINAL: Dot's profile, an explicit intent marked as from history.
     * DIRECT: the clone through Activity.startActivityAsUser with the same intent. AUTO_PICK: the chooser's choice set to
     * the dual app for this start, then LauncherApps.
     */
    static final int PLAIN=0,ORIGINAL=1,DIRECT=2,AUTO_PICK=3;
    /** What the Dual Apps diagnostics call each way; shown through Lang.t. */
    static final String[] NAMES={Lang.key("lewat pemilih"),Lang.key("tanpa pemilih"),Lang.key("langsung"),Lang.key("pilih otomatis")};
    /** HyperOS's choice values. Dot only ever writes DUAL, or puts back the value it found (ASK when there was none). */
    static final String ASK="0",MAIN="1",DUAL="2";
    /** Buka clone tanpa pemilih's subtitle: the best way that is ready. */
    static final String READY_DIRECT=Lang.key("Langsung, tanpa pemilih"),READY_AUTO=Lang.key("Pilih otomatis; pemilih berkedip sebentar"),NOT_READY=Lang.key("Belum aktif. Ketuk untuk perintah ADB");
    /** At most this many choices wait to be put back; a launcher activity of another package beyond it is not written. */
    static final int MAX_PENDING=32;
    /** A fully qualified class name: the only kind of Settings.Secure key Dot writes. */
    private static final Pattern CLASS_NAME=Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*(?:\\.[A-Za-z_$][A-Za-z0-9_$]*)+");

    /**
     * The ways to try for a tap, in order; each one that is not ready or throws falls through to the next, and PLAIN comes
     * last. clone: the tapped icon is an additional profile's. hasClone: an app of Dot's profile whose package has a clone
     * in the catalog. direct and autoPick: those ways are ready (only asked for a clone).
     */
    static int[] order(boolean clone,boolean hasClone,boolean direct,boolean autoPick){
        if(!clone)return hasClone?new int[]{ORIGINAL,PLAIN}:new int[]{PLAIN};
        int[] ways=new int[1+(direct?1:0)+(autoPick?1:0)];int i=0;
        if(direct)ways[i++]=DIRECT;
        if(autoPick)ways[i++]=AUTO_PICK;
        ways[i]=PLAIN;return ways;
    }
    static String status(boolean direct,boolean autoPick){return Lang.t(direct?READY_DIRECT:autoPick?READY_AUTO:NOT_READY);}
    /** The diagnostics line for the last launch of a clone or of an original with a clone; way is -1 before the first. */
    static String last(boolean clone,int way,boolean ok){
        if(way<0||way>=NAMES.length)return Lang.t("Terakhir: belum ada sejak Dot dibuka");
        return Lang.f("Terakhir: %s, %s (%s)",Lang.t(NAMES[way]),ok?Lang.t("berhasil"):Lang.t("gagal"),clone?"clone":Lang.t("ikon asli"));
    }
    /**
     * The one-time ADB commands for this package, given the two permission names: Langsung needs the first two, Pilih
     * otomatis the third, and the last restarts Dot so its process starts under the new hidden API policy.
     */
    static String commands(String pkg,String acrossUsers,String secureSettings){
        return "adb shell pm grant "+pkg+" "+acrossUsers+"\n"
            +"adb shell settings put global hidden_api_policy 1\n"
            +"adb shell pm grant "+pkg+" "+secureSettings+"\n"
            +"adb shell am force-stop "+pkg;
    }
    static boolean validKey(String key){return key!=null&&key.length()<=255&&CLASS_NAME.matcher(key).matches();}
    /** The keys to set for a launcher activity: its class name, and the activity an alias points to when that differs. Invalid names are left out. */
    static List<String> keys(String className,String target){
        ArrayList<String> out=new ArrayList<>(2);
        if(validKey(className))out.add(className);
        if(validKey(target)&&!target.equals(className))out.add(target);
        return out;
    }
    /** Whether the chooser's current choice has to change: it is not the dual app yet. */
    static boolean needsWrite(String current){return !DUAL.equals(current);}
    /** An old value worth putting back: 0, 1 or 2; anything else (or none) comes back as ASK. */
    static String kept(String old){return ASK.equals(old)||MAIN.equals(old)||DUAL.equals(old)?old:null;}
    static String restoreValue(String old){String k=kept(old);return k==null?ASK:k;}
    /**
     * Notes key's current value before Dot writes it. The first value noted for a key stays until it is put back, so a
     * second start does not take Dot's own DUAL for the old choice. False when the key may not be written: an invalid
     * name, or MAX_PENDING other keys waiting.
     */
    static boolean remember(Map<String,String> pending,String key,String old){
        if(!validKey(key))return false;
        if(pending.containsKey(key))return true;
        if(pending.size()>=MAX_PENDING)return false;
        pending.put(key,kept(old));return true;
    }
    /** The waiting choices as text for a preference: a line key=old each, empty for none. */
    static String format(Map<String,String> pending){
        StringBuilder b=new StringBuilder();
        for(Map.Entry<String,String> e:pending.entrySet())b.append(e.getKey()).append('=').append(e.getValue()==null?"":e.getValue()).append('\n');
        return b.toString();
    }
    /** format()'s text back; lines that are not a valid key with a kept value are skipped, and never more than MAX_PENDING. */
    static LinkedHashMap<String,String> parse(String text){
        LinkedHashMap<String,String> out=new LinkedHashMap<>();
        if(text==null||text.length()>MAX_PENDING*300)return out;
        for(String line:text.split("\n")){
            int eq=line.indexOf('=');if(eq<=0)continue;
            String key=line.substring(0,eq),value=line.substring(eq+1);
            if(!value.isEmpty()&&kept(value)==null)continue;
            remember(out,key,value.isEmpty()?null:value);
        }
        return out;
    }
}
