package id.dot.launcher;

import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;

/**
 * The Drawer's results panel, between the app grid and the search bar. For a query it shows app shortcuts, Dot settings
 * and the Cari di web and Play Store chips, in that order. It is GONE without a query and whenever it has nothing to
 * show, so the idle Drawer looks as before. SearchResults decides what shows; ShortcutCache holds the shortcuts.
 * Dot itself sends nothing anywhere: a query leaves the phone only through a chip the user taps.
 */
final class DrawerSearch extends Ui {
    DrawerSearch(MainActivity activity){super(activity);}
    /** The most the panel takes of the space between the Drawer's header and its search bar. */
    static final float CAP=.4f;

    private Panel panel;private LinearLayout rows;private HorizontalScrollView actions;private TextView web,play;
    /** What the rows show now (keys and labels), so a keystroke that keeps the same results rebuilds nothing. */
    private String shown="";
    /** The shortcut and settings rows shown, in order; the search key opens the first. */
    private final ArrayList<ShortcutCache.Entry> shortcuts=new ArrayList<>();
    private final ArrayList<SettingsIndex.Entry> settings=new ArrayList<>();
    private final ArrayList<View> shortcutRows=new ArrayList<>();
    /** Whether an activity answers each chip: checked off the main thread once, and again after a package change. */
    private boolean actionsChecked,webFound,playFound;private int actionsRequest;
    /** A settings query came before the index was ready; it shows once the index is. */
    private boolean indexAsked;
    /** SettingsScreen's ON_ bits, read when the Drawer shows, so typing reads no preferences; -1 until then. */
    private int on=-1;

