package id.dot.launcher;

/** Android application categories plus explicit local categorization; undefined stays Other. */
final class AppCategories {
    static final int ALL=-1,OTHER=0,GAMES=1,MEDIA=2,SOCIAL=3,PRODUCTIVITY=4,NEWS=5,MAPS=6,TOOLS=7,FINANCE=8,SHOPPING=9,COUNT=10;
    static final String[] NAMES={"Lainnya","Game","Media","Sosial & komunikasi","Produktivitas","Berita","Peta & perjalanan","Alat & sistem","Keuangan","Belanja"};
    static int sanitize(int category){return category>=0&&category<COUNT?category:OTHER;}
    static String label(int category){return category==ALL?"Semua kategori":NAMES[sanitize(category)];}
    static int androidCategory(int category,String pkg){
        switch(category){
        case 0:return GAMES;
        case 1:case 2:case 3:return MEDIA;
        case 4:return SOCIAL;
        case 5:return NEWS;
        case 6:return MAPS;
        case 7:return PRODUCTIVITY;
        case 8:return TOOLS;
        default:
            if("com.android.settings".equals(pkg)||"com.miui.securitycenter".equals(pkg)
                    ||"com.android.documentsui".equals(pkg)||"com.google.android.documentsui".equals(pkg)
                    ||"com.mi.android.globalFileexplorer".equals(pkg))return TOOLS;
            return OTHER;
        }
    }
    static boolean matches(int selected,int actual){return selected==ALL||selected==sanitize(actual);}
}
