package id.dot.launcher;
import java.util.*;

/**
 * SearchResults: which shortcuts match and the top app's shortcuts, the row caps by app rows, the settings filter, the
 * panel's order, the search key, the web and Play Store queries and the texts TalkBack reads.
 */
public final class SearchResultsTest {
    private static int n;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
    private static final Set<String> NONE=Collections.emptySet();
    private static final List<String> NO_RECENT=Collections.emptyList();

    private static SearchResults.Shortcut shortcut(String key,String app,String label,String longLabel,int rank,int order){
        SearchResults.Shortcut s=new SearchResults.Shortcut(key,label,longLabel,rank,order);s.appKey=app;return s;
    }
    private static List<String> keys(List<? extends SearchResults.Shortcut> list){List<String> out=new ArrayList<>();for(SearchResults.Shortcut s:list)out.add(s.key);return out;}
    private static List<String> pick(String query,List<SearchResults.Shortcut> all,Set<String> hidden,List<String> recent,String top,int topScore){
        return keys(SearchResults.shortcuts(new SearchIndex.Query(query),all,hidden,recent,top,topScore));
    }
    private static List<String> pick(String query,List<SearchResults.Shortcut> all){return pick(query,all,NONE,NO_RECENT,null,-1);}
    @SafeVarargs private static <T> List<T> list(T... items){return Arrays.asList(items);}
    private static int[] rows(int shortcuts,int settings,int apps,int columns){return SearchResults.rows(shortcuts,settings,apps,columns);}
    private static SettingsIndex.Entry entry(int page,String title){
        for(SettingsIndex.Entry e:SettingsIndex.entries())if(e.page==page&&e.title.equals(title))return e;
        throw new AssertionError("no entry "+title);
    }
    private static List<String> labels(List<SettingsIndex.Entry> list){List<String> out=new ArrayList<>();for(SettingsIndex.Entry e:list)out.add(e.label);return out;}

