package id.dot.launcher;

/** Which preferences go into a backup file and the type each must have. Everything else is ignored. */
final class BackupRules {
    static final String FORMAT="dot-launcher-backup";
    static final int VERSION=1,MAX_BYTES=256*1024;
    private static final String BOOLEANS=" extra_saver show_clock drawer_labels record_history labels show_shortcuts show_recents mono_icons reduce_motion home_search drawer_search fav_initialized dock_labels dock_left dock_secondary smooth_motion alternate_theme wallpaper_drawer dock_glass clock_glass ";
    private static final String INTEGERS=" drawer_icon_mode theme_mode drawer_access drawer_tabs selected_category columns dock_count widget_height clock_style wallpaper_dim dock_transparency ";
    private static final String STRINGS=" category_overrides favorites recent hidden dock_swipe_actions dock_slots dock_folders icon_pack drawer_folders ";
    /** 'b', 'i' or 's'; 0 for keys that must not be exported or restored. */
    static char type(String key){
        if(key==null||key.isEmpty()||key.indexOf(' ')>=0)return 0;
        String k=" "+key+" ";
        return BOOLEANS.contains(k)?'b':INTEGERS.contains(k)?'i':STRINGS.contains(k)?'s':0;
    }
}
