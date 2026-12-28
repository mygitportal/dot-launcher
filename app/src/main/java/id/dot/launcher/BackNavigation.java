package id.dot.launcher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.window.BackEvent;
import android.window.OnBackAnimationCallback;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

/**
 * Back on API 33+, where the manifest opts in to OnBackInvokedCallback and the platform no longer calls onBackPressed or
 * sends KEYCODE_BACK. One callback on the activity's dispatcher runs MainActivity.handleBack. On API 34+ it is an
 * OnBackAnimationCallback: leaving Settings or the Drawer, activity.root follows the gesture as a shrinking, rounded card
 * over the screen it goes back to, and a commit swaps the card for a short entrance of that screen. Sheets register
 * their own callback (Sheet). MainActivity creates this class on API 33+ only and Ui creates Sheet on API 34+ only;
 * the API 33 and 34 types appear nowhere else, and the API 34 ones only in Api34.
 */
final class BackNavigation {
    private final MainActivity activity;
    private final OnBackInvokedCallback callback;
    private final float density;

    private BackNavigation(MainActivity activity){
        this.activity=activity;density=activity.getResources().getDisplayMetrics().density;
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
        interrupt(true);
        try{activity.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(callback);}catch(RuntimeException ignored){}
    }

    // One gesture, from onBackStarted to onBackInvoked or onBackCancelled. A back key sends no progress in between.
    private boolean started,allowed,skipInvoke,boosted,darken;
    private int target,edge;
    private float startY,dy,amount,radius;
    /**
     * The root shown as a card, with what it had before; null while nothing is changed. filled: the root was transparent
     * and shows BackProgress.cardFill until the card ends, savedBackground is its own background.
     */
    private View card;private ViewOutlineProvider savedOutline;private boolean savedClip,filled;private android.graphics.drawable.Drawable savedBackground;
    private ValueAnimator settle;
    /** The root running the entrance after a commit. */
    private View entering;
    private final ViewOutlineProvider rounded=new ViewOutlineProvider(){
        @Override public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),radius);}
    };

    void started(int swipeEdge,float touchX,float touchY){
        finishVisuals();
        started=true;skipInvoke=false;edge=swipeEdge;startY=touchY;dy=0;
        target=activity.backTarget();
        // Android 15+ keeps sending a back swipe to the window for DecorView to read: Gestures lets go of it first (it
        // usually has already, on the move where the system started Back). A back key at the Home root changes nothing,
        // so a finger the other hand still has down keeps its touch.
        if(BackProgress.yieldsTouch(target,BackProgress.keyBack(swipeEdge,touchX,touchY,android.os.Build.VERSION.SDK_INT)))activity.gestures.yieldToBack();
        // The gesture's touches go to the system, so the touch-down boost of Gestures does not run. A touch that is still
        // Dot's keeps the boost it got, and its release relaxes it.
        boosted=!activity.gestures.touchActive();
        if(boosted){activity.mainHandler.removeCallbacks(activity.relaxRefreshRate);activity.applyRefreshRate(activity.smoothRate());}
        allowed=BackProgress.previews(target)&&activity.motionEnabled()&&activity.visible&&activity.root!=null&&activity.screenHost!=null;
    }
    void progressed(float progress,float touchY){
        if(!started||!allowed)return;
        dy=touchY-startY;float a=BackProgress.amount(progress);
        if(card==null&&(a<BackProgress.MIN_AMOUNT||!prepare()))return;
        apply(a);
    }
    void cancelled(){
        started=false;allowed=false;skipInvoke=false;relax();
        if(card!=null)settleBack();
    }
    void invoked(){
        boolean shown=card!=null,skip=skipInvoke;
        started=false;allowed=false;skipInvoke=false;relax();
        if(skip){finishVisuals();return;}
        if(!shown){activity.backInvoked();return;}
        stopSettle();
        View old=card;
        // The card replaces this screen's usual entrance (enterMotion), and screen switches leave it to this method.
        activity.backCommit=true;
        try{activity.backInvoked();}finally{activity.backCommit=false;}
        if(activity.root==old){settleBack();return;}
        restoreCard();
        View now=activity.root;
        if(now!=null&&activity.motionEnabled()&&activity.visible)enter(now);
    }

    /** activateScreen: a screen switch in the middle of a gesture (a re-render) ends the card at once. */
    void screenSwitched(){if(!activity.backCommit)interrupt(false);}
    /**
     * Snaps every back visual to rest now: card, spring and entrance. skip: a dialog or sheet opened, or the activity
     * paused or got a new intent, so the commit of a gesture under way does nothing. Otherwise it commits without a card.
     */
    void interrupt(boolean skip){
        if(started){allowed=false;if(skip)skipInvoke=true;}
        finishVisuals();
    }

    private boolean prepare(){
        View r=activity.root;
        if(r==null||activity.screenHost==null||!r.isAttachedToWindow()||r.getWidth()==0||r.getHeight()==0){allowed=false;return false;}
        card=r;savedOutline=r.getOutlineProvider();savedClip=r.getClipToOutline();
        r.setOutlineProvider(rounded);r.setClipToOutline(true);
        // Behind the card: the backdrop of the screen Back goes to, or a slightly darker plain colour.
        darken=target==BackProgress.SETTINGS_PAGE||!activity.wallpapers.previewBackdrop(target==BackProgress.SETTINGS_TO_DRAWER);
        // A transparent screen (the Drawer with the wallpaper, Home over the sky) over that backdrop would be only its
        // icons shrinking over the same image: it gets a translucent surface while it is the card. A new drawable, because
        // setBackgroundColor would recolour the saved one.
        filled=!darken&&Wallpapers.transparent(r);
        if(filled){savedBackground=r.getBackground();r.setBackground(new android.graphics.drawable.ColorDrawable(BackProgress.cardFill(activity.ui.surface())));}
        return true;
    }
    private void apply(float a){
        View r=card;amount=a;
        float s=BackProgress.scale(a);r.setScaleX(s);r.setScaleY(s);
        r.setTranslationX(BackProgress.shiftX(a,edge,r.getWidth(),density));r.setTranslationY(BackProgress.shiftY(a,dy,r.getHeight(),density));
        radius=BackProgress.corner(a,density);r.invalidateOutline();
        // Something repainted the host meanwhile (a wallpaper result's applyBackdrop): the preview comes back, or, with no
        // backdrop left to show, the plain colour takes over.
        if(!darken&&activity.screenHost.getBackground()!=activity.backdrop&&!activity.wallpapers.previewBackdrop(target==BackProgress.SETTINGS_TO_DRAWER))darken=true;
        if(darken)activity.screenHost.setBackgroundColor(BackProgress.behind(activity.ui.surface(),a));
    }
    /** Cancel: the card springs back to the full screen, then the outline, clip and host background are restored. */
    private void settleBack(){
        stopSettle();
        if(amount<=0f){restoreCard();return;}
        final View r=card;
        final ValueAnimator spring=spring(amount,.9f,500,activity.motionStyle);
        spring.addUpdateListener(x->{if(settle==x&&card==r)apply(Math.max(0f,(float)x.getAnimatedValue()));});
        spring.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator x){if(settle==x){settle=null;restoreCard();}}});
        settle=spring;spring.start();
    }
    private void stopSettle(){ValueAnimator s=settle;settle=null;if(s!=null)s.cancel();}
    private void restoreCard(){
        View r=card;if(r==null)return;
        card=null;amount=0;radius=0;
        r.setScaleX(1f);r.setScaleY(1f);r.setTranslationX(0f);r.setTranslationY(0f);
        r.setOutlineProvider(savedOutline);r.setClipToOutline(savedClip);r.invalidateOutline();savedOutline=null;
        // Before applyBackdrop, which reads the root's own (transparent) background when the card ends on its screen.
        if(filled){filled=false;r.setBackground(savedBackground);savedBackground=null;}
        activity.wallpapers.applyBackdrop(activity.root);
    }
    /** The screen Back went to grows in from the card instead of its own entrance. */
    private void enter(View v){
        stopEntrance();
        entering=v;v.setAlpha(BackProgress.ENTER_ALPHA);v.setScaleX(BackProgress.ENTER_SCALE);v.setScaleY(BackProgress.ENTER_SCALE);
        android.view.ViewPropertyAnimator in=activity.ui.spring(v,.9f,600,0).alpha(1f).scaleX(1f).scaleY(1f).withLayer().withEndAction(()->{if(entering==v)entering=null;});
        activity.diagnostics.transition(TransitionStats.BACK,in.getDuration());in.start();
    }
    private void stopEntrance(){
        View v=entering;if(v==null)return;
        entering=null;v.animate().cancel();v.setAlpha(1f);v.setScaleX(1f);v.setScaleY(1f);
    }
    private void finishVisuals(){stopSettle();restoreCard();stopEntrance();}
    /** After a gesture that boosted the refresh rate: relaxed with the touch-up delay, as a finger lifting would. */
    private void relax(){
        if(!boosted)return;
        boosted=false;activity.mainHandler.removeCallbacks(activity.relaxRefreshRate);activity.mainHandler.postDelayed(activity.relaxRefreshRate,MainActivity.RELAX_REFRESH_MS);
    }
    /** A ValueAnimator from the given amount to 0 on the same spring curve as Ui.spring, Gaya gerak included. */
    private static ValueAnimator spring(float from,float damping,float stiffness,int style){
        SpringCurve curve=new SpringCurve(MotionStyle.damping(damping,style),MotionStyle.stiffness(stiffness,style),0);
        ValueAnimator a=ValueAnimator.ofFloat(from,0f);a.setDuration(curve.durationMs());a.setInterpolator(curve::interpolate);return a;
    }

    /**
     * A sheet's own callback (API 34+) on the dialog's dispatcher at PRIORITY_DEFAULT, above Dialog's own default, which
     * Dialog.onStart registers at PRIORITY_SYSTEM. The gesture scales the sheet toward 0.9, a bottom sheet anchored at its
     * bottom centre and a popup around its centre; a commit runs the sheet's cancel() animation from there, a cancel
     * springs back. Only scale and pivot change, so the bar's drag and the open and close animations (translation, alpha)
     * are never interrupted.
     */
    static final class Sheet {
        private final MainActivity activity;private final Ui.SheetDialog dialog;private final OnBackInvokedCallback callback;private final float density;
        /** active: this gesture scales the sheet; changed: scale or pivot differ from rest because of it. */
        private boolean active,changed;private float amount;private ValueAnimator settle;
        Sheet(MainActivity activity,Ui.SheetDialog dialog){
            this.activity=activity;this.dialog=dialog;density=activity.getResources().getDisplayMetrics().density;
            callback=Api34.sheet(this);
            dialog.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,callback);
        }
        /** Dialog.onStop: the sheet is going away. */
        void unregister(){
            active=false;stop();rest();
            try{dialog.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(callback);}catch(RuntimeException ignored){}
        }
        void started(){
            stop();rest();
            View box=dialog.box;
            // An open or close animation that scales (the popup's) is left alone; the sheet just closes on commit.
            active=box!=null&&dialog.isShowing()&&!dialog.closing&&activity.motionEnabled()&&box.getWidth()>0&&box.getHeight()>0&&box.getScaleX()==1f&&box.getScaleY()==1f;
        }
        void progressed(float progress){
            if(!active)return;
            if(dialog.closing||!dialog.isShowing()){active=false;return;}
            float a=BackProgress.amount(progress);
            if(changed||a>=BackProgress.MIN_AMOUNT)apply(a);
        }
        void cancelled(){
            if(!active)return;
            active=false;stop();
            if(amount<=0f||dialog.closing){rest();return;}
            final ValueAnimator spring=BackNavigation.spring(amount,.9f,500,activity.motionStyle);
            spring.addUpdateListener(x->{
                if(settle!=x)return;
                // A close that starts meanwhile animates from wherever the sheet is.
                if(dialog.closing||!dialog.isShowing()){stop();return;}
                apply(Math.max(0f,(float)x.getAnimatedValue()));
            });
            spring.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator x){if(settle==x){settle=null;rest();}}});
            settle=spring;spring.start();
        }
        void invoked(){
            active=false;stop();
            if(dialog.isShowing()&&!dialog.closing)dialog.cancel();
        }
        private void apply(float a){
            View box=dialog.box;
            if(!changed){changed=true;if(!dialog.popup){box.setPivotX(box.getWidth()/2f);box.setPivotY(BackProgress.sheetPivotY(box.getHeight(),density));}}
            amount=a;float s=BackProgress.scale(a);box.setScaleX(s);box.setScaleY(s);
        }
        private void stop(){ValueAnimator s=settle;settle=null;if(s!=null)s.cancel();}
        /** Undoes this gesture's scale and pivot, unless the sheet is closing: its animation goes on from the current scale. */
        private void rest(){
            View box=dialog.box;amount=0;
            if(!changed||box==null||dialog.closing)return;
            changed=false;box.setScaleX(1f);box.setScaleY(1f);if(!dialog.popup)box.resetPivot();
        }
    }

    /** The API 34 callback types. Nothing here is loaded below API 34. */
    private static final class Api34 {
        private Api34(){}
        static OnBackInvokedCallback screen(final BackNavigation back){
            return new OnBackAnimationCallback(){
                @Override public void onBackStarted(BackEvent e){back.started(e.getSwipeEdge(),e.getTouchX(),e.getTouchY());}
                @Override public void onBackProgressed(BackEvent e){back.progressed(e.getProgress(),e.getTouchY());}
                @Override public void onBackCancelled(){back.cancelled();}
                @Override public void onBackInvoked(){back.invoked();}
            };
        }
        static OnBackInvokedCallback sheet(final Sheet sheet){
            return new OnBackAnimationCallback(){
                @Override public void onBackStarted(BackEvent e){sheet.started();}
                @Override public void onBackProgressed(BackEvent e){sheet.progressed(e.getProgress());}
                @Override public void onBackCancelled(){sheet.cancelled();}
                @Override public void onBackInvoked(){sheet.invoked();}
            };
        }
    }
}
