package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** DualLaunch: the launch order, statuses and the choices put back; and the wiring rules of DualApps. Run from the repository root. */
public final class DualLaunchTest {
    private static int n;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
    private static String read(Path path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(path),StandardCharsets.UTF_8));}
    private static boolean order(int[] got,int... want){return Arrays.equals(got,want);}
    private static final int P=DualLaunch.PLAIN,O=DualLaunch.ORIGINAL,D=DualLaunch.DIRECT,A=DualLaunch.AUTO_PICK;

    public static void main(String[] args)throws Exception{
        // Dot's profile: without a clone exactly as before, with one the marked intent first. Permissions never matter there.
        for(boolean direct:new boolean[]{false,true})for(boolean auto:new boolean[]{false,true}){
            check(order(DualLaunch.order(false,false,direct,auto),P),"no clone: the plain launch only");
            check(order(DualLaunch.order(false,true,direct,auto),O,P),"original with a clone: from history, then plain");
            // The clone: whatever is ready, best first, and always plain last. hasClone does not apply to the clone itself.
            for(boolean has:new boolean[]{false,true}){
                int[] ways=DualLaunch.order(true,has,direct,auto);
                check(ways[ways.length-1]==P,"plain comes last");
                check(direct&&auto?order(ways,D,A,P):direct?order(ways,D,P):auto?order(ways,A,P):order(ways,P),"clone order for direct="+direct+" auto="+auto);
                for(int w:ways)check(w!=O,"a clone never takes the original's way");
            }
        }
        // The status, best ready way first.
        check(DualLaunch.status(true,true).equals("Langsung, tanpa pemilih")&&DualLaunch.status(true,false).equals("Langsung, tanpa pemilih"),"direct ready");
        check(DualLaunch.status(false,true).equals("Pilih otomatis; pemilih berkedip sebentar"),"auto-pick ready");
        check(DualLaunch.status(false,false).equals("Belum aktif. Ketuk untuk perintah ADB"),"nothing ready");
        // The diagnostics line.
        check(DualLaunch.last(true,D,true).equals("Terakhir: langsung, berhasil (clone)"),"direct, ok");
        check(DualLaunch.last(false,O,false).equals("Terakhir: tanpa pemilih, gagal (ikon asli)"),"original, failed");
        check(DualLaunch.last(true,A,true).contains("pilih otomatis")&&DualLaunch.last(true,P,true).contains("lewat pemilih"),"auto-pick and plain");
        check(DualLaunch.last(true,-1,false).equals("Terakhir: belum ada sejak Dot dibuka")&&DualLaunch.last(true,9,true).startsWith("Terakhir: belum"),"none yet");
        // The ADB commands name the package they run for.
        String cmd=DualLaunch.commands("id.dot.launcher.uitest","android.permission.INTERACT_ACROSS_USERS","android.permission.WRITE_SECURE_SETTINGS");
        check(cmd.equals("adb shell pm grant id.dot.launcher.uitest android.permission.INTERACT_ACROSS_USERS\nadb shell settings put global hidden_api_policy 1\nadb shell pm grant id.dot.launcher.uitest android.permission.WRITE_SECURE_SETTINGS\nadb shell am force-stop id.dot.launcher.uitest"),"the commands: "+cmd);

        // Keys: fully qualified class names only.
        check(DualLaunch.validKey("com.whatsapp.Main")&&DualLaunch.validKey("com.a.b$Inner")&&DualLaunch.validKey("_x.y1"),"class names");
        for(String bad:new String[]{null,"","Main","location_providers_allowed","com.a.","a..b",".a.b","com.a b","com.a=b","com.a\nb","1com.a","com.a/.Main"})check(!DualLaunch.validKey(bad),"not a key: "+bad);
        StringBuilder longName=new StringBuilder("a");while(longName.length()<256)longName.append(".b");check(!DualLaunch.validKey(longName.toString()),"bounded length");
        check(DualLaunch.keys("com.a.Main",null).equals(Collections.singletonList("com.a.Main")),"an activity");
        check(DualLaunch.keys("com.a.Alias","com.a.Main").equals(Arrays.asList("com.a.Alias","com.a.Main")),"an alias and its target");
        check(DualLaunch.keys("com.a.Main","com.a.Main").equals(Collections.singletonList("com.a.Main"))&&DualLaunch.keys("bad","also bad").isEmpty(),"no duplicate, no invalid key");
        // Values: only DUAL is written for a start; the restore writes the old 0, 1 or 2, else ASK.
        check(DualLaunch.DUAL.equals("2")&&DualLaunch.ASK.equals("0")&&DualLaunch.MAIN.equals("1"),"HyperOS's values");
        check(!DualLaunch.needsWrite("2")&&DualLaunch.needsWrite("0")&&DualLaunch.needsWrite("1")&&DualLaunch.needsWrite(null),"only a choice that is not dual yet is written");
        for(String v:new String[]{"0","1","2"})check(DualLaunch.restoreValue(v).equals(v),"an old choice comes back: "+v);
        for(String v:new String[]{null,"","3","-1","2 ","abc","0\n1"})check(DualLaunch.restoreValue(v).equals("0"),"none or unknown comes back as ask: "+v);
        // Remembering: the first old value stays; invalid keys and a full list are refused.
        LinkedHashMap<String,String> pending=new LinkedHashMap<>();
        check(DualLaunch.remember(pending,"com.a.Main",null)&&pending.containsKey("com.a.Main")&&pending.get("com.a.Main")==null,"absent before");
        check(DualLaunch.remember(pending,"com.a.Main","2")&&pending.get("com.a.Main")==null,"Dot's own 2 is not taken for the old value");
        check(DualLaunch.remember(pending,"com.b.Main","1")&&"1".equals(pending.get("com.b.Main")),"main app before");
        check(DualLaunch.remember(pending,"com.c.Main","weird")&&pending.get("com.c.Main")==null,"an unknown old value is kept as none");
        check(!DualLaunch.remember(pending,"not a key","0")&&pending.size()==3,"an invalid key is refused");
        LinkedHashMap<String,String> full=new LinkedHashMap<>();for(int i=0;i<DualLaunch.MAX_PENDING;i++)check(DualLaunch.remember(full,"p.A"+i,"0"),"room for "+i);
        check(!DualLaunch.remember(full,"p.Over","0")&&DualLaunch.remember(full,"p.A0","1")&&full.size()==DualLaunch.MAX_PENDING&&"0".equals(full.get("p.A0")),"bounded, and a waiting key may be written again");
        // The pref text, both ways, tolerant of damage.
        String text=DualLaunch.format(pending);
        check(text.equals("com.a.Main=\ncom.b.Main=1\ncom.c.Main=\n"),"format: "+text);
        check(DualLaunch.parse(text).equals(pending),"parse(format) round-trips");
        check(DualLaunch.format(new LinkedHashMap<>()).isEmpty()&&DualLaunch.parse("").isEmpty()&&DualLaunch.parse(null).isEmpty(),"empty");
        LinkedHashMap<String,String> damaged=DualLaunch.parse("garbage\n=1\nbad key=0\ncom.x.A=7\ncom.y.B=2\ncom.y.B=0\ncom.z.C");
        check(damaged.size()==1&&"2".equals(damaged.get("com.y.B")),"damaged lines skipped, first value kept: "+damaged);
        StringBuilder many=new StringBuilder();for(int i=0;i<100;i++)many.append("q.A").append(i).append("=0\n");
        check(DualLaunch.parse(many.toString()).size()==DualLaunch.MAX_PENDING,"parse is bounded");
        StringBuilder huge=new StringBuilder();while(huge.length()<=DualLaunch.MAX_PENDING*300)huge.append("com.a.Main=0\n");
        check(DualLaunch.parse(huge.toString()).isEmpty(),"oversized text is ignored");

        // Settings search finds the new card and rows by their usual names.
        check(first("dual apps").equals("Dual Apps")&&first("kloning").equals("Dual Apps")&&first("xspace").equals("Dual Apps")&&first("aplikasi ganda").equals("Dual Apps"),"the card leads for its names");
        check(first("adb").equals("Buka clone tanpa pemilih")&&first("pemilih").equals("Buka clone tanpa pemilih")&&first("chooser").equals("Buka clone tanpa pemilih"),"the chooser row");
        check(first("tampilkan dual apps").equals("Tampilkan Dual Apps")&&first("sembunyikan clone").equals("Tampilkan Dual Apps"),"the switch");
        check(among("clone",3,"Buka clone tanpa pemilih")&&among("clone",3,"Tampilkan Dual Apps")&&among("dual apps",4,"Diagnostik Dual Apps / profil"),"clone and dual apps list the rest");

        // The sources.
        Path dir=Paths.get("app/src/main/java/id/dot/launcher");
        String dual=read(dir.resolve("DualApps.java")),main=read(dir.resolve("MainActivity.java")),catalog=read(dir.resolve("AppCatalog.java")),manifest=read(Paths.get("app/src/main/AndroidManifest.xml"));
        Pattern settingsWrite=Pattern.compile("Settings\\s*\\.\\s*(Secure|Global|System)\\s*\\.\\s*put\\w*\\s*\\(");
        Pattern reflection=Pattern.compile("\\.getMethod\\s*\\(|getDeclaredMethods?\\s*\\(|getMethods\\s*\\(|getDeclaredFields?\\s*\\(|\\.getField\\s*\\(|Class\\.forName\\s*\\(|\\.invoke\\s*\\(|setAccessible\\s*\\(");
        try(java.util.stream.Stream<Path> files=Files.walk(Paths.get("app/src/main/java"))){
            for(Path path:(Iterable<Path>)files.filter(p->p.toString().endsWith(".java"))::iterator){
                String file=path.getFileName().toString(),code=stripComments(read(path));
                if(file.equals("DualApps.java"))continue;
                check(!settingsWrite.matcher(code).find(),file+": only DualApps writes system settings");
                check(!code.contains("FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY")&&!code.contains("0x00100000")&&!code.contains("0x100000")&&!code.contains("1048576"),file+": only DualApps marks a launch as from history");
                check(file.equals("NotificationShade.java")||!reflection.matcher(code).find(),file+": no reflection outside DualApps and NotificationShade (NotificationShadeTest pins its one call)");
                check(!code.contains("startActivityAsUser")&&(!code.contains("hidden_api_policy")||file.equals("DualLaunch.java")||file.equals("LangEn.java")),file+": the hidden API stays in DualApps (DualLaunch only prints the ADB command)");
            }
        }
        // DualApps writes only Settings.Secure, with DUAL for a start or the restore value, to keys DualLaunch chose.
        Matcher writes=settingsWrite.matcher(dual);int secure=0;
        while(writes.find()){check(writes.group(1).equals("Secure"),"DualApps writes Secure only, not "+writes.group(1));secure++;}
        check(secure==2,"two Settings.Secure writes: the start and the restore, found "+secure);
        Matcher puts=Pattern.compile("Settings\\.Secure\\.(put\\w*)\\(resolver,([^;]*?)\\);").matcher(dual);List<String> values=new ArrayList<>();
        while(puts.find()){check(puts.group(1).equals("putString"),"strings only");String args2=puts.group(2);values.add(args2);}
        check(values.equals(Arrays.asList("key,DualLaunch.DUAL","e.getKey(),DualLaunch.restoreValue(e.getValue())")),"the written values: "+values);
        check(dual.contains("for(String key:DualLaunch.keys(a.component.getClassName(),target)){")&&dual.contains("if(!DualLaunch.remember(pending,key,old))continue;"),"a start writes only keys DualLaunch.keys accepts, after noting the old value");
        check(dual.contains("pending.putAll(DualLaunch.parse(text));")&&!dual.contains("pending.put("),"pending keys come only from remember or the validated pref text");
        int remembered=dual.indexOf("if(!DualLaunch.remember(pending,key,old))continue;"),saved=dual.indexOf("if(!known){save();noted=true;}"),written=dual.indexOf("Settings.Secure.putString(resolver,key,DualLaunch.DUAL)");
        check(remembered>0&&remembered<saved&&saved<written,"the old value is saved before the write");
        // Reflection: one lookup, of startActivityAsUser only, cached; the cause of a failed call is rethrown.
        Matcher refl=reflection.matcher(dual);List<String> calls=new ArrayList<>();while(refl.find())calls.add(refl.group().replaceAll("\\s",""));
        check(calls.equals(Arrays.asList(".getMethod(",".invoke(")),"reflection in DualApps: "+calls);
        check(dual.contains("android.app.Activity.class.getMethod(\"startActivityAsUser\",Intent.class,Bundle.class,UserHandle.class)")&&dual.contains("if(!looked){looked=true;"),"startActivityAsUser, looked up once");
        check(dual.contains("catch(InvocationTargetException e){Throwable cause=e.getCause();if(cause instanceof RuntimeException)throw (RuntimeException)cause;"),"InvocationTargetException is unwrapped");
        // The marked intent: the launcher intent with the from-history flag, used by the original and the direct way only.
        check(count(dual,"FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY")==1&&dual.contains("Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED|Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY"),"one marked intent");
        check(count(dual,"fromHistory(a,bounds)")==2&&dual.contains("activity.startActivity(fromHistory(a,bounds));")&&dual.contains("m.invoke(activity,fromHistory(a,bounds),null,a.user);"),"the original and the direct way use it");
        // Apps without a clone: DualApps hands them straight back and MainActivity launches them as before.
        check(dual.contains("if(!clone&&!cloned)return DualLaunch.PLAIN;"),"no clone, no change");
        check(main.contains("way=dualApps.start(a,bounds);nativePath=way==DualLaunch.AUTO_PICK;\n            if(way==DualLaunch.PLAIN)try{\n                LauncherApps service=launcherApps();\n                if(service!=null){service.startMainActivity(a.component,a.user,bounds,null);nativePath=true;}"),"the plain launch is the old one");
        check(main.contains("if(way==DualLaunch.PLAIN&&!nativePath){\n                if(a.additional)throw new SecurityException("),"the explicit fallback, never for a clone");
        check(main.indexOf("if(!launchStats.allow(a.key(),SystemClock.uptimeMillis()))return false;")<main.indexOf("way=dualApps.start(a,bounds);"),"the duplicate-tap gate first");
        check(main.contains("dualApps.launched(a,way,false);launchStats.record(")&&main.contains("dualApps.launched(a,way,true);launchStats.record("),"the last launch and the stats are noted both ways");
        // Restore: at start and on every resume; the clone set comes with each applied scan, not per tap.
        check(main.contains("dualApps.load();")&&main.contains("dualApps.resumed();")&&dual.contains("void resumed(){\n        restore();"),"restored at start and on resume");
        check(main.contains("{if(!startupFailed)dualApps.restore();recreate();return;}"),"a reset keeps the waiting choices");
        check(catalog.contains("activity.dualApps.clones=clonedPackages;")&&catalog.contains("cloned.add(item.getComponentName().getPackageName());\n")&&!catalog.contains("showDualApps"),"clone packages per scan; the catalog always holds the clones, so the Dock, folders and Home keep resolving them");
        // Preferences: the toggle is backed up, the restore list is not.
        String mainCode=main,drawerCode=read(dir.resolve("DrawerScreen.java")),folderCode=read(dir.resolve("FolderSheets.java"));
        check(mainCode.contains("boolean listed(App a){return a!=null&&!hidden.contains(a.key())&&(showDualApps||!a.additional);}")&&mainCode.contains("App find(String key){return appByKey.get(key);}"),"Tampilkan Dual Apps filters lists only; find still resolves clones");
        check(drawerCode.contains("if(!activity.listed(a))return;")&&drawerCode.contains("for(App a:activity.apps)if(activity.listed(a)){counts[")&&folderCode.split("if\\(activity.listed\\(app\\)\\)all.add\\(app\\);",-1).length==3,"the Drawer and both folder pickers use listed");
        check(BackupRules.type("show_dual_apps")=='b'&&BackupRules.type(DualApps_RESTORE)==0,"show_dual_apps backed up, xspace_restore not");
        check(dual.contains("static final String RESTORE=\""+DualApps_RESTORE+"\";"),"the restore pref name");
        // The manifest: the two permissions only ADB grants; nothing requests them at runtime.
        check(manifest.contains("<uses-permission android:name=\"android.permission.INTERACT_ACROSS_USERS\"/>")&&manifest.contains("<uses-permission android:name=\"android.permission.WRITE_SECURE_SETTINGS\"/>"),"manifest permissions");
        check(dual.contains("ACROSS_USERS=\"android.permission.INTERACT_ACROSS_USERS\",SECURE_SETTINGS=Manifest.permission.WRITE_SECURE_SETTINGS;")&&dual.contains("DualLaunch.commands(activity.getPackageName(),ACROSS_USERS,SECURE_SETTINGS)"),"the commands use this build's package and the checked permissions");
        check(!dual.contains("requestPermissions")&&!main.contains("requestPermissions"),"never requested at runtime");
        System.out.println("DualLaunch: "+n+" checks passed");
    }
    private static String first(String query){List<SettingsIndex.Entry> found=SettingsIndex.search(query,1);return found.isEmpty()?"":found.get(0).label;}
    private static boolean among(String query,int count,String label){for(SettingsIndex.Entry e:SettingsIndex.search(query,count))if(e.label.equals(label))return true;return false;}
    private static final String DualApps_RESTORE="xspace_restore";
    /** The code without comments; string and char literals stay. */
    private static String stripComments(String s){
        StringBuilder b=new StringBuilder(s.length());
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c=='"'||c=='\''){int end=i+1;while(end<s.length()&&s.charAt(end)!=c){if(s.charAt(end)=='\\')end++;end++;}b.append(s,i,Math.min(s.length(),end+1));i=end;continue;}
            if(c=='/'&&i+1<s.length()&&s.charAt(i+1)=='/'){while(i+1<s.length()&&s.charAt(i+1)!='\n')i++;continue;}
            if(c=='/'&&i+1<s.length()&&s.charAt(i+1)=='*'){int end=s.indexOf("*/",i+2);i=end<0?s.length():end+1;b.append(' ');continue;}
            b.append(c);
        }
        return b.toString();
    }
    private static int count(String s,String part){int c=0;for(int i=s.indexOf(part);i>=0;i=s.indexOf(part,i+1))c++;return c;}
}
