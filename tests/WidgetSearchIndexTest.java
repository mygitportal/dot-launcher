package id.dot.launcher;
public final class WidgetSearchIndexTest {
    private static int n;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);n++;}
    public static void main(String[] args){
        WidgetSearchIndex w=new WidgetSearchIndex("Analog Clock","Google Clock","com.google.android.deskclock");
        check(w.score(new SearchIndex.Query(""))==0,"empty");
        check(w.score(new SearchIndex.Query("analog clock"))==0,"exact widget");
        check(w.score(new SearchIndex.Query("GOOGLE CLOCK"))==0,"exact app");
        check(w.score(new SearchIndex.Query("analog"))==10,"prefix");
        check(w.score(new SearchIndex.Query("google analog"))>=0,"cross label tokens");
        check(w.score(new SearchIndex.Query("deskclock"))>=0,"package");
        check(w.score(new SearchIndex.Query("analog deskclock"))>=0,"mixed package label");
        check(w.score(new SearchIndex.Query("calendar"))<0,"no result");
        check(w.score(new SearchIndex.Query("google calendar"))<0,"all terms required");
        check(new WidgetSearchIndex("Calendário","Agenda","test").score(new SearchIndex.Query("calendario"))==0,"accent normalization");
        check(new WidgetSearchIndex(null,null,"com.example").score(new SearchIndex.Query("example"))>=0,"fallback package");
        check(w.score(new SearchIndex.Query("   "))==0,"whitespace");
        System.out.println("WidgetSearchIndex: "+n+" checks passed");
    }
}
