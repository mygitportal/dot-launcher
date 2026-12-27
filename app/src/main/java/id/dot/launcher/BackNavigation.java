package id.dot.launcher;

import android.window.BackEvent;
import android.window.OnBackAnimationCallback;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

/**
 * Back on API 33+, where the manifest opts in to OnBackInvokedCallback and the platform no longer calls onBackPressed or
 * sends KEYCODE_BACK. One callback on the activity's dispatcher runs MainActivity.handleBack. On API 34+ it is an
 * OnBackAnimationCallback, so a gesture's start and end are known. MainActivity creates this class on API 33+ only;
 * the API 33 and 34 types appear nowhere else, and the API 34 ones only in Api34.
 */
final class BackNavigation {
    private final MainActivity activity;
    private final OnBackInvokedCallback callback;

    private BackNavigation(MainActivity activity){
        this.activity=activity;
        callback=android.os.Build.VERSION.SDK_INT>=34?Api34.screen(this):this::invoked;
    }
    /** Registers at PRIORITY_DEFAULT once the launcher started: above the activity's own default, below the keyboard's. */
    static BackNavigation register(MainActivity activity){
        BackNavigation back=new BackNavigation(activity);
        activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,back.callback);
        return back;
    }
    /** After a failed start (the platform handles Back again, as super.onBackPressed did) and in onDestroy. */
    void unregister(){
        try{activity.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(callback);}catch(RuntimeException ignored){}
    }

    private boolean boosted;

    void started(int swipeEdge,float touchY){
        // Android 15+ keeps sending a back swipe to the window for DecorView to read: Gestures lets go of it first.
        activity.gestures.yieldToBack();
        // The gesture's touches go to the system, so the touch-down boost of Gestures does not run.
        activity.mainHandler.removeCallbacks(activity.relaxRefreshRate);activity.applyRefreshRate(activity.smoothRate());boosted=true;
    }
    void progressed(float progress,float touchY){}
    void cancelled(){relax();}
    void invoked(){relax();activity.backInvoked();}
    /** After a gesture that boosted the refresh rate: relaxed with Gestures' touch-up delay, as a finger lifting would. */
    private void relax(){
        if(!boosted)return;
        boosted=false;activity.mainHandler.removeCallbacks(activity.relaxRefreshRate);activity.mainHandler.postDelayed(activity.relaxRefreshRate,Gestures.RELAX_DELAY_MS);
    }

    /** The API 34 callback types. Nothing here is loaded below API 34. */
    private static final class Api34 {
        private Api34(){}
        static OnBackInvokedCallback screen(final BackNavigation back){
            return new OnBackAnimationCallback(){
                @Override public void onBackStarted(BackEvent e){back.started(e.getSwipeEdge(),e.getTouchY());}
                @Override public void onBackProgressed(BackEvent e){back.progressed(e.getProgress(),e.getTouchY());}
                @Override public void onBackCancelled(){back.cancelled();}
                @Override public void onBackInvoked(){back.invoked();}
            };
        }
    }
}
