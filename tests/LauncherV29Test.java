package id.dot.launcher;
public final class LauncherV29Test {
    private static int n;
    private static void check(boolean value,String desc){if(!value)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        int full=DrawerTabs.DEFAULT_MASK;
        check(DrawerTabs.visible(full).length==4,"four tabs");
        check(DrawerTabs.next(2,-1,full)==3,"recent to category");
        check(DrawerTabs.next(3,-1,full)==3,"edge no wrap");
        check(DrawerTabs.next(3,1,full)==2,"back from category");
        int mask=DrawerTabs.toggle(full,DrawerTabs.FAVORITES,false);
        check(DrawerTabs.next(0,-1,mask)==2,"skip disabled favorite");
        check(DrawerTabs.next(2,1,mask)==0,"reverse skip");
        check(DrawerTabs.fallback(mask,1)==0,"disabled fallback");
        mask=DrawerTabs.toggle(mask,DrawerTabs.RECENT,false);
        check(DrawerTabs.next(0,-1,mask)==3,"skip two hidden");
        mask=DrawerTabs.toggle(mask,DrawerTabs.CATEGORIES,false);
        check(DrawerTabs.visible(mask).length==1,"all only");
        check(DrawerTabs.next(0,-1,mask)==0,"single tab stable");
        check(DrawerTabs.enabled(DrawerTabs.toggle(mask,0,false),0),"all always present");
        check(DrawerTabs.visible(0).length==1,"invalid mask safe");
        check(AppCategories.androidCategory(0,"example")==AppCategories.GAMES,"game metadata");
        check(AppCategories.androidCategory(4,"example")==AppCategories.SOCIAL,"social metadata");
        check(AppCategories.androidCategory(7,"example")==AppCategories.PRODUCTIVITY,"productivity");
        check(AppCategories.androidCategory(-1,"example")==AppCategories.OTHER,"unknown");
        check(AppCategories.androidCategory(-1,"com.android.settings")==AppCategories.TOOLS,"known system");
        check(AppCategories.matches(AppCategories.ALL,AppCategories.GAMES),"all category");
        check(!AppCategories.matches(AppCategories.GAMES,AppCategories.SOCIAL),"category filter");
        check(AppCategories.label(AppCategories.ALL).equals("Semua kategori"),"category label");
        LaunchStats launch=new LaunchStats();
        check(launch.allow("a",100),"first launch");check(!launch.allow("a",200),"rapid duplicate");check(launch.allow("b",210),"different app");
        launch.record(1_000_000,true,true);launch.record(2_000_000,false,true);launch.record(0,false,false);
        check(launch.allow("b",215),"retry after failure");
        check(launch.summary().contains("Native: 1")&&launch.summary().contains("fallback: 1")&&launch.summary().contains("gagal: 1"),"dispatch paths");
        check(launch.summary().contains("tap ganda dihindari: 1")&&launch.summary().contains("P95 2.00 ms"),"dispatch metric");
        launch.resetGate();check(launch.allow("b",220),"resume reset gate");
        FrameStats f=new FrameStats();
        f.addDetailed(10_000_000,0,8_000_000,false,2_000_000,1_000_000,4_000_000);
        f.addDetailed(7_000_000,0,8_000_000,false,1_000_000,1_000_000,3_000_000);
        f.addDetailed(30_000_000,0,8_000_000,true,5_000_000,2_000_000,-1);
        String r=f.summary();check(r.contains("Deadline terlewat: 1/2")&&r.contains("first draw 1"),"deadline exclude first");
        check(r.contains("GPU: 4.00 ms"),"gpu available");
        check(r.contains("layout: 5.00 ms"),"layout p95");
        System.out.println("LauncherV29: "+n+" checks passed");
    }
}
