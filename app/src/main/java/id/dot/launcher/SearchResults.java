package id.dot.launcher;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the Drawer's results panel shows for a query, without Android types: app shortcuts, Dot settings and the web and
 * Play Store chips, how many rows fit, how tall the panel may be, what the keyboard's search key does and the texts
 * TalkBack reads. DrawerSearch shows them, ShortcutCache supplies the shortcuts, SettingsIndex.quick the settings;
 * tests/SearchResultsTest checks them.
 */
final class SearchResults {
    private SearchResults(){}

    /** SearchIndex scores of a strong app match: the exact name (0, 1), a nickname (5, wa for WhatsApp) and a prefix (10, 11). */
    static final int STRONG=11;
    /** How many shortcuts a strong top app result adds: its first, by rank. */
    static final int TOP_APP=2;
    /** Shortcut and settings rows in all: ONE_ROW while the app results fit in one grid row, else MORE_ROWS. */
    static final int ONE_ROW=4,MORE_ROWS=2;
    /** Settings rows at most, and the characters (spaces aside) a query needs before settings show. */
    static final int SETTINGS=2,SETTINGS_FROM=3;
    /** A query shorter than this matches a shortcut label at the start of the label or of a word only, never inside a word. */
    static final int INSIDE_FROM=3;
    /** What the search key does: put the keyboard away, or open the first app, shortcut or setting. Never a web search. */
    static final int ENTER_HIDE=0,ENTER_APP=1,ENTER_SHORTCUT=2,ENTER_SETTING=3;
    /** The Play Store's package: the chip says Play Store, so another store that handles market: links does not take it. */
    static final String PLAY="com.android.vending";
    /** The most the panel's scrolling rows take of the space between the Drawer's header and its search bar. */
    static final float CAP=.4f;

    /** One app shortcut as the panel matches it; ShortcutCache.Entry adds what launching it and its icon need. */
    static class Shortcut {
        /** Unique across profiles: user serial, package and shortcut id. */
        final String key;
        /** What the row shows (the short label, else the long one, else the id), and the long label when it differs. */
        final String label,longLabel;
        /** The app's own order (ShortcutInfo.getRank), and the order the shortcuts were read in. */
        final int rank,order;
        private final SearchIndex shortIndex,longIndex;
        private final String[] shortWords,longWords;
        /** The key of the App it belongs to, bound to the catalog on the main thread; empty while it has none. */
        String appKey="";
        Shortcut(String key,String label,String longLabel,int rank,int order){
            this.key=key;this.label=label==null?"":label;
            this.longLabel=longLabel==null||longLabel.isEmpty()||longLabel.equals(this.label)?null:longLabel;
            this.rank=rank;this.order=order;
            shortIndex=new SearchIndex(this.label,"");shortWords=words(this.label);
            longIndex=this.longLabel==null?null:new SearchIndex(this.longLabel,"");longWords=this.longLabel==null?null:words(this.longLabel);
        }
        /**
         * The better score of the two labels: SearchIndex without typos and without a package. A query shorter than
         * INSIDE_FROM must start the label or one of its words. -1 when neither label matches.
         */
        int score(SearchIndex.Query query){
            int best=label(shortIndex,shortWords,query);
            if(longIndex!=null){int s=label(longIndex,longWords,query);if(s>=0&&(best<0||s<best))best=s;}
            return best;
        }
        private static int label(SearchIndex index,String[] words,SearchIndex.Query query){
            int s=index.score(query,0);
            // SearchIndex: 20 and 21 find the query inside the label, 40 a word of it inside a word.
            if(query.text.length()>=INSIDE_FROM||s!=20&&s!=21&&s!=40)return s;
            // A short query inside the label counts only where each of its words starts a word ("ch" in New chat),
            // with SearchIndex's word-start score.
            for(String token:query.tokens){
                boolean starts=false;
                for(String word:words)if(word.startsWith(token)){starts=true;break;}
                if(!starts)return -1;
            }
            return 30;
        }
        private static String[] words(String label){return SearchIndex.normalize(label).split("[^\\p{L}\\p{N}]+");}
    }
    private static final Comparator<Shortcut> BY_RANK=(a,b)->a.rank!=b.rank?Integer.compare(a.rank,b.rank):Integer.compare(a.order,b.order);
    private static final class Match<T extends Shortcut> {
        final T item;final int score,used;
        Match(T item,int score,int used){this.item=item;this.score=score;this.used=used;}
    }

