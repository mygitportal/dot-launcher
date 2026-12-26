package id.dot.launcher;

import java.util.*;

final class DockModel {
    static final int SIZE=9, MAX_FOLDER=16;
    static final String PREFIX="folder:";
    private final String[] slots=new String[SIZE];
    private final LinkedHashMap<String,Folder> folders=new LinkedHashMap<>();
    private int limit=4;
    static final class Folder {
        final String id;String name;final ArrayList<String> apps=new ArrayList<>();
        Folder(String id,String name,Collection<String> members){this.id=id;this.name=name;for(String k:members)if(k!=null&&!k.isEmpty()&&!k.startsWith(PREFIX)&&!apps.contains(k)&&apps.size()<MAX_FOLDER)apps.add(k);}
    }
    DockModel(){Arrays.fill(slots,"");}
    void limit(int n){limit=Math.max(4,Math.min(SIZE,n));}
    int limit(){return limit;}
    boolean valid(int i){return i>=0&&i<limit;}
    String get(int i){return i>=0&&i<SIZE?slots[i]:"";}
    int indexOf(String key){if(key==null||key.isEmpty())return -1;for(int i=0;i<SIZE;i++)if(key.equals(slots[i]))return i;return -1;}
    int firstEmpty(){for(int i=0;i<limit;i++)if(slots[i].isEmpty())return i;return -1;}
    Folder folder(String key){return folders.get(key);}
    Collection<Folder> allFolders(){return Collections.unmodifiableCollection(folders.values());}
    boolean containsApp(String key){if(indexOf(key)>=0)return true;for(Folder f:folders.values())if(f.apps.contains(key))return true;return false;}
    boolean remove(String key){
        int i=indexOf(key);if(i>=0){slots[i]="";folders.remove(key);return true;}
        for(Folder f:new ArrayList<>(folders.values()))if(f.apps.remove(key)){if(f.apps.isEmpty())remove(f.id);return true;}
        return false;
    }
    /** Replaces a dock folder's members; apps move here from any other slot. */
    boolean setFolderApps(String id,Collection<String> keys){
        Folder f=folders.get(id);if(f==null||keys==null)return false;
        f.apps.retainAll(keys);
        for(String key:keys){
            if(key==null||key.isEmpty()||key.startsWith(PREFIX)||f.apps.contains(key)||f.apps.size()>=MAX_FOLDER)continue;
            remove(key);f.apps.add(key);
        }
        if(f.apps.isEmpty())remove(id);
        return true;
    }
    void restore(String[] data){Arrays.fill(slots,"");folders.clear();if(data==null)return;for(int i=0;i<Math.min(data.length,SIZE);i++){String k=data[i];if(k!=null&&!k.isEmpty()&&indexOf(k)<0)slots[i]=k;}}
    void restoreFolder(String id,String name,Collection<String> members){
        if(id==null||!id.startsWith(PREFIX)||indexOf(id)<0)return;
        Folder f=new Folder(id,(name==null||name.trim().isEmpty())?"Folder":name,members);
        f.apps.removeIf(this::containsApp);
        if(f.apps.isEmpty()){remove(id);return;}folders.put(id,f);
    }
    void pruneOrphanFolders(){for(int i=0;i<SIZE;i++)if(slots[i].startsWith(PREFIX)&&!folders.containsKey(slots[i]))slots[i]="";}
    void seed(Collection<String> favorites){if(favorites==null)return;for(String key:favorites){int empty=firstEmpty();if(empty<0)break;if(key!=null&&!key.isEmpty()&&!containsApp(key))slots[empty]=key;}}
    boolean place(String key,int target,boolean allowReplace){
        if(!valid(target)||key==null||key.isEmpty())return false;
        int old=indexOf(key);if(old==target)return false;
        String occupant=slots[target];
        if(old>=0){slots[old]=occupant;slots[target]=key;return true;}
        if(key.startsWith(PREFIX))return false;
        if(!occupant.isEmpty()&&!allowReplace)return false;
        if(!occupant.isEmpty())remove(occupant);
        remove(key);slots[target]=key;return true;
    }
    boolean folderDrop(String app,int target){
        if(!valid(target)||app==null||app.isEmpty()||app.startsWith(PREFIX))return false;
        String occupant=slots[target];if(occupant.isEmpty()||occupant.equals(app))return false;
        Folder f=folders.get(occupant);
        if(f!=null){if(f.apps.contains(app)||f.apps.size()>=MAX_FOLDER)return false;remove(app);f.apps.add(app);return true;}
        if(occupant.startsWith(PREFIX))return false;
        remove(app);String id=PREFIX+UUID.randomUUID().toString();
        Folder newFolder=new Folder(id,"Folder",Arrays.asList(occupant,app));folders.put(id,newFolder);slots[target]=id;return true;
    }
    String[] snapshot(){return slots.clone();}
    String signature(){StringBuilder b=new StringBuilder(Arrays.toString(slots));for(Folder f:folders.values())b.append('|').append(f.id).append(':').append(f.name).append(f.apps);return b.toString();}
}
