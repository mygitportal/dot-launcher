package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * Swipe turun buka notifikasi: off until chosen, backed up, a downward swipe on Home only (not the Drawer, the Dock, a
 * widget or a Home that scrolls), released past the commit distance, and one hidden call: expandNotificationsPanel.
 * Run from the repository root.
 */
public final class NotificationShadeTest {
    private static int n;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}

    public static void main(String[] args)throws Exception{
        String J="app/src/main/java/id/dot/launcher/";
        String shade=read(J+"NotificationShade.java"),gestures=read(J+"Gestures.java"),main=read(J+"MainActivity.java"),settings=read(J+"SettingsScreen.java");

        // Off until the owner turns it on; backed up like the other switches.
        check(main.contains("boolean notificationSwipe=false;")&&main.contains("notificationSwipe=prefs.getBoolean(\"notification_swipe\",false);"),"off by default");
        check(BackupRules.type("notification_swipe")=='b',"backed up as a boolean");
        check(settings.contains("toggle(\"Swipe turun buka notifikasi\",activity.notificationSwipe,")&&settings.contains("putBoolean(\"notification_swipe\",v)"),"the switch in Home & Dock");

        // One hidden method, by name, looked up once; a refusal says so once instead of failing silently.
        Matcher refl=Pattern.compile("\\.(getMethod|getDeclaredMethod|invoke|forName|getDeclaredField|getField)\\(").matcher(shade);List<String> calls=new ArrayList<>();while(refl.find())calls.add(refl.group(1));
        check(calls.equals(Arrays.asList("getMethod","invoke")),"reflection in NotificationShade: "+calls);
        check(shade.contains("getMethod(\"expandNotificationsPanel\")")&&shade.contains("if(!looked){looked=true;"),"expandNotificationsPanel only, looked up once");
        check(shade.contains("getSystemService(\"statusbar\")"),"the status bar service");
        check(shade.contains("if(!refusalShown){refusalShown=true;toast("),"a refusal is said once per process");

        // The gesture: Home only, away from the Dock and from what scrolls or is a widget, downward, released past the commit.
        String shadeRule=gestures.substring(gestures.indexOf("private boolean eligibleShade(MotionEvent e){"));shadeRule=shadeRule.substring(0,shadeRule.indexOf("\n    }")+6);
        check(shadeRule.contains("if(!activity.notificationSwipe||activity.drawer||")&&shadeRule.contains("||activity.homeDockTouchDown)return false;"),"the switch first; Home only, not the Dock slots");
        check(shadeRule.contains("if(on(activity.dock,x,y)||!activity.gridHome.swipeUpAllowed(x,y))return false;"),"not the Dock bar, a widget or the grid in edit mode");
        check(shadeRule.contains("if(on(activity.homeScroll,x,y)&&(activity.homeScroll.canScrollVertically(-1)||activity.widgets.touches(x,y)))return false;"),"Klasik's middle only at the top of its scroll and off its widget");
        check(gestures.contains("return DrawerAccess.swipe(activity.drawerAccess)&&homeSwipe(e);"),"swipe up keeps its own rule and shares Home's area");
        String home=gestures.substring(gestures.indexOf("private boolean homeSwipe(MotionEvent e){"));home=home.substring(0,home.indexOf("\n    }")+6);
        check(home.contains("activity.gridHome.swipeUpAllowed(e.getRawX(),e.getRawY())")&&home.contains("activity.homeScroll.canScrollVertically(1)")&&home.contains("activity.widgetId>=0"),"not on a widget, the grid in edit mode or a Home that scrolls");
        int down=gestures.indexOf("activity.homeDockTouchDown=dockAt>=0;"),reset=gestures.indexOf("resetGesture();activity.resetMotion(activity.screen);"),set=gestures.indexOf("shadeCandidate=eligibleShade(e);");
        check(down>0&&down<reset&&reset<set,"decided on the down, after the Dock check and the reset");
        check(gestures.contains("||activity.pageCandidate||shadeCandidate;"),"it makes the touch a gesture candidate");
        int up=gestures.indexOf("activity.verticalCandidate&&MotionPolicy.vertical(dx,dy,gestureDirection,slop)"),mine=gestures.indexOf("shadeCandidate&&MotionPolicy.vertical(dx,dy,1,slop)"),reject=gestures.indexOf("Lock to native vertical scrolling");
        check(up>0&&up<mine&&mine<reject,"tried after the swipe up and before the hand-back to scrolling");
        check(gestures.contains("boolean commit=MotionPolicy.commit(dx,dy,1,speed);")&&gestures.contains("if(commit){if(action==MotionEvent.ACTION_MOVE)activity.consumeGesture=true;activity.shade.open();}"),"opens once the pull is long enough, or on a fast release; the rest is swallowed");
        check(read(J+"Widgets.java").contains("boolean touches(float rawX,float rawY){"),"Klasik's widget is known by its place on screen");
        check(shade.contains("private static boolean refusalShown;")&&shade.contains("Matikan di Pengaturan → Home & Dock."),"the refusal says once per process where to turn it off");
        check(gestures.contains("activity.pageCandidate=false;shadeCandidate=false;shadeDragging=false;"),"every reset clears it");
        // Commit geometry: the same as the Drawer's close swipe.
        check(MotionPolicy.commit(0,80,1,0)&&!MotionPolicy.commit(0,40,1,100)&&MotionPolicy.commit(0,30,1,700)&&!MotionPolicy.commit(60,72,1,900)&&!MotionPolicy.commit(0,-80,1,-900),"commit: 72 dp, or 28 dp fast, downward and mostly vertical");
        System.out.println("NotificationShade: "+n+" checks passed");
    }
}
