package id.dot.launcher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Search inside Settings, without Android types. One entry for every row, switch, segmented control, slider and card of
 * the six pages, and one for each page, with the exact text the page shows, where it is and extra words in Indonesian
 * and English. search() ranks with SearchIndex: the title first, then a keyword, then the words of both together; rows
 * the current mode does not show come after the rest. SettingsScreen opens the entry's page and looks there for a view
 * the entry shows(). tests/SettingsIndexTest ties the titles to the Settings sources both ways.
 */
final class SettingsIndex {
    private SettingsIndex(){}

    /**
     * What an entry is. SettingsScreen outlines a CARD as the card under its title and anything else as the row it is
     * in; a CHOICE or SLIDER title is a text over its control, which the outline includes. A PAGE only opens. A VIEW has
     * no text of its own and is found by its content description, which starts with the title (the Dock strip).
     */
    static final int PAGE=0,CARD=1,ROW=2,SWITCH=3,CHOICE=4,SLIDER=5,VIEW=6;
    /** SettingsScreen.PAGE_TITLES: the hub, then pages 1 to 6. */
    static final String[] PAGES={"Pengaturan","Home & Dock","App Drawer","Tampilan","Aplikasi & data","Sistem & performa","Jam"};
    /** Between the page and the card in a result, as in Tampilan › Latar. */
    static final String SEPARATOR=" › ";
    /**
     * How far a keyword match, and a match spread over the title and keywords, rank behind the same match on the title;
     * and how far a title that holds the query inside it, not at its start, ranks behind a keyword that starts with it.
     */
    static final int KEYWORD=12,SPREAD=15,INSIDE=3;
    /** Titles forgive a typo from this many letters a word (SearchIndex: 4 for app names); keywords forgive none. */
    static final int TITLE_TYPOS=5;

    /** Notes for rows that only some modes show; SettingsScreen toasts them (reason()) when the row is not on its page. Indonesian, shown through Lang.t. */
    static final String KLASIK=Lang.key("Hanya ada di tata letak Klasik"),GRID=Lang.key("Hanya ada di tata letak Grid bebas"),
        PHOTO=Lang.key("Hanya ada saat Latar memakai Foto saya"),MONO=Lang.key("Hanya ada dengan warna Dot Mono"),UNDO=Lang.key("Muncul setelah paket tema dipakai");
    /** The toasts when Latar is Foto saya and the row still waits for its photo: none is saved, or it could not be read. */
    static final String NO_PHOTO=Lang.key("Pilih foto di Latar dulu"),PHOTO_UNREADABLE=Lang.key("Foto tidak bisa dibaca. Pilih ulang di Latar");
    /**
     * What the app shows now, for search() and available(): the Home layout, Dot Mono, Latar on Foto saya, a photo saved,
     * that photo loaded, and a pack's undo. ALL ranks every entry as available.
     */
    static final int ON_KLASIK=1,ON_GRID=2,ON_MONO=4,ON_FOTO=8,ON_SAVED=16,ON_LOADED=32,ON_UNDO=64,ALL=127;
    /** Words a query may carry around a setting's name: Indonesian and English verbs and fillers. A query of several words that finds nothing is tried again without them. */
    static final Set<String> FILLERS=new HashSet<>(Arrays.asList("ganti","ubah","atur","matikan","nyalakan","hidupkan","aktifkan","nonaktifkan",
        "sembunyikan","tampilkan","buka","pilih","pasang","cara","bagaimana","gimana","untuk","di","ke","yang","dan","mengganti","mengubah","mengatur",
        "mematikan","menyalakan","mengaktifkan","menonaktifkan","menyembunyikan","menampilkan","membuka","memilih","memasang",
        "change","set","turn","on","off","enable","disable","show","hide","open","how","to","the","my"));

    static final class Entry {
        final int kind,page;
        /** The exact text on the page, in Indonesian: a row's title, a Switch's text, a card's title as shown (LATAR), a slider's label before its value. */
        final String title;
        /** What a result shows, in Indonesian: the title, or for a card its name in sentence case (Latar). label() shows it. */
        final String label;
        /** The card's name as label writes it; null for a card or a page. */
        final String card;
        /** Why the entry may be missing from its page in the current mode, in Indonesian; null when its page always shows it. */
        final String note;
        /** The ON_ bits that must all hold for the page to show the entry; 0 when it always does. */
        final int needs;
        /** The titles of the same row in another state: Pilih gambar for Ganti gambar. */
        final String[] also;
        final String[] keywords;
        private final SearchIndex[] titles,words;
        private final SearchIndex spread;

