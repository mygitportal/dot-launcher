package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.regex.*;

/** Gaya gerak: Standar is the identity, Lembut and Cepat are ordered around it and bounded. Run from the repository root. */
public final class MotionStyleTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static boolean near(float a,float b){return Math.abs(a-b)<1e-5f;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    public static void main(String[] args)throws Exception{
        int soft=MotionStyle.SOFT,standard=MotionStyle.STANDARD,fast=MotionStyle.FAST;
        check(soft==0&&standard==1&&fast==2&&MotionStyle.NAMES.length==3,"stored values");
        check(MotionStyle.NAMES[soft].equals("Lembut")&&MotionStyle.NAMES[standard].equals("Standar")&&MotionStyle.NAMES[fast].equals("Cepat"),"names");
        for(int bad:new int[]{-1,3,99,Integer.MIN_VALUE})check(MotionStyle.sanitize(bad)==standard,"missing or unknown is Standar: "+bad);
        for(int style=0;style<3;style++)check(MotionStyle.sanitize(style)==style,"valid kept "+style);

        // Standar: exactly the springs and lengths used before the setting existed.
        float[] stiffness={1,300,380,400,420,450,500,600,1000,5000};
        float[] damping={.3f,.5f,.6f,.62f,.75f,.8f,.82f,.86f,.9f,.95f,.97f,.99f};
        long[] lengths={0,1,90,100,160,170,220,300,320,1000};
        for(float s:stiffness)check(MotionStyle.stiffness(s,standard)==s,"Standar stiffness "+s);
        for(float d:damping)check(MotionStyle.damping(d,standard)==d,"Standar damping "+d);
        for(long ms:lengths)check(MotionStyle.duration(ms,standard)==ms,"Standar length "+ms);
        for(float d:damping)for(float s:stiffness){
            SpringCurve before=new SpringCurve(d,s,0),now=new SpringCurve(MotionStyle.damping(d,standard),MotionStyle.stiffness(s,standard),0);
            boolean same=before.durationMs()==now.durationMs();for(int i=0;i<=20;i++)same&=before.interpolate(i/20f)==now.interpolate(i/20f);
            check(same,"Standar spring identical "+d+"/"+s);
        }

        // The table: stiffness x0.75 and x1.4, damping -0.05 and +0.04, lengths x1.15 and x0.85.
        check(MotionStyle.stiffness(400,soft)==300&&MotionStyle.stiffness(400,fast)==560,"stiffness factors");
        check(near(MotionStyle.damping(.86f,soft),.81f)&&near(MotionStyle.damping(.86f,fast),.90f),"damping steps");
        check(MotionStyle.duration(320,soft)==368&&MotionStyle.duration(320,fast)==272&&MotionStyle.duration(100,soft)==115&&MotionStyle.duration(100,fast)==85,"length factors");

        // Ordering: Lembut is softer and slower than Standar, Cepat firmer and quicker.
        for(float s:stiffness)check(MotionStyle.stiffness(s,soft)<s&&s<MotionStyle.stiffness(s,fast),"stiffness order "+s);
        for(float d:damping)check(MotionStyle.damping(d,soft)<=d&&d<=MotionStyle.damping(d,fast),"damping order "+d);
        for(long ms:lengths)if(ms>=10)check(MotionStyle.duration(ms,soft)>ms&&ms>MotionStyle.duration(ms,fast),"length order "+ms);
        check(MotionStyle.duration(0,soft)==0&&MotionStyle.duration(0,fast)==0,"nothing stays nothing");
        // Every spring Dot uses settles later with Lembut and sooner with Cepat.
        float[][] springs={{.6f,600},{.75f,420},{.8f,500},{.82f,450},{.86f,380},{.86f,400},{.9f,500},{.9f,600}};
        for(float[] s:springs){
            long a=new SpringCurve(MotionStyle.damping(s[0],soft),MotionStyle.stiffness(s[1],soft),0).durationMs(),b=new SpringCurve(s[0],s[1],0).durationMs(),c=new SpringCurve(MotionStyle.damping(s[0],fast),MotionStyle.stiffness(s[1],fast),0).durationMs();
            check(a>=b&&b>=c&&a>c,"spring "+s[0]+"/"+s[1]+": "+a+" "+b+" "+c);
        }

        // Bounds: Lembut never below .6, Cepat never above .97; a damping already past a bound is left alone.
        for(float d=.6f;d<=1.0001f;d+=.01f)check(MotionStyle.damping(d,soft)>=.6f-1e-6f,"Lembut floor "+d);
        for(float d=.3f;d<=.9701f;d+=.01f)check(MotionStyle.damping(d,fast)<=.97f+1e-6f,"Cepat ceiling "+d);
        check(MotionStyle.damping(.62f,soft)==.6f&&MotionStyle.damping(.6f,soft)==.6f&&MotionStyle.damping(.55f,soft)==.55f,"Lembut at the floor");
        check(MotionStyle.damping(.95f,fast)==.97f&&MotionStyle.damping(.97f,fast)==.97f&&MotionStyle.damping(.99f,fast)==.99f,"Cepat at the ceiling");

        // Wiring: springs and every fixed-length animation go through the style; the profiler reads the animators.
        String ui=read("app/src/main/java/id/dot/launcher/Ui.java"),back=read("app/src/main/java/id/dot/launcher/BackNavigation.java");
        check(ui.contains("new SpringCurve(MotionStyle.damping(damping,style),MotionStyle.stiffness(stiffness,style),velocity)"),"Ui.spring uses the style");
        check(back.contains("new SpringCurve(MotionStyle.damping(damping,style),MotionStyle.stiffness(stiffness,style),0)"),"BackNavigation.spring uses the style");
        try(java.util.stream.Stream<Path> all=Files.walk(Paths.get("app/src/main/java"))){
            for(Path path:(Iterable<Path>)all.filter(p->p.toString().endsWith(".java"))::iterator){
                Matcher m=Pattern.compile("setDuration\\(([^;]*?)\\)[.;]").matcher(read(path.toString()));
                while(m.find()){String arg=m.group(1);check(arg.startsWith("ms(")||arg.equals("curve.durationMs()"),path.getFileName()+": fixed length outside Gaya gerak: "+arg);}
            }
        }
        System.out.println("MotionStyle: "+n+" checks passed");
    }
}
