package id.dot.launcher;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.*;
import static android.content.Context.INPUT_METHOD_SERVICE;
import static id.dot.launcher.MainActivity.REQ_WIDGET_BIND;
import static id.dot.launcher.MainActivity.REQ_WIDGET_CONFIG;

/** The Home widget: provider picker, binding, configuration and display. */
final class Widgets extends Ui {
    Widgets(MainActivity activity){super(activity);}
    /** Dot's widget host. forgetViews() unregisters every view created so far, so views nobody shows stop applying updates. */
    static final class Host extends AppWidgetHost {
        Host(Context context,int hostId){super(context,hostId);}
        void forgetViews(){clearViews();}
    }
    private AppWidgetHostView widgetView;
    private Bundle widgetOptions(){
        Bundle opts=new Bundle();int width=(int)(activity.getResources().getDisplayMetrics().widthPixels/activity.getResources().getDisplayMetrics().density)-48;
        opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,Math.max(100,width));opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,Math.max(100,width));
        opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,activity.widgetHeight);opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,activity.widgetHeight);opts.putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);return opts;
    }
    void renderWidget(LinearLayout body){
        body.addView(sectionHeader("Widget",Lang.t("Kelola"),this::manageWidget),lp(MATCH,WRAP));
        try{
            if(!activity.widgetsReady)throw new IllegalStateException("Widget service unavailable");
            AppWidgetProviderInfo info=activity.widgetManager.getAppWidgetInfo(activity.widgetId);if(info==null)throw new IllegalStateException("Widget provider unavailable");
            if(widgetView==null||widgetView.getAppWidgetId()!=activity.widgetId){widgetView=activity.widgetHost.createView(activity,activity.widgetId,info);}
            android.view.ViewParent old=widgetView.getParent();if(old instanceof android.view.ViewGroup)((android.view.ViewGroup)old).removeView(widgetView);
            widgetView.setBackground(rounded(card(),R_LG));widgetView.setClipToOutline(true);body.addView(widgetView,lp(MATCH,activity.widgetHeight));
            Bundle desired=widgetOptions(), current=activity.widgetManager.getAppWidgetOptions(activity.widgetId);
            if(current==null||current.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,-1)!=desired.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)||current.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,-1)!=desired.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT))activity.widgetManager.updateAppWidgetOptions(activity.widgetId,desired);
        }catch(RuntimeException ex){TextView error=text(Lang.t("Widget tidak tersedia. Ketuk Kelola untuk menghapus atau mengganti."),13,MUTE,false);error.setPadding(dp(16),dp(14),dp(16),dp(14));error.setBackground(rounded(card(),R_MD));body.addView(error,lp(MATCH,WRAP));android.util.Log.w("DotLauncher","Widget display unavailable",ex);}
        gap(body,16);
    }
    void manageWidget(){
        if(!activity.widgetsReady){toast(Lang.t("Layanan widget tidak tersedia"));return;}
        if(activity.widgetId<0){selectWidget();return;}
        String[] actions={Lang.f("Tinggi %d dp",120),Lang.f("Tinggi %d dp",180),Lang.f("Tinggi %d dp",240),Lang.t("Hapus widget")};
        dialog().setTitle(Lang.t("Widget home")).setItems(actions,(d,n)->{
            if(n==3){try{activity.widgetHost.deleteAppWidgetId(activity.widgetId);}catch(RuntimeException ignored){}activity.widgetId=-1;widgetView=null;activity.invalidateHome();activity.prefs.edit().remove("widget_id").apply();toast(Lang.t("Widget dihapus"));if(!activity.settingsOpen)activity.homeScreen.showHome();}
            else{activity.widgetHeight=new int[]{120,180,240}[n];activity.prefs.edit().putInt("widget_height",activity.widgetHeight).apply();activity.invalidateHome();if(!activity.settingsOpen)activity.homeScreen.showHome();}
        }).show();
    }
    private static final class WidgetChoice {
        final AppWidgetProviderInfo provider;
        final String title,app,pkg;
        final WidgetSearchIndex index;
        WidgetChoice(AppWidgetProviderInfo provider,String title,String app,String pkg){
            this.provider=provider;this.title=title;this.app=app;this.pkg=pkg;
            index=new WidgetSearchIndex(title,app,pkg);
        }
    }
    void selectWidget(){
        if(!activity.visible||!activity.widgetsReady)return;
        if(activity.pendingWidgetId>=0)cancelPendingWidget();
        final int request=++activity.widgetPickerRequest,epoch=activity.workEpoch;
        final View source=activity.root;
        if(activity.widgetPickerDialog!=null&&activity.widgetPickerDialog.isShowing())activity.widgetPickerDialog.dismiss();
        try{activity.loader.execute(()->{
            ArrayList<WidgetChoice> choices=new ArrayList<>();
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                activity.catalog.checkScanEpoch(epoch);
                PackageManager pm=activity.getPackageManager();
                HashMap<String,String> appsByPackage=new HashMap<>();
                List<AppWidgetProviderInfo> providers=activity.widgetManager.getInstalledProviders();
                if(providers!=null)for(AppWidgetProviderInfo info:providers){
                    activity.catalog.checkScanEpoch(epoch);
                    if(info==null||info.provider==null)continue;
                    String pkg=info.provider.getPackageName(),app=appsByPackage.get(pkg);
                    if(app==null){
                        try{CharSequence label=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0));app=label==null?pkg:label.toString();}
                        catch(PackageManager.NameNotFoundException|RuntimeException unavailable){app=pkg;}
                        appsByPackage.put(pkg,app);
                    }
                    String title;
                    try{CharSequence label=info.loadLabel(pm);title=label==null?app:label.toString();}
                    catch(RuntimeException unavailable){title=app;}
                    choices.add(new WidgetChoice(info,title,app,pkg));
                }
                Collator coll=Collator.getInstance();
                choices.sort((x,y)->{int c=coll.compare(x.app,y.app);if(c==0)c=coll.compare(x.title,y.title);return c!=0?c:x.provider.provider.flattenToString().compareTo(y.provider.provider.flattenToString());});
            }catch(CancellationException cancel){return;}catch(RuntimeException ex){android.util.Log.w("DotLauncher","Widget catalog unavailable",ex);}
            activity.runOnUiThread(()->{
                if(activity.isFinishing()||activity.isDestroyed()||activity.startupFailed||!BatteryPolicy.activeEpoch(activity.visible,activity.workEpoch,epoch)||request!=activity.widgetPickerRequest||activity.root!=source)return;
                if(choices.isEmpty()){toast(Lang.t("Tidak ada widget yang dapat dipilih"));return;}
                showWidgetPicker(choices);
            });
        });}catch(RejectedExecutionException ignored){toast(Lang.t("Pemilih widget tidak tersedia"));}
    }
    private void showWidgetPicker(ArrayList<WidgetChoice> choices){
        Dialog dialog=new Dialog(activity);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout page=vertical();page.setFocusableInTouchMode(true);page.setBackgroundColor(surface());page.setPadding(dp(18),dp(14),dp(18),dp(10));
        LinearLayout header=horizontal();cornerBtn(header,R.drawable.ic_close,Lang.t("Tutup pemilih widget"),dialog::dismiss);
        TextView heading=text(Lang.t("Pilih widget"),24,WHITE,true);LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(0,WRAP,1);hp.leftMargin=dp(8);header.addView(heading,hp);page.addView(header,lp(MATCH,WRAP));gap(page,14);
        SearchBox searchBox=searchBox(Lang.t("Cari aplikasi atau widget"));EditText field=searchBox.field;page.addView(searchBox.shell,lp(MATCH,52));gap(page,8);
        TextView count=text("",13,MUTE,false);count.setPadding(dp(4),dp(5),0,dp(7));page.addView(count,lp(MATCH,WRAP));
        FrameLayout results=new FrameLayout(activity);ListView list=new ListView(activity);list.setDivider(new ColorDrawable(LauncherPalette.get(activity.themeMode).stroke));list.setDividerHeight(dp(1));list.setSelector(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,R_SM)));list.setContentDescription(Lang.t("Daftar widget yang tersedia"));
        results.addView(list,new FrameLayout.LayoutParams(MATCH,MATCH));
        TextView empty=text(Lang.t("Tidak ada widget yang cocok.\nCoba kata kunci lain."),15,MUTE,false);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(20),dp(12),dp(20),dp(12));results.addView(empty,new FrameLayout.LayoutParams(MATCH,MATCH));list.setEmptyView(empty);
        page.addView(results,new LinearLayout.LayoutParams(MATCH,0,1));
        ArrayList<WidgetChoice> matches=new ArrayList<>(choices);
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return matches.size();}
            public Object getItem(int position){return matches.get(position);}
            public long getItemId(int position){return position;}
            public View getView(int position,View old,ViewGroup parent){
                LinearLayout row;
                if(old instanceof LinearLayout&&old.getTag() instanceof TextView[]){row=(LinearLayout)old;}
                else{
                    row=vertical();row.setPadding(dp(6),dp(12),dp(6),dp(12));row.setMinimumHeight(dp(68));
                    TextView title=text("",16,WHITE,true);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);row.addView(title,lp(MATCH,WRAP));gap(row,4);
                    TextView detail=text("",12,MUTE,false);detail.setMaxLines(2);detail.setEllipsize(TextUtils.TruncateAt.END);row.addView(detail,lp(MATCH,WRAP));row.setTag(new TextView[]{title,detail});
                }
                WidgetChoice choice=matches.get(position);TextView[] labels=(TextView[])row.getTag();
                labels[0].setText(choice.title);labels[1].setText(choice.app.equals(choice.pkg)?choice.pkg:choice.app+" · "+choice.pkg);
                row.setContentDescription(choice.title+", "+choice.app);return row;
            }
        };
        list.setAdapter(adapter);int total=matches.size();count.setText(Lang.n(total,"%d widget"));
        field.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int c,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int c){
                SearchIndex.Query q=new SearchIndex.Query(s.toString());matches.clear();
                if(q.empty())matches.addAll(choices);
                else{
                    TreeMap<Integer,ArrayList<WidgetChoice>> ranked=new TreeMap<>();
                    for(WidgetChoice choice:choices){int rank=choice.index.score(q);if(rank>=0)ranked.computeIfAbsent(rank,k->new ArrayList<>()).add(choice);}
                    for(ArrayList<WidgetChoice> bucket:ranked.values())matches.addAll(bucket);
                }
                adapter.notifyDataSetChanged();list.setSelection(0);count.setText(Lang.f("%d dari %d widget",matches.size(),choices.size()));
            }
            public void afterTextChanged(Editable e){}
        });
        field.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){InputMethodManager ime=(InputMethodManager)activity.getSystemService(INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(field.getWindowToken(),0);return true;}return false;});
        list.setOnItemClickListener((parent,view,position,id)->{
            if(position<0||position>=matches.size()||!activity.visible)return;
            WidgetChoice chosen=matches.get(position);
            dialog.dismiss();bindWidget(chosen.provider);
        });
        dialog.setContentView(page);dialog.setOnDismissListener(d->{if(activity.widgetPickerDialog==dialog)activity.widgetPickerDialog=null;});
        activity.widgetPickerDialog=dialog;dialog.show();activity.endBackPreview();
        Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawable(new ColorDrawable(surface()));window.setLayout(MATCH,MATCH);window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
        page.requestFocus();
    }
    private void bindWidget(AppWidgetProviderInfo info){
        try{
            activity.pendingWidgetId=activity.widgetHost.allocateAppWidgetId();activity.prefs.edit().putInt("pending_widget",activity.pendingWidgetId).apply();
            if(activity.widgetManager.bindAppWidgetIdIfAllowed(activity.pendingWidgetId,info.getProfile(),info.provider,widgetOptions()))configurePendingWidget();
            else{
                Intent request=new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
                request.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,activity.pendingWidgetId);request.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,info.provider);request.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE,info.getProfile());request.putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS,widgetOptions());
                activity.startActivityForResult(request,REQ_WIDGET_BIND);
            }
        }catch(RuntimeException ex){cancelPendingWidget();toast(Lang.t("HyperOS belum mengizinkan widget ini."));}
    }
    void configurePendingWidget(){
        try{AppWidgetProviderInfo info=activity.widgetManager.getAppWidgetInfo(activity.pendingWidgetId);if(info==null){cancelPendingWidget();toast(Lang.t("Binding widget gagal"));return;}
            if(info.configure!=null)activity.widgetHost.startAppWidgetConfigureActivityForResult(activity,activity.pendingWidgetId,0,REQ_WIDGET_CONFIG,null);
            else finishPendingWidget();
        }catch(RuntimeException ex){cancelPendingWidget();toast(Lang.t("Konfigurasi widget tidak tersedia."));}
    }
    void finishPendingWidget(){
        if(activity.pendingWidgetId<0)return;
        try{if(activity.widgetManager.getAppWidgetInfo(activity.pendingWidgetId)==null){cancelPendingWidget();toast(Lang.t("Widget tidak terikat."));return;}}catch(RuntimeException ex){cancelPendingWidget();toast(Lang.t("Widget gagal dimuat."));return;}
        // The grid places any number of widgets; Klasik keeps its single widget_id.
        if(activity.gridHome.active()){int id=activity.pendingWidgetId;activity.pendingWidgetId=-1;activity.prefs.edit().remove("pending_widget").apply();activity.gridHome.placeWidget(id);return;}
        activity.widgetId=activity.pendingWidgetId;activity.pendingWidgetId=-1;widgetView=null;activity.invalidateHome();activity.prefs.edit().putInt("widget_id",activity.widgetId).remove("pending_widget").apply();activity.homeScreen.showHome();
    }
    /** The next Klasik render creates a new view, so it receives the widget's updates again. */
    void forgetView(){widgetView=null;}
    /** Whether a screen point is on Klasik Home's widget, as it shows now. */
    boolean touches(float rawX,float rawY){
        AppWidgetHostView v=widgetView;if(v==null||!v.isAttachedToWindow()||!v.isShown())return false;
        int[] at=new int[2];v.getLocationOnScreen(at);
        return rawX>=at[0]&&rawX<at[0]+v.getWidth()&&rawY>=at[1]&&rawY<at[1]+v.getHeight();
    }
    void cancelPendingWidget(){if(activity.pendingWidgetId>=0){try{if(activity.widgetHost!=null)activity.widgetHost.deleteAppWidgetId(activity.pendingWidgetId);}catch(RuntimeException ignored){}activity.pendingWidgetId=-1;activity.prefs.edit().remove("pending_widget").apply();}}
}
