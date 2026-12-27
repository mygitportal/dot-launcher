package id.dot.launcher;

import java.util.*;

/** The editing operations the Home screen uses: folders, page moves, blocks and checks before a drop or resize. */
public final class HomeGridEditTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static boolean at(HomeGrid.Item i,int page,int x,int y){return i!=null&&i.page()==page&&i.x()==x&&i.y()==y;}
    public static void main(String[] args){
        queries();
        folders();
        pages();
        budget();
        random();
        System.out.println("HomeGridEdit: "+n+" checks passed");
    }

    private static void queries(){
        HomeGrid g=new HomeGrid(4,5);g.addPage();
        HomeGrid.Item clock=HomeGrid.clock(4,2),w=HomeGrid.widget(3,2,2);
        g.place(clock,0,0,0);g.place(HomeGrid.app("b"),0,1,2);g.place(HomeGrid.app("a"),0,0,2);g.place(w,1,1,1);
        g.place(HomeGrid.folder("f","F",Arrays.asList("m1","m2")),1,0,0);
        List<HomeGrid.Item> zero=g.items(0),one=g.items(1);
        check(zero.size()==3&&zero.get(0)==clock&&zero.get(1).key.equals("a")&&zero.get(2).key.equals("b"),"page items in reading order");
        check(one.size()==2&&one.get(0).kind==HomeGrid.FOLDER&&one.get(1)==w&&g.items(2).isEmpty()&&g.items(-1).isEmpty(),"second page");
        check(!g.pageEmpty(0)&&!g.pageEmpty(1)&&g.pageEmpty(2),"empty pages");
        check(g.block(HomeGrid.CLOCK)==clock&&g.block(HomeGrid.RECENTS)==null&&g.block(HomeGrid.APP)==null&&g.block(HomeGrid.WIDGET)==null,"blocks");
        check(g.allApps().equals(Arrays.asList("a","b","m1","m2")),"all apps in reading order");
        check(g.canPlace(0,2,2,2,1,null)&&!g.canPlace(0,1,2,2,1,null)&&g.canPlace(0,0,2,1,1,g.find("a"))&&!g.canPlace(0,0,2,1,1,g.find("b")),"canPlace and its ignored item");
        check(!g.canPlace(0,3,4,2,1,null)&&!g.canPlace(2,0,0,1,1,null)&&!g.canPlace(0,0,4,0,1,null)&&!g.canPlace(-1,0,0,1,1,null),"canPlace bounds");
        check(g.canResize(w,3,2)&&!g.canResize(w,2,2)&&!g.canResize(w,4,2)&&!g.canResize(w,0,1)&&!g.canResize(g.find("a"),2,1)&&!g.canResize(null,1,1),"canResize");
        check(g.canResize(clock,4,1)&&g.resize(clock,4,1)&&!g.canResize(clock,4,1),"resize agrees with canResize");
        check(g.removeApps(k->k.startsWith("m"))==2&&g.find("m1")==null&&g.items(1).size()==1,"removeApps drops members and the emptied folder");
        check(g.removeApps(k->false)==0&&g.removeApps(null)==0&&g.removeApps(k->true)==2&&g.allApps().isEmpty(),"removeApps edge cases");
        HomeGridTest.valid(g,"after queries");
    }

    private static void folders(){
        HomeGrid g=new HomeGrid(4,5);
        g.place(HomeGrid.app("a"),0,0,0);g.place(HomeGrid.app("b"),0,1,0);g.place(HomeGrid.app("c"),0,2,0);
        HomeGrid.Item a=g.find("a");
        HomeGrid.Item f=g.merge(a,"b","home:1","  Kerja ");
        check(f!=null&&f.kind==HomeGrid.FOLDER&&at(f,0,0,0)&&f.apps().equals(Arrays.asList("a","b"))&&f.name().equals("Kerja"),"app dropped on an app makes a folder in its cell");
        check(a.page()==-1&&g.cellAt(0,1,0)==null&&g.find("b")==f,"both icons gone");
        check(g.merge(g.find("c"),"c","home:2","X")==null&&g.merge(f,"c","home:2","X")==null&&g.merge(g.find("c"),"d","home:1","X")==null,"merge needs another app, an icon target and a new id");
        check(g.merge(g.find("c"),"",  "home:2","X")==null&&g.merge(g.find("c"),"d","","X")==null&&g.merge(HomeGrid.app("z"),"d","home:2","X")==null,"merge rejects bad keys and strangers");
        HomeGrid.Item two=g.merge(g.find("c"),"a","home:2",null);
        check(two!=null&&at(two,0,2,0)&&two.apps().equals(Arrays.asList("c","a"))&&f.apps().equals(Collections.singletonList("b"))&&two.name().equals("Folder"),"member taken from its folder");
        check(g.addToFolder(f,"a")&&f.apps().equals(Arrays.asList("b","a"))&&two.apps().equals(Collections.singletonList("c")),"addToFolder moves a member");
        g.place(HomeGrid.app("d"),0,3,0);
        check(g.addToFolder(f,"d")&&g.cellAt(0,3,0)==null&&f.apps().size()==3,"addToFolder takes an icon");
        check(g.addToFolder(f,"c")&&two.page()==-1&&g.cellAt(0,2,0)==null,"folder left empty is removed");
        check(!g.addToFolder(f,"c")&&!g.addToFolder(f,"")&&!g.addToFolder(f,null)&&!g.addToFolder(two,"x")&&!g.addToFolder(null,"y"),"addToFolder rejects duplicates, bad keys and strangers");
        for(int i=f.apps().size();i<HomeGrid.MAX_FOLDER;i++)check(g.addToFolder(f,"x"+i),"fill "+i);
        check(!g.addToFolder(f,"over")&&f.apps().size()==HomeGrid.MAX_FOLDER,"full folder");
        check(g.rename(f," Main  ")&&f.name().equals("Main")&&!g.rename(f,"Main")&&g.rename(f,"   ")&&f.name().equals("Folder"),"rename trims and defaults");
        check(!g.rename(HomeGrid.folder("q","Q",Arrays.asList("q1")),"x")&&!g.rename(null,"x"),"rename needs a folder on this grid");
        HomeGridTest.valid(g,"after folders");

        g=new HomeGrid(4,5);
        HomeGrid.Item one=HomeGrid.folder("f1","One",Arrays.asList("a","b"));HomeGrid.Item other=HomeGrid.folder("f2","Two",Arrays.asList("c"));
        g.place(one,0,0,0);g.place(other,0,1,0);g.place(HomeGrid.app("d"),0,2,0);
        check(g.setFolderApps(one,Arrays.asList("d","b","c","b",null,"","e"))&&one.apps().equals(Arrays.asList("d","b","c","e")),"members replaced in order without duplicates");
        check(g.find("d")==one&&g.cellAt(0,2,0)==null&&other.page()==-1,"chosen apps leave their icons and folders");
        check(!g.setFolderApps(one,Arrays.asList("d","b","c","e"))&&!g.setFolderApps(other,Arrays.asList("x"))&&!g.setFolderApps(one,null),"unchanged, stranger or missing choice");
        ArrayList<String> many=new ArrayList<>();for(int i=0;i<30;i++)many.add("k"+i);
        check(g.setFolderApps(one,many)&&one.apps().size()==HomeGrid.MAX_FOLDER&&one.apps().get(15).equals("k15"),"members capped");
        check(g.setFolderApps(one,Collections.<String>emptyList())&&one.page()==-1&&g.items().isEmpty(),"empty choice removes the folder");
        HomeGridTest.valid(g,"after setFolderApps");
        HomeGrid back=HomeGrid.parse(g.serialize());check(back!=null&&back.items().isEmpty(),"round trip");
    }

    private static void pages(){
        HomeGrid g=new HomeGrid(4,5);g.addPage();g.addPage();
        HomeGrid.Item w=HomeGrid.widget(1,4,2),a=HomeGrid.app("a");
        g.place(w,0,0,0);g.place(a,0,0,3);g.place(HomeGrid.app("blocker"),1,0,0);
        check(g.moveToPage(a,1)&&at(a,1,1,0),"icon goes to the first free cell of the next page");
        check(g.moveToPage(w,1)&&at(w,1,0,1),"widget goes to the first area that holds it");
        check(!g.moveToPage(w,1)&&!g.moveToPage(w,3)&&!g.moveToPage(w,-1)&&!g.moveToPage(HomeGrid.app("x"),0),"same page, missing page or stranger");
        HomeGrid.Item big=HomeGrid.widget(2,4,4);g.place(big,2,0,0);
        check(!g.moveToPage(big,1)&&at(big,2,0,0),"no room keeps the item");
        check(g.moveToPage(w,0)&&at(w,0,0,0),"back to the first page");
        HomeGridTest.valid(g,"after page moves");
    }

    /** Folder edits never make the text form unreadable. */
    private static void budget(){
        StringBuilder pad=new StringBuilder();for(int i=0;i<3000;i++)pad.append('%');
        HomeGrid g=new HomeGrid(6,8);int added=0;
        while(g.add(HomeGrid.app(added+pad.toString())))added++;
        check(g.serialize().length()<=HomeGrid.MAX_BYTES,"filled to the budget");
        g.add(HomeGrid.app("s1"));g.add(HomeGrid.app("s2"));
        HomeGrid.Item f=g.merge(g.find("s1"),"s2","home:f","F");
        check(f!=null&&g.serialize().length()<=HomeGrid.MAX_BYTES,"small merge fits");
        check(!g.addToFolder(f,"new"+pad)&&f.apps().size()==2,"a long member over the budget is refused");
        StringBuilder longName=new StringBuilder();for(int i=0;i<40;i++)longName.append('%');
        int before=g.serialize().length();
        boolean renamed=g.rename(f,longName.toString());
        check(g.serialize().length()<=HomeGrid.MAX_BYTES&&(renamed||g.serialize().length()==before),"rename stays within the budget");
        check(!g.setFolderApps(f,Arrays.asList("s1","s2","x"+pad))&&f.apps().equals(Arrays.asList("s1","s2")),"setFolderApps over the budget changes nothing");
        HomeGrid back=HomeGrid.parse(g.serialize());check(back!=null&&back.items().size()==g.items().size(),"still parses");
    }

    /** Random edits, including the new ones, keep every invariant. */
    private static void random(){
        Random rnd=new Random(4242);int ids=0;
        for(int round=0;round<80;round++){
            HomeGrid g=new HomeGrid(4+rnd.nextInt(3),5+rnd.nextInt(4));
            for(int step=0;step<150;step++){
                List<HomeGrid.Item> all=g.items();HomeGrid.Item some=all.isEmpty()?null:all.get(rnd.nextInt(all.size()));
                String key="k"+rnd.nextInt(60);
                switch(rnd.nextInt(11)){
                    case 0:case 1:g.add(HomeGrid.app(key));break;
                    case 2:if(some!=null)g.merge(some,key,"home:"+(ids++),"F");break;
                    case 3:if(some!=null)g.addToFolder(some,key);break;
                    case 4:if(some!=null)g.setFolderApps(some,Arrays.asList(key,"k"+rnd.nextInt(60),"k"+rnd.nextInt(60)));break;
                    case 5:if(some!=null)g.rename(some,"N"+rnd.nextInt(5));break;
                    case 6:if(some!=null)g.moveToPage(some,rnd.nextInt(g.pages()+1));break;
                    case 7:g.removeApps(k->k.hashCode()%7==0);break;
                    case 8:if(rnd.nextBoolean())g.addPage();else g.dropEmptyPages();break;
                    case 9:g.add(HomeGrid.widget(ids++,1+rnd.nextInt(4),1+rnd.nextInt(4)));break;
                    default:
                        if(some!=null){int sx=1+rnd.nextInt(4),sy=1+rnd.nextInt(4);boolean can=g.canResize(some,sx,sy);check(g.resize(some,sx,sy)==can,"resize matches canResize");}
                }
            }
            HomeGridTest.valid(g,"random edit round "+round);
        }
    }
}
