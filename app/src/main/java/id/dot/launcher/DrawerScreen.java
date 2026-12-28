package id.dot.launcher;

import android.content.*;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import id.dot.launcher.AppIcons.Tile;
import static android.content.Context.CLIPBOARD_SERVICE;
import static android.content.Context.INPUT_METHOD_SERVICE;

/** The app drawer: tabs, categories, search with calculator, folders in the grid and the letter jump. */
final class DrawerScreen extends Ui {
    DrawerScreen(MainActivity activity){super(activity);}
    /** A search is a one-off: the next visit to the drawer starts from the full list. */
    void resetDrawerSearch(){
        if(activity.search!=null&&activity.search.length()>0){activity.search.setText("");activity.search.clearFocus();}
        else if(!activity.lastQuery.isEmpty()){activity.lastQuery="";activity.drawerDataDirty=true;}
    }
    void openDrawerFilter(int filter){showDrawer(false);if(activity.search!=null&&!activity.lastQuery.isEmpty())activity.search.setText("");setFilter(filter);}
    private void selectCategory(){
        int[] counts=new int[AppCategories.COUNT];int total=0;
        for(App a:activity.apps)if(!activity.hidden.contains(a.key())){counts[activity.categoryOf(a)]++;total++;}
        String[] options=new String[AppCategories.COUNT+1];options[0]="Semua kategori ("+total+")";
        for(int i=0;i<AppCategories.COUNT;i++)options[i+1]=AppCategories.label(i)+" ("+counts[i]+")";
        dialog().setTitle("Pilih kategori").setSingleChoiceItems(options,activity.selectedCategory+1,(d,which)->{
            activity.selectedCategory=which-1;activity.prefs.edit().putInt("selected_category",activity.selectedCategory).apply();
            applyFilter(activity.lastQuery);if(activity.grid!=null)activity.grid.setSelection(0);d.dismiss();
        }).setNegativeButton("Batal",null).show();
    }
    void showDrawer(boolean keyboard){
        if(activity.dockEdit&&activity.activeDockDrag==null){activity.dockEdit=false;activity.lastDockRender="";}
        boolean animate=!activity.drawer&&!activity.settingsOpen&&!keyboard&&activity.visible;
        showDrawerContent(keyboard);if(animate)activity.enterMotion(1);
    }
    void showDrawerContent(boolean keyboard){
        activity.wallpapers.beforeScreen(true);
        if(activity.drawerWallpaperStale){activity.drawerWallpaperStale=false;activity.invalidateDrawer();}
        if(activity.drawerRoot!=null){
            activity.activateScreen(activity.drawerRoot,true);setDrawerSearchVisible(DrawerAccess.searchVisible(activity.drawerSearchEnabled,keyboard));
            if(activity.drawerDataDirty)applyFilter(activity.lastQuery);
            if(keyboard){if(activity.search!=null&&!activity.lastQuery.isEmpty())activity.search.setText("");if(activity.drawerFilter!=0)setFilter(0);focusDrawerSearch();}
            activity.drawerSearch.shown();
            return;
        }
        int restoreFilter=keyboard?0:DrawerTabs.fallback(activity.drawerTabMask,activity.drawerFilter);String restoreQuery=DrawerAccess.visibleQuery(activity.drawerSearchEnabled,keyboard,activity.lastQuery);
        activity.setScreen(true);activity.drawerRoot=activity.root;activity.drawerBuilds++;activity.drawerFilter=restoreFilter;activity.drawerDataDirty=true;activity.filterChips.clear();activity.filterIds.clear();
        LinearLayout top=horizontal();cornerBtn(top,R.drawable.ic_back,"Kembali ke home",activity.homeScreen::showHome);
        LinearLayout heading=vertical();TextView title=text("Aplikasi",24,WHITE,true);heading.addView(title);gap(heading,4);activity.resultCount=text("",12,MUTE,false);heading.addView(activity.resultCount);
        LinearLayout.LayoutParams t=new LinearLayout.LayoutParams(0,WRAP,1);t.leftMargin=dp(8);top.addView(heading,t);
        activity.jumpButton=pill("A–Z",primary(),panel(),this::showAlphabetJump);activity.jumpButton.setPadding(dp(14),0,dp(14),0);activity.jumpButton.setTextSize(13);activity.jumpButton.setContentDescription("Lompat ke huruf aplikasi");
        activity.jumpButton.setMinWidth(dp(48));top.addView(activity.jumpButton,lp(WRAP,WRAP));
        activity.screen.addView(top);
        gap(activity.screen,14);
        String[] names={"Semua","Favorit","Terakhir","Kategori"};int[] enabledTabs=DrawerTabs.visible(activity.drawerTabMask);
        if(enabledTabs.length>1){
            LinearLayout chips=segmentTrack();
            for(int i=0;i<enabledTabs.length;i++){final int f=enabledTabs[i];TextView chip=segment(chips,names[f],()->setFilter(f));if(enabledTabs.length==4)chip.setTextSize(12);
                chip.setContentDescription(names[f]+", tab "+(i+1)+" dari "+enabledTabs.length);activity.filterChips.add(chip);activity.filterIds.add(f);}
            activity.screen.addView(chips,lp(MATCH,48));gap(activity.screen,8);
        }
        activity.categoryPicker=text("Semua kategori",14,WHITE,true);activity.categoryPicker.setGravity(Gravity.CENTER_VERTICAL);activity.categoryPicker.setPadding(dp(16),0,dp(14),0);activity.categoryPicker.setBackground(rounded(card(),R_PILL));endIcon(activity.categoryPicker,R.drawable.ic_expand,secondary());press(activity.categoryPicker,R_PILL,this::selectCategory);
        activity.categoryPicker.setContentDescription("Pilih kategori aplikasi");activity.categoryPicker.setMinHeight(dp(48));LinearLayout.LayoutParams pickerParams=lp(WRAP,WRAP);activity.screen.addView(activity.categoryPicker,pickerParams);activity.categoryPicker.setVisibility(View.GONE);gap(activity.screen,4);
        activity.calcRow=text("",22,WHITE,true);activity.calcRow.setPadding(dp(16),dp(14),dp(16),dp(14));activity.calcRow.setBackground(rounded(card(),R_MD));press(activity.calcRow,R_MD,this::copyCalculation);activity.calcRow.setVisibility(View.GONE);activity.screen.addView(activity.calcRow,lp(MATCH,WRAP));
        activity.grid=new GridView(activity);activity.grid.setContentDescription("Daftar aplikasi, geser kiri atau kanan untuk pindah tab");activity.grid.setNumColumns(activity.columns);activity.grid.setVerticalSpacing(dp(6));activity.grid.setHorizontalSpacing(dp(4));activity.grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);activity.grid.setClipToPadding(false);activity.grid.setPadding(0,dp(4),dp(3),dp(9));activity.grid.setSelector(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,R_MD)));activity.grid.setDrawSelectorOnTop(true);activity.grid.setFastScrollEnabled(false);activity.grid.setFastScrollAlwaysVisible(false);activity.grid.setVerticalScrollBarEnabled(false);
        activity.adapter=new AppAdapter();activity.grid.setAdapter(activity.adapter);
        activity.drawerScrolling=false;
        activity.grid.setOnScrollListener(new AbsListView.OnScrollListener(){
            @Override public void onScrollStateChanged(AbsListView view,int state){if(view==activity.grid)activity.drawerScrolling=state!=SCROLL_STATE_IDLE;}
            @Override public void onScroll(AbsListView view,int first,int visibleCount,int total){if(view==activity.grid&&activity.scrollRail!=null)activity.scrollRail.update(first,visibleCount,total);}
        });
        // An app opened while a query shows goes into Pencarian terakhir once it started. Folder tiles show only without a query.
        activity.grid.setOnItemClickListener((parent,view,pos,id)->{
            if(pos<activity.folderTiles.size()){activity.folderSheets.openDrawerFolder(activity.folderTiles.get(pos).id,view);return;}
            int i=pos-activity.folderTiles.size();if(i<activity.filtered.size()){App app=activity.filtered.get(i);String query=activity.lastQuery;if(activity.launch(app,view))activity.drawerSearch.recordApp(query,app);}
        });
        // AbsListView plays its own LONG_PRESS after a taken item long click; Dot's comes from the listener, under Getaran sentuh.
        activity.grid.setHapticFeedbackEnabled(false);
        activity.grid.setOnItemLongClickListener((parent,view,pos,id)->{
            if(pos>=0&&pos<activity.folderTiles.size()){activity.folderSheets.drawerFolderMenu(activity.folderTiles.get(pos).id);longPressFeedback(parent);return true;}
            int index=pos-activity.folderTiles.size();if(index<0||index>=activity.filtered.size())return false;
            App app=activity.filtered.get(index);
            if(activity.drawerTouchDown){activity.heldDrawerApp=app;activity.heldDrawerSource=view;activity.dragAttempted=false;scaleTo(activity.dockBar.liftView(view),1.22f);}
            else activity.appActions.appMenu(app); // TalkBack/keyboard long-click has no touch release.
            longPressFeedback(parent);
            return true;
        });
        activity.drawerPage=new FrameLayout(activity);activity.drawerPage.setClipChildren(true);
        // The rail is genuinely outside the GridView, never an overlay on rightmost app icons.
        LinearLayout gridRow=horizontal();gridRow.setGravity(Gravity.TOP);
        gridRow.addView(activity.grid,new LinearLayout.LayoutParams(0,MATCH,1));
        activity.scrollRail=new ScrollRail(activity,secondary());gridRow.addView(activity.scrollRail,lp(5,MATCH));
        activity.drawerPage.addView(gridRow,new FrameLayout.LayoutParams(MATCH,MATCH));
        activity.emptyState=text("",15,MUTE,false);activity.emptyState.setGravity(Gravity.CENTER);activity.emptyState.setPadding(dp(24),dp(10),dp(24),dp(10));
        activity.drawerPage.addView(activity.emptyState,new FrameLayout.LayoutParams(MATCH,MATCH));activity.grid.setEmptyView(activity.emptyState);
        activity.screen.addView(activity.drawerPage,new LinearLayout.LayoutParams(MATCH,0,1));
        // Shortcuts, settings and the web chips for a query; GONE while the Drawer is idle.
        activity.drawerSearch.build(top);
        activity.searchGap=new View(activity);activity.screen.addView(activity.searchGap,lp(MATCH,8));
        SearchBox box=searchBox("Cari aplikasi");activity.searchShell=box.shell;activity.search=box.field;activity.screen.addView(activity.searchShell,lp(MATCH,52));

        activity.search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){activity.tabPositions.clear();applyFilter(s.toString());if(activity.grid!=null)activity.grid.setSelection(0);}public void afterTextChanged(Editable e){}});
        // Focus alone shows Pencarian terakhir, once the focus has moved; the search key opens the first app, shortcut or setting (DrawerSearch.enter).
        activity.search.setOnFocusChangeListener((v,focused)->activity.drawerSearch.focusChanged());
        activity.search.setOnEditorActionListener((v,id,event)->activity.drawerSearch.enter(event));
        activity.lastQuery=restoreQuery;setFilter(restoreFilter);
        if(!restoreQuery.isEmpty())activity.search.setText(restoreQuery);
        else if(activity.grid!=null)activity.grid.setSelection(activity.tabPositions.restore(restoreFilter,gridCount()));
        setDrawerSearchVisible(DrawerAccess.searchVisible(activity.drawerSearchEnabled,keyboard));
        if(keyboard)focusDrawerSearch();
        if(!activity.prebuilding)activity.drawerSearch.shown();
    }
    private void setDrawerSearchVisible(boolean show){
        if(activity.searchShell==null||activity.searchGap==null)return;
        if(!show&&activity.search!=null){
            if(activity.search.hasFocus()){hideKeyboard();activity.search.clearFocus();}
            // A hidden bar must never leave a hidden query filtering the app list.
            if(activity.search.length()>0)activity.search.setText("");
            else if(!activity.lastQuery.isEmpty()){activity.tabPositions.clear();applyFilter("");if(activity.grid!=null)activity.grid.setSelection(0);}
        }
        int visibility=show?View.VISIBLE:View.GONE;
        if(activity.searchShell.getVisibility()!=visibility)activity.searchShell.setVisibility(visibility);
        if(activity.searchGap.getVisibility()!=visibility)activity.searchGap.setVisibility(visibility);
        activity.drawerSearch.update();
    }
    private void focusDrawerSearch(){
        final EditText field=activity.search;if(field==null||activity.searchShell==null||activity.searchShell.getVisibility()!=View.VISIBLE)return;field.requestFocus();
        field.postDelayed(()->{if(activity.drawer&&activity.search==field&&field.hasFocus()&&field.isAttachedToWindow()&&activity.searchShell!=null&&activity.searchShell.getVisibility()==View.VISIBLE)((InputMethodManager)activity.getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);},80);
    }
    private void setFilter(int f){
        f=DrawerTabs.fallback(activity.drawerTabMask,f);int previous=activity.drawerFilter;boolean changed=previous!=f;
        if(changed&&activity.grid!=null){if(activity.lastQuery.trim().isEmpty())activity.tabPositions.save(previous,activity.grid.getFirstVisiblePosition());activity.grid.smoothScrollBy(0,0);activity.drawerScrolling=false;}
        activity.drawerFilter=f;
        for(int i=0;i<activity.filterChips.size();i++){TextView chip=activity.filterChips.get(i);boolean selected=activity.filterIds.get(i)==f;styleSegment(chip,selected);}
        if(activity.categoryPicker!=null)activity.categoryPicker.setVisibility(f==DrawerTabs.CATEGORIES?View.VISIBLE:View.GONE);
        applyFilter(activity.lastQuery);
        if(changed&&activity.grid!=null)activity.grid.setSelection(activity.lastQuery.trim().isEmpty()?activity.tabPositions.restore(f,gridCount()):0);
    }
    void swipeTab(int fingerDirection){
        int previous=activity.drawerFilter,next=DrawerTabs.next(previous,fingerDirection,activity.drawerTabMask);
        if(next==previous){settleTab();return;}
        activity.tabSwipes++;activity.resetMotion(activity.drawerPage);setFilter(next);
        if(activity.drawerPage!=null&&activity.motionEnabled()){
            activity.drawerPage.setTranslationX(-fingerDirection*dp(72));activity.drawerPage.setAlpha(.2f);
            ViewPropertyAnimator motion=spring(activity.drawerPage,.86f,400,0).translationX(0).alpha(1f).withLayer();
            activity.diagnostics.transition(TransitionStats.TAB,motion.getDuration());motion.start();
        }
    }
    void settleTab(){
        if(activity.drawerPage==null)return;if(!activity.motionEnabled()){activity.resetMotion(activity.drawerPage);return;}
        if(activity.drawerPage.getTranslationX()!=0){
            ViewPropertyAnimator motion=spring(activity.drawerPage,.82f,450,0).translationX(0);
            activity.diagnostics.transition(TransitionStats.SETTLE,motion.getDuration());motion.start();
        }
    }
    void applyFilter(String q){
        activity.lastQuery=q;ArrayList<App> next=new ArrayList<>();SearchIndex.Query query=new SearchIndex.Query(q);
        // Ordered by score; within a score the catalog order is kept, recent apps first while searching.
        TreeMap<Integer,ArrayList<App>> buckets=new TreeMap<>();
        if(activity.drawerFilter==2){for(String key:activity.recent)collectMatch(activity.find(key),query,buckets);}
        else for(App a:activity.apps)if(activity.drawerFilter==DrawerTabs.ALL
                ||activity.drawerFilter==DrawerTabs.FAVORITES&&activity.favorites.contains(a.key())
                ||activity.drawerFilter==DrawerTabs.CATEGORIES&&AppCategories.matches(activity.selectedCategory,activity.categoryOf(a)))collectMatch(a,query,buckets);
        List<String> used=new ArrayList<>(activity.recent);
        for(ArrayList<App> group:buckets.values()){
            if(!query.empty())group.sort((x,y)->Integer.compare(usageRank(used,x),usageRank(used,y)));
            next.addAll(group);
        }
        ArrayList<DrawerFolders.Folder> tiles=new ArrayList<>();int foldered=0;StringBuilder signature=new StringBuilder();
        if(activity.drawerFilter==DrawerTabs.ALL&&query.empty()){
            for(DrawerFolders.Folder f:activity.drawerFolders.all()){
                ArrayList<App> members=activity.folderSheets.folderApps(f);if(members.isEmpty())continue;
                tiles.add(f);signature.append(f.id).append(f.name);for(App a:members)signature.append(a.key());
            }
            for(int i=next.size()-1;i>=0;i--)if(activity.drawerFolders.of(next.get(i).key())!=null){next.remove(i);foldered++;}
        }
        if(activity.jumpButton!=null){
            boolean alphabetic=(activity.drawerFilter==DrawerTabs.ALL||activity.drawerFilter==DrawerTabs.CATEGORIES||activity.drawerFilter==DrawerTabs.FAVORITES)&&query.empty();
            activity.jumpButton.setVisibility(alphabetic?View.VISIBLE:View.GONE);
        }
        boolean changed=activity.drawerDataDirty||next.size()!=activity.filtered.size()||!signature.toString().equals(activity.folderSignature);
        if(!changed)for(int i=0;i<next.size();i++){App a=activity.filtered.get(i),b=next.get(i);if(!a.key().equals(b.key())||!a.label.equals(b.label)){changed=true;break;}}
        if(changed){activity.folderSignature=signature.toString();activity.folderTiles.clear();activity.folderTiles.addAll(tiles);activity.filtered.clear();activity.filtered.addAll(next);if(activity.adapter!=null){activity.adapter.rebuildSections();activity.adapter.notifyDataSetChanged();}if(activity.scrollRail!=null&&gridCount()==0)activity.scrollRail.update(0,0,0);}
        activity.drawerDataDirty=false;
        String calculated=Calculator.evaluate(q);
        if(activity.calcRow!=null){activity.calcRow.setVisibility(calculated==null?View.GONE:View.VISIBLE);if(calculated!=null){activity.calcRow.setText("= "+calculated);activity.calcRow.setContentDescription("Hasil "+calculated+". Ketuk untuk menyalin");}}
        boolean otherResults=activity.drawerSearch.update();
        if(activity.resultCount!=null){
            int total=activity.filtered.size()+foldered;
            String detail=total==0?(query.empty()&&!activity.appsLoaded?"Memuat aplikasi…":"0 aplikasi"):total+" aplikasi"+(tiles.isEmpty()?"":" · "+tiles.size()+" folder");
            if(!detail.contentEquals(activity.resultCount.getText()))activity.resultCount.setText(detail);
        }
        emptyMessage(query,otherResults,calculated);
        if(activity.categoryPicker!=null&&activity.drawerFilter==DrawerTabs.CATEGORIES){String label=AppCategories.label(activity.selectedCategory);if(!label.contentEquals(activity.categoryPicker.getText()))activity.categoryPicker.setText(label);}
    }
    /** The panel changed without a new query (a result that arrived off the main thread): only the empty grid's message follows it. */
    void panelChanged(boolean otherResults){emptyMessage(new SearchIndex.Query(activity.lastQuery),otherResults,Calculator.evaluate(activity.lastQuery));}
    /** The message an empty grid shows; otherResults: the panel under the grid shows shortcuts or settings. */
    private void emptyMessage(SearchIndex.Query query,boolean otherResults,String calculated){
        if(activity.emptyState==null||!activity.filtered.isEmpty())return;
        String message=!activity.appsLoaded?"Memuat aplikasi…":!query.empty()?"Tidak ada hasil.\nCoba nama atau kata kunci lain."
                :activity.drawerFilter==1?"Belum ada favorit.\nTahan ikon di tab Semua, lalu tambah ke favorit."
                :activity.drawerFilter==2?"Belum ada riwayat.\nBuka aplikasi melalui Dot untuk melihatnya di sini.":"Tidak ada aplikasi.\nCoba refresh di Pengaturan.";
        if(activity.drawerFilter==DrawerTabs.CATEGORIES&&query.empty()&&activity.appsLoaded)message="Tidak ada aplikasi di kategori ini.\nPilih kategori lain atau ubah kategori lewat menu ikon.";
        // No app matches, but the panel under the grid shows shortcuts or settings.
        if(otherResults&&activity.appsLoaded)message="Tidak ada aplikasi yang cocok.\nLihat hasil lain di bawah.";
        if(calculated!=null)message="Ketuk hasil untuk menyalin.";
        if(!message.contentEquals(activity.emptyState.getText()))activity.emptyState.setText(message);
    }
    /**
     * Back from a Dot settings result opened from the search (SettingsScreen.backSettings), after the Drawer shows: its
     * query comes back, with its results, as long as the search bar shows.
     */
    void restoreQuery(String query){
        EditText field=activity.search;
        if(query==null||query.isEmpty()||!activity.drawer||activity.settingsOpen||field==null||activity.searchShell==null||activity.searchShell.getVisibility()!=View.VISIBLE)return;
        field.setText(query);field.setSelection(field.length());
    }
    private void copyCalculation(){
        String result=Calculator.evaluate(activity.lastQuery);if(result==null)return;
        ((android.content.ClipboardManager)activity.getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot",result));toast("Disalin: "+result);
    }
    private int gridCount(){return activity.folderTiles.size()+activity.filtered.size();}
    private static final class FolderTile {final ImageView[] icons=new ImageView[4];TextView title,more;}
    private View folderView(DrawerFolders.Folder folder,View old){
        LinearLayout cell;FolderTile tile;
        if(old!=null&&old.getTag() instanceof FolderTile){cell=(LinearLayout)old;tile=(FolderTile)old.getTag();}
        else{
            tile=new FolderTile();cell=vertical();cell.setGravity(Gravity.CENTER);cell.setPadding(dp(2),dp(4),dp(2),dp(3));
            int size=activity.appIcons.drawerIconDp(),mini=cosmicDecor()?KosmosShapes.miniIcon(size):Math.max(10,(size-12)/2);
            LinearLayout plate=vertical();plate.setGravity(Gravity.CENTER);
            if(cosmicDecor()){plate.setBackground(planet(false,true));plate.setForeground(planet(true,true));}else plate.setBackground(rounded(folderPlate(),18));
            for(int row=0;row<2;row++){LinearLayout pair=horizontal();pair.setGravity(Gravity.CENTER);
                for(int col=0;col<2;col++){ImageView image=new ImageView(activity);image.setScaleType(ImageView.ScaleType.FIT_CENTER);if(activity.themeMode==LauncherPalette.MONO&&activity.monoIcons)image.setColorFilter(GRAYSCALE);tile.icons[row*2+col]=image;LinearLayout.LayoutParams ip=lp(mini,mini);ip.setMargins(dp(1),dp(1),dp(1),dp(1));
                    if(row==1&&col==1){FrameLayout last=new FrameLayout(activity);last.addView(image,new FrameLayout.LayoutParams(MATCH,MATCH));tile.more=text("",10,WHITE,true);tile.more.setGravity(Gravity.CENTER);last.addView(tile.more,new FrameLayout.LayoutParams(MATCH,MATCH));pair.addView(last,ip);}
                    else pair.addView(image,ip);}
                plate.addView(pair,lp(WRAP,WRAP));}
            cell.addView(plate,lp(cosmicDecor()?KosmosShapes.planetWidth(size,LauncherOptions.columnContentDp(activity.columns,activity.getResources().getConfiguration().screenWidthDp)):size,size));
            tile.title=text("",activity.columns==5?11:12,WHITE,false);tile.title.setGravity(Gravity.CENTER);tile.title.setMaxLines(1);tile.title.setEllipsize(TextUtils.TruncateAt.END);tile.title.setPadding(dp(1),dp(7),dp(1),0);cell.addView(tile.title,lp(MATCH,WRAP));
            if(!activity.drawerLabels)tile.title.setVisibility(View.GONE);
            cell.setTag(tile);pressScale(cell);cell.setLayoutParams(new AbsListView.LayoutParams(MATCH,activity.appIcons.tileHeight(false)));
        }
        ArrayList<App> members=activity.folderSheets.folderApps(folder);
        for(int i=0;i<4;i++){
            if(i<members.size()&&!(i==3&&members.size()>4))activity.appIcons.bindIcon(tile.icons[i],members.get(i));
            else{activity.appIcons.releaseIconRequest(tile.icons[i]);tile.icons[i].setTag(null);tile.icons[i].setImageDrawable(null);}
        }
        tile.more.setText(members.size()>4?"+"+(members.size()-3):"");tile.title.setText(folder.name);cell.setContentDescription("Folder "+folder.name+", "+members.size()+" aplikasi");return cell;
    }
    private int usageRank(List<String> used,App a){int i=used.indexOf(a.key());return i>=0?i:activity.favorites.contains(a.key())?used.size():used.size()+1;}
    private void collectMatch(App a,SearchIndex.Query q,TreeMap<Integer,ArrayList<App>> buckets){
        if(a==null||activity.hidden.contains(a.key()))return;
        int score=a.searchable.score(q);if(score>=0)buckets.computeIfAbsent(score,k->new ArrayList<>()).add(a);
    }
    /** Letter grid instead of a long dialog list: every available letter is one tap away. */
    private void showAlphabetJump(){
        if(!activity.drawer||activity.settingsOpen||activity.adapter==null||activity.grid==null)return;
        final AppAdapter current=activity.adapter;final GridView target=activity.grid;String[] letters=current.sectionSnapshot.clone();
        if(letters.length==0){toast("Belum ada aplikasi");return;}
        LinearLayout body=vertical();body.addView(text("Lompat ke huruf",20,WHITE,true),lp(MATCH,WRAP));gap(body,14);
        final int perRow=6;
        final ConstellationLayout sky=cosmicDecor()?new ConstellationLayout(activity,(accent()&0xFFFFFF)|0x55000000,Math.max(1,dp(1))):null;
        LinearLayout rows=sky!=null?sky:body;
        for(int start=0;start<letters.length;start+=perRow){
            LinearLayout row=horizontal();if(sky!=null)sky.startRow();
            for(int col=0;col<perRow;col++){
                int i=start+col;LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(52),1);cp.setMargins(dp(3),dp(3),dp(3),dp(3));
                if(i>=letters.length){row.addView(new View(activity),cp);continue;}
                String letter=letters[i];
                TextView cell=text(letter,18,WHITE,true);cell.setGravity(Gravity.CENTER);cell.setContentDescription("Huruf "+letter);
                if(sky!=null){cell.setBackground(ConstellationLayout.star(panel(),(accent()&0xFFFFFF)|0x88000000,Math.max(1,dp(1))));sky.addStar(cell);}else cell.setBackground(rounded(panel(),R_SM));
                press(cell,sky!=null?26:R_SM,dismissThen(()->{
                    if(!activity.drawer||activity.settingsOpen||activity.adapter!=current||activity.grid!=target)return;
                    for(int n=0;n<current.sectionSnapshot.length;n++)if(letter.equals(current.sectionSnapshot[n])){int position=current.getPositionForSection(n);if(position<current.getCount())target.setSelection(position);break;}
                }));
                row.addView(cell,cp);
            }
            rows.addView(row,lp(MATCH,WRAP));
        }
        if(sky!=null)body.addView(sky,lp(MATCH,WRAP));
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);sheet("Lompat ke huruf",scroll,false);
    }
    final class AppAdapter extends BaseAdapter implements SectionIndexer {
        private final ArrayList<String> sections=new ArrayList<>();
        private final ArrayList<Integer> positions=new ArrayList<>();private String[] sectionSnapshot=new String[0];
        void rebuildSections(){
            sections.clear();positions.clear();HashSet<String> seen=new HashSet<>();
            for(int i=0;i<activity.filtered.size();i++){
                String name=SearchIndex.normalize(activity.filtered.get(i).label).toUpperCase(Locale.ROOT);
                String letter=name.isEmpty()?"#":new String(Character.toChars(name.codePointAt(0)));
                if(!Character.isLetter(letter.codePointAt(0)))letter="#";
                if(seen.add(letter)){sections.add(letter);positions.add(i);}
            }
            sectionSnapshot=sections.toArray(new String[0]);
        }
        public Object[] getSections(){return sectionSnapshot;}
        public int getPositionForSection(int section){return positions.isEmpty()?0:activity.folderTiles.size()+positions.get(Math.max(0,Math.min(section,positions.size()-1)));}
        public int getSectionForPosition(int p){for(int i=positions.size()-1;i>=0;i--)if(positions.get(i)<=p-activity.folderTiles.size())return i;return 0;}
        public int getCount(){return gridCount();}public Object getItem(int i){return i<activity.folderTiles.size()?activity.folderTiles.get(i):activity.filtered.get(i-activity.folderTiles.size());}public long getItemId(int i){return i;}
        @Override public int getViewTypeCount(){return 2;}
        @Override public int getItemViewType(int i){return i<activity.folderTiles.size()?1:0;}
        public View getView(int p,View old,android.view.ViewGroup parent){
            if(p<activity.folderTiles.size())return folderView(activity.folderTiles.get(p),old);
            Tile tile=old!=null&&old.getTag() instanceof Tile?(Tile)old.getTag():activity.appIcons.createTile(false);
            if(tile.view.getLayoutParams()==null)tile.view.setLayoutParams(new AbsListView.LayoutParams(MATCH,activity.appIcons.tileHeight(false)));
            activity.appIcons.bindTile(tile,activity.filtered.get(p-activity.folderTiles.size()));return tile.view;
        }
    }
    /** Builds the drawer while the main thread is idle so the first swipe does not pay for it. */
    void prebuildDrawer(){
        Looper.myQueue().addIdleHandler(()->{
            if(!activity.visible||activity.startupFailed||activity.isDestroyed()||activity.drawer||activity.settingsOpen||activity.drawerRoot!=null||activity.root==null||!activity.appsLoaded||activity.gestureCandidate||activity.activeDockDrag!=null)return false;
            LinearLayout homeView=activity.root,homeLayer=activity.screen;
            activity.prebuilding=true;
            try{showDrawerContent(false);}
            catch(RuntimeException ex){android.util.Log.w("DotLauncher","Drawer prebuild failed",ex);activity.invalidateDrawer();}
            finally{activity.prebuilding=false;activity.drawer=false;activity.root=homeView;activity.screen=homeLayer;}
            return false;
        });
    }
}
