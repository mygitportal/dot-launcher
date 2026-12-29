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
        String ui=LangTest.plain(new String(Files.readAllBytes(Paths.get("app/src/main/java/id/dot/launcher/Ui.java")),StandardCharsets.UTF_8));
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
        // Which token each helper uses, in order: a helper moved to another role's size or spacing fails here.
        String[][] pins={
            {"final TextView pill(","TEXT_BUTTON","SPACE_M SPACE_M"},
            {"final TextView sectionTitle(","TEXT_SECTION",""},
            {"final LinearLayout settingsCard(","","SPACE_XS SPACE_S SPACE_L SPACE_S SPACE_L SPACE_M SPACE_XL"},
            {"final void settingRow(","TEXT_ROW_TITLE TEXT_BODY","SPACE_M SPACE_M SPACE_XS SPACE_S"},
            {"final Switch toggle(","TEXT_ROW_TITLE","SPACE_M"},
            {"final SeekBar slider(","",""},
            {"final TextView segment(","TEXT_BODY",""},
            {"final LinearLayout segmentTrack(","",""},
            {"final void sheetRow(","TEXT_ROW_TITLE","SPACE_XS SPACE_XS SPACE_L SPACE_XS SPACE_S SPACE_XS SPACE_S"},
            {"final void quickAction(","TEXT_CAPTION",""},
            {"final SearchBox searchBox(","TEXT_ROW_TITLE","SPACE_L SPACE_XS SPACE_M SPACE_S"}};
        check(pins.length==HELPERS.length,"every helper is pinned");
        for(String[] pin:pins){
            String body=bodies.get(pin[0]);check(body!=null,"pinned helper is listed: "+pin[0]);
            check(tokens(body,"TEXT_").equals(pin[1]),pin[0]+" text tokens "+tokens(body,"TEXT_")+", pinned "+pin[1]);
            check(tokens(body,"SPACE_").equals(pin[2]),pin[0]+" spacing tokens "+tokens(body,"SPACE_")+", pinned "+pin[2]);
        }
        // Labels that act as row titles next to switches on Settings pages share the row-title size (16 sp).
        String settings=LangTest.plain(new String(Files.readAllBytes(Paths.get("app/src/main/java/id/dot/launcher/SettingsScreen.java")),StandardCharsets.UTF_8));
        for(String label:new String[]{"text(\"Transparansi Dock\"+\" \"+activity.dockTransparency+\"%\",TEXT_ROW_TITLE,WHITE,false)","text(\"Semua  ·  selalu aktif\",TEXT_ROW_TITLE,MUTE,true)",
                "text(Lang.t(names[i]),TEXT_ROW_TITLE,WHITE,activity.themeMode==i)","text(\"Kegelapan\"+\" \"+activity.wallpaperDim+\"%\",TEXT_ROW_TITLE,WHITE,false)","text(Lang.t(name),TEXT_ROW_TITLE,WHITE,on)"})
            check(settings.contains(label),"a row title at 16 sp: "+label);
        Matcher fifteen=Pattern.compile("(?<![\\w.])text\\(([^;]*?),15,").matcher(settings);List<String> left=new ArrayList<>();
        while(fifteen.find())left.add(fifteen.group(1));
        check(left.size()==1&&left.get(0).startsWith("\"Dot Launcher \""),"only TENTANG DOT's title line keeps 15 sp: "+left);
        System.out.println("UiTokens: "+n+" checks passed");
    }
    /** The tokens with this prefix in code, in order, separated by spaces. */
    private static String tokens(String code,String prefix){
        Matcher m=Pattern.compile(prefix+"[A-Z_]+").matcher(code);StringBuilder b=new StringBuilder();
        while(m.find()){if(b.length()>0)b.append(' ');b.append(m.group());}
        return b.toString();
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
