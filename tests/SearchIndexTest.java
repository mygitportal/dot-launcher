package id.dot.launcher;
public final class SearchIndexTest {
    private static int passed=0;
    private static void eq(Object expected,Object actual,String test) {
        if(!expected.equals(actual))throw new AssertionError(test+": expected "+expected+", actual "+actual);
        passed++;
    }
    private static int score(SearchIndex index,String q){return index.score(new SearchIndex.Query(q));}
    public static void main(String[] args){
        SearchIndex google=new SearchIndex("Google Drive","com.google.android.apps.docs");
        eq("cafe drive",SearchIndex.normalize("  CAFÉ\u00a0Drive  "),"accents whitespace");
        eq("",SearchIndex.normalize(null),"null");
        eq(0,score(google,"  "),"empty");
        eq(0,score(google,"google drive"),"exact");
        eq(10,score(google,"goo"),"prefix");
        eq(20,score(google,"drive"),"substring");
        eq(25,score(google,"gd"),"initials");
        eq(30,score(google,"dr go"),"multiple word prefixes reordered");
        eq(40,score(google,"rive oog"),"multiple partial tokens");
        eq(50,score(google,"docs"),"package fallback");
        eq(50,score(google,"drive docs"),"mixed search");
        eq(-1,score(google,"google camera"),"all tokens required");
        eq(0,score(new SearchIndex("Café","com.example"),"cafe"),"accent insensitive");
        eq(0,score(new SearchIndex("カメラ","com.example"),"カメラ"),"non Latin");
        eq(0,score(new SearchIndex("📷 Camera","com.example"),"📷 camera"),"supplementary character");
        eq(-1,score(new SearchIndex("","com.example"),"camera"),"empty label");
        System.out.println("SearchIndex: "+passed+" checks passed");
    }
}
