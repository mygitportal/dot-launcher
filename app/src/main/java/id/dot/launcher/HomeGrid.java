package id.dot.launcher;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Free-placement Home: one to seven pages of cells holding apps, folders, widgets and the built-in clock and recents blocks.
 * An app appears once (as an icon or in one folder); widget ids and folder ids are unique; there is at most one clock and one recents block.
 * No Android dependencies.
 */
final class HomeGrid {
    static final int APP=0,FOLDER=1,WIDGET=2,CLOCK=3,RECENTS=4;
    static final int MIN_COLUMNS=4,MAX_COLUMNS=6,MIN_ROWS=5,MAX_ROWS=8,MAX_PAGES=7;
    static final int MAX_FOLDER=16,MAX_NAME=40,MAX_ITEMS=400,MAX_BYTES=256*1024,VERSION=1,LEGACY_FAVORITES=8,DP_PER_ROW=80;
    static final String FORMAT="dot-home";
    private static final String CODES="AFWCR";
    private static final char[] HEX="0123456789ABCDEF".toCharArray();
    private static final Comparator<Item> READING=(a,b)->a.page!=b.page?a.page-b.page:a.y!=b.y?a.y-b.y:a.x-b.x;

    /** One thing on Home. Its position changes only through the grid; apps and folders are always 1x1. */
    static final class Item {
        /** APP, FOLDER, WIDGET, CLOCK or RECENTS. */
        final int kind;
        /** App key for APP, folder id for FOLDER, empty otherwise. */
        final String key;
        /** appWidgetId for WIDGET, -1 otherwise. */
        final int widgetId;
        private String name="",tail="";
        private final ArrayList<String> apps=new ArrayList<>();
        private int page=-1,x,y,spanX=1,spanY=1;
        private Item(int kind,String key,int widgetId,int spanX,int spanY){
            this.kind=kind;this.key=key;this.widgetId=widgetId;
            if(kind>=WIDGET){this.spanX=clamp(spanX,1,MAX_COLUMNS);this.spanY=clamp(spanY,1,MAX_ROWS);}
        }
        /** -1 while the item is not on a grid. */
        int page(){return page;}
        int x(){return x;}
        int y(){return y;}
        int spanX(){return spanX;}
        int spanY(){return spanY;}
        /** Folder name; empty for other kinds. */
        String name(){return name;}
        /** Folder members in order; empty for other kinds. */
        List<String> apps(){return Collections.unmodifiableList(apps);}
        /** Widgets and blocks can change size; apps and folders cannot. */
        boolean resizable(){return kind>=WIDGET;}
        /** Fields after the position, already escaped, each with a leading space. */
        private void encode(){
            StringBuilder b=new StringBuilder();
            if(kind==APP||kind==FOLDER)b.append(' ').append(escape(key));
            if(kind==FOLDER){b.append(' ').append(escape(name));for(String a:apps)b.append(' ').append(escape(a));}
            if(kind==WIDGET)b.append(' ').append(widgetId);
            tail=b.toString();
        }
        /** Bytes of this item's line. Every position number has one digit, so moving an item never changes it. */
        private int length(){return 8+(resizable()?4:0)+tail.length();}
    }

    /** Null for an empty key or one with a broken surrogate pair. */
    static Item app(String key){
        if(key==null||key.isEmpty()||!wellFormed(key))return null;
        Item i=new Item(APP,key,-1,1,1);i.encode();return i;
    }
    /** Members are deduplicated and capped at MAX_FOLDER; null without a valid id or at least one valid member. */
    static Item folder(String id,String name,Collection<String> members){
        if(id==null||id.isEmpty()||!wellFormed(id)||members==null)return null;
        Item f=new Item(FOLDER,id,-1,1,1);f.name=clean(name);
        for(String k:members){
            if(f.apps.size()>=MAX_FOLDER)break;
            if(k!=null&&!k.isEmpty()&&wellFormed(k)&&!f.apps.contains(k))f.apps.add(k);
        }
        if(f.apps.isEmpty())return null;
        f.encode();return f;
    }
    /** Spans are kept within 1..MAX_COLUMNS and 1..MAX_ROWS, then within the grid when placed; null for a negative id. */
    static Item widget(int appWidgetId,int spanX,int spanY){
        if(appWidgetId<0)return null;
        Item i=new Item(WIDGET,"",appWidgetId,spanX,spanY);i.encode();return i;
    }
    static Item clock(int spanX,int spanY){Item i=new Item(CLOCK,"",-1,spanX,spanY);i.encode();return i;}
    static Item recents(int spanX,int spanY){Item i=new Item(RECENTS,"",-1,spanX,spanY);i.encode();return i;}

