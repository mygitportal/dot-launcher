package id.dot.launcher;

/** No timers, wakelocks, jobs or Android dependencies; work is gated by visibility. */
final class BatteryPolicy {
    static long scanTtl(boolean extra, boolean systemSaver){return extra||systemSaver?30*60_000L:10*60_000L;}
    static boolean shouldScan(boolean active,boolean loading,boolean dirty,boolean loaded,long age,boolean extra,boolean systemSaver){
        return active&&!loading&&(dirty||!loaded||age<0||age>=scanTtl(extra,systemSaver));
    }
    static boolean activeEpoch(boolean active,int current,int captured){return active&&current==captured;}
    static boolean animations(boolean reduce,boolean extra,boolean systemSaver,boolean platformEnabled){
        return platformEnabled&&!reduce&&!extra&&!systemSaver;
    }
    // Android trim levels: RUNNING_LOW=10, RUNNING_CRITICAL=15,
    // UI_HIDDEN=20 (not memory pressure), BACKGROUND=40 and higher.
    static int cacheTarget(int level,int limit){
        if(level>=80||level==15)return limit/4;
        if(level>=40)return limit/3;
        if(level==10)return limit/2;
        return limit;
    }
    static double cpuPercent(long cpuMillis,long wallMillis){return wallMillis>0?100.0*Math.max(0,cpuMillis)/wallMillis:0;}
}
