package id.dot.launcher;

import java.util.Arrays;
public final class DockModelTest {
    private static int n;
    private static void check(boolean condition,String name){if(!condition)throw new AssertionError(name);n++;}
    public static void main(String[] args){
        DockModel dock=new DockModel();
        check(dock.firstEmpty()==0,"empty initial");
        check(dock.indexOf("")==-1,"empty key not app");
        check(dock.place("a",0,false),"add empty");
        check(dock.firstEmpty()==1,"next empty");
        check(!dock.place("b",0,false),"occupied requires confirmation");
        check(dock.get(0).equals("a"),"no accidental overwrite");
        check(dock.place("b",0,true),"confirmed replacement");
        check(dock.indexOf("a")==-1,"old replaced");
        check(dock.place("c",1,false),"second slot");
        check(dock.place("b",1,false),"swap existing");
        check(dock.get(0).equals("c")&&dock.get(1).equals("b"),"swap contents");
        check(dock.place("b",3,false),"move to empty");
        check(dock.get(1).isEmpty()&&dock.get(3).equals("b"),"hole preserved");
        check(dock.remove("c"),"remove dock only");
        check(!dock.remove("c"),"already removed");
        check(!dock.place("b",3,false),"same slot no-op");
        check(!dock.place("a",4,true),"invalid slot");
        check(!dock.place("",0,true),"empty key rejected");
        check(!dock.place(null,0,true),"null rejected");
        String[] data=dock.snapshot();data[3]="mutated";check(dock.get(3).equals("b"),"snapshot isolated");
        dock.restore(new String[]{"a","","a","b","outside"});
        check(dock.get(0).equals("a")&&dock.get(1).isEmpty()&&dock.get(2).isEmpty()&&dock.get(3).equals("b"),"restore gaps and dedup");
        dock.restore(null);check(dock.firstEmpty()==0,"null migration");
        dock.seed(Arrays.asList("a","b","b","c","d","e"));check(Arrays.equals(Arrays.copyOf(dock.snapshot(),4),new String[]{"a","b","c","d"}),"migration first four unique");
        check(dock.firstEmpty()==-1,"full dock");
        check(!dock.place("e",1,false),"full not silently replaced");
        System.out.println("DockModel: "+n+" checks passed");
    }
}
