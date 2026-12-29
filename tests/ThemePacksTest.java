package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Paket tema: the table, matching with derived defaults, the summary line and the undo snapshot. Run from the repository root. */
public final class ThemePacksTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    private static ThemePacks.Pack match(Object[] v){return ThemePacks.match((Integer)v[0],(Integer)v[1],(Integer)v[2],(Integer)v[3],(Boolean)v[4],(Integer)v[5],(Integer)v[6]);}
    private static void row(String id,String name,int palette,int clock,int backdrop,int decor,boolean glass,int transparency,int motion){
        ThemePacks.Pack p=ThemePacks.byId(id);
        check(p!=null&&p.name.equals(name),"pack "+id+" is "+name);
        check(p.palette==palette&&p.clock==clock&&p.backdrop==backdrop&&p.decor==decor&&p.glass==glass&&p.transparency==transparency&&p.motion==motion,"values of "+id);
        check(p.description!=null&&!p.description.trim().isEmpty()&&p.description.indexOf('\n')<0,"one-line description of "+id);
    }
    private static int number(Map<String,Object> prefs,String key,int absent){Object v=prefs.get(key);return v instanceof Integer?(Integer)v:absent;}
    /** The look in effect from raw prefs without a photo, as MainActivity.readLook and the derived defaults resolve it. */
    private static int[] look(Map<String,Object> prefs){
        int palette=LauncherPalette.migrate(number(prefs,"theme_mode",-1),false);
        return new int[]{palette,ClockStyle.resolve(number(prefs,"clock_style",-1),palette==LauncherPalette.MONO,LauncherPalette.cosmic(palette)),
            WallpaperPolicy.backdrop(number(prefs,"backdrop_mode",-1),false,palette),Decor.resolve(number(prefs,"decor",-1),palette),
            Boolean.TRUE.equals(prefs.get("dock_glass"))?1:0,Math.max(0,Math.min(100,number(prefs,"dock_transparency",0))),MotionStyle.sanitize(number(prefs,"motion_style",-1))};
    }
    private static ThemePacks.Pack active(Map<String,Object> prefs){int[] v=look(prefs);return ThemePacks.match(v[0],v[1],v[2],v[3],v[4]==1,v[5],v[6]);}
    /** ThemePackSettings.apply on a map of raw prefs. */
    private static void applyPack(Map<String,Object> prefs,ThemePacks.Pack pack){
        Object[] before=new Object[ThemePacks.KEYS.length],values=pack.values();
        for(int i=0;i<before.length;i++)before[i]=prefs.get(ThemePacks.KEYS[i]);
        prefs.put("pack_undo",ThemePacks.undoAfterApply(pack,active(prefs),(String)prefs.get("pack_undo"),before));
        for(int i=0;i<values.length;i++)prefs.put(ThemePacks.KEYS[i],values[i]);
    }
    /** ThemePackSettings.undo on a map of raw prefs. */
    private static void undo(Map<String,Object> prefs){
        ThemePacks.Undo snapshot=ThemePacks.parseUndo((String)prefs.remove("pack_undo"));
        check(snapshot!=null,"a snapshot to undo");
        for(int i=0;i<ThemePacks.KEYS.length;i++){if(snapshot.values[i]==null)prefs.remove(ThemePacks.KEYS[i]);else prefs.put(ThemePacks.KEYS[i],snapshot.values[i]);}
    }
    public static void main(String[] args)throws Exception{
        int sky=WallpaperPolicy.BACKDROP_SKY,theme=WallpaperPolicy.BACKDROP_THEME,cosmic=Decor.COSMIC,plain=Decor.PLAIN;
        // The table, in order.
        check(ThemePacks.PACKS.length==10,"ten packs");
        String[] ids={"kosmos","nebula","mars","blackhole","sun","earth","midnight","forest","mono","amoled"};
        for(int i=0;i<ids.length;i++)check(ThemePacks.PACKS[i].id.equals(ids[i]),"order "+i);
        row("kosmos","Kosmos",LauncherPalette.KOSMOS,ClockStyle.ORBIT,sky,cosmic,true,55,MotionStyle.SOFT);
        row("nebula","Nebula",LauncherPalette.NEBULA,ClockStyle.MOON,sky,cosmic,true,50,MotionStyle.SOFT);
        row("mars","Mars",LauncherPalette.MARS,ClockStyle.BOLD,sky,cosmic,true,40,MotionStyle.FAST);
        row("blackhole","Black Hole",LauncherPalette.BLACK_HOLE,ClockStyle.CENTER,sky,cosmic,true,45,MotionStyle.SOFT);
        row("sun","Sun",LauncherPalette.SUN,ClockStyle.ANALOG,sky,cosmic,true,35,MotionStyle.STANDARD);
        row("earth","Earth",LauncherPalette.EARTH,ClockStyle.STACKED,sky,cosmic,true,50,MotionStyle.SOFT);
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
        check(ThemePacks.changes(ThemePacks.byId("blackhole")).equals("Warna Black Hole · Jam Tengah tipis · Latar langit · Dock kaca · Hiasan kosmik · Gerak lembut"),"Black Hole summary: "+ThemePacks.changes(ThemePacks.byId("blackhole")));
        check(ThemePacks.changes(ThemePacks.byId("sun")).equals("Warna Sun · Jam Analog · Latar langit · Dock kaca · Hiasan kosmik · Gerak standar"),"Sun summary: "+ThemePacks.changes(ThemePacks.byId("sun")));
        check(ThemePacks.changes(ThemePacks.byId("earth")).equals("Warna Earth · Jam Bertumpuk · Latar langit · Dock kaca · Hiasan kosmik · Gerak lembut"),"Earth summary: "+ThemePacks.changes(ThemePacks.byId("earth")));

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

        // Undo keeps the user's own look: a new snapshot only from a look that is no pack, or when there is none.
        ThemePacks.Pack nebula=ThemePacks.byId("nebula"),mars=ThemePacks.byId("mars"),midnight=ThemePacks.byId("midnight");
        String own=ThemePacks.undoText(kosmos,before);
        check(ThemePacks.undoAfterApply(nebula,null,null,all).equals(ThemePacks.undoText(nebula,all)),"Kustom, no snapshot: new");
        check(ThemePacks.undoAfterApply(nebula,null,own,all).equals(ThemePacks.undoText(nebula,all)),"Kustom with a snapshot: new, the look now is the user's");
        check(ThemePacks.undoAfterApply(nebula,midnight,null,none).equals(ThemePacks.undoText(nebula,none)),"a pack look, no snapshot: new");
        check(ThemePacks.undoAfterApply(nebula,kosmos,own,all)==own,"a pack look with a snapshot: kept");
        check(ThemePacks.undoAfterApply(nebula,kosmos,"garbage",all).equals(ThemePacks.undoText(nebula,all)),"an unreadable snapshot is replaced");
        // Trying packs in a row and undoing returns to the look from before the first one.
        Map<String,Object> prefs=new HashMap<>();
        applyPack(prefs,kosmos);applyPack(prefs,nebula);applyPack(prefs,mars);
        undo(prefs);
        check(active(prefs)==midnight&&!prefs.containsKey("pack_undo"),"default Midnight, three packs, undo: Midnight");
        for(String key:ThemePacks.KEYS)check(!prefs.containsKey(key),"back to the derived "+key);
        prefs.put("theme_mode",LauncherPalette.FOREST);prefs.put("clock_style",ClockStyle.STACKED);
        int[] mine=look(prefs);
        applyPack(prefs,kosmos);applyPack(prefs,midnight);undo(prefs);
        check(java.util.Arrays.equals(look(prefs),mine)&&prefs.get("clock_style").equals(ClockStyle.STACKED),"a custom look survives two packs");
        // A look changed after a pack is the user's own again: the next pack snapshots it.
        applyPack(prefs,kosmos);prefs.put("clock_style",ClockStyle.ANALOG);int[] tuned=look(prefs);
        check(active(prefs)==null,"a pack with its clock changed is Kustom");
        applyPack(prefs,nebula);undo(prefs);
        check(java.util.Arrays.equals(look(prefs),tuned),"undo returns to the tuned look, not to the pack or the older one");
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
        check(ui.contains("\"Foto wallpaper Anda tidak dihapus.\"")&&ui.contains("\"Kustom · tidak sama persis dengan paket mana pun\"")&&!ui.contains("sudah diubah")&&ui.contains("settingRow(group,\"Kembalikan tampilan sebelumnya\",")&&ui.contains("\", dipakai\""),"sheet and card texts");
        check(ui.contains("ThemePacks.undoAfterApply(pack,active(),kept instanceof String?(String)kept:null,before)"),"apply keeps a snapshot of the user's own look");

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
        check(page.indexOf("if(mode==WallpaperPolicy.BACKDROP_PHOTO){")<page.indexOf("\"Kegelapan\"+\" \"")&&page.indexOf("\"Kegelapan\"+\" \"")<page.indexOf("}else{"),"photo controls only for Foto saya");
        check(settings.contains("if(mode==WallpaperPolicy.BACKDROP_PHOTO&&!activity.photoSaved){activity.wallpapers.pickWallpaper();return;}"),"Foto saya without a photo opens the picker");
        check(settings.contains("Lang.f(\"Paket %s\",pack.name):activity.themeMode==LauncherPalette.PHOTO?\"Warna dari foto\":Lang.f(\"Tema %s\",Lang.t(LauncherPalette.NAMES["),"banner names the pack, the photo colours or the palette");

        // PackPreview: everything is prepared before draw; draw and its helpers allocate nothing.
        String preview=read("app/src/main/java/id/dot/launcher/PackPreview.java");
        int d=preview.indexOf("@Override public void draw(Canvas c){"),e=preview.indexOf("@Override public void setAlpha");
        check(d>0&&e>d,"draw found");
        String draw=preview.substring(d,e);
        check(!draw.contains("new ")&&!draw.contains("String.")&&!draw.contains("Calendar")&&!draw.contains("+\"")&&!draw.contains("\"+"),"no allocations in draw");
        // Finding 15: no sky is painted on the main thread. onBoundsChange only places the stand-in glows; the small sky
        // is painted on the loader at the sheet's size, kept per pack for the Settings visit and handed over with setSky.
        int bounds=preview.indexOf("@Override protected void onBoundsChange(Rect b){"),boundsEnd=preview.indexOf("\n    }",bounds);
        check(bounds>0&&!preview.substring(bounds,boundsEnd).contains("SpaceBackdrop")&&!preview.substring(bounds,boundsEnd).contains("paintSky"),"onBoundsChange paints no sky");
        check(!preview.contains("static final java.util.HashMap")&&preview.contains("static Bitmap paintSky(ThemePacks.Pack pack,int width,int height,float density){"),"no static sky cache in the drawable");
        check(draw.contains("for(int i=0;i<glows.length;i++)c.drawCircle(glowAt[i*3],glowAt[i*3+1],glowAt[i*3+2],glowPaints[i]);"),"the surface and its glows until the sky is ready");
        check(preview.contains("glows=sky?SkyStyle.forPalette(look.palette).strongest(2):new SkyStyle.Glow[0];")&&preview.contains("sky=look.sky();"),"two glows of the look's sky, none for Warna tema packs");
        check(ui.contains("new PackPreview(Look.of(pack),density,hour24)"),"a pack card draws the pack's Look");
        int paint=ui.indexOf("private void paintSky(ThemePacks.Pack pack,float density){"),paintEnd=ui.indexOf("\n    }",paint);
        String painter=ui.substring(paint,paintEnd);
        check(paint>0&&painter.contains("activity.loader.execute(")&&painter.contains("PackPreview.paintSky(pack,width,height,density)")&&painter.contains("width=dp(SHEET_W),height=dp(SHEET_H)"),"painted on the loader at the sheet's size");
        check(painter.contains("if(asked!=visit||activity.isDestroyed())return;")&&painter.contains("skies.put(pack.id,made);"),"kept for the visit only");
        check(ui.contains("void release(){stopClock();previews.clear();skies.clear();painting.clear();visit++;rowScroll=-1;}"),"leaving Settings releases the skies");
        check(ui.split("new PackPreview\\(",-1).length==2&&ui.contains("View preview=preview(pack,density,hour24);")&&ui.contains("View preview=preview(pack,activity.getResources().getDisplayMetrics().density,"),"cards and the sheet share the previews and their skies");
        // Finding 11: one Runnable redraws the previews at each minute boundary while Tampilan shows.
        check(ui.contains("private void startClock(){activity.mainHandler.removeCallbacks(minuteTick);activity.mainHandler.postDelayed(minuteTick,ThemePacks.untilNextMinute(System.currentTimeMillis()));}"),"one tick, posted for the next minute");
        check(ui.contains("private void tick(){for(View v:previews)v.invalidate();startClock();}"),"the tick redraws every preview");
        String main=read("app/src/main/java/id/dot/launcher/MainActivity.java");
        check(main.contains("wallpapers.cancelDeferredRefresh();themePacks.stopClock();")&&main.contains("drawerScreen.prebuildDrawer();themePacks.resumeClock();"),"stopped on pause, resumed with Tampilan");
        check(settings.contains("private void renderSettingsPage(int page,int restoreY){\n        activity.themePacks.stopClock();"),"stopped when another page is drawn");
        for(long now:new long[]{0,1,59_999,60_000,123_456_789,1_766_838_000_000L,-1,-60_001}){
            long wait=ThemePacks.untilNextMinute(now),next=now+wait;
            check(wait>0&&wait<=60_020&&Math.floorMod(next,60_000L)==20,"next minute from "+now+": "+wait);
        }
        System.out.println("ThemePacks: "+n+" checks passed");
    }
}
