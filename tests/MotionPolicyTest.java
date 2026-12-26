package id.dot.launcher;
public final class MotionPolicyTest {
    private static int count=0;
    private static void check(boolean condition,String msg){if(!condition)throw new AssertionError(msg);count++;}
    public static void main(String[] args){
        check(!MotionPolicy.vertical(0,-5,-1,10),"tap deadzone");
        check(MotionPolicy.vertical(8,-30,-1,10),"home upward");
        check(MotionPolicy.vertical(6,30,1,10),"drawer downward");
        check(!MotionPolicy.vertical(30,-20,-1,10),"horizontal protected");
        check(MotionPolicy.reject(30,-20,-1,10),"horizontal rejection");
        check(MotionPolicy.reject(0,20,-1,10),"wrong direction");
        check(!MotionPolicy.reject(0,-20,-1,10),"correct direction retained");
        check(!MotionPolicy.commit(0,-20,-1,-1500),"tiny flick rejected");
        check(MotionPolicy.commit(0,-32,-1,-900),"short upward fling");
        check(MotionPolicy.commit(1,32,1,800),"short downward fling");
        check(!MotionPolicy.commit(1,32,1,300),"slow short drag settles");
        check(!MotionPolicy.commit(1,-32,-1,900),"reverse velocity does not fling");
        check(MotionPolicy.commit(5,-75,-1,0),"long swipe");
        check(MotionPolicy.commit(5,75,1,0),"long down swipe");
        check(!MotionPolicy.commit(100,-75,-1,-2000),"diagonal horizontal rejected");
        check(MotionPolicy.dragOffset(40,-1)==0,"opposite direction no motion");
        check(MotionPolicy.dragOffset(-20,-1)<0,"home follows finger");
        check(MotionPolicy.dragOffset(20,1)>0,"drawer follows finger");
        check(Math.abs(MotionPolicy.dragOffset(-20000,-1))<MotionPolicy.MAX_DRAG_DP,"bounded travel");
        check(Math.abs(MotionPolicy.dragOffset(-60,-1))>Math.abs(MotionPolicy.dragOffset(-20,-1)),"monotonic travel");
        check(MotionPolicy.dragOffset(-MotionPolicy.MAX_DRAG_DP,-1)==-MotionPolicy.MAX_DRAG_DP/2,"resistance curve");
        check(MotionPolicy.dragOffset(-8,-1)<-7,"follows the finger closely at the start");
        check(MotionPolicy.ENTER_MS<=200&&MotionPolicy.SETTLE_MS<=200,"short timing");
        System.out.println("MotionPolicy: "+count+" checks passed");
    }
}
