package id.dot.launcher;
public final class BatteryPolicyTest {
    private static int n;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);n++;}
    public static void main(String[] args){
        check(BatteryPolicy.scanTtl(false,false)==600000,"normal ttl");
        check(BatteryPolicy.scanTtl(true,false)==1800000,"eco ttl");
        check(BatteryPolicy.scanTtl(false,true)==1800000,"system saver ttl");
        check(!BatteryPolicy.shouldScan(false,false,true,false,0,false,false),"paused blocks cold scan");
        check(!BatteryPolicy.shouldScan(true,true,true,false,0,false,false),"no overlapping scan");
        check(BatteryPolicy.shouldScan(true,false,true,true,100,false,false),"dirty event overrides ttl");
        check(BatteryPolicy.shouldScan(true,false,false,false,0,false,false),"initial scan");
        check(!BatteryPolicy.shouldScan(true,false,false,true,599999,false,false),"warm return");
        check(BatteryPolicy.shouldScan(true,false,false,true,600000,false,false),"normal stale");
        check(!BatteryPolicy.shouldScan(true,false,false,true,600000,true,false),"eco stays cached");
        check(BatteryPolicy.shouldScan(true,false,false,true,1800000,true,false),"eco stale");
        check(BatteryPolicy.activeEpoch(true,3,3),"active same epoch");
        check(!BatteryPolicy.activeEpoch(false,3,3),"paused");
        check(!BatteryPolicy.activeEpoch(true,4,3),"stale decode/scan");
        check(BatteryPolicy.animations(false,false,false,true),"normal animations");
        check(!BatteryPolicy.animations(true,false,false,true),"reduce motion");
        check(!BatteryPolicy.animations(false,true,false,true),"eco motion");
        check(!BatteryPolicy.animations(false,false,true,true),"saver motion");
        check(!BatteryPolicy.animations(false,false,false,false),"system animation disabled");
        check(BatteryPolicy.cacheTarget(20,32)==32,"UI hidden not pressure");
        check(BatteryPolicy.cacheTarget(10,32)==16,"running low");
        check(BatteryPolicy.cacheTarget(15,32)==8,"running critical");
        check(BatteryPolicy.cacheTarget(40,30)==10,"background pressure");
        check(BatteryPolicy.cacheTarget(80,32)==8,"complete pressure");
        check(Math.abs(BatteryPolicy.cpuPercent(60,60000)-.1)<.00001,"CPU rate");
        check(BatteryPolicy.cpuPercent(1,0)==0,"invalid wall");
        System.out.println("BatteryPolicy: "+n+" checks passed");
    }
}
