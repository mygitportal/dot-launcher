package id.dot.launcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/**
 * Live previews: the Look a preview draws, Tampilan's summary line, and source checks of TAMPILAN SEKARANG and the Dock
 * strip (thumbnails off the main thread, kept per source for one Settings visit, nothing allocated in draw, the slider
 * and toggles moving the strip in place). Run from the repository root.
 */
public final class LivePreviewTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static String read(String path)throws Exception{return LangTest.plain(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8));}
    /** The text of the method that starts with head, up to the next method at the same indent. */
    private static String method(String code,String head){
        int a=code.indexOf(head);check(a>=0,"found "+head);
        int b=code.indexOf("\n    }",a);check(b>a,"end of "+head);
        return code.substring(a,b);
    }
    /** No allocation or string building: what a draw method may not contain. */
    private static boolean allocates(String code){return code.contains("new ")||code.contains("String.")||code.contains("+\"")||code.contains("\"+")||code.contains("Calendar")||code.contains("valueOf(");}
    public static void main(String[] args)throws Exception{
        looks();
        summaries();
        greys();
        previews();
        strip();
        wiring();
        System.out.println("LivePreview: "+n+" checks passed");
    }

    private static void looks(){
        for(ThemePacks.Pack p:ThemePacks.PACKS){
            Look l=Look.of(p);
            check(l.pack==p&&l.palette==p.palette&&l.colors==LauncherPalette.get(p.palette)&&l.clock==p.clock&&l.backdrop==p.backdrop&&l.decor==p.decor&&l.glass==p.glass&&l.transparency==p.transparency,"a pack's look carries its values "+p.id);
            check(l.sky()==(p.backdrop==WallpaperPolicy.BACKDROP_SKY)&&l.cosmic()==(p.decor==Decor.COSMIC),"sky and Kosmik as the pack sets them "+p.id);
        }
        Look now=Look.current(LauncherPalette.NEBULA,ClockStyle.MOON,WallpaperPolicy.BACKDROP_PHOTO,Decor.COSMIC,true,140);
        check(now.pack==null&&now.palette==LauncherPalette.NEBULA&&now.colors==LauncherPalette.get(LauncherPalette.NEBULA),"the look in effect is no pack");
        check(now.backdrop==WallpaperPolicy.BACKDROP_PHOTO&&!now.sky()&&now.cosmic()&&now.glass&&now.transparency==100&&now.clock==ClockStyle.MOON,"what Latar shows, Hiasan and a clamped transparency");
        check(Look.current(99,0,0,0,false,-5).palette==LauncherPalette.MIDNIGHT&&Look.current(99,0,0,0,false,-5).transparency==0,"invalid values sanitized");
        // Dari foto: the colours in effect when the look is made.
        LauncherPalette.setPhoto(null);
        check(Look.current(LauncherPalette.PHOTO,0,0,0,false,0).colors.sameColors(LauncherPalette.THEMES[LauncherPalette.MIDNIGHT]),"Dari foto without a palette: Midnight's colours");
        LauncherPalette photo=WallpaperColors.palette(0xFF3DA0E0);LauncherPalette.setPhoto(photo);
        Look mine=Look.current(LauncherPalette.PHOTO,ClockStyle.CLASSIC,WallpaperPolicy.BACKDROP_SKY,Decor.PLAIN,false,30);
        check(mine.palette==LauncherPalette.PHOTO&&mine.colors==photo&&mine.sky(),"Dari foto's look in the photo palette");
        LauncherPalette.setPhoto(WallpaperColors.palette(0xFFE0603D));
        check(mine.colors==photo,"a look keeps the colours it was made with");
        LauncherPalette.setPhoto(null);
    }

    private static void summaries(){
        check(Look.summary(LauncherPalette.NEBULA,WallpaperPolicy.BACKDROP_SKY,Decor.COSMIC,MotionStyle.SOFT,ClockStyle.MOON).equals("Warna Nebula · Latar langit · Hiasan kosmik · Gerak lembut · Jam Fase bulan"),"the Nebula line");
        check(Look.summary(LauncherPalette.PHOTO,WallpaperPolicy.BACKDROP_PHOTO,Decor.PLAIN,MotionStyle.STANDARD,ClockStyle.CLASSIC).equals("Warna dari foto · Latar foto saya · Hiasan polos · Gerak standar · Jam Klasik"),"Dari foto reads in the sentence");
        check(Look.summary(LauncherPalette.MONO,WallpaperPolicy.BACKDROP_THEME,Decor.PLAIN,MotionStyle.FAST,ClockStyle.DOTS).equals("Warna Dot Mono · Latar warna tema · Hiasan polos · Gerak cepat · Jam Dot matrix"),"the Mono line");
        check(Look.summary(-1,9,7,-3,99).equals(Look.summary(LauncherPalette.MIDNIGHT,WallpaperPolicy.BACKDROP_THEME,Decor.PLAIN,MotionStyle.STANDARD,ClockStyle.CLASSIC)),"values out of range read as defaults");
        for(int p=0;p<=LauncherPalette.PHOTO;p++)for(int b=0;b<WallpaperPolicy.BACKDROP_NAMES.length;b++)for(int d=0;d<Decor.NAMES.length;d++)for(int m=0;m<MotionStyle.NAMES.length;m++)for(int c=0;c<ClockStyle.NAMES.length;c++){
            String line=Look.summary(p,b,d,m,c);String[] parts=line.split(" · ",-1);
            check(parts.length==5&&parts[0].startsWith("Warna ")&&parts[1].startsWith("Latar ")&&parts[2].startsWith("Hiasan ")&&parts[3].startsWith("Gerak ")&&parts[4].equals("Jam "+ClockStyle.NAMES[c]),"five parts in order: "+line);
            check(line.indexOf('\n')<0&&parts[0].length()>"Warna ".length(),"one line, a named palette: "+line);
        }
    }

    private static void greys(){
        check(Look.grey(0xFF000000)==0xFF000000&&Look.grey(0xFFFFFFFF)==0xFFFFFFFF&&Look.grey(0x80FFFFFF)==0x80FFFFFF,"black, white and alpha kept");
        check(Look.grey(0xFFFF0000)==0xFF363636&&Look.grey(0xFF00FF00)==0xFFB6B6B6&&Look.grey(0xFF0000FF)==0xFF121212,"Rec. 709 weights, as ColorMatrix.setSaturation(0)");
        java.util.Random rnd=new java.util.Random(4);
        for(int i=0;i<5000;i++){int c=rnd.nextInt(),g=Look.grey(c);check(((g>>16)&255)==((g>>8)&255)&&((g>>8)&255)==(g&255)&&(g>>>24)==(c>>>24),"a grey "+Integer.toHexString(c));}
    }

    /** PackPreview draws any Look; the packs' cards are drawn as before. */
    private static void previews()throws Exception{
        String preview=read("app/src/main/java/id/dot/launcher/PackPreview.java");
        String draw=preview.substring(preview.indexOf("@Override public void draw(Canvas c){"),preview.indexOf("@Override public void setAlpha"));
        check(!allocates(draw),"PackPreview.draw allocates nothing");
        check(draw.contains("if(backdrop!=null){c.drawBitmap(backdrop,source,frame,image);if(dimmed)c.drawRect(frame,scrim);}"),"a photo thumbnail gets Kegelapan");
        check(preview.contains("PackPreview(Look look,float density,boolean hour24){")&&preview.contains("p=look.colors;")&&preview.contains("int style=look.clock;"),"drawn from the Look");
        check(method(preview,"void setBackdrop(Bitmap image){").contains("if(look.backdrop==WallpaperPolicy.BACKDROP_THEME||image==null)return;"),"no image over the theme colour");
        check(method(preview,"void setDim(int percent){").contains("dimmed=look.backdrop==WallpaperPolicy.BACKDROP_PHOTO&&alpha>0;"),"only a photo is dimmed, so the packs' skies are not");
        check(preview.contains("dots=miniColors.clone();")&&method(preview,"void setGreyIcons(boolean grey){").contains("dots[i]=grey?Look.grey(miniColors[i]):miniColors[i];"),"the packs' dots keep their colours; Ikon monokrom greys the look in effect's");
    }

    /** The Dock strip draws the Dock as Home does (HomeScreen, Wallpapers.glassOrFill, GlassDrawable, EdgeGlowDrawable). */
    private static void strip()throws Exception{
        String dock=read("app/src/main/java/id/dot/launcher/DockPreview.java"),home=read("app/src/main/java/id/dot/launcher/HomeScreen.java"),walls=read("app/src/main/java/id/dot/launcher/Wallpapers.java");
        String draw=dock.substring(dock.indexOf("@Override public void draw(Canvas c){"),dock.indexOf("@Override public void setAlpha"));
        check(!allocates(draw),"DockPreview.draw and the drawer button allocate nothing");
        check(home.contains("glassOrFill(activity.dock,DockLayout.opaqueBlend(panel(),surface(),80),activity.dockTransparency,activity.dockGlass,28)")&&dock.contains("dockBase=DockLayout.opaqueBlend(p.panel,p.surface,80);")&&dock.contains("radius=28*k;"),"Home's Dock colour and corner");
        check(walls.contains("int fill=(color&0xFFFFFF)|((100-transparency)*255/100<<24);")&&method(dock,"void setTransparency(int percent){").contains("dockFill=(dockBase&0xFFFFFF)|((100-t)*255/100<<24);invalidateSelf();"),"the transparency as glassOrFill applies it, and a redraw only");
        check(dock.contains("edge.setColor(0x40FFFFFF);")&&dock.contains("0xCC000000|accent,0x18000000|accent")&&dock.contains("0x30000000|accent,accent"),"the glass edge and the Kosmik glow of GlassDrawable and EdgeGlowDrawable");
        check(!dock.contains("APPS")&&draw.contains("int cells=DockLayout.occupiedCells(slots,button),insert=button?DockLayout.buttonInsertion(slots):-1;")&&dock.contains("int cells=DockLayout.occupiedCells(slots,button);\n        radius=28*k;")&&dock.contains("DockLayout.dockHeight(labels)")&&dock.contains("DockLayout.iconSize(DockLayout.dockWidth(screenDp)-12,cells)"),"Home's slot count, the drawer button where Home puts it, Home's sizes");
        check(home.contains("DockLayout.iconSize(extent,DockLayout.occupiedCells(activity.homeDock.limit(),DrawerAccess.button(activity.drawerAccess)))")||read("app/src/main/java/id/dot/launcher/DockBar.java").contains("activity.dockIconSize=DockLayout.iconSize(extent,DockLayout.occupiedCells(activity.homeDock.limit(),DrawerAccess.button(activity.drawerAccess)));"),"Home's icon size uses the same rule");
        String bar=read("app/src/main/java/id/dot/launcher/DockBar.java");
        check(bar.contains("activity.homeDock.limit(visibleSlots());")&&method(bar,"int visibleSlots(){").contains("return DockLayout.visibleSlots(activity.requestedDockSlots,c.screenWidthDp,c.screenHeightDp,c.smallestScreenWidthDp,activity.dockVertical,activity.dockLabels,DrawerAccess.button(activity.drawerAccess));"),"Home and the strip count slots the same way");
        check(bar.contains("}else if(!activity.appsLoaded){")&&bar.contains("waiting.setBackground(rounded(panel(),13));icon=waiting;")&&bar.contains("activity.appsLoaded?\"Tidak tersedia\":\"Aplikasi\"")&&bar.contains("text(a==null&&folder==null&&!activity.appsLoaded?\"\":name,"),"while the app list loads after a cold start the Dock shows blank tiles, not ?");
        check(bar.contains("new DrawerGlyph(activity,accent(),surface())")&&draw.contains("if(i==insert)art.draw(c,x-icon/2,iconY-icon/2);")&&home.contains("if(DrawerAccess.swipe(activity.drawerAccess)&&!DrawerAccess.button(activity.drawerAccess)){")&&home.contains("new CometDrawable(accent())"),"the drawer button is the galaxy on Home and the strip; Swipe up alone shows the comet above the Dock");
        check(method(dock,"void setSlots(int count){").contains("Math.max(DockLayout.MIN,Math.min(DockModel.SIZE,count))")&&method(dock,"void setSlots(int count){").contains("layout();invalidateSelf();changed();")&&draw.contains("dots[app++%dots.length]"),"any slot count, redrawn in place");
        for(String setter:new String[]{"void setGlass(boolean on){","void setLabels(boolean on){","void setButton(boolean on){","void setTransparency(int percent){"})check(method(dock,setter).contains("invalidateSelf();changed();"),"redrawn and described again in place: "+setter);
        // Where the band is cut: Home's Dock as laid out, else Home's layout from the bottom.
        check(DockLayout.centreAboveBottom(true,false)==112f&&DockLayout.centreAboveBottom(false,false)==56f&&DockLayout.centreAboveBottom(true,true)==120f&&DockLayout.centreAboveBottom(false,true)==64f,"the Dock's middle above the navigation bar");
        check(home.contains("activity.screen.setPadding(dp(16),dp(10),dp(16),dp(8));")&&home.contains("dockArea.addView(activity.dock,dockParams);\n        }\n        gap(homeContent,8);")&&home.contains("homeContent.addView(finder,lp(MATCH,56));")&&home.contains("homeContent.addView(content,new LinearLayout.LayoutParams(MATCH,0,1));"),"centreAboveBottom follows HomeScreen: 8 dp padding, search 56 dp, 8 dp gap, weighted content");
    }

    private static void wiring()throws Exception{
        String looks=read("app/src/main/java/id/dot/launcher/LookPreviews.java");
        String make=method(looks,"private void make(final Bitmap source,final float centre){");
        check(make.contains("if(!making.add(source))return;")&&make.contains("activity.loader.execute(")&&make.contains("thumbnails(source,lookW,lookH,bandW,bandH,centre)"),"thumbnails are made on the loader thread, once per source and Dock place");
        String band=method(looks,"private float dockCentre(Bitmap source){");
        check(band.contains("float y=measuredDock();")&&band.contains("DockLayout.centreAboveBottom(activity.homeSearchEnabled,activity.dockLabels)")&&band.contains("activity.wallpapers.parallaxZoom()")&&band.contains("WallpaperPolicy.cropRect(source.getWidth(),source.getHeight(),w,h)"),"the band follows the Dock: measured, else estimated, through the backdrop's crop and zoom");
        check(method(looks,"private void showBackdrop(){").contains("if(made==null||dock!=null&&Math.abs(made.centre-centre)>BAND_SLACK)make(source,centre);"),"a band cut elsewhere is cut again");
        check(looks.contains("drawn.setSlots(activity.dockBar.visibleSlots());")&&looks.contains("drawn.onChange=()->strip.setContentDescription(Look.dockDescription(drawn.slots(),drawn.button(),drawn.transparency(),drawn.glass(),drawn.labels()));drawn.onChange.run();"),"the strip counts Home's slots and describes itself");
        check(Look.dockDescription(5,false,55,true,false).equals("Pratinjau Dock, 5 slot, transparansi 55%, efek kaca aktif, label ikon nonaktif")&&Look.dockDescription(6,true,0,false,true).equals("Pratinjau Dock, 6 slot dan tombol drawer, transparansi 0%, efek kaca nonaktif, label ikon aktif")&&Look.dockDescription(4,false,140,false,false).contains("transparansi 100%"),"the strip's TalkBack text");
        check(make.contains("if(asked!=visit||activity.isDestroyed())return;")&&make.contains("thumbs.put(source,made);")&&make.contains("if(activity.wallpapers.previewImage()==source)show(made);"),"kept for the visit, shown only while still the backdrop");
        check(looks.contains("java.util.WeakHashMap<Bitmap,Thumbs> thumbs")&&looks.contains("void release(){thumbs.clear();making.clear();look=null;dock=null;visit++;}"),"cached per source image, released when Settings closes");
        check(!looks.contains("decodeFile")&&!looks.contains("SpaceBackdrop")&&!looks.contains("decodeStream"),"no photo decoded and no sky painted for a preview");
        check(method(looks,"void card(LinearLayout body){").contains("activity.themePacks.keepTime(preview);"),"TAMPILAN SEKARANG's clock advances with the minute tick");
        check(looks.contains("settingsCard(body,\"TAMPILAN SEKARANG\")")&&looks.contains("static final int LOOK_W=120,LOOK_H=210"),"the card and its 120 x 210 dp preview");
        String main=read("app/src/main/java/id/dot/launcher/MainActivity.java");
        check(main.contains("if(!rendersSettings){themePacks.release();lookPreviews.release();settingsScreen.closed();}"),"leaving Settings releases the thumbnails and the last page");
        check(read("app/src/main/java/id/dot/launcher/SettingsScreen.java").contains("void closed(){activity.settingsScroll=null;hubField=null;"),"the last page is not kept by settingsScroll or the hub field");
        String walls=read("app/src/main/java/id/dot/launcher/Wallpapers.java");
        String image=method(walls,"Bitmap previewImage(){");
        check(!image.contains("sky()")&&!image.contains("backdropBitmap()")&&image.contains("skies.installed()==skyKeyNow()"),"a preview never paints a sky; it takes the installed one in the colours in effect");
        check(method(walls,"private void refreshWallpaperUi(boolean settings,boolean colors){").contains("activity.lookPreviews.backdropChanged();"),"a new photo or sky reaches the previews in place");

        String settings=read("app/src/main/java/id/dot/launcher/SettingsScreen.java");
        String page=method(settings,"private void tampilan(LinearLayout body){");
        int now=page.indexOf("activity.lookPreviews.card(body);"),packs=page.indexOf("activity.themePacks.card(");
        check(now>=0&&now<packs,"TAMPILAN SEKARANG above PAKET TEMA");
        check(page.contains("activity.lookPreviews.setDim(value);")&&page.contains("activity.lookPreviews.iconsChanged();"),"Kegelapan and Ikon monokrom update the preview in place");
        int dockCard=settings.indexOf("LinearLayout dockSettings=settingsCard(body,\"DOCK\");"),strip=settings.indexOf("final DockPreview strip=activity.lookPreviews.dockStrip(dockSettings);");
        check(dockCard>0&&strip>dockCard&&settings.indexOf("settingRow(dockSettings,\"Jumlah slot\"")>strip,"the strip opens the DOCK card");
        int slider=settings.indexOf("slider(\"Transparansi Dock\"");String move=settings.substring(slider,settings.indexOf("},value->{",slider));
        check(move.contains("strip.setTransparency(value);")&&!move.contains("redisplaySettings")&&!move.contains("invalidateHome"),"onMove moves the strip and nothing else");
        check(settings.contains("activity.invalidateHome();strip.setLabels(v);activity.lookPreviews.dockMoved();")&&settings.contains("strip.setButton(DrawerAccess.button(activity.drawerAccess));strip.setSlots(activity.dockBar.visibleSlots());"),"the label toggle and the drawer button change it in place");
        check(settings.contains("activity.prefs.edit().putBoolean(\"home_search\",v).apply();activity.invalidateHome();activity.lookPreviews.dockMoved();"),"Search bar Home moves the band with the Dock");
        String glass=settings.substring(settings.indexOf("toggle(\"Efek kaca Dock\""),settings.indexOf("toggle(\"Label ikon Dock\""));
        check(glass.contains("redisplaySettings();"),"the glass toggle draws the page again, the strip with it, as it moves the slider too");
    }
}
