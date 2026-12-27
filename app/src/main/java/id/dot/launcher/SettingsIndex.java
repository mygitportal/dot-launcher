package id.dot.launcher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Search inside Settings, without Android types. One entry for every row, switch, segmented control, slider and card of
 * the six pages, and one for each page, with the exact text the page shows, where it is and extra words in Indonesian
 * and English. search() ranks with SearchIndex: the title first, then a keyword, then the words of both together.
 * SettingsScreen opens the entry's page and looks there for a TextView the entry shows(). tests/SettingsIndexTest ties
 * the titles to the Settings sources both ways.
 */
final class SettingsIndex {
    private SettingsIndex(){}

    /**
     * What an entry is. SettingsScreen outlines a CARD as the card under its title and anything else as the row it is
     * in; a CHOICE or SLIDER title is a text over its control, which the outline includes. A PAGE only opens.
     */
    static final int PAGE=0,CARD=1,ROW=2,SWITCH=3,CHOICE=4,SLIDER=5;
    /** SettingsScreen.PAGE_TITLES: the hub, then pages 1 to 6. */
    static final String[] PAGES={"Pengaturan","Home & Dock","App Drawer","Tampilan","Aplikasi & data","Sistem & performa","Jam"};
    /** Between the page and the card in a result, as in Tampilan › Latar. */
    static final String SEPARATOR=" › ";
    /** How far a keyword match, and a match spread over the title and keywords, rank behind the same match on the title. */
    static final int KEYWORD=12,SPREAD=15;

    /** Notes for rows that only some modes show; SettingsScreen toasts them when the row is not on its page. */
    static final String KLASIK="Hanya ada di tata letak Klasik",GRID="Hanya ada di tata letak Grid bebas",
        PHOTO="Hanya ada saat Latar memakai Foto saya",MONO="Hanya ada dengan warna Dot Mono",UNDO="Muncul setelah paket tema dipakai";

    static final class Entry {
        final int kind,page;
        /** The exact text on the page: a row's title, a Switch's text, a card's title as shown (LATAR), a slider's label before its value. */
        final String title;
        /** What a result shows: the title, or for a card its name in sentence case (Latar). */
        final String label;
        /** The card's name as label writes it; null for a card or a page. */
        final String card;
        /** Why the entry may be missing from its page in the current mode; null when its page always shows it. */
        final String note;
        /** The titles of the same row in another state: Pilih gambar for Ganti gambar. */
        final String[] also;
        final String[] keywords;
        private final SearchIndex[] titles,words;
        private final SearchIndex spread;

        Entry(int kind,int page,String title,String label,String card,String note,String keywords,String... also){
            this.kind=kind;this.page=page;this.title=title;this.label=label;this.card=card;this.note=note;this.also=also;
            ArrayList<String> list=new ArrayList<>();
            for(String k:keywords.split(","))if(!k.trim().isEmpty())list.add(k.trim());
            this.keywords=list.toArray(new String[0]);
            titles=new SearchIndex[1+also.length];titles[0]=new SearchIndex(label,"");
            for(int i=0;i<also.length;i++)titles[i+1]=new SearchIndex(also[i],"");
            words=new SearchIndex[this.keywords.length];StringBuilder all=new StringBuilder(label);
            for(int i=0;i<words.length;i++){words[i]=new SearchIndex(this.keywords[i],"");all.append(' ').append(this.keywords[i]);}
            spread=new SearchIndex(all.toString(),"");
        }
        /** Where the entry is: page, SEPARATOR and card for a row (Tampilan › Latar), the page for a card, nothing for a page. */
        String path(){return kind==PAGE?"":card==null?PAGES[page]:PAGES[page]+SEPARATOR+card;}
        /** Whether a TextView with this text is this entry: its title, another of its titles, or a slider's label with the value after it. */
        boolean shows(String text){
            if(text==null)return false;
            if(text.equals(title))return true;
            for(String other:also)if(text.equals(other))return true;
            return kind==SLIDER&&text.startsWith(title+" ");
        }
        /** Lower ranks first, -1 when the query misses: SearchIndex on the title, on a keyword plus KEYWORD, or on both together plus SPREAD. */
        int score(SearchIndex.Query query){int r=rank(query);return r<0?-1:r/2;}
        /** score() doubled, plus one unless a title gives that score: at an equal score the title match ranks first. */
        private int rank(SearchIndex.Query query){
            int best=-1;
            for(SearchIndex t:titles)best=better(best,t.score(query),0,0);
            for(SearchIndex k:words)best=better(best,k.score(query),KEYWORD,1);
            return better(best,spread.score(query),SPREAD,1);
        }
        private static int better(int best,int score,int penalty,int tie){
            if(score<0)return best;
            int r=2*(score+penalty)+tie;
            return best<0?r:Math.min(best,r);
        }
    }

    /** Every entry: the pages in the hub's order (1, 2, 3, 6, 4, 5), each page from top to bottom. */
    static List<Entry> entries(){return Holder.ENTRIES;}

