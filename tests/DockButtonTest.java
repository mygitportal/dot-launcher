package id.dot.launcher;
public final class DockButtonTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        check(DockLayout.visibleSlots(5,393,820,393,false,false,true)==5,"F7 five apps plus button");
        check(DockLayout.visibleSlots(6,393,820,393,false,false,true)==6,"F7 six apps plus button");
        check(DockLayout.visibleSlots(6,320,700,320,false,false,true)==4,"narrow screen reserves button");
        check(DockLayout.visibleSlots(6,320,700,320,false,false,false)==5,"no button restores slot");
        check(DockLayout.occupiedCells(5,true)==6,"drawer separate from storage");
        check(DockLayout.occupiedCells(5,false)==5,"no drawer cell, no extra cell");
        check(DockLayout.buttonInsertion(4)==2,"four apps center");
        check(DockLayout.buttonInsertion(5)==3,"five apps near center");
        check(DockLayout.buttonInsertion(6)==3,"six apps center");
        check(DockLayout.buttonInsertion(9)==5,"tablet near center");
        check(DockLayout.iconSize(349,7)<52,"compact icon on full row");
        DockModel model=new DockModel();model.limit(6);model.place("app",5,false);model.limit(4);
        check(model.get(5).equals("app"),"hidden slot preserved");
        model.limit(6);check(model.indexOf("app")==5,"slot stable when capacity returns");
        System.out.println("DockButton: "+n+" checks passed");
    }
}
