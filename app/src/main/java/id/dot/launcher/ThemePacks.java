package id.dot.launcher;

import java.util.Locale;

/**
 * Paket tema: one tap sets a whole look. A pack writes exactly the seven prefs in KEYS and nothing else; the photo, its
 * dim, the icon pack, labels, layout, grid and clock glass stay as they are. Ids are stable strings. Applying saves an
 * undo snapshot of the seven raw prefs (pref pack_undo, never backed up). Pure, so the JVM tests pin it.
 */
final class ThemePacks {
    static final class Pack {
        /** name is a proper name, shown as it is; description is Indonesian, shown through Lang.t. */
        final String id,name,description;
        final int palette,clock,backdrop,decor,transparency,motion;final boolean glass;
        Pack(String id,String name,String description,int palette,int clock,int backdrop,int decor,boolean glass,int transparency,int motion){
            this.id=id;this.name=name;this.description=description;this.palette=palette;this.clock=clock;this.backdrop=backdrop;this.decor=decor;this.glass=glass;this.transparency=transparency;this.motion=motion;
        }
        /** The values it writes, in KEYS order: Integer, or Boolean for dock_glass. */
        Object[] values(){return new Object[]{palette,clock,backdrop,decor,glass,transparency,motion};}
    }
    /** The prefs a pack sets, in this order everywhere: values(), match() and the undo snapshot. */
    static final String[] KEYS={"theme_mode","clock_style","backdrop_mode","decor","dock_glass","dock_transparency","motion_style"};
    /** The key that holds a boolean; every other key holds an int. */
    static final int GLASS=4;
    static final Pack[] PACKS={
        new Pack("kosmos","Kosmos",Lang.key("Biru angkasa dengan orbit, planet kecil dan bintang."),LauncherPalette.KOSMOS,ClockStyle.ORBIT,WallpaperPolicy.BACKDROP_SKY,Decor.COSMIC,true,55,MotionStyle.SOFT),
        new Pack("nebula","Nebula",Lang.key("Awan ungu dan magenta, pita debu bintang dan fase bulan."),LauncherPalette.NEBULA,ClockStyle.MOON,WallpaperPolicy.BACKDROP_SKY,Decor.COSMIC,true,50,MotionStyle.SOFT),
        new Pack("mars","Mars",Lang.key("Hitam, putih dan abu-abu dengan cakrawala planet merah."),LauncherPalette.MARS,ClockStyle.BOLD,WallpaperPolicy.BACKDROP_SKY,Decor.COSMIC,true,40,MotionStyle.FAST),
        new Pack("blackhole","Black Hole",Lang.key("Hitam pekat dengan lubang hitam dan piringan cahaya keemasan."),LauncherPalette.BLACK_HOLE,ClockStyle.CENTER,WallpaperPolicy.BACKDROP_SKY,Decor.COSMIC,true,45,MotionStyle.SOFT),
        new Pack("sun","Sun",Lang.key("Cokelat hangat dan kuning cahaya dengan matahari besar bermahkota."),LauncherPalette.SUN,ClockStyle.ANALOG,WallpaperPolicy.BACKDROP_SKY,Decor.COSMIC,true,35,MotionStyle.STANDARD),
        new Pack("earth","Earth",Lang.key("Biru samudra dan hijau dengan cakrawala Bumi dan Bulan."),LauncherPalette.EARTH,ClockStyle.STACKED,WallpaperPolicy.BACKDROP_SKY,Decor.COSMIC,true,50,MotionStyle.SOFT),
        new Pack("midnight","Midnight",Lang.key("Biru malam yang tenang, tampilan awal Dot."),LauncherPalette.MIDNIGHT,ClockStyle.CLASSIC,WallpaperPolicy.BACKDROP_THEME,Decor.PLAIN,false,0,MotionStyle.STANDARD),
        new Pack("forest","Forest",Lang.key("Hijau hutan yang teduh di atas warna polos."),LauncherPalette.FOREST,ClockStyle.CLASSIC,WallpaperPolicy.BACKDROP_THEME,Decor.PLAIN,false,0,MotionStyle.STANDARD),
        new Pack("mono","Dot Mono",Lang.key("Monokrom ala Nothing dengan jam dot matrix."),LauncherPalette.MONO,ClockStyle.DOTS,WallpaperPolicy.BACKDROP_THEME,Decor.PLAIN,false,0,MotionStyle.FAST),
        new Pack("amoled","AMOLED",Lang.key("Hitam pekat untuk layar AMOLED."),LauncherPalette.AMOLED,ClockStyle.CLASSIC,WallpaperPolicy.BACKDROP_THEME,Decor.PLAIN,false,0,MotionStyle.STANDARD)
    };
    private ThemePacks(){}
    static Pack byId(String id){for(Pack p:PACKS)if(p.id.equals(id))return p;return null;}
    /** The pack whose seven values equal these effective ones (derived defaults applied), or null for Kustom. */
    static Pack match(int palette,int clock,int backdrop,int decor,boolean glass,int transparency,int motion){
        for(Pack p:PACKS)if(p.palette==palette&&p.clock==clock&&p.backdrop==backdrop&&p.decor==decor&&p.glass==glass&&p.transparency==transparency&&p.motion==motion)return p;
        return null;
    }
    /** What applying changes, e.g. "Warna Kosmos · Jam Orbit · Latar langit · Dock kaca · Hiasan kosmik · Gerak lembut", in the UI language. */
    static String changes(Pack p){
        String dock=p.glass?Lang.t("Dock kaca"):p.transparency>0?Lang.t("Dock transparan"):Lang.t("Dock solid");
        return Lang.f("Warna %s · Jam %s · Latar %s · %s · Hiasan %s · Gerak %s",LauncherPalette.NAMES[LauncherPalette.sanitize(p.palette)],Lang.t(ClockStyle.NAMES[p.clock]),
            lower(Lang.t(WallpaperPolicy.BACKDROP_NAMES[p.backdrop])),dock,lower(Lang.t(Decor.NAMES[p.decor])),lower(Lang.t(MotionStyle.NAMES[p.motion])));
    }
    /** A name inside the line: lower case in Indonesian (Latar langit); English puts it first and keeps its capital (Sky background). */
    private static String lower(String s){return Lang.english()?s:s.toLowerCase(Locale.ROOT);}
    /** The previews' clocks change when a minute starts: milliseconds from now until just after the next one does. */
    static long untilNextMinute(long now){return 60_000L-Math.floorMod(now,60_000L)+20;}

