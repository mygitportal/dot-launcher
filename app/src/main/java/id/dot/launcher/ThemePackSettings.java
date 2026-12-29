package id.dot.launcher;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.Map;

/** Paket tema on Tampilan: the row of pack cards, the pack sheet, and applying and undoing a pack. */
final class ThemePackSettings extends Ui {
    ThemePackSettings(MainActivity activity){super(activity);}
    /** A card's width and the gap after it, in dp. */
    private static final int CARD=96,GAP=10;
    /** The sheet's preview in dp. Preview skies are painted once at this size; the cards draw them scaled down. */
    private static final int SHEET_W=132,SHEET_H=231;
    /** Where the row was scrolled, kept while Settings draws the page again; -1 starts at the pack in use. */
    private int rowScroll=-1;
    /** The previews on Tampilan and in an open pack sheet, until they leave the window: the minute tick redraws them and a painted sky goes to them. */
    private final java.util.ArrayList<View> previews=new java.util.ArrayList<>();
    private final View.OnAttachStateChangeListener leaving=new View.OnAttachStateChangeListener(){
        @Override public void onViewAttachedToWindow(View v){}
        @Override public void onViewDetachedFromWindow(View v){previews.remove(v);}
    };
    /** Small skies by pack id while Settings is open, and the packs whose sky is being painted. */
    private final java.util.HashMap<String,Bitmap> skies=new java.util.HashMap<>();
    private final java.util.HashSet<String> painting=new java.util.HashSet<>();
    /** Counts Settings visits (release); a sky painted for an earlier visit is not kept. The loader reads it. */
    private volatile int visit;

    /** The pack whose seven values are in effect now, derived defaults included, or null for Kustom. */
    ThemePacks.Pack active(){
        return ThemePacks.match(activity.themeMode,activity.homeScreen.clockStyle(),activity.backdropMode(),activity.decor(),activity.dockGlass,activity.dockTransparency,activity.motionStyle);
    }
    /** Tampilan shows Kembalikan tampilan sebelumnya: a pack's undo snapshot is kept. */
    boolean canUndo(){return snapshot()!=null;}
    private ThemePacks.Undo snapshot(){
        try{return ThemePacks.parseUndo(activity.prefs.getString("pack_undo",null));}catch(ClassCastException e){return null;}
    }
    /** Leaving Settings: the clock tick stops, the small skies go, and the row starts at the pack in use next time. */
    void release(){stopClock();previews.clear();skies.clear();painting.clear();visit++;rowScroll=-1;}

