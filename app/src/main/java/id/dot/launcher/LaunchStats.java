package id.dot.launcher;

import java.util.Arrays;
import java.util.Locale;

/** Measures launcher dispatch only; no target-app content or startup monitoring. */
final class LaunchStats {
    private final long[] times=new long[128];private int count,position,nativeCount,fallbackCount,failed,duplicates;
    private String lastKey="";private long lastTap=-1;
    boolean allow(String key,long now){
        if(key.equals(lastKey)&&lastTap>=0&&now>=lastTap&&now-lastTap<350){duplicates++;return false;}
        lastKey=key;lastTap=now;return true;
    }
    void resetGate(){lastKey="";lastTap=-1;}
    void record(long durationNanos,boolean nativePath,boolean success){
        if(!success){failed++;resetGate();return;}
        if(nativePath)nativeCount++;else fallbackCount++;
        if(durationNanos>=0){times[position]=durationNanos;position=(position+1)%times.length;count=Math.min(count+1,times.length);}
    }
    String summary(){
        String base=String.format(Locale.US,Lang.t("Native: %d · fallback: %d · gagal: %d · tap ganda dihindari: %d"),nativeCount,fallbackCount,failed,duplicates);
        if(count==0)return base+"\n"+Lang.t("Belum ada dispatch terukur.");
        long[] sorted=Arrays.copyOf(times,count);Arrays.sort(sorted);
        return base+"\n"+String.format(Locale.US,Lang.t("Dispatch %d sampel: P50 %.2f ms · P95 %.2f ms"),count,sorted[(int)Math.ceil(count*.5)-1]/1e6,sorted[(int)Math.ceil(count*.95)-1]/1e6);
    }
}
