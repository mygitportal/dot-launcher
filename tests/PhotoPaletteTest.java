package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Dari foto: the palette value, the photo palette's pref text, which palettes are readable enough, and the dialog style it borrows. */
public final class PhotoPaletteTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    /** The text of the method that starts with head, up to the next method at the same indent. */
    private static String method(String code,String head){
        int a=code.indexOf(head);check(a>=0,"found "+head);
        int b=code.indexOf("\n    }",a);check(b>a,"end of "+head);
        return code.substring(a,b);
    }
    private static int count(String code,String what){return code.split(java.util.regex.Pattern.quote(what),-1).length-1;}
    // Independent of WallpaperColors and LauncherPalette: WCAG 2 contrast and hue, as in the other tests.
    private static double channel(int c){double f=c/255.0;return f<=.04045?f/12.92:Math.pow((f+.055)/1.055,2.4);}
    private static double lum(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    private static double contrast(int a,int b){double x=lum(a),y=lum(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    private static double hue(int c){
        double r=(c>>16)&255,g=(c>>8)&255,b=c&255,max=Math.max(r,Math.max(g,b)),d=max-Math.min(r,Math.min(g,b));
        if(d==0)return -1;
        double h=max==r?60*((g-b)/d):max==g?60*((b-r)/d+2):60*((r-g)/d+4);
        return (h+360)%360;
    }
    private static double distance(double a,double b){double d=Math.abs(a-b)%360;return Math.min(d,360-d);}
    private static int rgb(int r,int g,int b){return 0xFF000000|Math.max(0,Math.min(255,r))<<16|Math.max(0,Math.min(255,g))<<8|Math.max(0,Math.min(255,b));}
    /** The rules of LauncherUxTest, UiOverhaulTest and WallpaperColorsTest together. */
    private static boolean rules(LauncherPalette p){
        for(int c:new int[]{p.surface,p.card,p.panel,p.stroke,p.primary,p.secondary,p.accent})if((c>>>24)!=255)return false;
        for(int text:new int[]{p.primary,p.secondary})for(int bg:new int[]{p.surface,p.card,p.panel})if(contrast(text,bg)<4.5)return false;
        return contrast(p.accent,p.surface)>=4.5&&contrast(p.accent,p.card)>=4.5&&contrast(0xFF10131C,p.accent)>=4.5&&contrast(p.accent,p.panel)>=3;
    }
    public static void main(String[] args)throws Exception{
        model();
        text();
        legibility();
        sampling();
        dialogs();
        skies();
        backup();
        packs();
        wiring();
        System.out.println("PhotoPalette: "+n+" checks passed");
    }

    private static void model(){
        int photo=LauncherPalette.PHOTO;LauncherPalette midnight=LauncherPalette.THEMES[LauncherPalette.MIDNIGHT];
        // Without a photo palette Dari foto is still a valid value: Midnight's colours, and the derived look of a plain palette.
        check(LauncherPalette.photo()==null&&LauncherPalette.get(photo).sameColors(midnight),"no photo palette: Midnight's colours");
        check(!LauncherPalette.cosmic(photo)&&Decor.resolve(-1,photo)==Decor.PLAIN&&ClockStyle.resolve(-1,false,LauncherPalette.cosmic(photo))==ClockStyle.CLASSIC,"a plain palette's Hiasan and clock");
        check(WallpaperPolicy.backdrop(-1,false,photo)==WallpaperPolicy.BACKDROP_THEME&&WallpaperPolicy.backdrop(-1,true,photo)==WallpaperPolicy.BACKDROP_PHOTO,"a plain palette's Latar");
        for(int i=0;i<LauncherPalette.THEMES.length;i++)check(LauncherPalette.colorsVersion(i)==0,"fixed colours never change "+i);
        int before=LauncherPalette.colorsVersion(photo);
        LauncherPalette sky=WallpaperColors.palette(0xFF3D7BE0),dusk=WallpaperColors.palette(0xFFF08A3C);
        check(LauncherPalette.setPhoto(sky),"a first photo palette is a change");
        check(LauncherPalette.photo()==sky&&LauncherPalette.get(photo)==sky,"get(PHOTO) is the photo palette");
        int first=LauncherPalette.colorsVersion(photo);
        check(first!=before,"the colours version moves with it");
        check(!LauncherPalette.setPhoto(LauncherPalette.parse(LauncherPalette.format(sky)))&&LauncherPalette.colorsVersion(photo)==first,"the same colours again are no change");
        check(LauncherPalette.setPhoto(dusk)&&LauncherPalette.get(photo)==dusk&&LauncherPalette.colorsVersion(photo)!=first,"new colours are a change");
        for(int i=0;i<LauncherPalette.THEMES.length;i++)check(LauncherPalette.get(i)==LauncherPalette.THEMES[i]&&LauncherPalette.colorsVersion(i)==0,"the fixed palettes are untouched "+i);
        check(LauncherPalette.setPhoto(null)&&LauncherPalette.photo()==null&&LauncherPalette.get(photo).sameColors(midnight),"none again: Midnight's colours");
        check(!LauncherPalette.setPhoto(null),"none twice is no change");
        LauncherPalette copy=LauncherPalette.custom(sky.surface,sky.card,sky.panel,sky.stroke,sky.primary,sky.secondary,sky.accent);
        check(copy.sameColors(sky)&&!copy.sameColors(dusk)&&!copy.sameColors(null),"sameColors compares the seven colours");
    }

    private static void text(){
        check(LauncherPalette.format(LauncherPalette.THEMES[LauncherPalette.MIDNIGHT]).equals("#FF10131C,#FF171E2C,#FF20283A,#FF313B50,#FFF5F7FF,#FFA6B1C6,#FFB7CCFF"),"Midnight as text, in field order");
        for(LauncherPalette p:LauncherPalette.THEMES){
            String t=LauncherPalette.format(p);
            check(t.matches("(#FF[0-9A-F]{6},){6}#FF[0-9A-F]{6}"),"seven opaque colours: "+t);
            check(LauncherPalette.parse(t).sameColors(p),"round trip "+t);
        }
        Random rnd=new Random(7);
        for(int i=0;i<2000;i++){
            LauncherPalette p=WallpaperColors.palette(rnd.nextInt());
            check(LauncherPalette.parse(LauncherPalette.format(p)).sameColors(p),"round trip of a photo palette");
        }
        check(LauncherPalette.parse("#ff10131c,#ff171e2c,#ff20283a,#ff313b50,#fff5f7ff,#ffa6b1c6,#ffb7ccff").sameColors(LauncherPalette.THEMES[0]),"lower-case digits read too");
        String good="#FF10131C,#FF171E2C,#FF20283A,#FF313B50,#FFF5F7FF,#FFA6B1C6,#FFB7CCFF";
        for(String bad:new String[]{null,"","garbage",good+",",","+good,good+",#FF000000",good.substring(10),good.replace("#FFB7CCFF","#7FB7CCFF"),good.replace("#FF10131C","#0010131C"),
                good.replace("#FF10131C","FF10131C"),good.replace("#FF10131C","#10131C"),good.replace("#FF10131C","#FF10131G"),good.replace("#FF10131C","#FF10131C0"),
                good.replace("#FF10131C"," #FF10131C"),good.replace(',',';'),good.replace("#FF10131C","#+F10131C"),"#FF10131C,,#FF20283A,#FF313B50,#FFF5F7FF,#FFA6B1C6,#FFB7CCFF"})
            check(LauncherPalette.parse(bad)==null,"not a palette: "+bad);
        // The pref reader: invalid text, or colours that are not readable enough, mean no photo palette.
        LauncherPalette sky=WallpaperColors.palette(0xFF3D7BE0);
        check(LauncherPalette.usePhoto(LauncherPalette.format(sky))&&LauncherPalette.get(LauncherPalette.PHOTO).sameColors(sky),"a saved palette is used");
        check(!LauncherPalette.usePhoto(LauncherPalette.format(sky)),"reading it again changes nothing");
        check(LauncherPalette.usePhoto("garbage")&&LauncherPalette.photo()==null,"an invalid text is none");
        check(!LauncherPalette.usePhoto(null)&&LauncherPalette.photo()==null,"a missing pref is none");
        LauncherPalette grey=LauncherPalette.custom(0xFF202020,0xFF242424,0xFF282828,0xFF303030,0xFF505050,0xFF404040,0xFF606060);
        check(!LauncherPalette.usePhoto(LauncherPalette.format(grey))&&LauncherPalette.photo()==null,"an unreadable palette is none");
        // photoDiffers: what usePhoto would report, without changing anything (a recolor that waits keeps the old colours).
        LauncherPalette dusk=WallpaperColors.palette(0xFFE0603D);
        check(!LauncherPalette.photoDiffers(null)&&!LauncherPalette.photoDiffers("garbage")&&!LauncherPalette.photoDiffers(LauncherPalette.format(grey)),"no palette and nothing readable: no change");
        check(LauncherPalette.photoDiffers(LauncherPalette.format(sky))&&LauncherPalette.photo()==null,"a first palette differs, and asking keeps none");
        LauncherPalette.usePhoto(LauncherPalette.format(sky));int version=LauncherPalette.colorsVersion(LauncherPalette.PHOTO);
        check(!LauncherPalette.photoDiffers(LauncherPalette.format(sky))&&LauncherPalette.photoDiffers(LauncherPalette.format(dusk))&&LauncherPalette.photoDiffers("garbage")&&LauncherPalette.photoDiffers(null),"the same colours do not differ; others, or none, do");
        check(LauncherPalette.get(LauncherPalette.PHOTO).sameColors(sky)&&LauncherPalette.colorsVersion(LauncherPalette.PHOTO)==version,"asking changes neither the colours nor their version");
        LauncherPalette.setPhoto(null);
    }

    private static void legibility(){
        for(LauncherPalette p:LauncherPalette.THEMES)check(WallpaperColors.legible(p)&&rules(p),"fixed palette readable");
        Random rnd=new Random(19);
        for(int i=0;i<20000;i++){
            int accent=rnd.nextInt();LauncherPalette p=WallpaperColors.palette(accent);
            check(WallpaperColors.legible(p)&&rules(p),"photo palette readable "+Integer.toHexString(accent));
        }
        // Hand-made palettes on both sides of the thresholds: legible agrees with the rules, computed independently.
        int passed=0,failed=0;
        for(int i=0;i<40000;i++){
            int base=rnd.nextInt(70),step=rnd.nextInt(12);
            int surface=rgb(base,base+rnd.nextInt(8),base+rnd.nextInt(16)),card=rgb(base+step,base+step,base+step+4),panel=rgb(base+2*step,base+2*step,base+2*step+6);
            int primary=rgb(150+rnd.nextInt(106),150+rnd.nextInt(106),150+rnd.nextInt(106)),secondary=rgb(90+rnd.nextInt(130),90+rnd.nextInt(130),90+rnd.nextInt(130));
            int accent=rgb(60+rnd.nextInt(196),60+rnd.nextInt(196),60+rnd.nextInt(196)),stroke=rgb(base+3*step,base+3*step,base+3*step);
            if(rnd.nextInt(40)==0)accent&=0x7FFFFFFF;
            LauncherPalette p=LauncherPalette.custom(surface,card,panel,stroke,primary,secondary,accent);
            boolean expected=rules(p);check(WallpaperColors.legible(p)==expected,"legible agrees with the rules "+LauncherPalette.format(p));
            if(expected)passed++;else failed++;
        }
        check(passed>1000&&failed>1000,"both outcomes covered: "+passed+" readable, "+failed+" not");
        check(!WallpaperColors.legible(null),"no palette");
    }

    /** The small decode for a photo's colours: the short side stays at least WallpaperColors.SAMPLE. */
    private static void sampling(){
        check(WallpaperColors.sampleSize(1220,2712)==16&&WallpaperColors.sampleSize(1280,2772)==16,"a phone-sized photo decodes at 1/16");
        check(WallpaperColors.sampleSize(64,64)==1&&WallpaperColors.sampleSize(127,4000)==1&&WallpaperColors.sampleSize(128,128)==2,"small images are read whole or halved");
        check(WallpaperColors.sampleSize(0,0)==1&&WallpaperColors.sampleSize(-5,100)==1&&WallpaperColors.sampleSize(10,-1)==1,"no size");
        for(int w=1;w<6000;w+=37)for(int h:new int[]{1,63,64,65,500,2712,9000}){
            int s=WallpaperColors.sampleSize(w,h),shortSide=Math.min(w,h);
            check(Integer.bitCount(s)==1&&s<=1024,"a power of two "+w+"x"+h);
            check(s==1?shortSide/2<WallpaperColors.SAMPLE:shortSide/s>=WallpaperColors.SAMPLE&&shortSide/(s*2)<WallpaperColors.SAMPLE,"as small as possible, never under the sample "+w+"x"+h+": "+s);
        }
    }

    private static void dialogs(){
        int photo=LauncherPalette.PHOTO;
        for(int i=0;i<LauncherPalette.THEMES.length;i++){
            check(LauncherPalette.dialogTheme(i)==i,"a fixed palette keeps its own style "+i);
            check(LauncherPalette.closestHue(LauncherPalette.THEMES[i].accent)==i,"each accent is closest to itself "+i);
        }
        // Black Hole, Sun and Earth keep their own style, but Dari foto never borrows theirs: its style stays as before them.
        for(int i:new int[]{LauncherPalette.BLACK_HOLE,LauncherPalette.SUN,LauncherPalette.EARTH}){
            check(LauncherPalette.dialogTheme(i)==i,"a later palette keeps its own style "+i);
            check(LauncherPalette.closestHue(LauncherPalette.get(i).accent)<LauncherPalette.THEMES.length,"closestHue only among Midnight to Mars "+i);
        }
        for(int bad:new int[]{-1,11,99})check(LauncherPalette.dialogTheme(bad)==LauncherPalette.MIDNIGHT,"invalid value "+bad);
        LauncherPalette.setPhoto(null);
        check(LauncherPalette.dialogTheme(photo)==LauncherPalette.MIDNIGHT,"no photo palette: Midnight's style, as its colours");
        for(int grey:new int[]{0xFF000000,0xFF808080,0xFFFFFFFF,0xFF3A3A3A})check(LauncherPalette.closestHue(grey)==LauncherPalette.MIDNIGHT,"a grey has no hue: Midnight");
        // Every hue: the style whose accent hue is nearest around the circle, the first on a tie; near-ties are skipped.
        int checked=0;
        for(int h=0;h<360;h++)for(int[] c:new int[][]{hsl(h,.75,.62),hsl(h,.4,.5),hsl(h,1,.85)}){
            int color=rgb(c[0],c[1],c[2]);double own=hue(color);if(own<0)continue;
            int expected=-1;double nearest=999,second=999;
            for(int i=0;i<LauncherPalette.THEMES.length;i++){
                double d=distance(own,hue(LauncherPalette.THEMES[i].accent));
                if(d<nearest){second=nearest;nearest=d;expected=i;}else if(d<second)second=d;
            }
            if(second-nearest<.01)continue;
            check(LauncherPalette.closestHue(color)==expected,"hue "+h+" picks "+expected);
            LauncherPalette.setPhoto(WallpaperColors.palette(color));
            check(LauncherPalette.dialogTheme(photo)==LauncherPalette.closestHue(LauncherPalette.get(photo).accent),"Dari foto's style follows the photo accent "+h);
            checked++;
        }
        check(checked>900,"hues checked: "+checked);
        // A few photos by name: red is Dot Mono's, orange Mars', green Forest's, sky blue AMOLED's, violet Nebula's.
        int[][] named={{0xFFE53935,LauncherPalette.MONO},{0xFFF57C00,LauncherPalette.MARS},{0xFF43A047,LauncherPalette.FOREST},{0xFF3D8FE0,LauncherPalette.AMOLED},{0xFFA040E0,LauncherPalette.NEBULA},{0xFF5C6BC0,LauncherPalette.MIDNIGHT}};
        for(int[] c:named){LauncherPalette.setPhoto(WallpaperColors.palette(c[0]));check(LauncherPalette.dialogTheme(photo)==c[1],"photo "+Integer.toHexString(c[0])+" borrows style "+c[1]+", got "+LauncherPalette.dialogTheme(photo));}
        LauncherPalette.setPhoto(null);
    }
    /** Dari foto's sky is the quiet sky in the photo palette's colours; its key changes with them, so a new photo means a new sky. */
    private static void skies(){
        int photo=LauncherPalette.PHOTO;LauncherPalette.setPhoto(null);
        SkyStyle none=SkyStyle.forPalette(photo);LauncherPalette midnight=LauncherPalette.THEMES[LauncherPalette.MIDNIGHT];
        check(none!=null&&none==SkyStyle.forPalette(photo),"one sky while the colours stay");
        check(none.glows.length==2&&(none.glows[0].color&0xFFFFFF)==(midnight.accent&0xFFFFFF)&&(none.glows[1].color&0xFFFFFF)==(midnight.secondary&0xFFFFFF),"no photo palette: glows in Midnight's colours");
        check(!none.orbits()&&none.dotColor==0&&none.limb==null&&none.glows[0].round()&&none.glows[1].round(),"a quiet sky, not a cosmic one");
        LauncherPalette sky=WallpaperColors.palette(0xFF2E9E6B);
        LauncherPalette.setPhoto(sky);
        SkyStyle green=SkyStyle.forPalette(photo);
        check(green!=none&&green==SkyStyle.forPalette(photo),"new colours, a new sky, then the same one");
        check((green.glows[0].color&0xFFFFFF)==(sky.accent&0xFFFFFF)&&(green.glows[1].color&0xFFFFFF)==(sky.secondary&0xFFFFFF)&&green.starColor==(sky.primary&0xFFFFFF)&&green.haloColor==(sky.accent&0xFFFFFF),"glows and stars from the photo palette");
        check(!LauncherPalette.setPhoto(LauncherPalette.parse(LauncherPalette.format(sky)))&&SkyStyle.forPalette(photo)==green,"the same colours read again keep the sky");
        for(int i=0;i<LauncherPalette.THEMES.length;i++)check(SkyStyle.forPalette(i)!=green,"the fixed palettes keep their own skies "+i);
        check(SkyStyle.forPalette(LauncherPalette.KOSMOS)==SkyStyle.KOSMOS&&SkyStyle.forPalette(99)==SkyStyle.forPalette(LauncherPalette.MIDNIGHT),"Kosmos and invalid values as before");

        // Keys: a fixed palette's key is what it always was; Dari foto's carries the colours version.
        int w=1280,h=2772;
        for(int p=0;p<LauncherPalette.THEMES.length;p++){
            long key=SkyRequests.key(p,LauncherPalette.colorsVersion(p),w,h);
            check(key==SkyRequests.key(p,w,h)&&key==((long)p<<48|(long)w<<24|h),"fixed key unchanged "+p);
        }
        for(int version:new int[]{0,1,2,77,127,128,129,-1,Integer.MAX_VALUE}){
            long key=SkyRequests.key(photo,version,w,h);
            check(key>=0&&key!=SkyRequests.NONE&&SkyRequests.palette(key)==photo,"palette read back with colours "+version);
        }
        check(SkyRequests.key(photo,1,w,h)!=SkyRequests.key(photo,2,w,h)&&SkyRequests.key(photo,1,w,h)!=SkyRequests.key(photo,1,w,h+1),"colours and size both count");
        long before=SkyRequests.key(photo,LauncherPalette.colorsVersion(photo),w,h);
        SkyRequests s=new SkyRequests();
        check(s.show(before)==SkyRequests.PAINT,"first paint");s.painted(before,true);
        check(s.show(before)==SkyRequests.SHOW,"then shown");
        LauncherPalette.setPhoto(WallpaperColors.palette(0xFFD04F8A));
        long after=SkyRequests.key(photo,LauncherPalette.colorsVersion(photo),w,h);
        check(after!=before&&s.show(after)==SkyRequests.PAINT,"new photo colours: the sky is painted again");
        s.painted(after,false);
        LauncherPalette.setPhoto(WallpaperColors.palette(0xFF8AD04F));
        long third=SkyRequests.key(photo,LauncherPalette.colorsVersion(photo),w,h);
        check(s.show(third)==SkyRequests.PAINT,"a failure in older colours does not block the new ones");
        int head=s.headStart(third);
        check(head!=0&&!s.landed(head,third,true,SkyRequests.key(photo,LauncherPalette.colorsVersion(photo)+1,w,h),true),"a head start in colours no longer in effect is dropped");
        LauncherPalette.setPhoto(null);
    }

    private static void backup(){
        check(BackupRules.type("photo_palette")=='s'&&BackupRules.shape("photo_palette")==0,"backed up as plain text");
        for(LauncherPalette p:LauncherPalette.THEMES)check(BackupRules.readable("photo_palette",LauncherPalette.format(p)),"a readable palette restores");
        Random rnd=new Random(23);
        for(int i=0;i<500;i++){String t=LauncherPalette.format(WallpaperColors.palette(rnd.nextInt()));check(BackupRules.readable("photo_palette",t)&&BackupRules.restoreValue("photo_palette",t).equals(t),"a photo palette restores as it is");}
        String good=LauncherPalette.format(LauncherPalette.THEMES[0]);
        String grey=LauncherPalette.format(LauncherPalette.custom(0xFF202020,0xFF242424,0xFF282828,0xFF303030,0xFF505050,0xFF404040,0xFF606060));
        String light=LauncherPalette.format(LauncherPalette.custom(0xFFF5F5F5,0xFFFFFFFF,0xFFEEEEEE,0xFFDDDDDD,0xFF101010,0xFF303030,0xFF8899AA));
        for(String bad:new String[]{"","garbage","[]",good.replace("#FFB7CCFF","#80B7CCFF"),good.substring(0,good.length()-10),grey,light,good.replace("#FFA6B1C6","#FF20283A")})
            check(!BackupRules.readable("photo_palette",bad),"a backup with this photo palette is rejected: "+bad);
        check(BackupRules.readable("icon_pack","garbage")&&BackupRules.readable("favorites","[]"),"other text settings are unaffected");
        check(!BackupRules.lookKeysToRemove(new HashSet<String>()).contains("photo_palette"),"a file without it keeps the current palette, as for the photo");
    }

    private static int number(Map<String,Object> prefs,String key,int absent){Object v=prefs.get(key);return v instanceof Integer?(Integer)v:absent;}
    private static int[] look(Map<String,Object> prefs){
        int palette=LauncherPalette.migrate(number(prefs,"theme_mode",-1),false);
        return new int[]{palette,ClockStyle.resolve(number(prefs,"clock_style",-1),palette==LauncherPalette.MONO,LauncherPalette.cosmic(palette)),
            WallpaperPolicy.backdrop(number(prefs,"backdrop_mode",-1),true,palette),Decor.resolve(number(prefs,"decor",-1),palette),
            Boolean.TRUE.equals(prefs.get("dock_glass"))?1:0,Math.max(0,Math.min(100,number(prefs,"dock_transparency",0))),MotionStyle.sanitize(number(prefs,"motion_style",-1))};
    }
    private static ThemePacks.Pack active(Map<String,Object> prefs){int[] v=look(prefs);return ThemePacks.match(v[0],v[1],v[2],v[3],v[4]==1,v[5],v[6]);}
    /** ThemePackSettings.apply and undo on raw prefs. */
    private static void apply(Map<String,Object> prefs,ThemePacks.Pack pack){
        Object[] before=new Object[ThemePacks.KEYS.length],values=pack.values();
        for(int i=0;i<before.length;i++)before[i]=prefs.get(ThemePacks.KEYS[i]);
        prefs.put("pack_undo",ThemePacks.undoAfterApply(pack,active(prefs),(String)prefs.get("pack_undo"),before));
        for(int i=0;i<values.length;i++)prefs.put(ThemePacks.KEYS[i],values[i]);
    }
    private static void undo(Map<String,Object> prefs){
        ThemePacks.Undo snapshot=ThemePacks.parseUndo((String)prefs.remove("pack_undo"));
        check(snapshot!=null,"a snapshot to undo");
        for(int i=0;i<ThemePacks.KEYS.length;i++){if(snapshot.values[i]==null)prefs.remove(ThemePacks.KEYS[i]);else prefs.put(ThemePacks.KEYS[i],snapshot.values[i]);}
    }
    /** No pack uses Dari foto, so it is Kustom; packs apply over it and undo returns to it with the photo palette untouched. */
    private static void packs(){
        for(ThemePacks.Pack p:ThemePacks.PACKS){
            check(p.palette!=LauncherPalette.PHOTO,"no pack uses Dari foto "+p.id);
            check(ThemePacks.match(LauncherPalette.PHOTO,p.clock,p.backdrop,p.decor,p.glass,p.transparency,p.motion)==null,"Dari foto with "+p.id+"'s other values is Kustom");
        }
        Map<String,Object> prefs=new HashMap<>();
        String palette=LauncherPalette.format(WallpaperColors.palette(0xFF3D7BE0));
        prefs.put("theme_mode",LauncherPalette.PHOTO);prefs.put("photo_palette",palette);prefs.put("backdrop_mode",WallpaperPolicy.BACKDROP_PHOTO);
        int[] mine=look(prefs);
        check(mine[0]==LauncherPalette.PHOTO&&active(prefs)==null,"Dari foto reads back and is Kustom");
        apply(prefs,ThemePacks.byId("nebula"));apply(prefs,ThemePacks.byId("mars"));
        check(active(prefs)==ThemePacks.byId("mars"),"a pack over Dari foto");
        check(ThemePacks.parseUndo((String)prefs.get("pack_undo")).values[0].equals(LauncherPalette.PHOTO),"the snapshot keeps Dari foto");
        undo(prefs);
        check(Arrays.equals(look(prefs),mine)&&palette.equals(prefs.get("photo_palette")),"undo returns to Dari foto, its palette untouched");
    }

    /** Source checks of the wiring; run from the repository root. */
    private static void wiring()throws Exception{
        String walls=read("app/src/main/java/id/dot/launcher/Wallpapers.java");
        String set=method(walls,"void setWallpaper(Uri uri){");
        int work=set.indexOf("activity.documents.execute("),ui=set.indexOf("activity.runOnUiThread(");
        check(work>0&&ui>work&&set.substring(0,work).contains("final int fallback=accent();"),"the fallback accent is the one in use when the pick ends");
        check(set.substring(work,ui).contains("colors=PhotoPalette.of(cropped,fallback);"),"a new photo's colours are computed on the documents thread from the cropped photo");
        String job=set.substring(work,ui);
        int of=job.indexOf("colors=PhotoPalette.of(cropped,fallback);"),again=job.indexOf("if(colors==null)colors=PhotoPalette.fromFile(photoFile(),fallback);"),blur=job.indexOf("soft=blurredCopy(cropped);");
        check(job.indexOf("result=cropped;")<of&&of<again&&again<blur&&job.contains("if(colors==null)android.util.Log.w("),"the colours come before the blur, from the saved file when the photo in memory fails, and a double failure is logged");
        String result=set.substring(ui);
        int saving=result.indexOf("if(saved!=null&&found!=null)PhotoPalette.save(activity.prefs,found);"),destroyed=result.indexOf("if(activity.isDestroyed()){");
        check(saving>0&&saving<destroyed,"saved on the main thread with the photo, before an activity created meanwhile looks");
        check(result.contains("if(activity.photoPalette.recolors())refreshWallpaperUi(true,true);\n                else{activity.photoPalette.load();lookChanged();refreshWallpaperUi(true,false);}"),"Dari foto in use takes the new colours and the photo in one step; other palettes as before");
        String replaced=method(walls,"void photoReplaced(boolean choose){");
        check(replaced.contains("if(activity.photoPalette.recolors())refreshWallpaperUi(false,true);\n        else{activity.photoPalette.load();lookChanged();}"),"also when the pick ended in an earlier activity");
        // The recolor waits behind the refresh guards and the hub field, and then changes everything in one step.
        String held=method(walls,"private boolean recolorHeld(){");
        check(held.contains("activity.activeDockDrag!=null||drawerTyping()||activity.settingsScreen.hubTyping()"),"a drag, the Drawer search and the hub field hold new colours back");
        String guarded=method(walls,"private void refreshWallpaperUi(boolean settings,boolean colors){");
        int hold=guarded.indexOf("if(activity.activeDockDrag!=null||colors&&recolorHeld()){refreshOwed=true;settingsOwed=settings;colorsOwed=colors;activity.mainHandler.postDelayed(deferredRefresh,500);return;}");
        int take=guarded.indexOf("if(colors){activity.photoPalette.load();lookChanged();}"),backdrop=guarded.indexOf("applyBackdrop(activity.root);");
        check(hold>0&&take>hold&&backdrop>take,"held first; then the palette, backdrop, sky and bars, then the screens");
        check(count(walls,"photoPalette.load()")==4&&!result.contains("lookChanged();refreshWallpaperUi(true,true)"),"no recolor path takes the colours or the backdrop before the guards");
        String before=method(walls,"void beforeScreen(boolean drawerNext){");
        check(before.contains("if(!colorsOwed||activity.activeDockDrag!=null||activity.prebuilding||drawerNext&&drawerTyping())return;")&&before.contains("activity.photoPalette.load();lookChanged();activity.invalidateBoth();"),"the next screen takes held colours unless a drag or the typing Drawer still holds them");
        check(method(read("app/src/main/java/id/dot/launcher/HomeScreen.java"),"void showHomeContent(){").contains("activity.wallpapers.beforeScreen(false);")
            &&method(read("app/src/main/java/id/dot/launcher/DrawerScreen.java"),"void showDrawerContent(boolean keyboard){").contains("activity.wallpapers.beforeScreen(true);")
            &&method(read("app/src/main/java/id/dot/launcher/SettingsScreen.java"),"private void renderSettingsPage(int page,int restoreY){").contains("activity.wallpapers.beforeScreen(false);"),"Home, the Drawer and Settings pages check before they are built");
        String remove=method(walls,"void removeWallpaper(){");
        check(!remove.contains("photo_palette")&&!remove.contains("PhotoPalette")&&!remove.contains("setPhoto"),"removing the photo keeps its palette");
        String refresh=method(walls,"private void refreshWallpaperUi(boolean settings,boolean colors){");
        check(refresh.contains("colorsOwed=colors;")&&refresh.contains("colors|=colorsOwed;"),"a drag holds the new colours back, not away");
        check(refresh.contains("activity.drawerRoot!=null&&(colors||")&&refresh.contains("if(colors||settings&&(activity.settingsPage==3||activity.settingsPage==6))activity.settingsScreen.redisplaySettings();"),"new colours rebuild the Drawer and any Settings page");
        check(walls.contains("void recolor(){refreshWallpaperUi(false,true);}"),"recolor rebuilds what shows, through the guards");
        // Sky keys carry the colours, and a head start paints the colours read with its key.
        check(walls.contains("SkyRequests.key(activity.themeMode,LauncherPalette.colorsVersion(activity.themeMode),")&&count(walls,"SkyRequests.key(palette,LauncherPalette.colorsVersion(palette),width,height)")==2&&!walls.contains("SkyRequests.key(palette,width,height)"),"every sky key carries the colours version");
        String head=method(walls,"private void requestSky(){");
        check(head.indexOf("final SkyStyle style=SkyStyle.forPalette(palette);")>0&&head.indexOf("final SkyStyle style=SkyStyle.forPalette(palette);")<head.indexOf("activity.loader.execute(")&&head.contains("paintSky(width,height,density,style,surface)"),"the head start's colours are read on the main thread");

        String photo=read("app/src/main/java/id/dot/launcher/PhotoPalette.java");
        String file=method(photo,"static LauncherPalette fromFile(java.io.File file,int fallbackAccent){");
        check(file.contains("bounds.inJustDecodeBounds=true;")&&file.contains("small.inSampleSize=WallpaperColors.sampleSize(bounds.outWidth,bounds.outHeight);")&&count(file,"decodeFile(")==2&&file.contains("decodeFile(file.getPath(),small)"),"the saved photo is decoded small, never at full size");
        String ensure=method(photo,"void ensure(boolean visit){");
        check(ensure.contains("if(computing||!activity.photoSaved||LauncherPalette.photo()!=null||failed&&!visit)return;")&&ensure.contains("activity.documents.execute("),"computed off the main thread, only for a saved photo without a palette; a failure again only on a visit");
        check(ensure.contains("failed=LauncherPalette.photo()==null;")&&ensure.contains("activity.settingsScreen.photoRowChanged();")&&!ensure.contains("redisplaySettings"),"a failure is recorded, and the row changes in place instead of the page");
        check(photo.contains("void retry(){if(failed&&!computing){ensure(true);activity.settingsScreen.photoRowChanged();}}"),"a tap after a failure computes again and says so");
        check(ensure.contains("if(found!=null&&LauncherPalette.photo()==null){save(activity.prefs,found);if(recolors()){activity.wallpapers.recolor();return;}load();}"),"a newer photo's palette wins; Dari foto in use is recoloured through the guards");
        check(photo.contains("return LauncherPalette.usePhoto(text(activity.prefs))&&activity.themeMode==LauncherPalette.PHOTO;"),"load reports a change on screen only for Dari foto");

        String main=read("app/src/main/java/id/dot/launcher/MainActivity.java");
        check(method(main,"void readLook(){").contains("LauncherPalette.usePhoto(PhotoPalette.text(prefs));"),"the palette is read with the look at start");
        String setup=read("app/src/main/java/id/dot/launcher/SetupActivity.java");
        int use=setup.indexOf("LauncherPalette.usePhoto(photo);"),get=setup.indexOf("p=LauncherPalette.get(theme);");
        check(use>0&&use<get,"Setup reads the photo palette before its colours");
        check(setup.contains("theme==LauncherPalette.PHOTO&&!java.util.Objects.equals(PhotoPalette.text(prefs),photo)"),"Setup follows new photo colours on resume");

        String settings=read("app/src/main/java/id/dot/launcher/SettingsScreen.java");
        String row=method(settings,"private void photoRow(LinearLayout themes){");
        check(row.contains("activity.photoPalette.ensure(!redrawing);")&&row.contains("photoRowView=row;fillPhotoRow(row);"),"the row computes a missing palette, again after a failure only when Tampilan opens");
        String fill=method(settings,"private void fillPhotoRow(LinearLayout row){");
        check(fill.contains("row.removeAllViews();")&&fill.contains("\"Menghitung warna…\"")&&fill.contains("\"Pilih foto di Latar dulu\"")&&fill.contains("retry?PHOTO_FAILED:")&&settings.contains("static final String PHOTO_FAILED=\"Warna foto tidak bisa dihitung · ketuk untuk coba lagi\";"),"the row says why Dari foto cannot be chosen, and when a tap tries again");
        check(fill.contains("press(row,R_SM,colors!=null?()->selectTheme(value):photo::retry);")&&fill.contains("row.setEnabled(false);row.setOnClickListener(null);row.setClickable(false);"),"selectable with a palette, a retry after a failure, otherwise disabled");
        check(method(settings,"void photoRowChanged(){").contains("if(row!=null&&row.isAttachedToWindow()&&activity.settingsOpen&&activity.settingsPage==3)fillPhotoRow(row);"),"changed in place on Tampilan only");
        String page=method(settings,"private void tampilan(LinearLayout body){");
        check(page.indexOf("photoRow(themes);")>page.indexOf("settingsCard(body,\"WARNA\")")&&page.indexOf("photoRow(themes);")<page.indexOf("settingsCard(body,\"LATAR\")"),"Dari foto ends the WARNA card");
        // Dari foto dialogs: the controls that would show the borrowed style's accent take the photo's; other palettes keep their style.
        String uiCode=read("app/src/main/java/id/dot/launcher/Ui.java");
        String style=method(uiCode,"private void styleDialog(AlertDialog d){");
        check(style.contains("if(activity.themeMode==LauncherPalette.PHOTO&&w!=null)tintControls(w.getDecorView());"),"only Dari foto dialogs are tinted");
        String tint=method(uiCode,"private void tintControls(View v){");
        check(tint.contains("c.setCheckMarkTintList(checkedTint());")&&tint.contains("v instanceof CompoundButton&&!(v instanceof Switch)")&&tint.contains("b.setButtonTintList(checkedTint());")&&tint.contains("tintField((EditText)v);"),"check marks, radio buttons, check boxes and text fields");
        check(tint.contains("if(c.getCheckMarkTintList()==null)")&&tint.contains("if(b.getButtonTintList()==null)"),"a control tinted by Dot keeps its tint");
        check(tint.contains("group instanceof AbsListView)group.setOnHierarchyChangeListener(")&&tint.contains("public void onChildViewAdded(View parent,View child){tintControls(child);}"),"list rows made while scrolling are tinted too");
        String field=method(uiCode,"private void tintField(EditText field){");
        check(field.contains("setBackgroundTintList(")&&field.contains("if(android.os.Build.VERSION.SDK_INT<29)return;")&&field.contains("field.setTextCursorDrawable(cursor);")&&field.contains("field.setTextSelectHandle(handle);")&&field.contains("field.setTextSelectHandleLeft(left);")&&field.contains("field.setTextSelectHandleRight(right);"),"the underline, and from API 29 the cursor and its handles");
        String backups=read("app/src/main/java/id/dot/launcher/BackupFiles.java");
        check(backups.contains("if(type=='s'&&!BackupRules.readable(key,(String)value))return false;"),"the backup check reads every text setting, the photo palette included");
    }
    /** Test-side HSL to RGB channels. */
    private static int[] hsl(double h,double s,double l){
        double q=l<.5?l*(1+s):l+s-l*s,p=2*l-q;
        return new int[]{(int)Math.round(255*part(p,q,h/360+1/3.0)),(int)Math.round(255*part(p,q,h/360)),(int)Math.round(255*part(p,q,h/360-1/3.0))};
    }
    private static double part(double p,double q,double t){
        if(t<0)t+=1;if(t>1)t-=1;
        return t<1/6.0?p+(q-p)*6*t:t<.5?q:t<2/3.0?p+(q-p)*(2/3.0-t)*6:p;
    }
}