    private final ArrayList<Item> items=new ArrayList<>();
    private int columns,rows,pages=1;

    /** Columns are kept within 4..6 and rows within 5..8. Starts with one empty page. */
    HomeGrid(int columns,int rows){this.columns=clamp(columns,MIN_COLUMNS,MAX_COLUMNS);this.rows=clamp(rows,MIN_ROWS,MAX_ROWS);}
    int columns(){return columns;}
    int rows(){return rows;}
    int pages(){return pages;}
    /** Every item in reading order: page, then row, then column of the top-left cell. */
    List<Item> items(){ArrayList<Item> list=new ArrayList<>(items);list.sort(READING);return Collections.unmodifiableList(list);}
    boolean contains(Item item){return item!=null&&items.contains(item);}
    /** The item covering the cell, or null. */
    Item cellAt(int page,int x,int y){
        for(Item i:items)if(i.page==page&&x>=i.x&&x<i.x+i.spanX&&y>=i.y&&y<i.y+i.spanY)return i;
        return null;
    }
    /** The app's icon, or the folder that holds it; null when the app is not on Home. */
    Item find(String key){
        if(key==null)return null;
        for(Item i:items)if(i.kind==APP&&i.key.equals(key)||i.kind==FOLDER&&i.apps.contains(key))return i;
        return null;
    }

