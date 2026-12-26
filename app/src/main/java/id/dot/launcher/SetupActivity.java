package id.dot.launcher;
import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;

public class SetupActivity extends Activity {
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private TextView label(String s,int size,int color){
        TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);return v;
    }
    private void button(LinearLayout l,String s,int bg,int fg,View.OnClickListener action){
        TextView v=label(s,16,fg);v.setGravity(Gravity.CENTER);v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setPadding(dp(12),dp(15),dp(12),dp(15));
        GradientDrawable g=new GradientDrawable();g.setColor(bg);g.setCornerRadius(dp(18));v.setBackground(g);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(14);l.addView(v,p);v.setOnClickListener(action);v.setFocusable(true);
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);ScrollView sc=new ScrollView(this);LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);col.setPadding(dp(24),dp(32),dp(24),dp(24));col.setBackgroundColor(0xFF10131C);sc.setFillViewport(true);sc.addView(col);setContentView(sc);
        TextView chip=label("●  DOT / POCO F7",14,0xFFB7CCFF);chip.setLetterSpacing(.11f);col.addView(chip);
        TextView title=label("Dot Launcher",36,Color.WHITE);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);col.addView(title);
        TextView body=label("Versi 3.8 · Widget Search\n\nCoba home screen dulu sebelum menjadikannya launcher default. Tahan area kosong di Home atau tulisan dot. untuk membuka pengaturan. Mode warna solid untuk mencegah tumpang tindih pada HyperOS.",16,0xFFA6B1C6);col.addView(body);
        button(col,"Buka preview launcher",0xFFB7CCFF,0xFF10131C,v->{try{startActivity(new Intent(this,MainActivity.class));}catch(Exception ex){showError(ex.toString());}});
        button(col,"Pilih launcher default",0xFF20283A,Color.WHITE,v->{try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(Exception ex){startActivity(new Intent(Settings.ACTION_SETTINGS));}});
        button(col,"Reset pengaturan Dot saja",0xFF20283A,Color.WHITE,v->{new android.app.AlertDialog.Builder(this).setTitle("Reset Dot saja?").setMessage("Favorit, riwayat, widget, dan tema Dot akan direset. Aplikasi lain tidak berubah.").setNegativeButton("Batal",null).setPositiveButton("Reset",(d,w)->{try{new android.appwidget.AppWidgetHost(this,181).deleteHost();}catch(RuntimeException ignored){}getSharedPreferences("dot_home",MODE_PRIVATE).edit().clear().putLong("reset_epoch",System.currentTimeMillis()).apply();Toast.makeText(this,"Pengaturan Dot direset. Buka ulang Dot jika perlu.",Toast.LENGTH_LONG).show();}).show();});
        String error=getSharedPreferences("dot_home",MODE_PRIVATE).getString("last_error","");
        if(!error.isEmpty())button(col,"Lihat detail error terakhir",0xFF20283A,Color.WHITE,v->showError(error));
        TextView foot=label("\nTanpa root · Offline · Widget perlu persetujuan",13,0xFFA6B1C6);col.addView(foot);
    }
    private void showError(String s){
        new android.app.AlertDialog.Builder(this).setTitle("Detail error").setMessage(s)
            .setPositiveButton("Salin",(d,w)->{((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot Launcher error",s));})
            .setNegativeButton("Tutup",null).show();
    }
}
