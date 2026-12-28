package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The Drawer search finds apps only, read from the sources: the grid filters with SearchIndex, the search key opens the
 * first app, and nothing else is left (app shortcuts, Dot settings, the calculator, the web and Play Store chips, recent
 * searches and Simpan riwayat pencarian). Settings keeps its own search and Hapus riwayat clears the recent apps. Run
 * from the repository root.
 */
public final class DrawerSearchTest {
    private static int n;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    private static final String J="app/src/main/java/id/dot/launcher/";
    /** The text of the method that starts with head, up to the next line that closes a member at four spaces. */
    private static String method(String code,String head){
        int a=code.indexOf(head);if(a<0)throw new AssertionError("missing "+head);
        int b=code.indexOf("\n    }",a);if(b<0)throw new AssertionError("no end of "+head);
        return code.substring(a,b);
    }
    /** What the Drawer search showed besides apps, and what served it. */
    private static final String[] GONE={"ShortcutCache","SearchHistory","SearchResults","Calculator","calcRow","copyCalculation",
        "SettingsIndex.quick","openFromDrawer","void restoreQuery(","panelChanged","backPage","WEB_SEARCH","SearchManager","market:",
        "Cari di web","Play Store","Pencarian terakhir","Urungkan","Simpan riwayat pencarian","recordSearches","activity.shortcuts",
        "recordApp","recordSheetShortcut","drawerSearch.forget","forgetPackage","forgetAll","packagesChanged","onShortcutsChanged","profilePackageRemoved"};

