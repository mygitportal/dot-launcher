package id.dot.launcher;
import java.util.Arrays;
public final class DockUx32Test {
    private static int n;
    private static void check(boolean x,String desc){if(!x)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        DockModel d=new DockModel();d.limit(5);check(d.limit()==5,"five slots");
        d.restore(new String[]{"a","b","c","d"});check(d.get(4).isEmpty(),"migration slot five empty");
        check(d.place("e",4,false),"add fifth");d.limit(4);check(d.get(4).equals("e")&&d.firstEmpty()<0,"hidden slot retained");d.limit(6);check(d.get(4).equals("e"),"restored slot");
        check(d.folderDrop("f",0),"create folder");DockModel.Folder f=d.folder(d.get(0));check(f!=null&&f.apps.equals(Arrays.asList("a","f")),"folder members");
        check(d.folderDrop("b",0)&&d.get(1).isEmpty()&&f.apps.contains("b"),"move into folder");
        check(!d.folderDrop("b",0),"no duplicate");check(d.remove("b")&&!f.apps.contains("b"),"remove folder member");
        check(d.place("a",1,false)&&!f.apps.contains("a"),"move member to empty");check(d.remove("f")&&d.get(0).isEmpty(),"empty folder clears slot");
        check(DockLayout.visibleSlots(5,393,820,393,false,false)==5,"F7 5");
        check(DockLayout.visibleSlots(6,320,700,320,false,false)==5,"small screen keeps target");
        check(DockLayout.visibleSlots(9,800,1100,800,false,false)==7,"tablet max7");
        check(DockLayout.visibleSlots(9,1000,1200,1000,false,false)==9,"large9");
        check(DockLayout.visibleSlots(6,820,380,380,true,false)<=6,"landscape bound");
        check(DockLayout.dockHeight(false)==80&&DockLayout.dockHeight(true)==96,"height");
        check(DockLayout.dockWidth(800)==560&&DockLayout.dockWidth(1000)==640,"width caps");
        check((DockLayout.opaqueBlend(0xFF202020,0xFF101010,80)>>>24)==255,"opaque blend");
        check(ProfileKey.key("pkg/.Main",true,0).equals("pkg/.Main"),"old key stable");
        check(!ProfileKey.key("pkg/.Main",false,42).equals(ProfileKey.key("pkg/.Main",true,0)),"profile distinguish");
        check(!ProfileKey.key("pkg/.Main",false,42).equals(ProfileKey.key("pkg/.Main",false,43)),"profiles distinguish");
        check(ProfileKey.additional(ProfileKey.key("pkg/.Main",false,42)),"profile key");
        check(ProfileKey.component(ProfileKey.key("pkg/.Main",false,42)).equals("pkg/.Main"),"component decode");
        check(ProfileKey.key("pkg/.Main",false,-1).isEmpty(),"unknown profile excluded");
        System.out.println("DockUx32: "+n+" checks passed");
    }
}
