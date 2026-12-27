package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Paket tema: the table, matching with derived defaults, the summary line and the undo snapshot. Run from the repository root. */
public final class ThemePacksTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8);}
    private static ThemePacks.Pack match(Object[] v){return ThemePacks.match((Integer)v[0],(Integer)v[1],(Integer)v[2],(Integer)v[3],(Boolean)v[4],(Integer)v[5],(Integer)v[6]);}
    private static void row(String id,String name,int palette,int clock,int backdrop,int decor,boolean glass,int transparency,int motion){
        ThemePacks.Pack p=ThemePacks.byId(id);
        check(p!=null&&p.name.equals(name),"pack "+id+" is "+name);
        check(p.palette==palette&&p.clock==clock&&p.backdrop==backdrop&&p.decor==decor&&p.glass==glass&&p.transparency==transparency&&p.motion==motion,"values of "+id);
        check(p.description!=null&&!p.description.trim().isEmpty()&&p.description.indexOf('\n')<0,"one-line description of "+id);
    }
    public static void main(String[] args)throws Exception{
        int sky=WallpaperPolicy.BACKDROP_SKY,theme=WallpaperPolicy.BACKDROP_THEME,cosmic=Decor.COSMIC,plain=Decor.PLAIN;
        // The table, in order.
        check(ThemePacks.PACKS.length==7,"seven packs");
        String[] ids={"kosmos","nebula","mars","midnight","forest","mono","amoled"};
        for(int i=0;i<ids.length;i++)check(ThemePacks.PACKS[i].id.equals(ids[i]),"order "+i);
        row("kosmos","Kosmos",LauncherPalette.KOSMOS,ClockStyle.ORBIT,sky,cosmic,true,55,MotionStyle.SOFT);
        row("nebula","Nebula",LauncherPalette.NEBULA,ClockStyle.MOON,sky,cosmic,true,50,MotionStyle.SOFT);
        row("mars","Mars",LauncherPalette.MARS,ClockStyle.BOLD,sky,cosmic,true,40,MotionStyle.FAST);
        row("midnight","Midnight",LauncherPalette.MIDNIGHT,ClockStyle.CLASSIC,theme,plain,false,0,MotionStyle.STANDARD);
        row("forest","Forest",LauncherPalette.FOREST,ClockStyle.CLASSIC,theme,plain,false,0,MotionStyle.STANDARD);
        row("mono","Dot Mono",LauncherPalette.MONO,ClockStyle.DOTS,theme,plain,false,0,MotionStyle.FAST);
        row("amoled","AMOLED",LauncherPalette.AMOLED,ClockStyle.CLASSIC,theme,plain,false,0,MotionStyle.STANDARD);
        check(ThemePacks.byId("nope")==null&&ThemePacks.byId("")==null,"unknown id");
        Set<String> seen=new HashSet<>();for(ThemePacks.Pack p:ThemePacks.PACKS)check(seen.add(p.id)&&p.id.matches("[a-z]+"),"stable unique id "+p.id);
        for(ThemePacks.Pack p:ThemePacks.PACKS)check(p.name.equals(LauncherPalette.NAMES[p.palette]),"pack named after its palette "+p.id);

        // The seven prefs and their types.
        check(Arrays.equals(ThemePacks.KEYS,new String[]{"theme_mode","clock_style","backdrop_mode","decor","dock_glass","dock_transparency","motion_style"}),"the seven keys");
        check(ThemePacks.KEYS[ThemePacks.GLASS].equals("dock_glass"),"the boolean key");
        for(ThemePacks.Pack p:ThemePacks.PACKS){
            Object[] v=p.values();check(v.length==7,"seven values "+p.id);
            for(int i=0;i<7;i++)check(i==ThemePacks.GLASS?v[i] instanceof Boolean:v[i] instanceof Integer,"value type "+p.id+" "+ThemePacks.KEYS[i]);
        }

        // match: a pack matches its own values only; any one value changed is no longer that pack.
        for(ThemePacks.Pack p:ThemePacks.PACKS){
            Object[] v=p.values();check(match(v)==p,"matches itself "+p.id);
            for(int i=0;i<7;i++){
                Object[] w=v.clone();
                if(i==ThemePacks.GLASS)w[i]=!(Boolean)w[i];else w[i]=(Integer)w[i]+(i==5?5:1);
                check(match(w)!=p,"changed "+ThemePacks.KEYS[i]+" is not "+p.id);
            }
        }
        // Effective values with derived defaults, as Settings computes them.
        for(int palette=0;palette<LauncherPalette.THEMES.length;palette++){
            int clock=ClockStyle.resolve(-1,palette==LauncherPalette.MONO,LauncherPalette.cosmic(palette));
            ThemePacks.Pack fresh=ThemePacks.match(palette,clock,WallpaperPolicy.backdrop(-1,false,palette),Decor.resolve(-1,palette),false,0,MotionStyle.sanitize(-1));
            // Before packs: Midnight, Forest and AMOLED looked exactly like their pack; Mono moved at Standar and the
            // space palettes had a solid Dock, so those show Kustom until a pack is applied.
            String expected=palette==LauncherPalette.MIDNIGHT?"midnight":palette==LauncherPalette.FOREST?"forest":palette==LauncherPalette.AMOLED?"amoled":null;
            check(expected==null?fresh==null:fresh!=null&&fresh.id.equals(expected),"look before packs on palette "+palette);
        }
        check(ThemePacks.match(LauncherPalette.KOSMOS,ClockStyle.ORBIT,WallpaperPolicy.backdrop(-1,true,LauncherPalette.KOSMOS),Decor.COSMIC,true,55,MotionStyle.SOFT)==null,"a picked photo is Kustom");
        check(ThemePacks.match(LauncherPalette.KOSMOS,ClockStyle.resolve(-1,false,true),WallpaperPolicy.backdrop(-1,false,LauncherPalette.KOSMOS),Decor.resolve(-1,LauncherPalette.KOSMOS),true,55,MotionStyle.SOFT).id.equals("kosmos"),"derived defaults count as the pack's values");

        // What changes, in the sheet.
        check(ThemePacks.changes(ThemePacks.byId("kosmos")).equals("Warna Kosmos · Jam Orbit · Latar langit · Dock kaca · Hiasan kosmik · Gerak lembut"),"Kosmos summary: "+ThemePacks.changes(ThemePacks.byId("kosmos")));
        check(ThemePacks.changes(ThemePacks.byId("mono")).equals("Warna Dot Mono · Jam Dot matrix · Latar warna tema · Dock solid · Hiasan polos · Gerak cepat"),"Mono summary");
        check(ThemePacks.changes(ThemePacks.byId("nebula")).equals("Warna Nebula · Jam Fase bulan · Latar langit · Dock kaca · Hiasan kosmik · Gerak lembut"),"Nebula summary");
        check(ThemePacks.changes(ThemePacks.byId("mars")).equals("Warna Mars · Jam Tebal · Latar langit · Dock kaca · Hiasan kosmik · Gerak cepat"),"Mars summary");

        // The undo snapshot: present or absent, and the value, for each of the seven; the pack's name.
        ThemePacks.Pack kosmos=ThemePacks.byId("kosmos");
        Object[] before={4,null,1,null,Boolean.FALSE,0,null};
        String text=ThemePacks.undoText(kosmos,before);
        check(text.equals("1|kosmos|Kosmos|i4|-|i1|-|b0|i0|-"),"snapshot text "+text);
        ThemePacks.Undo undo=ThemePacks.parseUndo(text);
        check(undo!=null&&undo.id.equals("kosmos")&&undo.name.equals("Kosmos")&&Arrays.equals(undo.values,before),"round trip");
        Object[] all={-3,8,2,1,Boolean.TRUE,100,2};
        check(Arrays.equals(ThemePacks.parseUndo(ThemePacks.undoText(ThemePacks.byId("mars"),all)).values,all),"every value present");
        Object[] none=new Object[7];
        check(Arrays.equals(ThemePacks.parseUndo(ThemePacks.undoText(ThemePacks.byId("amoled"),none)).values,none),"every value absent");
        check(ThemePacks.undoText(kosmos,new Object[]{"x",1L,null,Boolean.TRUE,7,null,null}).equals("1|kosmos|Kosmos|-|-|-|-|-|-|-"),"wrong types are not kept");
        for(String bad:new String[]{null,"","garbage","2|kosmos|Kosmos|i4|-|i1|-|b0|i0|-","1|kosmos|Kosmos|i4|-|i1|-|b0|i0","1|kosmos|Kosmos|i4|-|i1|-|b0|i0|-|-",
                "1||Kosmos|i4|-|i1|-|b0|i0|-","1|kosmos||i4|-|i1|-|b0|i0|-","1|kosmos|Kosmos|b1|-|i1|-|b0|i0|-","1|kosmos|Kosmos|i4|-|i1|-|i0|i0|-",
                "1|kosmos|Kosmos|i|-|i1|-|b0|i0|-","1|kosmos|Kosmos|ix|-|i1|-|b0|i0|-","1|kosmos|Kosmos|4|-|i1|-|b0|i0|-","1|kosmos|Kosmos|i4|-|i1|-|b2|i0|-"})
            check(ThemePacks.parseUndo(bad)==null,"unreadable snapshot: "+bad);
        check(BackupRules.type("pack_undo")==0,"the snapshot is never backed up");
        for(int i=0;i<ThemePacks.KEYS.length;i++)check(BackupRules.type(ThemePacks.KEYS[i])==(i==ThemePacks.GLASS?'b':'i'),"a backup carries "+ThemePacks.KEYS[i]+" with its type");
        String backupCode=read("app/src/main/java/id/dot/launcher/BackupFiles.java");
        check(backupCode.contains("editor.remove(\"pack_undo\");"),"a restore drops the snapshot");
        check(backupCode.contains("for(String key:BackupRules.lookKeysToRemove(inFile))editor.remove(key);")&&backupCode.contains("inFile.add(key);"),"a restore removes the look keys the file lacks");

        // Applying writes exactly the seven keys and the snapshot, never the photo; undo removes keys that were absent.
        String ui=read("app/src/main/java/id/dot/launcher/ThemePackSettings.java");
        int a=ui.indexOf("void apply(ThemePacks.Pack pack){"),b=ui.indexOf("\n    }",a);
        check(a>=0&&b>a,"apply found");
        Set<String> written=new TreeSet<>();Matcher m=Pattern.compile("\\.put(?:Int|Boolean|String)\\(\"(\\w+)\"").matcher(ui.substring(a,b));
        while(m.find())written.add(m.group(1));
        Set<String> expected=new TreeSet<>(Arrays.asList(ThemePacks.KEYS));expected.add("pack_undo");
        check(written.equals(expected),"apply writes "+written);
        check(!ui.contains("delete(")&&!ui.contains("removeWallpaper"),"a pack keeps the photo file");
        check(ui.contains("if(value==null)edit.remove(key)")&&ui.contains("remove(\"pack_undo\")"),"undo removes absent keys and the snapshot");
        check(ui.contains("\"Foto wallpaper Anda tidak dihapus.\"")&&ui.contains("\"Kustom · tema, jam atau latar sudah diubah\"")&&ui.contains("\"Kembalikan sebelum \"")&&ui.contains("\", dipakai\""),"sheet and card texts");

        // Tampilan: PAKET TEMA first, then WARNA, LATAR, HIASAN, ICON PACK and GERAKAN; the old titles are gone.
        String settings=read("app/src/main/java/id/dot/launcher/SettingsScreen.java");
        int t=settings.indexOf("private void tampilan(LinearLayout body){"),u=settings.indexOf("\n    }",t);
        check(t>=0&&u>t,"Tampilan page found");
        String page=settings.substring(t,u);
        check(page.indexOf("activity.themePacks.card(")>=0,"pack card on the page");
        int last=page.indexOf("activity.themePacks.card(");
        for(String title:new String[]{"WARNA","LATAR","HIASAN","ICON PACK","GERAKAN"}){
            int at=page.indexOf("settingsCard(body,\""+title+"\")");check(at>last,title+" in order");last=at;
        }
        check(!settings.contains("settingsCard(body,\"TEMA\")")&&!settings.contains("settingsCard(body,\"WALLPAPER\")"),"old titles renamed");
        check(page.contains("\"Ikon monokrom\"")&&page.contains("\"Gaya gerak\"")&&page.contains("\"Folder planet, Dock bercahaya, slot bintang dan A–Z rasi bintang.\""),"page texts");
        check(page.indexOf("if(mode==WallpaperPolicy.BACKDROP_PHOTO){")<page.indexOf("\"Kegelapan \"")&&page.indexOf("\"Kegelapan \"")<page.indexOf("}else{"),"photo controls only for Foto saya");
        check(settings.contains("if(mode==WallpaperPolicy.BACKDROP_PHOTO&&!activity.photoSaved){activity.wallpapers.pickWallpaper();return;}"),"Foto saya without a photo opens the picker");
        check(settings.contains("\"Paket \"+pack.name:\"Tema \"+LauncherPalette.NAMES["),"banner names the pack or the palette");

        // PackPreview: everything is prepared before draw; draw and its helpers allocate nothing.
        String preview=read("app/src/main/java/id/dot/launcher/PackPreview.java");
        int d=preview.indexOf("@Override public void draw(Canvas c){"),e=preview.indexOf("@Override public void setAlpha");
        check(d>0&&e>d,"draw found");
        String draw=preview.substring(d,e);
        check(!draw.contains("new ")&&!draw.contains("String.")&&!draw.contains("Calendar")&&!draw.contains("+\"")&&!draw.contains("\"+"),"no allocations in draw");
        System.out.println("ThemePacks: "+n+" checks passed");
    }
}
