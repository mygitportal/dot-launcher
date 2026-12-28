package id.dot.launcher;

/** Which preferences go into a backup file and the type each must have. Everything else is ignored. */
final class BackupRules {
    static final String FORMAT="dot-launcher-backup";
    static final int VERSION=1,MAX_BYTES=256*1024;
    private static final String BOOLEANS=" extra_saver show_clock drawer_labels record_history labels show_shortcuts show_recents mono_icons reduce_motion home_search drawer_search fav_initialized dock_labels dock_left dock_secondary smooth_motion alternate_theme wallpaper_drawer dock_glass clock_glass parallax haptics show_dual_apps notification_swipe ";
    private static final String INTEGERS=" drawer_icon_mode theme_mode drawer_access drawer_tabs selected_category columns dock_count widget_height clock_style wallpaper_dim dock_transparency home_layout decor backdrop_mode motion_style ";
    private static final String STRINGS=" category_overrides favorites recent hidden dock_swipe_actions dock_slots dock_folders icon_pack drawer_folders home_grid photo_palette ";
    static final int MAX_DEPTH=8;
    /** Opening bracket a stored JSON setting must start with, or 0 for plain text such as a package name. */
    static char shape(String key){
        if("category_overrides".equals(key)||"dock_folders".equals(key)||"dock_swipe_actions".equals(key))return '{';
        return "favorites".equals(key)||"recent".equals(key)||"hidden".equals(key)||"dock_slots".equals(key)||"drawer_folders".equals(key)?'[':0;
    }
    /** Android's JSON parser recurses, so nesting is bounded before any text reaches it. */
    static boolean shallow(String json){
        if(json==null||json.length()>MAX_BYTES)return false;
        int depth=0;boolean quoted=false;char quote=0;
        for(int i=0;i<json.length();i++){
            char c=json.charAt(i);
            if(quoted){if(c=='\\')i++;else if(c==quote)quoted=false;}
            else if(c=='"'||c=='\''){quoted=true;quote=c;}
            else if(c=='['||c=='{'){if(++depth>MAX_DEPTH)return false;}
            else if(c==']'||c=='}')depth--;
            else if(c=='/'||c=='#')return false;
        }
        return !quoted;
    }
    /**
     * A text setting that is not JSON but must still read back: the grid Home has to parse, and Dari foto's palette must
     * be seven opaque colours that meet every contrast rule (WallpaperColors.legible).
     */
    static boolean readable(String key,String value){
        if("home_grid".equals(key))return HomeGrid.parse(value)!=null;
        if("photo_palette".equals(key))return WallpaperColors.legible(LauncherPalette.parse(value));
        return true;
    }
    /**
     * The value a restore writes for a text setting; null when it is unusable. Widget ids belong to the device and the
     * moment of the backup, and widgets are not backed up, so the grid Home comes back without its widgets.
     */
    static String restoreValue(String key,String value){
        if(!"home_grid".equals(key))return value;
        HomeGrid grid=HomeGrid.parse(value);
        if(grid==null)return null;
        for(HomeGrid.Item item:grid.items())if(item.kind==HomeGrid.WIDGET)grid.remove(item);
        grid.dropEmptyPages();
        return grid.serialize();
    }
    /**
     * The look keys a restore removes: those of the seven a theme pack sets (ThemePacks.KEYS) that the file does not
     * contain. For them absent means derived, so removing them brings back the look the backup was made with. Any other
     * key the file lacks keeps its current value.
     */
    static java.util.List<String> lookKeysToRemove(java.util.Set<String> inFile){
        java.util.ArrayList<String> absent=new java.util.ArrayList<>();
        for(String key:ThemePacks.KEYS)if(!inFile.contains(key))absent.add(key);
        return absent;
    }
    /**
     * Whether a restore writes the file's photo_palette: only when the file's theme_mode is Dari foto. The photo is never in
     * a backup, so with another palette the file's colours would describe a photo that is not on this phone; the current
     * photo palette stays.
     */
    static boolean restoresPhotoPalette(Object fileThemeMode){return fileThemeMode instanceof Integer&&(Integer)fileThemeMode==LauncherPalette.PHOTO;}
    /** 'b', 'i' or 's'; 0 for keys that must not be exported or restored. */
    static char type(String key){
        if(key==null||key.isEmpty()||key.indexOf(' ')>=0)return 0;
        String k=" "+key+" ";
        return BOOLEANS.contains(k)?'b':INTEGERS.contains(k)?'i':STRINGS.contains(k)?'s':0;
    }
}
