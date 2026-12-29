package id.dot.launcher;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class HomeSnapshotTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    public static void main(String[] args)throws Exception{
        List<HomeSnapshot.Entry> apps=Arrays.asList(
            new HomeSnapshot.Entry("com.whatsapp/com.whatsapp.Main","WhatsApp",4),
            new HomeSnapshot.Entry("com.whatsapp/com.whatsapp.Main@profile:11","WhatsApp Dual",4),
            new HomeSnapshot.Entry("com.a/com.a.Main","Tab\there\nnewline",-1));
        String text=HomeSnapshot.format(apps,Arrays.asList("com.whatsapp","bad\tpkg"));
        HomeSnapshot.Parsed p=HomeSnapshot.parse(text);
        check(p.apps.size()==3&&p.apps.get(1).key.equals("com.whatsapp/com.whatsapp.Main@profile:11")&&p.apps.get(1).label.equals("WhatsApp Dual")&&p.apps.get(0).category==4,"round trip keeps keys, labels, categories and order");
        check(p.apps.get(2).label.equals("Tab here newline")&&p.apps.get(2).category==-1,"a tab or newline in a label cannot break the line");
        check(p.clones.equals(Collections.singleton("com.whatsapp")),"clone packages kept, an unsafe one dropped");
        check(HomeSnapshot.parse(null).apps.isEmpty()&&HomeSnapshot.parse("").apps.isEmpty()&&HomeSnapshot.parse("dot-home-snapshot 2\napp\tk\t1\tx\n").apps.isEmpty(),"no file, an empty one or another version reads as nothing");
        String broken=HomeSnapshot.HEADER+"\napp\tonly-two\nnoise\napp\tk1\tNaN\tx\napp\tk2\t3\tTwo\napp\tk2\t5\tAgain\napp\t\t1\tNoKey\n";
        HomeSnapshot.Parsed q=HomeSnapshot.parse(broken);
        check(q.apps.size()==1&&q.apps.get(0).key.equals("k2")&&q.apps.get(0).label.equals("Two"),"bad, empty-key and repeated lines are skipped");
        StringBuilder many=new StringBuilder(HomeSnapshot.HEADER).append('\n');for(int i=0;i<100;i++)many.append("app\tk").append(i).append("\t1\tL\n");
        check(HomeSnapshot.parse(many.toString()).apps.size()==HomeSnapshot.MAX,"at most MAX apps are read");
        String f=HomeSnapshot.fileName("com.whatsapp/com.whatsapp.Main@profile:11");
        check(f.equals(HomeSnapshot.fileName("com.whatsapp/com.whatsapp.Main@profile:11"))&&!f.equals(HomeSnapshot.fileName("com.whatsapp/com.whatsapp.Main"))&&f.matches("icon-[0-9a-f]{40}\\.png"),"icon file names are stable, distinct and safe");
        check(ProfileKey.serial("a/b")==-1&&ProfileKey.serial("a/b@profile:11")==11&&ProfileKey.serial("a/b@profile:x")==-2&&ProfileKey.serial("a/b@profile:-3")==-2,"the profile serial comes from the key");

        String main=read("app/src/main/java/id/dot/launcher/MainActivity.java"),icons=read("app/src/main/java/id/dot/launcher/AppIcons.java"),cold=read("app/src/main/java/id/dot/launcher/ColdStart.java");
        check(main.contains("coldStart.load();\n        homeScreen.showHome();")&&main.contains("gridHome.leaveEdit();coldStart.save();}"),"loaded before Home's first frame, saved when Dot stops");
        check(icons.contains("if(!activity.visible||a.stub()){view.setImageDrawable(activity.coldStart.placeholder(key));return;}")&&!icons.contains("rounded(panel(),13)"),"a stand-in decodes nothing, and every waiting icon shows its saved one");
        check(cold.contains("if(!activity.appsLoaded||activity.startupFailed)return;")&&cold.contains("a.stub()")&&cold.contains("!old.sameAs(icon)"),"only real apps from a finished scan are saved, and an unchanged icon is not written again");
        check(read("app/src/main/java/id/dot/launcher/HomeScreen.java").contains(".append(a.stub()?\"~\":\"\")")&&read("app/src/main/java/id/dot/launcher/HomeGridScreen.java").contains("a.stub()?a.label+\"~\":a.label"),"Home redraws when the scan replaces the stand-ins");
        System.out.println("HomeSnapshot: "+n+" checks passed");
    }
}
