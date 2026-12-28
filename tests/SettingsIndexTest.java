package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** SettingsIndex: ranking, the entries against the Settings sources both ways, finding and scrolling. Run from the repository root. */
public final class SettingsIndexTest {
    private static int n;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
    private static String read(Path path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(path),StandardCharsets.UTF_8));}
    private static final List<SettingsIndex.Entry> ALL=SettingsIndex.entries();

    /** The entry on page with this title (a card: its title as shown); fails when there is none. */
    private static SettingsIndex.Entry entry(int page,String title){
        for(SettingsIndex.Entry e:ALL)if(e.page==page&&e.title.equals(title))return e;
        throw new AssertionError("no entry "+title+" on page "+page);
    }
    private static SettingsIndex.Entry first(String query){List<SettingsIndex.Entry> found=SettingsIndex.search(query,1);return found.isEmpty()?null:found.get(0);}
    private static void top(String query,SettingsIndex.Entry expected){
        SettingsIndex.Entry got=first(query);
        check(got==expected,"\""+query+"\" ranks "+expected.label+" first, not "+(got==null?"nothing":got.label));
    }
    private static boolean among(String query,int count,SettingsIndex.Entry expected){return SettingsIndex.search(query,count).contains(expected);}
    private static boolean indexed(String title){
        for(SettingsIndex.Entry e:ALL){if(e.title.equals(title)||e.label.equals(title))return true;for(String other:e.also)if(other.equals(title))return true;}
        return false;
    }
    private static boolean hasKeyword(SettingsIndex.Entry e,String word){
        String want=SearchIndex.normalize(word);
        for(String k:e.keywords)if(SearchIndex.normalize(k).equals(want))return true;
        return false;
    }

    /**
     * Titles that are no single literal in the sources, with the source fragments that build them. The drawer tab
     * switches are toggle(Lang.f("Tampilkan %s",labels[tab]),...) over String[] labels={"","Favorit","Terakhir","Kategori"}.
     */
    private static final Map<String,String[]> COMPOSED=new LinkedHashMap<>();
    static{
        for(String tab:new String[]{"Favorit","Terakhir","Kategori"})
            COMPOSED.put("Tampilkan "+tab,new String[]{"toggle(Lang.f(\"Tampilkan %s\",labels[tab]),","String[] labels={\"\",\"Favorit\",\"Terakhir\",\"Kategori\"};"});
        // WARNA's Dari foto row shows the palette's name (fillPhotoRow).
        COMPOSED.put("Dari foto",new String[]{"final int value=LauncherPalette.PHOTO;","String name=LauncherPalette.NAMES[value]"});
    }
    /**
     * Title arguments that are not literals, exactly as written in the call. Each one is a dynamic title that is indexed
     * another way or is not a setting of its own; anything new fails the scan until it is indexed or listed here.
     */
    private static final Map<String,String> DYNAMIC=new LinkedHashMap<>();
    static{
        // SettingsScreen, App Drawer: one switch per drawer tab, indexed as Tampilkan Favorit, Terakhir and Kategori (COMPOSED).
        DYNAMIC.put("Lang.f(\"Tampilkan %s\",labels[tab])","drawer tab switches");
        // SettingsScreen: the short choices() overload passes its caller's title on to the full one.
        DYNAMIC.put("what","choices overload");
        // SettingsScreen, hub: a search result row shows the label of the indexed entry it opens.
        DYNAMIC.put("label","search result rows");
    }
    /**
     * The row helpers and which argument is the title: settingRow(container,title,..), toggle(title,..),
     * settingsCard(body,title), choices(title,..), slider(title,..), sectionTitle(title) (MODEL JAM starts with one).
     */
    private static final String[] HELPERS={"settingRow","toggle","settingsCard","choices","slider","sectionTitle"};
    private static final int[] TITLE_ARG={1,0,1,0,0,0};
    /** A bold 16 sp text over a control is a row title too (Kolom grid, Gaya gerak). */
    private static final Pattern TITLE_TEXT=Pattern.compile("(?<![\\w.])text\\((\"(?:[^\"\\\\]|\\\\.)+\"),16,WHITE,true\\)");
    private static final Pattern LITERAL=Pattern.compile("\"(?:[^\"\\\\]|\\\\.)*\"");
    private static final Pattern TERNARY=Pattern.compile("[^\"]*\\?\\s*(\"(?:[^\"\\\\]|\\\\.)*\")\\s*:\\s*(\"(?:[^\"\\\\]|\\\\.)*\")");
    private static final Pattern DECLARATION=Pattern.compile("[A-Za-z_][\\w.]*(?:\\[\\])?\\s+[A-Za-z_]\\w*");

    public static void main(String[] args)throws Exception{
        SettingsIndex.Entry latar=entry(3,"LATAR"),getar=entry(3,"Getaran sentuh"),halus=entry(3,"Gerakan halus (refresh tinggi)");
        SettingsIndex.Entry dock=entry(1,"DOCK"),transparency=entry(1,"Transparansi Dock"),packs=entry(3,"PAKET TEMA");

        // Ranking for common queries.
        top("wallpaper",latar);top("Wallpaper ",latar);top("foto",latar);top("latar belakang",latar);
        top("getar",getar);top("vibrasi",getar);top("haptic",getar);top("getran",getar);
        top("120",halus);top("120hz",halus);top("120 hz",halus);top("fps",halus);
        top("dock",dock);check(among("dock",5,transparency),"dock lists the transparency slider among the first five");
        top("transparansi dock",transparency);top("transparan",transparency);top("transparan dok",transparency);top("transparasi dock",transparency);top("opacity",transparency);
        top("kosmos",packs);top("nebula",packs);top("mars",packs);top("tema",packs);top("theme",packs);
        // A title match outranks the same word as a keyword: Refresh aplikasi before Gerakan halus.
        top("refresh",entry(4,"Refresh aplikasi"));check(among("refresh",2,halus),"refresh also finds Gerakan halus");
        top("klasik",entry(1,"TATA LETAK HOME"));top("grid bebas",entry(1,"TATA LETAK HOME"));
        top("analog",entry(6,"MODEL JAM"));top("kaca dock",entry(1,"Efek kaca Dock"));top("dok",dock);
        top("tampilan",entry(3,"Tampilan"));top("jam",entry(6,"Jam"));top("drawer",entry(2,"App Drawer"));
        top("kolom",entry(2,"Kolom grid"));top("laci",entry(2,"App Drawer"));top("cadangan",entry(4,"BACKUP"));top("pilih gambar",entry(3,"Ganti gambar"));
        check(SettingsIndex.search("",10).isEmpty()&&SettingsIndex.search("   ",10).isEmpty(),"an empty query finds nothing");
        check(SettingsIndex.search("xqzvw",10).isEmpty()&&SettingsIndex.search("bluetooth",10).isEmpty(),"no match, no results");
        check(SettingsIndex.search("a",5).size()==5&&SettingsIndex.search("dock",0).isEmpty(),"the limit holds");
        // Typing "wallpaper": from its third letter the Latar card leads, the destructive Hapus wallpaper never does.
        // "w" and "wa" start the Warna title (and "w" Widget Home), which lead by the title rule; Latar is among the first four.
        for(int i=1;i<="wallpaper".length();i++){
            String prefix="wallpaper".substring(0,i);
            if(i>=3)top(prefix,latar);else check(among(prefix,4,latar),prefix+" lists Latar among the first four");
            check(first(prefix)!=entry(3,"Hapus wallpaper"),prefix+" does not lead with Hapus wallpaper");
        }
        top("foto wallpaper",latar);check(!among("foto wallpaper",40,entry(3,"WARNA")),"foto wallpaper: Latar, not Warna");
        // Dot has no font setting: nothing matches by a typo of foto.
        check(SettingsIndex.search("font",10).isEmpty()&&SettingsIndex.search("fonts",10).isEmpty(),"font finds nothing");
        // Indonesian commands: a query of several words that finds nothing is tried again without verbs and fillers.
        SettingsIndex.Entry photoRow=entry(3,LauncherPalette.NAMES[LauncherPalette.PHOTO]),strip=entry(1,"Pratinjau Dock"),warna=entry(3,"WARNA");
        top("ganti tema",packs);top("ubah wallpaper",latar);top("matikan getaran",getar);top("nyalakan getaran",getar);
        top("sembunyikan nama ikon",entry(1,"Nama ikon Home"));check(among("sembunyikan nama ikon",2,entry(2,"Nama ikon Drawer")),"both icon label switches");
        top("cara ganti wallpaper",latar);top("home dan dock",entry(1,"Home & Dock"));
        check(SettingsIndex.withoutFillers(new SearchIndex.Query("Matikan  Getaran di Home")).equals("getaran home")&&SettingsIndex.withoutFillers(new SearchIndex.Query("ganti ke")).isEmpty(),"fillers go, the rest stays in order");
        check(SettingsIndex.search("ganti untuk",10).isEmpty(),"only fillers: nothing");
        top("tampilkan jam",entry(6,"Tampilkan jam dan tanggal"));top("pilih gambar",entry(3,"Ganti gambar"));
        // Every palette is dark, so dark mode is Warna; AMOLED is pure black.
        top("mode gelap",warna);top("dark mode",warna);top("tema gelap",warna);top("gelap",entry(3,"Kegelapan"));check(among("gelap",2,warna),"gelap also finds Warna");
        // Dari foto is a row of its own, and the Dock strip is found by its content description.
        top("dari foto",photoRow);top("warna wallpaper",photoRow);top("pratinjau dock",strip);top("preview dock",strip);
        check(photoRow.kind==SettingsIndex.ROW&&photoRow.path().equals("Tampilan › Warna")&&photoRow.note==null,"Dari foto: a WARNA row on every look");
        check(strip.kind==SettingsIndex.VIEW&&strip.shows(Look.dockDescription(5,true,55,true,false))&&!strip.shows("Pratinjau Dockx")&&!strip.shows("Pratinjau"),"the strip is its content description");
        check(!among("dock",5,strip)&&among("dock",5,transparency),"a preview ranks after the settings that match as well");
        // Rows the current mode does not show: after the others, with the reason in the subtitle.
        int grid=SettingsIndex.ON_GRID|SettingsIndex.ON_FOTO|SettingsIndex.ON_SAVED|SettingsIndex.ON_LOADED;
        SettingsIndex.Entry left=entry(1,"Dock landscape di kiri"),kegelapan=entry(3,"Kegelapan");
        List<SettingsIndex.Entry> gridDock=SettingsIndex.search("dock",40,grid);boolean late=false;
        for(SettingsIndex.Entry e:gridDock){if(!e.available(grid))late=true;else check(!late,"an available row after an unavailable one: "+e.label);}
        check(late&&gridDock.indexOf(left)>gridDock.indexOf(transparency)&&SettingsIndex.search("dock",40).indexOf(left)<SettingsIndex.search("dock",40).indexOf(transparency),"on grid Home the Klasik-only row goes last");
        check(left.brief(grid).equals("hanya di Klasik")&&left.brief(SettingsIndex.ON_KLASIK)==null&&entry(1,"Edit Home").brief(SettingsIndex.ON_KLASIK).equals("hanya di Grid bebas"),"the brief note");
        check(kegelapan.brief(0).equals("hanya dengan Foto saya")&&kegelapan.brief(SettingsIndex.ON_FOTO).equals("setelah foto dipilih")&&kegelapan.brief(SettingsIndex.ON_FOTO|SettingsIndex.ON_SAVED).equals("setelah foto dimuat")&&kegelapan.brief(SettingsIndex.ALL)==null,"what Foto saya still lacks");
        check(kegelapan.reason(0).equals(SettingsIndex.PHOTO)&&kegelapan.reason(SettingsIndex.ON_FOTO).equals(SettingsIndex.NO_PHOTO)&&kegelapan.reason(SettingsIndex.ON_FOTO|SettingsIndex.ON_SAVED).equals(SettingsIndex.PHOTO_UNREADABLE),"the toast says the real reason");
        check(entry(3,"Ganti gambar").available(SettingsIndex.ON_FOTO)&&!entry(3,"Hapus wallpaper").available(SettingsIndex.ON_FOTO)&&entry(3,"Hapus wallpaper").available(SettingsIndex.ON_FOTO|SettingsIndex.ON_SAVED),"Pilih gambar shows with Foto saya, Hapus wallpaper once a photo is saved");
        check(entry(3,"Ikon monokrom").brief(0).equals("hanya dengan Dot Mono")&&entry(3,"Kembalikan tampilan sebelumnya").brief(0).equals("setelah paket tema dipakai"),"Mono and undo");
        List<SettingsIndex.Entry> docks=SettingsIndex.search("dock",40);
        for(int i=1;i<docks.size();i++)check(docks.get(i-1).score(new SearchIndex.Query("dock"))<=docks.get(i).score(new SearchIndex.Query("dock")),"results come best first");

        // The entries: pages, cards before their rows, names, notes.
        int[] perPage=new int[SettingsIndex.PAGES.length];
        Map<Integer,Set<String>> cards=new HashMap<>();
        Set<String> seen=new HashSet<>();
        for(SettingsIndex.Entry e:ALL){
            check(e.page>=1&&e.page<SettingsIndex.PAGES.length,e.title+": a page of Settings");perPage[e.page]++;
            check(seen.add(e.page+"/"+e.title),"one entry per title and page: "+e.title);
            check(!e.title.trim().isEmpty()&&e.title.equals(e.title.trim())&&!e.label.isEmpty(),"title and label: "+e.title);
            check(e.keywords.length>0,e.title+" has keywords");
            for(String k:e.keywords)check(k.equals(k.toLowerCase(Locale.ROOT))&&!k.isEmpty(),e.title+": keywords in lower case: "+k);
            if(e.kind==SettingsIndex.PAGE){check(e.title.equals(SettingsIndex.PAGES[e.page])&&e.card==null&&e.note==null&&e.path().isEmpty(),"page entry "+e.title);cards.put(e.page,new HashSet<>());continue;}
            check(cards.containsKey(e.page),e.title+" comes after its page");
            if(e.kind==SettingsIndex.CARD){
                check(e.card==null&&e.note==null&&e.label.toUpperCase(Locale.ROOT).equals(e.title)&&!e.label.equals(e.title),"card "+e.title+" is named in sentence case: "+e.label);
                check(e.path().equals(SettingsIndex.PAGES[e.page]),"a card's path is its page: "+e.path());
                cards.get(e.page).add(e.label);
            }else{
                check(e.card!=null&&cards.get(e.page).contains(e.card),e.title+" comes after its card "+e.card);
                check(e.label.equals(e.title),e.title+" shows its title");
                check(e.path().equals(SettingsIndex.PAGES[e.page]+" › "+e.card),"path "+e.path());
            }
            if(e.note!=null)check(!e.note.trim().isEmpty()&&e.note.length()<=48,e.title+": a short note");
        }
        check(latar.path().equals("Tampilan")&&entry(3,"Kegelapan").path().equals("Tampilan › Latar"),"Halaman › Kartu");
        for(int p=1;p<perPage.length;p++)check(perPage[p]>1,"page "+p+" has entries");
        // Rows that only some modes show carry the note the toast uses.
        String[][] notes={{"1","Tampilkan Pintasan",SettingsIndex.KLASIK},{"1","Tampilkan Terakhir Dibuka",SettingsIndex.KLASIK},{"1","Dock landscape di kiri",SettingsIndex.KLASIK},
            {"1","Ukuran grid",SettingsIndex.GRID},{"1","Tampilkan blok Terakhir dibuka",SettingsIndex.GRID},{"1","Edit Home",SettingsIndex.GRID},
            {"3","Ikon monokrom",SettingsIndex.MONO},{"3","Kegelapan",SettingsIndex.PHOTO},{"3","Tampilkan di Drawer",SettingsIndex.PHOTO},{"3","Ganti gambar",SettingsIndex.PHOTO},
            {"3","Hapus wallpaper",SettingsIndex.PHOTO},{"3","Kembalikan tampilan sebelumnya",SettingsIndex.UNDO}};
        int noted=0;for(SettingsIndex.Entry e:ALL)if(e.note!=null)noted++;
        check(noted==notes.length,"only the mode-dependent rows have notes: "+noted);
        for(String[] row:notes)check(row[2].equals(entry(Integer.parseInt(row[0]),row[1]).note),row[1]+": "+row[2]);
        // The pages in the hub's order, each from the top.
        int[] order={1,2,3,6,4,5};int at=0;
        for(SettingsIndex.Entry e:ALL)if(e.kind==SettingsIndex.PAGE)check(e.page==order[at++],"pages in hub order");
        check(at==order.length,"every page");
        // Options without a title of their own are keywords of their card or control.
        for(String name:WallpaperPolicy.BACKDROP_NAMES)check(hasKeyword(latar,name),"Latar knows "+name);
        for(String name:Decor.NAMES)check(hasKeyword(entry(3,"HIASAN"),name),"Hiasan knows "+name);
        for(String name:LauncherPalette.NAMES)check(hasKeyword(entry(3,"WARNA"),name),"Warna knows "+name);
        for(ThemePacks.Pack pack:ThemePacks.PACKS)check(hasKeyword(packs,pack.name),"Paket tema knows "+pack.name);
        for(String name:ClockStyle.NAMES)check(hasKeyword(entry(6,"MODEL JAM"),name),"Model jam knows "+name);
        for(String name:MotionStyle.NAMES)check(hasKeyword(entry(3,"Gaya gerak"),name),"Gaya gerak knows "+name);
        check(hasKeyword(entry(1,"TATA LETAK HOME"),"grid bebas")&&hasKeyword(entry(1,"TATA LETAK HOME"),"klasik"),"Tata letak Home knows its segments");
        check(hasKeyword(entry(2,"Kolom grid"),"4 kolom")&&hasKeyword(entry(2,"Kolom grid"),"5 kolom"),"Kolom grid knows its segments");
        check(hasKeyword(entry(1,"BUKA DRAWER"),"swipe up")&&hasKeyword(entry(1,"BUKA DRAWER"),"tombol drawer"),"Buka Drawer knows its choices");
        check(DrawerTabs.COUNT==4,"three drawer tab switches after Semua");

        // Finding the row on its page.
        check(transparency.shows("Transparansi Dock 55%")&&transparency.shows("Transparansi Dock")&&!transparency.shows("Transparansi Docks"),"a slider label shows its value after the title");
        check(getar.shows("Getaran sentuh")&&!getar.shows("Getaran sentuh 5")&&!getar.shows("getaran sentuh")&&!getar.shows(null),"other entries need the exact text");
        check(latar.shows("LATAR")&&!latar.shows("Latar"),"a card is found by its title as shown");
        check(entry(3,"Ganti gambar").shows("Pilih gambar"),"a row is found by its other title");
        // On one page no entry may claim another entry's text, or the outline could land on the wrong row.
        for(SettingsIndex.Entry a:ALL)for(SettingsIndex.Entry b:ALL){
            if(a==b||a.page!=b.page||a.kind==SettingsIndex.PAGE||b.kind==SettingsIndex.PAGE)continue;
            check(!a.shows(b.title),a.title+" would match "+b.title);
            for(String other:b.also)check(!a.shows(other),a.title+" would match "+other);
        }
        // Scrolling a row into view with a margin.
        check(SettingsIndex.revealScroll(100,200,0,700,24)==0,"already in view: no scroll");
        check(SettingsIndex.revealScroll(24,100,0,700,24)==0,"in view with exactly the margin");
        check(SettingsIndex.revealScroll(900,960,0,700,24)==284,"below: its bottom plus the margin at the viewport's bottom");
        check(SettingsIndex.revealScroll(600,676,0,700,24)==0&&SettingsIndex.revealScroll(600,677,0,700,24)==1,"just in, just out");
        check(SettingsIndex.revealScroll(100,160,500,700,24)==76,"above: its top minus the margin");
        check(SettingsIndex.revealScroll(300,1200,0,700,24)==276,"taller than the viewport: its top");
        check(SettingsIndex.revealScroll(10,60,100,700,24)==0,"never above the top");

        // The sources: every file except Ui that calls a row helper. Ui declares them.
        Map<String,String> sources=new TreeMap<>();List<String> titles=new ArrayList<>();Set<String> dynamicSeen=new HashSet<>();
        try(java.util.stream.Stream<Path> files=Files.walk(Paths.get("app/src/main/java"))){
            for(Path path:(Iterable<Path>)files.filter(p->p.toString().endsWith(".java")).sorted()::iterator){
                String file=path.getFileName().toString();if(file.equals("Ui.java"))continue;
                String code=stripComments(read(path));boolean rows=false;
                for(int h=0;h<HELPERS.length;h++)for(List<String> call:calls(code,HELPERS[h])){
                    if(DECLARATION.matcher(call.get(0)).matches())continue;
                    check(call.size()>TITLE_ARG[h],file+": "+HELPERS[h]+" call with its title: "+call);
                    rows=true;String arg=call.get(TITLE_ARG[h]);
                    if(arg.equals("null"))continue;
                    if(LITERAL.matcher(arg).matches()){titles.add(unquote(arg));continue;}
                    Matcher choice=TERNARY.matcher(arg);
                    if(choice.matches()){titles.add(unquote(choice.group(1)));titles.add(unquote(choice.group(2)));continue;}
                    check(DYNAMIC.containsKey(arg),file+": "+HELPERS[h]+"("+arg+"...) has a title that is not a literal: index it, or add it to DYNAMIC with a comment");
                    dynamicSeen.add(arg);
                }
                if(rows){Matcher bold=TITLE_TEXT.matcher(code);while(bold.find())titles.add(unquote(bold.group(1)));}
                if(rows)sources.put(file,code);
            }
        }
        check(sources.keySet().containsAll(Arrays.asList("SettingsScreen.java","ThemePackSettings.java","HomeGridScreen.java")),"Settings sources: "+sources.keySet());
        check(dynamicSeen.equals(DYNAMIC.keySet()),"every DYNAMIC title is still in the sources: "+dynamicSeen);
        // Every literal title passed to a row helper is indexed: rows and switches by title, cards by their title as shown,
        // and the Latar and Hiasan segments, which have no text above them, by the card named like the control.
        for(String title:titles)check(indexed(title),"not indexed: "+title);
        // Every indexed title is in the Settings sources: as a literal, as a slider's label before its value, or composed.
        String all=String.join("\n",sources.values());
        for(SettingsIndex.Entry e:ALL){
            List<String> texts=new ArrayList<>();texts.add(e.title);texts.addAll(Arrays.asList(e.also));
            for(String text:texts){
                boolean found=all.contains("\""+text+"\"")||e.kind==SettingsIndex.SLIDER&&all.contains("\""+text+" \"")
                    ||e.kind==SettingsIndex.VIEW&&Look.dockDescription(5,false,0,false,false).startsWith(text+",")&&all.contains("Look.dockDescription(");
                if(!found&&COMPOSED.containsKey(text)){found=true;for(String part:COMPOSED.get(text))found&=all.contains(part);}
                check(found,"indexed title not in the Settings sources: "+text);
            }
        }
        for(String title:COMPOSED.keySet())check(indexed(title),"composed title indexed: "+title);
        check(LauncherPalette.NAMES[LauncherPalette.PHOTO].equals("Dari foto"),"the Dari foto row's name");
        // Each entry is built on its own page: its title is in the code of that page, not only somewhere in Settings.
        String screen=sources.get("SettingsScreen.java"),packCode=sources.get("ThemePackSettings.java"),gridCode=sources.get("HomeGridScreen.java"),lookCode=sources.get("LookPreviews.java");
        int six=screen.indexOf("}else if(activity.settingsPage==6){");
        Map<Integer,String> pageCode=new HashMap<>();
        pageCode.put(1,between(screen,"}else if(activity.settingsPage==1){","}else if(activity.settingsPage==2){")+member(gridCode,"void settingsRows(LinearLayout card){")+member(lookCode,"DockPreview dockStrip(LinearLayout group){"));
        pageCode.put(2,between(screen,"}else if(activity.settingsPage==2){","}else if(activity.settingsPage==3){"));
        pageCode.put(3,member(screen,"private void tampilan(LinearLayout body){")+member(screen,"private void fillPhotoRow(LinearLayout row){")+member(packCode,"void card(LinearLayout body,boolean redraw){")+member(lookCode,"void card(LinearLayout body){"));
        pageCode.put(4,between(screen,"}else if(activity.settingsPage==4){","}else if(activity.settingsPage==6){"));
        pageCode.put(6,between(screen,"}else if(activity.settingsPage==6){","\n        }else{\n"));
        pageCode.put(5,screen.substring(screen.indexOf("\n        }else{\n",six),screen.indexOf("gap(body,8);sc.addView(body);",six)));
        check(between(screen,"}else if(activity.settingsPage==3){","}else if(activity.settingsPage==4){").trim().equals("tampilan(body);"),"Tampilan is built by tampilan()");
        for(SettingsIndex.Entry e:ALL){
            if(e.kind==SettingsIndex.PAGE)continue;
            String code=pageCode.get(e.page);
            for(String text:allTitles(e))check(builds(code,e,text),e.title+" is built on "+SettingsIndex.PAGES[e.page]+": "+text);
        }
        // The mode notes: a row needing an ON_ bit is built under that mode's condition on its page, and every row built
        // under such a condition needs the bit. Foto saya's photo loaded implies one is saved.
        Object[][] guards={{SettingsIndex.ON_KLASIK,new String[]{"if(klasik)"}},{SettingsIndex.ON_GRID,new String[]{"if(active()){"}},
            {SettingsIndex.ON_MONO,new String[]{"if(activity.themeMode==LauncherPalette.MONO)"}},{SettingsIndex.ON_FOTO,new String[]{"if(mode==WallpaperPolicy.BACKDROP_PHOTO){"}},
            {SettingsIndex.ON_SAVED,new String[]{"if(activity.photoSaved)","if(activity.wallpaperBitmap!=null){"}},{SettingsIndex.ON_LOADED,new String[]{"if(activity.wallpaperBitmap!=null){"}},
            {SettingsIndex.ON_UNDO,new String[]{"if(undo!=null)"}}};
        int bits=0;
        for(Object[] guard:guards){
            int bit=(Integer)guard[0];bits|=bit;
            List<String> regions=new ArrayList<>();
            for(String code:pageCode.values())for(String condition:(String[])guard[1])regions.addAll(guarded(code,condition));
            check(!regions.isEmpty(),"a condition for ON_ bit "+bit);
            for(SettingsIndex.Entry e:ALL){
                if((e.needs&bit)==0)continue;
                boolean under=false;for(String region:regions)under|=builds(region,e,e.title);
                check(under,e.title+" is built under its mode's condition, bit "+bit);
            }
            for(String region:regions)for(int h=0;h<HELPERS.length;h++)for(List<String> call:calls(region,HELPERS[h])){
                if(call.size()<=TITLE_ARG[h])continue;
                for(String title:literals(call.get(TITLE_ARG[h]))){SettingsIndex.Entry e=byTitle(title);check(e!=null&&(e.needs&bit)!=0,title+" is built under bit "+bit+" without that note");}
            }
        }
        check(bits==SettingsIndex.ALL,"every ON_ bit has its condition");
        // The page names are SettingsScreen's own.
        Matcher pages=Pattern.compile("PAGE_TITLES=\\{([^}]*)\\}").matcher(sources.get("SettingsScreen.java"));
        check(pages.find(),"PAGE_TITLES found");
        List<String> named=new ArrayList<>();Matcher lit=LITERAL.matcher(pages.group(1));while(lit.find())named.add(unquote(lit.group()));
        check(named.equals(Arrays.asList(SettingsIndex.PAGES)),"SettingsIndex.PAGES is PAGE_TITLES: "+named);

        // The hub: the field, the search key, Back to the results and leaving Settings; the keyboard leaves the results room.
        String settings=sources.get("SettingsScreen.java"),main=read(Paths.get("app/src/main/java/id/dot/launcher/MainActivity.java"));
        check(settings.contains("SearchBox box=searchBox(\"Cari pengaturan\");activity.screen.addView(box.shell,lp(MATCH,52));"),"the hub's search field above the scroll");
        check(settings.contains("field.setOnEditorActionListener((v,id,event)->{hideKeyboard();v.clearFocus();return true;});"),"the search key hides the keyboard");
        check(settings.contains("if(activity.settingsPage!=0){renderSettingsPage(0,searching()?resultsY:0);return;}\n        query=\"\";resultsY=0;hideKeyboard();"),"Back: a page to the hub and its results, the hub out of Settings without the query");
        check(settings.contains("void showOptions(){\n        query=\"\";resultsY=0;"),"opening Settings starts without a query");
        check(settings.contains("String reason=result.reason(on);\n        toast(reason!=null?Lang.t(reason):\"Tidak tersedia di mode ini\");"),"a missing row says why, with the real reason");
        // Finding 1 and 11: one status line under the field, a polite live region whose text changes in place.
        String hub=method(settings,"private void hubSearch(LinearLayout body,LinearLayout normal){"),results=method(settings,"private void showResults(LinearLayout results,View normal){");
        check(hub.contains("status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);")&&hub.contains("hubStatus=status;")&&!results.contains("setAccessibilityLiveRegion")&&!results.contains("text(\"Tidak ada"),"the status line is made once per hub, not per keystroke");
        check(results.contains("status(Lang.n(count,\"%d hasil\"));")&&results.contains("status(Lang.f(\"Tidak ada pengaturan untuk “%s”\",query.trim()));")&&results.contains("status(\"Menyiapkan pencarian…\");"),"how many, none, or not ready");
        String status=method(settings,"private void status(String text){");
        check(status.indexOf("line.setVisibility(View.VISIBLE);")<status.indexOf("line.setText(text);")&&status.contains("if(!text.contentEquals(line.getText()))"),"shown before its text changes, and only changed when it differs");
        check(method(settings,"private void point(ScrollView sc,LinearLayout body,View found){").contains("focusForTalkBack(target);")&&method(settings,"private void focusForTalkBack(final View target){").contains("ACTION_ACCESSIBILITY_FOCUS")&&method(settings,"private void focusForTalkBack(final View target){").contains("isTouchExplorationEnabled()"),"TalkBack's focus goes to the outlined row, only with TalkBack");
        // Finding 3: unavailable rows say why in their subtitle and come last.
        check(results.contains("SettingsIndex.search(query,RESULTS,on)")&&results.contains("if(brief!=null)where=where+\" · \"+brief;"),"the current mode goes into the ranking and the subtitle");
        // Finding 5 and 6: a photo still loading is waited for; a redraw within the outline's second points again.
        check(settings.contains("private static final long PHOTO_WAIT=2000;")&&method(settings,"private void openResult(SettingsIndex.Entry result){").contains("activity.wallpapers.photoLoading()"),"Foto saya's photo is waited for");
        check(settings.contains("if(again!=null){if(again.page==activity.settingsPage&&android.os.SystemClock.uptimeMillis()<pointUntil)reveal(again);else pointing=null;}"),"a redraw of the page points at the row again");
        // Finding 10: the page list hides the keyboard, and hideKeyboard works after focus left the field.
        check(settings.contains("press(item,R_MD,()->{hideKeyboard();renderSettingsPage(next,0);});"),"the page list hides the keyboard first");
        String ui=read(Paths.get("app/src/main/java/id/dot/launcher/Ui.java")),hide=method(ui,"final void hideKeyboard(){");
        check(hide.contains("insets.isVisible(WindowInsets.Type.ime())")&&hide.contains("imm.hideSoftInputFromWindow(host.getWindowToken(),0)")&&hide.contains("controller.hide(WindowInsets.Type.ime());"),"a keyboard left without a field is hidden through the window");
        // Finding 12: Back to the results restores their scroll before the first frame.
        check(!settings.contains("sc.post(()->{if(activity.settingsOpen&&activity.settingsScroll==sc)sc.scrollTo(0,restoreY);});")&&settings.contains("if(restoreY>0)sc.getViewTreeObserver().addOnPreDrawListener("),"restored in a pre-draw listener");
        // Finding 13: the keyboard leaving during the outline's second keeps the row in view.
        check(method(settings,"private void scrollInto(ScrollView sc,android.graphics.Rect span){").contains("-keyboardOver(sc)")&&method(settings,"private void keepInView(final ScrollView sc,final android.graphics.Rect span){").contains("sc.setOnApplyWindowInsetsListener("),"the part the keyboard covers is left out, and insets changes scroll again");
        // Finding 15: built once per process off the main thread; the app never builds it on a search.
        check(main.contains("SettingsIndex.prepare(()->mainHandler.post(settingsScreen::indexReady));")&&results.indexOf("if(!SettingsIndex.ready())")>=0&&results.indexOf("if(!SettingsIndex.ready())")<results.indexOf("SettingsIndex.search("),"the hub waits for the index");
        try(java.util.stream.Stream<Path> files=Files.walk(Paths.get("app/src/main/java"))){
            for(Path path:(Iterable<Path>)files.filter(f->f.toString().endsWith(".java")&&!f.getFileName().toString().equals("SettingsIndex.java"))::iterator)
                check(!read(path).contains("SettingsIndex.entries()")&&!read(path).contains("SettingsIndex::entries"),path.getFileName()+" builds the index itself");
        }
        check(settings.contains("if(!activity.motionEnabled()){host.postDelayed(()->overlay.remove(line),1000);return;}"),"without motion the outline shows and goes without animating");
        check(main.contains("HomeGridLayout.padsForIme(drawer||(settingsOpen||rendersSettings)&&settingsPage==0,gridHome.active())"),"the hub's results stay above the keyboard");

        StringBuilder counts=new StringBuilder();
        for(int p:order)counts.append(counts.length()==0?"":", ").append(SettingsIndex.PAGES[p]).append(' ').append(perPage[p]);
        System.out.println("SettingsIndex: "+n+" checks passed; "+ALL.size()+" entries ("+counts+")");
    }

    /** The text of the method that starts with head, up to the next line that closes a member at four spaces. */
    private static String method(String code,String head){
        int a=code.indexOf(head);if(a<0)throw new AssertionError("missing "+head);
        int b=code.indexOf("\n    }",a);if(b<0)throw new AssertionError("no end of "+head);
        return code.substring(a,b);
    }
    /** The text between the first from and the next to after it. */
    private static String between(String code,String from,String to){
        int a=code.indexOf(from);if(a<0)throw new AssertionError("missing "+from);
        int b=code.indexOf(to,a+from.length());if(b<0)throw new AssertionError("missing "+to+" after "+from);
        return code.substring(a+from.length(),b);
    }
    /** The member that starts with head, through its closing brace. */
    private static String member(String code,String head){
        int a=code.indexOf(head);if(a<0)throw new AssertionError("missing "+head);
        int open=code.indexOf('{',a),depth=0;
        for(int i=open;i<code.length();i++){
            char c=code.charAt(i);
            if(c=='"'||c=='\''){i=literalEnd(code,i);continue;}
            if(c=='{')depth++;else if(c=='}'&&--depth==0)return code.substring(a,i+1);
        }
        throw new AssertionError("unclosed "+head);
    }
    /** What condition guards in code: the block it opens (it ends with a brace), or the one statement after it. */
    private static List<String> guarded(String code,String condition){
        List<String> found=new ArrayList<>();
        for(int at=code.indexOf(condition);at>=0;at=code.indexOf(condition,at+1)){
            int start=at+condition.length(),depth=condition.endsWith("{")?1:0;
            for(int i=start;i<code.length();i++){
                char c=code.charAt(i);
                if(c=='"'||c=='\''){i=literalEnd(code,i);continue;}
                if(c=='{'||c=='(')depth++;
                else if(c=='}'||c==')'){if(--depth==0&&condition.endsWith("{")){found.add(code.substring(start,i));break;}}
                else if(c==';'&&depth==0){found.add(code.substring(start,i));break;}
            }
        }
        return found;
    }
    /** The entry's title and its other titles. */
    private static List<String> allTitles(SettingsIndex.Entry e){List<String> t=new ArrayList<>();t.add(e.title);t.addAll(Arrays.asList(e.also));return t;}
    /** Whether code builds text for e: as a literal, a slider's label before its value, its composed parts, or for a VIEW its description. */
    private static boolean builds(String code,SettingsIndex.Entry e,String text){
        if(code.contains("\""+text+"\"")||e.kind==SettingsIndex.SLIDER&&code.contains("\""+text+" \""))return true;
        if(e.kind==SettingsIndex.VIEW)return code.contains("Look.dockDescription(");
        if(!COMPOSED.containsKey(text))return false;
        for(String part:COMPOSED.get(text))if(!code.contains(part))return false;
        return true;
    }
    /** The string literals of an argument: one, both sides of a ternary, or none. */
    private static List<String> literals(String arg){
        List<String> out=new ArrayList<>();
        if(LITERAL.matcher(arg).matches())out.add(unquote(arg));
        else{Matcher choice=TERNARY.matcher(arg);if(choice.matches()){out.add(unquote(choice.group(1)));out.add(unquote(choice.group(2)));}}
        return out;
    }
    /** The entry with this title, or one of its other titles; null when none. */
    private static SettingsIndex.Entry byTitle(String title){
        for(SettingsIndex.Entry e:ALL){if(e.title.equals(title))return e;for(String other:e.also)if(other.equals(title))return e;}
        return null;
    }
    /** code without comments, string and char literals kept. */
    private static String stripComments(String s){
        StringBuilder b=new StringBuilder(s.length());
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c=='"'||c=='\''){int end=literalEnd(s,i);b.append(s,i,end+1);i=end;continue;}
            if(c=='/'&&i+1<s.length()&&s.charAt(i+1)=='/'){while(i+1<s.length()&&s.charAt(i+1)!='\n')i++;continue;}
            if(c=='/'&&i+1<s.length()&&s.charAt(i+1)=='*'){int end=s.indexOf("*/",i+2);i=end<0?s.length():end+1;b.append(' ');continue;}
            b.append(c);
        }
        return b.toString();
    }
    /** Where the string or char literal that opens at i closes. */
    private static int literalEnd(String s,int i){
        char quote=s.charAt(i);
        for(int j=i+1;j<s.length();j++){char c=s.charAt(j);if(c=='\\'){j++;continue;}if(c==quote||c=='\n')return j;}
        return s.length()-1;
    }
    /** The arguments of each call to name(, also through the activity's parts (activity.ui.name(, ui.name(), split at top-level commas. */
    private static List<List<String>> calls(String code,String name){
        List<List<String>> found=new ArrayList<>();
        Matcher m=Pattern.compile("(?<![\\w.])(?:activity\\.\\w+\\.|ui\\.)?"+name+"\\(").matcher(code);
        while(m.find()){
            List<String> args=new ArrayList<>();StringBuilder arg=new StringBuilder();int depth=0;
            for(int i=m.end();i<code.length();i++){
                char c=code.charAt(i);
                if(c=='"'||c=='\''){int end=literalEnd(code,i);arg.append(code,i,end+1);i=end;continue;}
                if(c=='('||c=='{'||c=='[')depth++;
                else if(c==')'||c=='}'||c==']'){if(depth==0)break;depth--;}
                else if(c==','&&depth==0){args.add(arg.toString().trim());arg.setLength(0);continue;}
                arg.append(c);
            }
            args.add(arg.toString().trim());found.add(args);
        }
        return found;
    }
    private static String unquote(String literal){return literal.substring(1,literal.length()-1).replace("\\\"","\"").replace("\\\\","\\");}
}
