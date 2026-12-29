package id.dot.launcher;

import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Home: clock, default-launcher banner, widget, shortcuts, recent apps, Dock area and search bar. */
final class HomeScreen extends Ui {
    HomeScreen(MainActivity activity){super(activity);}
    void showHome(){
        boolean animate=activity.drawer&&!activity.settingsOpen&&activity.visible;
        showHomeContent();if(animate)activity.enterMotion(-1);
    }
    // Native long click uses Android's hold timeout and cancels on scroll or movement.
    // Only non-interactive Home backgrounds receive this listener; app/widget actions win.
    private void bindHomeSettingsLongPress(View background){
        longPress(background,v->{
            if(activity.startupFailed||activity.drawer||activity.settingsOpen||!activity.visible||!v.isAttachedToWindow()||activity.activeDockDrag!=null)return false;
            activity.dockBar.clearHeld();activity.gestures.resetGesture();
            // Do not let the release/move from this hold activate a Settings row.
            activity.consumeGesture=true;
            activity.settingsScreen.showOptions();
            return true;
        });
    }
    int clockStyle(){return ClockStyle.resolve(activity.savedClockStyle,activity.themeMode==LauncherPalette.MONO,LauncherPalette.cosmic(activity.themeMode));}
    private TextClock clockText(TextClock view,String format12,String format24,float size,int color){
        view.setFormat12Hour(format12);view.setFormat24Hour(format24);view.setTextSize(size);view.setTextColor(color);view.setIncludeFontPadding(false);return view;
    }
    /** Date and time for Home, or a smaller copy used as the preview in settings. */
    LinearLayout clockBlock(int style,boolean preview){
        float scale=preview?.55f:activity.dockVertical?.7f:1f;
        LinearLayout block=vertical();block.setPadding(dp(4),0,dp(4),0);
        boolean centered=style==ClockStyle.CENTER||style==ClockStyle.ANALOG||style==ClockStyle.ORBIT||style==ClockStyle.GALAXY||style==ClockStyle.ECLIPSE;
        if(centered)block.setGravity(Gravity.CENTER_HORIZONTAL);
        TextClock date=clockText(new TextClock(activity),"EEEE, d MMMM","EEEE, d MMMM",preview?12:15,secondary());
        if(centered)date.setGravity(Gravity.CENTER);
        TextClock time;
        if(style==ClockStyle.ANALOG){
            time=clockText(new AnalogClock(activity,primary(),accent(),secondary()),"h:mm","HH:mm",1,primary());
            int size=Math.round(160*scale);block.addView(time,lp(size,size));gap(block,10);block.addView(date,lp(MATCH,WRAP));
            return block;
        }
        if(style==ClockStyle.ORBIT){
            int size=Math.round(184*scale);block.addView(clockText(new OrbitClock(activity,0xFFFFD27A,accent(),primary(),secondary()&0x00FFFFFF|0x66000000),"h:mm","HH:mm",1,primary()),lp(size,size));gap(block,10);
            // Digits under the orbits so the time can be read at a glance.
            time=clockText(new TextClock(activity),"h:mm","HH:mm",preview?18:28,primary());time.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));time.setGravity(Gravity.CENTER);block.addView(time,lp(MATCH,WRAP));gap(block,6);block.addView(date,lp(MATCH,WRAP));
            return block;
        }
        if(style==ClockStyle.GALAXY){
            int size=Math.round(184*scale);block.addView(clockText(new GalaxyClock(activity,accent(),primary(),secondary()&0x00FFFFFF|0x66000000),"h:mm","HH:mm",1,primary()),lp(size,size));gap(block,10);
            time=clockText(new TextClock(activity),"h:mm","HH:mm",preview?18:28,primary());time.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));time.setGravity(Gravity.CENTER);block.addView(time,lp(MATCH,WRAP));gap(block,6);block.addView(date,lp(MATCH,WRAP));
            return block;
        }
        if(style==ClockStyle.ECLIPSE){
            // The digits are inside the disc.
            int size=Math.round(184*scale);block.addView(clockText(new EclipseClock(activity,accent(),DockLayout.opaqueBlend(surface(),0xFF000000,45)),"h:mm","HH:mm",1,primary()),lp(size,size));gap(block,10);block.addView(date,lp(MATCH,WRAP));
            return block;
        }
        if(style==ClockStyle.SATURN){
            block.addView(date,lp(MATCH,WRAP));gap(block,8);LinearLayout row=horizontal();row.setGravity(Gravity.CENTER_VERTICAL);
            time=clockText(new TextClock(activity),"h:mm","HH:mm",64*scale,primary());time.setTypeface(Typeface.create("sans-serif-thin",Typeface.NORMAL));row.addView(time,new LinearLayout.LayoutParams(0,WRAP,1));
            int h=Math.round(72*scale);row.addView(clockText(new SaturnClock(activity,accent(),primary()),"h:mm","HH:mm",1,primary()),lp(Math.round(h*1.5f),h));block.addView(row,lp(MATCH,WRAP));
            return block;
        }
        if(style==ClockStyle.MOON){
            block.addView(date,lp(MATCH,WRAP));gap(block,8);LinearLayout row=horizontal();
            time=clockText(new TextClock(activity),"h:mm","HH:mm",64*scale,primary());time.setTypeface(Typeface.create("sans-serif-thin",Typeface.NORMAL));row.addView(time,new LinearLayout.LayoutParams(0,WRAP,1));
            double phase=MoonPhase.fraction(System.currentTimeMillis());MoonView moon=new MoonView(activity,0xFFE8EEF8,DockLayout.opaqueBlend(secondary(),surface(),22));
            String phaseName=MoonPhase.name(phase)+" · "+Math.round(MoonPhase.illumination(phase)*100)+"%";moon.setContentDescription(phaseName);
            int size=Math.round(64*scale);row.addView(moon,lp(size,size));block.addView(row,lp(MATCH,WRAP));gap(block,6);
            TextView label=text(phaseName,preview?11:13,MUTE,false);label.setGravity(Gravity.END);block.addView(label,lp(MATCH,WRAP));
            return block;
        }
        if(style==ClockStyle.COMPACT){
            time=clockText(new TextClock(activity),"h:mm","HH:mm",36*Math.max(.8f,scale),primary());time.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            LinearLayout row=horizontal();row.addView(time,lp(WRAP,WRAP));LinearLayout.LayoutParams dateParams=new LinearLayout.LayoutParams(0,WRAP,1);dateParams.leftMargin=dp(14);row.addView(date,dateParams);block.addView(row,lp(MATCH,WRAP));
            return block;
        }
        block.addView(date,lp(MATCH,WRAP));gap(block,8);
        if(style==ClockStyle.STACKED){
            time=clockText(new TextClock(activity),"hh\nmm","HH\nmm",72*scale,primary());time.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));time.setLineSpacing(0,.9f);
        }else{
            time=clockText(style==ClockStyle.DOTS?new DotMatrixClock(activity):style==ClockStyle.CONSTELLATION?new ConstellationClock(activity,accent()):new TextClock(activity),"h:mm","HH:mm",(style==ClockStyle.BOLD?72:64)*scale,style==ClockStyle.BOLD?accent():primary());
            time.setTypeface(Typeface.create(style==ClockStyle.BOLD?"sans-serif-black":style==ClockStyle.CENTER?"sans-serif-thin":"sans-serif-light",Typeface.NORMAL));
            if(centered)time.setGravity(Gravity.CENTER);
        }
        block.addView(time,lp(MATCH,WRAP));
        if(style==ClockStyle.DOTS){gap(block,8);View markLine=new View(activity);markLine.setBackground(rounded(accent(),2));block.addView(markLine,lp(28,3));}
        return block;
    }
    /**
     * Efek kaca pada jam: the frosted panel and its padding, for Klasik and the grid's clock block. With Hiasan Kosmik on
     * Kosmos, Nebula or Mars the palette's decoration (ClockGlassStyle) lies over the glass, under the clock.
     */
    void clockGlass(View panel){
        Drawable glass=activity.wallpapers.glassOrFill(panel,card(),65,true,R_LG+4);
        ClockGlassStyle style=ClockGlassStyle.forLook(activity.clockGlass,activity.decor(),activity.themeMode);
        panel.setBackground(style==null?glass:new LayerDrawable(new Drawable[]{glass,new ClockGlassDrawable(style,activity.getResources().getDisplayMetrics().density,dp(R_LG+4),dp(ClockGlassStyle.PAD_X),dp(ClockGlassStyle.PAD_Y))}));
        panel.setPadding(dp(ClockGlassStyle.PAD_X),dp(ClockGlassStyle.PAD_Y),dp(ClockGlassStyle.PAD_X),dp(ClockGlassStyle.PAD_Y));
    }
    void showHomeContent(){
        activity.wallpapers.beforeScreen(false);
        hideKeyboard();activity.dockBar.computeDockLayout();
        boolean defaultNow=activity.isDefault();
        if(activity.homeRoot!=null&&activity.defaultAtRender==defaultNow){activity.activateScreen(activity.homeRoot,false);renderFavorites();return;}
        activity.invalidateHome();activity.setScreen(false);activity.homeRoot=activity.root;activity.homeBuilds++;activity.lastFavoriteRender="";activity.lastRecentRender="";activity.lastDockRender="";activity.dockSlotViews.clear();
        activity.screen.setPadding(dp(16),dp(10),dp(16),dp(8));
        LinearLayout homeContent=vertical(),dockColumn=null;
        bindHomeSettingsLongPress(activity.screen);bindHomeSettingsLongPress(homeContent);
        if(activity.dockVertical){
            LinearLayout landscape=horizontal();landscape.setGravity(Gravity.TOP);
            dockColumn=vertical();dockColumn.setGravity(Gravity.CENTER);LinearLayout.LayoutParams side=lp(96,MATCH);
            if(activity.dockLeft){side.rightMargin=dp(10);landscape.addView(dockColumn,side);landscape.addView(homeContent,new LinearLayout.LayoutParams(0,MATCH,1));}
            else{landscape.addView(homeContent,new LinearLayout.LayoutParams(0,MATCH,1));side.leftMargin=dp(10);landscape.addView(dockColumn,side);}
            activity.screen.addView(landscape,lp(MATCH,MATCH));
        }else activity.screen.addView(homeContent,lp(MATCH,MATCH));
        LinearLayout top=horizontal();
        LinearLayout wordmark=vertical();TextView mark=text("",22,WHITE,true);mark.setLetterSpacing(-.04f);
        SpannableString word=new SpannableString("dot.");word.setSpan(new android.text.style.ForegroundColorSpan(accent()),3,4,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);mark.setText(word);wordmark.addView(mark);
        wordmark.setMinimumHeight(dp(48));wordmark.setGravity(Gravity.CENTER_VERTICAL);
        wordmark.setContentDescription(Lang.t("Dot Launcher. Tahan untuk membuka pengaturan launcher"));
        bindHomeSettingsLongPress(wordmark);bindHomeSettingsLongPress(top);
        top.addView(wordmark,new LinearLayout.LayoutParams(0,WRAP,1));homeContent.addView(top,lp(MATCH,WRAP));
        // Grid mode keeps this chrome; the clock and the middle come from the grid.
        boolean grid=activity.gridHome.active();
        if(activity.showClock&&!grid){
            gap(homeContent,16);
            LinearLayout timeBlock=clockBlock(clockStyle(),false);
            if(activity.clockGlass)clockGlass(timeBlock);
            bindHomeSettingsLongPress(timeBlock);homeContent.addView(timeBlock,lp(MATCH,WRAP));gap(homeContent,20);
        }else gap(homeContent,grid?4:12);
        activity.defaultAtRender=defaultNow;
        if(!activity.defaultAtRender){
            LinearLayout banner=horizontal();banner.setBackground(rounded(card(),R_MD));banner.setPadding(dp(16),dp(8),dp(8),dp(8));
            // Stack on narrow screens or large text so neither the note nor the button is cut off.
            android.content.res.Configuration config=activity.getResources().getConfiguration();boolean stacked=config.fontScale>1.15f||config.screenWidthDp<360;
            TextView note=text(Lang.t("Dot belum jadi launcher utama"),14,WHITE,false);TextView choose=pill(Lang.t("Jadikan utama"),INK,accent(),activity::chooseHome);choose.setTextSize(13);
            if(stacked){banner.setOrientation(LinearLayout.VERTICAL);banner.setPadding(dp(16),dp(12),dp(16),dp(8));banner.addView(note,lp(MATCH,WRAP));gap(banner,8);banner.addView(choose,lp(MATCH,WRAP));}
            else{banner.addView(note,new LinearLayout.LayoutParams(0,WRAP,1));banner.addView(choose,lp(WRAP,WRAP));}
            homeContent.addView(banner,lp(MATCH,WRAP));gap(homeContent,12);
        }
        if(grid){activity.pins=null;activity.recentRow=null;activity.gridHome.build(homeContent,top);}
        else{
        // Weighted central area keeps the dock and search at thumb height, even at large font scales.
        ScrollView content=new ScrollView(activity);activity.homeScroll=content;content.setFillViewport(true);content.setVerticalScrollBarEnabled(false);LinearLayout body=vertical();
        if(activity.widgetId>=0)activity.widgets.renderWidget(body);
        activity.pins=null;activity.recentRow=null;
        if(activity.showShortcuts){
            body.addView(sectionHeader(Lang.t("Pintasan"),Lang.t("Kelola"),()->activity.drawerScreen.openDrawerFilter(1)),lp(MATCH,WRAP));
            activity.pins=vertical();body.addView(activity.pins,lp(MATCH,WRAP));if(activity.showRecents)gap(body,16);
        }
        if(activity.showRecents){
            boolean recentTab=DrawerTabs.enabled(activity.drawerTabMask,DrawerTabs.RECENT);
            body.addView(sectionHeader(Lang.t("Terakhir dibuka"),recentTab?Lang.t("Lihat semua"):null,()->activity.drawerScreen.openDrawerFilter(2)),lp(MATCH,WRAP));
            activity.recentRow=horizontal();body.addView(activity.recentRow,lp(MATCH,WRAP));
        }
        // fillViewport makes the body cover the otherwise empty middle of Home.
        bindHomeSettingsLongPress(body);
        content.addView(body);homeContent.addView(content,new LinearLayout.LayoutParams(MATCH,0,1));
        }
        gap(homeContent,grid?4:8);
        // Swipe up only: a small comet above the Dock points up; the words too when Home has no search bar.
        if(DrawerAccess.swipe(activity.drawerAccess)&&!DrawerAccess.button(activity.drawerAccess)){
            boolean words=!activity.homeSearchEnabled;
            TextView hint=text(words?Lang.t("Geser ke atas untuk aplikasi"):"",12,MUTE,false);hint.setGravity(Gravity.CENTER);
            CometDrawable comet=new CometDrawable(accent());comet.setBounds(0,0,dp(30),dp(22));hint.setCompoundDrawablesRelative(null,null,comet,null);hint.setCompoundDrawablePadding(words?dp(6):0);hint.setContentDescription(Lang.t("Geser ke atas untuk membuka laci aplikasi"));hint.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            hint.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(host,info);info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(R.id.action_open_drawer,Lang.t("Buka laci aplikasi")));}@Override public boolean performAccessibilityAction(View host,int action,Bundle args){if(action==R.id.action_open_drawer){activity.drawerScreen.showDrawer(false);return true;}return super.performAccessibilityAction(host,action,args);}});
            hint.setGravity(Gravity.CENTER);LinearLayout.LayoutParams hintParams=lp(WRAP,words?36:30);hintParams.gravity=Gravity.CENTER_HORIZONTAL;homeContent.addView(hint,hintParams);
        }
        LinearLayout dockArea=activity.dockVertical?dockColumn:homeContent;
        activity.dock=activity.dockVertical?vertical():horizontal();activity.dock.setGravity(Gravity.CENTER);activity.dock.setPadding(dp(6),dp(4),dp(6),dp(4));
        activity.dock.setBackground(activity.wallpapers.glassOrFill(activity.dock,DockLayout.opaqueBlend(panel(),surface(),80),activity.dockTransparency,activity.dockGlass,28));
        if(cosmicDecor())activity.dock.setForeground(new EdgeGlowDrawable(accent(),dp(28),Math.max(1,dp(1.2f))));
        // Keep Home minimal. A background long press or Settings can enter edit mode.
        longPress(activity.dock,v->{activity.dockBar.setDockEdit(!activity.dockEdit);return true;});
        if(activity.dockVertical){dockArea.addView(activity.dock,new LinearLayout.LayoutParams(MATCH,0,1));}
        else{
            LinearLayout.LayoutParams dockParams=lp(DockLayout.dockWidth(activity.getResources().getConfiguration().screenWidthDp),DockLayout.dockHeight(activity.dockLabels));dockParams.gravity=Gravity.CENTER_HORIZONTAL;
            dockArea.addView(activity.dock,dockParams);
        }
        gap(homeContent,8);
        // Search belongs below the dock. The optional drawer icon is in the dock row itself.
        if(activity.homeSearchEnabled){
            LinearLayout finder=horizontal();finder.setGravity(Gravity.CENTER_VERTICAL);finder.setBackground(rounded(card(),R_PILL+4));finder.setPadding(dp(18),0,dp(16),0);
            finder.addView(icon(R.drawable.ic_search,secondary()),lp(20,20));
            TextView find=text(Lang.t("Cari aplikasi"),15,MUTE,false);find.setGravity(Gravity.CENTER_VERTICAL);find.setPadding(dp(12),0,0,0);finder.addView(find,new LinearLayout.LayoutParams(0,dp(56),1));
            finder.setContentDescription(Lang.t("Cari aplikasi"));press(finder,R_PILL+4,()->activity.drawerScreen.showDrawer(true));homeContent.addView(finder,lp(MATCH,56));
        }
        renderFavorites();
    }
    String appSignature(ArrayList<App> items){
        StringBuilder b=new StringBuilder().append(activity.iconGeneration).append('|').append(activity.showLabels);
        for(App a:items)b.append('|').append(a.key()).append(':').append(a.label).append(a.stub()?"~":"");return b.toString();
    }
    void renderFavorites(){
        if(activity.drawer||activity.settingsOpen||activity.dock==null)return;
        if(activity.gridHome.active()){activity.gridHome.render();activity.dockBar.renderDock();return;}
        ArrayList<App> selected=new ArrayList<>();
        for(String k:activity.favorites){App a=activity.find(k);if(a!=null&&!activity.hidden.contains(k)&&!activity.homeDock.containsApp(k))selected.add(a);}
        String favoriteSignature=appSignature(selected);
        if(!favoriteSignature.equals(activity.lastFavoriteRender)){
            activity.lastFavoriteRender=favoriteSignature;
            activity.appIcons.releaseTileRequests(activity.pins);
            if(activity.pins!=null){activity.pins.removeAllViews();int rows=selected.size()>4?2:1;
                for(int row=0;row<rows;row++){LinearLayout favoritesRow=horizontal();for(int col=0;col<4;col++){int i=row*4+col;addHomeSlot(favoritesRow,i<selected.size()?selected.get(i):null);}activity.pins.addView(favoritesRow,lp(MATCH,WRAP));}}
        }
        activity.dockBar.renderDock();
        if(activity.recentRow==null)return;
        ArrayList<App> recents=new ArrayList<>();
        for(String k:activity.recent){App a=activity.find(k);if(a!=null&&!activity.hidden.contains(k)){recents.add(a);if(recents.size()==4)break;}}
        String recentSignature=appSignature(recents);
        if(recentSignature.equals(activity.lastRecentRender))return;
        activity.lastRecentRender=recentSignature;activity.appIcons.releaseTileRequests(activity.recentRow);activity.recentRow.removeAllViews();
        int n=0;for(App a:recents){addHomeSlot(activity.recentRow,a);n++;}
        if(n==0){TextView hint=text(activity.recordHistory?Lang.t("Aplikasi yang dibuka lewat Dot muncul di sini."):Lang.t("Pencatatan riwayat nonaktif. Aktifkan di Aplikasi & data."),13,MUTE,false);hint.setPadding(dp(16),dp(14),dp(16),dp(14));hint.setBackground(rounded(card(),R_MD));activity.recentRow.addView(hint,lp(MATCH,WRAP));}
        else while(n++<4)activity.recentRow.addView(new View(activity),new LinearLayout.LayoutParams(0,activity.appIcons.tileHeight(true),1));
    }
    private void addHomeSlot(LinearLayout row,App a){
        View v;
        if(a==null){
            // Subtle dashed placeholder instead of a filled button, so empty slots do not compete with icons.
            FrameLayout plus=new FrameLayout(activity);GradientDrawable dash=new GradientDrawable();dash.setShape(GradientDrawable.OVAL);dash.setStroke(dp(1),palette().stroke,dp(4),dp(3));plus.setBackground(dash);
            plus.addView(emptySlotMark(),new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER));plus.setContentDescription(Lang.t("Tambah aplikasi favorit"));press(plus,24,()->activity.drawerScreen.openDrawerFilter(0));
            LinearLayout wrap=vertical();wrap.setGravity(Gravity.CENTER);wrap.addView(plus,lp(48,48));v=wrap;}
        else {v=activity.appIcons.appTile(a,true);press(v,()->activity.launch(a,v));longPress(v,x->{activity.appActions.appMenu(a);return true;});}
        row.addView(v,new LinearLayout.LayoutParams(0,activity.appIcons.tileHeight(true),1));
    }
}
