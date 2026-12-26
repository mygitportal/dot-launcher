package id.dot.launcher;
final class ProfileKey {
    private static final String SUFFIX="@profile:";
    static String key(String component,boolean primary,long serial){return primary?component:serial>=0?component+SUFFIX+serial:"";}
    static boolean additional(String key){return key!=null&&key.contains(SUFFIX);}
    static String component(String key){if(key==null)return "";int i=key.indexOf(SUFFIX);return i<0?key:key.substring(0,i);}
}