    /** First place in reading order where the item fits; a new page is added when no page has room. */
    boolean add(Item item){
        if(!attachable(item))return false;
        int sx=Math.min(item.spanX,columns),sy=Math.min(item.spanY,rows);
        int at=next(occupied(null),columns,rows,-1,sx,sy);
        if(at<0||at/(rows*columns)>pages)return false;
        if(at/(rows*columns)==pages)pages++;
        attach(item,at,sx,sy);return true;
    }
    /** Like add, but the first free place on the given page comes first; without room there the item goes where add puts it. */
    boolean add(Item item,int page){
        if(!attachable(item))return false;
        if(page>=0&&page<pages){
            int sx=Math.min(item.spanX,columns),sy=Math.min(item.spanY,rows);
            int at=next(occupied(null),columns,rows,page*rows*columns-1,sx,sy);
            if(at>=0&&at/(rows*columns)==page){attach(item,at,sx,sy);return true;}
        }
        return add(item);
    }
    /**
     * Puts the app's icon with its top-left at the cell. An icon of the app already on Home moves there; an app in a folder
     * leaves it. False, with nothing changed, when the cell is not free, the key is invalid or the text would outgrow MAX_BYTES.
     */
    boolean placeApp(String key,int page,int x,int y){
        for(Item i:items)if(i.kind==APP&&i.key.equals(key))return move(i,page,x,y);
        Item icon=app(key);
        // Leaving a folder only shortens the text, so the check before the change is enough.
        if(icon==null||items.size()>=MAX_ITEMS||!fits(page,x,y,1,1,null)||bytes()+icon.length()>MAX_BYTES)return false;
        detach(key,null);attach(icon,(page*rows+y)*columns+x,1,1);return true;
    }
    /**
     * Puts a new folder with its top-left at the cell; its members leave their icons and other folders. False, with nothing
     * changed, when the cell is not free, the folder is not new or its id is taken, or the text would outgrow MAX_BYTES.
     */
    boolean placeFolder(Item folder,int page,int x,int y){
        if(folder==null||folder.kind!=FOLDER||folder.page>=0||items.size()>=MAX_ITEMS||!fits(page,x,y,1,1,null)||bytes()+folder.length()>MAX_BYTES)return false;
        for(Item i:items)if(i.kind==FOLDER&&i.key.equals(folder.key))return false;
        for(String k:folder.apps)detach(k,null);
        attach(folder,(page*rows+y)*columns+x,1,1);return true;
    }
    /** Puts a new item with its top-left at the cell; false when it is out of bounds, overlaps or is already on Home. */
    boolean place(Item item,int page,int x,int y){
        if(!attachable(item))return false;
        int sx=Math.min(item.spanX,columns),sy=Math.min(item.spanY,rows);
        if(!fits(page,x,y,sx,sy,null))return false;
        attach(item,(page*rows+y)*columns+x,sx,sy);return true;
    }
    /** Moves an item on this grid; false when the target is out of bounds, overlaps another item or is the same cell. */
    boolean move(Item item,int page,int x,int y){
        if(!items.contains(item)||item.page==page&&item.x==x&&item.y==y||!fits(page,x,y,item.spanX,item.spanY,item))return false;
        item.page=page;item.x=x;item.y=y;return true;
    }
    /** Exchanges the cells of two different 1x1 items on this grid. */
    boolean swap(Item a,Item b){
        if(a==b||!items.contains(a)||!items.contains(b)||a.spanX!=1||a.spanY!=1||b.spanX!=1||b.spanY!=1)return false;
        int page=a.page,x=a.x,y=a.y;
        a.page=b.page;a.x=b.x;a.y=b.y;b.page=page;b.x=x;b.y=y;return true;
    }
    /**
     * One step left, right, up or down on the item's page (exactly one of dx, dy is 1 or -1). A 1x1 item next to another 1x1
     * item trades cells with it. False, with nothing changed, at the edge or when the step does not fit.
     */
    boolean nudge(Item item,int dx,int dy){return step(item,dx,dy,true);}
    /** Whether nudge would move the item. */
    boolean canNudge(Item item,int dx,int dy){return step(item,dx,dy,false);}
    private boolean step(Item item,int dx,int dy,boolean apply){
        if(item==null||!items.contains(item)||Math.abs(dx)+Math.abs(dy)!=1)return false;
        int x=item.x+dx,y=item.y+dy;
        if(fits(item.page,x,y,item.spanX,item.spanY,item)){if(apply){item.x=x;item.y=y;}return true;}
        Item other=item.spanX==1&&item.spanY==1&&x>=0&&y>=0&&x<columns&&y<rows?cellAt(item.page,x,y):null;
        if(other==null||other.spanX!=1||other.spanY!=1)return false;
        return !apply||swap(item,other);
    }
    /** New spans for a widget or block, keeping its top-left cell; false when out of bounds, overlapping or unchanged. */
    boolean resize(Item item,int spanX,int spanY){
        if(!canResize(item,spanX,spanY))return false;
        item.spanX=spanX;item.spanY=spanY;return true;
    }
    /** Whether resize would accept these spans. */
    boolean canResize(Item item,int spanX,int spanY){
        if(item==null||!items.contains(item)||!item.resizable()||spanX<1||spanY<1||spanX==item.spanX&&spanY==item.spanY)return false;
        return fits(item.page,item.x,item.y,spanX,spanY,item);
    }
    /** Whether an item of these spans could have its top-left at the cell; ignore counts as absent. */
    boolean canPlace(int page,int x,int y,int spanX,int spanY,Item ignore){return spanX>=1&&spanY>=1&&fits(page,x,y,spanX,spanY,ignore);}
    boolean remove(Item item){
        if(item==null||!items.remove(item))return false;
        item.page=-1;return true;
    }
    /** Removes the app's icon and its folder membership; a folder left empty is removed too. */
    boolean removeApp(String key){return detach(key,null);}
    /** Removes every app whose key matches, icons and folder members alike. Returns how many keys went. */
    int removeApps(java.util.function.Predicate<String> match){
        int removed=0;
        if(match!=null)for(String key:allApps())if(match.test(key)&&removeApp(key))removed++;
        return removed;
    }
    boolean removeWidget(int appWidgetId){
        for(Item i:items)if(i.kind==WIDGET&&i.widgetId==appWidgetId)return remove(i);
        return false;
    }
    /** Items of one page in reading order. */
    List<Item> items(int page){
        ArrayList<Item> list=new ArrayList<>();
        for(Item i:items)if(i.page==page)list.add(i);
        list.sort(READING);return list;
    }
    boolean pageEmpty(int page){
        for(Item i:items)if(i.page==page)return false;
        return true;
    }
    /** The clock or recents block, or null. */
    Item block(int kind){
        if(kind==CLOCK||kind==RECENTS)for(Item i:items)if(i.kind==kind)return i;
        return null;
    }
    /** Every app key on Home, icons and folder members, in reading order. */
    List<String> allApps(){
        ArrayList<String> keys=new ArrayList<>();
        for(Item i:items()){if(i.kind==APP)keys.add(i.key);keys.addAll(i.apps);}
        return keys;
    }
    /** Moves the item to the first free place on another page, in reading order; false when that page has no room. */
    boolean moveToPage(Item item,int page){
        if(item==null||!items.contains(item)||page<0||page>=pages||page==item.page)return false;
        int at=next(occupied(item),columns,rows,page*rows*columns-1,item.spanX,item.spanY);
        if(at<0||at/(rows*columns)!=page)return false;
        setCell(item,at);return true;
    }
    /** Trimmed, capped name, "Folder" when blank; false when unchanged, not a folder on this grid, or over the text budget. */
    boolean rename(Item folder,String name){
        if(folder==null||folder.kind!=FOLDER||!items.contains(folder))return false;
        String next=clean(name),old=folder.name;
        if(next.equals(old))return false;
        folder.name=next;folder.encode();
        if(bytes()>MAX_BYTES){folder.name=old;folder.encode();return false;}
        return true;
    }
    /**
     * Moves the app into the folder: its icon or its place in another folder goes, and a folder left empty is removed.
     * False when the folder is full, already holds the app, the key is invalid or the text would outgrow MAX_BYTES.
     */
    boolean addToFolder(Item folder,String key){
        if(folder==null||folder.kind!=FOLDER||!items.contains(folder)||!validKey(key)||folder.apps.contains(key)||folder.apps.size()>=MAX_FOLDER)return false;
        if(bytes()+1+escape(key).length()>MAX_BYTES)return false;
        detach(key,folder);folder.apps.add(key);folder.encode();return true;
    }
    /**
     * Replaces the app icon target with a new folder holding target's app, then key, in the same cell. The key leaves its
     * icon or other folder first. Null, with nothing changed, when target is not an app icon on this grid, the key is
     * invalid or the same app, the folder id is invalid or taken, or the text would outgrow MAX_BYTES.
     */
    Item merge(Item target,String key,String folderId,String name){
        if(target==null||target.kind!=APP||!items.contains(target)||!validKey(key)||key.equals(target.key)||!validKey(folderId))return null;
        for(Item i:items)if(i.kind==FOLDER&&i.key.equals(folderId))return null;
        Item f=folder(folderId,name,Arrays.asList(target.key,key));
        if(f==null||bytes()-target.length()+f.length()>MAX_BYTES)return null;
        int page=target.page,x=target.x,y=target.y;
        detach(key,null);items.remove(target);target.page=-1;
        f.page=page;f.x=x;f.y=y;items.add(f);return f;
    }
    /**
     * Replaces the app icon with a new folder in the same cell: the icon's app first, then the other members, which leave
     * their icons and folders. Null, with nothing changed, when icon is not an app icon on this grid, the folder id is
     * invalid or taken, or the text would outgrow MAX_BYTES.
     */
    Item makeFolder(Item icon,String folderId,String name,Collection<String> members){
        if(icon==null||icon.kind!=APP||!items.contains(icon)||!validKey(folderId))return null;
        for(Item i:items)if(i.kind==FOLDER&&i.key.equals(folderId))return null;
        ArrayList<String> keys=new ArrayList<>();keys.add(icon.key);
        if(members!=null)for(String k:members)if(keys.size()<MAX_FOLDER&&validKey(k)&&!keys.contains(k))keys.add(k);
        Item f=folder(folderId,name,keys);
        // Members leaving other places only shorten the text.
        if(f==null||bytes()-icon.length()+f.length()>MAX_BYTES)return null;
        int page=icon.page,x=icon.x,y=icon.y;
        for(String k:keys)if(!k.equals(icon.key))detach(k,null);
        items.remove(icon);icon.page=-1;
        f.page=page;f.x=x;f.y=y;items.add(f);return f;
    }
    /**
     * Puts newKey where oldKey is: an icon keeps its cell, a folder member its folder and place there. newKey leaves its own
     * icon or folder first. False, with nothing changed, when oldKey is not on Home, a key is invalid, both are the same or
     * the text would outgrow MAX_BYTES.
     */
    boolean replaceApp(String oldKey,String newKey){
        if(!validKey(oldKey)||!validKey(newKey)||oldKey.equals(newKey))return false;
        Item holder=find(oldKey);
        if(holder==null||bytes()+escape(newKey).length()-escape(oldKey).length()>MAX_BYTES)return false;
        if(holder.kind==APP){
            Item icon=app(newKey);int page=holder.page,x=holder.x,y=holder.y;
            detach(newKey,null);items.remove(holder);holder.page=-1;
            icon.page=page;icon.x=x;icon.y=y;items.add(icon);return true;
        }
        detach(newKey,holder);
        if(holder.apps.contains(newKey))holder.apps.remove(oldKey);else holder.apps.set(holder.apps.indexOf(oldKey),newKey);
        holder.encode();return true;
    }
    /**
     * Finishes a migration whose favorites were not known yet: the first LEGACY_FAVORITES distinct valid keys, as fromLegacy
     * takes them, are added as icons at the first free places in reading order unless already on Home. Returns how many.
     */
    int addLegacyFavorites(List<String> favorites){
        int added=0;HashSet<String> seen=new HashSet<>();
        if(favorites!=null)for(String key:favorites){
            if(seen.size()>=LEGACY_FAVORITES)break;
            Item a=app(key);
            if(a!=null&&seen.add(key)&&find(key)==null&&add(a))added++;
        }
        return added;
    }
    /**
     * Home keys that no longer resolve, each mapped to the only launchable activity its package has in the catalog now (an
     * icon alias switch or a renamed launcher activity). Only primary-profile keys of packages not being updated qualify;
     * the replacement must not be hidden or on Home already, and no two keys get the same one. Keys are ProfileKey keys.
     */
    static LinkedHashMap<String,String> remaps(Collection<String> home,Collection<String> catalog,Set<String> updating,Set<String> hidden){
        HashMap<String,String> only=new HashMap<>();HashSet<String> several=new HashSet<>(),known=new HashSet<>(catalog);
        for(String k:catalog){
            String p=ProfileKey.additional(k)?null:packageOf(k);
            if(p==null||several.contains(p))continue;
            if(only.remove(p)!=null)several.add(p);else only.put(p,k);
        }
        HashSet<String> taken=new HashSet<>(home);LinkedHashMap<String,String> out=new LinkedHashMap<>();
        for(String k:home){
            if(ProfileKey.additional(k)||known.contains(k))continue;
            String p=packageOf(k),to=p==null||updating.contains(p)?null:only.get(p);
            if(to!=null&&!hidden.contains(to)&&taken.add(to))out.put(k,to);
        }
        return out;
    }
    /** Package of a ProfileKey key: the part of its component before '/', or null. */
    static String packageOf(String key){
        String c=ProfileKey.component(key);int slash=c.indexOf('/');
        return slash>0&&slash+1<c.length()?c.substring(0,slash):null;
    }
    /**
     * Sets the folder's members in the given order, without duplicates and at most MAX_FOLDER. Chosen apps leave their
     * icons and other folders; an empty choice removes the folder. False, with nothing changed, for a folder not on this
     * grid, an unchanged choice or text over MAX_BYTES.
     */
    boolean setFolderApps(Item folder,Collection<String> members){
        if(folder==null||folder.kind!=FOLDER||!items.contains(folder)||members==null)return false;
        ArrayList<String> next=new ArrayList<>();
        for(String k:members){
            if(next.size()>=MAX_FOLDER)break;
            if(validKey(k)&&!next.contains(k))next.add(k);
        }
        if(next.isEmpty())return remove(folder);
        if(next.equals(folder.apps))return false;
        ArrayList<String> old=new ArrayList<>(folder.apps);
        folder.apps.clear();folder.apps.addAll(next);folder.encode();
        if(bytes()>MAX_BYTES){folder.apps.clear();folder.apps.addAll(old);folder.encode();return false;}
        for(String k:next)detach(k,folder);
        return true;
    }
    /** Appends an empty page and returns its index, or -1 at MAX_PAGES. */
    int addPage(){return pages<MAX_PAGES?pages++:-1;}
    /**
     * dropEmptyPages(), returning where the given page index is afterwards: lower by the empty pages removed before it, so
     * the screen keeps showing the same content. A removed page itself gives the page that took its place, within the pages left.
     */
    int dropEmptyPagesKeeping(int page){
        int before=0;
        for(int p=1;p<page&&p<pages;p++)if(pageEmpty(p))before++;
        dropEmptyPages();
        return Math.max(0,Math.min(pages-1,page-before));
    }
    /** Removes empty pages after the first; later pages move down. Returns how many were removed. */
    int dropEmptyPages(){
        int dropped=0;
        for(int p=pages-1;p>=1;p--){
            boolean used=false;
            for(Item i:items)if(i.page==p){used=true;break;}
            if(used)continue;
            for(Item i:items)if(i.page>p)i.page--;
            pages--;dropped++;
        }
        return dropped;
    }
    /**
     * Changes the grid size and reflows. Items keep their reading order and spans shrink to the new size.
     * An item stays in place when it still fits there after the item before it; otherwise it takes the next free place
     * at or after its old cell, so it never moves to an earlier page. False, with nothing changed, when the size is the same
     * or the items would need more than MAX_PAGES pages.
     */
    boolean setSize(int columns,int rows){
        int c=clamp(columns,MIN_COLUMNS,MAX_COLUMNS),r=clamp(rows,MIN_ROWS,MAX_ROWS);
        if(c==this.columns&&r==this.rows)return false;
        List<Item> order=items();int n=order.size(),last=-1;
        int[] at=new int[n],sx=new int[n],sy=new int[n];boolean[] used=new boolean[MAX_PAGES*r*c];
        for(int k=0;k<n;k++){
            Item i=order.get(k);sx[k]=Math.min(i.spanX,c);sy[k]=Math.min(i.spanY,r);
            int own=(i.page*r+Math.min(i.y,r-1))*c+Math.min(i.x,c-1);
            boolean stays=i.x+sx[k]<=c&&i.y+sy[k]<=r&&own>last&&free(used,c,r,own,sx[k],sy[k]);
            at[k]=stays?own:next(used,c,r,Math.max(last,own-1),sx[k],sy[k]);
            if(at[k]<0)return false;
            mark(used,c,r,at[k],sx[k],sy[k]);last=at[k];
        }
        this.columns=c;this.rows=r;
        for(int k=0;k<n;k++){Item i=order.get(k);setCell(i,at[k]);i.spanX=sx[k];i.spanY=sy[k];pages=Math.max(pages,i.page+1);}
        return true;
    }

