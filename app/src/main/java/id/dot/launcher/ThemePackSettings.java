package id.dot.launcher;

import android.content.SharedPreferences;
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
    /** Where the row was scrolled, kept while Settings draws the page again; -1 starts at the pack in use. */
    private int rowScroll=-1;

    /** The pack whose seven values are in effect now, derived defaults included, or null for Kustom. */
    ThemePacks.Pack active(){
        return ThemePacks.match(activity.themeMode,activity.homeScreen.clockStyle(),activity.backdropMode(),activity.decor(),activity.dockGlass,activity.dockTransparency,activity.motionStyle);
    }
    private ThemePacks.Undo snapshot(){
        try{return ThemePacks.parseUndo(activity.prefs.getString("pack_undo",null));}catch(ClassCastException e){return null;}
    }
    /** Leaving Settings: the small skies of the previews go, and the row starts at the pack in use next time. */
    void release(){PackPreview.releaseSkies();rowScroll=-1;}

    /** The PAKET TEMA card. redraw: the page is drawn again in place, so the row keeps its scroll. */
    void card(LinearLayout body,boolean redraw){
        LinearLayout group=settingsCard(body,"PAKET TEMA");
        ThemePacks.Pack active=active();
        boolean hour24=android.text.format.DateFormat.is24HourFormat(activity);float density=activity.getResources().getDisplayMetrics().density;
        HorizontalScrollView scroll=new HorizontalScrollView(activity);scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row=horizontal();row.setGravity(Gravity.TOP);row.setPadding(0,dp(8),0,dp(2));
        int activeIndex=-1;
        for(int i=0;i<ThemePacks.PACKS.length;i++){
            ThemePacks.Pack pack=ThemePacks.PACKS[i];boolean on=pack==active;if(on)activeIndex=i;
            LinearLayout item=vertical();item.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout frame=new FrameLayout(activity);
            View preview=new View(activity);preview.setBackground(new PackPreview(pack,density,hour24));preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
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
            item.setContentDescription("Paket "+pack.name+(on?", dipakai":""));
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
        if(active==null){TextView custom=text("Kustom · tema, jam atau latar sudah diubah",13,MUTE,false);custom.setPadding(dp(2),dp(6),dp(2),dp(4));group.addView(custom,lp(MATCH,WRAP));}
        ThemePacks.Undo undo=snapshot();
        if(undo!=null)settingRow(group,"Kembalikan tampilan sebelumnya","Warna, jam, latar, Dock, hiasan dan gerak seperti sebelumnya",this::undo);
    }

    /** A larger preview, what the pack is and what it changes, and Pakai. */
    void openSheet(ThemePacks.Pack pack){
        boolean on=pack==active();
        LinearLayout body=vertical();body.setGravity(Gravity.CENTER_HORIZONTAL);
        View preview=new View(activity);preview.setBackground(new PackPreview(pack,activity.getResources().getDisplayMetrics().density,android.text.format.DateFormat.is24HourFormat(activity)));
        preview.setContentDescription("Pratinjau paket "+pack.name);
        LinearLayout.LayoutParams pp=lp(132,231);pp.gravity=Gravity.CENTER_HORIZONTAL;body.addView(preview,pp);gap(body,16);
        TextView name=text(pack.name,22,WHITE,true);name.setGravity(Gravity.CENTER);body.addView(name,lp(MATCH,WRAP));gap(body,6);
        TextView about=text(pack.description,14,MUTE,false);about.setGravity(Gravity.CENTER);body.addView(about,lp(MATCH,WRAP));gap(body,14);
        TextView changes=text(ThemePacks.changes(pack),13,WHITE,false);changes.setGravity(Gravity.CENTER);changes.setLineSpacing(dp(3),1f);
        changes.setPadding(dp(14),dp(10),dp(14),dp(10));changes.setBackground(rounded(panel(),R_MD));body.addView(changes,lp(MATCH,WRAP));
        // A pack never touches the photo: it is still there for Foto saya.
        if(pack.backdrop!=WallpaperPolicy.BACKDROP_PHOTO&&activity.photoSaved){gap(body,8);TextView keep=text("Foto wallpaper Anda tidak dihapus.",12,MUTE,false);keep.setGravity(Gravity.CENTER);body.addView(keep,lp(MATCH,WRAP));}
        gap(body,16);
        TextView action;
        if(on){action=pill("Sedang dipakai",secondary(),panel(),()->{});action.setClickable(false);action.setFocusable(false);action.setForeground(null);}
        else{action=pill("Pakai",INK,accent(),dismissThen(()->apply(pack)));action.setContentDescription("Pakai paket "+pack.name);}
        body.addView(action,lp(MATCH,WRAP));
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);
        sheet("Paket "+pack.name,scroll,false);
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
        Wallpapers.latarChanged();changed();toast("Paket "+pack.name+" dipakai");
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
        Wallpapers.latarChanged();changed();toast("Tampilan sebelum "+undo.name+" dikembalikan");
    }
    /** The fields follow the prefs just written; Home, the Drawer, the backdrop, the bars and this page follow the fields. */
    private void changed(){activity.readLook();activity.lookChanged();activity.settingsScreen.redisplaySettings();}
}
