package id.dot.launcher;

import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.SystemClock;
import android.os.UserManager;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Predicate;

/**
 * The Drawer's results panel, between the app grid and the search bar. For a query it shows app shortcuts and Dot
 * settings in a part that scrolls, and under it the Cari di web and Play Store chips; for an empty query in a focused
 * field, Pencarian terakhir. It is GONE otherwise and whenever it has nothing to show, so the idle Drawer looks as
 * before, and nothing loads until the search is used (searching). SearchResults decides what shows, ShortcutCache
 * holds the shortcuts and SearchHistory the queries. Dot itself sends nothing anywhere: a query leaves the phone only
 * through a chip the user taps.
 */
final class DrawerSearch extends Ui {
    DrawerSearch(MainActivity activity){super(activity);}
    /** How long the results stay the same before TalkBack hears them, so typing is never talked over. */
    static final long ANNOUNCE_MS=800;
    /** How long Urungkan stays after Hapus in Pencarian terakhir. */
    static final long UNDO_MS=4000;

    /** The recent searches (pref search_history), read at the activity's start. */
    final SearchHistory history=new SearchHistory();
    private Panel panel;private Rows scroll;private LinearLayout rows,recentBox,recentHead,recentChips,undoRow;
    private HorizontalScrollView recentStrip,actions;private TextView web,play,undoLabel,undoAction;
    /** The chips Pencarian terakhir shows now. */
    private List<String> recentShown=Collections.emptyList();
    /** What the rows show now (keys and labels), so a keystroke that keeps the same results rebuilds nothing. */
    private String shown="";
    /** The shortcut and settings rows shown, in order; the search key opens the first. */
    private final ArrayList<ShortcutCache.Entry> shortcuts=new ArrayList<>();
    private final ArrayList<SettingsIndex.Entry> settings=new ArrayList<>();
    private final ArrayList<View> shortcutRows=new ArrayList<>();
    /**
     * Whether an activity answers each chip: checked off the main thread when a search starts, again after a package
     * change, and after a failed check the next time the panel shows. checking: a check is under way.
     */
    private boolean actionsChecked,checking,webFound,playFound;private int actionsRequest;
    /** A settings query came before the index was ready; it shows once the index is. */
    private boolean indexAsked;
    /** SettingsScreen's ON_ bits, read with the first settings query of a search, so typing reads no preferences; -1 until then. */
    private int on=-1;
    /** The last update() found the search in use (searching()); a change to true starts a search. */
    private boolean active;
    /** After Hapus: the history as it was, while Urungkan shows; null otherwise. */
    private SearchHistory undo;
    /** The summary waiting for ANNOUNCE_MS of quiet, and the one TalkBack heard last in this search. */
    private String pending,announced;
    private final Runnable focusUpdate=this::update,speak=this::speak,undoEnd=this::endUndo;
    /** Focus moving to, between or away from the recent chips, Hapus and Urungkan: the panel follows once it has moved. */
    private final View.OnFocusChangeListener searchFocus=(v,focused)->focusChanged();
    /** Recent chips: TalkBack names the long press Hapus dari riwayat, which is what it does. */
    private static final View.AccessibilityDelegate REMOVABLE=new View.AccessibilityDelegate(){
        @Override public void onInitializeAccessibilityNodeInfo(View host,AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(host,info);
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK,"Hapus dari riwayat"));
        }
    };

    /**
     * The panel: the rows (or Pencarian terakhir) in the part that scrolls, then the chips, which stay in view under it.
     * Its heights follow SearchResults.panel: the rows within CAP of the space between the Drawer's header and its search
     * bar, and the whole panel leaving the grid one row of tiles at least, with the keyboard up too.
     */
    private static final class Panel extends LinearLayout {
        private final View header,chips;private final Rows rows;private final int bar,gridRow;
        Panel(Context context,View header,int bar,int gridRow,Rows rows,View chips){
            super(context);setOrientation(VERTICAL);this.header=header;this.bar=bar;this.gridRow=gridRow;this.rows=rows;this.chips=chips;
        }
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            if(MeasureSpec.getMode(heightSpec)!=MeasureSpec.UNSPECIFIED&&getParent() instanceof LinearLayout){
                // After the weighted grid, LinearLayout offers each later child the whole height: the views above are
                // measured by now, and those below have heights of their own.
                int size=MeasureSpec.getSize(heightSpec),others=others(),chipsHeight=0;
                if(chips.getVisibility()!=GONE){
                    measureChildWithMargins(chips,widthSpec,0,MeasureSpec.makeMeasureSpec(Math.max(0,size-others-gridRow),MeasureSpec.AT_MOST),0);
                    LayoutParams lp=(LayoutParams)chips.getLayoutParams();chipsHeight=chips.getMeasuredHeight()+lp.topMargin+lp.bottomMargin;
                }
                int[] heights=SearchResults.panel(size,header.getMeasuredHeight(),bar,others,gridRow,chipsHeight);
                rows.max=heights[0];
                heightSpec=MeasureSpec.makeMeasureSpec(heights[1],MeasureSpec.AT_MOST);
            }
            super.onMeasure(widthSpec,heightSpec);
        }
        /** Every other part of the Drawer but the weighted grid, with its margins. */
        private int others(){
            ViewGroup parent=(ViewGroup)getParent();int sum=0;
            for(int i=0;i<parent.getChildCount();i++){
                View v=parent.getChildAt(i);
                if(v==this||v.getVisibility()==GONE||!(v.getLayoutParams() instanceof LinearLayout.LayoutParams))continue;
                LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();
                if(lp.weight>0)continue;
                sum+=(lp.height>=0?lp.height:v.getMeasuredHeight())+lp.topMargin+lp.bottomMargin;
            }
            return sum;
        }
    }
    /** The panel's part that scrolls, at most max pixels tall (Panel sets it). */
    private static final class Rows extends ScrollView {
        int max=Integer.MAX_VALUE;
        Rows(Context context){super(context);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            if(max!=Integer.MAX_VALUE){
                int size=MeasureSpec.getMode(heightSpec)==MeasureSpec.UNSPECIFIED?max:Math.min(max,MeasureSpec.getSize(heightSpec));
                heightSpec=MeasureSpec.makeMeasureSpec(Math.max(0,size),MeasureSpec.AT_MOST);
            }
            super.onMeasure(widthSpec,heightSpec);
        }
    }

    /** Adds the panel to the Drawer being built, right after the app grid. It starts GONE. */
    void build(View header){
        invalidate();
        LinearLayout body=vertical();
        rows=vertical();rows.setBackground(rounded(card(),R_MD));rows.setPadding(dp(SPACE_XS),dp(SPACE_XS),dp(SPACE_XS),dp(SPACE_XS));rows.setVisibility(View.GONE);
        body.addView(rows,lp(MATCH,WRAP));
        recentBox=vertical();
        recentHead=sectionHeader("Pencarian terakhir","Hapus",this::clearFromPanel);
        View hapus=recentHead.getChildAt(1);hapus.setContentDescription("Hapus riwayat pencarian");hapus.setOnFocusChangeListener(searchFocus);
        recentBox.addView(recentHead,lp(MATCH,WRAP));
        recentChips=horizontal();
        recentStrip=new HorizontalScrollView(activity);recentStrip.setHorizontalScrollBarEnabled(false);recentStrip.addView(recentChips,new FrameLayout.LayoutParams(WRAP,WRAP));
        recentBox.addView(recentStrip,lp(MATCH,WRAP));
        // After Hapus, in place of the chips: Riwayat dihapus · Urungkan. The label is a polite live region.
        undoRow=horizontal();undoRow.setMinimumHeight(dp(48));undoRow.setVisibility(View.GONE);
        undoLabel=text("",14,MUTE,true);undoLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);undoRow.addView(undoLabel,lp(WRAP,WRAP));
        TextView dot=text("·",14,MUTE,true);dot.setPadding(dp(SPACE_S),0,0,0);dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);undoRow.addView(dot,lp(WRAP,WRAP));
        undoAction=text("Urungkan",13,accent(),true);undoAction.setGravity(Gravity.CENTER);undoAction.setPadding(dp(SPACE_S),0,dp(SPACE_M),0);
        undoAction.setContentDescription("Urungkan hapus riwayat pencarian");press(undoAction,R_PILL,this::restoreHistory);undoAction.setOnFocusChangeListener(searchFocus);
        undoRow.addView(undoAction,lp(WRAP,48));
        recentBox.addView(undoRow,lp(MATCH,WRAP));recentBox.setVisibility(View.GONE);
        body.addView(recentBox,lp(MATCH,WRAP));
        Rows s=new Rows(activity);s.setVerticalScrollBarEnabled(false);s.addView(body,new FrameLayout.LayoutParams(MATCH,WRAP));s.setVisibility(View.GONE);
        LinearLayout chips=horizontal();
        web=chip("Cari di web",R.drawable.ic_search,this::searchWeb);play=chip("Play Store",R.drawable.ic_apps,this::searchPlay);
        LinearLayout.LayoutParams first=lp(WRAP,WRAP);first.rightMargin=dp(SPACE_S);chips.addView(web,first);chips.addView(play,lp(WRAP,WRAP));
        actions=new HorizontalScrollView(activity);actions.setHorizontalScrollBarEnabled(false);actions.addView(chips,new FrameLayout.LayoutParams(WRAP,WRAP));actions.setVisibility(View.GONE);
        // The grid keeps one row of tiles under the panel: a tile and the grid's own padding.
        int gridRow=activity.appIcons.tileHeight(false)+(activity.grid==null?0:activity.grid.getPaddingTop()+activity.grid.getPaddingBottom());
        // The search bar is 52 dp (DrawerScreen).
        Panel p=new Panel(activity,header,dp(52),gridRow,s,actions);p.setVisibility(View.GONE);
        p.addView(s,lp(MATCH,WRAP));p.addView(actions,lp(MATCH,WRAP));
        LinearLayout.LayoutParams params=lp(MATCH,WRAP);params.topMargin=dp(SPACE_XS);activity.screen.addView(p,params);
        scroll=s;panel=p;
    }
    /** The Drawer was dropped (MainActivity.invalidateDrawer): its panel goes with it, and an undo of Hapus with it. */
    void invalidate(){
        panel=null;scroll=null;rows=null;recentBox=null;recentHead=null;recentStrip=null;recentChips=null;undoRow=null;undoLabel=null;undoAction=null;actions=null;web=null;play=null;
        shown="";recentShown=Collections.emptyList();shortcuts.clear();settings.clear();shortcutRows.clear();active=false;undo=null;pending=null;announced=null;
        activity.mainHandler.removeCallbacks(focusUpdate);activity.mainHandler.removeCallbacks(speak);activity.mainHandler.removeCallbacks(undoEnd);
    }
    /** The Drawer shows (not a prebuild): the panel follows the field; icons left waiting by a pause are drawn. */
    void shown(){
        if(activity.prebuilding)return;
        update();
        activity.shortcuts.resumeIcons();
    }
    /** onResume: a search still showing starts again (what changed meanwhile loads), and waiting icons are drawn. */
    void resumed(){
        if(panel!=null&&activity.drawer&&!activity.settingsOpen){active=false;update();}
        activity.shortcuts.resumeIcons();
    }
    /** The field's focus changed: the panel follows once the focus has moved, so focus going to a recent chip keeps it. */
    void focusChanged(){activity.mainHandler.removeCallbacks(focusUpdate);activity.mainHandler.post(focusUpdate);}
    /**
     * Whether the Drawer's search is in use: the Drawer shows with its search bar, and the field (or a view in the panel)
     * has the focus or the field holds a query. Shortcut loads and reloads, the chips' check and TalkBack's summary happen
     * only then; the idle Drawer, Home and Settings start none of them.
     */
    boolean searching(){
        Panel p=panel;EditText field=activity.search;
        if(p==null||field==null||activity.searchShell==null||activity.searchShell.getVisibility()!=View.VISIBLE||!showing())return false;
        return field.hasFocus()||p.hasFocus()||!new SearchIndex.Query(activity.lastQuery).empty();
    }
    private boolean showing(){return activity.drawer&&!activity.settingsOpen&&!activity.prebuilding&&activity.visible&&!activity.isDestroyed();}
    /** Shortcuts were loaded or dropped. */
    void shortcutsChanged(){refreshPanel();}
    /** A package was added, changed or removed: the chips are checked again, at once if a check was under way. */
    void packagesChanged(){
        boolean underWay=checking;
        actionsChecked=false;checking=false;actionsRequest++;
        if(underWay&&searching())checkActions();
    }
    /**
     * Something the panel shows arrived off the main thread (shortcuts, the chips' check, the settings index): only the
     * panel and the empty grid's message follow, and only while a query's results show. The app list is not filtered again.
     */
    private void refreshPanel(){
        if(panel==null||activity.isDestroyed()||!searching()||new SearchIndex.Query(activity.lastQuery).empty())return;
        activity.drawerScreen.panelChanged(update());
    }

    /**
     * Shows what the field and the query call for; true when shortcut or settings rows show. DrawerScreen.applyFilter calls
     * it for every query, after the apps are ranked, and focus changes after the focus has moved.
     */
    boolean update(){
        shortcuts.clear();settings.clear();
        Panel p=panel;EditText field=activity.search;
        if(p==null||rows==null){setActive(false);return false;}
        boolean bar=field!=null&&activity.searchShell!=null&&activity.searchShell.getVisibility()==View.VISIBLE;
        SearchIndex.Query query=new SearchIndex.Query(activity.lastQuery);
        // A keyboard's focus on a recent chip, Hapus or Urungkan still belongs to the search.
        boolean focused=bar&&(field.hasFocus()||p.hasFocus());
        setActive(bar&&showing()&&(focused||!query.empty()));
        if(!bar){hide(p);announce(null);return false;}
        boolean before=p.getVisibility()==View.VISIBLE,any=false;String summary=null;
        if(query.empty()){
            // An empty query in a focused field: Pencarian terakhir, if there is any, or Urungkan after Hapus.
            boolean undoing=undo!=null,recent=focused&&(undoing||showRecent());
            View hapus=recentHead.getChildAt(1);int want=undoing?View.INVISIBLE:View.VISIBLE;if(hapus.getVisibility()!=want)hapus.setVisibility(want);
            show(rows,false);show(actions,false);show(recentStrip,!undoing);show(undoRow,undoing);show(recentBox,recent);show(scroll,recent);show(p,recent);
            // A live region speaks only while it shows: its text comes after.
            String said=recent&&undoing?"Riwayat dihapus":"";if(!said.contentEquals(undoLabel.getText()))undoLabel.setText(said);
        }else{
            show(recentBox,false);
            App top=activity.filtered.isEmpty()?null:activity.filtered.get(0);
            List<ShortcutCache.Entry> found=SearchResults.shortcuts(query,activity.shortcuts.entries(),activity.hidden,new ArrayList<>(activity.recent),top==null?null:top.key(),top==null?-1:top.searchable.score(query));
            List<SettingsIndex.Entry> matched=settingsFor(activity.lastQuery);
            int[] count=SearchResults.rows(found.size(),matched.size(),activity.filtered.size(),activity.columns);
            shortcuts.addAll(found.subList(0,count[0]));settings.addAll(matched.subList(0,count[1]));
            StringBuilder signature=new StringBuilder();
            for(ShortcutCache.Entry e:shortcuts){App app=activity.find(e.appKey);signature.append(e.iconKey).append(':').append(e.label).append(':').append(app==null?"":app.label).append('|');}
            for(SettingsIndex.Entry s:settings)signature.append(s.page).append('/').append(s.title).append('|');
            if(!signature.toString().equals(shown)){shown=signature.toString();fillRows();scroll.scrollTo(0,0);}
            any=!shortcuts.isEmpty()||!settings.isEmpty();boolean chips=webFound||playFound;
            if(chips){
                show(web,webFound);show(play,playFound);
                web.setContentDescription(SearchResults.webDescription(activity.lastQuery));play.setContentDescription(SearchResults.playDescription(activity.lastQuery));
                // The chips sit SPACE_S under the rows, or at the panel's top.
                LinearLayout.LayoutParams params=(LinearLayout.LayoutParams)actions.getLayoutParams();int margin=any?dp(SPACE_S):0;
                if(params.topMargin!=margin){params.topMargin=margin;actions.setLayoutParams(params);}
            }
            show(rows,any);show(scroll,any);show(actions,chips);show(p,any||chips);
            if(active)summary=SearchResults.announcement(Calculator.evaluate(activity.lastQuery),activity.filtered.size(),shortcuts.size(),settings.size());
        }
        // The panel shows again: a check of the chips that failed is tried again, and icons its rows wait for are drawn.
        if(active&&!before&&p.getVisibility()==View.VISIBLE){checkActions();activity.shortcuts.resumeIcons();}
        announce(summary);
        return any;
    }
    /** A search starts: SettingsScreen's ON_ bits are read again when needed, the shortcuts load if they have to, the chips are checked. */
    private void setActive(boolean now){
        if(now==active)return;
        active=now;
        if(!now)return;
        on=-1;
        activity.shortcuts.activate();
        checkActions();
    }
    /** Pencarian terakhir's chips, newest first, while recording is on; false when there is none. */
    private boolean showRecent(){
        if(!activity.recordSearches)return false;
        // A search that led to an app hidden or uninstalled since goes now.
        if(history.forget(this::gone))save();
        if(history.isEmpty())return false;
        List<String> recent=history.recent(SearchHistory.SHOWN);
        if(!recent.equals(recentShown)){recentShown=recent;fillRecent(recent);}
        return true;
    }
    /**
     * Whether a recent search's app is gone: hidden, or an app of this profile missing from the loaded catalog. Another
     * profile's app may be missing only while its profile is paused; its uninstall comes through AppCatalog.
     */
    private boolean gone(String app){
        if(activity.hidden.contains(app))return true;
        return activity.appsLoaded&&!activity.apps.isEmpty()&&!ProfileKey.additional(app)&&activity.find(app)==null;
    }
    /**
     * A tap fills the query in; a long press removes that search (Ui.longPress, so Getaran sentuh covers it). The chips
     * take a keyboard's or D-pad's focus; a touch leaves the focus in the field.
     */
    private void fillRecent(List<String> recent){
        recentChips.removeAllViews();
        for(int i=0;i<recent.size();i++){
            final String entry=recent.get(i);
            TextView chip=chip(entry,R.drawable.ic_clock,()->fill(entry));chip.setContentDescription(SearchResults.historyDescription(entry));
            chip.setAccessibilityDelegate(REMOVABLE);chip.setOnFocusChangeListener(searchFocus);
            longPress(chip,v->{forget(entry,v);return true;});
            LinearLayout.LayoutParams params=lp(WRAP,WRAP);if(i<recent.size()-1)params.rightMargin=dp(SPACE_S);recentChips.addView(chip,params);
        }
    }
    /** Fills the query in; a keyboard's focus on the chip goes back to the field. */
    private void fill(String entry){
        EditText field=activity.search;if(field==null)return;
        if(!field.hasFocus())field.requestFocus();
        field.setText(entry);field.setSelection(field.length());
    }
    private void forget(String entry,View chip){
        boolean keyboard=chip.isFocused();
        if(history.remove(entry))save();
        update();
        // The chip is gone: a keyboard's focus goes to the first chip left, else back to the field.
        if(keyboard)focusRecent();
    }
    /** Hapus: the searches go at once, and for UNDO_MS Urungkan brings them back. */
    private void clearFromPanel(){
        if(history.isEmpty())return;
        View hapus=recentHead==null?null:recentHead.getChildAt(1);boolean keyboard=hapus!=null&&hapus.isFocused();
        undo=history.copy();history.clear();save();
        activity.mainHandler.removeCallbacks(undoEnd);activity.mainHandler.postDelayed(undoEnd,UNDO_MS);
        update();
        // A keyboard's focus goes on to Urungkan; a touch leaves the focus, and the keyboard, with the search field.
        if(keyboard&&undoAction!=null&&undoRow.getVisibility()==View.VISIBLE)undoAction.requestFocus();
    }
    /** Urungkan: the searches Hapus removed come back. */
    private void restoreHistory(){
        SearchHistory kept=undo;if(kept==null)return;
        boolean keyboard=undoAction!=null&&undoAction.isFocused();
        undo=null;activity.mainHandler.removeCallbacks(undoEnd);
        history.set(kept);save();recentShown=Collections.emptyList();
        update();
        if(keyboard)focusRecent();
    }
    /** UNDO_MS after Hapus: the deletion stays. */
    private void endUndo(){
        if(undo==null)return;
        boolean keyboard=undoAction!=null&&undoAction.isFocused();
        undo=null;
        update();
        if(keyboard)focusRecent();
    }
    /** A keyboard's focus after a chip or Urungkan went: the first recent chip, else the field. */
    private void focusRecent(){
        View next=recentChips!=null&&recentChips.getChildCount()>0&&recentStrip.getVisibility()==View.VISIBLE&&recentBox.getVisibility()==View.VISIBLE?recentChips.getChildAt(0):activity.search;
        if(next!=null)next.requestFocus();
    }
    /**
     * At the activity's start, after MainActivity read record_searches (absent: as Catat aplikasi yang dibuka is set). An
     * absent switch is saved as read, so it never follows that switch later. The history is read while recording is on;
     * one kept while it is off (a restore turned it off) is deleted, so turning it on again brings no old search back.
     */
    void loadHistory(){
        SharedPreferences prefs=activity.prefs;SharedPreferences.Editor edit=null;
        if(!prefs.contains("record_searches"))edit=prefs.edit().putBoolean("record_searches",activity.recordSearches);
        if(activity.recordSearches){
            // A broken or mistyped pref is an empty history.
            String text;try{text=prefs.getString(SearchHistory.PREF,null);}catch(ClassCastException wrongType){text=null;}
            history.load(text);
        }else if(prefs.contains(SearchHistory.PREF))edit=(edit==null?prefs.edit():edit).remove(SearchHistory.PREF);
        if(edit!=null)edit.apply();
    }
    /** An app opened while the Drawer showed this query (the grid, the search key or the app's sheet), once it started. */
    void recordApp(String query,App app){if(app!=null&&activity.drawer&&!activity.settingsOpen)record(query,app.key(),null);}
    /** A shortcut started from an app's sheet over the Drawer's query (AppActions), once it started. */
    void recordSheetShortcut(String query,App app,String id){
        if(app==null||!activity.drawer||activity.settingsOpen||!activity.recordSearches)return;
        long serial=-1;
        try{UserManager users=activity.getSystemService(UserManager.class);if(users!=null)serial=users.getSerialNumberForUser(app.user);}catch(RuntimeException unavailable){serial=-1;}
        record(query,app.key(),serial<0?null:ShortcutCache.key(serial,app.component.getPackageName(),id));
    }
    /**
     * The query led to an action that succeeded (an app opened, a shortcut started, a settings page opened, a chip's app
     * started): it is recorded with its target, unless Simpan riwayat pencarian is off. Typing and a calculator copy
     * record nothing. A new search after Hapus keeps the deletion.
     */
    private void record(String query,String app,String shortcut){
        if(!activity.recordSearches)return;
        if(history.record(query,app,shortcut)){dropUndo();save();}
    }
    private void dropUndo(){if(undo!=null){undo=null;activity.mainHandler.removeCallbacks(undoEnd);}}
    private void save(){activity.prefs.edit().putString(SearchHistory.PREF,history.format()).apply();}
    /** An app was hidden: the searches that opened it, or one of its shortcuts, go. */
    void forgetApp(String key){forget(app->app.equals(key));}
    /** A package was uninstalled from the profile with this user serial (below 0: the current one): its searches go. */
    void forgetPackage(String pkg,long serial){forget(app->SearchHistory.inPackage(app,pkg,serial));}
    private void forget(Predicate<String> gone){
        if(undo!=null)undo.forget(gone);
        if(history.forget(gone))save();
    }
    /** Hapus riwayat or Simpan riwayat pencarian turned off: every search goes, Urungkan too; the caller removes the pref. */
    void forgetAll(){history.clear();dropUndo();}
    /** Whether any search is kept, Urungkan's included. */
    boolean stored(){return !history.isEmpty()||undo!=null;}
    /**
     * The keyboard's search key: the first app, else the first shortcut, else the first setting shown; else the keyboard
     * goes. Never a web search.
     */
    boolean enter(KeyEvent event){
        // A hardware Enter calls the listener on its down and on its up: one action.
        if(event!=null&&event.getAction()!=KeyEvent.ACTION_DOWN)return true;
        String query=activity.lastQuery;
        switch(SearchResults.enter(query,activity.filtered.size(),shortcuts.size(),settings.size())){
            case SearchResults.ENTER_APP:{App app=activity.filtered.get(0);if(activity.launch(app))recordApp(query,app);break;}
            case SearchResults.ENTER_SHORTCUT:startShortcut(shortcuts.get(0),shortcutRows.isEmpty()?null:shortcutRows.get(0));break;
            case SearchResults.ENTER_SETTING:openSetting(settings.get(0));break;
            default:hideKeyboard();
        }
        return true;
    }
    private static void show(View v,boolean visible){int want=visible?View.VISIBLE:View.GONE;if(v.getVisibility()!=want)v.setVisibility(want);}
    private static void hide(View v){show(v,false);}
    /** Settings results from SETTINGS_FROM characters; the index is never built here, a query before it is ready waits for it. */
    private List<SettingsIndex.Entry> settingsFor(String query){
        if(!SearchResults.settingsQuery(query))return Collections.emptyList();
        if(!SettingsIndex.ready()){
            if(!indexAsked){indexAsked=true;SettingsIndex.prepare(()->activity.mainHandler.post(()->{indexAsked=false;refreshPanel();}));}
            return Collections.emptyList();
        }
        if(on<0)on=activity.settingsScreen.availability();
        return SettingsIndex.quick(query,SearchResults.SETTINGS,on);
    }
    private void fillRows(){
        rows.removeAllViews();shortcutRows.clear();
        boolean mono=activity.themeMode==LauncherPalette.MONO&&activity.monoIcons;
        for(ShortcutCache.Entry e:shortcuts){
            App app=activity.find(e.appKey);String name=app==null?"":app.label;
            ImageView image=new ImageView(activity);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);if(mono)image.setColorFilter(GRAYSCALE);
            activity.shortcuts.bindIcon(image,e);
            final LinearLayout row=row(image,e.label,name);row.setContentDescription(SearchResults.shortcutDescription(e.label,name));
            press(row,R_SM,()->startShortcut(e,row));rows.addView(row,lp(MATCH,WRAP));shortcutRows.add(row);
        }
        for(SettingsIndex.Entry s:settings){
            FrameLayout badge=new FrameLayout(activity);badge.addView(icon(R.drawable.ic_tune,secondary()),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
            LinearLayout row=row(badge,s.label,SearchResults.settingsPath(s));row.setContentDescription(SearchResults.settingsDescription(s));
            press(row,R_SM,()->openSetting(s));rows.addView(row,lp(MATCH,WRAP));
        }
    }
    /** A result row as sheet rows look: the icon, the title and a second line in the secondary colour; 48 dp at least. */
    private LinearLayout row(View lead,String title,String detail){
        LinearLayout row=horizontal();row.setMinimumHeight(dp(48));row.setPadding(dp(SPACE_S),dp(SPACE_XS),dp(SPACE_S),dp(SPACE_XS));
        row.addView(lead,lp(ShortcutCache.ICON_DP,ShortcutCache.ICON_DP));
        LinearLayout words=vertical();
        TextView name=text(title,TEXT_ROW_TITLE,WHITE,false);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);words.addView(name,lp(MATCH,WRAP));
        gap(words,SPACE_XS);
        TextView where=text(detail,TEXT_BODY,MUTE,false);where.setSingleLine(true);where.setEllipsize(TextUtils.TruncateAt.END);words.addView(where,lp(MATCH,WRAP));
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,WRAP,1);wp.leftMargin=dp(SPACE_M);row.addView(words,wp);
        return row;
    }
    /** A chip: a pill with a leading icon in the secondary colour. */
    private TextView chip(String label,int res,Runnable action){
        TextView chip=pill(label,WHITE,card(),action);chip.setSingleLine(true);chip.setEllipsize(TextUtils.TruncateAt.END);chip.setMaxWidth(dp(240));
        chip.setPadding(dp(SPACE_M),0,dp(SPACE_L),0);
        Drawable d=activity.getDrawable(res).mutate();d.setTint(secondary());d.setBounds(0,0,dp(18),dp(18));
        chip.setCompoundDrawablesRelative(d,null,null,null);chip.setCompoundDrawablePadding(dp(SPACE_S));
        return chip;
    }

    /** Starts a shortcut in its own profile, from the row's place on the screen; a failure reloads the shortcuts. */
    private void startShortcut(ShortcutCache.Entry e,View row){
        if(!activity.launchStats.allow(e.key,SystemClock.uptimeMillis()))return;
        String query=activity.lastQuery;hideKeyboard();
        Rect bounds=null;
        if(row!=null&&row.isAttachedToWindow()){Rect r=new Rect();if(row.getGlobalVisibleRect(r)&&!r.isEmpty())bounds=r;}
        try{
            LauncherApps service=activity.launcherApps();
            if(service==null)throw new IllegalStateException("LauncherApps unavailable");
            service.startShortcut(e.pkg,e.id,bounds,null,e.user);
            activity.returnHomeOnResume=activity.drawer;
        }catch(RuntimeException ex){android.util.Log.w("DotLauncher","Shortcut start failed",ex);toast("Shortcut tidak bisa dibuka.");activity.shortcuts.changed();return;}
        if(activity.drawer&&!activity.settingsOpen)record(query,e.appKey,e.key);
    }
    /** Opens the result's Settings page and outlines its row; Back from there comes back to the Drawer and this query. */
    private void openSetting(SettingsIndex.Entry s){
        String query=activity.lastQuery;
        activity.settingsScreen.openFromDrawer(s);
        if(activity.settingsOpen)record(query,null,null);
    }
    private void searchWeb(){String text=SearchResults.searchText(activity.lastQuery);if(!text.isEmpty())start("web:"+text,webIntent(text),"Pencarian web tidak tersedia.");}
    private void searchPlay(){String text=SearchResults.searchText(activity.lastQuery);if(!text.isEmpty())start("play:"+text,playIntent(text),"Play Store tidak tersedia.");}
    private void start(String key,Intent intent,String failure){
        if(!activity.launchStats.allow(key,SystemClock.uptimeMillis()))return;
        String query=activity.lastQuery;hideKeyboard();
        try{activity.startActivity(intent);activity.returnHomeOnResume=activity.drawer;}
        catch(RuntimeException e){toast(failure);packagesChanged();checkActions();return;}
        record(query,null,null);
    }
    /** ACTION_WEB_SEARCH with the query: the phone's search app or browser takes it. */
    static Intent webIntent(String text){return new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY,text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);}
    /** The Play Store's own search among apps. */
    static Intent playIntent(String text){return new Intent(Intent.ACTION_VIEW,Uri.parse(SearchResults.playUri(text))).setPackage(SearchResults.PLAY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);}
    /** What PackageManager answered for a chip's intent. */
    private static final int FOUND=1,NONE=0,FAILED=-1;
    /**
     * Whether an activity answers each chip, asked of PackageManager on the loader thread; the manifest's queries make
     * them visible. A package change during the check asks again (packagesChanged); a failed answer is asked again the
     * next time the panel shows.
     */
    private void checkActions(){
        if(actionsChecked)return;
        actionsChecked=true;checking=true;final int request=++actionsRequest;final PackageManager pm=activity.getPackageManager();
        try{activity.loader.execute(()->{
            final int webAnswer=resolves(pm,webIntent("dot")),playAnswer=resolves(pm,playIntent("dot"));
            activity.runOnUiThread(()->{
                if(request!=actionsRequest||activity.isDestroyed())return;
                checking=false;
                if(webAnswer==FAILED||playAnswer==FAILED)actionsChecked=false;
                if(webAnswer!=FAILED)webFound=webAnswer==FOUND;
                if(playAnswer!=FAILED)playFound=playAnswer==FOUND;
                refreshPanel();
            });
        });}catch(RejectedExecutionException closed){actionsChecked=false;checking=false;}
    }
    private static int resolves(PackageManager pm,Intent intent){
        try{return pm.resolveActivity(intent,PackageManager.MATCH_DEFAULT_ONLY)!=null?FOUND:NONE;}catch(RuntimeException e){return FAILED;}
    }

    /**
     * TalkBack's summary of the results (SearchResults.announcement) once they have not changed for ANNOUNCE_MS, through
     * a polite live region: typing is never interrupted. null ends it: no query, or the search is not in use.
     */
    private void announce(String summary){
        activity.mainHandler.removeCallbacks(speak);
        if(summary!=null&&!accessibility())summary=null;
        pending=summary;
        if(summary==null){quiet();return;}
        if(!summary.equals(announced))activity.mainHandler.postDelayed(speak,ANNOUNCE_MS);
    }
    /** An accessibility service such as TalkBack is on: only then the summary is worth preparing. */
    private boolean accessibility(){
        android.view.accessibility.AccessibilityManager a11y=(android.view.accessibility.AccessibilityManager)activity.getSystemService(Context.ACCESSIBILITY_SERVICE);
        return a11y!=null&&a11y.isEnabled();
    }
    /**
     * The 8 dp gap above the search bar carries the summary while a search shows: a polite live region with the summary
     * as its description, so the layout does not change and TalkBack reads it just before the field.
     */
    private void speak(){
        String summary=pending;View gap=activity.searchGap;pending=null;
        if(summary==null||gap==null||!searching())return;
        announced=summary;
        if(gap.getAccessibilityLiveRegion()!=View.ACCESSIBILITY_LIVE_REGION_POLITE){gap.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);gap.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);}
        gap.setContentDescription(summary);
    }
    /** The gap is a plain gap again, outside TalkBack's view. */
    private void quiet(){
        announced=null;View gap=activity.searchGap;
        if(gap==null||gap.getAccessibilityLiveRegion()==View.ACCESSIBILITY_LIVE_REGION_NONE)return;
        gap.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);gap.setContentDescription(null);gap.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
}
