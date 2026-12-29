package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/**
 * Zero change on upgrade: without the new prefs, Hiasan, Latar and Gaya gerak derive what Dot showed before them.
 * Run from the repository root.
 */
public final class LookDefaultsTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    public static void main(String[] args)throws Exception{
        int palettes=LauncherPalette.THEMES.length;
        check(Decor.PLAIN==0&&Decor.COSMIC==1&&Decor.NAMES.length==2&&Decor.NAMES[0].equals("Polos")&&Decor.NAMES[1].equals("Kosmik"),"Hiasan values and names");
        check(WallpaperPolicy.BACKDROP_THEME==0&&WallpaperPolicy.BACKDROP_SKY==1&&WallpaperPolicy.BACKDROP_PHOTO==2,"Latar values");
        check(java.util.Arrays.equals(WallpaperPolicy.BACKDROP_NAMES,new String[]{"Warna tema","Langit","Foto saya"}),"Latar names");
        // The segments show short labels so three fit at font scale 1.5; TalkBack and the pack summary keep the names.
        check(java.util.Arrays.equals(WallpaperPolicy.BACKDROP_LABELS,new String[]{"Warna","Langit","Foto"}),"Latar segment labels");
        for(int i=0;i<WallpaperPolicy.BACKDROP_NAMES.length;i++)check(WallpaperPolicy.BACKDROP_NAMES[i].startsWith(WallpaperPolicy.BACKDROP_LABELS[i]),"the spoken name starts with the label "+i);
        String settingsCode=read("app/src/main/java/id/dot/launcher/SettingsScreen.java");
        check(settingsCode.contains("choices(\"Latar\",WallpaperPolicy.BACKDROP_LABELS,WallpaperPolicy.BACKDROP_NAMES,mode,this::selectBackdrop)")&&settingsCode.contains("choice.setContentDescription(what+\" \"+Lang.t(names[i]));"),"Latar segments show the labels and speak the names");

