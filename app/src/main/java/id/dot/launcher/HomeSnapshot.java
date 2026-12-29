package id.dot.launcher;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * What Home last showed, for a cold start (ColdStart): each app's key, label and category, and the packages with a Dual
 * Apps clone. Text, one app per line, tab-separated; each icon is a PNG file named by fileName. Parsing skips any line
 * it cannot read and never throws.
 */
final class HomeSnapshot {
    static final String HEADER="dot-home-snapshot 1";
    /** At most this many apps: each is a PNG decode on the main thread before Home's first frame. */
    static final int MAX=48;
    private HomeSnapshot(){}
    static final class Entry {
        final String key,label;final int category;
        Entry(String key,String label,int category){this.key=key;this.label=label;this.category=category;}
    }
    static final class Parsed {
        final List<Entry> apps;final Set<String> clones;
        Parsed(List<Entry> apps,Set<String> clones){this.apps=apps;this.clones=clones;}
    }
    static String format(List<Entry> apps,Collection<String> clones){
        StringBuilder b=new StringBuilder(HEADER).append("\nclones");
        for(String c:clones)if(plain(c))b.append('\t').append(c);
        b.append('\n');
        for(Entry e:apps)if(plain(e.key))b.append("app\t").append(e.key).append('\t').append(e.category).append('\t').append(clean(e.label)).append('\n');
        return b.toString();
    }
    static Parsed parse(String text){
        ArrayList<Entry> apps=new ArrayList<>();LinkedHashSet<String> clones=new LinkedHashSet<>();
        if(text!=null&&text.startsWith(HEADER+"\n")){
            HashSet<String> seen=new HashSet<>();
            for(String line:text.split("\n")){
                String[] f=line.split("\t",-1);
                if(f[0].equals("clones")){for(int i=1;i<f.length;i++)if(!f[i].isEmpty())clones.add(f[i]);}
                else if(f[0].equals("app")&&f.length==4&&!f[1].isEmpty()&&apps.size()<MAX&&!seen.contains(f[1])){
                    try{apps.add(new Entry(f[1],f[3],Integer.parseInt(f[2])));seen.add(f[1]);}catch(NumberFormatException skip){}
                }
            }
        }
        return new Parsed(apps,clones);
    }
    /** The icon's file name: the same for a key every time, and safe on any file system. */
    static String fileName(String key){
        try{
            byte[] d=MessageDigest.getInstance("SHA-1").digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder b=new StringBuilder("icon-");for(byte x:d)b.append(String.format(Locale.ROOT,"%02x",x));return b.append(".png").toString();
        }catch(NoSuchAlgorithmException never){return "icon-"+Integer.toHexString(key.hashCode())+".png";}
    }
    private static boolean plain(String s){return s!=null&&!s.isEmpty()&&s.indexOf('\t')<0&&s.indexOf('\n')<0&&s.indexOf('\r')<0;}
    private static String clean(String s){return s==null?"":s.replace('\t',' ').replace('\n',' ').replace('\r',' ');}
}