    /** Whether an app's SearchIndex score is a strong match: exact, a nickname or a prefix. */
    static boolean strong(int score){return score>=0&&score<=STRONG;}
    /**
     * The shortcuts for a query, in the panel's order, before the row cap. First, when the top app result is a strong
     * match (topScore), its first TOP_APP shortcuts by rank; then every shortcut whose label matches, best score first,
     * shortcuts of recent apps (recent, newest first) first at a score, then by rank and the order read. A shortcut of a
     * hidden app or of no app in the catalog never shows, and none shows twice. Empty for an empty query.
     */
    static <T extends Shortcut> List<T> shortcuts(SearchIndex.Query query,List<T> all,Set<String> hidden,List<String> recent,String topApp,int topScore){
        ArrayList<T> out=new ArrayList<>();
        if(query.empty()||all.isEmpty())return out;
        HashSet<String> taken=new HashSet<>();
        if(topApp!=null&&strong(topScore)&&!hidden.contains(topApp)){
            ArrayList<T> own=new ArrayList<>();
            for(T s:all)if(topApp.equals(s.appKey))own.add(s);
            own.sort(BY_RANK);
            for(T s:own){if(out.size()>=TOP_APP)break;if(taken.add(s.key))out.add(s);}
        }
        ArrayList<Match<T>> found=new ArrayList<>();
        for(T s:all){
            if(s.appKey.isEmpty()||hidden.contains(s.appKey)||taken.contains(s.key))continue;
            int score=s.score(query);if(score<0)continue;
            int used=recent.indexOf(s.appKey);
            found.add(new Match<>(s,score,used<0?Integer.MAX_VALUE:used));
        }
        found.sort((a,b)->a.score!=b.score?Integer.compare(a.score,b.score):a.used!=b.used?Integer.compare(a.used,b.used):BY_RANK.compare(a.item,b.item));
        for(Match<T> m:found)if(taken.add(m.item.key))out.add(m.item);
        return out;
    }
    /**
     * How many shortcut and settings rows show, {shortcuts, settings}: shortcuts first, then settings, rowCap rows in
     * all and at most SETTINGS settings.
     */
    static int[] rows(int shortcuts,int settings,int apps,int columns){
        int cap=rowCap(apps,columns),s=Math.max(0,Math.min(shortcuts,cap));
        return new int[]{s,Math.max(0,Math.min(Math.min(settings,SETTINGS),cap-s))};
    }
    /** ONE_ROW while the app results fit in one grid row (no result included), else MORE_ROWS. */
    static int rowCap(int apps,int columns){return apps<=Math.max(1,columns)?ONE_ROW:MORE_ROWS;}
    /**
     * The panel's heights, {rows, panel}, in any one unit: the most its scrolling part (the rows or Pencarian terakhir)
     * and the whole panel may take. size is the height the Drawer offers the panel; header and bar are its header's and
     * search bar's heights; others is every other part of the Drawer but the grid, margins included; gridRow is one row
     * of tiles with the grid's padding; chips is the chip row with its margin, 0 while it is hidden. The rows keep within
     * CAP of the space between header and bar, the chips stay in view under them, and the grid keeps one row at least.
     */
    static int[] panel(int size,int header,int bar,int others,int gridRow,int chips){
        int limit=Math.max(0,size-others-gridRow);
        int rows=Math.max(0,Math.min(Math.round((size-header-bar)*CAP),limit-chips));
        return new int[]{rows,Math.max(0,Math.min(size,limit))};
    }
    /** Whether settings results show for this query: SETTINGS_FROM characters, spaces not counted. */
    static boolean settingsQuery(String query){
        String text=new SearchIndex.Query(query).text.replace(" ","");
        return text.codePointCount(0,text.length())>=SETTINGS_FROM;
    }
    /** The search key with this query and these rows shown: the first app, else shortcut, else setting; ENTER_HIDE without a query or any. */
    static int enter(String query,int apps,int shortcuts,int settings){
        if(new SearchIndex.Query(query).empty())return ENTER_HIDE;
        return apps>0?ENTER_APP:shortcuts>0?ENTER_SHORTCUT:settings>0?ENTER_SETTING:ENTER_HIDE;
    }

