package id.dot.launcher;
public final class ScrollProgressTest {
    private static int n;
    private static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);n++;}
    public static void main(String[] args){
        check(!ScrollProgress.visible(0,0),"empty");
        check(!ScrollProgress.visible(8,8),"short list");
        check(ScrollProgress.visible(20,293),"long list");
        check(ScrollProgress.height(400,18,0,0)==0,"no thumb empty");
        check(ScrollProgress.height(400,18,1,293)==18,"minimum thumb");
        float thumb=ScrollProgress.height(400,18,20,293);
        check(thumb>18&&thumb<400,"proportional size");
        check(ScrollProgress.top(400,thumb,0,20,293)==0,"start");
        check(Math.abs(ScrollProgress.top(400,thumb,273,20,293)-(400-thumb))<.001f,"end");
        check(ScrollProgress.top(400,thumb,999,20,293)==400-thumb,"overshoot clamp");
        check(ScrollProgress.top(400,thumb,-4,20,293)==0,"negative clamp");
        check(ScrollProgress.top(400,thumb,150,20,293)>0,"middle");
        check(ScrollProgress.height(10,18,1,293)==10,"tiny track");
        check(ScrollProgress.height(0,18,1,293)==0,"zero track");
        System.out.println("ScrollProgress: "+n+" checks passed");
    }
}
