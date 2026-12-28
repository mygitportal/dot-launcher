package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Palette values, names and dialog styles cover every palette. Run from the repository root. */
public final class PaletteTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8);}
    public static void main(String[] args)throws Exception{
        // Stored in preferences: the numbers never change.
        check(LauncherPalette.MIDNIGHT==0&&LauncherPalette.FOREST==1&&LauncherPalette.MONO==2&&LauncherPalette.AMOLED==3&&LauncherPalette.KOSMOS==4,"old values kept");
        check(LauncherPalette.NEBULA==5&&LauncherPalette.MARS==6&&LauncherPalette.THEMES.length==7,"Nebula and Mars appended");
        for(int i=0;i<LauncherPalette.THEMES.length;i++)check(LauncherPalette.sanitize(i)==i&&LauncherPalette.get(i)==LauncherPalette.THEMES[i],"valid value "+i);
        for(int bad:new int[]{-1,7,99,Integer.MIN_VALUE})check(LauncherPalette.sanitize(bad)==LauncherPalette.MIDNIGHT,"invalid value "+bad);
        for(int i=-1;i<=LauncherPalette.THEMES.length;i++)check(LauncherPalette.cosmic(i)==(i==LauncherPalette.KOSMOS||i==LauncherPalette.NEBULA||i==LauncherPalette.MARS),"cosmic "+i);

        // One list of names, one per palette.
        check(LauncherPalette.NAMES.length==LauncherPalette.THEMES.length,"a name for every palette");
        check(new HashSet<>(Arrays.asList(LauncherPalette.NAMES)).size()==LauncherPalette.NAMES.length,"names are unique");
        for(String name:LauncherPalette.NAMES)check(name!=null&&!name.trim().isEmpty(),"name not empty");
        check(Arrays.equals(LauncherPalette.NAMES,new String[]{"Midnight","Forest","Dot Mono","AMOLED","Kosmos","Nebula","Mars"}),"names in value order");
        String settings=read("app/src/main/java/id/dot/launcher/SettingsScreen.java");
        check(!settings.contains("\"Midnight\"")&&!settings.contains("\"Kosmos · Biru angkasa\""),"Settings reads LauncherPalette.NAMES instead of its own arrays");

        // Ui.dialogStyle has one style per palette, in value order, and styles.xml defines each with the palette's colours.
        String ui=read("app/src/main/java/id/dot/launcher/Ui.java"),styles=read("app/src/main/res/values/styles.xml");
        Matcher m=Pattern.compile("static int dialogStyle\\(int theme\\)\\{return new int\\[\\]\\{([^}]*)\\}").matcher(ui);
        check(m.find(),"Ui.dialogStyle found");
        String[] refs=m.group(1).split(",");
        check(refs.length==LauncherPalette.THEMES.length,"a dialog style for every palette: "+refs.length);
        String[] expected={"Midnight","Forest","Mono","Amoled","Kosmos","Nebula","Mars"};
        for(int i=0;i<refs.length;i++){
            String ref=refs[i].trim();check(ref.equals("R.style.DotDialog_"+expected[i]),"style "+i+" is "+ref);
            int start=styles.indexOf("<style name=\"DotDialog."+expected[i]+"\""),end=styles.indexOf("</style>",start);
            check(start>=0&&end>start,"styles.xml defines DotDialog."+expected[i]);
            String style=styles.substring(start,end).toUpperCase(Locale.ROOT);LauncherPalette p=LauncherPalette.get(i);
            check(style.contains(String.format("\"ANDROID:COLORACCENT\">#%06X<",p.accent&0xFFFFFF)),"accent of DotDialog."+expected[i]);
            check(style.contains(String.format("\"ANDROID:COLORBACKGROUND\">#%06X<",p.card&0xFFFFFF)),"card of DotDialog."+expected[i]);
            check(style.contains(String.format("\"ANDROID:TEXTCOLORPRIMARY\">#%06X<",p.primary&0xFFFFFF))&&style.contains(String.format("\"ANDROID:TEXTCOLORSECONDARY\">#%06X<",p.secondary&0xFFFFFF)),"text of DotDialog."+expected[i]);
        }
        System.out.println("Palette: "+n+" checks passed");
    }
}
