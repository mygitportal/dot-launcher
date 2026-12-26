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
        for(String key:new String[]{"widget_id","pending_widget","reset_epoch","last_error","frame_report","idle_report","unknown","","a b",null})check(BackupRules.type(key)==0,"excluded "+key);
        check(BackupRules.shallow("{\"a\":[1,{\"b\":2}]}"),"normal nesting");
        StringBuilder deep=new StringBuilder();for(int i=0;i<5000;i++)deep.append('[');check(!BackupRules.shallow(deep.toString()),"deep nesting rejected");
        check(BackupRules.shallow("[\"[[[[[[[[[[[[\"]"),"brackets inside text ignored");
        check(BackupRules.shallow("['[[[[[[[[[[[[']"),"single quoted text ignored");
        check(!BackupRules.shallow("/*\"*/[[[[[[[[[[[[")&&!BackupRules.shallow(null)&&!BackupRules.shallow("[\"open"),"comments and broken text rejected");
        check(BackupRules.shape("favorites")=='['&&BackupRules.shape("dock_folders")=='{'&&BackupRules.shape("icon_pack")==0,"shapes");
        System.out.println("CalcBackup: "+n+" checks passed");
    }
}
