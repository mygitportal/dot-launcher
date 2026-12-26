package id.dot.launcher;

public final class DrawerFoldersTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        DrawerFolders f=new DrawerFolders();
        check(f.add("1","  Kerja  ","a")&&f.get("1").name.equals("Kerja"),"create with trimmed name");
        f.add("1","ignored","b");check(f.get("1").apps.size()==2&&f.get("1").name.equals("Kerja"),"add to existing");
        f.add("2","Game","a");check(f.of("a").id.equals("2")&&!f.get("1").apps.contains("a"),"one folder per app");
        f.add("2","Game","b");check(f.get("1")==null,"emptied folder removed");
        check(f.remove("a")&&f.remove("b")&&f.all().isEmpty()&&!f.remove("b"),"remove");
        for(int i=0;i<DrawerFolders.MAX_APPS;i++)f.add("3","Full","app"+i);
        f.add("4","Other","x");
        check(!f.add("3","Full","x")&&f.of("x").id.equals("4"),"full folder keeps app in place");
        check(f.all().get(0).name.equals("Full"),"sorted by name");
        f.rename("4","");check(f.get("4").name.equals("Folder"),"blank name");
        f.delete("4");check(f.of("x")==null,"delete");
        check(!f.add("","n","a")&&!f.add("5","n",""),"invalid ignored");
        DrawerFolders g=new DrawerFolders();g.add("1","A","x");g.add("2","B","y");
        g.set("1","New",java.util.Arrays.asList("y","z"));
        check(g.get("1").name.equals("New")&&g.get("1").apps.size()==2&&!g.get("1").apps.contains("x")&&g.get("2")==null,"set replaces and moves");
        g.set("1","New",java.util.Collections.emptyList());check(g.get("1")==null,"empty selection deletes");
        DockModel dock=new DockModel();dock.place("a",0,false);dock.folderDrop("b",0);dock.place("c",1,false);String id=dock.get(0);
        dock.setFolderApps(id,java.util.Arrays.asList("b","c"));
        check(dock.folder(id).apps.size()==2&&!dock.folder(id).apps.contains("a")&&dock.get(1).isEmpty(),"dock set moves from slot");
        dock.setFolderApps(id,java.util.Collections.emptyList());check(dock.folder(id)==null&&dock.get(0).isEmpty(),"empty dock folder removed");
        System.out.println("DrawerFolders: "+n+" checks passed");
    }
}
