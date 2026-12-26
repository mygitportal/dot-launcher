package id.dot.launcher;

/** Pure geometry and limits for the in-app wallpaper. No Android dependencies. */
final class WallpaperPolicy {
    static final int MAX_DIM=80,DEFAULT_DIM=45;
    private WallpaperPolicy(){}
    static int clampDim(int percent){return Math.max(0,Math.min(MAX_DIM,percent));}
    static int alpha(int percent){return clampDim(percent)*255/100;}
    /** Center-crop region {x,y,w,h} of the source that has the destination's aspect ratio. */
    static int[] cropRect(int srcW,int srcH,int dstW,int dstH){
        if(srcW<=0||srcH<=0||dstW<=0||dstH<=0)return new int[]{0,0,Math.max(1,srcW),Math.max(1,srcH)};
        int w,h;
        if((long)srcW*dstH>(long)srcH*dstW){h=srcH;w=(int)Math.max(1,Math.min(srcW,Math.round(srcH*(double)dstW/dstH)));}
        else{w=srcW;h=(int)Math.max(1,Math.min(srcH,Math.round(srcW*(double)dstH/dstW)));}
        return new int[]{(srcW-w)/2,(srcH-h)/2,w,h};
    }
    /** Largest power of two that still leaves the cropped region at least as big as the target. */
    static int sampleSize(int srcW,int srcH,int dstW,int dstH){
        int[] crop=cropRect(srcW,srcH,dstW,dstH);int s=1;
        // The whole image is decoded, so very wide sources are also capped at four screens of pixels.
        while(s<64&&(crop[2]/(s*2)>=dstW&&crop[3]/(s*2)>=dstH||(long)(srcW/s)*(srcH/s)>4L*dstW*dstH))s*=2;
        return s;
    }
}
