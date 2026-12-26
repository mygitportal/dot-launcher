package id.dot.launcher;
public final class LauncherOptionsTest {
    private static int n;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);n++;}
    public static void main(String[] args){
        check(LauncherOptions.sizeMode(-1)==1,"invalid old preference");
        check(LauncherOptions.sizeMode(3)==1,"invalid future preference");
        check(LauncherOptions.iconDp(1,4,393)==52,"default 4 columns");
        check(LauncherOptions.iconDp(1,5,393)==43,"default 5 columns");
        check(LauncherOptions.iconDp(0,4,393)==45,"small");
        check(LauncherOptions.iconDp(2,4,393)==59,"large");
        check(LauncherOptions.iconDp(2,5,393)==50,"large 5");
        check(LauncherOptions.iconDp(2,5,280)<50,"narrow screen bounded");
        check(LauncherOptions.tileDp(52,true,1)==84,"normal tile");
        check(LauncherOptions.tileDp(59,true,2)==105,"large icon/font");
        check(LauncherOptions.tileDp(36,false,1)>=48,"no labels minimum target");
        check(LauncherOptions.tileDp(52,false,1)==68,"compact row");
        check(LauncherOptions.retryDelay(1)==2000,"first retry");
        check(LauncherOptions.retryDelay(2)==4000,"second retry");
        check(LauncherOptions.retryDelay(3)==8000,"third retry");
        check(LauncherOptions.retryDelay(4)==0,"stop retries");
        check(LauncherOptions.retryDelay(0)==0,"success");
        check(LauncherPalette.get(3).surface==0xff000000,"AMOLED surface");
        check(LauncherPalette.migrate(3,false)==3,"AMOLED persists");
        System.out.println("LauncherOptions: "+n+" checks passed");
    }
}
