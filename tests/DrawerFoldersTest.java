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
        System.out.println("DrawerFolders: "+n+" checks passed");
    }
}
