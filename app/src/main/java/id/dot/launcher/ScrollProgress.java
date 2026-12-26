package id.dot.launcher;

/** Approximate list progress using visible item counts; supports rows of equal height. */
final class ScrollProgress {
    private ScrollProgress(){}
    static boolean visible(int visible,int total){return visible>0&&total>visible;}
    static float height(float track,float minHeight,int visible,int total){
        if(track<=0||!visible(visible,total))return 0;
        return Math.min(track,Math.max(Math.min(minHeight,track),track*visible/(float)total));
    }
    static float top(float track,float thumb,int first,int visible,int total){
        if(track<=thumb||!visible(visible,total))return 0;
        float fraction=Math.max(0f,Math.min(1f,first/(float)(total-visible)));
        return fraction*(track-thumb);
    }
}
