package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Ui's type and spacing tokens hold today's values, and the shared helpers size their text and space with them. Run from the repository root. */
public final class UiTokensTest {
    private static int n;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);n++;}

    /** The helpers that use the tokens, each with the off-step dp values it keeps on purpose (see the comments in Ui). */
    private static final String[][] HELPERS={
        {"final TextView pill(","18"},{"final TextView sectionTitle("},{"final LinearLayout settingsCard("},{"final void settingRow("},
        {"final Switch toggle("},{"final SeekBar slider("},{"final TextView segment(","6"},{"final LinearLayout segmentTrack("},
        {"final void sheetRow("},{"final void quickAction(","6","2"},{"final SearchBox searchBox("}};

    public static void main(String[] args)throws Exception{
        String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/id/dot/launcher/Ui.java")),StandardCharsets.UTF_8);
        check(ui.contains("static final int TEXT_SECTION=11,TEXT_CAPTION=12,TEXT_BODY=13,TEXT_BUTTON=14,TEXT_ROW_TITLE=16,TEXT_SHEET_TITLE=20,TEXT_HEADLINE=24;"),"type tokens with today's sizes");
        check(ui.contains("static final int SPACE_XS=4,SPACE_S=8,SPACE_M=12,SPACE_L=16,SPACE_XL=20,SPACE_XXL=24;"),"spacing tokens in steps of 4");
        Map<String,String> bodies=new LinkedHashMap<>();
        for(String[] helper:HELPERS){
            String body=body(ui,helper[0]);bodies.put(helper[0],body);
            Set<String> offStep=new HashSet<>(Arrays.asList(helper).subList(1,helper.length));
            Matcher size=Pattern.compile("(?<![\\w.])text\\(\\w+,([^,]+),").matcher(body);
            while(size.find())check(size.group(1).startsWith("TEXT_"),helper[0]+" text size "+size.group(1));
            Matcher textSize=Pattern.compile("setTextSize\\(([^)]*)\\)").matcher(body);
            while(textSize.find())check(textSize.group(1).startsWith("TEXT_"),helper[0]+" setTextSize "+textSize.group(1));
            Matcher padding=Pattern.compile("setPadding\\(([^;]*?)\\);").matcher(body);
            while(padding.find())for(String side:padding.group(1).split(",")){
                Matcher dp=Pattern.compile("dp\\((\\d+)\\)").matcher(side);
                check(side.equals("0")||side.matches("dp\\(SPACE_\\w+\\)")||dp.matches()&&offStep.contains(dp.group(1)),helper[0]+" padding "+side);
            }
            Matcher gap=Pattern.compile("(?<![\\w.])gap\\(\\w+,([^)]*)\\)").matcher(body);
            while(gap.find())check(gap.group(1).startsWith("SPACE_"),helper[0]+" gap "+gap.group(1));
            Matcher margin=Pattern.compile("Margin=dp\\(([^)]*)\\)").matcher(body);
            while(margin.find())check(margin.group(1).startsWith("SPACE_"),helper[0]+" margin "+margin.group(1));
            Matcher switchPadding=Pattern.compile("setSwitchPadding\\(dp\\(([^)]*)\\)\\)").matcher(body);
            while(switchPadding.find())check(switchPadding.group(1).startsWith("SPACE_"),helper[0]+" switch padding "+switchPadding.group(1));
        }
        // Row titles share one size: the Switch label went from 15 to 16 sp, like settingRow and sheetRow titles.
        check(bodies.get("final Switch toggle(").contains("sw.setTextSize(TEXT_ROW_TITLE);"),"Switch labels are row titles");
        check(bodies.get("final void settingRow(").contains("text(title,TEXT_ROW_TITLE,WHITE,false)")&&bodies.get("final void sheetRow(").contains("text(label,TEXT_ROW_TITLE,WHITE,false)"),"row and sheet row titles");
        check(bodies.get("final SearchBox searchBox(").contains("field.setTextSize(TEXT_ROW_TITLE);"),"search text");
        System.out.println("UiTokens: "+n+" checks passed");
    }
    /** The body of the method whose declaration starts with signature, braces included. */
    private static String body(String code,String signature){
        int at=code.indexOf(signature);
        if(at<0)throw new AssertionError("missing "+signature);
        int open=code.indexOf('{',at),depth=0;
        for(int i=open;i<code.length();i++){
            char c=code.charAt(i);
            if(c=='"'){i++;while(code.charAt(i)!='"'){if(code.charAt(i)=='\\')i++;i++;}continue;}
            if(c=='{')depth++;
            else if(c=='}'&&--depth==0)return code.substring(open,i+1);
        }
        throw new AssertionError("unclosed "+signature);
    }
}
