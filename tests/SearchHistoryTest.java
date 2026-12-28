package id.dot.launcher;
import java.util.*;

/** SearchHistory: recording, one entry per normalized query, the cap, removing, the pref's JSON both ways and broken text. */
public final class SearchHistoryTest {
    private static int n;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
    private static String repeat(String s,int times){StringBuilder b=new StringBuilder();for(int i=0;i<times;i++)b.append(s);return b.toString();}
    private static List<String> list(String... items){return Arrays.asList(items);}

    public static void main(String[] args){
        // Recording: newest first, trimmed, spaces collapsed, one entry per SearchIndex.normalize, as last typed.
        SearchHistory h=new SearchHistory();
        check(h.isEmpty()&&h.items().isEmpty()&&h.format().equals("[]"),"a new history is empty");
        check(h.record("kamera")&&h.items().equals(list("kamera")),"the first query");
        check(!h.record("kamera")&&h.items().equals(list("kamera")),"the same newest query changes nothing");
        check(h.record("  Wa  ")&&h.items().equals(list("Wa","kamera")),"newest first, trimmed");
        check(h.record("Kaméra")&&h.items().equals(list("Kaméra","Wa")),"Kaméra normalizes like kamera: it replaces it, as typed last");
        check(h.record("KAMERA")&&h.items().equals(list("KAMERA","Wa")),"case does not make a second entry");
        check(h.record("chat \t  baru")&&h.items().get(0).equals("chat baru"),"each run of spaces is one space");
        check(h.record("wa")&&h.items().equals(list("wa","chat baru","KAMERA")),"an older entry moves to the front without a copy");
        check(!h.record("")&&!h.record("   ")&&!h.record(null)&&!h.record("\u00a0\t\n")&&h.items().size()==3,"a blank query is never recorded");
        check(!h.record(repeat("a",SearchHistory.MAX_LENGTH+1))&&h.record(repeat("b",SearchHistory.MAX_LENGTH)),"an overlong query is not recorded, MAX_LENGTH is");
        check(SearchHistory.clean("  a  b ").equals("a b")&&SearchHistory.clean(null).isEmpty()&&SearchHistory.clean("\u3000x\u3000").equals("x"),"clean");

        // The cap: MAX entries, the oldest go; the chips show the newest SHOWN.
        check(SearchHistory.MAX==8&&SearchHistory.SHOWN==5,"8 kept, 5 shown");
        SearchHistory cap=new SearchHistory();
        for(int i=1;i<=12;i++)cap.record("q"+i);
        check(cap.items().size()==8&&cap.items().get(0).equals("q12")&&cap.items().get(7).equals("q5"),"at most 8, newest first: "+cap.items());
        check(cap.recent(SearchHistory.SHOWN).equals(list("q12","q11","q10","q9","q8")),"the chips: the five newest");
        check(cap.recent(0).isEmpty()&&cap.recent(-3).isEmpty()&&cap.recent(99).size()==8,"recent stays in bounds");
        check(cap.record("Q7")&&cap.items().get(0).equals("Q7")&&cap.items().size()==8&&!cap.items().contains("q7"),"a repeat moves up and the list does not grow");
        try{cap.items().add("x");check(false,"items() is read only");}catch(UnsupportedOperationException expected){n++;}

        // Removing one entry (a long press on its chip) and clearing (Hapus, Hapus riwayat).
        check(cap.remove("q10")&&!cap.items().contains("q10")&&cap.items().size()==7,"remove");
        check(cap.remove(" Q12 ")&&!cap.items().contains("q12")&&cap.items().size()==6,"remove finds the entry by its normalized text");
        check(!cap.remove("nothing")&&!cap.remove(null)&&!cap.remove("")&&cap.items().size()==6,"removing a missing entry changes nothing");
        check(cap.clear()&&cap.isEmpty()&&!cap.clear(),"clear, and clearing an empty history");

        // The pref's text: a JSON array of strings, ASCII only, that reads back the same.
        SearchHistory odd=new SearchHistory();
        for(String q:new String[]{"kamera","say \"hi\"","a\\b","c/d","café","カメラ","📷 foto","tab\u0001ctl","100% + & ?"})odd.record(q);
        String text=odd.format();
        for(int i=0;i<text.length();i++)check(text.charAt(i)>=0x20&&text.charAt(i)<0x7F,"the pref is ASCII: "+text);
        check(text.startsWith("[\"100% + & ?\",")&&text.contains("\"say \\\"hi\\\"\"")&&text.contains("\"a\\\\b\"")&&text.contains("\\u00e9"),"quotes, backslashes and \\u escapes: "+text);
        check(SearchHistory.parse(text).items().equals(odd.items()),"format and parse round trip");
        check(SearchHistory.parse("[]").isEmpty()&&SearchHistory.parse(" [ ] ").isEmpty(),"empty arrays");
        check(SearchHistory.parse(" [ \"a\" ,\n\"b\" ]\t").items().equals(list("a","b")),"JSON whitespace");
        check(SearchHistory.parse("[\"\\u006bamera\",\"a\\/b\",\"x\\ny\",\"q\\t\\r\\fz\",\"\\b\"]").items().equals(list("kamera","a/b","x y","q z","\b")),"escapes, org.json's \\/ too; whitespace escapes collapse like typed spaces");
        check(SearchHistory.parse("[\"\\uD83D\\uDCF7\"]").items().equals(list("📷")),"a surrogate pair in escapes");

        // Broken or other JSON: an empty history, never an exception.
        String[] broken={null,"","   ","[","]","[\"a\"","[\"a\",]","[,\"a\"]","[1]","[\"a\",1]","[null]","[true]","[[\"a\"]]","{\"a\":1}","\"a\"","[\"a\"]x","[\"a\"][\"b\"]",
            "[\"\\x\"]","[\"\\u12\"]","[\"\\u12g4\"]","[\"a\nb\"]","[\"a\\","[\"a\" \"b\"]","garbage","[\"a\"];"};
        for(String bad:broken)check(SearchHistory.parse(bad).isEmpty(),"broken text gives an empty history: "+bad);
        // Read back cleaned: repeats, blanks and overlong entries go, at most MAX, the first of a repeat kept.
        check(SearchHistory.parse("[\"a\",\"A\",\"b\",\" \",\"c\",\"d\",\"e\",\"f\",\"g\",\"h\",\"i\"]").items().equals(list("a","b","c","d","e","f","g","h")),"parse dedupes, drops blanks and caps");
        check(SearchHistory.parse("[\"  x   y \",\""+repeat("z",SearchHistory.MAX_LENGTH+1)+"\"]").items().equals(list("x y")),"parse cleans and drops overlong entries");
        SearchHistory loaded=new SearchHistory();loaded.record("old");
        loaded.load("[\"new\",\"newer\"]");check(loaded.items().equals(list("new","newer")),"load replaces the entries");
        loaded.load("not json");check(loaded.isEmpty(),"load of broken text empties the history");
        check(SearchHistory.PREF.equals("search_history")&&BackupRules.type(SearchHistory.PREF)==0,"search_history is never backed up");
        System.out.println("SearchHistory: "+n+" checks passed");
    }
}