    /** Header "dot-home 1 columns rows pages", then one line per item in reading order (see parse). */
    String serialize(){
        StringBuilder b=new StringBuilder(header());
        for(Item i:items()){
            b.append(CODES.charAt(i.kind)).append(' ').append(i.page).append(' ').append(i.x).append(' ').append(i.y);
            if(i.resizable())b.append(' ').append(i.spanX).append(' ').append(i.spanY);
            b.append(i.tail).append('\n');
        }
        return b.toString();
    }
    /**
     * Reads serialize() output. Lines: "A page x y key", "F page x y id name member...", "W page x y spanX spanY appWidgetId",
     * "C page x y spanX spanY" and "R page x y spanX spanY". Text fields are percent-encoded UTF-8.
     * Null when the text is missing, over MAX_BYTES of UTF-8 or has no valid header; otherwise bad, overlapping or duplicate
     * lines are skipped, and only the first MAX_ITEMS entry lines and MAX_FOLDER members per folder are read. Never throws.
     */
    static HomeGrid parse(String text){
        if(text==null||utf8Length(text)>MAX_BYTES)return null;
        int end=text.indexOf('\n');
        String[] head=fields(end<0?text:text.substring(0,end));
        if(head.length!=5||!FORMAT.equals(head[0])||number(head[1])!=VERSION)return null;
        int c=number(head[2]),r=number(head[3]),p=number(head[4]);
        if(c<0||r<0||p<0)return null;
        HomeGrid g=new HomeGrid(c,r);g.pages=clamp(p,1,MAX_PAGES);
        for(int entries=0,start=end+1;end>=0&&start<text.length()&&entries<MAX_ITEMS;start=end+1){
            end=text.indexOf('\n',start);
            String[] f=fields(end<0?text.substring(start):text.substring(start,end));
            if(f.length==0)continue;
            entries++;g.read(f);
        }
        return g;
    }
    /**
     * Today's Home as page 0 onward: the clock across the top (full width, 2 rows), the widget (full width, about
     * DP_PER_ROW dp per row), recents (full width, 1 row), then the first LEGACY_FAVORITES favorites as icons.
     * Each item goes after the one before it; what does not fit continues on the next page. A widgetId below 0 means none.
     */
    static HomeGrid fromLegacy(List<String> favorites,boolean clockShown,int widgetId,int widgetHeightDp,boolean recentsShown,int columns,int rows){
        HomeGrid g=new HomeGrid(columns,rows);
        ArrayList<Item> queue=new ArrayList<>();
        if(clockShown)queue.add(clock(g.columns,2));
        if(widgetId>=0)queue.add(widget(widgetId,g.columns,Math.max(1,Math.round(widgetHeightDp/(float)DP_PER_ROW))));
        if(recentsShown)queue.add(recents(g.columns,1));
        HashSet<String> seen=new HashSet<>();
        if(favorites!=null)for(String key:favorites){
            if(seen.size()>=LEGACY_FAVORITES)break;
            Item a=app(key);
            if(a!=null&&seen.add(key))queue.add(a);
        }
        int last=-1;
        for(Item i:queue){
            if(!g.attachable(i))continue;
            int sx=Math.min(i.spanX,g.columns),sy=Math.min(i.spanY,g.rows);
            int at=next(g.occupied(null),g.columns,g.rows,last,sx,sy);
            if(at<0)break;
            g.pages=Math.max(g.pages,at/(g.rows*g.columns)+1);g.attach(i,at,sx,sy);last=at;
        }
        return g;
    }

