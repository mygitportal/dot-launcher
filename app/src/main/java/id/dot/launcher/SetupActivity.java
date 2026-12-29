package id.dot.launcher;
import android.app.Activity;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.*;

public class SetupActivity extends Activity {
    private static final int INK=0xFF10131C;
    private LauncherPalette p;private int theme;
    /** The photo_palette text the colours were read with: Dari foto follows it. */
    private String photo;
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable rounded(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    private TextView label(String s,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);v.setLineSpacing(0,1.15f);if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return v;
    }
    private TextView button(LinearLayout l,String s,boolean primary,View.OnClickListener action){
        TextView v=label(s,15,primary?INK:p.primary,true);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(52));v.setPadding(dp(16),dp(14),dp(16),dp(14));
        v.setBackground(rounded(primary?p.accent:p.panel,24));v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(0xFFFFFFFF,24)));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);l.addView(v,lp);v.setOnClickListener(action);v.setFocusable(true);return v;
    }
    private void step(LinearLayout col,int n,String title,String detail){
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setPadding(0,dp(10),0,dp(10));
        TextView num=label(String.valueOf(n),14,p.accent,true);num.setGravity(Gravity.CENTER);num.setBackground(rounded(p.panel,14));row.addView(num,new LinearLayout.LayoutParams(dp(28),dp(28)));
        LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);
        words.addView(label(title,16,p.primary,true));TextView d=label(detail,14,p.secondary,false);d.setPadding(0,dp(3),0,0);words.addView(d);
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,-2,1);wp.leftMargin=dp(14);row.addView(words,wp);col.addView(row);
    }
    private static int savedTheme(SharedPreferences prefs){return LauncherPalette.migrate(prefs.getInt("theme_mode",-1),prefs.getBoolean("alternate_theme",false));}
    @Override protected void onResume(){
        super.onResume();SharedPreferences prefs=getSharedPreferences("dot_home",MODE_PRIVATE);
        if(savedTheme(prefs)!=theme||theme==LauncherPalette.PHOTO&&!java.util.Objects.equals(PhotoPalette.text(prefs),photo))recreate();
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        Lang.use(getResources().getConfiguration().getLocales().get(0).getLanguage());
        SharedPreferences prefs=getSharedPreferences("dot_home",MODE_PRIVATE);
        // Dari foto's colours live in their pref: read before any colour is.
        photo=PhotoPalette.text(prefs);LauncherPalette.usePhoto(photo);
        theme=savedTheme(prefs);p=LauncherPalette.get(theme);
        getWindow().setBackgroundDrawable(new ColorDrawable(p.surface));getWindow().setStatusBarColor(p.surface);getWindow().setNavigationBarColor(p.surface);
        ScrollView sc=new ScrollView(this);LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);col.setPadding(dp(24),dp(40),dp(24),dp(24));col.setBackgroundColor(p.surface);sc.setFillViewport(true);sc.addView(col);setContentView(sc);
        TextView chip=label("BETA · POCO F7 / HYPEROS 3",11,p.secondary,true);chip.setLetterSpacing(.12f);col.addView(chip);
        SpannableString word=new SpannableString("dot.");word.setSpan(new ForegroundColorSpan(p.accent),3,4,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView title=label("",44,p.primary,true);title.setText(word);title.setLetterSpacing(-.03f);title.setPadding(0,dp(10),0,dp(4));col.addView(title);
        String version=SettingsScreen.versionName(this);
        col.addView(label(Lang.t("Launcher Android native yang ringan dan offline.")+(version.isEmpty()?"":" "+Lang.f("Versi %s.",version)),16,p.secondary,false));
        LinearLayout steps=new LinearLayout(this);steps.setOrientation(LinearLayout.VERTICAL);steps.setPadding(dp(16),dp(8),dp(16),dp(8));steps.setBackground(rounded(p.card,24));
        step(steps,1,Lang.t("Coba dulu"),Lang.t("Buka preview untuk mencoba Home, laci aplikasi, dan pencarian."));
        step(steps,2,Lang.t("Jadikan utama"),Lang.t("Pilih Dot sebagai launcher default jika sudah nyaman."));
        step(steps,3,Lang.t("Atur sesuka hati"),Lang.t("Tahan area kosong di Home atau tulisan dot. untuk membuka pengaturan."));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2);sp.topMargin=dp(24);sp.bottomMargin=dp(14);col.addView(steps,sp);
        button(col,Lang.t("Buka preview launcher"),true,v->{try{startActivity(new Intent(this,MainActivity.class));}catch(Exception ex){showError(ex.toString());}});
        button(col,Lang.t("Pilih launcher default"),false,v->{try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(Exception ex){startActivity(new Intent(Settings.ACTION_SETTINGS));}});
        View spacer=new View(this);col.addView(spacer,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout more=new LinearLayout(this);more.setOrientation(LinearLayout.VERTICAL);more.setPadding(0,dp(24),0,0);col.addView(more);
        button(more,Lang.t("Reset pengaturan Dot saja"),false,v->dialog().setTitle(Lang.t("Reset Dot saja?")).setMessage(Lang.t("Favorit, riwayat, widget, dan tema Dot akan direset. Aplikasi lain tidak berubah.")).setNegativeButton(Lang.t("Batal"),null).setPositiveButton("Reset",(d,w)->{try{new android.appwidget.AppWidgetHost(this,181).deleteHost();}catch(RuntimeException ignored){}getSharedPreferences("dot_home",MODE_PRIVATE).edit().clear().putLong("reset_epoch",System.currentTimeMillis()).apply();new java.io.File(getFilesDir(),"wallpaper.jpg").delete();Toast.makeText(this,Lang.t("Pengaturan Dot direset. Buka ulang Dot jika perlu."),Toast.LENGTH_LONG).show();recreate();}).show());
        String error=prefs.getString("last_error","");
        if(!error.isEmpty())button(more,Lang.t("Lihat detail error terakhir"),false,v->showError(error));
        TextView foot=label(Lang.t("Tanpa root · Offline · Widget perlu persetujuan sistem"),12,p.secondary,false);foot.setGravity(Gravity.CENTER);foot.setPadding(0,dp(18),0,0);more.addView(foot);
    }
    private android.app.AlertDialog.Builder dialog(){
        return new android.app.AlertDialog.Builder(this,Ui.dialogStyle(theme)){
            @Override public android.app.AlertDialog create(){
                android.app.AlertDialog d=super.create();
                d.setOnShowListener(x->{Window w=d.getWindow();if(w!=null)w.setBackgroundDrawable(new InsetDrawable(rounded(p.card,24),dp(16)));
                    for(int which:new int[]{android.app.AlertDialog.BUTTON_POSITIVE,android.app.AlertDialog.BUTTON_NEGATIVE}){Button btn=d.getButton(which);if(btn!=null)btn.setTextColor(p.accent);}});
                return d;
            }
        };
    }
    private void showError(String s){
        dialog().setTitle(Lang.t("Detail error")).setMessage(s)
            .setPositiveButton(Lang.t("Salin"),(d,w)->{((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot Launcher error",s));})
            .setNegativeButton(Lang.t("Tutup"),null).show();
    }
}