    /** The snapshot an undo restores: the pack it was taken for and the seven raw values, null where the pref was absent. */
    static final class Undo {
        final String id,name;final Object[] values;
        Undo(String id,String name,Object[] values){this.id=id;this.name=name;this.values=values;}
    }
    private static final String VERSION="1";
    /**
     * pack_undo text: "1|id|name|v0|...|v6", each value "-" when absent, "i" and the number for an int, "b1" or "b0" for
     * dock_glass. before[i] is the raw pref of KEYS[i]: an Integer, a Boolean or null.
     */
    static String undoText(Pack pack,Object[] before){
        StringBuilder b=new StringBuilder(VERSION).append('|').append(pack.id).append('|').append(pack.name.replace('|',' '));
        for(int i=0;i<KEYS.length;i++){
            Object v=before!=null&&i<before.length?before[i]:null;b.append('|');
            if(i==GLASS&&v instanceof Boolean)b.append((Boolean)v?"b1":"b0");
            else if(i!=GLASS&&v instanceof Integer)b.append('i').append((int)(Integer)v);
            else b.append('-');
        }
        return b.toString();
    }
    /**
     * The pack_undo text after applying pack. A new snapshot of before (the seven raw prefs now) is taken only when the
     * look in effect matches no pack (active null) or there is no readable snapshot; otherwise the kept one stays, so undo
     * brings back the user's own look, not a pack, which is one tap away anyway.
     */
    static String undoAfterApply(Pack pack,Pack active,String kept,Object[] before){
        return active!=null&&parseUndo(kept)!=null?kept:undoText(pack,before);
    }
    /** The snapshot in text, or null when it is missing or unreadable; then there is nothing to undo. */
    static Undo parseUndo(String text){
        if(text==null)return null;
        String[] parts=text.split("\\|",-1);
        if(parts.length!=3+KEYS.length||!VERSION.equals(parts[0])||parts[1].isEmpty()||parts[2].isEmpty())return null;
        Object[] values=new Object[KEYS.length];
        for(int i=0;i<KEYS.length;i++){
            String v=parts[3+i];
            if(v.equals("-"))continue;
            if(i==GLASS){if(v.equals("b1"))values[i]=Boolean.TRUE;else if(v.equals("b0"))values[i]=Boolean.FALSE;else return null;}
            else{
                if(v.length()<2||v.charAt(0)!='i')return null;
                try{values[i]=Integer.parseInt(v.substring(1));}catch(NumberFormatException e){return null;}
            }
        }
        return new Undo(parts[1],parts[2],values);
    }
}
