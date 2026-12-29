package id.dot.launcher;

import android.graphics.Color;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import org.json.*;
import id.dot.launcher.AppIcons.Tile;
import static android.content.Context.INPUT_METHOD_SERVICE;

/** Folder popups and menus for Dock and Drawer folders, and the searchable app pickers. */
final class FolderSheets extends Ui {
    FolderSheets(MainActivity activity){super(activity);}
    private void openFolder(DockModel.Folder folder){openFolder(folder,null);}
    private ArrayList<App> visibleApps(Collection<String> keys){
        ArrayList<App> list=new ArrayList<>();for(String key:keys){App a=activity.find(key);if(a!=null&&!activity.hidden.contains(key))list.add(a);}return list;
    }
    void openFolder(DockModel.Folder folder,View origin){
        showFolderPopup(folder.name,visibleApps(folder.apps),origin,
            name->{if(!name.isEmpty()&&!name.equals(folder.name)){folder.name=name.substring(0,Math.min(DrawerFolders.MAX_NAME,name.length()));activity.dockBar.dockChanged();}},
            ()->editDockFolder(folder.id),()->folderMenu(folder));
    }
    private void editDockFolder(String id){
        DockModel.Folder folder=activity.homeDock.folder(id);if(folder==null)return;
        pickApps(Lang.t("Atur aplikasi"),Lang.t("Simpan"),null,folder.apps,DockModel.MAX_FOLDER,(name,keys)->{
            activity.homeDock.setFolderApps(id,keys);activity.dockBar.dockChanged();DockModel.Folder now=activity.homeDock.folder(id);if(now!=null)openFolder(now,null);
        });
    }
    void folderMenu(DockModel.Folder folder){
        folderActions(folder.name,()->openFolder(folder,null),()->editDockFolder(folder.id),
            ()->askFolderName(Lang.t("Ubah nama folder"),folder.name,name->{folder.name=DrawerFolders.clean(name);activity.dockBar.dockChanged();}),
            ()->dialog().setTitle(Lang.f("Hapus folder %s?",folder.name)).setMessage(Lang.t("Hanya menghapus pintasan Dock, bukan aplikasinya.")).setNegativeButton(Lang.t("Batal"),null).setPositiveButton(Lang.t("Hapus"),(d,w)->{activity.homeDock.remove(folder.id);activity.dockBar.dockChanged();}).show());
    }
    ArrayList<App> folderApps(DrawerFolders.Folder folder){
        ArrayList<App> list=new ArrayList<>();for(String key:folder.apps){App a=activity.find(key);if(a!=null&&!activity.hidden.contains(key))list.add(a);}
        list.sort((x,y)->x.label.compareToIgnoreCase(y.label));return list;
    }
    void saveFolders(){
        JSONArray list=new JSONArray();
        try{for(DrawerFolders.Folder f:activity.drawerFolders.all())list.put(new JSONObject().put("id",f.id).put("name",f.name).put("apps",new JSONArray(f.apps)));}catch(JSONException ignored){}
        activity.prefs.edit().putString("drawer_folders",list.toString()).apply();
    }
    void foldersChanged(){saveFolders();activity.refreshVisible();}
    private void openDrawerFolder(String id){openDrawerFolder(id,null);}
    void openDrawerFolder(String id,View origin){
        DrawerFolders.Folder folder=activity.drawerFolders.get(id);if(folder==null)return;
        showFolderPopup(folder.name,folderApps(folder),origin,
            name->{if(!name.isEmpty()&&!name.equals(folder.name)){activity.drawerFolders.rename(id,name);foldersChanged();}},
            ()->editDrawerFolder(id),()->drawerFolderMenu(id));
    }
    private void editDrawerFolder(String id){
        DrawerFolders.Folder folder=activity.drawerFolders.get(id);if(folder==null)return;
        pickApps(Lang.t("Atur aplikasi"),Lang.t("Simpan"),null,folder.apps,DrawerFolders.MAX_APPS,(name,keys)->{activity.drawerFolders.set(id,folder.name,keys);foldersChanged();openDrawerFolder(id,null);});
    }
    void drawerFolderMenu(String id){
        DrawerFolders.Folder folder=activity.drawerFolders.get(id);if(folder==null)return;
        folderActions(folder.name,()->openDrawerFolder(id,null),()->editDrawerFolder(id),
            ()->askFolderName(Lang.t("Ubah nama folder"),folder.name,name->{activity.drawerFolders.rename(id,name);foldersChanged();}),
            ()->dialog().setTitle(Lang.f("Hapus folder %s?",folder.name)).setMessage(Lang.t("Aplikasinya kembali ke daftar. Tidak ada aplikasi yang dihapus.")).setNegativeButton(Lang.t("Batal"),null).setPositiveButton(Lang.t("Hapus"),(d,w)->{activity.drawerFolders.delete(id);foldersChanged();}).show());
    }
    void folderActions(String name,Runnable open,Runnable edit,Runnable rename,Runnable delete){
        LinearLayout body=vertical();TextView title=text(name,20,WHITE,true);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);body.addView(title,lp(MATCH,WRAP));gap(body,10);
        sheetRow(body,R.drawable.ic_folder,Lang.t("Buka folder"),open);
        sheetRow(body,R.drawable.ic_plus,Lang.t("Atur aplikasi"),edit);
        sheetRow(body,R.drawable.ic_edit,Lang.t("Ubah nama"),rename);
        sheetRow(body,R.drawable.ic_close,Lang.t("Hapus folder"),delete);
        sheet(name,body,false);
    }
    /** Centered folder card that grows out of the tapped icon. The title is editable in place. */
    void showFolderPopup(String name,ArrayList<App> members,View origin,java.util.function.Consumer<String> rename,Runnable addApps,Runnable more){
        dismissSheet();
        SheetDialog d=new SheetDialog();d.popup=true;d.requestWindowFeature(Window.FEATURE_NO_TITLE);d.setTitle(name);
        LinearLayout box=vertical();box.setBackground(rounded(card(),28));box.setPadding(dp(14),dp(12),dp(14),dp(14));box.setFocusableInTouchMode(true);
        LinearLayout head=horizontal();
        EditText title=new EditText(activity);title.setText(name);title.setSingleLine(true);title.setTextSize(20);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));title.setTextColor(primary());title.setBackgroundColor(Color.TRANSPARENT);title.setPadding(dp(8),0,dp(8),0);
        title.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);title.setContentDescription(Lang.t("Nama folder, ketuk untuk mengubah"));
        final Runnable commit=()->rename.accept(title.getText().toString().trim());
        title.setOnEditorActionListener((v,id,event)->{InputMethodManager ime=(InputMethodManager)activity.getSystemService(INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(v.getWindowToken(),0);box.requestFocus();commit.run();return true;});
        head.addView(title,new LinearLayout.LayoutParams(0,WRAP,1));
        head.addView(iconButton(R.drawable.ic_tune,Lang.t("Opsi folder"),secondary(),()->{commit.run();dismissSheet();more.run();}),lp(48,48));
        box.addView(head,lp(MATCH,WRAP));gap(box,6);
        android.content.res.Configuration config=activity.getResources().getConfiguration();float font=config.fontScale;
        int columns=config.screenWidthDp<340||font>1.3f?3:4,cellHeight=dp(90+16*Math.max(0f,font-1f)),cells=members.size()+1,rows=(cells+columns-1)/columns;
        LinearLayout list=vertical();
        for(int r=0;r<rows;r++){
            LinearLayout row=horizontal();
            for(int c=0;c<columns;c++){
                int i=r*columns+c;View cell;
                if(i<members.size()){
                    App a=members.get(i);Tile t=activity.appIcons.createTile(true);t.title.setVisibility(View.VISIBLE);activity.appIcons.bindTile(t,a);cell=t.view;
                    press(cell,()->{commit.run();dismissSheet();activity.launch(a);});longPress(cell,x->{commit.run();dismissSheet();activity.appActions.appMenu(a);return true;});
                }else if(i==members.size()){
                    LinearLayout add=vertical();add.setGravity(Gravity.CENTER);
                    FrameLayout circle=new FrameLayout(activity);GradientDrawable dash=rounded(Color.TRANSPARENT,R_MD);dash.setStroke(dp(1),secondary(),dp(4),dp(3));circle.setBackground(dash);circle.addView(icon(R.drawable.ic_plus,accent()),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));add.addView(circle,lp(52,52));
                    TextView label=text(Lang.t("Tambah"),12,MUTE,false);label.setGravity(Gravity.CENTER);label.setPadding(0,dp(7),0,0);add.addView(label,lp(MATCH,WRAP));
                    add.setContentDescription(Lang.t("Tambah aplikasi ke folder"));pressScale(add);press(add,()->{commit.run();dismissSheet();addApps.run();});cell=add;
                }else cell=new View(activity);
                row.addView(cell,new LinearLayout.LayoutParams(0,cellHeight,1));
            }
            list.addView(row,lp(MATCH,WRAP));
        }
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);scroll.addView(list);
        int screenWidth=activity.getResources().getDisplayMetrics().widthPixels,screenHeight=activity.getResources().getDisplayMetrics().heightPixels;
        box.addView(scroll,new LinearLayout.LayoutParams(MATCH,Math.min(rows*cellHeight,Math.max(cellHeight,Math.round(screenHeight*.6f)-dp(80)))));
        d.setContentView(box);d.box=box;
        if(origin!=null&&origin.isAttachedToWindow()){int[] at=new int[2];origin.getLocationOnScreen(at);d.originX=(at[0]+origin.getWidth()/2f-screenWidth/2f)*.6f;d.originY=(at[1]+origin.getHeight()/2f-screenHeight/2f)*.6f;}
        Window w=d.getWindow();
        if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setLayout(Math.min(screenWidth-dp(40),dp(420)),WRAP);w.setGravity(Gravity.CENTER);w.setDimAmount(.62f);
            w.setWindowAnimations(activity.motionEnabled()?R.style.DotSheetFade:0);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
        d.onClose=commit;d.setOnDismissListener(x->{commit.run();activity.appIcons.releaseTileRequests(box);if(activity.activeSheet==d)activity.activeSheet=null;});
        activity.activeSheet=d;
        if(activity.motionEnabled())box.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                box.getViewTreeObserver().removeOnPreDrawListener(this);
                box.setTranslationX(d.originX);box.setTranslationY(d.originY);box.setScaleX(.5f);box.setScaleY(.5f);box.setAlpha(0f);
                ViewPropertyAnimator in=box.animate().setStartDelay(0).translationX(0).translationY(0).scaleX(1f).scaleY(1f).alpha(1f).setDuration(ms(300)).setInterpolator(new android.view.animation.PathInterpolator(.05f,.7f,.1f,1f)).withLayer();
                activity.diagnostics.transition(TransitionStats.FOLDER,in.getDuration(),d.getWindow());in.start();
                return false;
            }
        });
        d.show();
    }
    /** Searchable multi-select. With a suggested name it also asks for the folder name. */
    void pickApps(String heading,String verb,String suggestedName,Collection<String> preselected,int max,java.util.function.BiConsumer<String,ArrayList<String>> onDone){
        final LinkedHashSet<String> selected=new LinkedHashSet<>(preselected);
        ArrayList<App> all=new ArrayList<>();for(App app:activity.apps)if(activity.listed(app))all.add(app);
        all.sort((x,y)->{int c=Boolean.compare(selected.contains(y.key()),selected.contains(x.key()));return c!=0?c:x.label.compareToIgnoreCase(y.label);});
        LinearLayout body=vertical(),head=horizontal();
        TextView title=text(heading,20,WHITE,true);head.addView(title,new LinearLayout.LayoutParams(0,WRAP,1));
        final EditText nameField=suggestedName==null?null:new EditText(activity);
        TextView done=pill(verb,INK,accent(),()->{
            if(selected.isEmpty()){toast(Lang.t("Pilih minimal satu aplikasi."));return;}
            String name=nameField==null?"":nameField.getText().toString();dismissSheet();onDone.accept(name,new ArrayList<>(selected));
        });
        final Runnable count=()->done.setText(verb+" ("+selected.size()+")");count.run();head.addView(done,lp(WRAP,WRAP));body.addView(head,lp(MATCH,WRAP));gap(body,12);
        if(nameField!=null){
            nameField.setText(suggestedName);nameField.setHint(Lang.t("Nama folder"));nameField.setSingleLine(true);nameField.setSelectAllOnFocus(true);nameField.setTextSize(16);nameField.setTextColor(primary());nameField.setHintTextColor(secondary());nameField.setBackground(rounded(panel(),R_MD));nameField.setPadding(dp(16),dp(14),dp(16),dp(14));
            body.addView(nameField,lp(MATCH,WRAP));gap(body,8);
        }
        SearchBox search=searchBox(Lang.t("Cari aplikasi"));body.addView(search.shell,lp(MATCH,52));gap(body,8);
        ArrayList<App> matches=new ArrayList<>(all);
        ListView list=new ListView(activity);list.setDivider(null);list.setVerticalScrollBarEnabled(false);list.setSelector(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,R_SM)));
        BaseAdapter rows=new BaseAdapter(){
            public int getCount(){return matches.size();}public Object getItem(int i){return matches.get(i);}public long getItemId(int i){return i;}
            public View getView(int i,View old,ViewGroup parent){
                LinearLayout row;
                if(old instanceof LinearLayout)row=(LinearLayout)old;
                else{
                    row=horizontal();row.setPadding(dp(4),0,dp(4),0);row.setMinimumHeight(dp(56));
                    ImageView image=new ImageView(activity);image.setScaleType(ImageView.ScaleType.FIT_CENTER);if(activity.themeMode==LauncherPalette.MONO&&activity.monoIcons)image.setColorFilter(GRAYSCALE);row.addView(image,lp(36,36));
                    TextView label=text("",16,WHITE,false);label.setSingleLine(true);label.setEllipsize(TextUtils.TruncateAt.END);LinearLayout.LayoutParams lpText=new LinearLayout.LayoutParams(0,WRAP,1);lpText.leftMargin=dp(14);lpText.rightMargin=dp(8);row.addView(label,lpText);
                    row.addView(icon(R.drawable.ic_check,INK),lp(24,24));
                }
                App app=matches.get(i);boolean on=selected.contains(app.key());
                activity.appIcons.bindIcon((ImageView)row.getChildAt(0),app);((TextView)row.getChildAt(1)).setText(app.label);
                ImageView check=(ImageView)row.getChildAt(2);GradientDrawable ring=new GradientDrawable();ring.setShape(GradientDrawable.OVAL);
                if(on)ring.setColor(accent());else ring.setStroke(dp(2),palette().stroke);check.setBackground(ring);check.setPadding(dp(4),dp(4),dp(4),dp(4));check.setImageAlpha(on?255:0);
                row.setContentDescription(on?Lang.f("%s, dipilih",app.label):app.label);return row;
            }
        };
        list.setAdapter(rows);
        list.setOnItemClickListener((parent,view,i,id)->{
            if(i<0||i>=matches.size())return;String key=matches.get(i).key();
            // With room for one app (Ganti aplikasi on Home) a tap moves the choice instead of refusing it.
            if(!selected.remove(key)){if(max==1)selected.clear();else if(selected.size()>=max){toast(Lang.f("Maksimal %d aplikasi per folder.",max));return;}selected.add(key);}
            count.run();rows.notifyDataSetChanged();
        });
        search.field.setOnEditorActionListener((v,id,event)->{InputMethodManager ime=(InputMethodManager)activity.getSystemService(INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(v.getWindowToken(),0);return true;});
        search.field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence c,int a,int b,int d){}public void afterTextChanged(Editable e){}
            public void onTextChanged(CharSequence c,int a,int b,int d){
                SearchIndex.Query q=new SearchIndex.Query(c.toString());matches.clear();
                if(q.empty())matches.addAll(all);
                else{TreeMap<Integer,ArrayList<App>> ranked=new TreeMap<>();for(App app:all){int score=app.searchable.score(q);if(score>=0)ranked.computeIfAbsent(score,k->new ArrayList<>()).add(app);}for(ArrayList<App> bucket:ranked.values())matches.addAll(bucket);}
                rows.notifyDataSetChanged();list.setSelection(0);
            }});
        body.addView(list,new LinearLayout.LayoutParams(MATCH,0,1));
        sheet(heading,body,true);
    }
    private void createFolder(App app){
        String suggestion=activity.categoryOf(app)==AppCategories.OTHER?"Folder":AppCategories.label(activity.categoryOf(app));
        pickApps(Lang.t("Folder baru"),Lang.t("Buat"),suggestion,Collections.singletonList(app.key()),DrawerFolders.MAX_APPS,(name,keys)->{
            String id=java.util.UUID.randomUUID().toString();activity.drawerFolders.set(id,name,keys);foldersChanged();openDrawerFolder(id,null);
        });
    }
    void chooseFolder(App app){
        ArrayList<DrawerFolders.Folder> list=activity.drawerFolders.all();
        if(list.isEmpty()){createFolder(app);return;}
        LinearLayout body=vertical();body.addView(text(Lang.t("Masukkan ke folder"),20,WHITE,true),lp(MATCH,WRAP));gap(body,10);
        sheetRow(body,R.drawable.ic_plus,Lang.t("Folder baru"),()->createFolder(app));body.addView(divider(),lp(MATCH,1));
        for(DrawerFolders.Folder folder:list){
            boolean current=folder.apps.contains(app.key());
            sheetRow(body,current?R.drawable.ic_check:R.drawable.ic_folder,folder.name+" · "+folderApps(folder).size(),()->{
                if(!activity.drawerFolders.add(folder.id,folder.name,app.key())){toast(Lang.t("Folder penuh."));return;}
                foldersChanged();toast(Lang.f("Masuk ke %s",folder.name));
            });
        }
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);sheet(Lang.t("Masukkan ke folder"),scroll,false);
    }
    void askFolderName(String title,String initial,java.util.function.Consumer<String> onName){
        EditText field=new EditText(activity);field.setSingleLine(true);field.setText(initial);field.setHint(Lang.t("Nama folder"));field.setTextColor(primary());field.setHintTextColor(secondary());
        dialog().setTitle(title).setView(field).setNegativeButton(Lang.t("Batal"),null).setPositiveButton(Lang.t("Simpan"),(d,w)->onName.accept(field.getText().toString())).show();
    }
    /** Searchable app list with icons. A non-null noneLabel adds a first row that returns null. */
    void pickApp(String title,String noneLabel,java.util.function.Consumer<App> onPick){
        ArrayList<App> all=new ArrayList<>();for(App app:activity.apps)if(activity.listed(app))all.add(app);
        if(all.isEmpty()){toast(Lang.t("Belum ada aplikasi"));return;}
        LinearLayout body=vertical();body.addView(text(title,20,WHITE,true),lp(MATCH,WRAP));gap(body,14);
        SearchBox box=searchBox(Lang.t("Cari aplikasi"));body.addView(box.shell,lp(MATCH,52));gap(body,8);
        if(noneLabel!=null){sheetRow(body,R.drawable.ic_close,noneLabel,()->onPick.accept(null));body.addView(divider(),lp(MATCH,1));}
        ArrayList<App> matches=new ArrayList<>(all);
        ListView list=new ListView(activity);list.setDivider(null);list.setVerticalScrollBarEnabled(false);list.setSelector(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,R_SM)));
        TextView empty=text(Lang.t("Tidak ada aplikasi yang cocok."),14,MUTE,false);empty.setGravity(Gravity.CENTER);
        FrameLayout results=new FrameLayout(activity);results.addView(list,new FrameLayout.LayoutParams(MATCH,MATCH));results.addView(empty,new FrameLayout.LayoutParams(MATCH,MATCH));list.setEmptyView(empty);
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return matches.size();}public Object getItem(int i){return matches.get(i);}public long getItemId(int i){return i;}
            public View getView(int i,View old,ViewGroup parent){
                LinearLayout row;ImageView img;TextView label;
                if(old instanceof LinearLayout&&old.getTag()instanceof TextView){row=(LinearLayout)old;img=(ImageView)row.getChildAt(0);label=(TextView)old.getTag();}
                else{row=horizontal();row.setPadding(dp(4),0,dp(4),0);row.setMinimumHeight(dp(56));img=new ImageView(activity);img.setScaleType(ImageView.ScaleType.FIT_CENTER);img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);if(activity.themeMode==LauncherPalette.MONO&&activity.monoIcons)img.setColorFilter(GRAYSCALE);row.addView(img,lp(36,36));
                    label=text("",16,WHITE,false);label.setSingleLine(true);label.setEllipsize(TextUtils.TruncateAt.END);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,WRAP,1);p.leftMargin=dp(14);row.addView(label,p);row.setTag(label);}
                App app=matches.get(i);label.setText(app.label);row.setContentDescription(app.label);activity.appIcons.bindIcon(img,app);return row;
            }
        };
        list.setAdapter(adapter);
        box.field.setOnEditorActionListener((v,id,event)->{InputMethodManager ime=(InputMethodManager)activity.getSystemService(INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(v.getWindowToken(),0);return true;});
        box.field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence c,int a,int b,int d){}public void afterTextChanged(Editable e){}
            public void onTextChanged(CharSequence c,int a,int b,int d){
                SearchIndex.Query q=new SearchIndex.Query(c.toString());matches.clear();
                if(q.empty())matches.addAll(all);
                else{TreeMap<Integer,ArrayList<App>> ranked=new TreeMap<>();for(App app:all){int score=app.searchable.score(q);if(score>=0)ranked.computeIfAbsent(score,k->new ArrayList<>()).add(app);}for(ArrayList<App> bucket:ranked.values())matches.addAll(bucket);}
                adapter.notifyDataSetChanged();list.setSelection(0);
            }});
        list.setOnItemClickListener((parent,view,i,id)->{if(i<0||i>=matches.size())return;App app=matches.get(i);dismissSheet();onPick.accept(app);});
        body.addView(results,new LinearLayout.LayoutParams(MATCH,0,1));
        sheet(title,body,true);
    }
}