    public static void main(String[] args)throws Exception{
        String drawer=read(J+"DrawerScreen.java"),search=read(J+"DrawerSearch.java"),main=read(J+"MainActivity.java"),catalog=read(J+"AppCatalog.java");
        String actions=read(J+"AppActions.java"),settings=read(J+"SettingsScreen.java"),index=read(J+"SettingsIndex.java");

        // Nothing but apps: the classes that served the rest are gone, and nothing names them or what they showed.
        for(String file:new String[]{"Calculator","SearchHistory","SearchResults","ShortcutCache"})check(!Files.exists(Paths.get(J+file+".java")),file+".java is deleted");
        String cleanup="if(prefs.contains(\"search_history\")||prefs.contains(\"record_searches\"))prefs.edit().remove(\"search_history\").remove(\"record_searches\").apply();";
        check(main.contains(cleanup),"the startup cleanup");
        String[][] files={{"DrawerScreen",drawer},{"DrawerSearch",search},{"MainActivity",main.replace(cleanup,"")},{"AppCatalog",catalog},{"AppActions",actions}};
        for(String[] f:files){
            for(String gone:GONE)check(!f[1].contains(gone),f[0]+" no longer has "+gone);
            check(!f[1].contains("record_searches")&&!f[1].contains("search_history"),f[0]+": no search history pref outside the cleanup");
        }
        for(String gone:new String[]{"LauncherApps","ShortcutInfo","startShortcut","startActivity(","Intent","SettingsIndex","settingsScreen","ClipData","com.android.vending"})check(!drawer.contains(gone)&&!search.contains(gone),"the Drawer search starts nothing but apps: "+gone);
        for(String gone:new String[]{"Simpan riwayat pencarian","record_searches","SearchHistory","activity.drawerSearch.","openFromDrawer","drawerResult"})check(!settings.contains(gone),"SettingsScreen no longer has "+gone);
        check(!index.contains("quick(")&&!index.contains("direct(")&&!index.contains("Simpan riwayat pencarian")&&!index.contains("Drawer's"),"SettingsIndex: the Drawer's quick results and the switch's entry are gone");
        for(SettingsIndex.Entry e:SettingsIndex.entries())check(!e.title.equals("Simpan riwayat pencarian"),"no index entry for the removed switch");
        try(java.util.stream.Stream<Path> all=Files.walk(Paths.get("app/src/main/java"))){
            for(Path path:(Iterable<Path>)all.filter(p->p.toString().endsWith(".java"))::iterator){
                String code=read(path.toString());
                for(String gone:new String[]{"SettingsIndex.quick","ShortcutCache","SearchHistory","SearchResults","Calculator.","ACTION_WEB_SEARCH","market://"})check(!code.contains(gone),path.getFileName()+" no longer has "+gone);
            }
        }

        // Typing filters the grid by SearchIndex score (typos and nicknames included), recent apps first within a score.
        String filter=method(drawer,"void applyFilter(String q){");
        check(filter.contains("SearchIndex.Query query=new SearchIndex.Query(q);")&&method(drawer,"private void collectMatch(App a,SearchIndex.Query q,TreeMap<Integer,ArrayList<App>> buckets){").contains("int score=a.searchable.score(q);"),"apps ranked by SearchIndex");
        check(filter.contains("group.sort((x,y)->Integer.compare(usageRank(used,x),usageRank(used,y)));"),"recent apps first within a score");
        // The catalog lists "X" before "X Dual"; a shared rank keeps that order in results whichever copy was opened last.
        String rank=method(drawer,"private int usageRank(List<String> used,App a){");
        check(rank.contains("if(ProfileKey.component(used.get(i)).equals(c))return i;")&&rank.contains("if(ProfileKey.component(f).equals(c))return used.size();"),"an app and its clone share one rank");
        check(filter.contains("activity.drawerSearch.update();")&&filter.contains("emptyMessage(query);"),"every query updates TalkBack's summary and the empty grid's message");
        check(method(drawer,"private void emptyMessage(SearchIndex.Query query){").contains("\"Tidak ada hasil.\\nCoba nama atau kata kunci lain.\""),"no app: Tidak ada hasil");
        String build=method(drawer,"void showDrawerContent(boolean keyboard){");
        check(build.contains("SearchBox box=searchBox(\"Cari aplikasi\");")&&build.contains("activity.searchGap=new View(activity);"),"the search bar and the gap above it");
        check(build.contains("activity.search.setOnEditorActionListener((v,id,event)->activity.drawerSearch.enter(event));")&&!build.contains("setOnFocusChangeListener"),"the search key; focus alone shows nothing");
        check(build.contains("if(i<activity.filtered.size())activity.launch(activity.filtered.get(i),view);"),"a tap opens the app");
        check(method(drawer,"private void setDrawerSearchVisible(boolean show){").contains("activity.drawerSearch.update();"),"a hidden bar ends the summary");

        // The search key: the first app for a query, else the keyboard goes; a hardware Enter acts once.
        String enter=method(search,"boolean enter(KeyEvent event){");
        check(enter.contains("if(event!=null&&event.getAction()!=KeyEvent.ACTION_DOWN)return true;"),"one action per hardware Enter");
        check(enter.contains("if(!activity.filtered.isEmpty()&&!new SearchIndex.Query(activity.lastQuery).empty())activity.launch(activity.filtered.get(0));else hideKeyboard();"),"the first app, else the keyboard goes");
        check(search.contains("static String summary(int apps){return apps>0?Lang.n(apps,\"%d aplikasi\"):\"Tidak ada hasil\";}"),"TalkBack hears the app count");
        check(main.contains("final DrawerSearch drawerSearch=new DrawerSearch(this);")&&method(main,"void invalidateDrawer(){").contains("drawerSearch.invalidate();"),"a dropped Drawer drops a waiting summary");

        // What stays: the search bar switches, Catat aplikasi yang dibuka, Hapus riwayat for the recent apps, the sheet's shortcuts.
        check(settings.contains("toggle(\"Search bar Drawer\",activity.drawerSearchEnabled,")&&settings.contains("toggle(\"Search bar Home\",activity.homeSearchEnabled,"),"the search bar switches");
        check(settings.contains("toggle(\"Catat aplikasi yang dibuka\",activity.recordHistory,"),"Catat aplikasi yang dibuka");
        check(settings.contains("settingRow(data,\"Hapus riwayat\",\"Hanya riwayat yang dicatat Dot\",")&&settings.contains("{activity.recent.clear();activity.prefs.edit().remove(\"recent\").apply();"),"Hapus riwayat clears the recent apps");
        check(settings.contains("SearchBox box=searchBox(\"Cari pengaturan\");")&&settings.contains("SettingsIndex.search(query,RESULTS,on)"),"Settings keeps its own search");
        check(main.contains("BackProgress.target(startupFailed,activeDockDrag!=null,settingsOpen,settingsPage,settingsFromDrawer,"),"Back from a Settings page as before the Drawer's settings results");
        check(actions.contains("service.getShortcuts(q,a.user)")&&actions.split("startSheetShortcut\\(service,a,",-1).length==3,"the app sheet still lists and starts the app's shortcuts");
        check(method(actions,"private void startSheetShortcut(LauncherApps service,App a,String id){").contains("service.startShortcut(a.component.getPackageName(),id,null,null,a.user);"),"in the app's profile");
        check(!catalog.contains("ShortcutInfo")&&catalog.contains("@Override public void onPackageRemoved(String p,UserHandle u){onProfilePackageChange(p,u);}"),"package changes rescan the apps only");
        System.out.println("DrawerSearch: "+n+" checks passed");
    }
}