    /** Up to limit entries that match, best first; equal ones keep the order of entries(). Nothing for an empty query. */
    static List<Entry> search(String text,int limit){
        SearchIndex.Query query=new SearchIndex.Query(text);
        if(query.empty()||limit<=0)return Collections.emptyList();
        List<Entry> all=Holder.ENTRIES;
        long[] keys=new long[all.size()];int n=0;
        for(int i=0;i<all.size();i++){int r=all.get(i).rank(query);if(r>=0)keys[n++]=((long)r<<16)|i;}
        Arrays.sort(keys,0,n);
        List<Entry> found=new ArrayList<>(Math.min(n,limit));
        for(int i=0;i<n&&i<limit;i++)found.add(all.get((int)(keys[i]&0xFFFF)));
        return found;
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

    /** Built on the first search, not when the launcher starts: each entry prepares a few SearchIndex objects. */
    private static final class Holder {
        static final List<Entry> ENTRIES=Collections.unmodifiableList(build());
    }

    /**
     * The pages as SettingsScreen, ThemePackSettings and HomeGridScreen.settingsRows build them. Keywords carry other
     * words for the same thing, not words the title already has: a keyword that repeats a title word outranks every
     * other title that only contains it. A control without a title of its own (the Latar, Hiasan and Tata letak Home
     * segments, the Buka Drawer choices, the palettes and clock models) is found through its card, whose keywords name
     * the options.
     */
    private static List<Entry> build(){
        Table t=new Table();
        t.page(1,"beranda, layar utama, home screen");
        t.card("TATA LETAK HOME","Tata letak Home","grid bebas, klasik, layout, susunan, mode home");
        t.add(ROW,"Ukuran grid","kolom, baris, columns, rows, grid size",GRID);
        t.add(SWITCH,"Tampilkan blok Terakhir dibuka","riwayat, recent, recents",GRID);
        t.add(ROW,"Edit Home","atur home, susun ikon, pindahkan ikon, tambah halaman, mode edit",GRID);
        t.card("AREA HOME","Area Home","bagian home, isi home, home sections");
        t.add(SWITCH,"Tampilkan Pintasan","shortcut, shortcuts",KLASIK);
        t.add(SWITCH,"Tampilkan Terakhir Dibuka","riwayat, recent, recents",KLASIK);
        t.add(SWITCH,"Search bar Home","pencarian, kolom cari, cari");
        t.add(SWITCH,"Nama ikon Home","label, label ikon, teks ikon, icon labels, nama aplikasi");
        t.card("DOCK","Dock","dok, taskbar, bilah bawah");
        t.add(ROW,"Jumlah slot","dok, slot dock, banyak ikon dock, dock size");
        t.add(SLIDER,"Transparansi Dock","dok, transparan, tembus pandang, opasitas, opacity, transparency");
        t.add(SWITCH,"Efek kaca Dock","dok, blur, glass, buram");
        t.add(SWITCH,"Label ikon Dock","dok, nama ikon, teks ikon, icon labels");
        t.add(SWITCH,"Dock landscape di kiri","dok, lanskap, horizontal, left, posisi dock",KLASIK);
        t.add(SWITCH,"Aksi kedua swipe up ikon","dok, gestur, gesture, usap ke atas, aksi ikon");
        t.add(ROW,"Kelola aplikasi Dock","dok, tambah, ganti, hapus, manage dock");
        t.add(ROW,"Edit Dock di Home","dok, slot kosong, atur dock");
        t.card("BUKA DRAWER","Buka Drawer","buka laci, app drawer, swipe up, usap ke atas, tombol drawer, gestur, gesture");
        t.add(ROW,"Buka laci sekarang","open drawer, daftar aplikasi");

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
        t.card("PAKET TEMA","Paket tema","tema, theme, themes, preset, pack, look, kosmos, nebula, mars, midnight, forest, dot mono, amoled");
        t.add(ROW,"Kembalikan tampilan sebelumnya","undo, batalkan, urungkan, tampilan lama, tema sebelumnya",UNDO);
        t.card("WARNA","Warna","palet, palette, color, colour, tema warna, aksen, accent, midnight, forest, dot mono, amoled, kosmos, nebula, mars, dari foto, warna dari foto, warna otomatis, warna wallpaper");
        t.add(SWITCH,"Ikon monokrom","monochrome, hitam putih, abu-abu, grayscale, ikon mono",MONO);
        t.card("LATAR","Latar","wallpaper, foto, gambar, latar belakang, background, backdrop, langit, sky, foto saya, warna tema");
        t.add(SLIDER,"Kegelapan","gelap, redup, dim, gelapkan wallpaper, kecerahan, brightness",PHOTO);
        t.add(SWITCH,"Tampilkan di Drawer","wallpaper di drawer, latar drawer, foto di laci",PHOTO);
        t.add(ROW,"Ganti gambar","ganti wallpaper, pilih foto, galeri, gallery, foto",PHOTO,"Pilih gambar");
        t.add(ROW,"Hapus wallpaper","hapus foto, buang gambar, remove wallpaper",PHOTO);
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
        t.card("MODEL JAM","Model jam","gaya jam, clock style, jenis jam, digital, klasik, tebal, bertumpuk, tengah tipis, dot matrix, analog, ringkas, orbit, fase bulan");

        t.page(4,"apps, data, widget");
        t.card("APLIKASI & WIDGET","Aplikasi & widget","apps, widgets");
        t.add(ROW,"Widget Home","tambah widget, add widget, ukuran widget");
        t.add(ROW,"Aplikasi tersembunyi","sembunyikan, hidden apps, hide, tampilkan kembali");
        t.add(ROW,"Refresh aplikasi","pindai ulang, scan, muat ulang, reload, perbarui daftar");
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
        void page(int page,String keywords){this.page=page;card=null;list.add(new Entry(PAGE,page,PAGES[page],PAGES[page],null,null,keywords));}
        void card(String title,String name,String keywords){card=name;list.add(new Entry(CARD,page,title,name,null,null,keywords));}
        void add(int kind,String title,String keywords){add(kind,title,keywords,null);}
        void add(int kind,String title,String keywords,String note,String... also){list.add(new Entry(kind,page,title,title,card,note,keywords,also));}
    }
}
