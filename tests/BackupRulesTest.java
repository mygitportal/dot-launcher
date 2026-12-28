package id.dot.launcher;

public final class BackupRulesTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        check(BackupRules.type("favorites")=='s'&&BackupRules.type("columns")=='i'&&BackupRules.type("show_clock")=='b',"types");
        for(String key:new String[]{"widget_id","pending_widget","reset_epoch","last_error","frame_report","idle_report","pack_undo","unknown","","a b",null})check(BackupRules.type(key)==0,"excluded "+key);
        for(String key:new String[]{"decor","backdrop_mode","motion_style"})check(BackupRules.type(key)=='i',"look setting backed up as an int: "+key);
        check(BackupRules.type("photo_palette")=='s'&&BackupRules.shape("photo_palette")==0,"Dari foto's palette backed up as text");
        check(BackupRules.shallow("{\"a\":[1,{\"b\":2}]}"),"normal nesting");
        StringBuilder deep=new StringBuilder();for(int i=0;i<5000;i++)deep.append('[');check(!BackupRules.shallow(deep.toString()),"deep nesting rejected");
        check(BackupRules.shallow("[\"[[[[[[[[[[[[\"]"),"brackets inside text ignored");
        check(BackupRules.shallow("['[[[[[[[[[[[[']"),"single quoted text ignored");
        check(!BackupRules.shallow("/*\"*/[[[[[[[[[[[[")&&!BackupRules.shallow(null)&&!BackupRules.shallow("[\"open"),"comments and broken text rejected");
        check(BackupRules.shape("favorites")=='['&&BackupRules.shape("dock_folders")=='{'&&BackupRules.shape("icon_pack")==0,"shapes");
        homeGrid();
        restoreLook();
        oldSearchKeys();
        System.out.println("BackupRules: "+n+" checks passed");
    }

    /** writeBackup: every backed-up pref. */
    private static java.util.Map<String,Object> backup(java.util.Map<String,Object> prefs){
        java.util.Map<String,Object> file=new java.util.HashMap<>();
        for(java.util.Map.Entry<String,Object> e:prefs.entrySet())if(BackupRules.type(e.getKey())!=0)file.put(e.getKey(),e.getValue());
        return file;
    }
    /** validBackup: a known key needs its type (the text checks aside); unknown keys are skipped; one known key at least. */
    private static boolean valid(java.util.Map<String,Object> file){
        int known=0;
        for(java.util.Map.Entry<String,Object> e:file.entrySet()){
            char type=BackupRules.type(e.getKey());Object value=e.getValue();
            if(type==0)continue;
            if(type=='b'?!(value instanceof Boolean):type=='i'?!(value instanceof Integer):!(value instanceof String))return false;
            known++;
        }
        return known>0;
    }
    /** restoreBackup: the file's known values (photo_palette only with Dari foto), the look keys it lacks removed, the undo snapshot dropped. */
    private static void restore(java.util.Map<String,Object> prefs,java.util.Map<String,Object> file){
        boolean palette=BackupRules.restoresPhotoPalette(file.get("theme_mode"));
        for(java.util.Map.Entry<String,Object> e:file.entrySet())if(BackupRules.type(e.getKey())!=0&&(palette||!e.getKey().equals("photo_palette")))prefs.put(e.getKey(),e.getValue());
        for(String key:BackupRules.lookKeysToRemove(file.keySet()))prefs.remove(key);
        prefs.remove("pack_undo");
    }
    /** ThemePackSettings.apply: the seven values and a snapshot. */
    private static void applyPack(java.util.Map<String,Object> prefs,ThemePacks.Pack pack){
        Object[] before=new Object[ThemePacks.KEYS.length],values=pack.values();
        for(int i=0;i<before.length;i++)before[i]=prefs.get(ThemePacks.KEYS[i]);
        prefs.put("pack_undo",ThemePacks.undoText(pack,before));
        for(int i=0;i<values.length;i++)prefs.put(ThemePacks.KEYS[i],values[i]);
    }
    private static int number(java.util.Map<String,Object> prefs,String key,int absent){Object v=prefs.get(key);return v instanceof Integer?(Integer)v:absent;}
    /** The look in effect, as MainActivity.readLook and the derived defaults resolve it: KEYS order, glass as 0 or 1. */
    private static int[] look(java.util.Map<String,Object> prefs,boolean photoSaved){
        int palette=LauncherPalette.migrate(number(prefs,"theme_mode",-1),Boolean.TRUE.equals(prefs.get("alternate_theme")));
        return new int[]{palette,ClockStyle.resolve(number(prefs,"clock_style",-1),palette==LauncherPalette.MONO,LauncherPalette.cosmic(palette)),
            WallpaperPolicy.backdrop(number(prefs,"backdrop_mode",-1),photoSaved,palette),Decor.resolve(number(prefs,"decor",-1),palette),
            Boolean.TRUE.equals(prefs.get("dock_glass"))?1:0,Math.max(0,Math.min(100,number(prefs,"dock_transparency",0))),MotionStyle.sanitize(number(prefs,"motion_style",-1))};
    }
    /** A restore brings back the backed-up look: a look key the file lacks was derived then, so it is removed. */
    private static void restoreLook(){
        java.util.List<String> all=java.util.Arrays.asList(ThemePacks.KEYS);
        check(BackupRules.lookKeysToRemove(new java.util.HashSet<String>()).equals(all),"a file without look keys resets all seven");
        check(BackupRules.lookKeysToRemove(new java.util.HashSet<>(all)).isEmpty(),"a file with all seven removes none");
        java.util.Set<String> phase4=new java.util.HashSet<>(java.util.Arrays.asList("theme_mode","clock_style","dock_glass","dock_transparency","favorites","columns","show_clock"));
        check(BackupRules.lookKeysToRemove(phase4).equals(java.util.Arrays.asList("backdrop_mode","decor","motion_style")),"a phase 4 backup resets the three new keys");
        for(String key:all)check(BackupRules.type(key)!=0,"every look key is backed up: "+key);

        // The default Midnight look (no look pref at all), a backup, the Kosmos pack, a restore: Midnight again, no undo.
        java.util.Map<String,Object> prefs=new java.util.HashMap<>();prefs.put("favorites","[]");prefs.put("show_clock",true);
        java.util.Map<String,Object> file=backup(prefs);int[] before=look(prefs,false);
        applyPack(prefs,ThemePacks.byId("kosmos"));
        check(!java.util.Arrays.equals(look(prefs,false),before),"the pack changed the look");
        prefs.put("show_clock",false);
        restore(prefs,file);
        check(java.util.Arrays.equals(look(prefs,false),before)&&!prefs.containsKey("pack_undo"),"the default Midnight look comes back, the undo goes");
        check(ThemePacks.match(before[0],before[1],before[2],before[3],before[4]==1,before[5],before[6])==ThemePacks.byId("midnight"),"which is the Midnight pack");
        check(Boolean.TRUE.equals(prefs.get("show_clock")),"keys in the file are restored");
        // A phase 4 Kosmos user with a glass Dock and a photo: theme, glass and transparency saved, the rest derived.
        prefs=new java.util.HashMap<>();prefs.put("theme_mode",LauncherPalette.KOSMOS);prefs.put("dock_glass",true);prefs.put("dock_transparency",55);prefs.put("labels",false);
        file=backup(prefs);before=look(prefs,true);
        applyPack(prefs,ThemePacks.byId("mars"));prefs.put("columns",5);
        restore(prefs,file);
        check(java.util.Arrays.equals(look(prefs,true),before),"the phase 4 Kosmos look comes back, Foto saya derived from the photo");
        check(before[2]==WallpaperPolicy.BACKDROP_PHOTO&&before[3]==Decor.COSMIC&&before[6]==MotionStyle.STANDARD,"with its derived Latar, Hiasan and Gaya gerak");
        check(Integer.valueOf(5).equals(prefs.get("columns")),"a key the file lacks that is not a look key keeps its value");
        // A backup made after a pack carries all seven: restoring it over another pack gives that pack back.
        prefs=new java.util.HashMap<>();applyPack(prefs,ThemePacks.byId("nebula"));
        file=backup(prefs);check(!file.containsKey("pack_undo"),"the snapshot is not backed up");
        applyPack(prefs,ThemePacks.byId("mono"));restore(prefs,file);
        int[] nebula=look(prefs,false);
        check(ThemePacks.match(nebula[0],nebula[1],nebula[2],nebula[3],nebula[4]==1,nebula[5],nebula[6])==ThemePacks.byId("nebula"),"the backed-up pack comes back");
        // Dari foto: its palette goes into the file and comes back with it; a file without one keeps the current palette,
        // as the photo itself is never in a backup. A palette that is not seven opaque readable colours rejects the file.
        String mine=LauncherPalette.format(WallpaperColors.palette(0xFF3D7BE0)),other=LauncherPalette.format(WallpaperColors.palette(0xFFF08A3C));
        prefs=new java.util.HashMap<>();prefs.put("theme_mode",LauncherPalette.PHOTO);prefs.put("photo_palette",mine);
        file=backup(prefs);
        check(mine.equals(file.get("photo_palette"))&&BackupRules.readable("photo_palette",mine),"the palette is in the file and reads back");
        prefs.put("photo_palette",other);applyPack(prefs,ThemePacks.byId("kosmos"));restore(prefs,file);
        check(mine.equals(prefs.get("photo_palette"))&&look(prefs,true)[0]==LauncherPalette.PHOTO,"restored with Dari foto and its palette");
        java.util.Map<String,Object> older=new java.util.HashMap<>();older.put("theme_mode",LauncherPalette.FOREST);
        restore(prefs,older);
        check(mine.equals(prefs.get("photo_palette"))&&look(prefs,true)[0]==LauncherPalette.FOREST,"a file without a palette keeps the current one");
        for(String bad:new String[]{"","#FF10131C",mine.replace("#FF","#7F"),mine+",#FFFFFFFF","not a palette"})check(!BackupRules.readable("photo_palette",bad),"a file with this palette is rejected: "+bad);
        // Backed up on photo A with Kosmos, then photo B picked: the file's palette is A's and does not come back over B's.
        prefs=new java.util.HashMap<>();prefs.put("theme_mode",LauncherPalette.KOSMOS);prefs.put("photo_palette",mine);
        file=backup(prefs);check(mine.equals(file.get("photo_palette")),"the palette is backed up with any theme");
        prefs.put("photo_palette",other);restore(prefs,file);
        check(other.equals(prefs.get("photo_palette"))&&look(prefs,true)[0]==LauncherPalette.KOSMOS,"a file on another palette keeps the current photo palette");
        check(BackupRules.restoresPhotoPalette(LauncherPalette.PHOTO)&&!BackupRules.restoresPhotoPalette(LauncherPalette.KOSMOS)&&!BackupRules.restoresPhotoPalette(null)&&!BackupRules.restoresPhotoPalette("7")&&!BackupRules.restoresPhotoPalette(-1),"only an int Dari foto restores the palette");
        try{
            String code=LangTest.plain(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/id/dot/launcher/BackupFiles.java")),java.nio.charset.StandardCharsets.UTF_8));
            check(code.contains("boolean palette=BackupRules.restoresPhotoPalette(values.opt(\"theme_mode\"));")&&code.contains("if(PhotoPalette.PREF.equals(key)&&!palette)continue;"),"restoreBackup applies the rule");
        }catch(java.io.IOException e){throw new AssertionError("BackupFiles.java unreadable: "+e);}
    }

    /**
     * The Drawer search keeps no searches: Simpan riwayat pencarian (record_searches) is no longer backed up, and the
     * search history (search_history) never was. A 4.0 beta file that holds them still restores; they are skipped like
     * any key Dot does not know, and the startup cleanup removes them from the preferences.
     */
    private static void oldSearchKeys(){
        for(String key:new String[]{"record_searches","search_history"})check(BackupRules.type(key)==0,"not backed up: "+key);
        check(BackupRules.type("record_history")=='b'&&BackupRules.type("recent")=='s',"Catat aplikasi yang dibuka and the recent apps still are");
        java.util.Map<String,Object> prefs=new java.util.HashMap<>();prefs.put("record_history",true);prefs.put("columns",4);
        check(backup(prefs).keySet().equals(new java.util.HashSet<>(java.util.Arrays.asList("record_history","columns"))),"a new backup has neither");
        java.util.Map<String,Object> old=new java.util.HashMap<>();
        old.put("record_history",false);old.put("record_searches",false);old.put("search_history","[{\"q\":\"wa\"}]");old.put("recent","[\"com.a/.A\"]");old.put("columns",5);
        check(valid(old),"an old file with record_searches and search_history is a valid backup");
        old.put("record_searches","not a boolean");
        check(valid(old),"whatever their type: they are not checked");
        restore(prefs,old);
        check(!prefs.containsKey("record_searches")&&!prefs.containsKey("search_history"),"neither is restored");
        check(Boolean.FALSE.equals(prefs.get("record_history"))&&"[\"com.a/.A\"]".equals(prefs.get("recent"))&&Integer.valueOf(5).equals(prefs.get("columns")),"the rest of the file is");
        java.util.Map<String,Object> only=new java.util.HashMap<>();only.put("record_searches",true);
        check(!valid(only),"a file with nothing Dot knows is still rejected");
        try{
            String files=LangTest.plain(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/id/dot/launcher/BackupFiles.java")),java.nio.charset.StandardCharsets.UTF_8));
            check(files.contains("char type=BackupRules.type(key);\n            if(type==0)continue;")&&files.contains("known++;")&&files.contains("return known>0;"),"validBackup skips unknown keys");
            check(files.contains("if(type=='b')editor.putBoolean(key,(Boolean)value);\n            else if(type=='i')editor.putInt(key,(Integer)value);\n            else if(type=='s'){"),"restoreBackup writes known keys only");
            String main=LangTest.plain(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/id/dot/launcher/MainActivity.java")),java.nio.charset.StandardCharsets.UTF_8));
            check(main.contains("if(prefs.contains(\"search_history\")||prefs.contains(\"record_searches\"))prefs.edit().remove(\"search_history\").remove(\"record_searches\").apply();"),"the startup cleanup removes both, and writes nothing when they are absent");
        }catch(java.io.IOException e){throw new AssertionError("sources unreadable: "+e);}
    }

    /** The grid Home is backed up as text that must parse; a restore brings it back without widgets. */
    private static void homeGrid(){
        check(BackupRules.type("home_layout")=='i'&&BackupRules.type("home_grid")=='s'&&BackupRules.shape("home_grid")==0,"grid settings are backed up");
        HomeGrid g=new HomeGrid(5,6);g.addPage();g.addPage();
        g.place(HomeGrid.clock(5,2),0,0,0);g.place(HomeGrid.widget(41,5,2),0,0,2);g.place(HomeGrid.app("com.a/.A"),0,0,4);
        g.place(HomeGrid.widget(42,4,4),1,0,0);
        g.place(HomeGrid.folder("home:1","Kerja",java.util.Arrays.asList("com.b/.B","com.c/.C")),2,1,1);g.place(HomeGrid.recents(5,1),2,0,5);
        String text=g.serialize();
        check(BackupRules.readable("home_grid",text)&&BackupRules.readable("favorites","[]")&&BackupRules.readable("icon_pack","x"),"readable values");
        for(String bad:new String[]{"","garbage","dot-home 2 4 6 1","[]"})check(!BackupRules.readable("home_grid",bad),"unreadable grid rejected: "+bad);
        String restored=BackupRules.restoreValue("home_grid",text);HomeGrid back=HomeGrid.parse(restored);
        check(back!=null&&back.columns()==5&&back.rows()==6,"restored grid keeps its size");
        boolean widgets=false;for(HomeGrid.Item i:back.items())widgets|=i.kind==HomeGrid.WIDGET;
        check(!widgets&&back.items().size()==4,"widgets stripped, everything else kept");
        check(back.pages()==2&&back.block(HomeGrid.CLOCK)!=null&&back.find("com.a/.A").page()==0&&back.find("com.c/.C").page()==1&&back.block(HomeGrid.RECENTS).page()==1,"a page left empty by its widget goes, later pages move up");
        check(back.cellAt(0,0,2)==null&&back.cellAt(0,0,0).kind==HomeGrid.CLOCK,"widget cells are free again");
        check(BackupRules.restoreValue("home_grid","nonsense")==null&&BackupRules.restoreValue("favorites","[\"a\"]").equals("[\"a\"]"),"other text passes through");
        check(BackupRules.restoreValue("home_grid",restored).equals(restored),"restoring twice changes nothing");
        n+=HomeGridTest.valid(back,"restored grid");
    }
}
