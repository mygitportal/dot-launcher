package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * The Drawer search's wiring, read from the sources: where the panel sits and when it shows, how shortcuts load and
 * start, the chips' intents and manifest queries, no network and no new permission, and Back from a settings result.
 * Run from the repository root.
 */
public final class DrawerSearchTest {
    private static int n;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
    private static String read(String path)throws Exception{return new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8);}
    private static final String J="app/src/main/java/id/dot/launcher/";
    /** The text of the method that starts with head, up to the next line that closes a member at four spaces. */
    private static String method(String code,String head){
        int a=code.indexOf(head);if(a<0)throw new AssertionError("missing "+head);
        int b=code.indexOf("\n    }",a);if(b<0)throw new AssertionError("no end of "+head);
        return code.substring(a,b);
    }
    private static boolean ordered(String code,String... parts){
        int at=-1;
        for(String part:parts){int next=code.indexOf(part,at+1);if(next<0||next<=at)return false;at=next;}
        return true;
    }

    public static void main(String[] args)throws Exception{
        String drawer=read(J+"DrawerScreen.java"),panel=read(J+"DrawerSearch.java"),cache=read(J+"ShortcutCache.java"),main=read(J+"MainActivity.java");
        String catalog=read(J+"AppCatalog.java"),settings=read(J+"SettingsScreen.java"),manifest=read("app/src/main/AndroidManifest.xml");

        // The panel: after the grid, before the search bar, GONE until a query (or a focused field) gives it something to show.
        String build=method(drawer,"void showDrawerContent(boolean keyboard){");
        check(ordered(build,"activity.screen.addView(activity.drawerPage,","activity.drawerSearch.build(top);","activity.searchGap=new View(activity);","activity.screen.addView(activity.searchShell,"),"the panel sits between the grid and the search bar");
        check(method(panel,"void build(View header){").contains("p.setVisibility(View.GONE);"),"the panel starts GONE: the idle Drawer is unchanged");
        String update=method(panel,"boolean update(){");
        check(update.contains("if(!bar){hide(p);return false;}"),"no search bar, no panel");
        check(update.contains("boolean recent=field.hasFocus()&&showRecent();")&&update.contains("show(p,recent);"),"an empty query shows Pencarian terakhir only in a focused field");
        check(update.contains("show(p,any||chips);"),"an empty panel stays GONE");
        check(method(drawer,"void applyFilter(String q){").contains("boolean otherResults=activity.drawerSearch.update();"),"every query updates the panel");
        check(build.contains("if(!activity.prebuilding)activity.drawerSearch.shown();")&&method(panel,"void shown(){").contains("if(activity.prebuilding)return;"),"a prebuilt Drawer loads nothing");
        check(main.contains("drawerSearch.invalidate();")&&method(main,"void invalidateDrawer(){").contains("drawerSearch.invalidate();"),"a dropped Drawer drops its panel");
        check(panel.contains("static final float CAP=.4f;")&&method(panel,"@Override protected void onMeasure(int widthSpec,int heightSpec){").contains("Math.round(space*CAP)"),"the panel keeps to 40% of the space between the header and the search bar");
        check(panel.contains("Panel p=new Panel(activity,header,dp(52));")&&build.contains("activity.screen.addView(activity.searchShell,lp(MATCH,52));"),"the bar's height the cap leaves out");

        // Shortcuts: every profile's dynamic and manifest shortcuts, no package, on the loader thread, as the default launcher only.
        String read=method(cache,"private static void read(LauncherApps service,UserManager users,String self,List<Entry> out){");
        check(read.contains("service.getProfiles()")&&read.contains("setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)")&&!cache.contains("setPackage(")&&read.contains("info.isEnabled()"),"enabled dynamic and manifest shortcuts of every profile, no package");
        check(method(cache,"private void load(){").contains("activity.loader.execute(")&&method(cache,"private void load(){").contains("service.hasShortcutHostPermission()"),"loaded on the loader thread, with the host permission");
        check(method(cache,"void drawerShown(){").contains("if(!activity.isDefault())")&&method(cache,"List<Entry> entries(){").contains("!activity.isDefault()"),"nothing unless Dot is the default launcher");
        check(method(cache,"void changed(){").contains("if(activity.visible&&loaded)activity.mainHandler.postDelayed(reload,CHANGE_DELAY_MS);")&&cache.contains("CHANGE_DELAY_MS=350;"),"changes coalesce and reload only while visible");
        check(catalog.contains("public void onShortcutsChanged(String p,List<ShortcutInfo> shortcuts,UserHandle u){if(!activity.startupFailed&&!activity.isDestroyed())activity.shortcuts.changed();}"),"onShortcutsChanged reloads");
        check(method(catalog,"private void onProfilePackageChange(String pkg,UserHandle user){").contains("activity.shortcuts.changed();")&&catalog.contains("activity.shortcuts.changed();activity.drawerSearch.packagesChanged();"),"package changes reload shortcuts and the chips' check");
        // Icons: off the main thread into a small cache of their own, trimmed with the app icons, dropped with the activity.
        check(method(cache,"void bindIcon(ImageView view,Entry e){").contains("activity.iconLoader.execute(")&&cache.contains("ICON_BYTES=2*MainActivity.MIB;"),"icons load in the background, 2 MiB at most");
        check(method(cache,"void trim(int level){").contains("BatteryPolicy.cacheTarget(level,ICON_BYTES)")&&method(main,"@Override public void onTrimMemory(int level){").contains("shortcuts.trim(level);")&&main.contains("iconCache.evictAll();shortcuts.release();"),"released on memory trim and with the activity");
        // Starting a shortcut: its own profile, the row's bounds, startShortcut.
        String start=method(panel,"private void startShortcut(ShortcutCache.Entry e,View row){");
        check(start.contains("service.startShortcut(e.pkg,e.id,bounds,null,e.user);")&&start.contains("row.getGlobalVisibleRect(r)"),"startShortcut with the user and the row's on-screen bounds");
        check(start.contains("activity.returnHomeOnResume=activity.drawer;"),"after a shortcut, Dot comes back to Home as after a launch");

        // The chips: the web search and the Play Store's own search, resolved once off the main thread; the manifest's queries.
        check(panel.contains("new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY,text)")&&panel.contains("new Intent(Intent.ACTION_VIEW,Uri.parse(SearchResults.playUri(text))).setPackage(SearchResults.PLAY)"),"the chips' intents");
        String resolve=method(panel,"private void checkActions(){");
        check(resolve.contains("if(actionsChecked)return;")&&resolve.contains("activity.loader.execute(")&&resolve.contains("resolves(pm,webIntent(")&&resolve.contains("resolves(pm,playIntent("),"resolved once, in the background");
        check(manifest.contains("<intent><action android:name=\"android.intent.action.WEB_SEARCH\"/></intent>")&&manifest.contains("<intent><action android:name=\"android.intent.action.VIEW\"/><data android:scheme=\"market\" android:host=\"search\"/></intent>"),"the queries entries");
        String queries=manifest.substring(manifest.indexOf("<queries>"),manifest.indexOf("</queries>"));
        check(queries.contains("WEB_SEARCH")&&queries.contains("android:scheme=\"market\""),"inside <queries>");
        Matcher permission=Pattern.compile("<uses-permission[^>]*android:name=\"([^\"]+)\"").matcher(manifest);List<String> permissions=new ArrayList<>();
        while(permission.find())permissions.add(permission.group(1));
        check(permissions.equals(Collections.singletonList("android.permission.BIND_APPWIDGET")),"no new permission: "+permissions);
        check(!manifest.contains("INTERNET")&&!manifest.contains("QUERY_ALL_PACKAGES"),"no Internet, no broad package visibility");
        try(java.util.stream.Stream<Path> all=Files.walk(Paths.get("app/src/main/java"))){
            for(Path path:(Iterable<Path>)all.filter(p->p.toString().endsWith(".java"))::iterator){
                String code=read(path.toString());
                for(String api:new String[]{"java.net.","HttpURLConnection","Socket(","WebView","okhttp"})check(!code.contains(api),path.getFileName()+": no network API "+api);
            }
        }

        // Search history: recorded only for an action from the search, never while typing or for a calculator copy.
        String record=method(panel,"void record(){");
        check(record.contains("if(activity.recordSearches&&history.record(activity.lastQuery))save();"),"recorded while Simpan riwayat pencarian is on");
        check(method(panel,"private void startShortcut(ShortcutCache.Entry e,View row){").contains("record();")&&method(panel,"private void openSetting(SettingsIndex.Entry s){").contains("record();")
            &&method(panel,"private void start(String key,Intent intent,String failure){").contains("record();"),"a shortcut, a settings result and the chips record the query");
        String clicks=build.substring(build.indexOf("activity.grid.setOnItemClickListener("),build.indexOf("activity.grid.setHapticFeedbackEnabled(false);"));
        check(clicks.contains("{activity.drawerSearch.record();activity.folderSheets.openDrawerFolder(")&&clicks.contains("{activity.drawerSearch.record();activity.launch(activity.filtered.get(i),view);}"),"an app launch or a folder opened from the grid records it");
        String watcher=build.substring(build.indexOf("activity.search.addTextChangedListener("),build.indexOf("activity.search.setOnEditorActionListener("));
        check(!watcher.contains("record(")&&!method(drawer,"private void copyCalculation(){").contains("record("),"typing and a calculator copy record nothing");
        int recorded=0;Matcher calls=Pattern.compile("(?<![\\w.])record\\(\\)").matcher(panel);while(calls.find())recorded++;
        check(recorded==5,"record() in DrawerSearch: shortcut, setting, chip, search key, and its declaration: "+recorded);
        String recent=method(panel,"private boolean showRecent(){"),chips=method(panel,"private void fillRecent(List<String> recent){");
        check(recent.contains("if(!activity.recordSearches||history.isEmpty())return false;")&&recent.contains("history.recent(SearchHistory.SHOWN)"),"the switch hides the chips; five at most");
        check(chips.contains("chip(entry,R.drawable.ic_clock,()->fill(entry))")&&chips.contains("longPress(chip,v->{forget(entry);return true;});")&&chips.contains("SearchResults.historyDescription(entry)"),"clock chips fill the query, a long press removes one");
        check(panel.contains("sectionHeader(\"Pencarian terakhir\",\"Hapus\",this::clearFromPanel)"),"Pencarian terakhir with a small Hapus");
        check(main.contains("recordSearches=prefs.getBoolean(\"record_searches\",true);drawerSearch.loadHistory();"),"the switch is on by default; the history is read at start");
        check(BackupRules.type("search_history")==0&&BackupRules.type("record_searches")=='b',"the history never goes into a backup; the switch does, like record_history");
        String data=settings.substring(settings.indexOf("LinearLayout data=settingsCard(body,\"DATA LOKAL\");"),settings.indexOf("}else if(activity.settingsPage==6){"));
        check(data.contains("toggle(\"Simpan riwayat pencarian\",activity.recordSearches,(b,v)->{activity.recordSearches=v;activity.prefs.edit().putBoolean(\"record_searches\",v).apply();})"),"the switch in Aplikasi & data, DATA LOKAL");
        check(data.contains("settingRow(data,\"Hapus riwayat\",\"Aplikasi dan pencarian yang dicatat Dot\",")&&data.contains("activity.drawerSearch.history.clear();activity.prefs.edit().remove(\"recent\").remove(SearchHistory.PREF).apply();"),"Hapus riwayat clears the searches too");
        // The search key: the first app, shortcut or setting; never the web.
        String enter=method(panel,"boolean enter(KeyEvent event){");
        check(enter.contains("SearchResults.enter(activity.lastQuery,activity.filtered.size(),shortcuts.size(),settings.size())")&&enter.contains("default:hideKeyboard();")&&!enter.contains("searchWeb")&&!enter.contains("searchPlay")&&!enter.contains("start("),"the search key never searches the web");
        check(build.contains("activity.search.setOnEditorActionListener((v,id,event)->activity.drawerSearch.enter(event));")&&build.contains("activity.search.setOnFocusChangeListener((v,focused)->activity.drawerSearch.update());"),"the field's search key and focus");

        // A settings result: its page opens through SettingsScreen's own path; Back from it goes to the Drawer.
        check(method(panel,"private void openSetting(SettingsIndex.Entry s){").contains("activity.settingsScreen.openFromDrawer(s);")&&method(settings,"void openFromDrawer(SettingsIndex.Entry result){").contains("openResult(result);"),"the existing open-and-outline path");
        check(method(settings,"void backSettings(){").contains("if(drawerResult){drawerResult=false;query=\"\";resultsY=0;hideKeyboard();activity.drawerScreen.showDrawer(false);return;}"),"Back from that page shows the Drawer");
        check(method(settings,"void closed(){").contains("drawerResult=false;")&&method(settings,"void showOptions(){").contains("drawerResult=false;"),"leaving Settings, or opening it, forgets it");
        check(main.contains("BackProgress.target(startupFailed,activeDockDrag!=null,settingsOpen,settingsScreen.backPage(),settingsFromDrawer,"),"Back's target follows it");
        check(BackProgress.target(false,false,true,0,true,false,false,false,()->true)==BackProgress.SETTINGS_TO_DRAWER&&BackProgress.target(false,false,true,3,true,false,false,false,()->true)==BackProgress.SETTINGS_PAGE,"page 0 from the Drawer goes to the Drawer, a page otherwise to the hub");
        check(method(panel,"private List<SettingsIndex.Entry> settingsFor(String query){").indexOf("if(!SettingsIndex.ready())")<method(panel,"private List<SettingsIndex.Entry> settingsFor(String query){").indexOf("SettingsIndex.quick("),"the index is never built on the main thread");
        System.out.println("DrawerSearch: "+n+" checks passed");
    }
}