        for(int p=0;p<palettes;p++){
            boolean space=LauncherPalette.cosmic(p);
            // Hiasan: absent or unknown follows the palette; a saved choice wins on any palette.
            check(Decor.resolve(-1,p)==(space?Decor.COSMIC:Decor.PLAIN),"derived Hiasan "+p);
            check(Decor.resolve(7,p)==Decor.resolve(-1,p),"unknown Hiasan "+p);
            check(Decor.resolve(Decor.PLAIN,p)==Decor.PLAIN&&Decor.resolve(Decor.COSMIC,p)==Decor.COSMIC,"saved Hiasan "+p);
            // Latar: the photo wins, then the sky of a space palette, then the theme colour.
            check(WallpaperPolicy.backdrop(-1,true,p)==WallpaperPolicy.BACKDROP_PHOTO,"photo wins "+p);
            check(WallpaperPolicy.backdrop(-1,false,p)==(space?WallpaperPolicy.BACKDROP_SKY:WallpaperPolicy.BACKDROP_THEME),"derived Latar "+p);
            check(WallpaperPolicy.backdrop(9,false,p)==WallpaperPolicy.backdrop(-1,false,p)&&WallpaperPolicy.backdrop(-5,true,p)==WallpaperPolicy.BACKDROP_PHOTO,"unknown Latar "+p);
            for(int mode=0;mode<3;mode++)check(WallpaperPolicy.backdrop(mode,true,p)==mode&&WallpaperPolicy.backdrop(mode,false,p)==mode,"saved Latar "+mode+" on "+p);
        }
        // The palettes that existed before: only Kosmos had decorations and the sky, and a picked photo always won.
        for(int p=LauncherPalette.MIDNIGHT;p<=LauncherPalette.KOSMOS;p++){
            check((Decor.resolve(-1,p)==Decor.COSMIC)==(p==LauncherPalette.KOSMOS),"decorations as before on "+p);
            check((WallpaperPolicy.backdrop(-1,false,p)==WallpaperPolicy.BACKDROP_SKY)==(p==LauncherPalette.KOSMOS),"sky as before on "+p);
        }
        int photo=WallpaperPolicy.BACKDROP_PHOTO,sky=WallpaperPolicy.BACKDROP_SKY,theme=WallpaperPolicy.BACKDROP_THEME;
        // What each Latar shows: Foto saya's photo once loaded; until then, or without a photo, a space palette's sky.
        for(int p=0;p<palettes;p++){
            boolean space=LauncherPalette.cosmic(p);
            for(boolean loaded:new boolean[]{false,true}){
                check(WallpaperPolicy.shown(sky,loaded,p)==sky&&WallpaperPolicy.shown(theme,loaded,p)==theme,"Langit and Warna tema show themselves "+p);
                check(WallpaperPolicy.shown(photo,loaded,p)==(loaded?photo:space?sky:theme),"Foto saya shows "+(loaded?"its photo":"the derived look")+" on "+p);
            }
            // A restored or undone Foto saya without a photo file shows what the palette shows without a photo.
            check(WallpaperPolicy.shown(photo,false,p)==WallpaperPolicy.backdrop(-1,false,p),"Foto saya without a photo on "+p);
        }
        // Transparency: Home over any image; the Drawer over the sky, or the photo with Tampilkan di Drawer.
        for(int shown:new int[]{theme,sky,photo})for(boolean drawer:new boolean[]{false,true})for(boolean inDrawer:new boolean[]{false,true})
            check(WallpaperPolicy.throughLayers(shown,drawer,inDrawer)==(shown!=theme&&(!drawer||shown==sky||inDrawer)),"layers over "+shown+" drawer "+drawer+" in drawer "+inDrawer);
        // Upgrade: without backdrop_mode, palettes 0 to 4 show what phase 4 showed at every moment, a photo still decoding
        // included: the photo once loaded, else the Kosmos sky; Home over either, the Drawer over the sky or with the option.
        for(int p=LauncherPalette.MIDNIGHT;p<=LauncherPalette.KOSMOS;p++)for(boolean saved:new boolean[]{false,true})for(boolean loaded:new boolean[]{false,true}){
            if(loaded&&!saved)continue;
            int old=loaded?photo:p==LauncherPalette.KOSMOS?sky:theme,now=WallpaperPolicy.shown(WallpaperPolicy.backdrop(-1,saved,p),loaded,p);
            check(now==old,"backdrop as in phase 4 on "+p+" photo saved "+saved+" loaded "+loaded);
            for(boolean drawer:new boolean[]{false,true})for(boolean inDrawer:new boolean[]{false,true})
                check(WallpaperPolicy.throughLayers(now,drawer,inDrawer)==(old!=theme&&(!drawer||inDrawer||!loaded)),"transparency as in phase 4 on "+p+" drawer "+drawer);
        }
        check(MotionStyle.sanitize(-1)==MotionStyle.STANDARD,"Gaya gerak absent is Standar");
        check(ClockStyle.resolve(-1,false,LauncherPalette.cosmic(LauncherPalette.KOSMOS))==ClockStyle.ORBIT&&ClockStyle.resolve(-1,true,LauncherPalette.cosmic(LauncherPalette.MONO))==ClockStyle.DOTS&&ClockStyle.resolve(-1,false,LauncherPalette.cosmic(LauncherPalette.MIDNIGHT))==ClockStyle.CLASSIC,"clock without a saved choice as before");

        // Every decoration reads Hiasan, never the palette; the old Kosmos note is gone.
        try(java.util.stream.Stream<Path> all=Files.walk(Paths.get("app/src/main/java"))){
            for(Path path:(Iterable<Path>)all.filter(p->p.toString().endsWith(".java"))::iterator){
                String code=read(path.toString()),file=path.getFileName().toString();
                check(!code.contains("kosmos()"),file+": a theme check instead of Hiasan");
                check(!code.contains("themeMode==LauncherPalette.KOSMOS")&&!code.contains("themeMode!=LauncherPalette.KOSMOS"),file+": compares the palette with Kosmos");
                check(!code.contains("Tema Kosmos memakai latar bintang bawaan"),file+": old Kosmos note");
            }
        }
        String main=read("app/src/main/java/id/dot/launcher/MainActivity.java"),home=read("app/src/main/java/id/dot/launcher/HomeScreen.java");
        check(main.contains("savedBackdrop=prefs.getInt(\"backdrop_mode\",-1)")&&main.contains("savedDecor=prefs.getInt(\"decor\",-1)")&&main.contains("motionStyle=MotionStyle.sanitize(prefs.getInt(\"motion_style\",-1))"),"absent prefs are read as absent");
        check(home.contains("LauncherPalette.cosmic(activity.themeMode)"),"the clock default passes the cosmic palette");
        String walls=read("app/src/main/java/id/dot/launcher/Wallpapers.java");
        check(walls.contains("WallpaperPolicy.shown(activity.backdropMode(),activity.wallpaperBitmap!=null,activity.themeMode)")&&walls.contains("WallpaperPolicy.throughLayers(shown(),isDrawer,activity.wallpaperInDrawer)"),"the backdrop and the transparency follow WallpaperPolicy");
        System.out.println("LookDefaults: "+n+" checks passed");
    }
}
