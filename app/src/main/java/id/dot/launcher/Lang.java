package id.dot.launcher;

import java.util.HashMap;

/**
 * UI text in the phone's language, gettext style: the Indonesian text in the code is the key and LangEn holds its
 * English. Indonesian when the system language is Indonesian, English for any other. Translate where the text is shown,
 * never in a static field: a change of language recreates the activity but keeps static fields. Pure, so the JVM tests
 * pin it; tests/LangTest checks that every key in the code has its English, with the same format specifiers.
 */
final class Lang {
    private Lang(){}
    private static final HashMap<String,String> EN=new HashMap<>();
    static{for(int i=0;i+1<LangEn.PAIRS.length;i+=2)EN.put(LangEn.PAIRS[i],LangEn.PAIRS[i+1]);}
    private static volatile boolean english;

    /** From each activity's onCreate, before it builds a view: language is the system locale's language code. */
    static void use(String language){english=!"in".equals(language)&&!"id".equals(language);}
    static boolean english(){return english;}
    /** text in the UI language: its English, or text itself in Indonesian (or while it has no English). */
    static String t(String text){
        if(!english||text==null)return text;
        String e=EN.get(text);return e==null?text:e;
    }
    /** String.format of t(format), in the default locale as String.format(String, Object...) is. */
    static String f(String format,Object... args){return String.format(t(format),args);}
    /** A count in text that has one form in Indonesian, "%d aplikasi"; its English has a singular and a plural, "%d app|%d apps". */
    static String n(int count,String format){
        String s=t(format);int bar=s.indexOf('|');
        if(bar>=0)s=count==1?s.substring(0,bar):s.substring(bar+1);
        return String.format(s,count);
    }
    /** Marks text kept in data and shown later through t(), as gettext's N_(): returns it unchanged; LangTest finds its English. */
    static String key(String text){return text;}
}
