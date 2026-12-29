package id.dot.launcher;

import android.content.*;
import android.net.Uri;
import java.util.*;
import org.json.*;
import static id.dot.launcher.MainActivity.REQ_BACKUP_OPEN;
import static id.dot.launcher.MainActivity.REQ_BACKUP_SAVE;

/** Settings backup: exports the allowed preferences to a JSON document and restores them. */
final class BackupFiles extends Ui {
    BackupFiles(MainActivity activity){super(activity);}
    void exportBackup(){
        try{activity.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"dot-launcher-backup.json"),REQ_BACKUP_SAVE);}
        catch(RuntimeException e){toast(Lang.t("Pemilih file tidak tersedia."));}
    }
    void importBackup(){
        try{activity.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),REQ_BACKUP_OPEN);}
        catch(RuntimeException e){toast(Lang.t("Pemilih file tidak tersedia."));}
    }
    void writeBackup(Uri uri){
        final String content;
        try{
            JSONObject values=new JSONObject();
            for(Map.Entry<String,?> e:activity.prefs.getAll().entrySet())if(BackupRules.type(e.getKey())!=0)values.put(e.getKey(),e.getValue());
            content=new JSONObject().put("format",BackupRules.FORMAT).put("version",BackupRules.VERSION).put("values",values).toString(2);
        }catch(JSONException e){toast(Lang.t("Backup gagal dibuat."));return;}
        if(content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>BackupRules.MAX_BYTES){toast(Lang.t("Data terlalu besar untuk dibackup."));return;}
        activity.documents.execute(()->{
            boolean ok=false;
            try(java.io.OutputStream out=activity.getContentResolver().openOutputStream(uri,"wt")){if(out!=null){out.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));ok=true;}}
            catch(Exception e){android.util.Log.w("DotLauncher","Backup write failed",e);}
            final boolean saved=ok;activity.runOnUiThread(()->toast(saved?Lang.t("Backup disimpan"):Lang.t("Backup gagal disimpan.")));
        });
    }
    void readBackup(Uri uri){
        activity.documents.execute(()->{
            JSONObject found=null;
            try(java.io.InputStream in=activity.getContentResolver().openInputStream(uri)){
                java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();byte[] buffer=new byte[8192];int count;
                while((count=in.read(buffer))>0){bytes.write(buffer,0,count);if(bytes.size()>BackupRules.MAX_BYTES)throw new java.io.IOException("Backup too large");}
                String content=bytes.toString("UTF-8");if(!BackupRules.shallow(content))throw new java.io.IOException("Backup nested too deeply");
                JSONObject file=new JSONObject(content);
                if(BackupRules.FORMAT.equals(file.optString("format"))&&file.optInt("version")==BackupRules.VERSION){JSONObject values=file.getJSONObject("values");if(validBackup(values))found=values;}
            }catch(Exception e){android.util.Log.w("DotLauncher","Backup read failed",e);}
            final JSONObject values=found;
            activity.runOnUiThread(()->{
                if(activity.isFinishing()||activity.isDestroyed())return;
                if(values==null){toast(Lang.t("Bukan file backup Dot yang valid."));return;}
                dialog().setTitle(Lang.t("Pulihkan backup?")).setMessage(Lang.t("Pengaturan di file menggantikan yang sekarang. Tampilan (tema, jam, latar, Dock, hiasan dan gerak) dikembalikan persis seperti di file; pengaturan lain yang tidak ada di file tetap.")).setNegativeButton(Lang.t("Batal"),null).setPositiveButton(Lang.t("Pulihkan"),(d,w)->restoreBackup(values)).show();
            });
        });
    }
    /** Every known setting must have the right type and readable content, otherwise nothing is restored. */
    private static boolean validBackup(JSONObject values){
        int known=0;Iterator<String> keys=values.keys();
        while(keys.hasNext()){
            String key=keys.next();Object value=values.opt(key);char type=BackupRules.type(key);
            if(type==0)continue;
            if(type=='b'?!(value instanceof Boolean):type=='i'?!(value instanceof Integer):!(value instanceof String))return false;
            char shape=BackupRules.shape(key);
            if(type=='s'&&!BackupRules.readable(key,(String)value))return false;
            if(shape!=0){
                String json=((String)value).trim();
                if(!BackupRules.shallow(json)||json.isEmpty()||json.charAt(0)!=shape)return false;
                try{if(shape=='[')new JSONArray(json);else new JSONObject(json);}catch(JSONException e){return false;}
            }
            known++;
        }
        return known>0;
    }
    private void restoreBackup(JSONObject values){
        SharedPreferences.Editor editor=activity.prefs.edit();
        Iterator<String> keys=values.keys();HashSet<String> inFile=new HashSet<>();
        // Dari foto's palette comes back only with Dari foto; otherwise the palette of the photo on this phone stays.
        boolean palette=BackupRules.restoresPhotoPalette(values.opt("theme_mode"));
        while(keys.hasNext()){
            String key=keys.next();Object value=values.opt(key);char type=BackupRules.type(key);inFile.add(key);
            if(PhotoPalette.PREF.equals(key)&&!palette)continue;
            if(type=='b')editor.putBoolean(key,(Boolean)value);
            else if(type=='i')editor.putInt(key,(Integer)value);
            else if(type=='s'){String text=BackupRules.restoreValue(key,(String)value);if(text!=null)editor.putString(key,text);}
        }
        // A look key missing from the file was derived when the backup was made (a pack writes all seven): it goes, so
        // the derived default brings that look back. Other missing keys keep their current values.
        for(String key:BackupRules.lookKeysToRemove(inFile))editor.remove(key);
        // The restored grid has no widgets; the current grid's widget ids would otherwise stay bound with nothing showing them.
        if(values.has("home_grid"))activity.gridHome.releaseWidgetsForRestore();
        // A pack's undo snapshot describes the look before the restore; undoing it now would mix the two.
        editor.remove("pack_undo");
        editor.putLong("reset_epoch",System.currentTimeMillis()).apply();
        // Latar may have changed: a photo still being processed does not switch it to Foto saya.
        Wallpapers.latarChanged();
        toast(Lang.t("Backup dipulihkan"));activity.recreate();
    }
}