        /** Searches the label and other titles in the UI language now (Lang.t), and the keywords as they are. */
        Entry(int kind,int page,String title,String label,String card,int needs,String keywords,String... also){
            this.kind=kind;this.page=page;this.title=title;this.label=label;this.card=card;this.needs=needs;this.note=note(needs);this.also=also;
            ArrayList<String> list=new ArrayList<>();
            for(String k:keywords.split(","))if(!k.trim().isEmpty())list.add(k.trim());
            this.keywords=list.toArray(new String[0]);
            String shown=Lang.t(label);
            titles=new SearchIndex[1+also.length];titles[0]=new SearchIndex(shown,"");
            for(int i=0;i<also.length;i++)titles[i+1]=new SearchIndex(Lang.t(also[i]),"");
            words=new SearchIndex[this.keywords.length];StringBuilder all=new StringBuilder(shown);
            for(int i=0;i<words.length;i++){words[i]=new SearchIndex(this.keywords[i],"");all.append(' ').append(this.keywords[i]);}
            spread=new SearchIndex(all.toString(),"");
        }
        /** label in the UI language, as a result shows it. */
        String label(){return Lang.t(label);}
        /** Where the entry is, in the UI language: page, SEPARATOR and card for a row (Tampilan › Latar), the page for a card, nothing for a page. */
        String path(){return kind==PAGE?"":card==null?Lang.t(PAGES[page]):Lang.t(PAGES[page])+SEPARATOR+Lang.t(card);}
        /**
         * Whether a view with this text is this entry: its title, another of its titles, a slider's label with the value
         * after it, or for a VIEW the content description that starts with the title. The page shows them in the UI
         * language, so they are compared through Lang.t.
         */
        boolean shows(String text){
            if(text==null)return false;
            String shown=Lang.t(title);
            if(text.equals(shown))return true;
            for(String other:also)if(text.equals(Lang.t(other)))return true;
            return kind==SLIDER&&text.startsWith(shown+" ")||kind==VIEW&&text.startsWith(shown+",");
        }
        /** Whether the entry's page shows it with these ON_ bits. */
        boolean available(int on){return (on&needs)==needs;}
        /**
         * Why the page does not show the entry with these ON_ bits, short for a result's subtitle ("hanya di Klasik"), in
         * the UI language; null when it does.
         */
        String brief(int on){
            int missing=needs&~on;
            if(missing==0)return null;
            if((missing&ON_KLASIK)!=0)return Lang.t("hanya di Klasik");
            if((missing&ON_GRID)!=0)return Lang.t("hanya di Grid bebas");
            if((missing&ON_MONO)!=0)return Lang.t("hanya dengan Dot Mono");
            if((missing&ON_FOTO)!=0)return Lang.t("hanya dengan Foto saya");
            if((missing&ON_SAVED)!=0)return Lang.t("setelah foto dipilih");
            if((missing&ON_LOADED)!=0)return Lang.t("setelah foto dimuat");
            return Lang.t("setelah paket tema dipakai");
        }
        /** The toast when the page does not show the entry with these ON_ bits, in the UI language: the note, or what Foto saya still lacks. */
        String reason(int on){
            int missing=needs&~on;
            if((missing&(ON_KLASIK|ON_GRID|ON_MONO|ON_FOTO|ON_UNDO))!=0||note==null)return Lang.t(note);
            return Lang.t((missing&ON_SAVED)!=0?NO_PHOTO:PHOTO_UNREADABLE);
        }
        /** Lower ranks first, -1 when the query misses: SearchIndex on the title, on a keyword plus KEYWORD, or on both together plus SPREAD. */
        int score(SearchIndex.Query query){int r=rank(query);return r<0?-1:r/2;}
        /**
         * score() doubled, plus one unless a setting's title gives that score: at an equal score the title match ranks first. A title
         * holding the query inside it ranks INSIDE behind; keywords forgive no typo, titles one from TITLE_TYPOS letters.
         */
        private int rank(SearchIndex.Query query){
            int best=-1;
            // A VIEW is a preview, not a setting: at an equal score it comes after the settings.
            for(SearchIndex t:titles){int s=t.score(query,TITLE_TYPOS);best=better(best,s==20||s==21?s+INSIDE:s,0,kind==VIEW?1:0);}
            for(SearchIndex k:words)best=better(best,k.score(query,0),KEYWORD,1);
            return better(best,spread.score(query,0),SPREAD,1);
        }
        private static int better(int best,int score,int penalty,int tie){
            if(score<0)return best;
            int r=2*(score+penalty)+tie;
            return best<0?r:Math.min(best,r);
        }
    }

