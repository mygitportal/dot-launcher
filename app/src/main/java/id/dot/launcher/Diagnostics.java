package id.dot.launcher;

import android.content.*;
import android.os.*;
import android.view.*;
import java.util.*;
import static android.content.Context.CLIPBOARD_SERVICE;
import static id.dot.launcher.MainActivity.MIB;

/** Self-measurement: the 60 second idle test, the 20 second frame capture and their saved reports. */
final class Diagnostics extends Ui {
    Diagnostics(MainActivity activity){super(activity);}
    private long idleStart=-1,idleCpu,idleDecodes;
    private int idleScans;
    private final Runnable idleEnd=()->finishIdleTest();
    private FrameStats captureStats; private HandlerThread metricThread; Window.OnFrameMetricsAvailableListener metricListener;
    private Handler metricHandler;
    /** Frames per transition of the running capture; null otherwise, which makes transition() a no-op. Main thread. */
    private TransitionStats transitionStats;
    /** Sheet and folder windows the capture also reads, for their transitions only; the capture's end lets them go. */
    private final ArrayList<Window> extraWindows=new ArrayList<>();
    private float captureStartHz;
    void startIdleTest(){
        if(idleStart>=0||metricListener!=null){toast("Pengukuran sedang berjalan");return;}
        activity.homeScreen.showHome();idleCpu=android.os.Process.getElapsedCpuTime();idleStart=SystemClock.elapsedRealtime();
        idleScans=activity.appScans;idleDecodes=activity.iconDecodes.get();
        toast("Diam di Home selama 60 detik. Sentuhan atau keluar Home membatalkan.");
        activity.mainHandler.postDelayed(idleEnd,60000);
    }
    void stopIdleTest(boolean notify){
        if(idleStart<0)return;
        idleStart=-1;activity.mainHandler.removeCallbacks(idleEnd);
        if(notify)toast("Uji idle dibatalkan");
    }
    private void finishIdleTest(){
        if(idleStart<0||!activity.visible||activity.drawer||activity.settingsOpen){stopIdleTest(false);return;}
        long wall=SystemClock.elapsedRealtime()-idleStart,cpu=Math.max(0,android.os.Process.getElapsedCpuTime()-idleCpu);
        String report=String.format(Locale.US,"Durasi: %.1f detik%nCPU proses Dot: %d ms (%.2f%% satu core rata-rata)%nScan aplikasi: %d%nDecode ikon: %d%nMode: %s%nIni aktivitas CPU, bukan pengukuran energi atau baterai. Layar dan proses aplikasi lain tidak dihitung.",wall/1000.0,cpu,BatteryPolicy.cpuPercent(cpu,wall),activity.appScans-idleScans,activity.iconDecodes.get()-idleDecodes,activity.extraSaver||activity.systemSaver?"Hemat":"Normal");
        stopIdleTest(false);activity.prefs.edit().putString("idle_report",report).apply();toast("Uji idle selesai. Buka Hasil uji idle.");
    }
    void showIdleReport(){
        String report=activity.prefs.getString("idle_report","Belum ada hasil. Jalankan uji idle 60 detik.");
        dialog().setTitle("Uji idle Dot").setMessage(report).setPositiveButton("Salin",(d,w)->{((android.content.ClipboardManager)activity.getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot idle",report));toast("Hasil disalin");}).setNegativeButton("Tutup",null).show();
    }
    private int measuredHomeBuilds,measuredDrawerBuilds,measuredScans,measuredMotion,measuredSettles,measuredOpens,measuredCloses,measuredTabs;private long measuredHits,measuredMisses,measuredCancelled,measuredRetained;
    void startFrameCapture(){
        if(metricListener!=null||idleStart>=0){toast("Pengukuran sedang berjalan");return;}
        try{
            measuredHomeBuilds=activity.homeBuilds;measuredDrawerBuilds=activity.drawerBuilds;measuredScans=activity.appScans;measuredHits=activity.iconHits;measuredMisses=activity.iconMisses;measuredCancelled=activity.iconCancelled;measuredRetained=activity.iconRetained;measuredMotion=activity.motionTransitions;measuredSettles=activity.motionSettles;measuredOpens=activity.gestureOpens;measuredCloses=activity.gestureCloses;measuredTabs=activity.tabSwipes;
            captureStartHz=display().getMode().getRefreshRate();
            // One frame of the display as it runs now: the tail each transition window gets for its last frame, and the
            // scale of a plausible frame budget.
            long frame=Math.round(1e9/Math.max(1f,captureStartHz));
            captureStats=new FrameStats(frame);transitionStats=new TransitionStats(frame);
            metricThread=new HandlerThread("Dot-frame-metrics",android.os.Process.THREAD_PRIORITY_BACKGROUND);metricThread.start();
            metricHandler=new Handler(metricThread.getLooper());
            final FrameStats current=captureStats;final TransitionStats moves=transitionStats;final Window main=activity.getWindow();
            final long endAt=SystemClock.elapsedRealtime()+20000;
            metricListener=(window,metrics,dropped)->{
                if(SystemClock.elapsedRealtime()>endAt)return;
                long total=metrics.getMetric(FrameMetrics.TOTAL_DURATION),vsync=metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP);
                long deadline=Build.VERSION.SDK_INT>=31?metrics.getMetric(FrameMetrics.DEADLINE):-1;
                boolean first=metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME)==1;
                // Transitions judge a frame by the same budget as Deadline terlewat, not by a DEADLINE grown to seconds.
                long budget=current.budget(deadline);
                // Sheet and folder frames count only for their own window's transitions; every other line stays about Dot's
                // main window.
                if(window==main){
                    long gpu=Build.VERSION.SDK_INT>=31?metrics.getMetric(FrameMetrics.GPU_DURATION):-1;
                    current.addDetailed(total,dropped,deadline,first,metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION),metrics.getMetric(FrameMetrics.DRAW_DURATION),gpu,vsync);
                }
                moves.frame(System.identityHashCode(window),vsync,total,FrameStats.missedDeadline(total,budget,first));
            };
            main.addOnFrameMetricsAvailableListener(metricListener,metricHandler);
            activity.homeScreen.showHome();toast("Ukur 20 detik: pindah Home/Drawer dan scroll.");
            activity.mainHandler.postDelayed(captureEnd,20000);
        }catch(RuntimeException ex){stopFrameCapture(false);toast("Pengukuran frame tidak tersedia di perangkat.");}
    }
    private final Runnable captureEnd=()->stopFrameCapture(true);
    private Display display(){return activity.getWindowManager().getDefaultDisplay();}
    /** An animation of durationMs starts now in Dot's main window; see the method below. */
    void transition(int kind,long durationMs){transition(kind,durationMs,null);}
    /**
     * An animation of durationMs starts now in window (null: the main window); kind is a TransitionStats kind. It counts
     * that window's frames only, for durationMs times the animator duration scale (API 33+), as ValueAnimator plays it;
     * a sheet or folder window is read too from now on. A cheap no-op unless a capture runs. Main thread, before the
     * animation starts.
     */
    void transition(int kind,long durationMs,Window window){
        TransitionStats t=transitionStats;
        if(t==null)return;
        Window w=window!=null?window:activity.getWindow();
        if(w!=activity.getWindow()&&metricHandler!=null&&!extraWindows.contains(w)){
            try{w.addOnFrameMetricsAvailableListener(metricListener,metricHandler);extraWindows.add(w);}catch(RuntimeException ignored){}
        }
        float scale=Build.VERSION.SDK_INT>=33?android.animation.ValueAnimator.getDurationScale():1f;
        t.begin(System.identityHashCode(w),kind,System.nanoTime(),TransitionStats.durationNanos(durationMs,scale));
    }
    void stopFrameCapture(boolean save){
        activity.mainHandler.removeCallbacks(captureEnd);
        // quitSafely() does not wait for the metrics thread, so end the sample first: a frame it still delivers cannot reach the report.
        if(captureStats!=null)captureStats.finish();
        if(transitionStats!=null)transitionStats.finish();
        if(metricListener!=null){
            try{activity.getWindow().removeOnFrameMetricsAvailableListener(metricListener);}catch(RuntimeException ignored){}
            // A sheet still open would otherwise post frames to the stopped thread.
            for(Window w:extraWindows)try{w.removeOnFrameMetricsAvailableListener(metricListener);}catch(RuntimeException ignored){}
            metricListener=null;
        }
        extraWindows.clear();
        if(metricThread!=null){metricThread.quitSafely();metricThread=null;metricHandler=null;}
        if(save&&captureStats!=null){
            String report=String.format(Locale.US,"%s%nHome dibangun: %d%nDrawer dibangun: %d%nScan aplikasi: %d%nCache hit: %d · miss: %d · dibatalkan: %d%nIkon tetap dipakai: %d%nCache: %.1f MiB / %d MiB%nAplikasi terdeteksi: %d%nScan terakhir: %d ms%nMemory trim: %d%nTransisi: %d · settle: %d%nSwipe buka: %d · tutup: %d%nSwipe tab: %d",captureStats.summary(),activity.homeBuilds-measuredHomeBuilds,activity.drawerBuilds-measuredDrawerBuilds,activity.appScans-measuredScans,activity.iconHits-measuredHits,activity.iconMisses-measuredMisses,activity.iconCancelled-measuredCancelled,activity.iconRetained-measuredRetained,activity.iconCache.size()/(double)MIB,activity.cacheLimit/MIB,activity.apps.size(),activity.lastScanMillis,activity.memoryTrims,activity.motionTransitions-measuredMotion,activity.motionSettles-measuredSettles,activity.gestureOpens-measuredOpens,activity.gestureCloses-measuredCloses,activity.tabSwipes-measuredTabs);
            Display display=display();Display.Mode[] modes=display.getSupportedModes();float[] rates=new float[modes.length];
            for(int i=0;i<modes.length;i++)rates[i]=modes[i].getRefreshRate();
            report+="\n"+captureStats.refreshSummary()+"\n"+RefreshRates.modeLine(captureStartHz,display.getMode().getRefreshRate(),rates)+"\n"+transitionStats.summary()
                    // Last, as before the refresh and transition lines: the note covers every frame line above.
                    +"\nHanya frame milik jendela Dot; bukan FPS sistem atau aplikasi lain.";
            activity.prefs.edit().putString("frame_report",report).apply();toast("Pengukuran selesai. Buka Hasil pengukuran.");
        }
        captureStats=null;transitionStats=null;
    }
    void showPerformanceReport(){
        String report=activity.prefs.getString("frame_report","Belum ada hasil. Jalankan ukur kelancaran 20 detik, kemudian scroll dan pindah layar.");
        dialog().setTitle("Performance report").setMessage(report).setPositiveButton("Salin",(d,w)->{((android.content.ClipboardManager)activity.getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Dot performance",report));toast("Hasil disalin");}).setNegativeButton("Tutup",null).show();
    }
}
