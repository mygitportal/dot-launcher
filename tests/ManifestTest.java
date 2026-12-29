package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * The manifest and the sources keep Dot offline: BIND_APPWIDGET, EXPAND_STATUS_BAR (a normal permission, NotificationShade), plus the two permissions only ADB can grant for Dual Apps
 * (DualApps), no Internet, no broad package visibility, no network API, and package queries for launcher activities and
 * icon packs only. Run from the repository root.
 */
public final class ManifestTest {
    private static int n;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}

    public static void main(String[] args)throws Exception{
        String manifest=read("app/src/main/AndroidManifest.xml");
        Matcher permission=Pattern.compile("<uses-permission[^>]*android:name=\"([^\"]+)\"").matcher(manifest);List<String> permissions=new ArrayList<>();
        while(permission.find())permissions.add(permission.group(1));
        check(permissions.equals(Arrays.asList("android.permission.BIND_APPWIDGET","android.permission.EXPAND_STATUS_BAR","android.permission.INTERACT_ACROSS_USERS","android.permission.WRITE_SECURE_SETTINGS")),"BIND_APPWIDGET, EXPAND_STATUS_BAR (normal) and the two ADB-granted Dual Apps permissions: "+permissions);
        check(!manifest.contains("INTERNET")&&!manifest.contains("QUERY_ALL_PACKAGES"),"no Internet, no broad package visibility");

        // Queries: launcher activities and the four icon pack intents, nothing else. The Drawer search has no web or Play Store action.
        int start=manifest.indexOf("<queries>"),end=manifest.indexOf("</queries>");
        check(start>=0&&end>start&&manifest.indexOf("<queries>",start+1)<0,"one <queries> block");
        String queries=manifest.substring(start,end);
        check(queries.contains("<intent><action android:name=\"android.intent.action.MAIN\"/><category android:name=\"android.intent.category.LAUNCHER\"/></intent>"),"launcher activities");
        for(String pack:new String[]{"org.adw.launcher.THEMES","com.novalauncher.THEME","com.gau.go.launcherex.theme","com.anddoes.launcher.THEME"})check(queries.contains("\""+pack+"\""),"icon pack query "+pack);
        check(count(queries,"<intent>")==5,"five queries in all: "+count(queries,"<intent>"));
        check(!queries.contains("<package")&&!queries.contains("<provider"),"no package or provider queries");
        check(!manifest.contains("WEB_SEARCH")&&!manifest.contains("market")&&!manifest.contains("<data"),"no web search or Play Store query");

        try(java.util.stream.Stream<Path> all=Files.walk(Paths.get("app/src/main/java"))){
            for(Path path:(Iterable<Path>)all.filter(p->p.toString().endsWith(".java"))::iterator){
                String code=read(path.toString());
                for(String api:new String[]{"java.net.","HttpURLConnection","Socket(","WebView","okhttp"})check(!code.contains(api),path.getFileName()+": no network API "+api);
            }
        }
        System.out.println("Manifest: "+n+" checks passed");
    }
    private static int count(String code,String part){int found=0;for(int at=code.indexOf(part);at>=0;at=code.indexOf(part,at+1))found++;return found;}
}