    private void read(String[] f){
        if(f[0].length()!=1||f.length<4)return;
        int kind=CODES.indexOf(f[0].charAt(0)),page=number(f[1]),x=number(f[2]),y=number(f[3]);
        if(kind<0||page<0||x<0||y<0)return;
        Item item=null;
        if(kind==APP&&f.length==5){String key=unescape(f[4]);if(key!=null)item=app(key);}
        else if(kind==FOLDER&&f.length>=7){
            String id=unescape(f[4]),name=unescape(f[5]);
            if(id==null||name==null)return;
            HashSet<String> taken=appKeys();ArrayList<String> members=new ArrayList<>();
            for(int k=6;k<f.length&&k<6+MAX_FOLDER;k++){
                String m=unescape(f[k]);if(m==null)return;
                if(!taken.contains(m))members.add(m);
            }
            item=folder(id,name,members);
        }
        else if(kind==WIDGET&&f.length==7){int sx=number(f[4]),sy=number(f[5]),id=number(f[6]);if(sx>0&&sy>0)item=widget(id,sx,sy);}
        else if((kind==CLOCK||kind==RECENTS)&&f.length==6){
            int sx=number(f[4]),sy=number(f[5]);
            if(sx>0&&sy>0)item=kind==CLOCK?clock(sx,sy):recents(sx,sy);
        }
        if(item!=null)place(item,page,x,y);
    }
    /** A new, valid item that duplicates nothing on Home and keeps the text form within MAX_BYTES. */
    private boolean attachable(Item item){
        if(item==null||item.page>=0||items.size()>=MAX_ITEMS)return false;
        int bytes=header().length()+item.length();
        for(Item i:items){
            bytes+=i.length();
            if(item.kind==i.kind&&(item.kind==CLOCK||item.kind==RECENTS||item.kind==WIDGET&&item.widgetId==i.widgetId||item.kind==FOLDER&&item.key.equals(i.key)))return false;
        }
        if(bytes>MAX_BYTES)return false;
        if(item.kind==APP||item.kind==FOLDER){
            HashSet<String> taken=appKeys();
            if(item.kind==APP&&taken.contains(item.key))return false;
            for(String a:item.apps)if(taken.contains(a))return false;
        }
        return true;
    }
    private HashSet<String> appKeys(){
        HashSet<String> keys=new HashSet<>();
        for(Item i:items){if(i.kind==APP)keys.add(i.key);keys.addAll(i.apps);}
        return keys;
    }
    /** Removes the app's icon and its membership in every folder except keep; folders left empty go too. */
    private boolean detach(String key,Item keep){
        if(key==null||key.isEmpty())return false;
        boolean changed=false;
        for(Iterator<Item> it=items.iterator();it.hasNext();){
            Item i=it.next();boolean drop=i.kind==APP&&i.key.equals(key);
            if(i.kind==FOLDER&&i!=keep&&i.apps.remove(key)){changed=true;if(i.apps.isEmpty())drop=true;else i.encode();}
            if(drop){it.remove();i.page=-1;changed=true;}
        }
        return changed;
    }
    private static boolean validKey(String key){return key!=null&&!key.isEmpty()&&wellFormed(key);}
    /** Length of the text form; every byte of it is printable ASCII. */
    private int bytes(){
        int b=header().length();
        for(Item i:items)b+=i.length();
        return b;
    }
    private void attach(Item item,int at,int sx,int sy){item.spanX=sx;item.spanY=sy;setCell(item,at);items.add(item);}
    private void setCell(Item item,int at){item.page=at/(rows*columns);item.y=at/columns%rows;item.x=at%columns;}
    private String header(){return FORMAT+' '+VERSION+' '+columns+' '+rows+' '+pages+'\n';}
    private boolean fits(int page,int x,int y,int sx,int sy,Item ignore){
        return page>=0&&page<pages&&x>=0&&y>=0&&x+sx<=columns&&y+sy<=rows&&free(occupied(ignore),columns,rows,(page*rows+y)*columns+x,sx,sy);
    }
    /** Reused by occupied(): drags and resize handles ask for room on every touch event. */
    private boolean[] scratch=new boolean[0];
    /**
     * Occupied cells of all MAX_PAGES possible pages, indexed (page*rows+y)*columns+x. The array is reused by the next call,
     * so callers read it right away and never keep it.
     */
    private boolean[] occupied(Item ignore){
        int n=MAX_PAGES*rows*columns;
        if(scratch.length!=n)scratch=new boolean[n];else Arrays.fill(scratch,false);
        for(Item i:items)if(i!=ignore)mark(scratch,columns,rows,(i.page*rows+i.y)*columns+i.x,i.spanX,i.spanY);
        return scratch;
    }
    private static boolean free(boolean[] used,int c,int r,int at,int sx,int sy){
        int x=at%c,y=at/c%r,page=at/(r*c);
        if(at<0||x+sx>c||y+sy>r||page>=MAX_PAGES)return false;
        for(int j=y;j<y+sy;j++)for(int i=x;i<x+sx;i++)if(used[(page*r+j)*c+i])return false;
        return true;
    }
    /** First cell after the given one, in reading order over MAX_PAGES pages, where the spans fit; -1 when none. */
    private static int next(boolean[] used,int c,int r,int after,int sx,int sy){
        for(int at=Math.max(0,after+1);at<MAX_PAGES*r*c;at++)if(free(used,c,r,at,sx,sy))return at;
        return -1;
    }
    private static void mark(boolean[] used,int c,int r,int at,int sx,int sy){
        int x=at%c,y=at/c%r,page=at/(r*c);
        for(int j=y;j<y+sy;j++)for(int i=x;i<x+sx;i++)used[(page*r+j)*c+i]=true;
    }
    private static int clamp(int value,int min,int max){return Math.max(min,Math.min(max,value));}
    /** Trimmed, at most MAX_NAME characters without splitting a surrogate pair, "Folder" when blank. */
    private static String clean(String name){
        String n=name==null?"":name.trim();
        if(n.length()>MAX_NAME)n=n.substring(0,Character.isHighSurrogate(n.charAt(MAX_NAME-1))?MAX_NAME-1:MAX_NAME).trim();
        if(!wellFormed(n))n=new String(n.getBytes(StandardCharsets.UTF_8),StandardCharsets.UTF_8);
        return n.isEmpty()?"Folder":n;
    }
    /** False for a lone surrogate, which UTF-8 cannot carry, so the text would not survive a round trip. */
    private static boolean wellFormed(String s){
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(Character.isHighSurrogate(c)&&i+1<s.length()&&Character.isLowSurrogate(s.charAt(i+1)))i++;
            else if(Character.isSurrogate(c))return false;
        }
        return true;
    }
    /** Percent-encodes every UTF-8 byte outside printable ASCII, and '%', so a field never holds a space or line break. */
    private static String escape(String s){
        StringBuilder b=new StringBuilder(s.length());
        for(byte v:s.getBytes(StandardCharsets.UTF_8)){
            int c=v&255;
            if(c>' '&&c<0x7F&&c!='%')b.append((char)c);else b.append('%').append(HEX[c>>4]).append(HEX[c&15]);
        }
        return b.toString();
    }
    /** Reverses escape; null when a '%' is not followed by two hex digits. */
    private static String unescape(String s){
        if(s.indexOf('%')<0)return s;
        byte[] in=s.getBytes(StandardCharsets.UTF_8),out=new byte[in.length];int n=0;
        for(int i=0;i<in.length;i++){
            if(in[i]!='%'){out[n++]=in[i];continue;}
            if(i+2>=in.length)return null;
            int hi=Character.digit(in[i+1],16),lo=Character.digit(in[i+2],16);
            if(hi<0||lo<0)return null;
            out[n++]=(byte)(hi*16+lo);i+=2;
        }
        return new String(out,0,n,StandardCharsets.UTF_8);
    }
    /** Space or tab separated fields; a trailing carriage return is ignored. */
    private static String[] fields(String line){
        ArrayList<String> list=new ArrayList<>();int start=-1;
        for(int i=0;i<=line.length();i++){
            boolean gap=i==line.length()||line.charAt(i)==' '||line.charAt(i)=='\t'||line.charAt(i)=='\r';
            if(gap&&start>=0){list.add(line.substring(start,i));start=-1;}
            else if(!gap&&start<0)start=i;
        }
        return list.toArray(new String[0]);
    }
    /** Non-negative decimal int, or -1. */
    private static int number(String s){
        if(s.isEmpty()||s.length()>10)return -1;
        long v=0;
        for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c<'0'||c>'9')return -1;v=v*10+(c-'0');}
        return v>Integer.MAX_VALUE?-1:(int)v;
    }
    private static long utf8Length(String s){
        if(s.length()>MAX_BYTES)return s.length();
        long n=0;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c<0x80)n++;else if(c<0x800)n+=2;
            else if(Character.isHighSurrogate(c)&&i+1<s.length()&&Character.isLowSurrogate(s.charAt(i+1))){n+=4;i++;}
            else n+=3;
        }
        return n;
    }
}
