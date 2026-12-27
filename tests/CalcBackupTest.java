package id.dot.launcher;

public final class CalcBackupTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static void calc(String in,String out){String r=Calculator.evaluate(in);check(out==null?r==null:out.equals(r),in+" -> "+r);}
    public static void main(String[] args){
        calc("2+3*4","14");calc("(2+3)*4","20");calc("25.000*3","75.000");calc("2,5+2,5","5");calc("0.1+0.2","0,3");
        calc("10/4","2,5");calc("50%","0,5");calc("200*10%","20");calc("7x6=","42");calc("-5+2","-3");
        calc("5",null);calc("-5",null);calc("1.1.1.1",null);calc("whatsapp",null);calc("2+",null);calc("1/0",null);calc("(1+2",null);calc("",null);calc(null,null);
        calc("((((((((((((((((((((((((1+1))))))))))))))))))))))))",null);
        check(BackupRules.type("favorites")=='s'&&BackupRules.type("columns")=='i'&&BackupRules.type("show_clock")=='b',"types");
        for(String key:new String[]{"widget_id","pending_widget","reset_epoch","last_error","frame_report","idle_report","pack_undo","unknown","","a b",null})check(BackupRules.type(key)==0,"excluded "+key);
        for(String key:new String[]{"decor","backdrop_mode","motion_style"})check(BackupRules.type(key)=='i',"look setting backed up as an int: "+key);
        check(BackupRules.shallow("{\"a\":[1,{\"b\":2}]}"),"normal nesting");
        StringBuilder deep=new StringBuilder();for(int i=0;i<5000;i++)deep.append('[');check(!BackupRules.shallow(deep.toString()),"deep nesting rejected");
        check(BackupRules.shallow("[\"[[[[[[[[[[[[\"]"),"brackets inside text ignored");
        check(BackupRules.shallow("['[[[[[[[[[[[[']"),"single quoted text ignored");
        check(!BackupRules.shallow("/*\"*/[[[[[[[[[[[[")&&!BackupRules.shallow(null)&&!BackupRules.shallow("[\"open"),"comments and broken text rejected");
        check(BackupRules.shape("favorites")=='['&&BackupRules.shape("dock_folders")=='{'&&BackupRules.shape("icon_pack")==0,"shapes");
        homeGrid();
        System.out.println("CalcBackup: "+n+" checks passed");
    }

    /** The grid Home is backed up as text that must parse; a restore brings it back without widgets. */
    private static void homeGrid(){
        check(BackupRules.type("home_layout")=='i'&&BackupRules.type("home_grid")=='s'&&BackupRules.shape("home_grid")==0,"grid settings are backed up");
        HomeGrid g=new HomeGrid(5,6);g.addPage();g.addPage();
        g.place(HomeGrid.clock(5,2),0,0,0);g.place(HomeGrid.widget(41,5,2),0,0,2);g.place(HomeGrid.app("com.a/.A"),0,0,4);
        g.place(HomeGrid.widget(42,4,4),1,0,0);
        g.place(HomeGrid.folder("home:1","Kerja",java.util.Arrays.asList("com.b/.B","com.c/.C")),2,1,1);g.place(HomeGrid.recents(5,1),2,0,5);
        String text=g.serialize();
        check(BackupRules.readable("home_grid",text)&&BackupRules.readable("favorites","[]")&&BackupRules.readable("icon_pack","x"),"readable values");
        for(String bad:new String[]{"","garbage","dot-home 2 4 6 1","[]"})check(!BackupRules.readable("home_grid",bad),"unreadable grid rejected: "+bad);
        String restored=BackupRules.restoreValue("home_grid",text);HomeGrid back=HomeGrid.parse(restored);
        check(back!=null&&back.columns()==5&&back.rows()==6,"restored grid keeps its size");
        boolean widgets=false;for(HomeGrid.Item i:back.items())widgets|=i.kind==HomeGrid.WIDGET;
        check(!widgets&&back.items().size()==4,"widgets stripped, everything else kept");
        check(back.pages()==2&&back.block(HomeGrid.CLOCK)!=null&&back.find("com.a/.A").page()==0&&back.find("com.c/.C").page()==1&&back.block(HomeGrid.RECENTS).page()==1,"a page left empty by its widget goes, later pages move up");
        check(back.cellAt(0,0,2)==null&&back.cellAt(0,0,0).kind==HomeGrid.CLOCK,"widget cells are free again");
        check(BackupRules.restoreValue("home_grid","nonsense")==null&&BackupRules.restoreValue("favorites","[\"a\"]").equals("[\"a\"]"),"other text passes through");
        check(BackupRules.restoreValue("home_grid",restored).equals(restored),"restoring twice changes nothing");
        n+=HomeGridTest.valid(back,"restored grid");
    }
}
