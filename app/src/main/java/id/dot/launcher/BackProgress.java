package id.dot.launcher;

import java.util.function.BooleanSupplier;

/**
 * Predictive back without platform types. target() is where Back goes from the launcher state, in the order
 * MainActivity.handleBack checks it. The rest maps a back gesture to the screen card, the colour behind it and a sheet's
 * scale: progress runs 0..1 as BackEvent reports it, amount() decelerates it, and every transform is the identity at
 * amount 0. BackNavigation applies the values; tests/BackProgressTest checks them.
 */
final class BackProgress {
    private BackProgress(){}

    /** The error screen after a failed start: the platform's own back, as Activity.onBackPressed does it. */
    static final int SYSTEM=0;
    /** A drag and drop is running and owns the screen and the Dock edit state; Back is dropped, not applied after the drop. */
    static final int BUSY=1;
    /** A Settings detail page goes to the Settings hub; the hub goes where Settings was opened from. */
    static final int SETTINGS_PAGE=2,SETTINGS_TO_DRAWER=3,SETTINGS_TO_HOME=4;
    static final int DRAWER_TO_HOME=5,EXIT_GRID_EDIT=6,EXIT_DOCK_EDIT=7;
    /** Home while Dot is not the default launcher (the preview opened from SetupActivity): close it. */
    static final int FINISH=8;
    /** Home of the default launcher: Back is consumed and nothing happens. */
    static final int STAY=9;

    /** defaultHome is asked only at the Home root, as before: it may cost a role query. */
    static int target(boolean startupFailed,boolean dragging,boolean settingsOpen,int settingsPage,boolean settingsFromDrawer,
                      boolean drawer,boolean gridEditing,boolean dockEdit,BooleanSupplier defaultHome){
        if(startupFailed)return SYSTEM;
        if(dragging)return BUSY;
        if(settingsOpen)return settingsPage!=0?SETTINGS_PAGE:settingsFromDrawer?SETTINGS_TO_DRAWER:SETTINGS_TO_HOME;
        if(drawer)return DRAWER_TO_HOME;
        if(gridEditing)return EXIT_GRID_EDIT;
        if(dockEdit)return EXIT_DOCK_EDIT;
        return defaultHome.getAsBoolean()?STAY:FINISH;
    }
    /** Targets that leave Settings or the Drawer for another screen; only these follow the gesture. */
    static boolean previews(int target){return target==SETTINGS_PAGE||target==SETTINGS_TO_DRAWER||target==SETTINGS_TO_HOME||target==DRAWER_TO_HOME;}
    /** Whether going there changes launcher state, so a touch that is still down has to end first. */
    static boolean changesState(int target){return target!=SYSTEM&&target!=BUSY&&target!=STAY;}

    /**
     * Swipe edges with BackEvent's values; EDGE_NONE is BackEvent.EDGE_NONE (API 36). Anything other than LEFT and RIGHT
     * (a back key or button) has no side.
     */
    static final int EDGE_LEFT=0,EDGE_RIGHT=1,EDGE_NONE=2;
    /**
     * Whether onBackStarted comes from a back key (3-button bar, keyboard, TalkBack) and not from a swipe. ViewRootImpl
     * starts a key's back with BackEvent(0, 0, 0, EDGE_NONE) on Android 16, and with EDGE_LEFT at 0,0 on Android 14 and
     * 15, where no swipe can start at that corner.
     */
    static boolean keyBack(int swipeEdge,float touchX,float touchY,int sdk){
        return swipeEdge==EDGE_NONE||sdk<=35&&swipeEdge==EDGE_LEFT&&touchX==0f&&touchY==0f;
    }
    /**
     * Whether a back that starts now ends the touch a finger still has on the screen (Gestures.yieldToBack). A swipe always
     * does: the swipe is that touch, or the system is about to take it. A key at the Home root (STAY) changes nothing, so
     * the other hand keeps its page swipe or held icon.
     */
    static boolean yieldsTouch(int target,boolean key){return !(key&&target==STAY);}