    /** The entries and the UI language they were built for: an entry searches its title in that language. */
    private static final class Built {
        final boolean english;final List<Entry> entries;
        Built(boolean english,List<Entry> entries){this.english=english;this.entries=entries;}
    }
    /** The last built index, else null. */
    private static volatile Built built;
    /** Whether the index is built for the UI language now. SettingsScreen searches on the main thread only after this; prepare() builds it. */
    static boolean ready(){Built b=built;return b!=null&&b.english==Lang.english();}
    /**
     * Every entry: the pages in the hub's order (1, 2, 3, 6, 4, 5), each page from top to bottom. Built on the calling
     * thread the first time and again when the UI language changed, so the app calls it only through prepare() or after
     * ready().
     */
    static List<Entry> entries(){
        boolean english=Lang.english();Built b=built;
        if(b==null||b.english!=english){b=new Built(english,Collections.unmodifiableList(build()));built=b;}
        return b.entries;
    }
    private static final Object LOCK=new Object();
    private static boolean building;
    private static final ArrayList<Runnable> waiting=new ArrayList<>();
    /**
     * Builds the index once per UI language on a background thread, never on the caller's. whenReady runs on that thread
     * when it is built, or at once on the caller's if it is already; callers post it to their own thread.
     */
    static void prepare(Runnable whenReady){
        synchronized(LOCK){
            if(!ready()){
                waiting.add(whenReady);
                if(building)return;
                building=true;
                Thread worker=new Thread(()->{
                    List<Runnable> run;
                    // Again if the language changed while it was built (a caller of the new language may be waiting).
                    try{while(!ready())entries();}
                    finally{synchronized(LOCK){building=false;run=new ArrayList<>(waiting);waiting.clear();}}
                    for(Runnable r:run)r.run();
                },"dot-settings-index");
                worker.setDaemon(true);worker.setPriority(Thread.NORM_PRIORITY-1);worker.start();
                return;
            }
        }
        whenReady.run();
    }

    /** search(text,limit,ALL): every entry ranked as available. */
    static List<Entry> search(String text,int limit){return search(text,limit,ALL);}
    /**
     * Up to limit entries that match, best first; with the ON_ bits on, entries their page does not show now come after
     * the others. Equal ones keep the order of entries(). A query of several words that finds nothing is tried again
     * without FILLERS ("matikan getaran" finds Getaran sentuh). Nothing for an empty query.
     */
    static List<Entry> search(String text,int limit,int on){
        SearchIndex.Query query=new SearchIndex.Query(text);
        if(query.empty()||limit<=0)return Collections.emptyList();
        List<Entry> found=ranked(query,limit,on);
        if(found.isEmpty()&&query.tokens.length>1){
            String rest=withoutFillers(query);
            if(!rest.isEmpty()&&!rest.equals(query.text))found=ranked(new SearchIndex.Query(rest),limit,on);
        }
        return found;
    }
    private static List<Entry> ranked(SearchIndex.Query query,int limit,int on){
        List<Entry> all=entries();
        long[] keys=new long[all.size()];int n=0;
        for(int i=0;i<all.size();i++){Entry e=all.get(i);int r=e.rank(query);if(r>=0)keys[n++]=(e.available(on)?0L:1L<<40)|((long)r<<16)|i;}
        Arrays.sort(keys,0,n);
        List<Entry> found=new ArrayList<>(Math.min(n,limit));
        for(int i=0;i<n&&i<limit;i++)found.add(all.get((int)(keys[i]&0xFFFF)));
        return found;
    }
    /** The query's words without FILLERS, joined by spaces. */
    static String withoutFillers(SearchIndex.Query query){
        StringBuilder b=new StringBuilder();
        for(String token:query.tokens)if(!FILLERS.contains(token)){if(b.length()>0)b.append(' ');b.append(token);}
        return b.toString();
    }
    /** The note of a row whose page shows it only with needs: the first mode it names. */
    private static String note(int needs){
        if(needs==0)return null;
        if((needs&ON_KLASIK)!=0)return KLASIK;
        if((needs&ON_GRID)!=0)return GRID;
        if((needs&ON_MONO)!=0)return MONO;
        if((needs&ON_FOTO)!=0)return PHOTO;
        return UNDO;
    }

