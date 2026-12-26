package id.dot.launcher;

import java.util.*;

public final class HomeGridFormatTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static boolean at(HomeGrid.Item i,int page,int x,int y){return i!=null&&i.page()==page&&i.x()==x&&i.y()==y;}
    private static boolean span(HomeGrid.Item i,int sx,int sy){return i!=null&&i.spanX()==sx&&i.spanY()==sy;}
    private static String head(String size){return "dot-home 1 "+size+"\n";}
    private static int count(String text){HomeGrid g=HomeGrid.parse(text);return g==null?-1:g.items().size();}
    private static boolean same(HomeGrid a,HomeGrid b){
        if(a.columns()!=b.columns()||a.rows()!=b.rows()||a.pages()!=b.pages()||a.items().size()!=b.items().size())return false;
        for(int k=0;k<a.items().size();k++){
            HomeGrid.Item x=a.items().get(k),y=b.items().get(k);
            if(x.kind!=y.kind||!x.key.equals(y.key)||x.widgetId!=y.widgetId||!x.name().equals(y.name())||!x.apps().equals(y.apps())
                ||x.page()!=y.page()||x.x()!=y.x()||x.y()!=y.y()||x.spanX()!=y.spanX()||x.spanY()!=y.spanY())return false;
        }
        return true;
    }
    public static void main(String[] args){
        format();
        robustness();
        limits();
        fuzz();
        legacy();
        System.out.println("HomeGridFormat: "+n+" checks passed");
    }

    private static void format(){
        HomeGrid g=new HomeGrid(4,6);g.addPage();
        g.place(HomeGrid.clock(4,2),0,0,0);g.place(HomeGrid.widget(57,4,2),0,0,2);g.place(HomeGrid.recents(4,1),0,0,4);
        g.place(HomeGrid.app("com.a/com.a.Main"),0,0,5);
        g.place(HomeGrid.folder("folder:1","Game & Fun \uD83C\uDFAE",Arrays.asList("com.b/.B","com x/.Y%")),1,2,3);
        String text=g.serialize();
        check(text.equals("dot-home 1 4 6 2\nC 0 0 0 4 2\nW 0 0 2 4 2 57\nR 0 0 4 4 1\nA 0 0 5 com.a/com.a.Main\nF 1 2 3 folder:1 Game%20&%20Fun%20%F0%9F%8E%AE com.b/.B com%20x/.Y%25\n"),"exact text form");
        HomeGrid back=HomeGrid.parse(text);
        check(back!=null&&same(g,back)&&back.serialize().equals(text),"round trip");
        HomeGrid.Item f=back.find("com x/.Y%");
        check(f!=null&&f.kind==HomeGrid.FOLDER&&f.key.equals("folder:1")&&f.name().equals("Game & Fun \uD83C\uDFAE")&&f.apps().equals(Arrays.asList("com.b/.B","com x/.Y%"))&&at(f,1,2,3),"escaped fields restored");
        check(HomeGrid.parse(new HomeGrid(5,7).serialize()).serialize().equals("dot-home 1 5 7 1\n"),"empty grid");
        // Every character class survives: controls, separators, percent, non-ASCII and pairs outside the BMP.
        String odd="a b\tc\nd\re%25f\u0000\u007f\u00e9\u4e2d\uD83D\uDE00 /.x";
        HomeGrid h=new HomeGrid(4,5);h.add(HomeGrid.app(odd));h.add(HomeGrid.folder(odd+"id",odd,Arrays.asList(odd+"1",odd+"2")));
        String t=h.serialize();
        check(t.indexOf('\t')<0&&t.indexOf('\r')<0&&t.split("\n").length==3&&t.chars().allMatch(c->c<0x7F),"text form is one line per item, printable ASCII only");
        HomeGrid hb=HomeGrid.parse(t);
        check(hb!=null&&same(h,hb)&&hb.find(odd).kind==HomeGrid.APP&&hb.find(odd+"2").name().equals(odd.trim()),"odd characters round trip");
        // Random grids with random text round trip exactly.
        Random rnd=new Random(7);String alphabet="ab%/ .:\t\n\u00e9\u4e2d\uD83C\uDFAE";
        for(int round=0;round<200;round++){
            HomeGrid r=new HomeGrid(4+rnd.nextInt(3),5+rnd.nextInt(4));int widgetId=rnd.nextInt(1000);
            while(rnd.nextInt(5)>0)r.addPage();
            for(int k=0;k<40;k++){
                StringBuilder s=new StringBuilder();int len=1+rnd.nextInt(12);
                for(int c=0;c<len;c++){char ch=alphabet.charAt(rnd.nextInt(alphabet.length()));if(Character.isHighSurrogate(ch)){s.append("\uD83C\uDFAE");c++;}else if(!Character.isLowSurrogate(ch))s.append(ch);}
                int page=rnd.nextInt(r.pages()),x=rnd.nextInt(r.columns()),y=rnd.nextInt(r.rows());
                switch(rnd.nextInt(5)){
                    case 0:r.place(HomeGrid.app(s.toString()),page,x,y);break;
                    case 1:r.place(HomeGrid.folder("id"+s,s.toString(),Arrays.asList(s+"m1",s+"m2",s+"m3")),page,x,y);break;
                    case 2:r.place(HomeGrid.widget(widgetId+=1+rnd.nextInt(100000),1+rnd.nextInt(6),1+rnd.nextInt(8)),page,x,y);break;
                    case 3:r.place(HomeGrid.clock(1+rnd.nextInt(6),1+rnd.nextInt(3)),page,x,y);break;
                    default:r.place(HomeGrid.recents(1+rnd.nextInt(6),1),page,x,y);
                }
            }
            HomeGrid rb=HomeGrid.parse(r.serialize());
            check(rb!=null&&same(r,rb)&&rb.serialize().equals(r.serialize()),"random round trip "+round);
        }
        HomeGrid w=new HomeGrid(4,5);w.add(HomeGrid.widget(Integer.MAX_VALUE,2,2));w.add(HomeGrid.widget(0,1,1));
        check(same(w,HomeGrid.parse(w.serialize())),"widget id range round trips");
    }

    private static void robustness(){
        for(String bad:new String[]{null,"","\n","garbage","dot-home","dot-home 1","dot-home 1 4 6","dot-home 1 4 6 1 9","dot-home2 1 4 6 1","DOT-HOME 1 4 6 1",
                "dot-home 2 4 6 1","dot-home 0 4 6 1","dot-home x 4 6 1","dot-home 1 x 6 1","dot-home 1 4 -6 1","dot-home 1 4 6 +1","dot-home 1 4 6 99999999999","\ndot-home 1 4 6 1"})
            check(HomeGrid.parse(bad)==null,"rejected header: "+bad);
        HomeGrid g=HomeGrid.parse("dot-home 1 4 6 1");
        check(g!=null&&g.columns()==4&&g.rows()==6&&g.pages()==1&&g.items().isEmpty(),"header without newline");
        g=HomeGrid.parse("dot-home 1 9 2 99\n");check(g!=null&&g.columns()==6&&g.rows()==5&&g.pages()==7,"header sizes sanitized");
        g=HomeGrid.parse("dot-home 1 4 6 0\n");check(g!=null&&g.pages()==1,"at least one page");
        g=HomeGrid.parse("  dot-home\t1  4 6 1 \r\nA 0 0 0 a\r\n\n   \nA\t0 1 0  b \r\n");
        check(g!=null&&g.items().size()==2&&at(g.find("a"),0,0,0)&&at(g.find("b"),0,1,0),"spaces, tabs, blank lines and CRLF tolerated");
        String h=head("4 5 2");
        String[] skipped={"X 0 0 0 a","a 0 0 0 a","AA 0 0 0 a","A","A 0 0","A 0 0 0","A 0 x 0 a","A 0 0 -1 a","A 0 0 0 a extra","A 0 0 0 bad%G1","A 0 0 0 bad%2","A 0 0 0 %",
            "A 0 4 0 a","A 0 0 5 a","A 2 0 0 a","A 0 99999999999 0 a","F 0 0 0 id","F 0 0 0 id name","F 0 0 0 id%ZZ name m","F 0 0 0 id name m%Z","F 0 0 0 id n%E9%2 m",
            "W 0 0 0 1 1","W 0 0 0 1 1 -5","W 0 0 0 1 1 99999999999","W 0 0 0 0 1 5","W 0 0 0 1 0 5","W 0 0 0 1 1 5 6","W 0 3 0 2 1 5","C 0 0 0 4","C 0 0 0 0 2","C 0 0 0 4 2 1","R 0 0 0 4","R 0 0 4 4 2"};
        for(String line:skipped)check(count(h+line+"\n")==0,"skipped: "+line);
        g=HomeGrid.parse(h+"A 0 0 0 first\nA 0 0 0 overlap\nA 0 1 0 first\nW 1 0 0 2 2 5\nW 1 2 0 1 1 5\nC 1 0 2 4 2\nC 1 0 4 1 1\nR 0 0 1 4 1\nR 0 0 2 4 1\n"
            +"F 0 1 0 f1 One first m1 m1 m2\nF 0 2 0 f1 Again m3\nF 0 3 0 f2 Two first m2\nA 0 0 4 m1\nF 0 1 4 f3 Three m4\n");
        check(g!=null&&g.items().size()==6,"later duplicates and overlaps skipped");
        check(at(g.find("first"),0,0,0)&&g.removeWidget(5)&&at(g.find("m4"),0,1,4),"first of each kept");
        HomeGrid.Item f1=g.find("m2");check(f1!=null&&f1.key.equals("f1")&&f1.apps().equals(Arrays.asList("m1","m2")),"members already on Home dropped from a folder");
        check(g.find("m3")==null,"duplicate folder id skipped");
        g=HomeGrid.parse(h+"W 0 0 0 9 9 5\nC 1 0 0 6 1\n");
        check(g!=null&&span(g.items().get(0),4,5)&&span(g.items().get(1),4,1),"oversized spans clamped to the grid");
        StringBuilder members=new StringBuilder("F 0 0 0 big Big");for(int i=0;i<30;i++)members.append(" m").append(i);
        g=HomeGrid.parse(h+members+"\n");check(g!=null&&g.find("m0").apps().size()==16&&g.find("m16")==null,"folder members capped at 16");
        members.append(" bad%");g=HomeGrid.parse(h+members+"\n");check(g!=null&&g.items().size()==1,"members after the cap are not read");
        g=HomeGrid.parse(h+"A 0 0 0 a%2Fb%2fc\nA 0 1 0 %C3%A9%FF\n");
        check(g!=null&&g.find("a/b/c")!=null&&g.find("\u00e9\uFFFD")!=null,"hex in either case, invalid UTF-8 replaced");
        g=HomeGrid.parse(h+"A 0 0 0 raw\u00e9\u4e2d\n");check(g!=null&&g.find("raw\u00e9\u4e2d")!=null,"unescaped non-ASCII accepted");
        g=HomeGrid.parse(h+"F 0 0 0 f %20 a\n");check(g!=null&&g.find("a").name().equals("Folder"),"blank name becomes Folder");
        g=HomeGrid.parse(h+"A 0 0 0 a\nbroken line\nA 0 1 0 b");check(g!=null&&g.items().size()==2,"last line without newline");
    }

    private static void limits(){
        String h=head("4 5 1"),line="A 0 0 0 a\n";
        StringBuilder text=new StringBuilder(h).append(line);while(text.length()<HomeGrid.MAX_BYTES)text.append(' ');
        check(text.length()==HomeGrid.MAX_BYTES&&count(text.toString())==1,"exactly 256 KB accepted");
        check(HomeGrid.parse(text+" ")==null,"one byte more rejected");
        StringBuilder wide=new StringBuilder(h).append(line);while(wide.length()<HomeGrid.MAX_BYTES/2+100)wide.append('\u00e9');
        check(wide.length()<HomeGrid.MAX_BYTES&&HomeGrid.parse(wide.toString())==null,"limit counts UTF-8 bytes");
        StringBuilder emoji=new StringBuilder(h).append(line);while(emoji.length()<HomeGrid.MAX_BYTES/2-200)emoji.append("\uD83D\uDE00");
        check(HomeGrid.parse(emoji.toString())!=null,"pairs count four bytes");
        StringBuilder entries=new StringBuilder(head("6 8 7"));
        for(int i=0;i<399;i++)entries.append("? bad\n");
        check(count(entries+"A 0 0 0 last\n")==1,"entry 400 is read");
        check(count(entries+"? bad\nA 0 0 0 last\n")==0,"entries after 400 ignored");
        StringBuilder all=new StringBuilder(head("6 8 7"));
        for(int i=0;i<450;i++)all.append("A ").append(i/48%7).append(' ').append(i%6).append(' ').append(i/6%8).append(" k").append(i).append('\n');
        HomeGrid g=HomeGrid.parse(all.toString());check(g!=null&&g.items().size()==336&&g.pages()==7,"seven full pages, overlapping rest skipped");
        n+=HomeGridTest.valid(g,"parsed full grid");
        // The model refuses growth that would make its text form unreadable, so parse(serialize()) always works.
        HomeGrid big=new HomeGrid(6,8);StringBuilder pad=new StringBuilder();for(int i=0;i<3000;i++)pad.append('%');
        int added=0;while(big.add(HomeGrid.app(added+pad.toString())))added++;
        String out=big.serialize();
        check(added>0&&added<336&&out.length()<=HomeGrid.MAX_BYTES&&out.length()>HomeGrid.MAX_BYTES-9100,"text budget stops adds near 256 KB");
        check(big.add(HomeGrid.app("short"))&&big.serialize().length()<=HomeGrid.MAX_BYTES,"small item still fits the budget");
        HomeGrid back=HomeGrid.parse(big.serialize());check(back!=null&&same(big,back),"budget-full grid round trips");
        ArrayList<String> first=new ArrayList<>(),second=new ArrayList<>();for(int i=0;i<16;i++){first.add("a"+i+pad);second.add("b"+i+pad);}
        HomeGrid two=new HomeGrid(4,5);
        check(two.add(HomeGrid.folder("f1","F",first))&&!two.add(HomeGrid.folder("f2","F",second))&&two.items().size()==1,"a second 144 KB folder does not fit");
        HomeGrid folders=new HomeGrid(6,8);int made=0;
        for(int i=0;i<336;i++){ArrayList<String> m=new ArrayList<>();for(int k=0;k<16;k++)m.add(i+"-"+k+pad.substring(0,200));if(folders.add(HomeGrid.folder("f"+i,"F",m)))made++;}
        check(made<336&&folders.serialize().length()<=HomeGrid.MAX_BYTES&&same(folders,HomeGrid.parse(folders.serialize())),"folders limited by the budget too");
    }

    /** Corrupted text never throws, and whatever parses is a valid grid. */
    private static void fuzz(){
        HomeGrid g=HomeGrid.fromLegacy(Arrays.asList("com.a/.A","com.b/.B","com.c/.C","com.d/.D","com.e/.E"),true,12,180,true,5,6);
        g.add(HomeGrid.folder("folder:x","Kerja \u00e9",Arrays.asList("m1","m 2","m%3")));
        String base=g.serialize();Random rnd=new Random(2024);String noise=" \n\t\r%0123456789AFWCRaz-\u00e9\uD83D";
        int parsed=0;
        for(int round=0;round<4000;round++){
            StringBuilder s=new StringBuilder(base);int edits=1+rnd.nextInt(6);
            for(int e=0;e<edits&&s.length()>0;e++){
                int pos=rnd.nextInt(s.length());
                switch(rnd.nextInt(4)){
                    case 0:s.setCharAt(pos,noise.charAt(rnd.nextInt(noise.length())));break;
                    case 1:s.delete(pos,Math.min(s.length(),pos+1+rnd.nextInt(8)));break;
                    case 2:s.insert(pos,noise.charAt(rnd.nextInt(noise.length())));break;
                    default:int end=s.indexOf("\n",pos);if(end>0)s.insert(end+1,s.substring(s.lastIndexOf("\n",pos)+1,end+1));
                }
            }
            HomeGrid r;
            try{r=HomeGrid.parse(s.toString());}catch(RuntimeException ex){throw new AssertionError("parse threw on round "+round+": "+ex);}
            if(r!=null){parsed++;n+=HomeGridTest.valid(r,"fuzz "+round);}
        }
        check(parsed>1000,"most corrupted texts still parse");
    }

    private static void legacy(){
        List<String> favs=Arrays.asList("f0","f1","f2","f3","f4","f5","f6","f7");
        HomeGrid g=HomeGrid.fromLegacy(favs,true,57,140,true,4,6);
        List<HomeGrid.Item> items=g.items();
        check(items.size()==11&&g.pages()==2,"clock, widget, recents and eight favorites");
        check(items.get(0).kind==HomeGrid.CLOCK&&at(items.get(0),0,0,0)&&span(items.get(0),4,2),"clock across the top");
        check(items.get(1).kind==HomeGrid.WIDGET&&items.get(1).widgetId==57&&at(items.get(1),0,0,2)&&span(items.get(1),4,2),"widget below, 140 dp is two rows");
        check(items.get(2).kind==HomeGrid.RECENTS&&at(items.get(2),0,0,4)&&span(items.get(2),4,1),"recents row");
        boolean order=true;for(int i=0;i<8;i++)order&=items.get(3+i).key.equals("f"+i)&&span(items.get(3+i),1,1);
        check(order&&at(g.find("f0"),0,0,5)&&at(g.find("f3"),0,3,5)&&at(g.find("f4"),1,0,0)&&at(g.find("f7"),1,3,0),"favorites in order, overflow on the next page");
        n+=HomeGridTest.valid(g,"legacy");
        int[][] heights={{120,2},{140,2},{180,2},{240,3},{96,1},{260,3},{0,1},{-50,1},{39,1},{40,1},{10000,6},{Integer.MAX_VALUE,6},{Integer.MIN_VALUE,1}};
        for(int[] hr:heights){
            HomeGrid w=HomeGrid.fromLegacy(null,false,3,hr[0],false,4,6);
            check(w.items().size()==1&&span(w.items().get(0),4,hr[1])&&at(w.items().get(0),0,0,0),"widget "+hr[0]+" dp is "+hr[1]+" rows");
        }
        g=HomeGrid.fromLegacy(favs,true,9,240,true,4,5);
        check(at(g.items().get(1),0,0,2)&&span(g.items().get(1),4,3)&&at(g.items().get(2),1,0,0)&&at(g.find("f0"),1,0,1)&&at(g.find("f7"),1,3,2),"page 0 full: recents and favorites continue on page 1");
        g=HomeGrid.fromLegacy(favs,true,9,10000,true,4,5);
        check(at(g.items().get(1),1,0,0)&&span(g.items().get(1),4,5)&&at(g.items().get(2),2,0,0)&&at(g.find("f0"),2,0,1)&&g.pages()==3,"tall widget gets its own page");
        n+=HomeGridTest.valid(g,"tall widget");
        g=HomeGrid.fromLegacy(favs,false,-1,140,false,4,5);
        check(g.items().size()==8&&at(g.find("f0"),0,0,0)&&at(g.find("f7"),0,3,1)&&g.pages()==1,"favorites alone start at the top");
        g=HomeGrid.fromLegacy(Arrays.asList("a","a","",null,"b","c","d","e","f","g","h","i","j"),false,-1,0,true,4,5);
        check(g.items().size()==9&&g.find("h")!=null&&g.find("i")==null&&at(g.find("a"),0,0,1)&&at(g.find("b"),0,1,1),"first eight unique favorites");
        g=HomeGrid.fromLegacy(null,true,0,140,false,5,7);
        check(g.columns()==5&&g.rows()==7&&g.items().size()==2&&span(g.items().get(0),5,2)&&g.items().get(1).widgetId==0&&span(g.items().get(1),5,2),"widget id 0 kept, blocks span the sanitized width");
        g=HomeGrid.fromLegacy(Collections.<String>emptyList(),false,-1,140,false,2,99);
        check(g.items().isEmpty()&&g.columns()==4&&g.rows()==8&&g.pages()==1,"nothing to migrate");
        g=HomeGrid.fromLegacy(favs,true,5,180,true,6,8);
        check(g.pages()==1&&at(g.find("f0"),0,0,5)&&at(g.find("f5"),0,5,5)&&at(g.find("f6"),0,0,6)&&at(g.find("f7"),0,1,6),"6x8 grid holds everything on page 0");
        check(same(g,HomeGrid.parse(g.serialize())),"migrated grid round trips");
    }
}
