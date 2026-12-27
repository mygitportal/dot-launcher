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
        compaction();
        placement();
        nudges();
        remaps();
        migration();
        newFolders();
        randomRepairs();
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

    /** Pages A, -, C, -, E: index 1 and 3 are empty. */
    private static HomeGrid gaps(){
        HomeGrid g=new HomeGrid(4,6);for(int i=0;i<4;i++)g.addPage();
        g.place(HomeGrid.app("A"),0,0,0);g.place(HomeGrid.app("C"),2,0,0);g.place(HomeGrid.app("E"),4,0,0);
        return g;
    }
    private static String shown(HomeGrid g,int page){List<HomeGrid.Item> on=g.items(page);return on.isEmpty()?"-":on.get(0).key;}

    /** Compaction keeps the screen on what it showed (review item 1). */
    private static void compaction(){
        // The review's replay: pages A | X | B | C with X alone, X dropped next to B while page 2 shows.
        HomeGrid g=new HomeGrid(4,6);g.addPage();g.addPage();g.addPage();
        g.place(HomeGrid.app("A"),0,0,0);g.place(HomeGrid.app("X"),1,0,0);g.place(HomeGrid.app("B"),2,0,0);g.place(HomeGrid.app("C"),3,0,0);
        check(g.move(g.find("X"),2,1,0),"drop next to B");
        int page=g.dropEmptyPagesKeeping(2);
        check(g.pages()==3&&page==1&&g.items(1).contains(g.find("B"))&&g.items(1).contains(g.find("X")),"the screen still shows B and the dropped X");
        // Edit mode: no compaction at the drop, so the trailing page with X stays shown; leaving edit mode keeps X in view.
        g=new HomeGrid(4,6);g.addPage();g.addPage();
        g.place(HomeGrid.app("A"),0,0,0);g.place(HomeGrid.app("X"),1,0,0);
        check(g.move(g.find("X"),2,0,0),"drop on the trailing page");
        if(!g.pageEmpty(g.pages()-1))g.addPage();
        check(g.pages()==4&&shown(g,2).equals("X")&&g.pageEmpty(1)&&g.pageEmpty(3),"edit mode keeps the emptied page and adds a trailing one");
        page=g.dropEmptyPagesKeeping(2);
        check(g.pages()==2&&page==1&&shown(g,page).equals("X"),"Selesai shows X's page");
        String[] expect={"A","C","C","E","E"};
        for(int p=0;p<5;p++){g=gaps();int at=g.dropEmptyPagesKeeping(p);check(g.pages()==3&&shown(g,at).equals(expect[p]),"page "+p+" shows "+expect[p]+" after compaction");}
        g=gaps();check(g.dropEmptyPagesKeeping(9)==2&&g.dropEmptyPagesKeeping(-3)==0,"out of range is clamped");
        g=new HomeGrid(4,5);g.addPage();g.addPage();g.addPage();g.place(HomeGrid.app("A"),0,0,0);g.place(HomeGrid.app("B"),1,0,0);
        check(g.dropEmptyPagesKeeping(3)==1&&g.pages()==2,"trailing empty pages give the last page");
        g=new HomeGrid(4,5);g.addPage();g.place(HomeGrid.app("B"),1,0,0);
        check(g.dropEmptyPagesKeeping(1)==1&&g.pages()==2,"an empty first page stays");
        HomeGridTest.valid(g,"after compaction");
    }

    /** New widgets prefer the shown page (13); drops check before they change anything (22). */
    private static void placement(){
        HomeGrid g=new HomeGrid(4,5);g.addPage();g.addPage();
        g.place(HomeGrid.app("a"),0,0,0);
        HomeGrid.Item w=HomeGrid.widget(5,2,2);
        check(g.add(w,2)&&at(w,2,0,0),"a new widget goes to the shown page first");
        HomeGrid.Item big=HomeGrid.widget(6,4,5);
        check(g.add(big,2)&&at(big,1,0,0),"without room there it goes where add puts it");
        check(!g.add(HomeGrid.widget(5,1,1),0)&&!g.add(null,0),"duplicate or missing item");
        HomeGrid.Item stray=HomeGrid.widget(7,1,1);
        check(g.add(stray,-1)&&at(stray,0,1,0),"an invalid page falls back to add");
        HomeGridTest.valid(g,"after add with a page");

        g=new HomeGrid(4,5);
        g.place(HomeGrid.folder("f","F",Arrays.asList("a","b")),0,0,0);g.place(HomeGrid.app("c"),0,1,0);
        check(!g.placeApp("a",0,1,0)&&g.find("a").kind==HomeGrid.FOLDER&&g.find("a").apps().size()==2,"occupied cell: the app stays in its folder");
        check(g.placeApp("a",0,2,0)&&at(g.find("a"),0,2,0)&&g.find("a").kind==HomeGrid.APP&&g.find("b").apps().equals(Collections.singletonList("b")),"the app leaves its folder for the free cell");
        check(g.placeApp("c",0,3,0)&&at(g.find("c"),0,3,0)&&!g.placeApp("c",0,3,0),"an icon moves; not onto its own cell");
        check(g.placeApp("new",0,0,1)&&at(g.find("new"),0,0,1),"a new app gets an icon");
        check(!g.placeApp("",0,1,1)&&!g.placeApp(null,0,1,1)&&!g.placeApp("x",0,9,9)&&!g.placeApp("x",5,0,0),"invalid key or cell");
        g.place(HomeGrid.app("d"),0,1,2);g.place(HomeGrid.app("e"),0,2,2);
        HomeGrid.Item dock=HomeGrid.folder("home:d","Dock",Arrays.asList("d","e","z"));
        check(!g.placeFolder(dock,0,1,2)&&g.find("d").kind==HomeGrid.APP&&g.find("e").kind==HomeGrid.APP&&dock.page()==-1,"occupied cell: the Dock folder's apps keep their icons");
        check(g.placeFolder(dock,0,3,3)&&at(dock,0,3,3)&&g.find("d")==dock&&g.cellAt(0,1,2)==null&&g.cellAt(0,2,2)==null,"the folder takes the cell; its apps leave their icons");
        check(!g.placeFolder(dock,0,0,4)&&!g.placeFolder(HomeGrid.folder("home:d","X",Arrays.asList("q")),0,0,4),"placed already or id taken");
        check(!g.placeFolder(HomeGrid.app("q"),0,0,4)&&!g.placeFolder(null,0,0,4),"not a folder");
        HomeGridTest.valid(g,"after placeApp and placeFolder");

        // At the text budget a folder member that would need an icon of its own stays where it is.
        StringBuilder pad=new StringBuilder();for(int i=0;i<3000;i++)pad.append('%');
        String huge="m"+pad+pad;
        g=new HomeGrid(6,8);HomeGrid.Item f=HomeGrid.folder("f","F",Arrays.asList("s",huge));
        check(g.place(f,0,0,0),"long member placed");
        int added=0;while(g.add(HomeGrid.app(added+pad.toString())))added++;
        String before=g.serialize();
        check(added>0&&g.cellAt(0,5,7)==null&&!g.placeApp(huge,0,5,7)&&g.serialize().equals(before)&&f.apps().contains(huge),"over the budget nothing changes");
        HomeGrid.Item tooBig=HomeGrid.folder("home:big","Big",Arrays.asList(huge+"2"));
        check(!g.placeFolder(tooBig,0,5,7)&&g.serialize().equals(before),"a folder over the budget changes nothing");
    }

    /** TalkBack's in-page moves (15). */
    private static void nudges(){
        HomeGrid g=new HomeGrid(4,5);
        HomeGrid.Item a=HomeGrid.app("a"),b=HomeGrid.app("b"),w=HomeGrid.widget(1,2,2);
        g.place(a,0,0,0);g.place(b,0,1,0);g.place(w,0,0,2);
        check(!g.canNudge(a,-1,0)&&!g.canNudge(a,0,-1)&&!g.nudge(a,-1,0)&&at(a,0,0,0),"page edges");
        check(g.canNudge(a,1,0)&&g.nudge(a,1,0)&&at(a,0,1,0)&&at(b,0,0,0),"a 1x1 neighbour trades cells");
        check(g.nudge(a,0,1)&&at(a,0,1,1),"a free cell below");
        check(!g.canNudge(a,0,1)&&!g.nudge(a,0,1)&&at(a,0,1,1)&&at(w,0,0,2),"an icon does not trade with a widget");
        check(g.canNudge(w,1,0)&&g.nudge(w,1,0)&&at(w,0,1,2),"a widget steps into free cells");
        check(!g.canNudge(w,0,-1)&&!g.nudge(w,0,-1)&&at(w,0,1,2),"a widget does not trade with an icon");
        check(g.nudge(w,0,1)&&at(w,0,1,3)&&!g.canNudge(w,0,1),"down to the last row, then no further");
        check(g.nudge(w,1,0)&&g.nudge(w,1,0)==false&&at(w,0,2,3),"right edge");
        check(!g.nudge(a,1,1)&&!g.nudge(a,0,0)&&!g.nudge(a,2,0)&&!g.nudge(HomeGrid.app("z"),1,0)&&!g.nudge(null,1,0)&&!g.canNudge(null,0,1),"one step in one direction, on this grid");
        HomeGridTest.valid(g,"after nudges");
    }

    /** Unresolvable Home keys: remap rules and in-place replacement (2). */
    private static void remaps(){
        String tg="org.telegram.messenger/org.telegram.messenger.DefaultIcon",alias="org.telegram.messenger/org.telegram.messenger.IconAlias";
        List<String> catalog=Arrays.asList(alias,"com.two/.A","com.two/.B","com.solo/.Main","com.work/.W@profile:10","com.mixed/.M","com.mixed/.M2@profile:10",
            "com.up/.New","com.hide/.New","com.onhome/.Main","com.alive/.Main");
        List<String> home=Arrays.asList(tg,"com.two/.Old","com.solo/.Gone","com.solo/.Gone2","com.work/.Old@profile:10","com.mixed/.Old","com.up/.Old",
            "com.hide/.Old","com.none/.X","broken","com.onhome/.Gone","com.onhome/.Main","com.alive/.Main");
        Map<String,String> map=HomeGrid.remaps(home,catalog,new HashSet<>(Collections.singletonList("com.up")),new HashSet<>(Collections.singletonList("com.hide/.New")));
        LinkedHashMap<String,String> expect=new LinkedHashMap<>();expect.put(tg,alias);expect.put("com.solo/.Gone","com.solo/.Main");expect.put("com.mixed/.Old","com.mixed/.M");
        check(map.equals(expect)&&new ArrayList<>(map.keySet()).equals(new ArrayList<>(expect.keySet())),"alias, renamed activity and a primary activity beside a profile copy; in Home order: "+map);
        check(!map.containsKey("com.two/.Old"),"two launchable activities: no guess");
        check(!map.containsKey("com.work/.Old@profile:10"),"keys of other profiles never change");
        check(HomeGrid.remaps(Arrays.asList("com.dual/.Main@profile:999"),Arrays.asList("com.dual/.Main"),Collections.<String>emptySet(),Collections.<String>emptySet()).isEmpty(),"a removed dual app does not turn into the main profile's copy");
        check(!map.containsKey("com.up/.Old")&&!map.containsKey("com.hide/.Old"),"packages being updated and hidden replacements");
        check(!map.containsKey("com.none/.X")&&!map.containsKey("broken"),"no launchable activity left, or no package");
        check(!map.containsKey("com.solo/.Gone2")&&!map.containsKey("com.onhome/.Gone"),"a replacement is used once and never one already on Home");
        check(!map.containsKey("com.alive/.Main"),"resolving keys stay");
        check(HomeGrid.remaps(home,Collections.<String>emptyList(),Collections.<String>emptySet(),Collections.<String>emptySet()).isEmpty(),"empty catalog");
        check("com.a".equals(HomeGrid.packageOf("com.a/.B"))&&"com.a".equals(HomeGrid.packageOf("com.a/com.a.B@profile:3"))&&HomeGrid.packageOf("com.a/")==null&&HomeGrid.packageOf("/x")==null&&HomeGrid.packageOf("")==null,"package of a key");

        HomeGrid g=new HomeGrid(4,5);
        g.place(HomeGrid.app(tg),0,2,1);g.place(HomeGrid.folder("f","F",Arrays.asList("x","com.mixed/.Old","y")),0,0,0);
        for(Map.Entry<String,String> e:map.entrySet())g.replaceApp(e.getKey(),e.getValue());
        HomeGrid.Item f=g.find("x");
        check(at(g.find(alias),0,2,1)&&g.find(alias).kind==HomeGrid.APP&&g.find(tg)==null,"the icon keeps its cell");
        check(f.apps().equals(Arrays.asList("x","com.mixed/.M","y")),"a member keeps its folder and place");
        g.place(HomeGrid.app("z"),0,3,0);
        check(g.replaceApp("y","z")&&f.apps().equals(Arrays.asList("x","com.mixed/.M","z"))&&g.cellAt(0,3,0)==null,"the chosen app leaves its icon");
        check(g.replaceApp("x","z")&&f.apps().equals(Arrays.asList("com.mixed/.M","z")),"a member already in the folder keeps its place");
        g.place(HomeGrid.app("dead"),0,1,1);g.place(HomeGrid.folder("g","G",Arrays.asList("p","q")),0,1,2);
        check(g.replaceApp("dead","p")&&at(g.find("p"),0,1,1)&&g.find("p").kind==HomeGrid.APP&&g.find("q").apps().equals(Collections.singletonList("q")),"an icon's replacement leaves its folder");
        g.place(HomeGrid.folder("h","H",Arrays.asList("solo")),0,2,2);g.place(HomeGrid.app("dead2"),0,3,3);
        check(g.replaceApp("dead2","solo")&&g.cellAt(0,2,2)==null&&at(g.find("solo"),0,3,3),"a folder left empty goes");
        check(!g.replaceApp("nothere","w")&&!g.replaceApp("solo","solo")&&!g.replaceApp("solo","")&&!g.replaceApp(null,"w")&&!g.replaceApp("solo",null)&&!g.replaceApp("solo","a\uD800"),"stranger, same or invalid keys");
        HomeGridTest.valid(g,"after replaceApp");
        StringBuilder pad=new StringBuilder();for(int i=0;i<3000;i++)pad.append('%');
        g=new HomeGrid(6,8);g.place(HomeGrid.app("short"),0,0,0);
        int added=0;while(g.add(HomeGrid.app(added+pad.toString())))added++;
        String before=g.serialize();
        check(!g.replaceApp("short","s"+pad+pad)&&g.serialize().equals(before),"a replacement over the budget changes nothing");
    }

    /** A fresh install's migration finishes once the first scan has seeded favorites (6). */
    private static void migration(){
        List<String> favs=Arrays.asList("f1","f2","f3","f2","","f4","f5","f6","f7","f8","f9");
        HomeGrid full=HomeGrid.fromLegacy(favs,true,7,140,true,4,6);
        HomeGrid later=HomeGrid.fromLegacy(Collections.<String>emptyList(),true,7,140,true,4,6);
        check(later.addLegacyFavorites(favs)==8&&later.serialize().equals(full.serialize()),"favorites added after the first scan land where the migration would have put them");
        check(later.addLegacyFavorites(favs)==0&&later.serialize().equals(full.serialize()),"only once");
        HomeGrid changed=HomeGrid.fromLegacy(Collections.<String>emptyList(),true,-1,140,false,4,6);
        check(changed.add(HomeGrid.app("f2"))&&at(changed.find("f2"),0,0,2)&&changed.remove(changed.block(HomeGrid.CLOCK)),"user changes before the scan");
        check(changed.addLegacyFavorites(favs)==7&&at(changed.find("f2"),0,0,2)&&at(changed.find("f1"),0,0,0)&&at(changed.find("f8"),0,2,1)&&changed.find("f9")==null,"changes stay; the favorites fill the free cells in order");
        check(new HomeGrid(4,5).addLegacyFavorites(null)==0,"no favorites");
        HomeGridTest.valid(changed,"after a late migration");
    }

    /** TalkBack's new Home folder in an icon's cell (15). */
    private static void newFolders(){
        HomeGrid g=new HomeGrid(4,5);
        HomeGrid.Item a=HomeGrid.app("a");g.place(a,0,2,1);g.place(HomeGrid.app("b"),0,0,0);g.place(HomeGrid.folder("f","F",Arrays.asList("c","d")),0,1,0);
        HomeGrid.Item f=g.makeFolder(a,"home:n","Baru",Arrays.asList("b","a","c","",null));
        check(f!=null&&at(f,0,2,1)&&f.apps().equals(Arrays.asList("a","b","c"))&&f.name().equals("Baru"),"the new folder takes the icon's cell, its app first");
        check(g.cellAt(0,0,0)==null&&g.find("d").apps().equals(Collections.singletonList("d"))&&a.page()==-1,"chosen apps leave their icons and folders");
        check(g.makeFolder(g.find("d"),"home:m","X",null)==null&&g.makeFolder(null,"home:m","X",null)==null,"needs an app icon");
        g.place(HomeGrid.app("e"),0,3,3);
        check(g.makeFolder(g.find("e"),"home:n","X",null)==null&&g.makeFolder(g.find("e"),"","X",null)==null&&g.find("e").kind==HomeGrid.APP,"the folder id must be valid and new");
        HomeGrid.Item solo=g.makeFolder(g.find("e"),"home:s",null,null);
        check(solo!=null&&at(solo,0,3,3)&&solo.apps().equals(Collections.singletonList("e"))&&solo.name().equals("Folder"),"a folder of one");
        ArrayList<String> many=new ArrayList<>();for(int i=0;i<30;i++)many.add("k"+i);
        g.place(HomeGrid.app("g"),0,0,4);
        HomeGrid.Item capped=g.makeFolder(g.find("g"),"home:c","C",many);
        check(capped!=null&&capped.apps().size()==HomeGrid.MAX_FOLDER&&capped.apps().get(0).equals("g"),"members capped");
        HomeGridTest.valid(g,"after makeFolder");
    }

    /** The new operations keep every invariant under random use, and so does compaction with a shown page. */
    private static void randomRepairs(){
        Random rnd=new Random(2727);int ids=0;
        for(int round=0;round<80;round++){
            HomeGrid g=new HomeGrid(4+rnd.nextInt(3),5+rnd.nextInt(4));int page=0;
            for(int step=0;step<150;step++){
                List<HomeGrid.Item> all=g.items();HomeGrid.Item some=all.isEmpty()?null:all.get(rnd.nextInt(all.size()));
                String key="k"+rnd.nextInt(60);
                switch(rnd.nextInt(10)){
                    case 0:g.add(HomeGrid.app(key),rnd.nextInt(g.pages()));break;
                    case 1:g.placeApp(key,rnd.nextInt(g.pages()),rnd.nextInt(g.columns()),rnd.nextInt(g.rows()));break;
                    case 2:g.placeFolder(HomeGrid.folder("home:"+(ids++),"F",Arrays.asList(key,"k"+rnd.nextInt(60))),rnd.nextInt(g.pages()),rnd.nextInt(g.columns()),rnd.nextInt(g.rows()));break;
                    case 3:if(some!=null){int d=rnd.nextInt(4);boolean can=g.canNudge(some,d==0?-1:d==1?1:0,d==2?-1:d==3?1:0);check(g.nudge(some,d==0?-1:d==1?1:0,d==2?-1:d==3?1:0)==can,"nudge matches canNudge");}break;
                    case 4:{List<String> apps=g.allApps();if(!apps.isEmpty())g.replaceApp(apps.get(rnd.nextInt(apps.size())),key);break;}
                    case 5:if(some!=null)g.makeFolder(some,"home:"+(ids++),"N",Arrays.asList(key,"k"+rnd.nextInt(60)));break;
                    case 6:g.add(HomeGrid.widget(ids++,1+rnd.nextInt(4),1+rnd.nextInt(4)),rnd.nextInt(g.pages()));break;
                    case 7:if(rnd.nextBoolean())g.addPage();else{page=rnd.nextInt(g.pages());String before=shown(g,page);int was=page;page=g.dropEmptyPagesKeeping(page);check(page>=0&&page<g.pages()&&(before.equals("-")||shown(g,page).equals(before)),"compaction keeps page "+was+" on "+before);}break;
                    case 8:if(some!=null)g.remove(some);break;
                    default:g.addLegacyFavorites(Arrays.asList(key,"k"+rnd.nextInt(60)));
                }
            }
            HomeGridTest.valid(g,"random repair round "+round);
        }
    }
}
