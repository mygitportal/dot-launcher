package id.dot.launcher;
public final class DrawerAccessTest {
    private static int n;
    private static void check(boolean b,String message){if(!b)throw new AssertionError(message);n++;}
    public static void main(String[] args){
        check(DrawerAccess.swipe(DrawerAccess.SWIPE),"swipe mode swipe enabled");
        check(!DrawerAccess.button(DrawerAccess.SWIPE),"swipe mode button disabled");
        check(!DrawerAccess.swipe(DrawerAccess.BUTTON),"button mode swipe disabled");
        check(DrawerAccess.button(DrawerAccess.BUTTON),"button mode button enabled");
        check(DrawerAccess.swipe(DrawerAccess.BOTH)&&DrawerAccess.button(DrawerAccess.BOTH),"both");
        for(int value:new int[]{-1,0,1,2,3,99})check(DrawerAccess.swipe(value)||DrawerAccess.button(value),"no lockout: "+value);
        check(DrawerAccess.sanitize(-1)==DrawerAccess.BOTH,"legacy default");
        check(DrawerAccess.searchVisible(true,false),"normal search");
        check(!DrawerAccess.searchVisible(false,false),"hidden search");
        check(DrawerAccess.searchVisible(false,true),"home search temporary");
        check(DrawerAccess.searchVisible(true,true),"both search");
        check(DrawerAccess.visibleQuery(false,false,"camera").equals(""),"no invisible query");
        check(DrawerAccess.visibleQuery(true,false,"camera").equals("camera"),"preserve visible query");
        check(DrawerAccess.visibleQuery(false,true,"camera").equals(""),"home search new session");
        check(DrawerAccess.visibleQuery(true,true,"camera").equals(""),"home search new session enabled");
        check(DrawerAccess.visibleQuery(true,false,null).equals(""),"null safe");
        System.out.println("DrawerAccess: "+n+" checks passed");
    }
}
