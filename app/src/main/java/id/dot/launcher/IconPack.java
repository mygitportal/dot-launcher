package id.dot.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;
import java.io.InputStream;
import java.util.*;

/** Reads an installed icon pack. Loading and rendering happen on the icon worker threads. */
final class IconPack {
    final String pkg;
    private final Context context;
    private Resources resources;
    private IconPackMap map;
    IconPack(Context context,String pkg){this.context=context.getApplicationContext();this.pkg=pkg;}

    /** Installed packs as package to label, sorted by label. */
    static LinkedHashMap<String,String> installed(PackageManager pm){
        ArrayList<Intent> queries=new ArrayList<>();
        for(String action:new String[]{"org.adw.launcher.THEMES","com.novalauncher.THEME","com.gau.go.launcherex.theme"})queries.add(new Intent(action));
        queries.add(new Intent(Intent.ACTION_MAIN).addCategory("com.anddoes.launcher.THEME"));
        ArrayList<String[]> found=new ArrayList<>();HashSet<String> seen=new HashSet<>();
        for(Intent query:queries){
            try{
                for(ResolveInfo info:pm.queryIntentActivities(query,0)){
                    if(info.activityInfo==null||!seen.add(info.activityInfo.packageName))continue;
                    CharSequence label=info.activityInfo.applicationInfo.loadLabel(pm);
                    found.add(new String[]{info.activityInfo.packageName,label==null?info.activityInfo.packageName:label.toString()});
                }
            }catch(RuntimeException ignored){}
        }
        found.sort((a,b)->a[1].compareToIgnoreCase(b[1]));
        LinkedHashMap<String,String> result=new LinkedHashMap<>();
        for(String[] pack:found)result.put(pack[0],pack[1]);
        return result;
    }

    private synchronized IconPackMap load(){
        if(map!=null)return map;
        IconPackMap parsed=new IconPackMap();
        try{
            resources=context.getPackageManager().getResourcesForApplication(pkg);
            int id=resources.getIdentifier("appfilter","xml",pkg);
            if(id!=0)parse(resources.getXml(id),parsed);
            else try(InputStream in=resources.getAssets().open("appfilter.xml")){
                XmlPullParser parser=XmlPullParserFactory.newInstance().newPullParser();parser.setInput(in,null);parse(parser,parsed);
            }
        }catch(Exception e){android.util.Log.w("DotLauncher","Icon pack unavailable",e);}
        return map=parsed;
    }
    private static void parse(XmlPullParser parser,IconPackMap out)throws Exception{
        for(int event=parser.getEventType();event!=XmlPullParser.END_DOCUMENT;event=parser.next()){
            if(event!=XmlPullParser.START_TAG)continue;
            String tag=parser.getName();
            if("item".equals(tag))out.add(parser.getAttributeValue(null,"component"),parser.getAttributeValue(null,"drawable"));
            else if("scale".equals(tag))out.setScale(parser.getAttributeValue(null,"factor"));
            else if("iconback".equals(tag)||"iconmask".equals(tag)||"iconupon".equals(tag)){
                for(int i=0;i<parser.getAttributeCount();i++){
                    if(!parser.getAttributeName(i).startsWith("img"))continue;
                    String name=parser.getAttributeValue(i);
                    if("iconback".equals(tag))out.backs.add(name);
                    else if("iconmask".equals(tag))out.mask=name;
                    else out.upon=name;
                }
            }
        }
    }
    private Drawable drawable(String name){
        if(name==null||resources==null)return null;
        try{
            int id=resources.getIdentifier(name,"drawable",pkg);
            return id==0?null:resources.getDrawableForDensity(id,context.getResources().getDisplayMetrics().densityDpi,null);
        }catch(RuntimeException e){return null;}
    }
    private static void draw(Canvas canvas,Drawable d,int size,float scale){
        int iw=Math.max(1,d.getIntrinsicWidth()),ih=Math.max(1,d.getIntrinsicHeight());float fit=Math.min((float)size/iw,(float)size/ih)*scale;
        int w=Math.round(iw*fit),h=Math.round(ih*fit);d.setBounds((size-w)/2,(size-h)/2,(size+w)/2,(size+h)/2);d.draw(canvas);
    }
    private Bitmap layer(Drawable d,int size){
        Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);draw(new Canvas(bitmap),d,size,1f);return bitmap;
    }
    /** Themed icon for the component, or the original restyled with the pack's plate, or null to keep the original. */
    Bitmap render(String component,Drawable original,int size){
        IconPackMap m=load();
        Drawable themed=drawable(m.drawable(component));
        if(themed!=null)return layer(themed,size);
        Drawable back=drawable(m.back(component)),mask=drawable(m.mask),upon=drawable(m.upon);
        if(back==null&&mask==null&&upon==null)return null;
        Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
        draw(canvas,original,size,m.scale);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        if(mask!=null){paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));canvas.drawBitmap(layer(mask,size),0,0,paint);}
        if(back!=null){paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OVER));canvas.drawBitmap(layer(back,size),0,0,paint);}
        if(upon!=null)draw(canvas,upon,size,1f);
        return bitmap;
    }
}
