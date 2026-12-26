package id.dot.launcher;

import java.util.Arrays;

public final class WallpaperPolicyTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    public static void main(String[] args){
        check(WallpaperPolicy.clampDim(-5)==0&&WallpaperPolicy.clampDim(500)==WallpaperPolicy.MAX_DIM,"dim clamped");
        check(WallpaperPolicy.alpha(0)==0&&WallpaperPolicy.alpha(100)==WallpaperPolicy.alpha(WallpaperPolicy.MAX_DIM),"scrim never fully black");
        check(Arrays.equals(WallpaperPolicy.cropRect(4000,3000,1220,2712),new int[]{1325,0,1350,3000}),"wide photo crops sides");
        check(Arrays.equals(WallpaperPolicy.cropRect(1000,4000,1220,2712),new int[]{0,888,1000,2223}),"tall photo crops top and bottom");
        check(Arrays.equals(WallpaperPolicy.cropRect(1220,2712,1220,2712),new int[]{0,0,1220,2712}),"exact fit");
        int[] r=WallpaperPolicy.cropRect(4000,3000,1220,2712);
        check(r[0]>=0&&r[1]>=0&&r[0]+r[2]<=4000&&r[1]+r[3]<=3000,"crop inside source");
        check(WallpaperPolicy.cropRect(0,0,10,10)[2]==1&&WallpaperPolicy.cropRect(10,10,0,5)[2]==10,"invalid sizes safe");
        check(WallpaperPolicy.sampleSize(4000,3000,1220,2712)==1,"no downsampling below the target");
        check(WallpaperPolicy.sampleSize(8000,12000,1220,2712)>=2,"large photos are downsampled");
        int s=WallpaperPolicy.sampleSize(8000,12000,1220,2712),c[]=WallpaperPolicy.cropRect(8000,12000,1220,2712);
        check(c[2]/s>=1220&&c[3]/s>=2712,"sampled crop still covers the target");
        check(BackupRules.type("wallpaper_dim")=='i'&&BackupRules.type("wallpaper_drawer")=='b',"settings are backed up, the image is not");
        int wide=WallpaperPolicy.sampleSize(16000,3000,1220,2712);
        check((long)(16000/wide)*(3000/wide)<=4L*1220*2712,"panorama decode is capped");
        System.out.println("WallpaperPolicy: "+n+" checks passed");
    }
}
