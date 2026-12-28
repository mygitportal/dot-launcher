package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * The Drawer search's wiring, read from the sources: where the panel sits and when it shows, how shortcuts load and
 * start, the chips' intents and manifest queries, no network and no new permission, the search history, and Back from a
 * settings result. Checks marked with a finding pin the fixes of the phase 3 review. Run from the repository root.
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
    private static int count(String code,String regex){int found=0;Matcher m=Pattern.compile(regex).matcher(code);while(m.find())found++;return found;}

    public static void main(String[] args)throws Exception{
        String drawer=read(J+"DrawerScreen.java"),panel=read(J+"DrawerSearch.java"),cache=read(J+"ShortcutCache.java"),main=read(J+"MainActivity.java");
        String catalog=read(J+"AppCatalog.java"),settings=read(J+"SettingsScreen.java"),actions=read(J+"AppActions.java"),manifest=read("app/src/main/AndroidManifest.xml");

        // The panel: after the grid, before the search bar, GONE until a query (or a focused field) gives it something to show.
        String build=method(drawer,"void showDrawerContent(boolean keyboard){");
        check(ordered(build,"activity.screen.addView(activity.drawerPage,","activity.drawerSearch.build(top);","activity.searchGap=new View(activity);","activity.screen.addView(activity.searchShell,"),"the panel sits between the grid and the search bar");
        String panelBuild=method(panel,"void build(View header){");
        check(panelBuild.contains("p.setVisibility(View.GONE);")&&panelBuild.contains("s.setVisibility(View.GONE);")&&panelBuild.contains("actions.setVisibility(View.GONE);"),"the panel starts GONE: the idle Drawer is unchanged");
        String update=method(panel,"boolean update(){");
        check(update.contains("if(!bar){hide(p);announce(null);return false;}"),"no search bar, no panel");
        check(update.contains("boolean focused=bar&&(field.hasFocus()||p.hasFocus());")&&update.contains("show(p,recent);"),"an empty query shows Pencarian terakhir only while the search has the focus");
        check(update.contains("recent=focused&&(undoing||showRecent());"),"Pencarian terakhir when there is any, or Urungkan");
        check(update.contains("show(p,any||chips);"),"an empty panel stays GONE");
        check(method(drawer,"void applyFilter(String q){").contains("boolean otherResults=activity.drawerSearch.update();"),"every query updates the panel");
        check(build.contains("if(!activity.prebuilding)activity.drawerSearch.shown();")&&method(panel,"void shown(){").contains("if(activity.prebuilding)return;"),"a prebuilt Drawer loads nothing");
        check(main.contains("drawerSearch.invalidate();")&&method(main,"void invalidateDrawer(){").contains("drawerSearch.invalidate();"),"a dropped Drawer drops its panel");
        check(panel.contains("Panel p=new Panel(activity,header,dp(52),gridRow,s,actions);")&&build.contains("activity.screen.addView(activity.searchShell,lp(MATCH,52));"),"the bar's height the cap leaves out");

        // Finding 1: the chips stay in view under the part that scrolls; the rows keep the cap and the grid one row.
        check(ordered(panelBuild,"body.addView(rows,","body.addView(recentBox,","s.addView(body,","p.addView(s,lp(MATCH,WRAP));p.addView(actions,lp(MATCH,WRAP));"),"rows and Pencarian terakhir scroll; the chips are the panel's own, under them");
        check(panelBuild.contains("int gridRow=activity.appIcons.tileHeight(false)+(activity.grid==null?0:activity.grid.getPaddingTop()+activity.grid.getPaddingBottom());"),"one row of tiles with the grid's padding");
        String measure=method(panel,"@Override protected void onMeasure(int widthSpec,int heightSpec){");
        check(measure.contains("int[] heights=SearchResults.panel(size,header.getMeasuredHeight(),bar,others,gridRow,chipsHeight);")&&measure.contains("rows.max=heights[0];")&&measure.contains("heightSpec=MeasureSpec.makeMeasureSpec(heights[1],MeasureSpec.AT_MOST);"),"the heights come from SearchResults.panel");
        check(measure.contains("measureChildWithMargins(chips,")&&measure.contains("if(lp.weight>0)continue;")&&measure.contains("lp.height>=0?lp.height:v.getMeasuredHeight()"),"the chips are measured first; the other parts by their fixed or measured heights");
        check(SearchResults.CAP==.4f&&!panel.contains("static final float CAP"),"one cap, in SearchResults");
        check(update.contains("show(rows,any);show(scroll,any);show(actions,chips);")&&update.contains("scroll.scrollTo(0,0);"),"new rows scroll to the top of their own part");

        // Shortcuts: every profile's dynamic and manifest shortcuts, no package, on the loader thread, as the default launcher only.
        String read=method(cache,"private static boolean read(LauncherApps service,UserManager users,String self,List<Entry> out){");
        check(read.contains("service.getProfiles()")&&read.contains("setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)")&&!cache.contains("setPackage(")&&read.contains("info.isEnabled()"),"enabled dynamic and manifest shortcuts of every profile, no package");
        check(method(cache,"private void load(){").contains("activity.loader.execute(")&&method(cache,"private void load(){").contains("service.hasShortcutHostPermission()"),"loaded on the loader thread, with the host permission");
        String activate=method(cache,"void activate(){");
        check(activate.contains("if(!activity.isDefault())")&&method(cache,"List<Entry> entries(){").contains("!activity.isDefault()"),"nothing unless Dot is the default launcher");
        check(catalog.contains("public void onShortcutsChanged(String p,List<ShortcutInfo> shortcuts,UserHandle u){if(!activity.startupFailed&&!activity.isDestroyed())activity.shortcuts.changed();}"),"onShortcutsChanged marks the shortcuts");
        check(method(catalog,"private void onProfilePackageChange(String pkg,UserHandle user){").contains("activity.shortcuts.changed();")&&catalog.contains("activity.shortcuts.changed();activity.drawerSearch.packagesChanged();"),"package changes mark the shortcuts and the chips' check");
        // Icons: off the main thread into a small cache of their own, trimmed with the app icons, dropped with the activity.
        check(cache.contains("activity.iconLoader.execute(")&&cache.contains("ICON_BYTES=2*MainActivity.MIB;"),"icons load in the background, 2 MiB at most");
        check(method(cache,"void trim(int level){").contains("BatteryPolicy.cacheTarget(level,ICON_BYTES)")&&method(main,"@Override public void onTrimMemory(int level){").contains("shortcuts.trim(level);")&&main.contains("iconCache.evictAll();shortcuts.release();"),"released on memory trim and with the activity");
        // Starting a shortcut: its own profile, the row's bounds, startShortcut.
        String start=method(panel,"private void startShortcut(ShortcutCache.Entry e,View row){");
        check(start.contains("service.startShortcut(e.pkg,e.id,bounds,null,e.user);")&&start.contains("row.getGlobalVisibleRect(r)"),"startShortcut with the user and the row's on-screen bounds");
        check(start.contains("activity.returnHomeOnResume=activity.drawer;"),"after a shortcut, Dot comes back to Home as after a launch");

        // Finding 2: loads and reloads only while the search is in use, never with both bars off; Home only marks them.
        String searching=method(panel,"boolean searching(){");
        check(searching.contains("activity.searchShell.getVisibility()!=View.VISIBLE||!showing()")&&searching.contains("||!new SearchIndex.Query(activity.lastQuery).empty();"),"in use: the bar shows and has the focus or a query");
        check(method(panel,"private boolean showing(){").contains("activity.drawer&&!activity.settingsOpen&&!activity.prebuilding&&activity.visible"),"only while the Drawer shows");
        String changed=method(cache,"void changed(){");
        check(changed.contains("dirty=true;")&&changed.contains("if(searching())activity.mainHandler.postDelayed(reload,CHANGE_DELAY_MS);")&&!changed.contains("activity.visible"),"a change reloads only while the search is in use");
        check(cache.contains("private final Runnable reload=()->{if(searching())load();};")&&method(cache,"private void loaded(").contains("if(dirty&&loaded&&searching())"),"a posted or pending reload waits for the search");
        check(activate.contains("if(!activity.homeSearchEnabled&&!activity.drawerSearchEnabled)return;")&&method(cache,"private void load(){").contains("if(!activity.homeSearchEnabled&&!activity.drawerSearchEnabled)return;"),"never with both search bars off");
        check(activate.contains("if(!loading&&(!loaded||dirty||stale))load();"),"the first search, a change or a stale set loads");
        String setActive=method(panel,"private void setActive(boolean now){");
        check(setActive.contains("activity.shortcuts.activate();")&&setActive.contains("checkActions();")&&count(panel,"activity\\.shortcuts\\.activate\\(\\)")==1,"a search starting is the only load trigger");
        String shown=method(panel,"void shown(){");
        check(!shown.contains("checkActions()")&&!shown.contains("activate()")&&!shown.contains("availability()")&&!cache.contains("void drawerShown()"),"a Drawer show alone loads and checks nothing");
        check(main.contains("appIcons.resumeVisibleIcons(root);drawerSearch.resumed();")&&method(panel,"void resumed(){").contains("active=false;update();"),"after a pause a search still showing starts again");
        // Finding 13 and part of 12: a set that may be old or partial loads again at the next search.
        check(main.contains("boolean now=isDefault();if(defaultAtRender!=now)appsDirty=true;shortcuts.roleChecked(now);")&&method(cache,"void roleChecked(boolean isDefault){").contains("if(isDefault)stale=true;else release();"),"the home role changing marks the set stale");
        String listen=method(cache,"private void listen(){");
        check(listen.contains("Intent.ACTION_MANAGED_PROFILE_AVAILABLE")&&listen.contains("Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE")&&listen.contains("Intent.ACTION_MANAGED_PROFILE_UNLOCKED")&&listen.contains("Intent.ACTION_PROFILE_ACCESSIBLE")&&listen.contains("Intent.ACTION_PROFILE_AVAILABLE")&&listen.contains("Context.RECEIVER_NOT_EXPORTED"),"a profile locked or unlocked marks the set stale");
        check(cache.contains("@Override public void onReceive(Context c,Intent i){if(!activity.isDestroyed()&&!activity.startupFailed)changed();}")&&method(cache,"void release(){").contains("unlisten();")&&method(cache,"private void load(){").contains("listen();"),"listened to only while shortcuts load or are loaded");
        check(read.contains("if(primary)complete=false;")&&method(cache,"private void loaded(").contains("if(ok&&!complete)stale=true;"),"a set without the current profile is loaded again at the next search");

        // The chips: the web search and the Play Store's own search, resolved once off the main thread; the manifest's queries.
        check(panel.contains("new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY,text)")&&panel.contains("new Intent(Intent.ACTION_VIEW,Uri.parse(SearchResults.playUri(text))).setPackage(SearchResults.PLAY)"),"the chips' intents");
        String resolve=method(panel,"private void checkActions(){");
        check(resolve.contains("if(actionsChecked)return;")&&resolve.contains("activity.loader.execute(")&&resolve.contains("resolves(pm,webIntent(")&&resolve.contains("resolves(pm,playIntent("),"resolved once, in the background");
        check(manifest.contains("<intent><action android:name=\"android.intent.action.WEB_SEARCH\"/></intent>")&&manifest.contains("<intent><action android:name=\"android.intent.action.VIEW\"/><data android:scheme=\"market\" android:host=\"search\"/></intent>"),"the queries entries");
        String queries=manifest.substring(manifest.indexOf("<queries>"),manifest.indexOf("</queries>"));
        check(queries.contains("WEB_SEARCH")&&queries.contains("android:scheme=\"market\""),"inside <queries>");
        Matcher permission=Pattern.compile("<uses-permission[^>]*android:name=\"([^\"]+)\"").matcher(manifest);List<String> permissions=new ArrayList<>();
        while(permission.find())permissions.add(permission.group(1));
        // Dual Apps adds two permissions only ADB can grant (DualApps); nothing else.
        check(permissions.equals(Arrays.asList("android.permission.BIND_APPWIDGET","android.permission.INTERACT_ACROSS_USERS","android.permission.WRITE_SECURE_SETTINGS")),"only the expected permissions: "+permissions);
        check(!manifest.contains("INTERNET")&&!manifest.contains("QUERY_ALL_PACKAGES"),"no Internet, no broad package visibility");
        try(java.util.stream.Stream<Path> all=Files.walk(Paths.get("app/src/main/java"))){
            for(Path path:(Iterable<Path>)all.filter(p->p.toString().endsWith(".java"))::iterator){
                String code=read(path.toString());
                for(String api:new String[]{"java.net.","HttpURLConnection","Socket(","WebView","okhttp"})check(!code.contains(api),path.getFileName()+": no network API "+api);
            }
        }
        // Finding 9: a package change during the check asks again; a failed answer is asked again when the panel shows.
        String packages=method(panel,"void packagesChanged(){");
        check(packages.contains("boolean underWay=checking;")&&packages.contains("if(underWay&&searching())checkActions();"),"a package change during the check resolves again");
        check(resolve.contains("if(webAnswer==FAILED||playAnswer==FAILED)actionsChecked=false;")&&method(panel,"private static int resolves(PackageManager pm,Intent intent){").contains("catch(RuntimeException e){return FAILED;}"),"a failed check is not taken as an answer");
        check(ordered(update,"if(active&&!before&&p.getVisibility()==View.VISIBLE)","checkActions();"),"asked again the next time the panel shows");

        // Finding 7: background results update the panel only, while a query's results show; the apps are not filtered again.
        String refresh=method(panel,"private void refreshPanel(){");
        check(refresh.contains("!searching()||new SearchIndex.Query(activity.lastQuery).empty())return;")&&refresh.contains("activity.drawerScreen.panelChanged(update());")&&!panel.contains("applyFilter("),"no full filter from the panel");
        check(method(panel,"void shortcutsChanged(){").contains("refreshPanel();")&&resolve.contains("refreshPanel();")&&method(panel,"private List<SettingsIndex.Entry> settingsFor(String query){").contains("indexAsked=false;refreshPanel();"),"shortcuts, chips and the settings index all go through it");
        String panelChanged=method(drawer,"void panelChanged(boolean otherResults){");
        check(panelChanged.contains("emptyMessage(")&&!panelChanged.contains("applyFilter")&&method(drawer,"void applyFilter(String q){").contains("emptyMessage(query,otherResults,calculated);"),"only the empty grid's message follows");

        // Findings 10, 12, 14 and 15: icons after a pause or a failure, keyboard focus on the chips, TalkBack's summary.
        check(method(panel,"void resumed(){").contains("activity.shortcuts.resumeIcons();")&&shown.contains("activity.shortcuts.resumeIcons();")&&update.contains("{checkActions();activity.shortcuts.resumeIcons();}"),"icons left waiting by a pause are drawn on resume, when the Drawer shows and when the panel does");
        String resume=method(cache,"void resumeIcons(){");
        check(resume.contains("if(view.isShown()&&!failed.contains(key)&&!drawing.contains(key))ready.add(key);")&&method(cache,"private void draw(final String key){").contains("activity.mainHandler.postDelayed(retryIcons,ICON_RETRY_MS);"),"rows on screen draw again; a draw refused by full threads is retried");
        String done=method(cache,"private void iconDone(String key,Bitmap bitmap,boolean drawn,boolean threw){");
        check(done.contains("if(threw)failed.add(key);else if(bitmap!=null)icons.put(key,bitmap);else noIcon.add(key);")&&method(cache,"private void loaded(").contains("if(ok)failed.clear();")&&method(cache,"private void loaded(").contains("if(ok&&!cancelled)resumeIcons();"),"a failed draw is retried at the next load; only a missing icon stays the bolt");
        check(searching.contains("return field.hasFocus()||p.hasFocus()||"),"focus on a view in the panel is still the search's");
        check(build.contains("activity.search.setOnFocusChangeListener((v,focused)->activity.drawerSearch.focusChanged());")&&method(panel,"void focusChanged(){").contains("activity.mainHandler.post(focusUpdate);"),"the panel follows the focus once it has moved");
        String chipViews=method(panel,"private void fillRecent(List<String> recent){");
        check(chipViews.contains("chip.setOnFocusChangeListener(searchFocus);")&&panelBuild.contains("hapus.setOnFocusChangeListener(searchFocus);"),"focus leaving the chips hides them again");
        check(method(panel,"private void fill(String entry){").contains("if(!field.hasFocus())field.requestFocus();")&&method(panel,"private void forget(String entry,View chip){").contains("if(keyboard)focusRecent();"),"a chip pressed or removed from the keyboard leaves the focus in the search");
        check(chipViews.contains("chip.setAccessibilityDelegate(REMOVABLE);")&&panel.contains("new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK,\"Hapus dari riwayat\")"),"TalkBack names the long press");
        String announce=method(panel,"private void announce(String summary){"),speak=method(panel,"private void speak(){");
        check(panel.contains("static final long ANNOUNCE_MS=800;")&&announce.contains("activity.mainHandler.removeCallbacks(speak);")&&announce.contains("activity.mainHandler.postDelayed(speak,ANNOUNCE_MS);"),"the summary waits for the results to stop changing");
        check(speak.contains("gap.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);")&&speak.contains("gap.setContentDescription(summary);")&&!panel.contains("announceForAccessibility")&&!panel.contains("LIVE_REGION_ASSERTIVE"),"a polite live region, never an interruption");
        check(update.contains("summary=SearchResults.announcement(Calculator.evaluate(activity.lastQuery),activity.filtered.size(),shortcuts.size(),settings.size());")&&update.contains("announce(summary);"),"what shows is what is said");
        check(method(panel,"private void quiet(){").contains("gap.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);"),"outside a search the gap is a plain gap again");

        // Search history: recorded only after an action from the search succeeded, never while typing or for a calculator copy.
        String record=method(panel,"private void record(String query,String app,String shortcut){");
        check(record.contains("if(!activity.recordSearches)return;")&&record.contains("if(history.record(query,app,shortcut)){dropUndo();save();}"),"recorded while Simpan riwayat pencarian is on");
        // Finding 8: each record comes after the start returned, with the query of the moment the action began.
        check(ordered(start,"String query=activity.lastQuery;","service.startShortcut(","catch(RuntimeException ex)","return;}","record(query,e.appKey,e.key);"),"a shortcut records after it started, with its app and its key");
        String chipStart=method(panel,"private void start(String key,Intent intent,String failure){");
        check(ordered(chipStart,"String query=activity.lastQuery;","activity.startActivity(intent);","return;}","record(query,null,null);"),"a chip records after its app started");
        String opened=method(panel,"private void openSetting(SettingsIndex.Entry s){");
        check(ordered(opened,"String query=activity.lastQuery;","activity.settingsScreen.openFromDrawer(s);","if(activity.settingsOpen)record(query,null,null);"),"a settings result records once its page shows");
        String enter=method(panel,"boolean enter(KeyEvent event){");
        check(enter.contains("if(activity.launch(app))recordApp(query,app);")&&enter.contains("SearchResults.enter(query,activity.filtered.size(),shortcuts.size(),settings.size())"),"the search key records an app that started");
        String clicks=build.substring(build.indexOf("activity.grid.setOnItemClickListener("),build.indexOf("activity.grid.setHapticFeedbackEnabled(false);"));
        check(clicks.contains("if(activity.launch(app,view))activity.drawerSearch.recordApp(query,app);")&&!clicks.contains("openDrawerFolder(activity.folderTiles.get(pos).id,view);activity.drawerSearch"),"a grid tap records an app that started; folder tiles show only without a query");
        check(method(main,"boolean launch(App a,View source){").contains("return false;}")&&method(main,"boolean launch(App a,View source){").contains("return true;")&&main.contains("boolean launch(App a){return launch(a,null);}"),"launch says whether the start was taken");
        check(actions.contains("dismissThen(()->{String query=activity.lastQuery;if(activity.launch(a))activity.drawerSearch.recordApp(query,a);})"),"Buka in the app's sheet records over the Drawer's search");
        String sheetShortcut=method(actions,"private void startSheetShortcut(LauncherApps service,App a,String id){");
        check(ordered(sheetShortcut,"String query=activity.lastQuery;","service.startShortcut(","return;}","activity.drawerSearch.recordSheetShortcut(query,a,id);")&&count(actions,"startSheetShortcut\\(service,a,")==2,"the sheet's shortcuts and its full list record after they started");
        check(method(panel,"void recordApp(String query,App app){").contains("activity.drawer&&!activity.settingsOpen")&&method(panel,"void recordSheetShortcut(String query,App app,String id){").contains("!activity.drawer||activity.settingsOpen"),"only over the Drawer: a sheet on Home records nothing");
        String watcher=build.substring(build.indexOf("activity.search.addTextChangedListener("),build.indexOf("activity.search.setOnEditorActionListener("));
        check(!watcher.contains("record")&&!method(drawer,"private void copyCalculation(){").contains("record"),"typing and a calculator copy record nothing");
        check(count(panel,"(?<![\\w.])record\\(query,")==5&&count(panel,"(?<![\\w.])record\\(")==6,"record() in DrawerSearch: recordApp, recordSheetShortcut, a shortcut, a setting, a chip, and its declaration");
        String recent=method(panel,"private boolean showRecent(){"),chips=method(panel,"private void fillRecent(List<String> recent){");
        check(recent.contains("if(!activity.recordSearches)return false;")&&recent.contains("if(history.isEmpty())return false;")&&recent.contains("history.recent(SearchHistory.SHOWN)"),"the switch hides the chips; five at most");
        check(chips.contains("chip(entry,R.drawable.ic_clock,()->fill(entry))")&&chips.contains("longPress(chip,v->{forget(entry,v);return true;});")&&chips.contains("SearchResults.historyDescription(entry)"),"clock chips fill the query, a long press removes one");
        check(panel.contains("sectionHeader(\"Pencarian terakhir\",\"Hapus\",this::clearFromPanel)"),"Pencarian terakhir with a small Hapus");
        check(BackupRules.type("search_history")==0&&BackupRules.type("record_searches")=='b',"the history never goes into a backup; the switch does, like record_history");
        // Finding 3: the switch starts as Catat aplikasi yang dibuka is set, and that start is saved.
        check(main.contains("recordSearches=prefs.getBoolean(\"record_searches\",recordHistory);drawerSearch.loadHistory();")&&main.indexOf("recordHistory=prefs.getBoolean(\"record_history\",true);")<main.indexOf("recordSearches=prefs.getBoolean(\"record_searches\",recordHistory);"),"record_searches defaults to record_history, read first");
        String load=method(panel,"void loadHistory(){");
        check(load.contains("if(!prefs.contains(\"record_searches\"))edit=prefs.edit().putBoolean(\"record_searches\",activity.recordSearches);"),"an absent switch is saved as read");
        // Finding 5: off deletes, after a confirmation; a restore that turns it off deletes too, so nothing comes back.
        check(load.contains("if(activity.recordSearches){")&&load.contains("history.load(text);")&&load.contains("}else if(prefs.contains(SearchHistory.PREF))edit=(edit==null?prefs.edit():edit).remove(SearchHistory.PREF);"),"read only while on; kept while off it is deleted");
        String data=settings.substring(settings.indexOf("LinearLayout data=settingsCard(body,\"DATA LOKAL\");"),settings.indexOf("}else if(activity.settingsPage==6){"));
        check(data.contains("toggle(\"Simpan riwayat pencarian\",activity.recordSearches,(b,v)->{"),"the switch in Aplikasi & data, DATA LOKAL");
        check(ordered(data,"if(v==activity.recordSearches)return;","if(v||!activity.drawerSearch.stored()){activity.recordSearches=v;","b.setChecked(true);","dialog().setTitle(\"Hapus riwayat pencarian yang tersimpan?\")",".setNegativeButton(\"Batal\",null)","activity.recordSearches=false;activity.drawerSearch.forgetAll();","activity.prefs.edit().putBoolean(\"record_searches\",false).remove(SearchHistory.PREF).apply();"),"off asks first; Batal keeps the switch on; Hapus turns it off and deletes");
        check(data.contains("settingRow(data,\"Hapus riwayat\",\"Aplikasi dan pencarian yang dicatat Dot\",")&&data.contains("activity.drawerSearch.forgetAll();activity.prefs.edit().remove(\"recent\").remove(SearchHistory.PREF).apply();"),"Hapus riwayat clears the searches too");
        // Finding 4: a hidden or uninstalled app takes its searches with it.
        check(actions.contains("activity.gridHome.forgetApp(a.key());activity.drawerSearch.forgetApp(a.key());"),"hiding an app forgets its searches");
        check(catalog.contains("activity.gridHome.removePackage(pkg);activity.drawerSearch.forgetPackage(pkg,-1);")&&catalog.contains("public void onPackageRemoved(String p,UserHandle u){onProfilePackageChange(p,u);profilePackageRemoved(p,u);}")&&method(catalog,"private void profilePackageRemoved(String pkg,UserHandle user){").contains("activity.drawerSearch.forgetPackage(pkg,serial);"),"an uninstall in any profile forgets its searches");
        check(recent.contains("if(history.forget(this::gone))save();")&&method(panel,"private boolean gone(String app){").contains("activity.hidden.contains(app)")&&method(panel,"private boolean gone(String app){").contains("!ProfileKey.additional(app)&&activity.find(app)==null"),"Pencarian terakhir drops what is hidden or gone before it shows");
        check(method(panel,"private void forget(Predicate<String> gone){").contains("if(undo!=null)undo.forget(gone);"),"an undo of Hapus cannot bring a hidden app's search back");
        // Finding 11: Hapus clears at once and offers Urungkan for four seconds in place of the chips; no dialog, no focus taken.
        String clear=method(panel,"private void clearFromPanel(){");
        check(panel.contains("static final long UNDO_MS=4000;")&&ordered(clear,"undo=history.copy();history.clear();save();","activity.mainHandler.postDelayed(undoEnd,UNDO_MS);","update();")&&!clear.contains("dialog(")&&!clear.contains("toast("),"Hapus clears and waits UNDO_MS for Urungkan");
        check(clear.contains("boolean keyboard=hapus!=null&&hapus.isFocused();")&&clear.contains("if(keyboard&&undoAction!=null"),"only a keyboard's focus moves on to Urungkan");
        check(method(panel,"private void restoreHistory(){").contains("history.set(kept);save();")&&panelBuild.contains("press(undoAction,R_PILL,this::restoreHistory);")&&panelBuild.contains("text(\"Urungkan\",13,accent(),true)")&&panelBuild.contains("undoAction.setOnFocusChangeListener(searchFocus);"),"Urungkan brings the searches back");
        check(update.contains("show(recentStrip,!undoing);show(undoRow,undoing);")&&update.contains("String said=recent&&undoing?\"Riwayat dihapus\":\"\";")&&panelBuild.contains("undoLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);")&&panelBuild.contains("text(\"·\",14,MUTE,true)"),"Riwayat dihapus · Urungkan in place of the chips, read politely");
        check(method(panel,"private void endUndo(){").contains("undo=null;")&&method(panel,"private void endUndo(){").contains("update();"),"after four seconds the deletion stays");

        // The search key: the first app, shortcut or setting; never the web.
        check(enter.contains("default:hideKeyboard();")&&!enter.contains("searchWeb")&&!enter.contains("searchPlay")&&!enter.contains("start("),"the search key never searches the web");
        check(build.contains("activity.search.setOnEditorActionListener((v,id,event)->activity.drawerSearch.enter(event));"),"the field's search key");

        // A settings result: its page opens through SettingsScreen's own path; Back from it goes to the Drawer.
        check(method(settings,"void openFromDrawer(SettingsIndex.Entry result){").contains("openResult(result);"),"the existing open-and-outline path");
        // Finding 6: the Drawer's query comes back with its results.
        String fromDrawer=method(settings,"void openFromDrawer(SettingsIndex.Entry result){"),back=method(settings,"void backSettings(){");
        check(ordered(fromDrawer,"String drawn=activity.lastQuery;","drawerQuery=drawn==null?\"\":drawn;","openResult(result);"),"the query is kept before the page shows");
        check(ordered(back,"if(drawerResult){","String back=drawerQuery;","activity.drawerScreen.showDrawer(false);activity.drawerScreen.restoreQuery(back);return;"),"Back from that page shows the Drawer, then its query");
        String restore=method(drawer,"void restoreQuery(String query){");
        check(restore.contains("activity.searchShell.getVisibility()!=View.VISIBLE)return;")&&restore.contains("field.setText(query);"),"a hidden search bar never gets a hidden query");
        check(method(settings,"void closed(){").contains("drawerResult=false;drawerQuery=\"\";")&&method(settings,"void showOptions(){").contains("drawerResult=false;drawerQuery=\"\";"),"leaving Settings, or opening it, forgets it");
        check(main.contains("BackProgress.target(startupFailed,activeDockDrag!=null,settingsOpen,settingsScreen.backPage(),settingsFromDrawer,"),"Back's target follows it");
        check(BackProgress.target(false,false,true,0,true,false,false,false,()->true)==BackProgress.SETTINGS_TO_DRAWER&&BackProgress.target(false,false,true,3,true,false,false,false,()->true)==BackProgress.SETTINGS_PAGE,"page 0 from the Drawer goes to the Drawer, a page otherwise to the hub");
        check(method(panel,"private List<SettingsIndex.Entry> settingsFor(String query){").indexOf("if(!SettingsIndex.ready())")<method(panel,"private List<SettingsIndex.Entry> settingsFor(String query){").indexOf("SettingsIndex.quick("),"the index is never built on the main thread");
        System.out.println("DrawerSearch: "+n+" checks passed");
    }
}
