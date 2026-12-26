package id.dot.launcher;

/** Three box passes approximate a Gaussian blur. Runs once per wallpaper on a small copy. */
final class BoxBlur {
    private BoxBlur(){}
    static void blur(int[] pixels,int width,int height,int radius){
        if(pixels==null||width<=0||height<=0||radius<=0||pixels.length<width*height)return;
        int[] line=new int[Math.max(width,height)];
        for(int pass=0;pass<3;pass++){
            for(int y=0;y<height;y++)run(pixels,y*width,1,width,radius,line);
            for(int x=0;x<width;x++)run(pixels,x,width,height,radius,line);
        }
    }
    private static void run(int[] p,int start,int step,int length,int radius,int[] line){
        for(int i=0;i<length;i++)line[i]=p[start+i*step];
        int r=0,g=0,b=0,size=radius*2+1;
        for(int i=-radius;i<=radius;i++){int c=line[Math.max(0,Math.min(length-1,i))];r+=(c>>16)&255;g+=(c>>8)&255;b+=c&255;}
        for(int i=0;i<length;i++){
            p[start+i*step]=0xFF000000|(r/size<<16)|(g/size<<8)|(b/size);
            int in=line[Math.min(length-1,i+radius+1)],out=line[Math.max(0,i-radius)];
            r+=((in>>16)&255)-((out>>16)&255);g+=((in>>8)&255)-((out>>8)&255);b+=(in&255)-(out&255);
        }
    }
}
