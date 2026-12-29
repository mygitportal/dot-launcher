package id.dot.launcher;

import android.content.*;
import android.content.pm.*;
import android.os.*;

/** One launchable activity of the current profile or of an additional profile. */
final class App {
    final ComponentName component; final String label,key; final SearchIndex searchable; final ResolveInfo info;final LauncherActivityInfo profileInfo;final UserHandle user;final boolean additional;final int category;
    App(ComponentName c,String l,ResolveInfo ri){component=c;label=l;info=ri;profileInfo=null;user=android.os.Process.myUserHandle();additional=false;key=ProfileKey.key(c.flattenToString(),true,0);searchable=new SearchIndex(l,c.getPackageName());category=AppCategories.androidCategory(ri.activityInfo!=null&&ri.activityInfo.applicationInfo!=null?ri.activityInfo.applicationInfo.category:-1,c.getPackageName());}
    App(LauncherActivityInfo item,long serial){
        component=item.getComponentName();user=item.getUser();additional=!user.equals(android.os.Process.myUserHandle());profileInfo=item;info=null;
        // shortcut: every additional profile is labelled "Dual"; tell profiles apart if the owner ever adds a work profile.
        key=ProfileKey.key(component.flattenToString(),!additional,serial);CharSequence rawLabel=item.getLabel();label=(rawLabel==null?component.getPackageName():rawLabel.toString())+(additional?" Dual":"");searchable=new SearchIndex(label,component.getPackageName());
        ApplicationInfo a=item.getApplicationInfo();category=AppCategories.androidCategory(a==null?-1:a.category,component.getPackageName());
    }
    /** A stand-in from HomeSnapshot after a cold start, until the scan replaces it: no ResolveInfo, so it never decodes an icon. */
    App(ComponentName c,String l,UserHandle u,String k,int cat){component=c;label=l;user=u;additional=!u.equals(android.os.Process.myUserHandle());key=k;info=null;profileInfo=null;searchable=new SearchIndex(l,c.getPackageName());category=cat;}
    boolean stub(){return info==null&&profileInfo==null;}
    String key(){return key;}
}
