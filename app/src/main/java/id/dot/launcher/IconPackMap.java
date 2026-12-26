package id.dot.launcher;

import java.util.*;

/** Parsed contents of an ADW/Nova style appfilter.xml. No Android dependencies. */
final class IconPackMap {
    private final HashMap<String,String> drawables=new HashMap<>();
    final ArrayList<String> backs=new ArrayList<>();
    String mask,upon;
    float scale=1f;
    /** "ComponentInfo{pkg/cls}" to "pkg/cls"; short class names are expanded. Null when malformed. */
    static String key(String component){
        if(component==null||!component.startsWith("ComponentInfo{")||!component.endsWith("}"))return null;
        String body=component.substring(14,component.length()-1);
        int slash=body.indexOf('/');
        if(slash<=0||slash==body.length()-1)return null;
        String pkg=body.substring(0,slash),cls=body.substring(slash+1);
        return pkg+"/"+(cls.startsWith(".")?pkg+cls:cls);
    }
    void add(String component,String drawable){
        String key=key(component);
        if(key!=null&&drawable!=null&&!drawable.isEmpty()&&!drawables.containsKey(key))drawables.put(key,drawable);
    }
    void setScale(String value){
        try{float f=Float.parseFloat(value);if(f>=.3f&&f<=1.5f)scale=f;}catch(RuntimeException ignored){}
    }
    String drawable(String flattenedComponent){return drawables.get(flattenedComponent);}
    int size(){return drawables.size();}
    /** Stable background choice so an app keeps the same plate between launches. */
    String back(String key){return backs.isEmpty()?null:backs.get((key.hashCode()&0x7fffffff)%backs.size());}
}
