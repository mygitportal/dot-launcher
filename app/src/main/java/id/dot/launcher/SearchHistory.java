package id.dot.launcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;

/**
 * The Drawer's recent searches, pref search_history: a JSON array of at most MAX queries, newest first, one per
 * SearchIndex.normalize. A query that opened an app or started a shortcut keeps that target, so hiding or uninstalling
 * the app drops it. The JSON is read and written here, without Android types, so tests/SearchHistoryTest runs it.
 * DrawerSearch records a query only once the action it led to succeeded; BackupRules leaves the pref out of every backup.
 */
final class SearchHistory {
    static final String PREF="search_history";
    /** Entries kept, and the chips Pencarian terakhir shows. */
    static final int MAX=8,SHOWN=5;
    /** A longer query (a pasted text) is not recorded. */
    static final int MAX_LENGTH=100;

    /**
     * One recent search: the query as last typed and what it led to. The pref keeps an entry without a target as a plain
     * string, as the first version wrote every entry, and one with a target as {"q":query,"app":key,"shortcut":key}.
     */
    static final class Entry {
        final String query;
        /** The key of the App it opened, or of the app whose shortcut it started (App.key()); null when it led to neither. */
        final String app;
        /** The shortcut it started (ShortcutCache.Entry's key: user serial/package/id); null otherwise. */
        final String shortcut;
        Entry(String query,String app,String shortcut){this.query=query;this.app=target(app);this.shortcut=target(shortcut);}
        private static String target(String key){return key==null||key.isEmpty()?null:key;}
    }

    private final ArrayList<Entry> items=new ArrayList<>();

    /** Every query, newest first. */
    List<String> items(){
        ArrayList<String> out=new ArrayList<>(items.size());
        for(Entry e:items)out.add(e.query);
        return Collections.unmodifiableList(out);
    }
    /** Every entry with its target, newest first. */
    List<Entry> entries(){return Collections.unmodifiableList(new ArrayList<>(items));}
    /** The newest count queries. */
    List<String> recent(int count){
        ArrayList<String> out=new ArrayList<>();
        for(int i=0;i<items.size()&&i<count;i++)out.add(items.get(i).query);
        return Collections.unmodifiableList(out);
    }
    boolean isEmpty(){return items.isEmpty();}

    /** record(query, null, null): a query that led to a settings page or a web or Play Store search. */
    boolean record(String query){return record(query,null,null);}
    /**
     * Records query as the newest entry, trimmed and with its spaces collapsed, with the app it opened or the shortcut it
     * started (null for neither). An entry that normalizes the same goes, so the list holds each search once, as last
     * typed; without a target of its own the new entry keeps the target the old one had, so a query that once opened an
     * app still goes when that app is hidden. A blank or overlong query changes nothing. True when the list changed.
     */
    boolean record(String query,String app,String shortcut){
        String text=clean(query),key=SearchIndex.normalize(text);
        if(key.isEmpty()||text.length()>MAX_LENGTH)return false;
        Entry next=new Entry(text,app,shortcut),old=null;int at=-1;
        for(int i=items.size()-1;i>=0;i--)if(SearchIndex.normalize(items.get(i).query).equals(key)){old=items.get(i);at=i;items.remove(i);}
        if(next.app==null&&next.shortcut==null&&old!=null)next=new Entry(text,old.app,old.shortcut);
        items.add(0,next);
        while(items.size()>MAX)items.remove(items.size()-1);
        // The newest entry again, as it was: nothing changed.
        return at!=0||!same(old,next);
    }
    private static boolean same(Entry a,Entry b){return a.query.equals(b.query)&&equal(a.app,b.app)&&equal(a.shortcut,b.shortcut);}
    private static boolean equal(String a,String b){return a==null?b==null:a.equals(b);}
    /** Removes the entry that normalizes like query; true when there was one. */
    boolean remove(String query){
        String key=SearchIndex.normalize(query);boolean removed=false;
        for(int i=items.size()-1;i>=0;i--)if(SearchIndex.normalize(items.get(i).query).equals(key)){items.remove(i);removed=true;}
        return removed;
    }
    /**
     * Removes the entries whose app gone accepts (the app was hidden or uninstalled); entries without an app stay. True
     * when one went.
     */
    boolean forget(Predicate<String> gone){
        boolean removed=false;
        for(int i=items.size()-1;i>=0;i--){String app=items.get(i).app;if(app!=null&&gone.test(app)){items.remove(i);removed=true;}}
        return removed;
    }
    /** True when there was something to clear. */
    boolean clear(){boolean had=!items.isEmpty();items.clear();return had;}
    /** The same entries in a history of its own (the undo of Hapus). */
    SearchHistory copy(){SearchHistory c=new SearchHistory();c.items.addAll(items);return c;}
    /** Replaces the entries with other's. */
    void set(SearchHistory other){items.clear();items.addAll(other.items);}
    /** Replaces the entries with those in a pref's text, as parse reads it. */
    void load(String json){set(parse(json));}