    /** A preview of pack. A Langit pack shows its small sky once painted off the main thread, the surface and two glows until then. */
    private View preview(ThemePacks.Pack pack,float density,boolean hour24){
        PackPreview drawn=new PackPreview(Look.of(pack),density,hour24);
        View view=new View(activity);view.setBackground(drawn);
        if(pack.backdrop==WallpaperPolicy.BACKDROP_SKY){Bitmap sky=skies.get(pack.id);if(sky!=null)drawn.setBackdrop(sky);else paintSky(pack,density);}
        keepTime(view);
        return view;
    }
    /** A preview on Tampilan with a clock, the packs' or TAMPILAN SEKARANG's: the minute tick redraws it until it leaves the window. */
    void keepTime(View preview){previews.add(preview);preview.addOnAttachStateChangeListener(leaving);}
    /** Paints pack's small sky on the loader thread at the sheet's size, kept for this Settings visit. */
    private void paintSky(ThemePacks.Pack pack,float density){
        if(!painting.add(pack.id))return;
        final int width=dp(SHEET_W),height=dp(SHEET_H),asked=visit;
        try{
            activity.loader.execute(()->{
                if(asked!=visit)return;
                final Bitmap made=PackPreview.paintSky(pack,width,height,density);
                activity.runOnUiThread(()->{
                    // Settings closed meanwhile: not kept.
                    if(asked!=visit||activity.isDestroyed())return;
                    painting.remove(pack.id);
                    if(made==null)return;
                    skies.put(pack.id,made);
                    for(View v:previews)if(v.getBackground() instanceof PackPreview&&((PackPreview)v.getBackground()).look.pack==pack)((PackPreview)v.getBackground()).setBackdrop(made);
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException e){painting.remove(pack.id);}
    }
    /** Redraws the previews' clocks just after each minute starts while Tampilan shows: one Runnable, posted for the next minute only. */
    private final Runnable minuteTick=this::tick;
    private void tick(){for(View v:previews)v.invalidate();startClock();}
    private void startClock(){activity.mainHandler.removeCallbacks(minuteTick);activity.mainHandler.postDelayed(minuteTick,ThemePacks.untilNextMinute(System.currentTimeMillis()));}
    /** A Settings page is drawn (Tampilan starts the tick again), Settings closes or the activity pauses: nothing stays posted. */
    void stopClock(){activity.mainHandler.removeCallbacks(minuteTick);}
    /** onResume with Tampilan showing: the clocks catch up at once, then tick again. */
    void resumeClock(){if(activity.settingsOpen&&activity.settingsPage==3&&!previews.isEmpty())tick();}

    /** The PAKET TEMA card. redraw: the page is drawn again in place, so the row keeps its scroll. */
    void card(LinearLayout body,boolean redraw){
        LinearLayout group=settingsCard(body,Lang.t("PAKET TEMA"));
        ThemePacks.Pack active=active();
        boolean hour24=android.text.format.DateFormat.is24HourFormat(activity);float density=activity.getResources().getDisplayMetrics().density;
        HorizontalScrollView scroll=new HorizontalScrollView(activity);scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row=horizontal();row.setGravity(Gravity.TOP);row.setPadding(0,dp(8),0,dp(2));
        int activeIndex=-1;
        for(int i=0;i<ThemePacks.PACKS.length;i++){
            ThemePacks.Pack pack=ThemePacks.PACKS[i];boolean on=pack==active;if(on)activeIndex=i;
            LinearLayout item=vertical();item.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout frame=new FrameLayout(activity);
            View preview=preview(pack,density,hour24);preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            frame.addView(preview,new FrameLayout.LayoutParams(MATCH,MATCH));
            if(on){
                GradientDrawable ring=new GradientDrawable();ring.setCornerRadius(dp(14));ring.setStroke(dp(2),accent());frame.setForeground(ring);
                FrameLayout badge=new FrameLayout(activity);GradientDrawable dot=new GradientDrawable();dot.setShape(GradientDrawable.OVAL);dot.setColor(accent());badge.setBackground(dot);
                badge.addView(icon(R.drawable.ic_check,INK),new FrameLayout.LayoutParams(dp(14),dp(14),Gravity.CENTER));
                FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.TOP|Gravity.END);bp.topMargin=dp(6);bp.rightMargin=dp(6);frame.addView(badge,bp);
            }
            item.addView(frame,lp(CARD,168));
            TextView name=text(pack.name,13,on?WHITE:MUTE,on);name.setGravity(Gravity.CENTER);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);name.setPadding(0,dp(8),0,dp(4));
            item.addView(name,lp(CARD,WRAP));
            item.setContentDescription(Lang.f("Paket %s",pack.name)+(on?Lang.t(", dipakai"):""));
            press(item,R_MD,()->openSheet(pack));
            LinearLayout.LayoutParams ip=lp(WRAP,WRAP);if(i<ThemePacks.PACKS.length-1)ip.rightMargin=dp(GAP);row.addView(item,ip);
        }
        scroll.addView(row);group.addView(scroll,lp(MATCH,WRAP));
        // After layout, so the row has its width: back where it was, or with the pack in use in the middle.
        final int kept=redraw?rowScroll:-1,centre=activeIndex<0?0:activeIndex*dp(CARD+GAP)+dp(CARD)/2;
        rowScroll=kept;
        scroll.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){
            @Override public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){
                v.removeOnLayoutChangeListener(this);
                int x=kept>=0?kept:Math.max(0,centre-v.getWidth()/2);if(x>0)v.scrollTo(x,0);
            }
        });
        scroll.setOnScrollChangeListener((v,x,y,ox,oy)->rowScroll=x);
        startClock();
        if(active==null){TextView custom=text(Lang.t("Kustom · tidak sama persis dengan paket mana pun"),13,MUTE,false);custom.setPadding(dp(2),dp(6),dp(2),dp(4));group.addView(custom,lp(MATCH,WRAP));}
        ThemePacks.Undo undo=snapshot();
        if(undo!=null)settingRow(group,Lang.t("Kembalikan tampilan sebelumnya"),Lang.t("Warna, jam, latar, Dock, hiasan dan gerak seperti sebelumnya"),this::undo);
    }

    /** A larger preview, what the pack is and what it changes, and Pakai. */
    void openSheet(ThemePacks.Pack pack){
        boolean on=pack==active();
        LinearLayout body=vertical();body.setGravity(Gravity.CENTER_HORIZONTAL);
        View preview=preview(pack,activity.getResources().getDisplayMetrics().density,android.text.format.DateFormat.is24HourFormat(activity));
        preview.setContentDescription(Lang.f("Pratinjau paket %s",pack.name));
        LinearLayout.LayoutParams pp=lp(SHEET_W,SHEET_H);pp.gravity=Gravity.CENTER_HORIZONTAL;body.addView(preview,pp);gap(body,16);
        TextView name=text(pack.name,22,WHITE,true);name.setGravity(Gravity.CENTER);body.addView(name,lp(MATCH,WRAP));gap(body,6);
        TextView about=text(Lang.t(pack.description),14,MUTE,false);about.setGravity(Gravity.CENTER);body.addView(about,lp(MATCH,WRAP));gap(body,14);
        TextView changes=text(ThemePacks.changes(pack),13,WHITE,false);changes.setGravity(Gravity.CENTER);changes.setLineSpacing(dp(3),1f);
        changes.setPadding(dp(14),dp(10),dp(14),dp(10));changes.setBackground(rounded(panel(),R_MD));body.addView(changes,lp(MATCH,WRAP));
        // A pack never touches the photo: it is still there for Foto saya.
        if(pack.backdrop!=WallpaperPolicy.BACKDROP_PHOTO&&activity.photoSaved){gap(body,8);TextView keep=text(Lang.t("Foto wallpaper Anda tidak dihapus."),12,MUTE,false);keep.setGravity(Gravity.CENTER);body.addView(keep,lp(MATCH,WRAP));}
        gap(body,16);
        TextView action;
        if(on){action=pill(Lang.t("Sedang dipakai"),secondary(),panel(),()->{});action.setClickable(false);action.setFocusable(false);action.setForeground(null);}
        else{action=pill(Lang.t("Pakai"),INK,accent(),dismissThen(()->apply(pack)));action.setContentDescription(Lang.f("Pakai paket %s",pack.name));}
        body.addView(action,lp(MATCH,WRAP));
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);
        sheet(Lang.f("Paket %s",pack.name),scroll,false);
    }

    /**
     * Writes the pack. The one undo snapshot keeps the user's own look: what the seven prefs hold now (present or absent)
     * is saved only when that look matches no pack or there is no snapshot yet (ThemePacks.undoAfterApply).
     */
    void apply(ThemePacks.Pack pack){
        if(activity.startupFailed)return;
        Map<String,?> all=activity.prefs.getAll();Object[] before=new Object[ThemePacks.KEYS.length];
        for(int i=0;i<before.length;i++)before[i]=all.get(ThemePacks.KEYS[i]);
        Object kept=all.get("pack_undo");
        activity.prefs.edit().putString("pack_undo",ThemePacks.undoAfterApply(pack,active(),kept instanceof String?(String)kept:null,before))
            .putInt("theme_mode",pack.palette).putInt("clock_style",pack.clock).putInt("backdrop_mode",pack.backdrop).putInt("decor",pack.decor)
            .putBoolean("dock_glass",pack.glass).putInt("dock_transparency",pack.transparency).putInt("motion_style",pack.motion).apply();
        Wallpapers.latarChanged();changed();toast(Lang.f("Paket %s dipakai",pack.name));
    }
    /** Puts the seven prefs back exactly as the snapshot has them, removing the ones that were absent, and drops it. */
    private void undo(){
        ThemePacks.Undo undo=snapshot();
        SharedPreferences.Editor edit=activity.prefs.edit().remove("pack_undo");
        if(undo!=null)for(int i=0;i<ThemePacks.KEYS.length;i++){
            String key=ThemePacks.KEYS[i];Object value=undo.values[i];
            if(value==null)edit.remove(key);else if(value instanceof Boolean)edit.putBoolean(key,(Boolean)value);else edit.putInt(key,(Integer)value);
        }
        edit.apply();
        if(undo==null){activity.settingsScreen.redisplaySettings();return;}
        Wallpapers.latarChanged();changed();toast(Lang.f("Tampilan sebelum %s dikembalikan",undo.name));
    }
    /** The fields follow the prefs just written; Home, the Drawer, the backdrop, the bars and this page follow the fields. */
    private void changed(){activity.readLook();activity.lookChanged();activity.settingsScreen.redisplaySettings();}
}
