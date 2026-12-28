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

        // Targets: the app a search opened, or the shortcut it started with that shortcut's app.
        String tinder="com.tinder/com.tinder.Main",other="com.other/com.other.Main",wa="com.whatsapp/com.whatsapp.Main",work="com.whatsapp/com.whatsapp.Main@profile:10";
        SearchHistory t=new SearchHistory();
        check(t.record("tinder",tinder,null)&&tinder.equals(t.entries().get(0).app)&&t.entries().get(0).shortcut==null,"an app opened keeps its app");
        check(!t.record("tinder",tinder,null)&&!t.record(" tinder ")&&t.entries().size()==1,"the newest search again, as it was: nothing changes");
        check(t.record("TINDER")&&t.items().equals(list("TINDER"))&&tinder.equals(t.entries().get(0).app),"a search without a target keeps the app it opened before");
        check(t.record("tinder",other,null)&&other.equals(t.entries().get(0).app),"a new target replaces the old one");
        check(t.record("budi",wa,"0/com.whatsapp/budi")&&wa.equals(t.entries().get(0).app)&&"0/com.whatsapp/budi".equals(t.entries().get(0).shortcut),"a shortcut keeps its key and its app");
        check(t.record("kamera")&&t.entries().get(0).app==null&&t.entries().get(0).shortcut==null,"a settings page or a chip: no target");
        check(t.record("tinder",other,null)&&t.items().equals(list("tinder","kamera","budi")),"an older entry with the same target moves to the front");
        check(t.record("x","",""  )&&t.entries().get(0).app==null&&t.entries().get(0).shortcut==null,"empty keys are no target");
        t.remove("x");
        try{t.entries().add(null);check(false,"entries() is read only");}catch(UnsupportedOperationException expected){n++;}
        // forget: the entries whose app goes; entries without an app stay.
        check(t.forget(app->app.equals(wa))&&t.items().equals(list("tinder","kamera")),"hiding WhatsApp takes the search that started its shortcut");
        check(!t.forget(app->app.equals(wa))&&!t.forget(app->false),"nothing more to forget");
        check(t.forget(app->true)&&t.items().equals(list("kamera")),"a search without a target is never forgotten with an app");
        // inPackage: the package and the profile of an App key.
        check(SearchHistory.inPackage(wa,"com.whatsapp",-1)&&!SearchHistory.inPackage(work,"com.whatsapp",-1),"the current profile's keys carry no serial");
        check(SearchHistory.inPackage(work,"com.whatsapp",10)&&!SearchHistory.inPackage(work,"com.whatsapp",11)&&!SearchHistory.inPackage(wa,"com.whatsapp",10),"another profile by its serial");
        check(!SearchHistory.inPackage("com.whatsapp.w4b/com.whatsapp.Main","com.whatsapp",-1)&&!SearchHistory.inPackage(wa,"com.whats",-1),"the whole package name, not a prefix");
        check(!SearchHistory.inPackage(null,"com.whatsapp",-1)&&!SearchHistory.inPackage(wa,null,-1)&&!SearchHistory.inPackage(wa,"",-1)&&!SearchHistory.inPackage("",".",-1)&&!SearchHistory.inPackage("/x","",-1),"no key or no package");
        SearchHistory profiles=new SearchHistory();profiles.record("wa",wa,null);profiles.record("kerja",work,"10/com.whatsapp/kerja");profiles.record("tinder",tinder,null);
        check(profiles.forget(app->SearchHistory.inPackage(app,"com.whatsapp",10))&&profiles.items().equals(list("tinder","wa")),"an uninstall in the work profile leaves the personal WhatsApp's search");
        check(profiles.forget(app->SearchHistory.inPackage(app,"com.whatsapp",-1))&&profiles.items().equals(list("tinder")),"and the personal uninstall takes it");
        // copy and set: the undo of Hapus.
        SearchHistory before=new SearchHistory();before.record("a",tinder,null);before.record("b");
        SearchHistory kept=before.copy();before.clear();
        check(before.isEmpty()&&kept.items().equals(list("b","a"))&&tinder.equals(kept.entries().get(1).app),"a copy keeps the entries and their targets");
        before.set(kept);kept.clear();
        check(before.items().equals(list("b","a"))&&tinder.equals(before.entries().get(1).app)&&kept.isEmpty(),"set takes them back, and the copy is its own");

        // The pref with targets: plain strings stay for entries without one, objects for the others; both read back.
        SearchHistory mixed=new SearchHistory();mixed.record("kamera");mixed.record("tinder",tinder,null);mixed.record("budi",wa,"0/com.whatsapp/budi");
        String json=mixed.format();
        check(json.equals("[{\"q\":\"budi\",\"app\":\"com.whatsapp/com.whatsapp.Main\",\"shortcut\":\"0/com.whatsapp/budi\"},{\"q\":\"tinder\",\"app\":\"com.tinder/com.tinder.Main\"},\"kamera\"]"),"the stored text: "+json);
        SearchHistory back=SearchHistory.parse(json);
        check(back.items().equals(mixed.items())&&back.format().equals(json),"targets round trip");
        check(wa.equals(back.entries().get(0).app)&&"0/com.whatsapp/budi".equals(back.entries().get(0).shortcut)&&tinder.equals(back.entries().get(1).app)&&back.entries().get(2).app==null,"each target read back");
        check(SearchHistory.parse("[\"kamera\",\"wa\"]").format().equals("[\"kamera\",\"wa\"]")&&SearchHistory.parse("[\"kamera\"]").entries().get(0).app==null,"the first version's plain strings read and write as before");
        check(SearchHistory.parse(" [ { \"q\" : \"a\" , \"app\" : \"p/c\" } , \"b\" ] ").items().equals(list("a","b")),"JSON whitespace in objects");
        check(SearchHistory.parse("[{\"app\":\"p/c\",\"q\":\"a\"}]").entries().get(0).app.equals("p/c"),"members in any order");
        check(SearchHistory.parse("[{\"q\":\"x\",\"later\":\"2\"}]").items().equals(list("x")),"an unknown string member is ignored");
        check(SearchHistory.parse("[{\"app\":\"p/c\"},\"y\",{}]").items().equals(list("y")),"an object without q is skipped like a blank entry");
        check(SearchHistory.parse("[{\"q\":\"a\",\"app\":\"\"}]").entries().get(0).app==null,"an empty app is none");
        check(SearchHistory.parse("[{\"q\":\"a\",\"app\":\"x/y\"},\"A\"]").entries().size()==1&&"x/y".equals(SearchHistory.parse("[{\"q\":\"a\",\"app\":\"x/y\"},\"A\"]").entries().get(0).app),"a repeat keeps the first, with its target");
        check(SearchHistory.parse("[{\"q\":\"\\u0074inder\",\"app\":\"a\\/b\"}]").entries().get(0).app.equals("a/b")&&SearchHistory.parse("[{\"q\":\"\\u0074inder\"}]").items().equals(list("tinder")),"escapes in objects");
        String[] brokenObjects={"[{\"q\":1}]","[{\"q\":\"a\",\"q\":\"b\"}]","[{\"q\":\"a\"]","[{\"q\" \"a\"}]","[{q:\"a\"}]","[{\"q\":\"a\",}]","[{\"q\":{\"x\":\"y\"}}]",
            "[{\"q\":\"a\"}}]","[{\"q\":\"a\"} {\"q\":\"b\"}]","[{\"q\":null}]","[{\"q\":[\"a\"]}]","[{\"q\":\"a\",\"app\":true}]","[{","[{\"q\":\"a\"","[{,}]","{\"q\":\"a\"}","[{\"q\":\"a\"},]"};
        for(String bad:brokenObjects)check(SearchHistory.parse(bad).isEmpty(),"a broken object gives an empty history: "+bad);
        SearchHistory full=new SearchHistory();for(int i=1;i<=10;i++)full.record("q"+i,"p/c"+i,null);
        check(full.entries().size()==SearchHistory.MAX&&SearchHistory.parse(full.format()).entries().size()==SearchHistory.MAX&&"p/c10".equals(SearchHistory.parse(full.format()).entries().get(0).app),"the cap holds with targets");
        System.out.println("SearchHistory: "+n+" checks passed");
    }
}
