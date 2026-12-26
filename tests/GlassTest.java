package id.dot.launcher;

public final class GlassTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        int[] flat=new int[20*10];java.util.Arrays.fill(flat,0xFF336699);BoxBlur.blur(flat,20,10,3);
        boolean same=true;for(int c:flat)same&=c==0xFF336699;check(same,"flat colour unchanged");
        int[] split=new int[20*4];for(int y=0;y<4;y++)for(int x=0;x<20;x++)split[y*20+x]=x<10?0xFF000000:0xFFFFFFFF;
        BoxBlur.blur(split,20,4,2);
        int left=split[9]&255,right=split[10]&255;check(left>0&&right<255&&left<right,"edge softened");
        check((split[0]&255)==0&&(split[19]&255)==255,"far pixels keep their colour");
        int[] one={0xFF123456};BoxBlur.blur(one,1,1,5);check(one[0]==0xFF123456,"single pixel");
        BoxBlur.blur(null,1,1,1);BoxBlur.blur(one,9,9,1);check(one[0]==0xFF123456,"invalid input ignored");
        check(BackupRules.type("dock_transparency")=='i'&&BackupRules.type("dock_glass")=='b'&&BackupRules.type("clock_glass")=='b',"backed up");
        System.out.println("Glass: "+n+" checks passed");
    }
}
