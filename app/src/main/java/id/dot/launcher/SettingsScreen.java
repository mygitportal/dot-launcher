package id.dot.launcher;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.ColorStateList;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** The launcher settings: the hub page and its six detail pages. */
final class SettingsScreen extends Ui {
    SettingsScreen(MainActivity activity){super(activity);}
    private void selectTheme(int theme){
        if(activity.themeMode==theme)return;activity.themeMode=LauncherPalette.sanitize(theme);
        activity.prefs.edit().putInt("theme_mode",activity.themeMode).apply();activity.lookChanged();redisplaySettings();
    }
    /** "Paket Kosmos" while a pack matches the look, else the palette: "Tema Midnight". */
    private String bannerLook(){ThemePacks.Pack pack=activity.themePacks.active();return pack!=null?Lang.f("Paket %s",pack.name):activity.themeMode==LauncherPalette.PHOTO?Lang.t("Warna dari foto"):Lang.f("Tema %s",Lang.t(LauncherPalette.NAMES[LauncherPalette.sanitize(activity.themeMode)]));}
    /** The installed versionName, or an empty label when the system cannot report it. Also used by SetupActivity. */
    static String versionName(Context context){
        try{String name=context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName;return name==null?"":name;}
        catch(PackageManager.NameNotFoundException|RuntimeException unavailable){return "";}
    }
    /** Indonesian keys, shown through Lang.t; Home & Dock and App Drawer read the same in English. */
    private static final String[] PAGE_TITLES={Lang.key("Pengaturan"),"Home & Dock","App Drawer",Lang.key("Tampilan"),Lang.key("Aplikasi & data"),Lang.key("Sistem & performa"),Lang.key("Jam")};
    private static final String[] PAGE_SUBTITLES={Lang.key("Personalisasi launcher"),Lang.key("Pintasan, search, dock dan cara membuka drawer"),Lang.key("Tab, kategori, grid dan search"),Lang.key("Paket tema, warna, latar dan gerakan"),Lang.key("Widget, aplikasi tersembunyi, riwayat"),Lang.key("Kompatibilitas, pengukuran dan diagnostik"),Lang.key("Model jam dan tanggal di Home")};
    /** The hub's search while Settings stays open: Back from a result's page shows the same results. Opening or leaving Settings clears it. */
    private String query="";
    /** How far the results were scrolled when one of them was opened. */
    private int resultsY;
    private static final int RESULTS=30;
    /** How long a result whose row waits for Foto saya's photo may wait for it before the toast says why. */
    private static final long PHOTO_WAIT=2000;
    void showOptions(){
        query="";resultsY=0;pointing=null;
        activity.settingsFromDrawer=activity.drawer;if(activity.dockEdit){activity.dockEdit=false;activity.lastDockRender="";}hideKeyboard();renderSettingsPage(0,0);
    }
    void backSettings(){
        if(activity.settingsPage!=0){renderSettingsPage(0,searching()?resultsY:0);return;}
        query="";resultsY=0;hideKeyboard();
        if(activity.settingsFromDrawer)activity.drawerScreen.showDrawer(false);else activity.homeScreen.showHome();
    }
    private boolean searching(){return !new SearchIndex.Query(query).empty();}
    /** Settings closed (another screen shows): nothing here keeps its last page, so the page and its preview bitmaps can go. */
    void closed(){activity.settingsScroll=null;hubField=null;photoRowView=null;hubStatus=null;hubResults=null;hubNormal=null;pointing=null;}
    /** The hub's search field while the hub shows, else null. */
    private EditText hubField;
    /** The hub's status line under its field (a polite live region), its results and the normal hub, while the hub shows. */
    private TextView hubStatus;private LinearLayout hubResults;private View hubNormal;
    /** The hub shows and its search field has focus: new Dari foto colours wait (Wallpapers.recolorHeld). */
    boolean hubTyping(){EditText field=hubField;return field!=null&&activity.settingsOpen&&activity.settingsPage==0&&field.hasFocus();}
    /** The index finished building off the main thread (SettingsIndex.prepare): a query typed meanwhile runs now. */
    void indexReady(){if(hubResults!=null&&!activity.isDestroyed()&&activity.settingsOpen&&activity.settingsPage==0&&searching())showResults(hubResults,hubNormal);}
    /** The hub's search field, above the part that scrolls. While it holds a query, the results replace the banner and the page list. */
    private void hubSearch(LinearLayout body,LinearLayout normal){
        SearchBox box=searchBox(Lang.t("Cari pengaturan"));activity.screen.addView(box.shell,lp(MATCH,52));gap(activity.screen,16);
        // One status line for the results, changed in place so TalkBack reads it: how many, none, or not ready yet.
        TextView status=text("",13,MUTE,false);status.setPadding(dp(4),0,dp(4),0);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);status.setVisibility(View.GONE);
        LinearLayout.LayoutParams statusParams=lp(MATCH,WRAP);statusParams.bottomMargin=dp(12);activity.screen.addView(status,statusParams);
        LinearLayout results=vertical();body.addView(normal,lp(MATCH,WRAP));body.addView(results,lp(MATCH,WRAP));
        EditText field=box.field;hubField=field;hubStatus=status;hubResults=results;hubNormal=normal;
        if(!query.isEmpty()){field.setText(query);field.setSelection(field.length());}
        showResults(results,normal);
        field.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){}
            @Override public void afterTextChanged(Editable e){
                String now=e.toString();
                if(now.equals(query)||!activity.settingsOpen||activity.settingsPage!=0)return;
                query=now;showResults(results,normal);
                if(activity.settingsScroll!=null)activity.settingsScroll.scrollTo(0,0);
            }
        });
        // The search key puts the keyboard away and leaves the results.
        field.setOnEditorActionListener((v,id,event)->{hideKeyboard();v.clearFocus();return true;});
    }
    /**
     * Without a query the normal hub; with one the matching settings, best first, each with where it is, and the status
     * line above them. Rows the current mode does not show come last and say why.
     */
    private void showResults(LinearLayout results,View normal){
        results.removeAllViews();
        boolean searching=searching();
        normal.setVisibility(searching?View.GONE:View.VISIBLE);results.setVisibility(searching?View.VISIBLE:View.GONE);
        if(!searching){status(null);return;}
        // Never built on the main thread: a query typed before the index is ready runs when it is (indexReady).
        if(!SettingsIndex.ready()){status(Lang.t("Menyiapkan pencarian…"));return;}
        int on=availability();
        List<SettingsIndex.Entry> found=SettingsIndex.search(query,RESULTS,on);
        if(found.isEmpty()){status(Lang.f("Tidak ada pengaturan untuk “%s”",query.trim()));return;}
        int count=found.size();
        status(Lang.n(count,"%d hasil"));
        LinearLayout card=settingsCard(results,null);
        for(SettingsIndex.Entry result:found){
            // A page says what it holds, as in the page list; anything else says where it is, page and card, and why
            // the current mode does not show it: Home & Dock › Dock · hanya di Klasik.
            String where=result.kind==SettingsIndex.PAGE?Lang.t(PAGE_SUBTITLES[result.page]):result.path(),brief=result.brief(on);
            if(brief!=null)where=where+" · "+brief;
            String label=result.label();
            settingRow(card,label,where,()->openResult(result));
            card.getChildAt(card.getChildCount()-1).setContentDescription(label+". "+where.replace(SettingsIndex.SEPARATOR,", ").replace(" · ",", "));
        }
    }
    /** The status line under the hub's field. The same view changes its text, so TalkBack reads it politely; null hides it. */
    private void status(String text){
        TextView line=hubStatus;if(line==null)return;
        if(text==null){line.setVisibility(View.GONE);line.setText("");return;}
        // Shown before its text changes: a live region only speaks while it is shown.
        line.setVisibility(View.VISIBLE);
        if(!text.contentEquals(line.getText()))line.setText(text);
    }
    /** What Settings shows now, in SettingsIndex's ON_ bits: the Home layout, Dot Mono, Foto saya and its photo, a pack's undo. */
    private int availability(){
        int on=activity.gridHome.active()?SettingsIndex.ON_GRID:SettingsIndex.ON_KLASIK;
        if(activity.themeMode==LauncherPalette.MONO)on|=SettingsIndex.ON_MONO;
        if(activity.backdropMode()==WallpaperPolicy.BACKDROP_PHOTO)on|=SettingsIndex.ON_FOTO;
        if(activity.photoSaved)on|=SettingsIndex.ON_SAVED;
        if(activity.wallpaperBitmap!=null)on|=SettingsIndex.ON_LOADED;
        if(activity.themePacks.canUndo())on|=SettingsIndex.ON_UNDO;
        return on;
    }
    /**
     * The result pointed at on its page. A redraw of that page before pointUntil points at it again; while Foto saya's
     * photo is still loading (pointFound false) the row is pointed at once the redraw that brings it comes.
     */
    private SettingsIndex.Entry pointing;private long pointUntil;private boolean pointFound;
    /** Opens the result's page and points at the result there; Back comes back to these results. */
    private void openResult(SettingsIndex.Entry result){
        resultsY=activity.settingsScroll==null?0:activity.settingsScroll.getScrollY();
        hideKeyboard();pointing=null;renderSettingsPage(result.page,0);
        if(result.kind==SettingsIndex.PAGE||reveal(result))return;
        int on=availability();
        if((result.needs&SettingsIndex.ON_LOADED)!=0&&(on&SettingsIndex.ON_FOTO)!=0&&(on&SettingsIndex.ON_SAVED)!=0&&(on&SettingsIndex.ON_LOADED)==0&&activity.wallpapers.photoLoading()){
            // Foto saya's photo is still being decoded, and the row comes with it: wait for it, up to about two seconds.
            pointing=result;pointFound=false;pointUntil=android.os.SystemClock.uptimeMillis()+PHOTO_WAIT;
            activity.mainHandler.postDelayed(()->{
                if(pointing!=result||pointFound)return;
                pointing=null;
                if(activity.settingsOpen&&activity.settingsPage==result.page)toast(activity.wallpapers.photoLoading()?Lang.t("Foto masih dimuat. Coba lagi sebentar lagi"):Lang.t(result.reason(availability())));
            },PHOTO_WAIT);
            return;
        }
        String reason=result.reason(on);
        toast(reason!=null?Lang.t(reason):Lang.t("Tidak tersedia di mode ini"));
    }
    /**
     * On the page just built: before its first frame, scrolls the result into view with a margin, outlines its row (or a
     * card's whole card) for about a second and gives it TalkBack's focus. False when the page does not show it.
     */
    private boolean reveal(SettingsIndex.Entry result){
        final ScrollView sc=activity.settingsScroll;if(sc==null||sc.getChildCount()==0)return false;
        final LinearLayout body=(LinearLayout)sc.getChildAt(0);
        final View found=find(body,result);
        if(found==null)return false;
        if(pointing!=result||!pointFound){pointing=result;pointFound=true;pointUntil=android.os.SystemClock.uptimeMillis()+outlineMs();}
        sc.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                sc.getViewTreeObserver().removeOnPreDrawListener(this);
                if(activity.settingsScroll==sc&&found.isAttachedToWindow())point(sc,body,found);
                return true;
            }
        });
        return true;
    }
    /** How long the outline shows: about a second, as Gaya gerak paces it. */
    private long outlineMs(){return activity.motionEnabled()?ms(1000):1000;}
    /**
     * The first shown view under v, in drawing order, that is the result: a TextView with its text (a row title, a
     * Switch, a card title, a slider label), or for a VIEW entry a view whose content description it shows.
     */
    private View find(View v,SettingsIndex.Entry result){
        if(v.getVisibility()!=View.VISIBLE)return null;
        if(result.kind==SettingsIndex.VIEW){CharSequence d=v.getContentDescription();if(d!=null&&!(v instanceof ViewGroup)&&result.shows(d.toString()))return v;}
        else if(v instanceof TextView)return result.shows(((TextView)v).getText().toString())?v:null;
        if(!(v instanceof ViewGroup))return null;
        ViewGroup group=(ViewGroup)v;
        for(int i=0;i<group.getChildCount();i++){View t=find(group.getChildAt(i),result);if(t!=null)return t;}
        return null;
    }
    /** body holds the section titles, gaps and cards; a card holds the rows. found is a card title in body, or a text or view in a card. */
    private void point(ScrollView sc,LinearLayout body,View found){
        View inBody=found;while(inBody.getParent()!=body)inBody=(View)inBody.getParent();
        ViewGroup host;View first=null,last=null,target;int radius,outX,outY;
        if(inBody==found){
            // A card title: the card under it; MODEL JAM: every model up to the next title.
            host=body;radius=R_LG;outX=0;outY=0;target=found;
            for(int i=body.indexOfChild(found)+1;i<body.getChildCount();i++){View v=body.getChildAt(i);if(v instanceof TextView)break;if(isGap(v))continue;if(first==null)first=v;last=v;}
            if(first==null){first=found;last=found;}
        }else{
            host=(ViewGroup)inBody;radius=R_SM;outX=dp(8);outY=dp(4);
            View row=found;while(row.getParent()!=host)row=(View)row.getParent();
            first=row;last=row;target=row;
            // A title text over its control (Kolom grid, Gaya gerak, a slider's label): the control belongs to the row.
            if(row==found&&found instanceof TextView&&!(found instanceof CompoundButton))for(int i=host.indexOfChild(row)+1;i<host.getChildCount();i++){View v=host.getChildAt(i);if(isGap(v))continue;if(!(v instanceof TextView))last=v;break;}
        }
        android.graphics.Rect ring=bounds(host,first);ring.union(bounds(host,last));ring.inset(-outX,-outY);ring.intersect(0,0,host.getWidth(),host.getHeight());
        // What has to be in view: the outline and the title above it.
        android.graphics.Rect span=new android.graphics.Rect(ring);if(host!=body)body.offsetDescendantRectToMyCoords(host,span);span.union(bounds(body,found));
        scrollInto(sc,span);
        outline(host,ring,radius);
        focusForTalkBack(target);
        keepInView(sc,span);
    }
    /** Scrolls span (in the page's coordinates) into the part of sc the keyboard does not cover, with a margin. */
    private void scrollInto(ScrollView sc,android.graphics.Rect span){
        int y=SettingsIndex.revealScroll(span.top,span.bottom,sc.getScrollY(),sc.getHeight()-sc.getPaddingTop()-sc.getPaddingBottom()-keyboardOver(sc),dp(24));
        if(y!=sc.getScrollY())sc.scrollTo(0,y);
    }
    /** How much of v's bottom the keyboard covers now, in pixels: on grid Home a page is not padded for it. */
    private int keyboardOver(View v){
        if(Build.VERSION.SDK_INT<30)return 0;
        WindowInsets insets=v.getRootWindowInsets();
        if(insets==null||!insets.isVisible(WindowInsets.Type.ime()))return 0;
        int[] at=new int[2];v.getLocationInWindow(at);
        int top=v.getRootView().getHeight()-insets.getInsets(WindowInsets.Type.ime()).bottom;
        return Math.max(0,Math.min(v.getHeight(),at[1]+v.getHeight()-top));
    }
    /** During the outline's second, a change of the window insets (the keyboard leaving) scrolls the row into view again. */
    private void keepInView(final ScrollView sc,final android.graphics.Rect span){
        final long until=android.os.SystemClock.uptimeMillis()+outlineMs();
        sc.setOnApplyWindowInsetsListener((v,insets)->{
            WindowInsets out=v.onApplyWindowInsets(insets);
            if(android.os.SystemClock.uptimeMillis()<until)v.post(()->{if(activity.settingsScroll==sc&&sc.isAttachedToWindow())scrollInto(sc,span);});
            else v.setOnApplyWindowInsetsListener(null);
            return out;
        });
    }
    /** TalkBack's focus goes to the outlined row, so its user does not have to look for it. Nothing without TalkBack. */
    private void focusForTalkBack(final View target){
        android.view.accessibility.AccessibilityManager a11y=(android.view.accessibility.AccessibilityManager)activity.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if(a11y==null||!a11y.isEnabled()||!a11y.isTouchExplorationEnabled())return;
        target.post(()->{if(target.isAttachedToWindow())target.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,null);});
    }
    private android.graphics.Rect bounds(ViewGroup ancestor,View v){android.graphics.Rect r=new android.graphics.Rect(0,0,v.getWidth(),v.getHeight());ancestor.offsetDescendantRectToMyCoords(v,r);return r;}
    /** A gap(): a plain View without a background. */
    private static boolean isGap(View v){return v.getClass()==View.class&&v.getBackground()==null;}
    /** An accent outline over ring in host's overlay for about a second: fading in and out, or shown and taken away without motion. */
    private void outline(ViewGroup host,android.graphics.Rect ring,int radius){
        GradientDrawable line=new GradientDrawable();line.setCornerRadius(dp(radius));line.setStroke(dp(2),accent());line.setBounds(ring);
        final ViewGroupOverlay overlay=host.getOverlay();overlay.add(line);
        if(!activity.motionEnabled()){host.postDelayed(()->overlay.remove(line),1000);return;}
        line.setAlpha(0);
        android.animation.ValueAnimator pulse=android.animation.ValueAnimator.ofFloat(0f,1f);pulse.setDuration(ms(1000));pulse.setInterpolator(new android.view.animation.LinearInterpolator());
        // In over the first sixth, held, out over the last third.
        pulse.addUpdateListener(a->{float t=a.getAnimatedFraction();line.setAlpha(Math.round(255*Math.min(1f,Math.min(t*6f,(1f-t)*3f))));});
        pulse.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator a){overlay.remove(line);}});
        pulse.start();
    }
    private void renderSettingsPage(int page,int restoreY){
        activity.themePacks.stopClock();
        activity.wallpapers.beforeScreen(false);hubField=null;photoRowView=null;hubStatus=null;hubResults=null;hubNormal=null;
        activity.settingsPage=Math.max(0,Math.min(PAGE_TITLES.length-1,page));activity.rendersSettings=true;activity.setScreen(false);activity.rendersSettings=false;activity.settingsOpen=true;
        LinearLayout top=horizontal();cornerBtn(top,R.drawable.ic_back,Lang.t("Kembali"),this::backSettings);
        LinearLayout heading=vertical();heading.addView(text(Lang.t(PAGE_TITLES[activity.settingsPage]),24,WHITE,true));gap(heading,4);heading.addView(text(Lang.t(PAGE_SUBTITLES[activity.settingsPage]),13,MUTE,false));
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(0,WRAP,1);titleParams.leftMargin=dp(8);top.addView(heading,titleParams);activity.screen.addView(top,lp(MATCH,WRAP));gap(activity.screen,16);
        ScrollView sc=new ScrollView(activity);activity.settingsScroll=sc;sc.setVerticalScrollBarEnabled(false);sc.setFillViewport(true);LinearLayout body=vertical();
        if(activity.settingsPage==0){
            LinearLayout normal=vertical();
            LinearLayout banner=vertical();banner.setPadding(dp(20),dp(18),dp(20),dp(18));banner.setBackground(rounded(panel(),R_LG));
            SpannableString word=new SpannableString("dot.");word.setSpan(new android.text.style.ForegroundColorSpan(accent()),3,4,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            TextView mark=text("",28,WHITE,true);mark.setText(word);banner.addView(mark);gap(banner,8);
            String version=versionName(activity);
            banner.addView(text((version.isEmpty()?"":Lang.f("Versi %s · ",version))+"Native Android · Offline",13,MUTE,false));gap(banner,4);
            int appCount=activity.apps.size();
            banner.addView(text((activity.appsLoaded?Lang.n(appCount,"%d aplikasi"):Lang.t("Memuat aplikasi…"))+" · "+bannerLook(),13,MUTE,false));
            normal.addView(banner,lp(MATCH,WRAP));gap(normal,20);
            int[] icons={0,R.drawable.ic_home,R.drawable.ic_apps,R.drawable.ic_palette,R.drawable.ic_layers,R.drawable.ic_tune,R.drawable.ic_clock};
            LinearLayout hub=vertical();hub.setBackground(rounded(card(),R_LG));hub.setPadding(dp(8),dp(6),dp(8),dp(6));
            for(int i:new int[]{1,2,3,6,4,5}){
                final int next=i;LinearLayout item=horizontal();item.setPadding(dp(8),dp(12),dp(8),dp(12));
                FrameLayout badge=new FrameLayout(activity);badge.setBackground(rounded(panel(),R_SM));badge.addView(icon(icons[i],accent()),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));item.addView(badge,lp(44,44));
                LinearLayout words=vertical();words.addView(text(Lang.t(PAGE_TITLES[i]),16,WHITE,true));gap(words,4);TextView sub=text(Lang.t(PAGE_SUBTITLES[i]),13,MUTE,false);sub.setMaxLines(2);words.addView(sub);LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,WRAP,1);wp.leftMargin=dp(14);wp.rightMargin=dp(8);item.addView(words,wp);
                item.addView(icon(R.drawable.ic_chevron_right,secondary()),lp(20,20));item.setContentDescription(Lang.t(PAGE_TITLES[i])+". "+Lang.t(PAGE_SUBTITLES[i]));press(item,R_MD,()->{hideKeyboard();renderSettingsPage(next,0);});hub.addView(item,lp(MATCH,WRAP));
            }
            normal.addView(hub,lp(MATCH,WRAP));gap(normal,12);
            TextView tip=text(activity.gridHome.active()?Lang.t("Tip: tahan logo dot. di Home untuk membuka pengaturan ini; tahan area kosong untuk mengedit Home."):Lang.t("Tip: tahan area kosong di Home untuk membuka pengaturan ini."),12,MUTE,false);tip.setPadding(dp(4),0,dp(4),0);normal.addView(tip,lp(MATCH,WRAP));
            hubSearch(body,normal);
        }else if(activity.settingsPage==1){
            activity.gridHome.settingsRows(settingsCard(body,Lang.t("TATA LETAK HOME")));
            LinearLayout home=settingsCard(body,Lang.t("AREA HOME"));boolean klasik=!activity.gridHome.active();
            if(klasik)home.addView(toggle(Lang.t("Tampilkan Pintasan"),activity.showShortcuts,(b,v)->{activity.showShortcuts=v;activity.prefs.edit().putBoolean("show_shortcuts",v).apply();activity.invalidateHome();}),lp(MATCH,WRAP));
            if(klasik)home.addView(toggle(Lang.t("Tampilkan Terakhir Dibuka"),activity.showRecents,(b,v)->{activity.showRecents=v;activity.prefs.edit().putBoolean("show_recents",v).apply();activity.invalidateHome();}),lp(MATCH,WRAP));
            home.addView(toggle(Lang.t("Search bar Home"),activity.homeSearchEnabled,(b,v)->{activity.homeSearchEnabled=v;activity.prefs.edit().putBoolean("home_search",v).apply();activity.invalidateHome();activity.lookPreviews.dockMoved();}),lp(MATCH,WRAP));
            home.addView(toggle(Lang.t("Nama ikon Home"),activity.showLabels,(b,v)->{activity.showLabels=v;activity.prefs.edit().putBoolean("labels",v).apply();activity.invalidateBoth();}),lp(MATCH,WRAP));
            home.addView(text(Lang.t("Favorit, riwayat dan Dock terpisah. Menyembunyikan bagian Home tidak menghapus datanya."),12,MUTE,false));
            LinearLayout dockSettings=settingsCard(body,"DOCK");
            // The Dock over the backdrop; the slider and the toggles below move it in place, without a new page.
            final DockPreview strip=activity.lookPreviews.dockStrip(dockSettings);
            int max=DockLayout.maxSlots(activity.getResources().getConfiguration().screenWidthDp,activity.getResources().getConfiguration().smallestScreenWidthDp,activity.dockVertical);
            settingRow(dockSettings,Lang.t("Jumlah slot"),Lang.f("%s slot · %s terlihat",activity.requestedDockSlots,activity.homeDock.limit()),()->{String[] values=new String[max-3];for(int j=0;j<values.length;j++)values[j]=Lang.f("%s slot",j+4);dialog().setTitle(Lang.t("Jumlah slot Dock")).setSingleChoiceItems(values,Math.max(0,Math.min(values.length-1,activity.requestedDockSlots-4)),(d,idx)->{activity.requestedDockSlots=idx+4;activity.prefs.edit().putInt("dock_count",activity.requestedDockSlots).apply();activity.dockBar.computeDockLayout();activity.invalidateHome();d.dismiss();redisplaySettings();}).setNegativeButton(Lang.t("Batal"),null).show();});
            final TextView dockLevel=text(Lang.t("Transparansi Dock")+" "+activity.dockTransparency+"%",TEXT_ROW_TITLE,WHITE,false);dockLevel.setPadding(0,dp(12),0,0);dockSettings.addView(dockLevel,lp(MATCH,WRAP));
            dockSettings.addView(slider(Lang.t("Transparansi Dock"),100,activity.dockTransparency,value->{dockLevel.setText(Lang.t("Transparansi Dock")+" "+value+"%");strip.setTransparency(value);},value->{activity.dockTransparency=value;activity.prefs.edit().putInt("dock_transparency",value).apply();activity.invalidateHome();}),lp(MATCH,WRAP));
            dockSettings.addView(toggle(Lang.t("Efek kaca Dock"),activity.dockGlass,(b,v)->{
                activity.dockGlass=v;SharedPreferences.Editor edit=activity.prefs.edit().putBoolean("dock_glass",v);
                // A fully opaque dock would hide the glass, so start from a visible level.
                if(v&&activity.dockTransparency==0){activity.dockTransparency=55;edit.putInt("dock_transparency",activity.dockTransparency);}
                edit.apply();activity.invalidateHome();redisplaySettings();}),lp(MATCH,WRAP));
            dockSettings.addView(toggle(Lang.t("Label ikon Dock"),activity.dockLabels,(b,v)->{activity.dockLabels=v;activity.prefs.edit().putBoolean("dock_labels",v).apply();activity.invalidateHome();strip.setLabels(v);activity.lookPreviews.dockMoved();}),lp(MATCH,WRAP));
            // The grid keeps Dot in portrait, so the landscape Dock side only matters in Klasik.
            if(klasik)dockSettings.addView(toggle(Lang.t("Dock landscape di kiri"),activity.dockLeft,(b,v)->{activity.dockLeft=v;activity.prefs.edit().putBoolean("dock_left",v).apply();activity.invalidateHome();}),lp(MATCH,WRAP));
            dockSettings.addView(toggle(Lang.t("Aksi kedua swipe up ikon"),activity.dockSecondary,(b,v)->{activity.dockSecondary=v;activity.prefs.edit().putBoolean("dock_secondary",v).apply();}),lp(MATCH,WRAP));
            settingRow(dockSettings,Lang.t("Kelola aplikasi Dock"),Lang.t("Slot independen, tambah / ganti / hapus"),activity.dockBar::manageDock);
            settingRow(dockSettings,Lang.t("Edit Dock di Home"),Lang.t("Tampilkan slot kosong; tekan Back untuk selesai"),activity.dockBar::openDockEdit);
            dockSettings.addView(text(Lang.t("Di Drawer: tahan ikon lalu lepas untuk menu Tambahkan ke Dock, atau tahan dan geser ke slot Dock."),12,MUTE,false));
            LinearLayout accessCard=settingsCard(body,Lang.t("BUKA DRAWER"));
            RadioGroup access=new RadioGroup(activity);access.setOrientation(LinearLayout.VERTICAL);
            String[] names={"Swipe up",Lang.t("Tombol drawer di dock"),Lang.t("Swipe up + tombol drawer")};
            for(int i=0;i<names.length;i++){
                RadioButton option=new RadioButton(activity);option.setId(View.generateViewId());option.setText(names[i]);option.setTextColor(primary());option.setTextSize(15);option.setMinHeight(dp(48));option.setTag(i);
                option.setButtonTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent(),secondary()}));access.addView(option,new RadioGroup.LayoutParams(MATCH,WRAP));if(i==activity.drawerAccess)access.check(option.getId());
            }
            access.setOnCheckedChangeListener((group,id)->{View choice=group.findViewById(id);if(choice==null||!(choice.getTag() instanceof Integer))return;activity.drawerAccess=DrawerAccess.sanitize((Integer)choice.getTag());activity.prefs.edit().putInt("drawer_access",activity.drawerAccess).apply();activity.invalidateHome();strip.setButton(DrawerAccess.button(activity.drawerAccess));strip.setSlots(activity.dockBar.visibleSlots());});
            accessCard.addView(access,lp(MATCH,WRAP));settingRow(accessCard,Lang.t("Buka laci sekarang"),Lang.t("Akses cadangan dari pengaturan"),()->activity.drawerScreen.openDrawerFilter(0));
            LinearLayout homeGestures=settingsCard(body,Lang.t("GESTUR HOME"));
            homeGestures.addView(toggle(Lang.t("Swipe turun buka notifikasi"),activity.notificationSwipe,(b,v)->{activity.notificationSwipe=v;activity.prefs.edit().putBoolean("notification_swipe",v).apply();}),lp(MATCH,WRAP));
            homeGestures.addView(text(Lang.t("Usap ke bawah di area kosong Home untuk membuka panel notifikasi. Memakai fungsi internal Android: kalau usapan tidak membuka apa pun, HyperOS menolaknya; matikan lagi di sini."),12,MUTE,false));
        }else if(activity.settingsPage==2){
            LinearLayout tabs=settingsCard(body,Lang.t("TAB DRAWER"));
            TextView always=text(Lang.t("Semua  ·  selalu aktif"),TEXT_ROW_TITLE,MUTE,true);always.setMinHeight(dp(48));always.setGravity(Gravity.CENTER_VERTICAL);tabs.addView(always,lp(MATCH,WRAP));
            String[] labels={"",Lang.t("Favorit"),Lang.t("Terakhir"),Lang.t("Kategori")};
            for(int i=1;i<DrawerTabs.COUNT;i++){final int tab=i;tabs.addView(toggle(Lang.f("Tampilkan %s",labels[tab]),DrawerTabs.enabled(activity.drawerTabMask,tab),(b,v)->{activity.drawerTabMask=DrawerTabs.toggle(activity.drawerTabMask,tab,v);activity.prefs.edit().putInt("drawer_tabs",activity.drawerTabMask).apply();activity.invalidateDrawer();activity.invalidateHome();}),lp(MATCH,WRAP));}
            tabs.addView(text(Lang.t("Geser horizontal hanya melalui tab yang aktif. Data tetap tersimpan meskipun tab disembunyikan."),12,MUTE,false));
            LinearLayout layout=settingsCard(body,Lang.t("LAYOUT DRAWER"));
            gap(layout,6);layout.addView(text(Lang.t("Kolom grid"),16,WHITE,true));gap(layout,10);LinearLayout col=segmentTrack();
            for(int n:new int[]{4,5}){TextView choice=segment(col,Lang.f("%s kolom",n),()->{if(activity.columns!=n){activity.columns=n;activity.prefs.edit().putInt("columns",n).apply();activity.invalidateDrawer();redisplaySettings();}});styleSegment(choice,activity.columns==n);}layout.addView(col,lp(MATCH,48));gap(layout,8);
            settingRow(layout,Lang.t("Ukuran ikon Drawer"),new String[]{Lang.t("Kecil"),"Normal",Lang.t("Besar")}[activity.drawerIconMode],()->dialog().setTitle(Lang.t("Ukuran ikon Drawer")).setSingleChoiceItems(new String[]{Lang.t("Kecil"),"Normal",Lang.t("Besar")},activity.drawerIconMode,(d,n)->{activity.drawerIconMode=n;activity.prefs.edit().putInt("drawer_icon_mode",n).apply();activity.invalidateDrawer();d.dismiss();redisplaySettings();}).setNegativeButton(Lang.t("Batal"),null).show());
            layout.addView(toggle(Lang.t("Nama ikon Drawer"),activity.drawerLabels,(b,v)->{activity.drawerLabels=v;activity.prefs.edit().putBoolean("drawer_labels",v).apply();activity.invalidateDrawer();}),lp(MATCH,WRAP));
            layout.addView(toggle(Lang.t("Search bar Drawer"),activity.drawerSearchEnabled,(b,v)->{activity.drawerSearchEnabled=v;activity.prefs.edit().putBoolean("drawer_search",v).apply();if(!v){activity.lastQuery="";activity.tabPositions.clear();}activity.invalidateDrawer();}),lp(MATCH,WRAP));
            layout.addView(text(Lang.t("Dock tetap di Home. Indikator scroll tipis tidak interaktif; tombol A–Z membawa ke huruf aplikasi."),12,MUTE,false));
            LinearLayout cats=settingsCard(body,Lang.t("KATEGORI APLIKASI"));
            cats.addView(text(Lang.t("Kategori otomatis menggunakan metadata Android. Untuk menyesuaikan, tahan ikon aplikasi lalu pilih Ubah kategori. Aplikasi tanpa kategori masuk Lainnya."),13,MUTE,false));gap(cats,8);
            settingRow(cats,Lang.t("Reset kategori manual"),Lang.t("Kembali ke kategori otomatis"),()->dialog().setTitle(Lang.t("Reset kategori manual?")).setMessage(Lang.t("Aplikasi dan favorit tetap ada.")).setNegativeButton(Lang.t("Batal"),null).setPositiveButton("Reset",(d,w)->{activity.categoryOverrides.clear();activity.saveCategories();activity.drawerDataDirty=true;toast(Lang.t("Kategori direset"));}).show());
        }else if(activity.settingsPage==3){
            tampilan(body);
        }else if(activity.settingsPage==4){
            LinearLayout appsCard=settingsCard(body,Lang.t("APLIKASI & WIDGET"));
            if(activity.gridHome.active())settingRow(appsCard,Lang.t("Widget Home"),Lang.t("Tambah widget; ubah ukuran atau hapus di mode edit Home"),activity.gridHome::pickWidget);
            else settingRow(appsCard,Lang.t("Widget Home"),Lang.t("Atur ukuran, tambah atau hapus widget"),activity.widgets::manageWidget);
            settingRow(appsCard,Lang.t("Aplikasi tersembunyi"),Lang.t("Tampilkan kembali aplikasi dari Dot"),activity.appActions::manageHidden);
            settingRow(appsCard,Lang.t("Refresh aplikasi"),Lang.t("Pindai ulang aplikasi yang terpasang"),()->{activity.scanFailures=0;activity.appsDirty=true;activity.catalog.refreshApps();toast(Lang.t("Memperbarui aplikasi"));});
            LinearLayout dual=settingsCard(body,"DUAL APPS");
            // Off: the Drawer and the folder pickers leave additional profiles' apps out; the ones in the Dock, folders and Home keep working.
            dual.addView(toggle(Lang.t("Tampilkan Dual Apps"),activity.showDualApps,(b,v)->{activity.showDualApps=v;activity.prefs.edit().putBoolean("show_dual_apps",v).apply();activity.drawerDataDirty=true;activity.invalidateDrawer();}),lp(MATCH,WRAP));
            settingRow(dual,Lang.t("Buka clone tanpa pemilih"),activity.dualApps.status(),activity.dualApps::explain);
            dual.addView(text(Lang.t("Ikon asli aplikasi yang punya Dual Apps selalu dibuka tanpa pemilih HyperOS. Menyembunyikan Dual Apps hanya berlaku di Drawer; yang sudah ada di Dock, folder atau Home tetap bisa dibuka."),12,MUTE,false));
            LinearLayout backup=settingsCard(body,"BACKUP");
            settingRow(backup,Lang.t("Simpan backup"),Lang.t("Favorit, Dock, folder, kategori dan pengaturan ke file"),activity.backupFiles::exportBackup);
            settingRow(backup,Lang.t("Pulihkan backup"),Lang.t("Ganti pengaturan dengan isi file backup"),activity.backupFiles::importBackup);
            backup.addView(text(Lang.t("File berisi daftar aplikasi favorit, tersembunyi dan riwayat. Simpan di tempat pribadi. Widget tidak ikut disimpan."),12,MUTE,false));
            LinearLayout data=settingsCard(body,Lang.t("DATA LOKAL"));
            data.addView(toggle(Lang.t("Catat aplikasi yang dibuka"),activity.recordHistory,(b,v)->{activity.recordHistory=v;activity.prefs.edit().putBoolean("record_history",v).apply();activity.lastRecentRender="";activity.invalidateHome();}),lp(MATCH,WRAP));
            data.addView(text(Lang.t("Nonaktifkan untuk berhenti mencatat pembukaan berikutnya. Riwayat lama bisa dihapus terpisah."),12,MUTE,false));
            settingRow(data,Lang.t("Bersihkan cache ikon"),Lang.t("Bangun ulang ikon; Dock dan pengaturan tetap tersimpan"),()->{activity.iconGeneration++;activity.appIcons.invalidatePackageIcons(null);activity.invalidateBoth();activity.drawerDataDirty=true;toast(Lang.t("Cache ikon dibersihkan"));});
            settingRow(data,Lang.t("Reset favorit"),Lang.t("Kembalikan daftar favorit awal"),()->dialog().setTitle(Lang.t("Reset favorit Dot?")).setMessage(Lang.t("Data aplikasi lain tidak berubah.")).setNegativeButton(Lang.t("Batal"),null).setPositiveButton("Reset",(d,w)->{activity.favorites.clear();activity.catalog.seedFavorites();activity.saveFavorites();activity.drawerDataDirty=true;toast(Lang.t("Favorit direset"));}).show());
            settingRow(data,Lang.t("Hapus riwayat"),Lang.t("Hanya riwayat yang dicatat Dot"),()->dialog().setTitle(Lang.t("Hapus riwayat Dot?")).setMessage(Lang.t("Aplikasi dan favorit tidak berubah.")).setNegativeButton(Lang.t("Batal"),null).setPositiveButton(Lang.t("Hapus"),(d,w)->{activity.recent.clear();activity.prefs.edit().remove("recent").apply();activity.drawerDataDirty=true;toast(Lang.t("Riwayat Dot dihapus"));}).show());
            data.addView(text(Lang.t("Semua data pengaturan, favorit dan riwayat disimpan lokal. Dot tidak memiliki akses Internet."),12,MUTE,false));
        }else if(activity.settingsPage==6){
            LinearLayout general=settingsCard(body,Lang.t("JAM DI HOME"));
            // Grid mode adds or removes the clock block and leaves the Klasik preference alone.
            if(activity.gridHome.active())general.addView(toggle(Lang.t("Tampilkan jam dan tanggal"),activity.gridHome.hasBlock(HomeGrid.CLOCK),(b,v)->{if(!activity.gridHome.setBlock(HomeGrid.CLOCK,v))b.setChecked(!v);}),lp(MATCH,WRAP));
            else general.addView(toggle(Lang.t("Tampilkan jam dan tanggal"),activity.showClock,(b,v)->{activity.showClock=v;activity.prefs.edit().putBoolean("show_clock",v).apply();activity.invalidateHome();}),lp(MATCH,WRAP));
            general.addView(toggle(Lang.t("Efek kaca pada jam"),activity.clockGlass,(b,v)->{activity.clockGlass=v;activity.prefs.edit().putBoolean("clock_glass",v).apply();activity.invalidateHome();}),lp(MATCH,WRAP));
            general.addView(text((activity.wallpapers.showsBackdrop()?Lang.t("Berlaku untuk semua model jam di Home."):Lang.t("Efek kaca paling terlihat dengan latar foto atau langit di Tampilan."))+(ClockGlassStyle.forLook(true,activity.decor(),activity.themeMode)!=null?Lang.f(" Dengan Hiasan Kosmik, kacanya ikut tema %s.",Lang.t(LauncherPalette.NAMES[activity.themeMode])):""),12,MUTE,false));
            body.addView(sectionTitle(Lang.t("MODEL JAM")));gap(body,8);
            for(int i=0;i<ClockStyle.NAMES.length;i++){
                final int style=i;boolean selected=activity.homeScreen.clockStyle()==i;
                LinearLayout item=vertical();item.setPadding(dp(16),dp(12),dp(16),dp(16));
                GradientDrawable frame=rounded(card(),R_LG);if(selected)frame.setStroke(dp(2),accent());item.setBackground(frame);
                LinearLayout head=horizontal();head.addView(text(Lang.t(ClockStyle.NAMES[i]),14,WHITE,true),new LinearLayout.LayoutParams(0,WRAP,1));
                ImageView check=icon(R.drawable.ic_check,accent());check.setVisibility(selected?View.VISIBLE:View.INVISIBLE);head.addView(check,lp(20,20));
                item.addView(head,lp(MATCH,WRAP));gap(item,10);item.addView(activity.homeScreen.clockBlock(style,true),lp(MATCH,WRAP));
                item.setContentDescription(Lang.f("Model jam %s",Lang.t(ClockStyle.NAMES[i]))+(selected?Lang.t(", dipilih"):""));item.setSelected(selected);
                press(item,R_LG,()->{activity.savedClockStyle=style;activity.prefs.edit().putInt("clock_style",style).apply();activity.invalidateHome();redisplaySettings();});
                body.addView(item,lp(MATCH,WRAP));gap(body,10);
            }
        }else{
            LinearLayout compat=settingsCard(body,Lang.t("KOMPATIBILITAS"));
            settingRow(compat,Lang.t("Launcher default"),Lang.t("Pilih Dot atau POCO Launcher"),activity::chooseHome);
            settingRow(compat,Lang.t("Pengaturan Android"),Lang.t("Pengaturan perangkat"),activity::openSettings);
            compat.addView(text(Lang.f("Android native · API %s · %s",Build.VERSION.SDK_INT,Build.MODEL),13,MUTE,false));
            settingRow(compat,Lang.t("Diagnostik Dual Apps / profil"),Lang.f("Profil terlihat: %s · aplikasi tambahan: %s",activity.visibleProfileCount,activity.additionalProfileApps),()->dialog().setTitle(Lang.t("Profil Android yang dapat diakses")).setMessage(Lang.f("Profil terlihat: %s\nAplikasi profil tambahan: %s\nProfil tidak dapat dibaca: %s",activity.visibleProfileCount,activity.additionalProfileApps,activity.profileFailures)+(activity.showDualApps?"":Lang.t("\nDual Apps disembunyikan di Aplikasi & data."))+"\n"+activity.dualApps.lastLaunch()+Lang.t("\nIkon P menandai profil tambahan yang diizinkan Android. Jika Dual Apps tidak muncul, HyperOS mungkin tidak mengekspos profil tersebut ke launcher pihak ketiga. Jadikan Dot default dan refresh aplikasi.")).setPositiveButton("OK",null).show());
            LinearLayout battery=settingsCard(body,Lang.t("BATERAI"));
            battery.addView(toggle(Lang.t("Hemat ekstra"),activity.extraSaver,(b,v)->{activity.extraSaver=v;activity.prefs.edit().putBoolean("extra_saver",v).apply();activity.invalidateBoth();activity.wallpapers.refreshParallaxZoom();if(v){activity.resetMotion(activity.screen);activity.resetMotion(activity.drawerPage);}redisplaySettings();}),lp(MATCH,WRAP));
            battery.addView(text(Lang.t("Normal: scan fallback 10 menit saat kembali ke launcher. Hemat ekstra atau Battery Saver Android: 30 menit, animasi launcher nonaktif. Perubahan aplikasi tetap memicu refresh saat aktif."),12,MUTE,false));
            settingRow(battery,Lang.t("Uji idle 60 detik"),Lang.t("Ukur CPU proses Dot tanpa animasi atau interaksi"),activity.diagnostics::startIdleTest);
            settingRow(battery,Lang.t("Hasil uji idle"),Lang.t("CPU proses, scan, decode ikon; bukan persentase baterai"),activity.diagnostics::showIdleReport);
            settingRow(battery,Lang.t("Diagnostik kerja launcher"),Lang.f("Scan dibatalkan: %s · decode ikon: %s",activity.abortedScans,activity.iconDecodes.get()),()->dialog().setTitle(Lang.t("Aktivitas launcher")).setMessage(Lang.f("Scan dibatalkan saat tidak aktif: %s\nPermintaan ikon dibatalkan saat pause: %s\nDecode ikon dimulai: %s\nAntrean ikon: %s\nCPU proses sejak mulai: %s ms\nTidak mengukur mAh atau konsumsi daya perangkat.",activity.abortedScans,activity.backgroundIconCancelled,activity.iconDecodes.get(),activity.iconLoader.getQueue().size(),android.os.Process.getElapsedCpuTime())).setPositiveButton(Lang.t("Tutup"),null).show());
            LinearLayout perf=settingsCard(body,Lang.t("PERFORMA"));
            settingRow(perf,Lang.t("Ukur kelancaran 20 detik"),Lang.t("Frame time dan deadline Android"),activity.diagnostics::startFrameCapture);
            settingRow(perf,Lang.t("Hasil pengukuran"),Lang.t("Laporan frame time, scan dan cache"),activity.diagnostics::showPerformanceReport);
            settingRow(perf,Lang.t("Diagnostik katalog"),Lang.f("Scan terakhir: %s ms · gagal beruntun: %s",activity.lastScanMillis,activity.scanFailures),()->dialog().setTitle(Lang.t("Katalog aplikasi")).setMessage(Lang.f("Aplikasi: %s\nScan aktif: %s\nGagal beruntun: %s\nCache ikon: %s KiB\nKatalog sebelumnya dipertahankan jika scan gagal.",activity.apps.size(),activity.loadingApps,activity.scanFailures,activity.iconCache.size()/1024)).setPositiveButton(Lang.t("Tutup"),null).show());
            settingRow(perf,Lang.t("Statistik buka aplikasi"),Lang.t("Waktu dispatch ke Android, bukan cold-start aplikasi"),()->dialog().setTitle(Lang.t("Dispatch launcher")).setMessage(activity.launchStats.summary()).setPositiveButton(Lang.t("Tutup"),null).show());
            String version=versionName(activity);
            LinearLayout about=settingsCard(body,Lang.t("TENTANG DOT"));about.addView(text("Dot Launcher "+(version.isEmpty()?"":version+" ")+"· Native offline",15,WHITE,true));gap(about,8);
            about.addView(text(Lang.t("Tanpa root, Accessibility service, iklan, usage access atau Internet. Panel Recents dan animasi sistem tetap dikontrol POCO / Android. Widget memerlukan persetujuan sistem."),13,MUTE,false));
        }
        gap(body,8);sc.addView(body);activity.screen.addView(sc,new LinearLayout.LayoutParams(MATCH,0,1));
        // The scroll comes back before the first frame, so Back to the results does not draw their top first.
        if(restoreY>0)sc.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                sc.getViewTreeObserver().removeOnPreDrawListener(this);
                if(activity.settingsOpen&&activity.settingsScroll==sc)sc.scrollTo(0,restoreY);
                return true;
            }
        });
        // The page pointed at was drawn again within its outline's second, or brought the row its photo was loading for.
        SettingsIndex.Entry again=pointing;
        if(again!=null){if(again.page==activity.settingsPage&&android.os.SystemClock.uptimeMillis()<pointUntil)reveal(again);else pointing=null;}
    }
    /** Tampilan: the look in effect, theme packs, then each part of the look on its own. */
    private void tampilan(LinearLayout body){
        activity.lookPreviews.card(body);
        activity.themePacks.card(body,redrawing);
        LinearLayout themes=settingsCard(body,Lang.t("WARNA"));
        String[] names=LauncherPalette.NAMES;
        for(int i:LauncherPalette.FIXED){
            final int value=i;LauncherPalette preview=LauncherPalette.get(i);LinearLayout row=horizontal();row.setPadding(dp(4),dp(8),dp(4),dp(8));row.setMinimumHeight(dp(56));
            row.addView(swatch(preview),lp(44,44));
            TextView name=text(Lang.t(names[i]),TEXT_ROW_TITLE,WHITE,activity.themeMode==i);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,WRAP,1);np.leftMargin=dp(14);row.addView(name,np);
            ImageView check=icon(R.drawable.ic_check,accent());check.setVisibility(activity.themeMode==i?View.VISIBLE:View.INVISIBLE);row.addView(check,lp(22,22));
            row.setSelected(activity.themeMode==i);row.setContentDescription(Lang.t(names[i])+(activity.themeMode==i?Lang.t(", dipilih"):""));press(row,R_SM,()->selectTheme(value));themes.addView(row,lp(MATCH,WRAP));
        }
        photoRow(themes);
        if(activity.themeMode==LauncherPalette.MONO)themes.addView(toggle(Lang.t("Ikon monokrom"),activity.monoIcons,(b,v)->{activity.monoIcons=v;activity.prefs.edit().putBoolean("mono_icons",v).apply();activity.invalidateBoth();activity.lookPreviews.iconsChanged();}),lp(MATCH,WRAP));
        LinearLayout wall=settingsCard(body,Lang.t("LATAR"));
        int mode=activity.backdropMode();
        gap(wall,6);wall.addView(choices(Lang.t("Latar"),WallpaperPolicy.BACKDROP_LABELS,WallpaperPolicy.BACKDROP_NAMES,mode,this::selectBackdrop),lp(MATCH,48));gap(wall,10);
        if(mode==WallpaperPolicy.BACKDROP_PHOTO){
            if(activity.wallpaperBitmap!=null){
                View preview=new View(activity);final WallpaperDrawable shown=new WallpaperDrawable(activity.wallpaperBitmap,activity.wallpaperDim);preview.setBackground(shown);
                preview.setOutlineProvider(new ViewOutlineProvider(){@Override public void getOutline(View v,android.graphics.Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(R_MD));}});preview.setClipToOutline(true);
                preview.setContentDescription(Lang.t("Pratinjau wallpaper"));LinearLayout.LayoutParams previewParams=lp(100,220);previewParams.gravity=Gravity.CENTER_HORIZONTAL;previewParams.topMargin=dp(8);wall.addView(preview,previewParams);gap(wall,12);
                final TextView level=text(Lang.t("Kegelapan")+" "+activity.wallpaperDim+"%",TEXT_ROW_TITLE,WHITE,false);wall.addView(level,lp(MATCH,WRAP));gap(wall,4);
                SeekBar bar=new SeekBar(activity);bar.setMax(WallpaperPolicy.MAX_DIM);bar.setProgress(activity.wallpaperDim);bar.setContentDescription(Lang.t("Kegelapan wallpaper"));bar.setMinimumHeight(dp(48));
                bar.setProgressTintList(ColorStateList.valueOf(accent()));bar.setThumbTintList(ColorStateList.valueOf(accent()));bar.setProgressBackgroundTintList(ColorStateList.valueOf(palette().stroke));
                bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                    boolean tracking;
                    // TalkBack and arrow keys change the value without start/stop tracking callbacks.
                    @Override public void onProgressChanged(SeekBar b,int value,boolean fromUser){level.setText(Lang.t("Kegelapan")+" "+value+"%");shown.setDim(value);activity.lookPreviews.setDim(value);if(activity.backdrop!=null&&activity.backdrop.bitmap()==activity.wallpaperBitmap)activity.backdrop.setDim(value);if(fromUser&&!tracking)save(value);}
                    @Override public void onStartTrackingTouch(SeekBar b){tracking=true;}
                    @Override public void onStopTrackingTouch(SeekBar b){tracking=false;save(b.getProgress());}
                    private void save(int value){activity.wallpaperDim=WallpaperPolicy.clampDim(value);activity.prefs.edit().putInt("wallpaper_dim",activity.wallpaperDim).apply();activity.invalidateHome();}
                });
                wall.addView(bar,lp(MATCH,WRAP));
                wall.addView(toggle(Lang.t("Tampilkan di Drawer"),activity.wallpaperInDrawer,(b,v)->{activity.wallpaperInDrawer=v;activity.prefs.edit().putBoolean("wallpaper_drawer",v).apply();activity.invalidateDrawer();}),lp(MATCH,WRAP));
            }
            settingRow(wall,activity.photoSaved?Lang.t("Ganti gambar"):Lang.t("Pilih gambar"),Lang.t("Dari galeri; disalin ke penyimpanan Dot saja"),activity.wallpapers::pickWallpaper);
            if(activity.photoSaved)settingRow(wall,Lang.t("Hapus wallpaper"),WallpaperPolicy.backdrop(-1,false,activity.themeMode)==WallpaperPolicy.BACKDROP_SKY?Lang.t("Kembali ke langit"):Lang.t("Kembali ke warna tema"),activity.wallpapers::removeWallpaper);
            wall.addView(text(Lang.t("Berlaku di Home. Wallpaper sistem dan live wallpaper tidak dipakai. Naikkan kegelapan jika teks sulit dibaca."),12,MUTE,false));
        }else{
            String kept=activity.photoSaved?Lang.t(" Foto Anda tetap tersimpan untuk Foto saya."):"";
            // The photo's sky is its own sentence: in English its colour words cannot stand where a palette name goes.
            String look=mode!=WallpaperPolicy.BACKDROP_SKY?Lang.t("Home dan Drawer memakai warna dasar tema."):activity.themeMode==LauncherPalette.PHOTO?Lang.t("Langit dengan warna dari foto digambar sekali, tanpa animasi, di Home dan Drawer."):Lang.f("Langit %s digambar sekali, tanpa animasi, di Home dan Drawer.",Lang.t(LauncherPalette.NAMES[activity.themeMode]));
            wall.addView(text(look+kept,12,MUTE,false));
        }
        LinearLayout decor=settingsCard(body,Lang.t("HIASAN"));
        gap(decor,6);decor.addView(choices(Lang.t("Hiasan"),Decor.NAMES,activity.decor(),this::selectDecor),lp(MATCH,48));gap(decor,10);
        decor.addView(text(Lang.t("Folder planet, Dock bercahaya, slot bintang dan A–Z rasi bintang."),12,MUTE,false));
        LinearLayout packs=settingsCard(body,"ICON PACK");
        IconPack active=activity.iconPack;String activeName=Lang.t("Ikon bawaan aplikasi");
        if(active!=null){try{activeName=activity.getPackageManager().getApplicationLabel(activity.getPackageManager().getApplicationInfo(active.pkg,0)).toString();}catch(PackageManager.NameNotFoundException e){activeName=Lang.t("Tidak terpasang · memakai ikon bawaan");}}
        settingRow(packs,Lang.t("Pilih icon pack"),activeName,this::chooseIconPack);
        LinearLayout motions=settingsCard(body,Lang.t("GERAKAN"));
        gap(motions,6);motions.addView(text(Lang.t("Gaya gerak"),16,WHITE,true));gap(motions,10);
        motions.addView(choices(Lang.t("Gaya gerak"),MotionStyle.NAMES,activity.motionStyle,this::selectMotion),lp(MATCH,48));gap(motions,8);
        motions.addView(text(Lang.t("Lembut terasa lebih pelan dan mengayun, Cepat lebih sigap. Berlaku untuk perpindahan layar, panel, folder dan Dock."),12,MUTE,false));
        motions.addView(toggle(Lang.t("Gerakan halus (refresh tinggi)"),activity.smoothMotion,(b,v)->{activity.smoothMotion=v;activity.prefs.edit().putBoolean("smooth_motion",v).apply();if(!v)activity.applyRefreshRate(0);}),lp(MATCH,WRAP));
        motions.addView(text(Lang.t("Meminta refresh rate tertinggi pada resolusi layar saat ini selama layar disentuh hingga 3 detik sesudahnya, dan selama panel terbuka. Nonaktif otomatis saat hemat baterai atau animasi dikurangi. Sistem bisa mengabaikan permintaan ini."),12,MUTE,false));
        motions.addView(toggle(Lang.t("Parallax latar"),activity.parallaxEnabled,(b,v)->{activity.parallaxEnabled=v;activity.prefs.edit().putBoolean("parallax",v).apply();activity.wallpapers.refreshParallaxZoom();}),lp(MATCH,WRAP));
        motions.addView(text(Lang.t("Foto atau langit ikut bergeser pelan saat layar digeser. Gambar diperbesar 6% agar tepinya tidak terlihat; tidak diperbesar saat animasi dikurangi atau hemat baterai."),12,MUTE,false));
        motions.addView(toggle(Lang.t("Kurangi animasi launcher"),activity.reduceMotion,(b,v)->{activity.reduceMotion=v;activity.prefs.edit().putBoolean("reduce_motion",v).apply();if(v)activity.resetMotion(activity.screen);activity.invalidateBoth();activity.wallpapers.refreshParallaxZoom();}),lp(MATCH,WRAP));motions.addView(text(Lang.t("Mengikuti pengaturan gerakan Android. Tidak mengubah animasi sistem HyperOS."),12,MUTE,false));
        motions.addView(toggle(Lang.t("Getaran sentuh"),activity.haptics,(b,v)->{activity.haptics=v;activity.prefs.edit().putBoolean("haptics",v).apply();}),lp(MATCH,WRAP));
        motions.addView(text(Lang.t("Mengikuti setelan getaran Android."),12,MUTE,false));
    }
    /** A WARNA swatch previews the real palette: surface, a card stripe and the accent dot. */
    private FrameLayout swatch(LauncherPalette preview){
        FrameLayout swatch=new FrameLayout(activity);GradientDrawable base=rounded(preview.surface,R_SM);base.setStroke(dp(1),preview.stroke);swatch.setBackground(base);
        View stripe=new View(activity);stripe.setBackground(rounded(preview.card,4));FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(dp(26),dp(8),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);sp.bottomMargin=dp(7);swatch.addView(stripe,sp);
        View dot=new View(activity);GradientDrawable dotShape=new GradientDrawable();dotShape.setShape(GradientDrawable.OVAL);dotShape.setColor(preview.accent);dot.setBackground(dotShape);FrameLayout.LayoutParams dpp=new FrameLayout.LayoutParams(dp(12),dp(12),Gravity.TOP|Gravity.CENTER_HORIZONTAL);dpp.topMargin=dp(8);swatch.addView(dot,dpp);
        return swatch;
    }
    /**
     * WARNA's Dari foto row: the photo palette's swatch, selectable once there is one. Without one the row is disabled and
     * says why, and a photo saved before photo palettes existed gets its colours computed now.
     */
    private void photoRow(LinearLayout themes){
        // A compute that failed is tried again when Tampilan is opened, not when it is drawn again in place.
        activity.photoPalette.ensure(!redrawing);
        LinearLayout row=horizontal();row.setPadding(dp(4),dp(8),dp(4),dp(8));row.setMinimumHeight(dp(56));
        photoRowView=row;fillPhotoRow(row);
        themes.addView(row,lp(MATCH,WRAP));
    }
    /** WARNA's Dari foto row while Tampilan shows: the first compute changes it in place (photoRowChanged). */
    private LinearLayout photoRowView;
    /** Shown on the Dari foto row when the saved photo's colours cannot be computed; a tap tries again. */
    static final String PHOTO_FAILED=Lang.key("Warna foto tidak bisa dihitung · ketuk untuk coba lagi");
    /** The photo palette's compute ended or started again: only the Dari foto row changes, so a fling or a slider drag goes on. */
    void photoRowChanged(){
        LinearLayout row=photoRowView;
        if(row!=null&&row.isAttachedToWindow()&&activity.settingsOpen&&activity.settingsPage==3)fillPhotoRow(row);
    }
    /** The row's swatch, name, note and action for the photo palette now: choose it, try its compute again, or nothing yet. */
    private void fillPhotoRow(LinearLayout row){
        row.removeAllViews();
        final int value=LauncherPalette.PHOTO;LauncherPalette colors=LauncherPalette.photo();boolean on=activity.themeMode==value;
        PhotoPalette photo=activity.photoPalette;boolean retry=colors==null&&activity.photoSaved&&!photo.computing()&&photo.failed();
        String name=LauncherPalette.NAMES[value],note=colors!=null?null:Lang.t(!activity.photoSaved?Lang.key("Pilih foto di Latar dulu"):photo.computing()?Lang.key("Menghitung warna…"):retry?PHOTO_FAILED:Lang.key("Pilih foto di Latar dulu"));
        View swatch;
        if(colors!=null)swatch=swatch(colors);
        else{swatch=new View(activity);GradientDrawable empty=rounded(card(),R_SM);empty.setStroke(dp(1),secondary(),dp(4),dp(3));swatch.setBackground(empty);}
        row.addView(swatch,lp(44,44));
        TextView title=text(Lang.t(name),TEXT_ROW_TITLE,WHITE,on);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,WRAP,1);np.leftMargin=dp(14);
        if(note==null)row.addView(title,np);
        else{LinearLayout words=vertical();words.addView(title);gap(words,4);TextView small=text(note,13,MUTE,false);small.setMaxLines(3);words.addView(small);row.addView(words,np);}
        ImageView check=icon(R.drawable.ic_check,accent());check.setVisibility(on?View.VISIBLE:View.INVISIBLE);row.addView(check,lp(22,22));
        row.setSelected(on);row.setContentDescription(Lang.t(name)+(on?Lang.t(", dipilih"):"")+(note==null?"":". "+note));
        if(colors!=null||retry){row.setEnabled(true);press(row,R_SM,colors!=null?()->selectTheme(value):photo::retry);}
        else{row.setEnabled(false);row.setOnClickListener(null);row.setClickable(false);row.setFocusable(false);row.setForeground(null);swatch.setAlpha(.5f);title.setAlpha(.5f);}
    }
    /** A segmented choice of names; each segment says what it chooses for TalkBack. */
    private LinearLayout choices(String what,String[] names,int selected,java.util.function.IntConsumer choose){return choices(what,names,names,selected,choose);}
    /** The same with shorter labels on the segments; TalkBack reads the full names. */
    private LinearLayout choices(String what,String[] labels,String[] names,int selected,java.util.function.IntConsumer choose){
        LinearLayout track=segmentTrack();
        for(int i=0;i<names.length;i++){final int value=i;TextView choice=segment(track,Lang.t(labels[i]),()->choose.accept(value));styleSegment(choice,selected==i);choice.setContentDescription(what+" "+Lang.t(names[i]));}
        return track;
    }
    /** Foto saya without a photo opens the picker; the photo, once saved, sets Foto saya unless another Latar is chosen meanwhile. */
    private void selectBackdrop(int mode){
        if(mode==activity.backdropMode())return;
        if(mode==WallpaperPolicy.BACKDROP_PHOTO&&!activity.photoSaved){activity.wallpapers.pickWallpaper();return;}
        activity.savedBackdrop=mode;activity.prefs.edit().putInt("backdrop_mode",mode).apply();Wallpapers.latarChanged();activity.lookChanged();redisplaySettings();
    }
    private void selectDecor(int decor){
        if(decor==activity.decor())return;
        activity.savedDecor=decor;activity.prefs.edit().putInt("decor",decor).apply();activity.lookChanged();redisplaySettings();
    }
    /** Springs read the style when they start; pressScale keeps the lengths of the views it was given, so those are rebuilt. */
    private void selectMotion(int style){
        if(style==activity.motionStyle)return;
        activity.motionStyle=MotionStyle.sanitize(style);activity.prefs.edit().putInt("motion_style",activity.motionStyle).apply();activity.invalidateBoth();redisplaySettings();
    }
    /** True while redisplaySettings draws the page again in place. */
    private boolean redrawing;
    void redisplaySettings(){
        int y=activity.settingsScroll==null?0:activity.settingsScroll.getScrollY();
        redrawing=true;try{renderSettingsPage(activity.settingsPage,y);}finally{redrawing=false;}
    }
    private void chooseIconPack(){
        LinkedHashMap<String,String> installed=IconPack.installed(activity.getPackageManager());
        ArrayList<String> keys=new ArrayList<>(installed.keySet());
        String[] names=new String[keys.size()+1];names[0]=Lang.t("Ikon bawaan aplikasi");for(int i=0;i<keys.size();i++)names[i+1]=installed.get(keys.get(i));
        IconPack active=activity.iconPack;int selected=active==null?0:keys.indexOf(active.pkg)+1;
        AlertDialog.Builder builder=dialog().setTitle("Icon pack").setSingleChoiceItems(names,selected,(d,which)->{
            String pkg=which==0?"":keys.get(which-1);activity.prefs.edit().putString("icon_pack",pkg).apply();
            activity.iconPack=pkg.isEmpty()?null:new IconPack(activity,pkg);
            activity.iconGeneration++;activity.appIcons.invalidatePackageIcons(null);activity.invalidateBoth();d.dismiss();redisplaySettings();
        }).setNegativeButton(Lang.t("Batal"),null);
        if(keys.isEmpty())toast(Lang.t("Belum ada icon pack terpasang. Pasang icon pack format Nova/ADW."));
        builder.show();
    }
}
