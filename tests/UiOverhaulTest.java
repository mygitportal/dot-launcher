package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.regex.*;

/** Static checks for the UI overhaul. Run from the repository root. */
public final class UiOverhaulTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static double channel(int c){double f=c/255.0;return f<=.04045?f/12.92:Math.pow((f+.055)/1.055,2.4);}
    private static double lum(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    private static double contrast(int a,int b){double x=lum(a),y=lum(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    private static String read(String path)throws Exception{return new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8);}
    public static void main(String[] args)throws Exception{
        // Every source file, so the checks follow UI code wherever it lives.
        java.util.List<Path> sources=new java.util.ArrayList<>();
        try(java.util.stream.Stream<Path> all=Files.walk(Paths.get("app/src/main/java"))){all.filter(p->p.toString().endsWith(".java")).sorted().forEach(sources::add);}
        for(Path path:sources){
            String file=path.getFileName().toString(),code=read(path.toString());
            // Icon-like Unicode glyphs depend on the OEM font; vector drawables replace them.
            // Calculator only parses a typed '×' as multiplication; it draws nothing.
            if(!file.equals("Calculator.java")){
                // Settings search results join page and card with " › " as text ("Tampilan › Latar"), not as an icon.
                String checked=code;
                if(file.equals("SettingsIndex.java")){check(code.contains("SEPARATOR=\" › \";"),"the result separator");checked=code.replace("SEPARATOR=\" › \";","");}
                Matcher glyph=Pattern.compile("\"[^\"\\n]*[⌕‹›×⌂▦◐◇⚙●○▾]").matcher(checked);
                check(!glyph.find(),file+" uses a font glyph as an icon");
            }
            Matcher refs=Pattern.compile("(?<!android\\.)R\\.drawable\\.(\\w+)").matcher(code);
            while(refs.find())check(Files.exists(Paths.get("app/src/main/res/drawable/"+refs.group(1)+".xml")),"missing drawable "+refs.group(1));
            check(!Pattern.compile("new\\s+(?:android\\.app\\.)?AlertDialog\\.Builder\\(\\s*[\\w.]+\\s*\\)").matcher(code).find(),file+": dialogs use the themed builder");
        }
        String styles=read("app/src/main/res/values/styles.xml").toUpperCase(java.util.Locale.ROOT);
        String[] styleNames={"MIDNIGHT","FOREST","MONO","AMOLED","KOSMOS","NEBULA","MARS"};
        check(styleNames.length==LauncherPalette.THEMES.length,"a dialog style name for every palette");
        for(int i=0;i<LauncherPalette.THEMES.length;i++){
            LauncherPalette p=LauncherPalette.get(i);
            int start=styles.indexOf("DOTDIALOG."+styleNames[i]),end=styles.indexOf("</STYLE>",start);
            check(start>=0,"dialog style for theme "+i);String style=styles.substring(start,end);
            check(style.contains(String.format("#%06X",p.accent&0xFFFFFF)),"dialog accent matches palette "+i);
            check(style.contains(String.format("#%06X",p.card&0xFFFFFF)),"dialog background matches card "+i);
            check(contrast(p.primary,p.card)>=4.5,"primary on card (sheets, banners) "+i);
            check(contrast(p.secondary,p.surface)>=4.5,"secondary on surface (date, counts) "+i);
            check(contrast(p.primary,p.surface)>=4.5,"primary on surface (clock) "+i);
            check(contrast(p.accent,p.surface)>=4.5,"accent on surface (section actions) "+i);
            check(contrast(p.accent,p.panel)>=3.0,"accent icon on panel badge "+i);
        }
        System.out.println("UiOverhaul: "+n+" checks passed");
    }
}
