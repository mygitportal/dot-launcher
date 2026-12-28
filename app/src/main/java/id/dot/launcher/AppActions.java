package id.dot.launcher;

import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** The long-press sheet of an app and its actions: favorite, Dock, info, hide, shortcuts, category and folder. */
final class AppActions extends Ui {
    AppActions(MainActivity activity){super(activity);}
    private void changeCategory(App app){
        String[] labels=new String[AppCategories.COUNT+1];labels[0]="Otomatis ("+AppCategories.label(app.category)+")";
        for(int i=0;i<AppCategories.COUNT;i++)labels[i+1]=AppCategories.label(i);
        int selected=activity.categoryOverrides.containsKey(app.key())?activity.categoryOverrides.get(app.key())+1:0;
        dialog().setTitle("Kategori "+app.label).setSingleChoiceItems(labels,selected,(d,which)->{
            if(which==0)activity.categoryOverrides.remove(app.key());else activity.categoryOverrides.put(app.key(),which-1);
            activity.saveCategories();activity.refreshVisible();d.dismiss();
        }).setNegativeButton("Batal",null).show();
    }
    /** Long-press sheet: identity header, four primary actions, then secondary actions as rows. */
    void appMenu(App a){
        boolean pinned=activity.favorites.contains(a.key()),docked=activity.homeDock.containsApp(a.key());int dockIndex=activity.homeDock.indexOf(a.key());
        LinearLayout body=vertical();
        LinearLayout head=horizontal();
        ImageView img=new ImageView(activity);img.setScaleType(ImageView.ScaleType.FIT_CENTER);img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);if(activity.themeMode==LauncherPalette.MONO&&activity.monoIcons)img.setColorFilter(GRAYSCALE);activity.appIcons.bindIcon(img,a);head.addView(img,lp(48,48));
        LinearLayout words=vertical();TextView name=text(a.label,18,WHITE,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);words.addView(name);gap(words,4);
        words.addView(text(AppCategories.label(activity.categoryOf(a))+(a.additional?" · profil tambahan":"")+(pinned?" · favorit":""),13,MUTE,false));
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,WRAP,1);wp.leftMargin=dp(14);wp.rightMargin=dp(8);head.addView(words,wp);
        // Opened over the Drawer's search, the query goes into Pencarian terakhir once the app started (DrawerSearch).
        TextView open=pill("Buka",INK,accent(),dismissThen(()->{String query=activity.lastQuery;if(activity.launch(a))activity.drawerSearch.recordApp(query,a);}));open.setContentDescription("Buka "+a.label);head.addView(open,lp(WRAP,WRAP));
        body.addView(head,lp(MATCH,WRAP));gap(body,18);
        TextView probe=text("Sembunyikan",12,MUTE,false);
        int quickColumns=probe.getPaint().measureText("Sembunyikan")+dp(8)>(activity.getResources().getDisplayMetrics().widthPixels-dp(40))/4f?2:4;
        LinearLayout quick=horizontal();quick.setGravity(Gravity.TOP);LinearLayout second=quickColumns==2?horizontal():quick;second.setGravity(Gravity.TOP);
        quickAction(quick,pinned?R.drawable.ic_star_filled:R.drawable.ic_star,pinned?"Hapus favorit":"Favorit",()->toggleFavorite(a));
        quickAction(quick,R.drawable.ic_dock,docked?"Lepas Dock":"Ke Dock",()->{if(docked){activity.homeDock.remove(a.key());activity.dockBar.dockChanged();toast("Dihapus dari Dock");}else activity.dockBar.addToDock(a);});
        quickAction(second,R.drawable.ic_info,"Info",()->openAppInfo(a));
        quickAction(second,R.drawable.ic_hide,"Sembunyikan",()->confirmHide(a));
        body.addView(quick,lp(MATCH,WRAP));if(second!=quick)body.addView(second,lp(MATCH,WRAP));gap(body,10);body.addView(divider(),lp(MATCH,1));gap(body,6);
        addShortcutRows(body,a);
        activity.gridHome.appRows(body,a);
        sheetRow(body,R.drawable.ic_tag,"Ubah kategori",()->changeCategory(a));
        DrawerFolders.Folder current=activity.drawerFolders.of(a.key());
        sheetRow(body,R.drawable.ic_folder,current==null?"Masukkan ke folder":"Pindah folder",()->activity.folderSheets.chooseFolder(a));
        if(current!=null)sheetRow(body,R.drawable.ic_close,"Keluarkan dari "+current.name,()->{activity.drawerFolders.remove(a.key());activity.folderSheets.foldersChanged();});
        // The grid does not show the Klasik favorites row; Favorit itself still feeds the Drawer's Favorit tab.
        if(pinned&&!activity.gridHome.active()){sheetRow(body,R.drawable.ic_chevron_left,"Geser favorit ke kiri",()->moveFavorite(a,-1));sheetRow(body,R.drawable.ic_chevron_right,"Geser favorit ke kanan",()->moveFavorite(a,1));}
        if(docked){
            if(dockIndex>0)sheetRow(body,R.drawable.ic_chevron_left,"Geser di Dock ke kiri",()->activity.dockBar.moveDockEntry(a.key(),dockIndex-1));
            if(dockIndex>=0&&dockIndex<activity.homeDock.limit()-1)sheetRow(body,R.drawable.ic_chevron_right,"Geser di Dock ke kanan",()->activity.dockBar.moveDockEntry(a.key(),dockIndex+1));
            if(dockIndex>=0){sheetRow(body,R.drawable.ic_arrow_up,"Aksi swipe up ikon",()->activity.dockBar.configureDockSwipe(a));if(!activity.drawer&&!activity.settingsOpen)sheetRow(body,R.drawable.ic_edit,activity.dockEdit?"Selesai edit Dock":"Edit Dock",()->activity.dockBar.setDockEdit(!activity.dockEdit));}
        }
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);sheet(a.label,scroll,false);
    }
    /** Up to four app shortcuts, read before the sheet is built so it never resizes while animating in. */
    private void addShortcutRows(LinearLayout body,App a){
        ArrayList<ShortcutInfo> items=new ArrayList<>();LauncherApps service=activity.launcherApps();boolean allowed=false;
        try{
            allowed=service!=null&&service.hasShortcutHostPermission();
            if(allowed){
                LauncherApps.ShortcutQuery q=new LauncherApps.ShortcutQuery().setPackage(a.component.getPackageName()).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST|LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
                List<ShortcutInfo> result=service.getShortcuts(q,a.user);if(result!=null)for(ShortcutInfo item:result)if(item.isEnabled())items.add(item);
            }
        }catch(RuntimeException e){android.util.Log.w("DotLauncher","Shortcuts unavailable",e);}
        // Without the Home role Android hides shortcuts; the old row explains that.
        if(!allowed){sheetRow(body,R.drawable.ic_bolt,"Shortcut aplikasi",()->showAppShortcuts(a));return;}
        items.sort((x,y)->x.getRank()-y.getRank());
        for(int i=0;i<Math.min(4,items.size());i++){
            ShortcutInfo item=items.get(i);CharSequence label=item.getShortLabel();
            sheetRow(body,R.drawable.ic_bolt,label==null?item.getId():label.toString(),()->startSheetShortcut(service,a,item.getId()));
            try{
                Drawable drawable=service.getShortcutIconDrawable(item,activity.getResources().getDisplayMetrics().densityDpi);
                if(drawable!=null){ImageView view=(ImageView)((ViewGroup)body.getChildAt(body.getChildCount()-1)).getChildAt(0);view.setImageTintList(null);view.setImageDrawable(drawable);}
            }catch(RuntimeException ignored){}
        }
        if(items.size()>4)sheetRow(body,R.drawable.ic_chevron_right,"Semua shortcut",()->showAppShortcuts(a));
    }
    /** A shortcut from the sheet or its full list; over the Drawer's search, the query goes into Pencarian terakhir once it started. */
    private void startSheetShortcut(LauncherApps service,App a,String id){
        String query=activity.lastQuery;
        try{service.startShortcut(a.component.getPackageName(),id,null,null,a.user);activity.returnHomeOnResume=activity.drawer;}
        catch(RuntimeException ex){toast("Shortcut tidak bisa dibuka.");return;}
        activity.drawerSearch.recordSheetShortcut(query,a,id);
    }
    private void toggleFavorite(App a){
        if(activity.favorites.contains(a.key()))activity.favorites.remove(a.key());
        else if(activity.favorites.size()<8)activity.favorites.add(a.key());
        else{toast("Maksimum 8 favorit. Hapus salah satu dulu.");return;}
        activity.saveFavorites();activity.refreshVisible();
    }
    private void confirmHide(App a){
        dialog().setTitle("Sembunyikan "+a.label+"?").setMessage("Hanya disembunyikan dari tampilan Dot, bukan dihapus dan bukan pengunci aplikasi. Bisa ditampilkan lagi lewat Pengaturan.").setNegativeButton("Batal",null).setPositiveButton("Sembunyikan",(d,w)->{activity.hidden.add(a.key());activity.favorites.remove(a.key());activity.recent.remove(a.key());if(activity.homeDock.remove(a.key()))activity.dockBar.saveDock();activity.gridHome.forgetApp(a.key());activity.drawerSearch.forgetApp(a.key());activity.saveFavorites();activity.saveHidden();activity.saveHistory();activity.refreshVisible();}).show();
    }
    private void openAppInfo(App a){
        try{if(a.additional){LauncherApps svc=activity.launcherApps();if(svc==null)throw new IllegalStateException();svc.startAppDetailsActivity(a.component,a.user,null,null);}else activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.component.getPackageName())));}catch(Exception e){toast("Info aplikasi tidak tersedia.");}
    }
    private void moveFavorite(App a,int direction){
        ArrayList<String> keys=new ArrayList<>(activity.favorites);int from=keys.indexOf(a.key()),to=from+direction;if(from<0||to<0||to>=keys.size()){toast("Sudah di posisi paling ujung");return;}
        Collections.swap(keys,from,to);activity.favorites.clear();activity.favorites.addAll(keys);activity.saveFavorites();activity.refreshVisible();
    }
    void manageHidden(){
        if(activity.hidden.isEmpty()){toast("Tidak ada aplikasi tersembunyi");return;}
        ArrayList<String> keys=new ArrayList<>(activity.hidden);String[] labels=new String[keys.size()];boolean[] checked=new boolean[keys.size()];
        for(int i=0;i<keys.size();i++){App app=activity.find(keys.get(i));labels[i]=app!=null?app.label:keys.get(i);checked[i]=true;}
        dialog().setTitle("Aplikasi tersembunyi").setMultiChoiceItems(labels,checked,(d,i,b)->checked[i]=b).setNegativeButton("Batal",null).setPositiveButton("Simpan",(d,w)->{for(int i=0;i<keys.size();i++)if(!checked[i])activity.hidden.remove(keys.get(i));activity.saveHidden();activity.drawerDataDirty=true;toast("Daftar tersembunyi diperbarui");}).show();
    }
    private int shortcutRequest;
    private void showAppShortcuts(App a){
        try{
            LauncherApps service=activity.getSystemService(LauncherApps.class);
            if(service==null||!service.hasShortcutHostPermission()){toast("Jadikan Dot sebagai launcher default untuk menggunakan shortcut.");return;}
            final int epoch=activity.workEpoch,request=++shortcutRequest;final View source=activity.root;
            activity.loader.execute(()->{
                ArrayList<ShortcutInfo> items=new ArrayList<>();
                try{
                    LauncherApps.ShortcutQuery q=new LauncherApps.ShortcutQuery().setPackage(a.component.getPackageName()).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST|LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
                    List<ShortcutInfo> result=service.getShortcuts(q,a.user);if(result!=null)for(ShortcutInfo item:result)if(item.isEnabled())items.add(item);
                }catch(RuntimeException ignored){}
                // Shown only for the latest request, on the same screen, while Dot is still visible and was not paused since the tap, like the widget picker.
                activity.runOnUiThread(()->{if(activity.isFinishing()||activity.isDestroyed()||activity.startupFailed||!BatteryPolicy.activeEpoch(activity.visible,activity.workEpoch,epoch)||request!=shortcutRequest||activity.root!=source)return;if(items.isEmpty()){toast("Aplikasi tidak menyediakan shortcut yang tersedia.");return;}
                    String[] names=new String[items.size()];for(int i=0;i<names.length;i++){CharSequence label=items.get(i).getShortLabel();names[i]=label==null?items.get(i).getId():label.toString();}
                    dialog().setTitle(a.label+" • Shortcut").setItems(names,(d,n)->startSheetShortcut(service,a,items.get(n).getId())).show();
                });
            });
        }catch(RuntimeException ex){toast("Shortcut tidak tersedia pada konfigurasi ini.");}
    }
}