    /**
     * The back swipe as SystemUI's EdgeBackGestureHandler sees it, so Gestures can let go of the touch on the move where
     * the system starts Back. A touch starts in a back zone when it goes down inside the left or right systemGestures
     * inset and above the bottom one (0 with 3-button navigation, so nothing ever is). Then each move decides: held longer
     * than BACK_LONG_PRESS_MS (or the long-press timeout, if shorter) it is no back; past BACK_SLOP_FACTOR times the touch
     * slop it is Back when it went more sideways than up or down, either way, and no back when it went more up or down.
     */
    static final float BACK_SLOP_FACTOR=.75f;
    /** SystemUI's gestures.back_timeout default. */
    static final long BACK_LONG_PRESS_MS=250;
    static final int SWIPE_WAIT=0,SWIPE_BACK=1,SWIPE_NOT_BACK=2;
    /** EDGE_LEFT or EDGE_RIGHT for a touch going down at x,y in a window of that size, else EDGE_NONE. Pixels, window coordinates. */
    static int backZone(float x,float y,int width,int height,int left,int right,int bottom){
        if(!(y<height-Math.max(0,bottom)))return EDGE_NONE;
        if(left>0&&x<left)return EDGE_LEFT;
        if(right>0&&x>=width-right)return EDGE_RIGHT;
        return EDGE_NONE;
    }
    /** What a move dx,dy pixels and elapsedMs after the down of a touch in a back zone makes of it: SWIPE_WAIT, _BACK or _NOT_BACK. */
    static int edgeSwipe(float dx,float dy,long elapsedMs,float touchSlop,long longPressMs){
        if(elapsedMs>Math.min(BACK_LONG_PRESS_MS,longPressMs))return SWIPE_NOT_BACK;
        float x=Math.abs(dx),y=Math.abs(dy),slop=touchSlop*BACK_SLOP_FACTOR;
        if(y>x&&y>slop)return SWIPE_NOT_BACK;
        if(x>y&&x>slop)return SWIPE_BACK;
        return SWIPE_WAIT;
    }
    /** The screen card at full progress: 90 % size, rounded 28 dp on screen. */
    static final float MIN_SCALE=.9f,CORNER_DP=28f;
    /** Sideways travel toward where the finger moves, at most SHIFT_DP and never closer than EDGE_GAP_DP to the edge. */
    static final float SHIFT_DP=16f,EDGE_GAP_DP=8f;
    /** Vertical follow: at most FOLLOW_DP, half of it after FOLLOW_RANGE_DP of finger travel. */
    static final float FOLLOW_DP=24f,FOLLOW_RANGE_DP=120f;
    /** Behind the card a plain colour darkens by up to DARKEN; colours too dark for that lift by up to LIFT levels. */
    static final float DARKEN=.5f;static final int LIFT=14,NEAR_BLACK=8;
    /** How far a bottom sheet's lower edge sinks at full progress while it scales toward MIN_SCALE. */
    static final float SHEET_DROP_DP=10f;
    /** After a commit the next screen grows from this alpha and scale back to 1 with a spring. */
    static final float ENTER_ALPHA=.4f,ENTER_SCALE=.94f;
    /**
     * Nothing changes until the amount reaches this. A back key sends no progress, and a stray tiny value must not swap
     * today's animation for the card's.
     */
    static final float MIN_AMOUNT=.02f;

    /** Decelerated progress: quick at first and settling toward the end; 0 and 1 map to themselves. */
    static float amount(float progress){
        if(!(progress>0f))return 0f;
        if(progress>=1f)return 1f;
        float rest=1f-progress;return 1f-rest*rest;
    }
    private static float clamp(float amount){return amount>0f?Math.min(1f,amount):0f;}
    static float scale(float amount){return 1f-(1f-MIN_SCALE)*clamp(amount);}
    /** Toward the side the finger moves to: right for a swipe from the left edge, left for one from the right edge. */
    static float shiftX(float amount,int edge,float widthPx,float density){
        float side=edge==EDGE_LEFT?1f:edge==EDGE_RIGHT?-1f:0f;
        float room=Math.max(0f,widthPx*(1f-MIN_SCALE)/2f-EDGE_GAP_DP*density);
        return side*clamp(amount)*Math.min(SHIFT_DP*density,room);
    }
    /** Follows the finger's vertical travel since the gesture started, softly and within the margin the scale frees. */
    static float shiftY(float amount,float dyPx,float heightPx,float density){
        if(!(Math.abs(dyPx)>0f)||!(density>0f))return 0f;
        float room=Math.max(0f,Math.min(FOLLOW_DP*density,heightPx*(1f-MIN_SCALE)/2f-EDGE_GAP_DP*density));
        float range=FOLLOW_RANGE_DP*density;
        return clamp(amount)*room*dyPx/(Math.abs(dyPx)+range);
    }
    /** Outline radius in the view's own pixels; drawn at scale(amount) it is CORNER_DP on screen at full progress. */
    static float corner(float amount,float density){return clamp(amount)*CORNER_DP*density/scale(amount);}
    /** The host colour behind the card, so its edge shows against a plain background. Alpha is kept. */
    static int behind(int color,float amount){
        float a=clamp(amount);
        int r=(color>>16)&0xFF,g=(color>>8)&0xFF,b=color&0xFF;
        if(Math.max(r,Math.max(g,b))<=NEAR_BLACK){
            int add=Math.round(LIFT*a);r=Math.min(255,r+add);g=Math.min(255,g+add);b=Math.min(255,b+add);
        }else{
            float keep=1f-DARKEN*a;r=Math.round(r*keep);g=Math.round(g*keep);b=Math.round(b*keep);
        }
        return (color&0xFF000000)|(r<<16)|(g<<8)|b;
    }
    /** Opacity of the fill a transparent screen gets while it is the card, so the card shows over an unchanged backdrop. */
    static final float CARD_FILL=.7f;
    /** That fill: the surface colour at CARD_FILL opacity. */
    static int cardFill(int surface){return (surface&0xFFFFFF)|(Math.round(CARD_FILL*255)<<24);}
    /**
     * Pivot for a bottom sheet: centred horizontally and below its lower edge, so scaling toward MIN_SCALE keeps it
     * anchored at the bottom centre and sinks that edge by amount * SHEET_DROP_DP, without touching translationY, which
     * the sheet's drag and its open and close animations use.
     */
    static float sheetPivotY(float heightPx,float density){return heightPx+SHEET_DROP_DP*density/(1f-MIN_SCALE);}
}