    /**
     * The scroll that shows content from top to bottom in a viewport this high with margin around it: scrollY when it
     * already does, else the smallest change that does, or the content's top when it is taller than that. ScrollView
     * keeps the result within its range.
     */
    static int revealScroll(int top,int bottom,int scrollY,int viewport,int margin){
        if(top-margin>=scrollY&&bottom+margin<=scrollY+viewport)return scrollY;
        if(top-margin<scrollY||bottom-top+2*margin>viewport)return Math.max(0,top-margin);
        return Math.max(0,bottom+margin-viewport);
    }

    /**
     * The pages as SettingsScreen, ThemePackSettings and HomeGridScreen.settingsRows build them. Titles, labels and cards
     * are the Indonesian text, which the pages and results show through Lang.t; keywords mix Indonesian and English and
     * carry other words for the same thing, not words the title already has: a keyword that repeats a title word outranks every
     * other title that only contains it. A control without a title of its own (the Latar, Hiasan and Tata letak Home
     * segments, the Buka Drawer choices, the palettes and clock models) is found through its card, whose keywords name
     * the options.
     */
    private static List<Entry> build(){
        Table t=new Table();
        t.page(1,"beranda, layar utama, home screen");
        t.card("TATA LETAK HOME","Tata letak Home","grid bebas, klasik, layout, susunan, mode home");
        t.add(ROW,"Ukuran grid","kolom, baris, columns, rows, grid size",ON_GRID);
        t.add(SWITCH,"Tampilkan blok Terakhir dibuka","riwayat, recent, recents",ON_GRID);
        t.add(ROW,"Edit Home","atur home, susun ikon, pindahkan ikon, tambah halaman, mode edit",ON_GRID);
        t.card("AREA HOME","Area Home","bagian home, isi home, home sections");
        t.add(SWITCH,"Tampilkan Pintasan","shortcut, shortcuts",ON_KLASIK);
        t.add(SWITCH,"Tampilkan Terakhir Dibuka","riwayat, recent, recents",ON_KLASIK);
        t.add(SWITCH,"Search bar Home","pencarian, kolom cari, cari");
        t.add(SWITCH,"Nama ikon Home","label, label ikon, teks ikon, icon labels, nama aplikasi");
        t.card("DOCK","Dock","dok, taskbar, bilah bawah");
        t.add(VIEW,"Pratinjau Dock","preview dock, pratinjau, preview, contoh dock, tampilan dock");
        t.add(ROW,"Jumlah slot","dok, slot dock, banyak ikon dock, dock size");
        t.add(SLIDER,"Transparansi Dock","dok, transparan, tembus pandang, opasitas, opacity, transparency");
        t.add(SWITCH,"Efek kaca Dock","dok, blur, glass, buram");
        t.add(SWITCH,"Label ikon Dock","dok, nama ikon, teks ikon, icon labels");
        t.add(SWITCH,"Dock landscape di kiri","dok, lanskap, horizontal, left, posisi dock",ON_KLASIK);
        t.add(SWITCH,"Aksi kedua swipe up ikon","dok, gestur, gesture, usap ke atas, aksi ikon");
        t.add(ROW,"Kelola aplikasi Dock","dok, tambah, ganti, hapus, manage dock");
        t.add(ROW,"Edit Dock di Home","dok, slot kosong, atur dock");
        t.card("BUKA DRAWER","Buka Drawer","buka laci, app drawer, swipe up, usap ke atas, tombol drawer, gestur, gesture");
        t.add(ROW,"Buka laci sekarang","open drawer, daftar aplikasi");
        t.card("GESTUR HOME","Gestur Home","gesture, gestur, usap, swipe");
        t.add(SWITCH,"Swipe turun buka notifikasi","notifikasi, notification, panel notifikasi, status bar, tarik turun, usap ke bawah, swipe down, notification shade");

        t.page(2,"drawer, laci, laci aplikasi, daftar aplikasi, app list");
        t.card("TAB DRAWER","Tab Drawer","tab, tabs, semua, tab laci");
        t.add(SWITCH,"Tampilkan Favorit","favorites, tab favorit");
        t.add(SWITCH,"Tampilkan Terakhir","riwayat, recent, recents, tab terakhir");
        t.add(SWITCH,"Tampilkan Kategori","categories, tab kategori");
        t.card("LAYOUT DRAWER","Layout Drawer","tata letak laci, tampilan laci, grid drawer");
        t.add(CHOICE,"Kolom grid","columns, 4 kolom, 5 kolom, lebar grid");
        t.add(ROW,"Ukuran ikon Drawer","icon size, kecil, normal, besar, ikon laci");
        t.add(SWITCH,"Nama ikon Drawer","label, label ikon, teks ikon, icon labels, nama aplikasi");
        t.add(SWITCH,"Search bar Drawer","pencarian, kolom cari, cari aplikasi");
        t.card("KATEGORI APLIKASI","Kategori aplikasi","categories, ubah kategori, grup aplikasi");
        t.add(ROW,"Reset kategori manual","atur ulang kategori, kategori otomatis, reset categories");

        t.page(3,"appearance, look, gaya, personalisasi");
        t.card("TAMPILAN SEKARANG","Tampilan sekarang","pratinjau, preview, ringkasan, tampilan saat ini, look sekarang");
        t.card("PAKET TEMA","Paket tema","tema, theme, themes, preset, pack, look, kosmos, nebula, mars, black hole, lubang hitam, sun, matahari, earth, bumi, midnight, forest, dot mono, amoled");
        t.add(ROW,"Kembalikan tampilan sebelumnya","undo, batalkan, urungkan, tampilan lama, tema sebelumnya",ON_UNDO);
        // Every palette is dark (AMOLED pure black), so dark mode is the palette choice.
        t.card("WARNA","Warna","palet, palette, color, colour, tema warna, aksen, accent, midnight, forest, dot mono, amoled, kosmos, nebula, mars, black hole, lubang hitam, sun, matahari, earth, bumi, dari foto, mode gelap, tema gelap, dark mode, dark theme, hitam pekat, pure black");
        t.add(ROW,LauncherPalette.NAMES[LauncherPalette.PHOTO],"warna foto, warna dari foto, warna otomatis, warna wallpaper, palet foto, photo colors");
        t.add(SWITCH,"Ikon monokrom","monochrome, hitam putih, abu-abu, grayscale, ikon mono",ON_MONO);
        t.card("LATAR","Latar","wallpaper, foto, gambar, latar belakang, background, backdrop, langit, sky, foto saya, warna tema, foto wallpaper");
        t.add(SLIDER,"Kegelapan","gelap, redup, dim, gelapkan wallpaper, kecerahan, brightness",ON_FOTO|ON_SAVED|ON_LOADED);
        t.add(SWITCH,"Tampilkan di Drawer","wallpaper di drawer, latar drawer, foto di laci",ON_FOTO|ON_SAVED|ON_LOADED);
        t.add(ROW,"Ganti gambar","ganti wallpaper, pilih foto, galeri, gallery, foto",ON_FOTO,"Pilih gambar");
        t.add(ROW,"Hapus wallpaper","hapus foto, buang gambar, remove wallpaper",ON_FOTO|ON_SAVED);
        t.card("HIASAN","Hiasan","dekorasi, decoration, ornamen, polos, kosmik, cosmic, planet, bintang, rasi bintang");
        t.card("ICON PACK","Icon pack","ikon, paket ikon, icons, tema ikon");
        t.add(ROW,"Pilih icon pack","paket ikon, icon theme, ganti ikon, nova, adw");
        t.card("GERAKAN","Gerakan","animasi, animation, motion, gerak");
        t.add(CHOICE,"Gaya gerak","lembut, standar, cepat, kecepatan animasi, motion style, pegas, spring");
        t.add(SWITCH,"Gerakan halus (refresh tinggi)","refresh, refresh rate, 120 hz, 90 hz, hz, fps, smooth, mulus");
        t.add(SWITCH,"Parallax latar","paralaks, efek kedalaman, wallpaper bergerak, geser latar");
        t.add(SWITCH,"Kurangi animasi launcher","reduce motion, tanpa animasi, matikan animasi, aksesibilitas, accessibility");
        t.add(SWITCH,"Getaran sentuh","getar, vibrasi, haptic, haptik, vibration");

        t.page(6,"clock, waktu, tanggal");
        t.card("JAM DI HOME","Jam di Home","clock, jam home");
        t.add(SWITCH,"Tampilkan jam dan tanggal","clock, date, waktu, sembunyikan jam");
        t.add(SWITCH,"Efek kaca pada jam","glass, blur, buram, kaca jam");
        t.card("MODEL JAM","Model jam","gaya jam, clock style, jenis jam, digital, klasik, tebal, bertumpuk, tengah tipis, dot matrix, analog, ringkas, orbit, fase bulan, galaksi, galaxy, saturnus, saturn, planet, rasi bintang, konstelasi, constellation, bintang, gerhana, eclipse, korona, angkasa, space");

        t.page(4,"apps, data, widget");
        t.card("APLIKASI & WIDGET","Aplikasi & widget","apps, widgets");
        t.add(ROW,"Widget Home","tambah widget, add widget, ukuran widget");
        t.add(ROW,"Aplikasi tersembunyi","sembunyikan, hidden apps, hide, tampilkan kembali");
        t.add(ROW,"Refresh aplikasi","pindai ulang, scan, muat ulang, reload, perbarui daftar");
        t.card("DUAL APPS","Dual Apps","clone, kloning, aplikasi ganda, dual app, xspace, profil tambahan, second space");
        t.add(SWITCH,"Tampilkan Dual Apps","sembunyikan clone, hide clones, sembunyikan kloning, ikon p, profil tambahan");
        t.add(ROW,"Buka clone tanpa pemilih","dual apps, kloning, aplikasi ganda, xspace, adb, pemilih, chooser, pilih aplikasi, which app, langsung, otomatis");
        t.card("BACKUP","Backup","cadangan, cadangkan, restore, ekspor, impor");
        t.add(ROW,"Simpan backup","cadangkan, ekspor, export, simpan pengaturan, file backup");
        t.add(ROW,"Pulihkan backup","restore, impor, import, kembalikan pengaturan, file backup");
        t.card("DATA LOKAL","Data lokal","privasi, privacy, penyimpanan, offline");
        t.add(SWITCH,"Catat aplikasi yang dibuka","riwayat, history, recent, catat riwayat");
        t.add(ROW,"Bersihkan cache ikon","clear cache, bangun ulang ikon, ikon rusak");
        t.add(ROW,"Reset favorit","favorites, atur ulang favorit, favorit awal");
        t.add(ROW,"Hapus riwayat","history, clear history, recent, bersihkan riwayat");

        t.page(5,"system, sistem, performance, diagnostik, diagnostics");
        t.card("KOMPATIBILITAS","Kompatibilitas","compatibility, android, perangkat");
        t.add(ROW,"Launcher default","home app, launcher bawaan, aplikasi beranda, poco launcher, jadikan default");
        t.add(ROW,"Pengaturan Android","setelan, settings, system settings, pengaturan perangkat");
        t.add(ROW,"Diagnostik Dual Apps / profil","dual apps, work profile, profil kerja, second space, aplikasi ganda, kloning");
        t.card("BATERAI","Baterai","battery, daya, hemat daya");
        t.add(SWITCH,"Hemat ekstra","hemat baterai, battery saver, power saving, hemat daya");
        t.add(ROW,"Uji idle 60 detik","cpu, uji baterai, tes idle, idle test, konsumsi");
        t.add(ROW,"Hasil uji idle","laporan idle, idle report, cpu");
        t.add(ROW,"Diagnostik kerja launcher","scan, decode ikon, aktivitas launcher");
        t.card("PERFORMA","Performa","performance, kinerja, kecepatan");
        t.add(ROW,"Ukur kelancaran 20 detik","fps, frame time, jank, lag, patah-patah, mulus");
        t.add(ROW,"Hasil pengukuran","laporan, report, frame time");
        t.add(ROW,"Diagnostik katalog","katalog aplikasi, scan aplikasi");
        t.add(ROW,"Statistik buka aplikasi","waktu buka, launch time, dispatch, kecepatan buka");
        t.card("TENTANG DOT","Tentang Dot","versi, version, about, info, dot launcher");
        return t.list;
    }

    /** Adds entries in reading order: a page, then each card and the entries in it. */
    private static final class Table {
        final ArrayList<Entry> list=new ArrayList<>();
        private int page;private String card;
        void page(int page,String keywords){this.page=page;card=null;list.add(new Entry(PAGE,page,PAGES[page],PAGES[page],null,0,keywords));}
        void card(String title,String name,String keywords){card=name;list.add(new Entry(CARD,page,title,name,null,0,keywords));}
        void add(int kind,String title,String keywords){add(kind,title,keywords,0);}
        /** needs: the ON_ bits the page needs to show the entry, which also give its note. */
        void add(int kind,String title,String keywords,int needs,String... also){list.add(new Entry(kind,page,title,title,card,needs,keywords,also));}
    }
}
