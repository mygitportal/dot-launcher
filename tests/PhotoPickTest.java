package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.regex.*;

/**
 * A photo still being processed switches Latar to Foto saya only if no Latar was chosen since its pick started.
 * Source checks of the wiring; run from the repository root.
 */
public final class PhotoPickTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    /** From the end of the previous method to the end of the one holding index at. */
    private static String around(String code,int at){
        int a=code.lastIndexOf("\n    }",at),b=code.indexOf("\n    }",at);
        return code.substring(Math.max(0,a),b<0?code.length():b);
    }
    public static void main(String[] args)throws Exception{
        String w=read("app/src/main/java/id/dot/launcher/Wallpapers.java");
        int pick=w.indexOf("void pickWallpaper(){");
        check(pick>0&&w.indexOf("pickStamp=latarChanges;",pick)<w.indexOf("startActivityForResult",pick),"the pick records the Latar count before the picker opens");
        int set=w.indexOf("void setWallpaper(Uri uri){"),work=w.indexOf("activity.documents.execute(",set),ui=w.indexOf("activity.runOnUiThread(",work);
        check(set>0&&work>set&&ui>work,"setWallpaper found");
        check(w.substring(set,work).contains("final int stamp=pickStamp>=0?pickStamp:latarChanges;"),"the stamp of the pick, or now when the process was recreated");
        check(!w.substring(work,ui).contains("backdrop_mode"),"the documents thread no longer writes Latar");
        String result=around(w,ui+1);
        check(result.contains("boolean choose=saved!=null&&latarChanges==stamp;")&&result.contains("if(choose)activity.prefs.edit().putInt(\"backdrop_mode\",WallpaperPolicy.BACKDROP_PHOTO).apply();")&&result.contains("if(choose)activity.savedBackdrop=WallpaperPolicy.BACKDROP_PHOTO;"),"Foto saya only when no Latar was chosen meanwhile");
        check(result.contains("now.wallpapers.photoReplaced(choose)")&&w.contains("if(choose&&activity.photoSaved)activity.savedBackdrop=WallpaperPolicy.BACKDROP_PHOTO;"),"also when the pick ends in an activity created meanwhile");
        check(result.contains("toast(shows?\"Wallpaper dipasang\":\"Foto disimpan untuk Foto saya\")"),"the toast says whether the photo shows");

        // Every other write of the Latar pref counts as a choice.
        for(String file:new String[]{"SettingsScreen","ThemePackSettings","Wallpapers","BackupFiles","MainActivity","SetupActivity"}){
            String code=read("app/src/main/java/id/dot/launcher/"+file+".java");
            Matcher m=Pattern.compile("(?:putInt|remove)\\(\"backdrop_mode\"").matcher(code);
            while(m.find()){
                String method=around(code,m.start());
                check(method.contains("latarChanged();")||method.contains("if(choose)"),file+": a Latar write that does not count: "+method.trim().split("\n")[0]);
            }
        }
        String packs=read("app/src/main/java/id/dot/launcher/ThemePackSettings.java");
        int undo=packs.indexOf("private void undo(){");
        check(undo>0&&around(packs,undo+1).contains("Wallpapers.latarChanged();changed();"),"undo counts");
        String backup=read("app/src/main/java/id/dot/launcher/BackupFiles.java");
        int restore=backup.indexOf("private void restoreBackup(JSONObject values){");
        check(restore>0&&around(backup,restore+1).contains("Wallpapers.latarChanged();"),"a restore counts");
        System.out.println("PhotoPick: "+n+" checks passed");
    }
}
