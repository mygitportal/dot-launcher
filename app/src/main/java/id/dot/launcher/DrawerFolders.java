package id.dot.launcher;

import java.util.*;

/** Drawer folders. An app belongs to at most one folder and empty folders disappear. */
final class DrawerFolders {
    static final int MAX_APPS=60,MAX_NAME=40;
    static final class Folder {
        final String id;String name;final LinkedHashSet<String> apps=new LinkedHashSet<>();
        private Folder(String id,String name){this.id=id;this.name=name;}
    }
    private final LinkedHashMap<String,Folder> folders=new LinkedHashMap<>();
    static String clean(String name){
        String n=name==null?"":name.trim();
        return n.isEmpty()?"Folder":n.substring(0,Math.min(MAX_NAME,n.length()));
    }
    Folder get(String id){return folders.get(id);}
    Folder of(String app){for(Folder f:folders.values())if(f.apps.contains(app))return f;return null;}
    /** Sorted by name, then id, so the order is the same after every restart. */
    ArrayList<Folder> all(){
        ArrayList<Folder> list=new ArrayList<>(folders.values());
        list.sort((a,b)->{int c=a.name.compareToIgnoreCase(b.name);return c!=0?c:a.id.compareTo(b.id);});
        return list;
    }
    /** False when the folder is full; the app then stays where it was. */
    boolean add(String id,String name,String app){
        if(id==null||id.isEmpty()||app==null||app.isEmpty())return false;
        Folder target=folders.get(id);
        if(target!=null&&target.apps.contains(app))return true;
        if(target!=null&&target.apps.size()>=MAX_APPS)return false;
        remove(app);
        if(target==null){target=new Folder(id,clean(name));folders.put(id,target);}
        target.apps.add(app);return true;
    }
    /** Replaces the membership in one step; an empty selection deletes the folder. */
    void set(String id,String name,Collection<String> keys){
        if(id==null||id.isEmpty()||keys==null)return;
        Folder target=folders.get(id);
        if(target==null){target=new Folder(id,clean(name));folders.put(id,target);}
        target.name=clean(name);target.apps.retainAll(keys);
        for(String key:keys){
            if(key==null||key.isEmpty()||target.apps.contains(key)||target.apps.size()>=MAX_APPS)continue;
            remove(key);target.apps.add(key);
        }
        if(target.apps.isEmpty())folders.remove(id);
    }
    boolean remove(String app){
        boolean changed=false;
        for(Iterator<Folder> it=folders.values().iterator();it.hasNext();){Folder f=it.next();if(f.apps.remove(app)){changed=true;if(f.apps.isEmpty())it.remove();}}
        return changed;
    }
    void rename(String id,String name){Folder f=folders.get(id);if(f!=null)f.name=clean(name);}
    void delete(String id){folders.remove(id);}
}
