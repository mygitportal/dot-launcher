package id.dot.launcher;

import android.app.*;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import java.lang.ref.WeakReference;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** App icons: asynchronous loading, the shared bitmap cache and the tiles that show them. */
final class AppIcons extends Ui {
    AppIcons(MainActivity activity){super(activity);}
    int drawerIconDp(){return LauncherOptions.iconDp(activity.drawerIconMode,activity.columns,activity.getResources().getConfiguration().screenWidthDp);}
    int tileHeight(boolean home){
        float font=activity.getResources().getConfiguration().fontScale;
        if(home)return dp(!activity.showLabels?63:84+14*Math.max(0f,font-1f));
        return dp(LauncherOptions.tileDp(drawerIconDp(),activity.drawerLabels,font));
    }
    private static final class IconState {
        final String key;final int generation;boolean loaded;
        IconState(String k,int g){key=k;generation=g;}
    }
    static final class Tile {
        final LinearLayout view; final ImageView icon; final TextView title;
        Tile(LinearLayout v,ImageView i,TextView t){view=v;icon=i;title=t;}
    }
    Tile createTile(boolean home){
        LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER);cell.setPadding(dp(2),dp(4),dp(2),dp(3));
        ImageView image=new ImageView(activity);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setContentDescription(null);
        int size=home?52:drawerIconDp();cell.addView(image,lp(size,size));
        if(activity.themeMode==LauncherPalette.MONO&&activity.monoIcons)image.setColorFilter(GRAYSCALE);
        TextView title=text("",activity.columns==5&&!home?11:12,WHITE,false);title.setGravity(Gravity.CENTER);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);title.setPadding(dp(1),dp(7),dp(1),0);cell.addView(title,lp(MATCH,WRAP));
        if(home?!activity.showLabels:!activity.drawerLabels)title.setVisibility(View.GONE);
        pressScale(cell);Tile tile=new Tile(cell,image,title);cell.setTag(tile);return tile;
    }
    void bindTile(Tile t,App a){
        if(!a.label.contentEquals(t.title.getText()))t.title.setText(a.label);
        String desc=activity.favorites.contains(a.key())?Lang.f("%s, favorit",a.label):a.label;if(!desc.contentEquals(t.view.getContentDescription()==null?"":t.view.getContentDescription()))t.view.setContentDescription(desc);
        bindIcon(t.icon,a);
    }
    View appTile(App a,boolean home){
        Tile t=createTile(home);bindTile(t,a);return t.view;
    }
    void invalidatePackageIcons(String pkg){
        activity.coldStart.forget(pkg);
        for(String key:new ArrayList<>(activity.iconCache.snapshot().keySet()))if(pkg==null||key.startsWith(pkg+"/"))activity.iconCache.remove(key);
        for(String key:new ArrayList<>(activity.pendingIcons.keySet()))if(pkg==null||key.startsWith(pkg+"/")){
            activity.pendingIcons.remove(key);Future<?> task=activity.pendingLoads.remove(key);if(task!=null&&task.cancel(false))activity.iconCancelled++;
        }
        activity.iconLoader.purge();
        if(activity.activeSheet!=null&&activity.visible){activity.mainHandler.removeCallbacks(activity.retryIconLoads);activity.mainHandler.postDelayed(activity.retryIconLoads,180);}
    }
    void resumeSheetIcons(){
        Dialog d=activity.activeSheet;if(d!=null&&d.isShowing()&&d.getWindow()!=null)resumeVisibleIcons(d.getWindow().getDecorView());
    }
    void releaseTileRequests(View v){
        if(v instanceof ImageView)releaseIconRequest((ImageView)v);
        else if(v instanceof android.view.ViewGroup){android.view.ViewGroup vg=(android.view.ViewGroup)v;for(int i=0;i<vg.getChildCount();i++)releaseTileRequests(vg.getChildAt(i));}
    }
    void releaseIconRequest(ImageView view){
        Object old=view.getTag();if(!(old instanceof IconState))return;
        String key=((IconState)old).key;
        ArrayList<WeakReference<ImageView>> waiting=activity.pendingIcons.get(key);
        if(waiting==null)return;
        waiting.removeIf(r->r.get()==null||r.get()==view);
        if(waiting.isEmpty()){activity.pendingIcons.remove(key);Future<?> task=activity.pendingLoads.remove(key);if(task!=null&&task.cancel(false)){activity.iconCancelled++;activity.iconLoader.purge();}}
    }
    void suspendIconWork(){
        for(Future<?> task:activity.pendingLoads.values())if(task.cancel(false)){activity.iconCancelled++;activity.backgroundIconCancelled++;}
        activity.pendingLoads.clear();activity.pendingIcons.clear();activity.iconLoader.purge();
    }
    void resumeVisibleIcons(View view){
        if(!activity.visible||view==null||!view.isAttachedToWindow())return;
        if(view instanceof ImageView){
            Object tag=view.getTag();if(!(tag instanceof IconState))return;
            IconState state=(IconState)tag;
            if(!state.loaded||state.generation!=activity.iconGeneration){
                App app=activity.find(state.key);if(app!=null&&!activity.hidden.contains(state.key))bindIcon((ImageView)view,app);
            }
        }else if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)resumeVisibleIcons(group.getChildAt(i));
        }
    }
    void bindIcon(ImageView view,App a){
        final String key=a.key();Object previous=view.getTag();
        IconState old=previous instanceof IconState?(IconState)previous:null;
        if(old!=null&&(!key.equals(old.key)||old.generation!=activity.iconGeneration))releaseIconRequest(view);
        // Keep an already-rendered icon after LRU eviction; only recycled / invalidated tiles reload.
        if(old!=null&&key.equals(old.key)&&old.generation==activity.iconGeneration&&old.loaded&&view.getDrawable()!=null){
            activity.iconCache.get(key);activity.iconRetained++;return;
        }
        IconState state=new IconState(key,activity.iconGeneration);view.setTag(state);
        Bitmap hit=activity.iconCache.get(key);
        if(hit!=null){activity.iconHits++;state.loaded=true;Drawable existing=view.getDrawable();if(!(existing instanceof BitmapDrawable)||((BitmapDrawable)existing).getBitmap()!=hit)view.setImageBitmap(hit);return;}
        // A cold start's stand-in shows its saved icon; the real app from the scan decodes it.
        if(!activity.visible||a.stub()){view.setImageDrawable(activity.coldStart.placeholder(key));return;}
        ArrayList<WeakReference<ImageView>> waiting=activity.pendingIcons.get(key);
        if(waiting!=null){
            for(WeakReference<ImageView> ref:waiting)if(ref.get()==view)return;
            view.setImageDrawable(activity.coldStart.placeholder(key));waiting.add(new WeakReference<>(view));return;
        }
        activity.iconMisses++;view.setImageDrawable(activity.coldStart.placeholder(key));
        waiting=new ArrayList<>();waiting.add(new WeakReference<>(view));activity.pendingIcons.put(key,waiting);
        final ArrayList<WeakReference<ImageView>> requests=waiting;
        final int size=Math.max(96,Math.min(160,dp(59)));final int epoch=activity.workEpoch;final IconPack pack=activity.iconPack;
        try {Future<?> task=activity.iconLoader.submit(()->{
            Bitmap bitmap=null;
            if(!BatteryPolicy.activeEpoch(activity.visible,activity.workEpoch,epoch))return;
            activity.iconDecodes.incrementAndGet();
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                // A clone is the same APK: draw the main profile's icon (HyperOS shapes only that one) and add the "P" below.
                Drawable d=null;if(a.additional)try{d=activity.getPackageManager().getActivityIcon(a.component);}catch(android.content.pm.PackageManager.NameNotFoundException notInMainProfile){d=null;}
                if(d==null)d=a.profileInfo!=null?a.profileInfo.getIcon(activity.getResources().getDisplayMetrics().densityDpi):a.info.loadIcon(activity.getPackageManager());if(d==null)d=activity.getPackageManager().getDefaultActivityIcon();
                if(pack!=null)try{bitmap=pack.render(a.component.flattenToString(),d,size);}
                catch(OutOfMemoryError|StackOverflowError broken){android.util.Log.w("DotLauncher","Icon pack entry unusable",broken);bitmap=null;}
                Canvas canvas;
                if(bitmap!=null)canvas=new Canvas(bitmap);
                else{
                    bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);canvas=new Canvas(bitmap);
                    int iw=Math.max(1,d.getIntrinsicWidth()),ih=Math.max(1,d.getIntrinsicHeight());float scale=Math.min((float)size/iw,(float)size/ih);
                    int w=Math.round(iw*scale),h=Math.round(ih*scale);d.setBounds((size-w)/2,(size-h)/2,(size+w)/2,(size+h)/2);d.draw(canvas);
                }
                if(a.additional){android.graphics.Paint badge=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);float radius=size*.14f;badge.setColor(0xFF336CB8);canvas.drawCircle(size-radius,size-radius,radius,badge);badge.setColor(0xFFFFFFFF);badge.setTextAlign(android.graphics.Paint.Align.CENTER);badge.setTextSize(radius*1.2f);badge.setTypeface(Typeface.DEFAULT_BOLD);canvas.drawText("P",size-radius,size-radius-(badge.ascent()+badge.descent())/2,badge);}
            }catch(RuntimeException ex){android.util.Log.w("DotLauncher","Icon unavailable",ex);bitmap=null;}
            final Bitmap result=bitmap;
            activity.runOnUiThread(()->{
                if(activity.isDestroyed()||activity.startupFailed||activity.pendingIcons.get(key)!=requests)return;
                activity.pendingIcons.remove(key);activity.pendingLoads.remove(key);
                if(result!=null)activity.iconCache.put(key,result);
                for(WeakReference<ImageView> ref:requests){
                    ImageView target=ref.get();if(target==null||!(target.getTag() instanceof IconState))continue;
                    IconState current=(IconState)target.getTag();if(!key.equals(current.key))continue;
                    if(result!=null){current.loaded=true;target.setImageBitmap(result);}
                    else{current.loaded=true;target.setImageResource(android.R.drawable.sym_def_app_icon);}
                }
            });
        });activity.pendingLoads.put(key,task);}catch(RejectedExecutionException ignored){activity.pendingIcons.remove(key);activity.pendingLoads.remove(key);if(activity.visible){activity.mainHandler.removeCallbacks(activity.retryIconLoads);activity.mainHandler.postDelayed(activity.retryIconLoads,180);}}
    }
}