    /** The query as the web search and the Play Store get it: trimmed, each run of spaces one space. */
    static String searchText(String query){return SearchHistory.clean(query);}
    /** The Play Store's search among apps for the query. */
    static String playUri(String query){return "market://search?q="+encode(searchText(query))+"&c=apps";}
    /** text as a URI query value: its UTF-8 bytes, each one but A-Z a-z 0-9 - . _ ~ as %XX, so a space is %20 and + is %2B. */
    static String encode(String text){
        byte[] bytes=(text==null?"":text).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        StringBuilder b=new StringBuilder(bytes.length);
        for(byte x:bytes){
            int c=x&0xFF;
            if(c>='A'&&c<='Z'||c>='a'&&c<='z'||c>='0'&&c<='9'||c=='-'||c=='.'||c=='_'||c=='~')b.append((char)c);
            else b.append('%').append(HEX[c>>4]).append(HEX[c&15]);
        }
        return b.toString();
    }
    private static final char[] HEX="0123456789ABCDEF".toCharArray();

    /** A settings row's second line: Pengaturan › its page, or Pengaturan alone for a page. */
    static String settingsPath(SettingsIndex.Entry e){
        return e.kind==SettingsIndex.PAGE?SettingsIndex.PAGES[0]:SettingsIndex.PAGES[0]+SettingsIndex.SEPARATOR+SettingsIndex.PAGES[e.page];
    }
    /** TalkBack: Pengaturan Getaran sentuh, Tampilan; for a page, Pengaturan Tampilan. */
    static String settingsDescription(SettingsIndex.Entry e){
        return SettingsIndex.PAGES[0]+" "+e.label+(e.kind==SettingsIndex.PAGE?"":", "+SettingsIndex.PAGES[e.page]);
    }
    /** TalkBack: Shortcut Chat baru, WhatsApp. */
    static String shortcutDescription(String label,String app){return "Shortcut "+label+(app==null||app.isEmpty()?"":", "+app);}
    /** TalkBack: Cari di web untuk kamera. */
    static String webDescription(String query){return "Cari di web untuk "+searchText(query);}
    /** TalkBack: Cari di Play Store untuk kamera. */
    static String playDescription(String query){return "Cari di Play Store untuk "+searchText(query);}
    /** TalkBack: Pencarian terakhir kamera, tahan untuk menghapus. */
    static String historyDescription(String entry){return "Pencarian terakhir "+entry+", tahan untuk menghapus";}
    /**
     * What TalkBack hears once the results stop changing: 3 aplikasi, 2 shortcut, 1 pengaturan, the count of apps always
     * when anything shows; Hasil 12 first for a calculation; Tidak ada hasil without any.
     */
    static String announcement(String calculated,int apps,int shortcuts,int settings){
        StringBuilder b=new StringBuilder();
        if(calculated!=null&&!calculated.isEmpty())b.append("Hasil ").append(calculated);
        if(apps>0||shortcuts>0||settings>0){
            if(b.length()>0)b.append(", ");
            b.append(Math.max(0,apps)).append(" aplikasi");
            if(shortcuts>0)b.append(", ").append(shortcuts).append(" shortcut");
            if(settings>0)b.append(", ").append(settings).append(" pengaturan");
        }
        return b.length()>0?b.toString():"Tidak ada hasil";
    }
}