    /**
     * Whether appKey (App.key()) is an app of package pkg in the profile with this user serial; serial below 0 is the
     * current profile, whose keys carry no serial.
     */
    static boolean inPackage(String appKey,String pkg,long serial){
        if(appKey==null||pkg==null||pkg.isEmpty())return false;
        String component=ProfileKey.component(appKey);int slash=component.indexOf('/');
        if(slash<=0||!component.substring(0,slash).equals(pkg))return false;
        return serial<0?!ProfileKey.additional(appKey):ProfileKey.key(component,false,serial).equals(appKey);
    }

    /** query trimmed, each run of spaces one space; "" for null. */
    static String clean(String query){
        if(query==null)return "";
        StringBuilder b=new StringBuilder(query.length());boolean space=true;
        for(int i=0;i<query.length();){
            int c=query.codePointAt(i);i+=Character.charCount(c);
            if(Character.isWhitespace(c)||Character.isSpaceChar(c)){if(!space)b.append(' ');space=true;}
            else{b.appendCodePoint(c);space=false;}
        }
        if(space&&b.length()>0)b.setLength(b.length()-1);
        return b.toString();
    }

    /** The pref's text: a JSON array of strings and target objects, ASCII only (other characters as \\u escapes). */
    String format(){
        StringBuilder b=new StringBuilder("[");
        for(int i=0;i<items.size();i++){
            if(i>0)b.append(',');
            Entry e=items.get(i);
            if(e.app==null&&e.shortcut==null){quote(b,e.query);continue;}
            b.append("{\"q\":");quote(b,e.query);
            if(e.app!=null){b.append(",\"app\":");quote(b,e.app);}
            if(e.shortcut!=null){b.append(",\"shortcut\":");quote(b,e.shortcut);}
            b.append('}');
        }
        return b.append(']').toString();
    }
    private static void quote(StringBuilder b,String s){
        b.append('"');
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c=='"'||c=='\\')b.append('\\').append(c);
            else if(c>=0x20&&c<0x7F)b.append(c);
            else b.append(String.format(java.util.Locale.ROOT,"\\u%04x",(int)c));
        }
        b.append('"');
    }

    /**
     * The history in a pref's text: a JSON array whose items are strings (a query) or objects of string members (q, the
     * query; app and shortcut, its target; other names are ignored). Anything else (null, broken or other JSON, a member
     * that is not a string, a name twice) gives an empty history. Entries are cleaned; blank, overlong and repeated ones
     * are dropped, the first of a repeat kept, and so is an object without q; MAX at most.
     */
    static SearchHistory parse(String json){
        SearchHistory history=new SearchHistory();
        ArrayList<String[]> values=new ArrayList<>();
        if(json==null||!readArray(json,values))return history;
        for(String[] value:values){
            if(history.items.size()>=MAX)break;
            String text=clean(value[0]),key=SearchIndex.normalize(text);
            if(key.isEmpty()||text.length()>MAX_LENGTH)continue;
            boolean seen=false;for(Entry kept:history.items)if(SearchIndex.normalize(kept.query).equals(key)){seen=true;break;}
            if(!seen)history.items.add(new Entry(text,value[1],value[2]));
        }
        return history;
    }
    /** Reads s as a JSON array of strings and objects into out, each as {query, app, shortcut}; false when it is anything else. */
    private static boolean readArray(String s,List<String[]> out){
        int[] at={skip(s,0)};
        if(at[0]>=s.length()||s.charAt(at[0])!='[')return false;
        at[0]=skip(s,at[0]+1);
        if(at[0]<s.length()&&s.charAt(at[0])==']')return skip(s,at[0]+1)==s.length();
        while(true){
            if(at[0]>=s.length())return false;
            String[] value;
            if(s.charAt(at[0])=='"'){String text=readString(s,at);if(text==null)return false;value=new String[]{text,null,null};}
            else if(s.charAt(at[0])=='{'){value=readObject(s,at);if(value==null)return false;}
            else return false;
            out.add(value);
            at[0]=skip(s,at[0]);
            if(at[0]>=s.length())return false;
            char next=s.charAt(at[0]);
            if(next==','){at[0]=skip(s,at[0]+1);continue;}
            return next==']'&&skip(s,at[0]+1)==s.length();
        }
    }
    /** The object at at[0] as {q, app, shortcut} (null where absent), at[0] then after its }; null when it is not one of string members. */
    private static String[] readObject(String s,int[] at){
        String[] value=new String[3];HashSet<String> names=new HashSet<>();
        at[0]=skip(s,at[0]+1);
        if(at[0]<s.length()&&s.charAt(at[0])=='}'){at[0]++;return value;}
        while(true){
            if(at[0]>=s.length()||s.charAt(at[0])!='"')return null;
            String name=readString(s,at);
            if(name==null||!names.add(name))return null;
            at[0]=skip(s,at[0]);
            if(at[0]>=s.length()||s.charAt(at[0])!=':')return null;
            at[0]=skip(s,at[0]+1);
            if(at[0]>=s.length()||s.charAt(at[0])!='"')return null;
            String text=readString(s,at);
            if(text==null)return null;
            int slot="q".equals(name)?0:"app".equals(name)?1:"shortcut".equals(name)?2:-1;
            if(slot>=0)value[slot]=text;
            at[0]=skip(s,at[0]);
            if(at[0]>=s.length())return null;
            char next=s.charAt(at[0]);
            if(next==','){at[0]=skip(s,at[0]+1);continue;}
            if(next=='}'){at[0]++;return value;}
            return null;
        }
    }
    /** The string whose opening quote is at at[0], at[0] then after its closing quote; null when it is not a JSON string. */
    private static String readString(String s,int[] at){
        int i=at[0]+1;StringBuilder b=new StringBuilder();
        while(true){
            if(i>=s.length())return null;
            char c=s.charAt(i++);
            if(c=='"')break;
            if(c<0x20)return null;
            if(c!='\\'){b.append(c);continue;}
            if(i>=s.length())return null;
            char e=s.charAt(i++);
            switch(e){
                case '"':case '\\':case '/':b.append(e);break;
                case 'b':b.append('\b');break;
                case 'f':b.append('\f');break;
                case 'n':b.append('\n');break;
                case 'r':b.append('\r');break;
                case 't':b.append('\t');break;
                case 'u':{
                    if(i+4>s.length())return null;
                    int v=0;
                    for(int k=0;k<4;k++){int d=Character.digit(s.charAt(i+k),16);if(d<0)return null;v=v*16+d;}
                    b.append((char)v);i+=4;break;
                }
                default:return null;
            }
        }
        at[0]=i;
        return b.toString();
    }
    private static int skip(String s,int i){
        while(i<s.length()){char c=s.charAt(i);if(c!=' '&&c!='\t'&&c!='\n'&&c!='\r')break;i++;}
        return i;
    }
}
