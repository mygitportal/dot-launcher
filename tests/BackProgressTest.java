package id.dot.launcher;

/** Predictive back: where Back goes, and the card, colour and sheet values for a gesture's progress. */
public final class BackProgressTest {
    private static int n;
    private static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);n++;}
    private static boolean near(float a,float b){return Math.abs(a-b)<1e-4f;}
    // POCO F7: 1280 x 2772 px at density 2.75; the card is the screen inside the system bars.
    private static final float D=2.75f,W=1280f,H=2600f;

    public static void main(String[] args){
        targets();
        parity();
        progress();
        card();
        colour();
        sheet();
        System.out.println("BackProgress: "+n+" checks passed");
    }

    private static int t(boolean failed,boolean dragging,boolean settings,int page,boolean fromDrawer,boolean drawer,boolean editing,boolean dock,boolean isDefault){
        return BackProgress.target(failed,dragging,settings,page,fromDrawer,drawer,editing,dock,()->isDefault);
    }

    private static void targets(){
        check(t(false,false,true,3,false,false,false,false,true)==BackProgress.SETTINGS_PAGE,"a Settings detail page goes to the hub");
        check(t(false,false,true,3,true,false,false,false,true)==BackProgress.SETTINGS_PAGE,"also when Settings came from the Drawer");
        check(t(false,false,true,0,false,false,false,false,true)==BackProgress.SETTINGS_TO_HOME,"the hub opened from Home goes Home");
        check(t(false,false,true,0,true,false,false,false,true)==BackProgress.SETTINGS_TO_DRAWER,"the hub opened from the Drawer goes to the Drawer");
        check(t(false,false,false,0,false,true,false,false,true)==BackProgress.DRAWER_TO_HOME,"the Drawer goes Home");
        check(t(false,false,false,0,false,true,true,true,false)==BackProgress.DRAWER_TO_HOME,"the Drawer wins over edit flags");
        check(t(false,false,false,0,false,false,true,true,true)==BackProgress.EXIT_GRID_EDIT,"grid edit ends before Dock edit");
        check(t(false,false,false,0,false,false,false,true,true)==BackProgress.EXIT_DOCK_EDIT,"Dock edit ends");
        check(t(false,false,false,0,false,false,false,false,true)==BackProgress.STAY,"Home root as default launcher: nothing");
        check(t(false,false,false,0,false,false,false,false,false)==BackProgress.FINISH,"Home root in preview: finish");
        check(t(true,true,true,3,true,true,true,true,true)==BackProgress.SYSTEM,"startup failure: the platform's back");
        check(t(true,false,false,0,false,false,false,false,false)==BackProgress.SYSTEM,"startup failure at Home");
        check(t(false,true,false,0,false,false,false,true,true)==BackProgress.BUSY,"a drag keeps its Dock edit");
        check(t(false,true,false,0,false,false,false,false,false)==BackProgress.BUSY,"a drag is not ended by a finish");
        final int[] asked={0};
        BackProgress.target(false,false,true,0,false,false,false,false,()->{asked[0]++;return true;});
        BackProgress.target(false,false,false,0,false,true,false,false,()->{asked[0]++;return true;});
        BackProgress.target(false,false,false,0,false,false,true,false,()->{asked[0]++;return true;});
        BackProgress.target(true,false,false,0,false,false,false,false,()->{asked[0]++;return true;});
        check(asked[0]==0,"the default-launcher query runs only at the Home root");
        BackProgress.target(false,false,false,0,false,false,false,false,()->{asked[0]++;return true;});
        check(asked[0]==1,"and once there");
        for(int target=BackProgress.SYSTEM;target<=BackProgress.STAY;target++){
            boolean leaves=target==BackProgress.SETTINGS_PAGE||target==BackProgress.SETTINGS_TO_DRAWER||target==BackProgress.SETTINGS_TO_HOME||target==BackProgress.DRAWER_TO_HOME;
            check(BackProgress.previews(target)==leaves,"only Settings and Drawer exits follow the gesture: "+target);
            check(BackProgress.changesState(target)==(target!=BackProgress.SYSTEM&&target!=BackProgress.BUSY&&target!=BackProgress.STAY),"state changes: "+target);
        }
    }

    /** The old onBackPressed chain, as the action it ran. */
    private static String before(boolean failed,boolean settings,int page,boolean fromDrawer,boolean drawer,boolean editing,boolean dock,boolean isDefault){
        if(failed)return "super";
        if(settings)return page!=0?"settingsPage":fromDrawer?"settingsDrawer":"settingsHome";
        else if(drawer)return "showHome";
        else if(editing)return "exitEdit";
        else if(dock)return "dockOff";
        else if(!isDefault)return "finish";
        return "none";
    }
    private static String action(int target){
        switch(target){
            case BackProgress.SYSTEM:return "super";
            case BackProgress.SETTINGS_PAGE:return "settingsPage";
            case BackProgress.SETTINGS_TO_DRAWER:return "settingsDrawer";
            case BackProgress.SETTINGS_TO_HOME:return "settingsHome";
            case BackProgress.DRAWER_TO_HOME:return "showHome";
            case BackProgress.EXIT_GRID_EDIT:return "exitEdit";
            case BackProgress.EXIT_DOCK_EDIT:return "dockOff";
            case BackProgress.FINISH:return "finish";
            case BackProgress.STAY:return "none";
            default:return "?";
        }
    }
    private static void parity(){
        for(int bits=0;bits<1<<8;bits++){
            boolean failed=(bits&1)!=0,settings=(bits&2)!=0,fromDrawer=(bits&4)!=0,drawer=(bits&8)!=0,editing=(bits&16)!=0,dock=(bits&32)!=0,isDefault=(bits&64)!=0;
            int page=(bits&128)!=0?4:0;
            String old=before(failed,settings,page,fromDrawer,drawer,editing,dock,isDefault);
            check(action(t(failed,false,settings,page,fromDrawer,drawer,editing,dock,isDefault)).equals(old),"same action as the old chain for "+Integer.toBinaryString(bits));
        }
    }

    private static void progress(){
        check(BackProgress.amount(0f)==0f&&BackProgress.amount(1f)==1f,"amount keeps both ends");
        check(BackProgress.amount(-.5f)==0f&&BackProgress.amount(3f)==1f&&BackProgress.amount(Float.NaN)==0f,"amount is clamped");
        float last=-1f;
        for(int i=0;i<=100;i++){
            float p=i/100f,a=BackProgress.amount(p);
            check(a>=last&&a>=p-1e-6f&&a<=1f,"amount rises and is ahead of linear at "+p);last=a;
        }
        check(BackProgress.amount(.5f)>.7f,"decelerated: three quarters done at half progress");
    }

    private static void card(){
        for(int edge:new int[]{BackProgress.EDGE_LEFT,BackProgress.EDGE_RIGHT,2,-1}){
            check(BackProgress.scale(0f)==1f&&BackProgress.shiftX(0f,edge,W,D)==0f&&BackProgress.shiftY(0f,300f,H,D)==0f&&BackProgress.corner(0f,D)==0f,"identity at 0, edge "+edge);
        }
        check(near(BackProgress.scale(1f),.9f)&&near(BackProgress.scale(BackProgress.amount(1f)),.9f),"0.9 at full progress");
        check(near(BackProgress.corner(1f,D)*BackProgress.scale(1f),28f*D),"28 dp corners on screen at full progress");
        float lastScale=2f,lastShift=-1f,lastY=-1f,lastCorner=-1f;
        for(int i=0;i<=100;i++){
            float a=BackProgress.amount(i/100f);
            float s=BackProgress.scale(a),left=BackProgress.shiftX(a,BackProgress.EDGE_LEFT,W,D),right=BackProgress.shiftX(a,BackProgress.EDGE_RIGHT,W,D);
            float down=BackProgress.shiftY(a,400f,H,D),up=BackProgress.shiftY(a,-400f,H,D),corner=BackProgress.corner(a,D);
            check(s<=lastScale&&s>=.9f&&s<=1f,"scale shrinks monotonically within 0.9..1");lastScale=s;
            check(left>=0f&&right<=0f&&near(left,-right),"left edge moves right, right edge moves left, mirrored");
            check(left>=lastShift&&left<=BackProgress.SHIFT_DP*D,"sideways shift grows and is bounded");lastShift=left;
            check(left<=W*(1f-s)/2f-BackProgress.EDGE_GAP_DP*D*a+1e-3f,"the card keeps its edge gap");
            check(BackProgress.shiftX(a,2,W,D)==0f&&BackProgress.shiftX(a,99,W,D)==0f,"a button press has no side");
            check(down>=lastY&&down>=0f&&near(down,-up)&&down<BackProgress.FOLLOW_DP*D,"vertical follow grows with progress, both ways, bounded");lastY=down;
            check(down<=H*(1f-s)/2f+1e-3f,"vertical follow stays inside the freed margin");
            check(corner>=lastCorner&&corner<=BackProgress.CORNER_DP*D/BackProgress.MIN_SCALE+1e-3f,"corners grow and are bounded");lastCorner=corner;
        }
        float lastFollow=-1f;
        for(int dy=0;dy<=3000;dy+=50){
            float y=BackProgress.shiftY(1f,dy,H,D);
            check(y>=lastFollow&&y<BackProgress.FOLLOW_DP*D,"follow grows with finger travel and stays bounded");lastFollow=y;
        }
        check(BackProgress.shiftY(1f,0f,H,D)==0f&&BackProgress.shiftY(1f,Float.NaN,H,D)==0f&&BackProgress.shiftY(1f,100f,H,0f)==0f,"no follow without travel");
        check(near(BackProgress.shiftY(1f,BackProgress.FOLLOW_RANGE_DP*D,H,D),BackProgress.FOLLOW_DP*D/2f),"half the follow after the range");
        check(BackProgress.shiftX(1f,BackProgress.EDGE_LEFT,100f,D)==0f&&BackProgress.shiftY(1f,500f,100f,D)==0f,"no shift where there is no room");
        check(BackProgress.scale(5f)==.9f&&BackProgress.scale(-1f)==1f&&BackProgress.corner(-1f,D)==0f,"amounts out of range are clamped");
    }

    private static void colour(){
        for(LauncherPalette p:LauncherPalette.THEMES){
            int c=p.surface;
            check(BackProgress.behind(c,0f)==c,"no change at 0");
            int last=c;
            for(int i=1;i<=10;i++){
                int now=BackProgress.behind(c,i/10f);
                check((now>>>24)==(c>>>24),"alpha kept");
                boolean lift=Math.max((c>>16)&255,Math.max((c>>8)&255,c&255))<=BackProgress.NEAR_BLACK;
                for(int shift=0;shift<=16;shift+=8){
                    int was=(last>>shift)&255,ch=(now>>shift)&255,orig=(c>>shift)&255;
                    if(lift)check(ch>=was&&ch<=orig+BackProgress.LIFT,"black lifts a little, monotonic");
                    else check(ch<=was&&ch>=Math.round(orig*(1f-BackProgress.DARKEN))-1,"darkens a little, monotonic");
                }
                last=now;
            }
            check(BackProgress.behind(c,1f)!=c,"the edge shows at full progress on "+Integer.toHexString(c));
        }
        check(BackProgress.behind(0xFF000000,1f)==0xFF0E0E0E,"AMOLED black lifts to a near-black grey");
        check(BackProgress.behind(0xFF10131C,1f)==0xFF080A0E,"Midnight darkens by half");
    }

    private static void sheet(){
        float h=1400f,pivot=BackProgress.sheetPivotY(h,D),last=-1f;
        check(pivot>h,"the pivot sits below the sheet");
        for(int i=0;i<=20;i++){
            float a=BackProgress.amount(i/20f),s=BackProgress.scale(a),sink=(1f-s)*(pivot-h);
            check(sink>=last&&sink<=BackProgress.SHEET_DROP_DP*D+1e-3f,"the lower edge sinks slightly and monotonically");last=sink;
            check(near(sink,a*BackProgress.SHEET_DROP_DP*D),"sink follows the amount");
        }
        check(near(last,BackProgress.SHEET_DROP_DP*D),"full sink at full progress");
        check(BackProgress.ENTER_ALPHA>0f&&BackProgress.ENTER_ALPHA<1f&&BackProgress.ENTER_SCALE<1f&&BackProgress.ENTER_SCALE>BackProgress.MIN_SCALE,"entrance starts near the card");
        check(BackProgress.amount(0f)<BackProgress.MIN_AMOUNT&&BackProgress.amount(.005f)<BackProgress.MIN_AMOUNT&&BackProgress.amount(.02f)>=BackProgress.MIN_AMOUNT,"a key's zero progress never starts a preview; a real swipe soon does");
        check(1f-BackProgress.scale(BackProgress.MIN_AMOUNT)<.003f,"the first preview frame is close to the full screen");
    }
}
