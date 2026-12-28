package id.dot.launcher;

import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.EditText;

/**
 * The Drawer search's keyboard search key and TalkBack's summary of its results. The search finds apps only:
 * DrawerScreen.applyFilter filters the grid with SearchIndex, and nothing else shows for a query.
 */
final class DrawerSearch extends Ui {
    DrawerSearch(MainActivity activity){super(activity);}
    /** How long the results stay the same before TalkBack hears them, so typing is never talked over. */
    static final long ANNOUNCE_MS=800;
    /** The summary waiting for ANNOUNCE_MS of quiet, and the one TalkBack heard last in this search. */
    private String pending,announced;
    private final Runnable speak=this::speak;

    /** The Drawer was dropped (MainActivity.invalidateDrawer): a summary waiting for it goes with it. */
    void invalidate(){pending=null;announced=null;activity.mainHandler.removeCallbacks(speak);}
    /** Whether a query's results show: the Drawer shows with its search bar and the field holds a query. */
    private boolean searching(){
        EditText field=activity.search;
        if(field==null||activity.searchShell==null||activity.searchShell.getVisibility()!=View.VISIBLE)return false;
        return activity.drawer&&!activity.settingsOpen&&!activity.prebuilding&&activity.visible&&!activity.isDestroyed()&&!new SearchIndex.Query(activity.lastQuery).empty();
    }
    /** DrawerScreen.applyFilter calls it for every query, after the apps are ranked, and when the search bar shows or hides. */
    void update(){announce(searching()?summary(activity.filtered.size()):null);}
    /** What TalkBack hears once the results stop changing: 3 aplikasi, or Tidak ada hasil. */
    static String summary(int apps){return apps>0?Lang.n(apps,"%d aplikasi"):Lang.t("Tidak ada hasil");}
    /** The keyboard's search key: the first app for a query; else the keyboard goes. */
    boolean enter(KeyEvent event){
        // A hardware Enter calls the listener on its down and on its up: one action.
        if(event!=null&&event.getAction()!=KeyEvent.ACTION_DOWN)return true;
        if(!activity.filtered.isEmpty()&&!new SearchIndex.Query(activity.lastQuery).empty())activity.launch(activity.filtered.get(0));else hideKeyboard();
        return true;
    }

    /**
     * TalkBack's summary of the results once they have not changed for ANNOUNCE_MS, through a polite live region:
     * typing is never interrupted. null ends it: no query, or the search is not in use.
     */
    private void announce(String summary){
        activity.mainHandler.removeCallbacks(speak);
        if(summary!=null&&!accessibility())summary=null;
        pending=summary;
        if(summary==null){quiet();return;}
        if(!summary.equals(announced))activity.mainHandler.postDelayed(speak,ANNOUNCE_MS);
    }
    /** An accessibility service such as TalkBack is on: only then the summary is worth preparing. */
    private boolean accessibility(){
        AccessibilityManager a11y=(AccessibilityManager)activity.getSystemService(Context.ACCESSIBILITY_SERVICE);
        return a11y!=null&&a11y.isEnabled();
    }
    /**
     * The 8 dp gap above the search bar carries the summary while a search shows: a polite live region with the summary
     * as its description, so the layout does not change and TalkBack reads it just before the field.
     */
    private void speak(){
        String summary=pending;View gap=activity.searchGap;pending=null;
        if(summary==null||gap==null||!searching())return;
        announced=summary;
        if(gap.getAccessibilityLiveRegion()!=View.ACCESSIBILITY_LIVE_REGION_POLITE){gap.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);gap.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);}
        gap.setContentDescription(summary);
    }
    /** The gap is a plain gap again, outside TalkBack's view. */
    private void quiet(){
        announced=null;View gap=activity.searchGap;
        if(gap==null||gap.getAccessibilityLiveRegion()==View.ACCESSIBILITY_LIVE_REGION_NONE)return;
        gap.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);gap.setContentDescription(null);gap.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
}