    public static void main(String[] args)throws Exception{
        String wa="com.whatsapp/com.whatsapp.Main",tg="org.telegram/org.telegram.Main",maps="com.google.maps/com.google.maps.Main",work="com.whatsapp/com.whatsapp.Main@profile:10";
        List<SearchResults.Shortcut> all=new ArrayList<>(Arrays.asList(
            shortcut("0/wa/new",wa,"Chat baru","Mulai chat baru",1,0),
            shortcut("0/wa/cam",wa,"Kamera",null,0,1),
            shortcut("0/wa/budi",wa,"Budi",null,2,2),
            shortcut("0/wa/ani",wa,"Ani",null,3,3),
            shortcut("0/tg/new",tg,"New chat",null,0,4),
            shortcut("0/tg/saved",tg,"Saved messages",null,1,5),
            shortcut("0/maps/home",maps,"Home","Navigate home",0,6),
            shortcut("0/maps/work",maps,"Work",null,1,7),
            shortcut("10/wa/new",work,"Chat baru",null,0,8),
            shortcut("0/gone/chat","","Chat lama",null,0,9)));

        // Label matches: the short or the long label, by score; never the package, never a typo, never an app outside the catalog.
        check(pick("chat",all).equals(list("10/wa/new","0/wa/new","0/tg/new")),"chat: the prefixes by rank, then New chat: "+pick("chat",all));
        check(pick("chat",all,NONE,list(wa),null,-1).equals(list("0/wa/new","10/wa/new","0/tg/new")),"a recent app's shortcut first at a score");
        check(pick("navigate",all).equals(list("0/maps/home")),"the long label matches");
        check(pick("budi",all).equals(list("0/wa/budi"))&&pick("Budi ",all).equals(list("0/wa/budi")),"a contact shortcut");
        check(pick("whatsapp",all).isEmpty()&&pick("telegram",all).isEmpty(),"no match through the package or app");
        check(pick("kamra",all).isEmpty()&&pick("kamera",all).equals(list("0/wa/cam")),"no typos, the exact label");
        check(pick("lama",all).isEmpty(),"a shortcut of no app in the catalog never shows");
        check(pick("",all).isEmpty()&&pick("   ",all).isEmpty(),"an empty query has none");
        check(SearchResults.shortcuts(new SearchIndex.Query("chat"),new ArrayList<SearchResults.Shortcut>(),NONE,NO_RECENT,wa,0).isEmpty(),"no shortcuts loaded: none");
        // A short query starts the label or a word; inside a word it waits for INSIDE_FROM characters.
        check(pick("ch",all).equals(list("10/wa/new","0/wa/new","0/tg/new")),"ch starts Chat and chat in New chat: "+pick("ch",all));
        check(pick("at",all).isEmpty()&&pick("hat",all).equals(list("0/tg/new","10/wa/new","0/wa/new")),"at is inside chat; hat is long enough, all inside, by rank: "+pick("hat",all));
        check(pick("sa",all).equals(list("0/tg/saved"))&&pick("me",all).equals(list("0/tg/saved")),"me starts messages; inside Kamera and home it does not count");
        check(pick("ho",all).equals(list("0/maps/home")),"the better of the two labels: Home starts with ho");
        check(pick("kerja",all).isEmpty(),"unrelated");
        // Order at one score: recent apps first (newest first), then rank, then the order read.
        List<SearchResults.Shortcut> sends=Arrays.asList(shortcut("a1","A","Kirim pesan",null,2,0),shortcut("b1","B","Kirim uang",null,0,1),shortcut("a2","A","Kirim foto",null,1,2),shortcut("c1","C","Kirim",null,5,3));
        check(pick("kirim",sends).equals(list("c1","b1","a2","a1")),"exact first, then by rank: "+pick("kirim",sends));
        check(pick("kirim",sends,NONE,list("A"),null,-1).equals(list("c1","a2","a1","b1")),"a recent app first after the better score");
        check(pick("kirim",sends,NONE,list("B","A"),null,-1).equals(list("c1","b1","a2","a1")),"recent order, newest first");
        check(pick("kir",Arrays.asList(shortcut("x2","X","Kirim",null,0,5),shortcut("x1","X","Kirim",null,0,4))).equals(list("x1","x2")),"the order read breaks the last tie");

        // The top app's shortcuts: with a strong match its first TOP_APP by rank come first, before label matches.
        for(int strong:new int[]{0,1,5,10,11})check(SearchResults.strong(strong),"strong score "+strong);
        for(int weak:new int[]{-1,12,15,20,21,25,30,40,50,60,61})check(!SearchResults.strong(weak),"not strong: "+weak);
        check(SearchResults.STRONG==11&&SearchResults.TOP_APP==2,"exact or prefix; two shortcuts");
        check(pick("wa",all,NONE,NO_RECENT,wa,5).equals(list("0/wa/cam","0/wa/new")),"wa (a nickname) adds WhatsApp's first two by rank");
        check(pick("whatsapp",all,NONE,NO_RECENT,wa,0).equals(list("0/wa/cam","0/wa/new")),"the exact name");
        check(pick("whats",all,NONE,NO_RECENT,wa,10).equals(list("0/wa/cam","0/wa/new")),"a prefix");
        for(int weak:new int[]{15,20,30,60,-1})check(pick("whatsap",all,NONE,NO_RECENT,wa,weak).isEmpty(),"a weak top app adds nothing: "+weak);
        check(pick("chat",all,NONE,NO_RECENT,wa,10).equals(list("0/wa/cam","0/wa/new","10/wa/new","0/tg/new")),"top app first, then the label matches, none twice: "+pick("chat",all,NONE,NO_RECENT,wa,10));
        check(pick("new",all,NONE,NO_RECENT,tg,10).equals(list("0/tg/new","0/tg/saved")),"a top-app shortcut that also matches shows once");
        check(pick("work",all,NONE,NO_RECENT,work,10).equals(list("10/wa/new","0/maps/work")),"a second profile's app has its own shortcuts");
        check(pick("solo",Arrays.asList(shortcut("s1","S","Satu",null,0,0)),NONE,NO_RECENT,"S",0).equals(list("s1")),"an app with one shortcut");
        // Hidden apps: none of their shortcuts, neither as label matches nor as the top app's.
        Set<String> hidden=new HashSet<>(list(wa));
        check(pick("chat",all,hidden,NO_RECENT,null,-1).equals(list("10/wa/new","0/tg/new")),"a hidden app's shortcuts go; its other profile is another app");
        check(pick("wa",all,hidden,NO_RECENT,wa,5).isEmpty(),"a hidden top app adds nothing");

        // Row caps: four rows in all while the app results fit in one grid row, else two; shortcuts first, settings at most two.
        check(SearchResults.rowCap(0,4)==4&&SearchResults.rowCap(4,4)==4&&SearchResults.rowCap(5,4)==2&&SearchResults.rowCap(5,5)==4&&SearchResults.rowCap(6,5)==2&&SearchResults.rowCap(40,4)==2,"rows by app row count");
        check(Arrays.equals(rows(6,3,1,4),new int[]{4,0}),"one app row: four shortcuts");
        check(Arrays.equals(rows(1,3,1,4),new int[]{1,2})&&Arrays.equals(rows(3,2,4,4),new int[]{3,1})&&Arrays.equals(rows(2,2,4,4),new int[]{2,2}),"settings fill the rest, two at most");
        check(Arrays.equals(rows(3,3,9,4),new int[]{2,0})&&Arrays.equals(rows(1,3,9,4),new int[]{1,1})&&Arrays.equals(rows(0,3,9,4),new int[]{0,2}),"more app rows: two rows in all");
        check(Arrays.equals(rows(0,0,0,4),new int[]{0,0})&&Arrays.equals(rows(0,1,0,4),new int[]{0,1})&&Arrays.equals(rows(-1,-1,0,4),new int[]{0,0}),"nothing to show");
        check(Arrays.equals(rows(9,9,5,5),new int[]{4,0})&&Arrays.equals(rows(9,9,6,5),new int[]{2,0}),"five columns");

        // Settings: from three characters, title or keyword matches of rows shown now, never a spread match, two at most.
        check(!SearchResults.settingsQuery("ge")&&SearchResults.settingsQuery("get")&&!SearchResults.settingsQuery(" g e ")&&SearchResults.settingsQuery("a b c")&&!SearchResults.settingsQuery(null),"three characters, spaces aside");
        SettingsIndex.Entry getar=entry(3,"Getaran sentuh"),glass=entry(1,"Efek kaca Dock"),grid=entry(1,"Ukuran grid");
        check(SettingsIndex.quick("getar",2,SettingsIndex.ALL).equals(list(getar))&&SettingsIndex.quick("vibrasi",2,SettingsIndex.ALL).equals(list(getar)),"a title and a keyword match");
        check(SettingsIndex.search("getaran haptic",5).contains(getar)&&SettingsIndex.quick("getaran haptic",5,SettingsIndex.ALL).isEmpty(),"title and keyword words spread together: Settings finds it, the Drawer does not");
        check(SettingsIndex.search("dock blur",5).contains(glass)&&SettingsIndex.quick("dock blur",5,SettingsIndex.ALL).isEmpty(),"another spread match");
        check(SettingsIndex.quick("ukuran grid",2,SettingsIndex.ON_KLASIK).isEmpty()&&SettingsIndex.quick("ukuran grid",2,SettingsIndex.ON_GRID).equals(list(grid))&&SettingsIndex.search("ukuran grid",2,SettingsIndex.ON_KLASIK).contains(grid),"a row its page does not show now is left out");
        check(SettingsIndex.quick("matikan getaran",2,SettingsIndex.ALL).equals(list(getar)),"Indonesian fillers drop as in Settings");
        check(SettingsIndex.quick("dock",SearchResults.SETTINGS,SettingsIndex.ALL).size()==2&&SettingsIndex.quick("dock",2,SettingsIndex.ALL).get(0)==entry(1,"DOCK"),"best first, the limit holds");
        check(SettingsIndex.quick("",2,SettingsIndex.ALL).isEmpty()&&SettingsIndex.quick("getar",0,SettingsIndex.ALL).isEmpty()&&SettingsIndex.quick("bluetooth",2,SettingsIndex.ALL).isEmpty(),"nothing");
        for(String q:new String[]{"wallpaper","riwayat","hapus","tema","ikon","jam","foto","search","dock","kolom","grid","refresh","drawer","nama","ganti tema"}){
            int on=SettingsIndex.ON_KLASIK|SettingsIndex.ON_MONO;
            List<SettingsIndex.Entry> quick=SettingsIndex.quick(q,40,on),wide=SettingsIndex.search(q,40,on);
            check(!quick.isEmpty()&&wide.containsAll(quick),q+": the Drawer's results are among Settings' own: "+labels(quick));
            for(SettingsIndex.Entry e:quick)check(e.available(on),q+": only rows shown now: "+e.label);
        }
        check(labels(SettingsIndex.quick("wallpaper",2,SettingsIndex.ON_KLASIK)).equals(list("Latar","Parallax latar")),"wallpaper on Klasik without a photo: "+labels(SettingsIndex.quick("wallpaper",2,SettingsIndex.ON_KLASIK)));
        // The new switch is found the way the chips name it, in Settings and in the Drawer.
        SettingsIndex.Entry searches=entry(4,"Simpan riwayat pencarian");
        check(searches.kind==SettingsIndex.SWITCH&&searches.path().equals("Aplikasi & data › Data lokal")&&searches.note==null,"Simpan riwayat pencarian: a DATA LOKAL switch on every look");
        for(String q:new String[]{"riwayat pencarian","pencarian terakhir","simpan riwayat","search history"}){
            check(SettingsIndex.search(q,1).get(0)==searches,q+" finds the switch first in Settings: "+labels(SettingsIndex.search(q,3)));
            check(SettingsIndex.quick(q,SearchResults.SETTINGS,SettingsIndex.ON_KLASIK).get(0)==searches,q+" finds it first in the Drawer");
        }

        // The panel's order: shortcuts, then settings, then the chips; the search key follows it and never searches the web.
        check(SearchResults.enter("",3,1,1)==SearchResults.ENTER_HIDE&&SearchResults.enter("   ",3,1,1)==SearchResults.ENTER_HIDE&&SearchResults.enter(null,3,1,1)==SearchResults.ENTER_HIDE,"no query: the keyboard goes");
        check(SearchResults.enter("wa",3,2,1)==SearchResults.ENTER_APP,"the first app first");
        check(SearchResults.enter("chat baru",0,2,1)==SearchResults.ENTER_SHORTCUT,"no app: the first shortcut");
        check(SearchResults.enter("getar",0,0,1)==SearchResults.ENTER_SETTING,"no app or shortcut: the first setting");
        check(SearchResults.enter("berita hari ini",0,0,0)==SearchResults.ENTER_HIDE,"nothing: the keyboard goes, no web search");
        check(new HashSet<>(Arrays.asList(SearchResults.ENTER_HIDE,SearchResults.ENTER_APP,SearchResults.ENTER_SHORTCUT,SearchResults.ENTER_SETTING)).size()==4,"four choices");

        // The web and Play Store queries: trimmed, spaces collapsed; the Play Store's percent-encoded.
        check(SearchResults.searchText("  kamera   depan ").equals("kamera depan")&&SearchResults.searchText(null).isEmpty(),"the text the chips send");
        check(SearchResults.playUri("kamera depan").equals("market://search?q=kamera%20depan&c=apps"),"a space is %20: "+SearchResults.playUri("kamera depan"));
        check(SearchResults.playUri("  wa  ").equals("market://search?q=wa&c=apps"),"trimmed");
        check(SearchResults.encode("c++ & c#").equals("c%2B%2B%20%26%20c%23"),"plus, ampersand and hash: "+SearchResults.encode("c++ & c#"));
        check(SearchResults.encode("100% a/b?c=d").equals("100%25%20a%2Fb%3Fc%3Dd"),"percent, slash, question mark, equals");
        check(SearchResults.encode("'\"<>@:,;!*()").equals("%27%22%3C%3E%40%3A%2C%3B%21%2A%28%29"),"other symbols");
        check(SearchResults.encode("café").equals("caf%C3%A9")&&SearchResults.encode("カ").equals("%E3%82%AB")&&SearchResults.encode("📷").equals("%F0%9F%93%B7"),"UTF-8 bytes");
        check(SearchResults.encode("AZaz09-._~").equals("AZaz09-._~")&&SearchResults.encode("").isEmpty()&&SearchResults.encode(null).isEmpty(),"unreserved characters stay");
        for(String s:new String[]{"kamera depan","c++ & c#","100% a/b?c=d","café ☕","a+b","x=1&y=2#z"})
            check(java.net.URLDecoder.decode(SearchResults.encode(s),"UTF-8").equals(s),"decodes back: "+s);
        check(SearchResults.PLAY.equals("com.android.vending"),"the Play Store's package");

        // TalkBack and the settings row's second line.
        check(SearchResults.shortcutDescription("Chat baru","WhatsApp").equals("Shortcut Chat baru, WhatsApp")&&SearchResults.shortcutDescription("Chat baru","").equals("Shortcut Chat baru"),"shortcut rows");
        check(SearchResults.settingsDescription(getar).equals("Pengaturan Getaran sentuh, Tampilan"),"settings rows: "+SearchResults.settingsDescription(getar));
        check(SearchResults.settingsPath(getar).equals("Pengaturan"+SettingsIndex.SEPARATOR+"Tampilan")&&SearchResults.settingsPath(getar).equals("Pengaturan › Tampilan"),"Pengaturan › Halaman");
        check(SearchResults.settingsPath(entry(3,"LATAR")).equals("Pengaturan › Tampilan")&&SearchResults.settingsDescription(entry(3,"LATAR")).equals("Pengaturan Latar, Tampilan"),"a card shows its name in sentence case");
        check(SearchResults.settingsPath(entry(3,"Tampilan")).equals("Pengaturan")&&SearchResults.settingsDescription(entry(3,"Tampilan")).equals("Pengaturan Tampilan"),"a page");
        check(SearchResults.webDescription(" kamera ").equals("Cari di web untuk kamera")&&SearchResults.playDescription("kamera").equals("Cari di Play Store untuk kamera"),"the chips");
        check(SearchResults.historyDescription("kamera").equals("Pencarian terakhir kamera, tahan untuk menghapus"),"a history chip");
        // TalkBack's summary once the results stop changing.
        check(SearchResults.announcement(null,3,2,0).equals("3 aplikasi, 2 shortcut")&&SearchResults.announcement(null,3,2,1).equals("3 aplikasi, 2 shortcut, 1 pengaturan"),"apps, shortcuts, settings");
        check(SearchResults.announcement(null,5,0,0).equals("5 aplikasi")&&SearchResults.announcement(null,0,2,0).equals("0 aplikasi, 2 shortcut")&&SearchResults.announcement(null,0,0,1).equals("0 aplikasi, 1 pengaturan"),"the app count always leads");
        check(SearchResults.announcement(null,0,0,0).equals("Tidak ada hasil")&&SearchResults.announcement("",0,0,0).equals("Tidak ada hasil"),"nothing");
        check(SearchResults.announcement("12",0,0,0).equals("Hasil 12")&&SearchResults.announcement("12",1,0,0).equals("Hasil 12, 1 aplikasi"),"a calculation first");

        // The panel's heights (dp on the F7, 873 dp window, 36 dp status bar, 3-button bar). The Drawer above the panel:
        // header 48, gap 14, tabs 48 + 8, gap 4; below it the 8 dp gap and the 52 dp bar. One tile row 84 + 13 of padding.
        int header=48,bar=52,base=48+14+48+8+4+8+52,tile=84+13,chips=48+8;
        // Keyboard up (about 340 dp with the bar it covers): the panel is offered about 461 dp.
        int[] up=SearchResults.panel(461,header,bar,base,tile,chips);
        check(up[0]==126&&up[1]==182&&461-base-up[1]==tile,"keyboard up: 126 dp of rows, the chips under them, the grid keeps one row: "+Arrays.toString(up));
        check(up[0]+chips<=up[1],"the chips always fit under the rows");
        check(Arrays.equals(SearchResults.panel(461,header,bar,base,tile,0),new int[]{144,182}),"Pencarian terakhir, no chips: the cap of 40%");
        check(Arrays.equals(SearchResults.panel(763,header,bar,base,tile,chips),new int[]{265,484}),"keyboard down: four rows (200 dp) fit under the cap");
        check(Arrays.equals(SearchResults.panel(461,header,bar,base+48,tile,chips),new int[]{78,134}),"Kategori's picker too: fewer rows, the grid still one row");
        check(Arrays.equals(SearchResults.panel(461,header,bar,base+48+54,tile,chips),new int[]{24,80}),"and the calculator row: the chips still fit");
        check(Arrays.equals(SearchResults.panel(150,header,bar,base,tile,chips),new int[]{0,0}),"no room for the grid's row: the panel takes nothing");
        check(Arrays.equals(SearchResults.panel(0,header,bar,base,tile,chips),new int[]{0,0})&&Arrays.equals(SearchResults.panel(100,200,bar,0,0,0),new int[]{0,100}),"never negative");
        for(int size=0;size<=900;size+=7)for(int others=0;others<=320;others+=23)for(int row=60;row<=130;row+=35)for(int c:new int[]{0,48,56,72}){
            int[] h=SearchResults.panel(size,header,bar,others,row,c);
            check(h[0]>=0&&h[1]>=0&&h[1]<=Math.max(0,size),"in bounds: "+size+" "+others);
            check(h[0]<=Math.max(0,Math.round((size-header-bar)*SearchResults.CAP)),"the rows keep the cap: "+size+" "+others);
            if(size-others>=row)check(size-others-h[1]>=row,"the grid keeps one row: "+size+" "+others+" "+row);
            if(h[1]>=c)check(h[0]+c<=h[1],"rows and chips fit the panel: "+size+" "+others+" "+c);
        }
        // Labels: the long label only when it differs.
        check(new SearchResults.Shortcut("k","Chat","Chat",0,0).longLabel==null&&new SearchResults.Shortcut("k","Chat","",0,0).longLabel==null&&"Chat lama".equals(new SearchResults.Shortcut("k","Chat","Chat lama",0,0).longLabel),"long labels");
        check(new SearchResults.Shortcut("k",null,null,0,0).label.isEmpty()&&new SearchResults.Shortcut("k",null,null,0,0).score(new SearchIndex.Query("a"))<0,"a shortcut without a label matches nothing");
        System.out.println("SearchResults: "+n+" checks passed");
    }
}
