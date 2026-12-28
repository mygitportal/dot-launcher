package id.dot.launcher;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Swipe turun buka notifikasi (pref notification_swipe, off by default): a downward swipe on an empty part of Home opens
 * the notification panel. StatusBarManager.expandNotificationsPanel is hidden but on Android's unsupported list, so an
 * app may call it; it needs only EXPAND_STATUS_BAR, a normal permission granted at install. No ADB, no Accessibility.
 * It is not public API, so a system update may stop it: a refusal says so once per process instead of failing silently.
 */
final class NotificationShade extends Ui {
    NotificationShade(MainActivity activity){super(activity);}
    /** StatusBarManager.expandNotificationsPanel, looked up once per process. */
    private static Method expand;private static boolean looked;
    private boolean refusalShown;
    private static synchronized Method method(Object service){
        if(!looked){looked=true;try{expand=service.getClass().getMethod("expandNotificationsPanel");}catch(NoSuchMethodException|RuntimeException|LinkageError blocked){expand=null;}}
        return expand;
    }
    /** Opens the notification panel; false, with a message the first time, when the system has no way or refuses. */
    boolean open(){
        try{
            Object service=activity.getSystemService("statusbar");
            Method m=service==null?null:method(service);
            if(m==null)throw new IllegalStateException("expandNotificationsPanel unavailable");
            m.invoke(service);return true;
        }catch(InvocationTargetException|IllegalAccessException|RuntimeException|LinkageError refused){
            android.util.Log.w("DotLauncher","Notification panel refused",refused instanceof InvocationTargetException?((InvocationTargetException)refused).getCause():refused);
            if(!refusalShown){refusalShown=true;toast("HyperOS tidak mengizinkan Dot membuka panel notifikasi.");}
            return false;
        }
    }
}
