package id.dot.launcher;
final class ProfileKey {
    private static final String SUFFIX="@profile:";
    static String key(String component,boolean primary,long serial){return primary?component:serial>=0?component+SUFFIX+serial:"";}
    static boolean additional(String key){return key!=null&&key.contains(SUFFIX);}
    /** The profile serial in an additional profile's key; -1 for the current profile, -2 for a key that cannot be read. */
    static long serial(String key){int i=key==null?-1:key.indexOf(SUFFIX);if(i<0)return -1;try{long s=Long.parseLong(key.substring(i+SUFFIX.length()));return s>=0?s:-2;}catch(NumberFormatException bad){return -2;}}
    static String component(String key){if(key==null)return "";int i=key.indexOf(SUFFIX);return i<0?key:key.substring(0,i);}
}
