package id.dot.launcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Drawer's recent searches, pref search_history: a JSON array of at most MAX queries, newest first, one per
 * SearchIndex.normalize. The JSON is read and written here, without Android types, so tests/SearchHistoryTest runs it.
 * DrawerSearch records a query only when it leads to an action; BackupRules leaves the pref out of every backup.
 */
final class SearchHistory {
    static final String PREF="search_history";
    /** Entries kept, and the chips Pencarian terakhir shows. */
    static final int MAX=8,SHOWN=5;
    /** A longer query (a pasted text) is not recorded. */
    static final int MAX_LENGTH=100;

    private final ArrayList<String> items=new ArrayList<>();

    /** Every entry, newest first. */
    List<String> items(){return Collections.unmodifiableList(items);}
    /** The newest count entries. */
    List<String> recent(int count){return Collections.unmodifiableList(new ArrayList<>(items.subList(0,Math.max(0,Math.min(count,items.size())))));}
    boolean isEmpty(){return items.isEmpty();}

    /**
     * Records query as the newest entry, trimmed and with its spaces collapsed. An entry that normalizes the same goes, so
     * the list holds each search once, as last typed. A blank or overlong query changes nothing. True when the list changed.
     */
    boolean record(String query){
        String text=clean(query),key=SearchIndex.normalize(text);
        if(key.isEmpty()||text.length()>MAX_LENGTH)return false;
        if(!items.isEmpty()&&items.get(0).equals(text))return false;
        for(int i=items.size()-1;i>=0;i--)if(SearchIndex.normalize(items.get(i)).equals(key))items.remove(i);
        items.add(0,text);
        while(items.size()>MAX)items.remove(items.size()-1);
        return true;
    }
    /** Removes the entry that normalizes like query; true when there was one. */
    boolean remove(String query){
        String key=SearchIndex.normalize(query);boolean removed=false;
        for(int i=items.size()-1;i>=0;i--)if(SearchIndex.normalize(items.get(i)).equals(key)){items.remove(i);removed=true;}
        return removed;
    }
    /** True when there was something to clear. */
    boolean clear(){boolean had=!items.isEmpty();items.clear();return had;}
    /** Replaces the entries with those in a pref's text, as parse reads it. */
    void load(String json){SearchHistory read=parse(json);items.clear();items.addAll(read.items);}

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

    /** The pref's text: a JSON array of strings, ASCII only (other characters as \\u escapes). */
    String format(){
        StringBuilder b=new StringBuilder("[");
        for(int i=0;i<items.size();i++){if(i>0)b.append(',');quote(b,items.get(i));}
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
     * The history in a pref's text. Anything but a JSON array of strings (null, broken or other JSON) gives an empty
     * history. Entries are cleaned; blank, overlong and repeated ones are dropped, the first of a repeat kept; MAX at most.
     */
    static SearchHistory parse(String json){
        SearchHistory history=new SearchHistory();
        ArrayList<String> values=new ArrayList<>();
        if(json==null||!readArray(json,values))return history;
        for(String value:values){
            if(history.items.size()>=MAX)break;
            String text=clean(value),key=SearchIndex.normalize(text);
            if(key.isEmpty()||text.length()>MAX_LENGTH)continue;
            boolean seen=false;for(String kept:history.items)if(SearchIndex.normalize(kept).equals(key)){seen=true;break;}
            if(!seen)history.items.add(text);
        }
        return history;
    }
    /** Reads s as a JSON array of strings into out; false when it is anything else. */
    private static boolean readArray(String s,List<String> out){
        int i=skip(s,0);
        if(i>=s.length()||s.charAt(i)!='[')return false;
        i=skip(s,i+1);
        if(i<s.length()&&s.charAt(i)==']')return skip(s,i+1)==s.length();
        StringBuilder b=new StringBuilder();
        while(true){
            if(i>=s.length()||s.charAt(i)!='"')return false;
            b.setLength(0);i++;
            while(true){
                if(i>=s.length())return false;
                char c=s.charAt(i++);
                if(c=='"')break;
                if(c<0x20)return false;
                if(c!='\\'){b.append(c);continue;}
                if(i>=s.length())return false;
                char e=s.charAt(i++);
                switch(e){
                    case '"':case '\\':case '/':b.append(e);break;
                    case 'b':b.append('\b');break;
                    case 'f':b.append('\f');break;
                    case 'n':b.append('\n');break;
                    case 'r':b.append('\r');break;
                    case 't':b.append('\t');break;
                    case 'u':{
                        if(i+4>s.length())return false;
                        int v=0;
                        for(int k=0;k<4;k++){int d=Character.digit(s.charAt(i+k),16);if(d<0)return false;v=v*16+d;}
                        b.append((char)v);i+=4;break;
                    }
                    default:return false;
                }
            }
            out.add(b.toString());
            i=skip(s,i);
            if(i>=s.length())return false;
            char next=s.charAt(i);
            if(next==','){i=skip(s,i+1);continue;}
            return next==']'&&skip(s,i+1)==s.length();
        }
    }
    private static int skip(String s,int i){
        while(i<s.length()){char c=s.charAt(i);if(c!=' '&&c!='\t'&&c!='\n'&&c!='\r')break;i++;}
        return i;
    }
}
