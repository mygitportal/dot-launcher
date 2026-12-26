package id.dot.launcher;

import java.util.*;

public final class HomeGridTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static boolean at(HomeGrid.Item i,int page,int x,int y){return i!=null&&i.page()==page&&i.x()==x&&i.y()==y;}
    private static boolean span(HomeGrid.Item i,int sx,int sy){return i!=null&&i.spanX()==sx&&i.spanY()==sy;}
    /** Bounds, no overlap, unique contents and a text form that parses back to the same grid. */
    static int valid(HomeGrid g,String desc){
        int start=n;
        check(g.columns()>=4&&g.columns()<=6&&g.rows()>=5&&g.rows()<=8&&g.pages()>=1&&g.pages()<=7,desc+": size");
        HashSet<String> apps=new HashSet<>(),folders=new HashSet<>();HashSet<Integer> widgets=new HashSet<>();int clocks=0,recents=0,area=0;
        for(HomeGrid.Item i:g.items()){
            check(i.page()>=0&&i.page()<g.pages()&&i.x()>=0&&i.y()>=0&&i.spanX()>=1&&i.spanY()>=1&&i.x()+i.spanX()<=g.columns()&&i.y()+i.spanY()<=g.rows(),desc+": in bounds");
            if(!i.resizable())check(i.spanX()==1&&i.spanY()==1,desc+": icons are 1x1");
            for(int y=i.y();y<i.y()+i.spanY();y++)for(int x=i.x();x<i.x()+i.spanX();x++)check(g.cellAt(i.page(),x,y)==i,desc+": no overlap");
            area+=i.spanX()*i.spanY();
            if(i.kind==HomeGrid.APP)check(apps.add(i.key),desc+": app once");
            if(i.kind==HomeGrid.FOLDER){check(folders.add(i.key)&&!i.apps().isEmpty()&&i.apps().size()<=HomeGrid.MAX_FOLDER,desc+": folder");for(String a:i.apps())check(apps.add(a),desc+": member once");}
            if(i.kind==HomeGrid.WIDGET)check(widgets.add(i.widgetId),desc+": widget once");
            if(i.kind==HomeGrid.CLOCK)clocks++;
            if(i.kind==HomeGrid.RECENTS)recents++;
        }
        int covered=0;
        for(int p=0;p<g.pages();p++)for(int y=0;y<g.rows();y++)for(int x=0;x<g.columns();x++)if(g.cellAt(p,x,y)!=null)covered++;
        check(covered==area&&clocks<=1&&recents<=1,desc+": cells and blocks");
        String text=g.serialize();
        check(text.length()<=HomeGrid.MAX_BYTES,desc+": fits the parse limit");
        HomeGrid back=HomeGrid.parse(text);
        check(back!=null&&back.serialize().equals(text)&&back.items().size()==g.items().size(),desc+": round trip");
        return n-start;
    }
    private static List<String> keys(HomeGrid g){ArrayList<String> k=new ArrayList<>();for(HomeGrid.Item i:g.items())k.add(i.kind+":"+i.key+":"+i.widgetId);return k;}
    public static void main(String[] args){
        HomeGrid g=new HomeGrid(3,4);
        check(g.columns()==4&&g.rows()==5&&g.pages()==1&&g.items().isEmpty(),"small size raised to 4x5");
        g=new HomeGrid(9,99);check(g.columns()==6&&g.rows()==8,"large size capped at 6x8");
        g=new HomeGrid(Integer.MIN_VALUE,Integer.MAX_VALUE);check(g.columns()==4&&g.rows()==8,"extreme sizes");
        g=new HomeGrid(5,6);check(g.columns()==5&&g.rows()==6&&g.cellAt(0,0,0)==null,"valid size kept");

        // Factories
        check(HomeGrid.app(null)==null&&HomeGrid.app("")==null&&HomeGrid.app("a\uD800")==null,"invalid app keys");
        HomeGrid.Item a=HomeGrid.app("com.a/.A");
        check(a.kind==HomeGrid.APP&&a.key.equals("com.a/.A")&&a.widgetId==-1&&a.page()==-1&&span(a,1,1)&&!a.resizable()&&a.name().isEmpty()&&a.apps().isEmpty(),"app item");
        check(HomeGrid.folder(null,"x",Arrays.asList("a"))==null&&HomeGrid.folder("","x",Arrays.asList("a"))==null,"folder needs an id");
        check(HomeGrid.folder("f","x",null)==null&&HomeGrid.folder("f","x",Arrays.asList("",null))==null,"folder needs a member");
        ArrayList<String> many=new ArrayList<>();for(int i=0;i<20;i++){many.add("m"+i);many.add("m"+i);}many.add(1,null);many.add(2,"");
        HomeGrid.Item f=HomeGrid.folder("f1","  Kerja  ",many);
        check(f.apps().size()==HomeGrid.MAX_FOLDER&&f.apps().get(0).equals("m0")&&f.apps().get(15).equals("m15")&&f.name().equals("Kerja")&&span(f,1,1),"folder dedup, cap and trimmed name");
        try{f.apps().clear();check(false,"members read only");}catch(UnsupportedOperationException e){check(true,"members read only");}
        check(HomeGrid.folder("f","   ",Arrays.asList("a")).name().equals("Folder")&&HomeGrid.folder("f",null,Arrays.asList("a")).name().equals("Folder"),"blank folder name");
        StringBuilder longName=new StringBuilder();for(int i=0;i<39;i++)longName.append('x');longName.append("\uD83C\uDFAE tail");
        check(HomeGrid.folder("f",longName.toString(),Arrays.asList("a")).name().equals(longName.substring(0,39)),"name cap keeps surrogate pairs whole");
        check(HomeGrid.folder("f","a\uDC00b",Arrays.asList("a")).name().equals("a?b"),"lone surrogate in a name replaced");
        check(HomeGrid.widget(-1,2,2)==null,"negative widget id");
        check(span(HomeGrid.widget(0,99,99),6,8)&&span(HomeGrid.widget(7,0,-3),1,1)&&HomeGrid.widget(7,2,2).widgetId==7,"widget spans bounded");
        check(span(HomeGrid.clock(4,2),4,2)&&HomeGrid.clock(4,2).kind==HomeGrid.CLOCK&&HomeGrid.recents(9,0).kind==HomeGrid.RECENTS&&span(HomeGrid.recents(9,0),6,1),"blocks");
        check(HomeGrid.widget(1,1,1).resizable()&&HomeGrid.clock(1,1).resizable()&&!f.resizable(),"resizable kinds");

        // Add: row-major, page by page, new pages up to seven
        g=new HomeGrid(4,5);
        for(int i=0;i<20;i++)check(g.add(HomeGrid.app("app"+i)),"add "+i);
        boolean order=true;for(int i=0;i<20;i++)order&=at(g.find("app"+i),0,i%4,i/4);
        check(order&&g.pages()==1,"first page filled row by row");
        check(g.add(HomeGrid.app("app20"))&&at(g.find("app20"),1,0,0)&&g.pages()==2,"full page opens the next");
        check(g.remove(g.cellAt(0,1,0))&&g.cellAt(0,1,0)==null&&g.find("app1")==null,"remove by item");
        check(g.add(HomeGrid.app("hole"))&&at(g.find("hole"),0,1,0),"first free cell is the earliest hole");
        check(!g.add(HomeGrid.app("app5")),"duplicate app rejected");
        HomeGrid.Item w=HomeGrid.widget(42,4,2);
        check(g.add(w)&&at(w,1,0,1)&&span(w,4,2),"widget takes the first area where it fits");
        check(!g.add(HomeGrid.widget(42,1,1)),"duplicate widget id rejected");
        check(!g.add(w)&&!g.add(null),"attached item or null rejected");
        HomeGrid other=new HomeGrid(4,5);check(!other.add(w)&&other.items().isEmpty(),"item belongs to one grid");
        check(g.add(HomeGrid.clock(4,2))&&!g.add(HomeGrid.clock(1,1)),"one clock");
        check(g.add(HomeGrid.recents(4,1))&&!g.add(HomeGrid.recents(2,1)),"one recents block");
        check(!g.add(HomeGrid.folder("fx","X",Arrays.asList("new","app3"))),"folder with an app already on Home rejected");
        check(g.add(HomeGrid.folder("fx","X",Arrays.asList("n1","n2")))&&!g.add(HomeGrid.folder("fx","Y",Arrays.asList("n3"))),"folder ids unique");
        check(!g.add(HomeGrid.app("n1")),"folder member counts as on Home");
        check(g.find("n2").kind==HomeGrid.FOLDER&&g.find("app3").kind==HomeGrid.APP&&g.find("nope")==null&&g.find(null)==null,"find");
        valid(g,"after adds");
        HomeGrid big=new HomeGrid(4,5);HomeGrid.Item huge=HomeGrid.widget(3,6,8);
        check(big.add(huge)&&span(huge,4,5)&&at(huge,0,0,0),"widget larger than the grid shrinks to it");
        HomeGrid full=new HomeGrid(4,5);int added=0;
        for(int i=0;i<200;i++)if(full.add(HomeGrid.app("p"+i)))added++;
        check(added==140&&full.pages()==HomeGrid.MAX_PAGES&&!full.add(HomeGrid.app("more"))&&full.addPage()==-1,"seven pages at most");
        check(at(full.find("p139"),6,3,4),"last cell of the last page");
        valid(full,"full grid");

        // Place
        g=new HomeGrid(4,5);
        check(g.place(HomeGrid.app("a"),0,2,3)&&at(g.find("a"),0,2,3),"place at a cell");
        check(!g.place(HomeGrid.app("b"),0,2,3)&&g.find("b")==null,"occupied cell rejected");
        check(!g.place(HomeGrid.app("b"),0,-1,0)&&!g.place(HomeGrid.app("b"),0,4,0)&&!g.place(HomeGrid.app("b"),0,0,5)&&!g.place(HomeGrid.app("b"),1,0,0)&&!g.place(HomeGrid.app("b"),-1,0,0),"out of bounds rejected");
        check(!g.place(HomeGrid.widget(1,2,2),0,1,2),"partial overlap rejected");
        check(!g.place(HomeGrid.widget(1,2,2),0,3,0)&&!g.place(HomeGrid.widget(1,2,2),0,0,4),"span past the edge rejected");
        HomeGrid.Item w2=HomeGrid.widget(1,2,2);
        check(g.place(w2,0,0,0)&&g.cellAt(0,1,1)==w2&&g.cellAt(0,2,0)==null,"widget covers its span");
        check(g.addPage()==1&&g.pages()==2&&g.place(HomeGrid.app("b"),1,3,4),"place on an added page");
        HomeGrid.Item wide=HomeGrid.widget(2,6,1);check(g.place(wide,0,0,4)&&span(wide,4,1),"wide widget clamped to the grid");
        valid(g,"after place");

        // Move
        HomeGrid.Item app=g.find("a");
        check(g.move(app,0,3,0)&&at(app,0,3,0)&&g.cellAt(0,2,3)==null&&g.cellAt(0,3,0)==app,"move to a free cell");
        check(!g.move(app,0,3,0),"same cell is no change");
        check(!g.move(app,0,0,0)&&at(app,0,3,0),"move onto another item rejected");
        check(!g.move(app,0,4,0)&&!g.move(app,2,0,0)&&!g.move(app,0,0,-1),"move out of bounds rejected");
        check(g.move(app,1,0,0)&&at(app,1,0,0),"move to another page");
        check(g.move(w2,0,1,1)&&at(w2,0,1,1)&&g.cellAt(0,0,0)==null&&g.cellAt(0,2,2)==w2,"widget moves over its own old cells");
        check(!g.move(w2,0,3,0),"widget move past the edge rejected");
        check(!g.move(HomeGrid.app("detached"),0,0,0),"detached item cannot move");

        // Swap
        HomeGrid.Item b=g.find("b");HomeGrid.Item fold=HomeGrid.folder("f","F",Arrays.asList("x","y"));
        check(g.place(fold,0,0,0)&&g.swap(app,fold)&&at(app,0,0,0)&&at(fold,1,0,0),"swap app and folder across pages");
        check(g.swap(app,b)&&at(app,1,3,4)&&at(b,0,0,0),"swap two apps");
        check(!g.swap(app,app)&&!g.swap(app,w2)&&!g.swap(null,app)&&!g.swap(app,HomeGrid.app("z")),"swap needs two different 1x1 items on the grid");
        HomeGrid.Item small=HomeGrid.widget(9,1,1);check(g.add(small)&&g.swap(small,b),"1x1 widget can swap");

        // Resize
        g=new HomeGrid(4,5);HomeGrid.Item r=HomeGrid.widget(5,2,1);g.place(r,0,0,0);g.place(HomeGrid.app("blocker"),0,3,0);
        check(g.resize(r,3,2)&&span(r,3,2)&&g.cellAt(0,2,1)==r,"widget grows into free cells");
        check(!g.resize(r,4,2)&&span(r,3,2),"growth into another item rejected");
        check(!g.resize(r,3,6)&&!g.resize(r,0,1)&&!g.resize(r,3,2),"out of bounds, empty or unchanged spans rejected");
        check(g.resize(r,1,1)&&span(r,1,1)&&g.cellAt(0,1,0)==null,"widget shrinks");
        check(!g.resize(g.find("blocker"),2,1)&&!g.resize(HomeGrid.widget(6,1,1),2,2),"icons and detached items keep their size");
        HomeGrid.Item clock=HomeGrid.clock(2,1);g.add(clock);check(g.resize(clock,2,2),"blocks resize");
        valid(g,"after resize");

        // Removal by app key and widget id
        g=new HomeGrid(4,5);
        g.add(HomeGrid.app("a"));g.add(HomeGrid.folder("f1","One",Arrays.asList("a2","b")));g.add(HomeGrid.folder("f2","Two",Arrays.asList("c")));g.add(HomeGrid.widget(8,2,2));
        check(g.removeApp("b")&&g.find("a2").apps().equals(Arrays.asList("a2")),"member removed from its folder");
        check(g.removeApp("c")&&g.cellAt(0,2,0)==null&&g.items().size()==3,"emptied folder dropped");
        check(g.removeApp("a")&&g.find("a")==null&&!g.removeApp("a")&&!g.removeApp(null)&&!g.removeApp(""),"app icon removed once");
        check(g.removeWidget(8)&&!g.removeWidget(8)&&g.items().size()==1,"widget removed by id");
        check(!g.remove(HomeGrid.app("x"))&&!g.remove(null),"remove of a stranger");
        HomeGrid.Item gone=g.find("a2");check(g.remove(gone)&&gone.page()==-1&&g.add(gone),"removed item can come back");
        valid(g,"after removals");

        // Pages
        g=new HomeGrid(4,5);
        check(g.addPage()==1&&g.addPage()==2&&g.addPage()==3&&g.pages()==4,"pages added");
        g.place(HomeGrid.app("p2"),2,1,1);
        check(g.dropEmptyPages()==2&&g.pages()==2&&at(g.find("p2"),1,1,1),"empty pages dropped, later pages move down");
        check(g.dropEmptyPages()==0,"nothing left to drop");
        g.removeApp("p2");check(g.dropEmptyPages()==1&&g.pages()==1&&g.dropEmptyPages()==0,"first page always stays");
        check(g.cellAt(0,-1,0)==null&&g.cellAt(7,0,0)==null,"cellAt outside the grid");

        reflow();
        random();
        System.out.println("HomeGrid: "+n+" checks passed");
    }

    private static void reflow(){
        // Five columns to four: icons wrap like text and nothing is lost.
        HomeGrid g=new HomeGrid(5,5);
        for(int i=0;i<10;i++)g.add(HomeGrid.app("a"+i));
        List<String> before=keys(g);
        check(g.setSize(4,5)&&g.columns()==4&&keys(g).equals(before),"reading order kept");
        boolean wrapped=true;for(int i=0;i<10;i++)wrapped&=at(g.find("a"+i),0,i%4,i/4);
        check(wrapped,"icons rewrap row by row");
        check(!g.setSize(4,5)&&!g.setSize(3,2),"same size, also after sanitizing, is no change");
        valid(g,"after rewrap");

        // Icons that still fit stay; only the cut column moves, to the next free cells after it.
        g=new HomeGrid(6,6);
        HomeGrid.Item keep=HomeGrid.app("keep"),edge=HomeGrid.app("edge"),later=HomeGrid.app("later");
        g.place(keep,0,0,0);g.place(edge,0,5,0);g.place(later,0,2,3);
        check(g.setSize(4,6)&&at(keep,0,0,0)&&at(edge,0,3,0)&&at(later,0,2,3),"cut icon moves to the nearest free cell in its row");
        g=new HomeGrid(6,6);keep=HomeGrid.app("keep");edge=HomeGrid.app("edge");later=HomeGrid.app("later");HomeGrid.Item last=HomeGrid.app("last");
        g.place(keep,0,3,0);g.place(edge,0,5,0);g.place(later,0,0,1);g.place(last,0,2,1);
        check(g.setSize(4,6)&&at(keep,0,3,0)&&at(edge,0,0,1)&&at(later,0,1,1)&&at(last,0,2,1),"displaced icon pushes the next ones forward only as far as needed");

        // Rows shrink: the cut rows move to the next page without overlap.
        g=new HomeGrid(4,8);
        for(int i=0;i<32;i++)g.add(HomeGrid.app("r"+i));
        HomeGrid.Item second=HomeGrid.app("second");check(g.addPage()==1&&g.place(second,1,0,0),"second page");
        before=keys(g);
        check(g.setSize(4,5)&&keys(g).equals(before)&&g.pages()==2,"rows cut: every item kept in order");
        check(at(g.find("r19"),0,3,4)&&at(g.find("r20"),1,0,0)&&at(g.find("r31"),1,3,2)&&at(second,1,0,3),"overflow continues on the next page");
        valid(g,"after row cut");

        // Spans shrink to the new size; blocks stay in place when they can.
        g=new HomeGrid(6,8);HomeGrid.Item w=HomeGrid.widget(1,6,8);g.place(w,0,0,0);
        check(g.setSize(4,5)&&span(w,4,5)&&at(w,0,0,0),"oversized widget shrinks");
        g=new HomeGrid(6,6);HomeGrid.Item clock=HomeGrid.clock(4,2),app=HomeGrid.app("x");g.place(app,0,0,0);g.place(clock,0,2,0);
        check(g.setSize(4,6)&&at(app,0,0,0)&&at(clock,0,0,1)&&span(clock,4,2),"block that no longer fits moves to the next row");
        valid(g,"after block move");

        // Items never move to an earlier page.
        g=new HomeGrid(6,6);HomeGrid.Item p0=HomeGrid.app("p0"),p2=HomeGrid.app("p2");g.place(p0,0,0,0);g.addPage();g.addPage();g.place(p2,2,5,5);
        check(g.setSize(4,5)&&at(p0,0,0,0)&&at(p2,2,3,4)&&g.pages()==3,"cut icon stays on its page");
        g=new HomeGrid(4,5);g.place(HomeGrid.app("q"),0,0,0);check(g.setSize(6,8)&&at(g.find("q"),0,0,0)&&g.columns()==6&&g.rows()==8,"growing keeps positions");

        // Not enough room in seven pages: nothing changes.
        g=new HomeGrid(6,8);int added=0;
        for(int i=0;i<200;i++)if(g.add(HomeGrid.app("z"+i)))added++;
        String text=g.serialize();
        check(added==200&&!g.setSize(4,5)&&g.columns()==6&&g.rows()==8&&g.serialize().equals(text),"refused reflow leaves the grid unchanged");
        HomeGrid fits=new HomeGrid(6,8);for(int i=0;i<140;i++)fits.add(HomeGrid.app("y"+i));
        before=keys(fits);check(fits.setSize(4,5)&&keys(fits).equals(before)&&fits.pages()==7,"exactly seven pages of icons");
        valid(fits,"after tight reflow");
    }

    /** Random operations keep every invariant; random reflows keep every item in reading order. */
    private static void random(){
        Random rnd=new Random(1977);
        for(int round=0;round<60;round++){
            HomeGrid g=new HomeGrid(4+rnd.nextInt(3),5+rnd.nextInt(4));int widgetId=0;
            for(int step=0;step<120;step++){
                int op=rnd.nextInt(12);List<HomeGrid.Item> all=g.items();HomeGrid.Item some=all.isEmpty()?null:all.get(rnd.nextInt(all.size()));
                int page=rnd.nextInt(g.pages()+1),x=rnd.nextInt(7)-1,y=rnd.nextInt(9)-1;
                switch(op){
                    case 0:g.add(HomeGrid.app("k"+rnd.nextInt(80)));break;
                    case 1:g.place(HomeGrid.app("k"+rnd.nextInt(80)),page,x,y);break;
                    case 2:g.add(HomeGrid.widget(widgetId++,1+rnd.nextInt(6),1+rnd.nextInt(8)));break;
                    case 3:g.add(HomeGrid.folder("f"+rnd.nextInt(10),"F",Arrays.asList("k"+rnd.nextInt(80),"k"+rnd.nextInt(80))));break;
                    case 4:if(some!=null)g.move(some,page,x,y);break;
                    case 5:if(some!=null)g.resize(some,1+rnd.nextInt(4),1+rnd.nextInt(4));break;
                    case 6:if(all.size()>1)g.swap(some,all.get(rnd.nextInt(all.size())));break;
                    case 7:g.removeApp("k"+rnd.nextInt(80));break;
                    case 8:if(rnd.nextInt(4)==0)g.dropEmptyPages();else g.addPage();break;
                    case 9:if(some!=null&&rnd.nextInt(3)==0)g.remove(some);break;
                    case 10:g.add(rnd.nextBoolean()?HomeGrid.clock(1+rnd.nextInt(6),1+rnd.nextInt(3)):HomeGrid.recents(1+rnd.nextInt(6),1));break;
                    default:
                        List<String> before=keys(g);int count=g.items().size();String text=g.serialize();
                        if(g.setSize(4+rnd.nextInt(3),5+rnd.nextInt(4)))check(keys(g).equals(before)&&g.items().size()==count,"random reflow keeps order");
                        else check(g.serialize().equals(text),"refused or same-size reflow unchanged");
                }
            }
            valid(g,"random round "+round);
        }
    }
}