    /** A ScrollView that stays within CAP of the space between the Drawer's header and its search bar and scrolls inside. */
    private static final class Panel extends ScrollView {
        private final View header;private final int bar;
        Panel(Context context,View header,int bar){super(context);this.header=header;this.bar=bar;}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            // After the weighted grid, LinearLayout offers each later child the whole height: the header is measured by now.
            if(MeasureSpec.getMode(heightSpec)!=MeasureSpec.UNSPECIFIED){
                int size=MeasureSpec.getSize(heightSpec),space=size-header.getMeasuredHeight()-bar;
                heightSpec=MeasureSpec.makeMeasureSpec(Math.max(0,Math.min(size,Math.round(space*CAP))),MeasureSpec.AT_MOST);
            }
            super.onMeasure(widthSpec,heightSpec);
        }
    }

    /** Adds the panel to the Drawer being built, right after the app grid. It starts GONE. */
    void build(View header){
        invalidate();
        // The search bar is 52 dp (DrawerScreen).
        Panel p=new Panel(activity,header,dp(52));p.setVisibility(View.GONE);p.setVerticalScrollBarEnabled(false);
        LinearLayout body=vertical();
        rows=vertical();rows.setBackground(rounded(card(),R_MD));rows.setPadding(dp(SPACE_XS),dp(SPACE_XS),dp(SPACE_XS),dp(SPACE_XS));rows.setVisibility(View.GONE);
        body.addView(rows,lp(MATCH,WRAP));
        LinearLayout chips=horizontal();
        web=chip("Cari di web",R.drawable.ic_search,this::searchWeb);play=chip("Play Store",R.drawable.ic_apps,this::searchPlay);
        LinearLayout.LayoutParams first=lp(WRAP,WRAP);first.rightMargin=dp(SPACE_S);chips.addView(web,first);chips.addView(play,lp(WRAP,WRAP));
        actions=new HorizontalScrollView(activity);actions.setHorizontalScrollBarEnabled(false);actions.addView(chips,new FrameLayout.LayoutParams(WRAP,WRAP));actions.setVisibility(View.GONE);
        body.addView(actions,lp(MATCH,WRAP));
        p.addView(body,new FrameLayout.LayoutParams(MATCH,WRAP));
        LinearLayout.LayoutParams params=lp(MATCH,WRAP);params.topMargin=dp(SPACE_XS);activity.screen.addView(p,params);
        panel=p;
    }
    /** The Drawer was dropped (MainActivity.invalidateDrawer): its panel goes with it. */
    void invalidate(){panel=null;rows=null;actions=null;web=null;play=null;shown="";shortcuts.clear();settings.clear();shortcutRows.clear();}
    /** The Drawer shows (not a prebuild): shortcuts load if they have to, the chips are checked once, the panel follows. */
    void shown(){
        if(activity.prebuilding)return;
        on=activity.settingsScreen.availability();
        activity.shortcuts.drawerShown();
        checkActions();
        update();
    }
    /** Shortcuts were loaded or dropped. */
    void shortcutsChanged(){refresh();}
    /** A package was added, changed or removed: the chips are checked again when the Drawer shows next. */
    void packagesChanged(){actionsChecked=false;actionsRequest++;}
    /** Something the panel shows arrived off the main thread: the Drawer filters again, which updates the panel. */
    private void refresh(){if(activity.drawer&&!activity.settingsOpen&&panel!=null&&!activity.isDestroyed())activity.drawerScreen.applyFilter(activity.lastQuery);}

    /**
     * Shows what the query calls for; true when shortcut or settings rows show. DrawerScreen.applyFilter calls it for every
     * query, after the apps are ranked.
     */
    boolean update(){
        shortcuts.clear();settings.clear();
        Panel p=panel;EditText field=activity.search;
        if(p==null||rows==null)return false;
        boolean bar=field!=null&&activity.searchShell!=null&&activity.searchShell.getVisibility()==View.VISIBLE;
        SearchIndex.Query query=new SearchIndex.Query(activity.lastQuery);
        if(!bar||query.empty()){hide(p);return false;}
        App top=activity.filtered.isEmpty()?null:activity.filtered.get(0);
        List<ShortcutCache.Entry> found=SearchResults.shortcuts(query,activity.shortcuts.entries(),activity.hidden,new ArrayList<>(activity.recent),top==null?null:top.key(),top==null?-1:top.searchable.score(query));
        List<SettingsIndex.Entry> matched=settingsFor(activity.lastQuery);
        int[] count=SearchResults.rows(found.size(),matched.size(),activity.filtered.size(),activity.columns);
        shortcuts.addAll(found.subList(0,count[0]));settings.addAll(matched.subList(0,count[1]));
        StringBuilder signature=new StringBuilder();
        for(ShortcutCache.Entry e:shortcuts){App app=activity.find(e.appKey);signature.append(e.iconKey).append(':').append(e.label).append(':').append(app==null?"":app.label).append('|');}
        for(SettingsIndex.Entry s:settings)signature.append(s.page).append('/').append(s.title).append('|');
        if(!signature.toString().equals(shown)){shown=signature.toString();fillRows();p.scrollTo(0,0);}
        boolean any=!shortcuts.isEmpty()||!settings.isEmpty(),chips=webFound||playFound;
        if(chips){
            show(web,webFound);show(play,playFound);
            web.setContentDescription(SearchResults.webDescription(activity.lastQuery));play.setContentDescription(SearchResults.playDescription(activity.lastQuery));
            // The chips sit SPACE_S under the rows, or at the panel's top.
            LinearLayout.LayoutParams params=(LinearLayout.LayoutParams)actions.getLayoutParams();int margin=any?dp(SPACE_S):0;
            if(params.topMargin!=margin){params.topMargin=margin;actions.setLayoutParams(params);}
        }
        show(rows,any);show(actions,chips);show(p,any||chips);
        return any;
    }
    private static void show(View v,boolean visible){int want=visible?View.VISIBLE:View.GONE;if(v.getVisibility()!=want)v.setVisibility(want);}
    private static void hide(View v){show(v,false);}
    /** Settings results from SETTINGS_FROM characters; the index is never built here, a query before it is ready waits for it. */
    private List<SettingsIndex.Entry> settingsFor(String query){
        if(!SearchResults.settingsQuery(query))return Collections.emptyList();
        if(!SettingsIndex.ready()){
            if(!indexAsked){indexAsked=true;SettingsIndex.prepare(()->activity.mainHandler.post(()->{indexAsked=false;refresh();}));}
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
        hideKeyboard();
        Rect bounds=null;
        if(row!=null&&row.isAttachedToWindow()){Rect r=new Rect();if(row.getGlobalVisibleRect(r)&&!r.isEmpty())bounds=r;}
        try{
            LauncherApps service=activity.launcherApps();
            if(service==null)throw new IllegalStateException("LauncherApps unavailable");
            service.startShortcut(e.pkg,e.id,bounds,null,e.user);
            activity.returnHomeOnResume=activity.drawer;
        }catch(RuntimeException ex){android.util.Log.w("DotLauncher","Shortcut start failed",ex);toast("Shortcut tidak bisa dibuka.");activity.shortcuts.changed();}
    }
    /** Opens the result's Settings page and outlines its row; Back from there comes back to the Drawer. */
    private void openSetting(SettingsIndex.Entry s){activity.settingsScreen.openFromDrawer(s);}
    private void searchWeb(){String text=SearchResults.searchText(activity.lastQuery);if(!text.isEmpty())start("web:"+text,webIntent(text),"Pencarian web tidak tersedia.");}
    private void searchPlay(){String text=SearchResults.searchText(activity.lastQuery);if(!text.isEmpty())start("play:"+text,playIntent(text),"Play Store tidak tersedia.");}
    private void start(String key,Intent intent,String failure){
        if(!activity.launchStats.allow(key,SystemClock.uptimeMillis()))return;
        hideKeyboard();
        try{activity.startActivity(intent);activity.returnHomeOnResume=activity.drawer;}
        catch(RuntimeException e){toast(failure);packagesChanged();checkActions();}
    }
    /** ACTION_WEB_SEARCH with the query: the phone's search app or browser takes it. */
    static Intent webIntent(String text){return new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY,text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);}
    /** The Play Store's own search among apps. */
    static Intent playIntent(String text){return new Intent(Intent.ACTION_VIEW,Uri.parse(SearchResults.playUri(text))).setPackage(SearchResults.PLAY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);}
    /** Whether an activity answers each chip, asked of PackageManager on the loader thread; the manifest's queries make them visible. */
    private void checkActions(){
        if(actionsChecked)return;
        actionsChecked=true;final int request=++actionsRequest;final PackageManager pm=activity.getPackageManager();
        try{activity.loader.execute(()->{
            final boolean webAnswers=resolves(pm,webIntent("dot")),playAnswers=resolves(pm,playIntent("dot"));
            activity.runOnUiThread(()->{
                if(request!=actionsRequest||activity.isDestroyed())return;
                webFound=webAnswers;playFound=playAnswers;refresh();
            });
        });}catch(RejectedExecutionException closed){actionsChecked=false;}
    }
    private static boolean resolves(PackageManager pm,Intent intent){
        try{return pm.resolveActivity(intent,PackageManager.MATCH_DEFAULT_ONLY)!=null;}catch(RuntimeException e){return false;}
    }
}
