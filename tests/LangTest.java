package id.dot.launcher;

import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lang: the English of every UI text the code translates, with the same format specifiers, and the language choice. */
public final class LangTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static final String LITERAL="\"((?:[^\"\\\\]|\\\\.)*)\"";
    /** A literal key of t, f or key, or the format of n after its count. */
    private static final Pattern CALL=Pattern.compile("Lang\\.(?:t|f|key)\\(\\s*"+LITERAL+"|Lang\\.n\\([^,;()]+,\\s*"+LITERAL);
    /** The specifiers the code uses; plain "6% agar" text is not one. */
    private static final Pattern SPEC=Pattern.compile("%(\\d+\\$)?[-#+0,(]*\\d*(\\.\\d+)?[sdfxXcbn%]");

    /** Settings search text that reads the same in English, so LangEn has no pair for it. */
    private static final Set<String> SAME=new HashSet<>(java.util.Arrays.asList(
        "Home & Dock","App Drawer","Edit Home","DOCK","Dock","ICON PACK","Icon pack","DUAL APPS","Dual Apps","BACKUP","Backup"));

    /** A Java string literal's body as the compiled string. */
    static String unescape(String s){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c!='\\'){b.append(c);continue;}
            char e=s.charAt(++i);
            if(e=='n')b.append('\n');else if(e=='t')b.append('\t');else if(e=='r')b.append('\r');
            else if(e=='u'){while(s.charAt(i)=='u')i++;b.append((char)Integer.parseInt(s.substring(i,i+4),16));i+=3;}
            else b.append(e);
        }
        return b.toString();
    }
    /** The format specifiers of s: in order, or sorted when they are numbered and may change places. */
    static List<String> specs(String s){
        List<String> out=new ArrayList<>();boolean numbered=false;
        Matcher m=SPEC.matcher(s);
        while(m.find()){out.add(m.group());numbered|=m.group(1)!=null;}
        if(numbered)Collections.sort(out);
        return out;
    }

    /** src with Lang.t("x") and Lang.key("x") written as the plain "x": tests that read the code see its text as before. */
    static String plain(String src){return src.replaceAll("Lang\\.(?:t|key)\\((\"(?:[^\"\\\\]|\\\\.)*\")\\)","$1");}

    public static void main(String[] args)throws Exception{
        String[] p=LangEn.PAIRS;
        check(p.length%2==0,"LangEn holds pairs");
        Map<String,String> en=new HashMap<>();
        for(int i=0;i<p.length;i+=2){
            String id=p[i],e=p[i+1];
            check(en.put(id,e)==null,"one English for \""+id+"\"");
            check(!e.isEmpty()&&!id.equals(e),"an English that differs from \""+id+"\"");
            for(String form:e.split("\\|",-1))check(specs(form).equals(specs(id)),"the format specifiers of \""+id+"\" in \""+form+"\"");
        }

        Set<String> used=new HashSet<>();
        Pattern joined=Pattern.compile("Lang\\.(?:t|f|key)\\(\\s*"+LITERAL+"\\s*\\+");
        Pattern staticField=Pattern.compile("static[^;={]*=[^;]*Lang\\.(?:t|f|n)\\(");
        try(DirectoryStream<Path> files=Files.newDirectoryStream(Paths.get("app/src/main/java/id/dot/launcher"),"*.java")){
            for(Path f:files){
                String name=f.getFileName().toString(),src=new String(Files.readAllBytes(f),StandardCharsets.UTF_8);
                if(name.equals("Lang.java")||name.equals("LangEn.java"))continue;
                Matcher m=CALL.matcher(src);
                while(m.find()){
                    String key=unescape(m.group(1)!=null?m.group(1):m.group(2));
                    check(en.containsKey(key),name+": no English for \""+key+"\"");used.add(key);
                }
                check(!joined.matcher(src).find(),name+": a key joined with +, which no table holds; use Lang.f");
                check(!staticField.matcher(src).find(),name+": Lang in a static field, which keeps the language it started in");
            }
        }
        // Settings search shows its entries' text through Lang.t when it runs: every title, label and card has English,
        // or reads the same in English (SAME).
        List<String> missing=new ArrayList<>();
        List<String> shown=new ArrayList<>(java.util.Arrays.asList(SettingsIndex.PAGES));
        for(SettingsIndex.Entry e:SettingsIndex.entries()){
            shown.add(e.title);shown.add(e.label);if(e.card!=null)shown.add(e.card);
            shown.addAll(java.util.Arrays.asList(e.also));
        }
        for(String s:shown){used.add(s);if(!en.containsKey(s)&&!SAME.contains(s)&&!missing.contains(s))missing.add(s);}
        check(missing.isEmpty(),"Settings search text without English: "+missing);
        for(String key:en.keySet())check(used.contains(key),"English that no code uses: \""+key+"\"");

        // The language: Indonesian only for Indonesian, under either code; English for any other.
        Lang.use("in");check(!Lang.english(),"Indonesian (in)");
        Lang.use("id");check(!Lang.english(),"Indonesian (id)");
        Lang.use("en");check(Lang.english(),"English");
        Lang.use("ja");check(Lang.english(),"English for another language");
        for(Map.Entry<String,String> e:en.entrySet()){
            String[] forms=e.getValue().split("\\|",-1);
            if(forms.length==1)check(Lang.t(e.getKey()).equals(e.getValue()),"t gives the English of \""+e.getKey()+"\"");
            else check(forms.length==2&&Lang.n(1,e.getKey()).equals(String.format(forms[0],1))&&Lang.n(3,e.getKey()).equals(String.format(forms[1],3)),"n picks the singular for 1 and the plural else: \""+e.getKey()+"\"");
        }
        check(Lang.t("teks tanpa terjemahan").equals("teks tanpa terjemahan")&&Lang.t(null)==null,"text without English stays");
        // Settings search follows the language: English words find the row, and the index is built again on a change.
        SettingsIndex.Entry dock=null;
        for(SettingsIndex.Entry e:SettingsIndex.entries())if(e.title.equals("Transparansi Dock"))dock=e;
        List<SettingsIndex.Entry> found=SettingsIndex.search("dock transparency",1);
        check(dock!=null&&!found.isEmpty()&&found.get(0).title.equals("Transparansi Dock")&&SettingsIndex.ready(),"English search finds Dock transparency");
        Lang.use("in");
        check(!SettingsIndex.ready(),"the English index is not ready for Indonesian");
        found=SettingsIndex.search("transparansi dock",1);
        check(!found.isEmpty()&&found.get(0).title.equals("Transparansi Dock")&&SettingsIndex.ready(),"Indonesian search after the change");
        for(String key:en.keySet())check(Lang.t(key)==key,"Indonesian keeps the text");
        System.out.println("LangTest: "+n+" checks");
    }
}
