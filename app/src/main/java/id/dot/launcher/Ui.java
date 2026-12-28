package id.dot.launcher;

import android.app.*;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import static android.content.Context.INPUT_METHOD_SERVICE;

/** Shared view helpers, design tokens, dialogs and sheets. Launcher parts extend it; shared state is read through the activity. */
class Ui {
    final MainActivity activity;
    Ui(MainActivity activity){this.activity=activity;}
    static final int INK=0xFF10131C, WHITE=0xFFF5F7FF, MUTE=0xFFA6B1C6, GREEN=0xFFB7CCFF;
    static final int MATCH=-1, WRAP=-2;
    static final android.graphics.ColorMatrixColorFilter GRAYSCALE=grayFilter();
    final int dp(float n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    final LinearLayout vertical(){LinearLayout l=new LinearLayout(activity);l.setOrientation(LinearLayout.VERTICAL);return l;}
    final LinearLayout horizontal(){LinearLayout l=new LinearLayout(activity);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    final LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    final GradientDrawable rounded(int color,float radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    final LauncherPalette palette(){return LauncherPalette.get(activity.themeMode);}
    final int accent(){return palette().accent;}
    final int surface(){return palette().surface;}
    final int panel(){return palette().panel;}
    final int card(){return palette().card;}
    final int primary(){return palette().primary;}
    final int secondary(){return palette().secondary;}
    private static android.graphics.ColorMatrixColorFilter grayFilter(){android.graphics.ColorMatrix m=new android.graphics.ColorMatrix();m.setSaturation(0);return new android.graphics.ColorMatrixColorFilter(m);}
    // Design tokens. Every surface uses one of these radii; touch targets stay at least 48 dp.
    static final int R_SM=12,R_MD=16,R_LG=24,R_PILL=24;
    /**
     * Type sizes in sp, by role: section labels; captions and notes; body text, row subtitles and segment labels; button
     * labels; row titles, Switch labels, sheet rows and search text; sheet titles; page headlines. The helpers below use
     * them; call sites outside Ui still pass their numbers.
     */
    static final int TEXT_SECTION=11,TEXT_CAPTION=12,TEXT_BODY=13,TEXT_BUTTON=14,TEXT_ROW_TITLE=16,TEXT_SHEET_TITLE=20,TEXT_HEADLINE=24;
    /** Spacing in dp for paddings, gaps and margins, in steps of 4. A helper that keeps an off-step value says so. */
    static final int SPACE_XS=4,SPACE_S=8,SPACE_M=12,SPACE_L=16,SPACE_XL=20,SPACE_XXL=24;
    final TextView sectionTitle(String title){TextView v=text(title,TEXT_SECTION,MUTE,true);v.setLetterSpacing(.12f);return v;}
    final ImageView icon(int res,int color){ImageView v=new ImageView(activity);v.setImageResource(res);v.setImageTintList(ColorStateList.valueOf(color));v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return v;}
    final FrameLayout iconButton(int res,String desc,int color,Runnable r){
        FrameLayout b=new FrameLayout(activity);b.addView(icon(res,color),new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER));b.setContentDescription(desc);press(b,24,r);return b;
    }
    final void cornerBtn(LinearLayout row,int res,String desc,Runnable r){row.addView(iconButton(res,desc,primary(),r),lp(48,48));}
    final void endIcon(TextView v,int res,int color){Drawable d=activity.getDrawable(res).mutate();d.setTint(color);d.setBounds(0,0,dp(18),dp(18));v.setCompoundDrawablesRelative(null,null,d,null);v.setCompoundDrawablePadding(dp(6));}
    final View divider(){View v=new View(activity);v.setBackgroundColor(palette().stroke);return v;}
    private GradientDrawable topRounded(int color,float radius){GradientDrawable g=new GradientDrawable();g.setColor(color);float r=dp(radius);g.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});return g;}
    /** Section label with an optional trailing text action, used on Home for Widget / Pintasan / Terakhir. */
    final LinearLayout sectionHeader(String title,String action,Runnable run){
        LinearLayout row=horizontal();TextView t=text(title,14,MUTE,true);row.addView(t,new LinearLayout.LayoutParams(0,WRAP,1));
        if(action!=null){TextView a=text(action,13,accent(),true);a.setGravity(Gravity.CENTER);a.setPadding(dp(12),0,dp(12),0);press(a,R_PILL,run);row.addView(a,lp(WRAP,48));}
        else row.setMinimumHeight(dp(36));
        return row;
    }
    static final class SearchBox {final LinearLayout shell;final EditText field;SearchBox(LinearLayout s,EditText f){shell=s;field=f;}}
    /** One search field style for Drawer, widget and app pickers. The clear button appears only with text. */
    final SearchBox searchBox(String hint){
        LinearLayout shell=horizontal();shell.setBackground(rounded(panel(),R_PILL));shell.setPadding(dp(SPACE_L),0,dp(SPACE_XS),0);
        shell.addView(icon(R.drawable.ic_search,secondary()),lp(20,20));
        EditText field=new EditText(activity);field.setSingleLine(true);field.setTextSize(TEXT_ROW_TITLE);field.setTextColor(primary());field.setHintTextColor(secondary());field.setHint(hint);field.setContentDescription(hint);
        field.setPadding(dp(SPACE_M),0,dp(SPACE_S),0);field.setBackgroundColor(Color.TRANSPARENT);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT);field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        shell.addView(field,new LinearLayout.LayoutParams(0,dp(52),1));
        FrameLayout clear=iconButton(R.drawable.ic_close,Lang.t("Hapus pencarian"),secondary(),()->field.setText(""));clear.setVisibility(View.INVISIBLE);shell.addView(clear,lp(48,48));
        field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable e){int v=e.length()>0?View.VISIBLE:View.INVISIBLE;if(clear.getVisibility()!=v)clear.setVisibility(v);}});
        return new SearchBox(shell,field);
    }
    /** Segmented control: a panel track with the selected segment filled by the accent. */
    final LinearLayout segmentTrack(){LinearLayout track=horizontal();track.setBackground(rounded(panel(),R_PILL));return track;}
    final TextView segment(LinearLayout track,String label,Runnable r){
        // 6 dp sides, off the step: three labels keep the width they have.
        TextView v=text(label,TEXT_BODY,MUTE,true);v.setGravity(Gravity.CENTER);v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);v.setPadding(dp(6),0,dp(6),0);press(v,R_PILL,r);
        track.addView(v,new LinearLayout.LayoutParams(0,dp(48),1));return v;
    }
    final void styleSegment(TextView v,boolean selected){v.setBackground(selected?rounded(accent(),R_PILL):null);v.setTextColor(selected?INK:secondary());v.setSelected(selected);}
    /** AlertDialog tinted with the active palette instead of the stock Material grey. */
    private final class DotDialog extends AlertDialog.Builder {
        DotDialog(){super(activity,dialogStyle(activity.themeMode));}
        @Override public AlertDialog create(){AlertDialog d=super.create();d.setOnShowListener(x->{styleDialog(d);activity.endBackPreview();});return d;}
    }
    /** One static style per fixed palette; Dari foto takes the one whose accent hue is closest, and styleDialog sets its own card and accent. */
    /** One dialog style per fixed palette, in LauncherPalette.FIXED order; Dari foto borrows one (LauncherPalette.dialogTheme). */
    private static final int[] DIALOG_STYLES={R.style.DotDialog_Midnight,R.style.DotDialog_Forest,R.style.DotDialog_Mono,R.style.DotDialog_Amoled,R.style.DotDialog_Kosmos,R.style.DotDialog_Nebula,R.style.DotDialog_Mars,R.style.DotDialog_BlackHole,R.style.DotDialog_Sun,R.style.DotDialog_Earth};
    static int dialogStyle(int theme){int t=LauncherPalette.dialogTheme(theme);for(int i=0;i<LauncherPalette.FIXED.length;i++)if(LauncherPalette.FIXED[i]==t)return DIALOG_STYLES[i];return DIALOG_STYLES[0];}
    final AlertDialog.Builder dialog(){return new DotDialog();}
    private void styleDialog(AlertDialog d){
        Window w=d.getWindow();if(w!=null)w.setBackgroundDrawable(new InsetDrawable(rounded(card(),R_LG),dp(16)));
        for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){Button b=d.getButton(which);if(b!=null)b.setTextColor(accent());}
        // Dari foto borrows the fixed style nearest in hue; the controls that would show that style's accent get the photo's.
        if(activity.themeMode==LauncherPalette.PHOTO&&w!=null)tintControls(w.getDecorView());
    }
    /**
     * Dari foto dialogs: list check marks, radio buttons, check boxes and text fields in the photo accent, unchecked in its
     * secondary colour. A control with a tint of its own keeps it. A list tints the rows it adds while it scrolls.
     */
    private void tintControls(View v){
        if(v instanceof CheckedTextView){CheckedTextView c=(CheckedTextView)v;if(c.getCheckMarkTintList()==null)c.setCheckMarkTintList(checkedTint());}
        else if(v instanceof CompoundButton&&!(v instanceof Switch)){CompoundButton b=(CompoundButton)v;if(b.getButtonTintList()==null)b.setButtonTintList(checkedTint());}
        else if(v instanceof EditText)tintField((EditText)v);
        if(!(v instanceof ViewGroup))return;
        ViewGroup group=(ViewGroup)v;
        if(group instanceof AbsListView)group.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener(){
            @Override public void onChildViewAdded(View parent,View child){tintControls(child);}
            @Override public void onChildViewRemoved(View parent,View child){}
        });
        for(int i=0;i<group.getChildCount();i++)tintControls(group.getChildAt(i));
    }
    private ColorStateList checkedTint(){return new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent(),secondary()});}
    /** The underline in the accent while focused, the cursor, its handles (API 29+) and the selection in the accent. */
    private void tintField(EditText field){
        int accent=accent();
        if(field.getBackgroundTintList()==null)field.setBackgroundTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_focused},new int[]{android.R.attr.state_pressed},new int[]{}},new int[]{accent,accent,secondary()}));
        field.setHighlightColor((accent&0xFFFFFF)|0x66000000);
        if(android.os.Build.VERSION.SDK_INT<29)return;
        Drawable cursor=field.getTextCursorDrawable();if(cursor!=null){cursor=cursor.mutate();cursor.setTint(accent);field.setTextCursorDrawable(cursor);}
        Drawable handle=field.getTextSelectHandle();if(handle!=null){handle=handle.mutate();handle.setTint(accent);field.setTextSelectHandle(handle);}
        Drawable left=field.getTextSelectHandleLeft();if(left!=null){left=left.mutate();left.setTint(accent);field.setTextSelectHandleLeft(left);}
        Drawable right=field.getTextSelectHandleRight();if(right!=null){right=right.mutate();right.setTint(accent);field.setTextSelectHandleRight(right);}
    }
    /** Animates with a spring; velocity carries the gesture speed into the motion. Gaya gerak adjusts the spring. */
    final ViewPropertyAnimator spring(View v,float damping,float stiffness,float velocity){
        int style=activity.motionStyle;
        SpringCurve curve=new SpringCurve(MotionStyle.damping(damping,style),MotionStyle.stiffness(stiffness,style),velocity);
        return v.animate().setStartDelay(0).setUpdateListener(null).setDuration(curve.durationMs()).setInterpolator(curve::interpolate);
    }
    /** A fixed animation length under Gaya gerak; Standar returns it unchanged. */
    final long ms(long duration){return MotionStyle.duration(duration,activity.motionStyle);}
    final void scaleTo(View v,float scale){
        if(v==null)return;
        if(!activity.motionEnabled()){v.animate().cancel();v.setScaleX(1f);v.setScaleY(1f);return;}
        spring(v,.6f,600,0).scaleX(scale).scaleY(scale).start();
    }
    final void popIn(View v,float from){if(v!=null&&activity.motionEnabled()){v.setScaleX(from);v.setScaleY(from);scaleTo(v,1f);}}
    /** Tiles shrink while pressed. StateListAnimator follows the pressed state GridView already sets. */
    final void pressScale(View v){
        if(!activity.motionEnabled()){v.setStateListAnimator(null);return;}
        android.animation.StateListAnimator states=new android.animation.StateListAnimator();
        for(boolean pressed:new boolean[]{true,false}){
            float to=pressed?.92f:1f;android.animation.AnimatorSet set=new android.animation.AnimatorSet();
            set.playTogether(android.animation.ObjectAnimator.ofFloat(null,View.SCALE_X,to),android.animation.ObjectAnimator.ofFloat(null,View.SCALE_Y,to));
            set.setDuration(ms(pressed?90:220));set.setInterpolator(pressed?activity.motionEase:new android.view.animation.OvershootInterpolator(2f));
            states.addState(pressed?new int[]{android.R.attr.state_pressed}:new int[0],set);
        }
        v.setStateListAnimator(states);
    }
    /** Bottom sheet that springs in, follows a downward drag on its top bar and slides out on close. */
    final class SheetDialog extends Dialog {
        View box;boolean closing,popup;float originX,originY;Runnable onClose;
        /** API 34+: this sheet's predictive back, registered while it is started. */
        private BackNavigation.Sheet back;
        SheetDialog(){super(activity);}
        @Override protected void onStart(){
            super.onStart();activity.endBackPreview();
            // Dialog.onStart registers its own default at PRIORITY_SYSTEM; this one, at PRIORITY_DEFAULT, is above it in any order.
            if(android.os.Build.VERSION.SDK_INT>=34&&back==null)try{back=new BackNavigation.Sheet(activity,this);}catch(RuntimeException e){android.util.Log.w("DotLauncher","Sheet back unavailable",e);}
        }
        @Override protected void onStop(){if(back!=null){back.unregister();back=null;}super.onStop();}
        @Override public void cancel(){
            if(closing)return;
            if(box==null||!isShowing()||!activity.motionEnabled()){super.cancel();return;}
            closing=true;
            if(popup){box.animate().setStartDelay(0).translationX(originX).translationY(originY).scaleX(.5f).scaleY(.5f).alpha(0f).setDuration(ms(160)).setInterpolator(new android.view.animation.AccelerateInterpolator(1.2f)).withEndAction(()->{if(isShowing())super.cancel();}).withLayer().start();return;}
            box.animate().setStartDelay(0).translationY(box.getHeight()).setDuration(ms(170)).setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f)).withEndAction(()->{if(isShowing())super.cancel();}).start();
        }
        void dragWith(View bar){
            final float[] down=new float[1];final VelocityTracker[] tracker=new VelocityTracker[1];
            bar.setOnTouchListener((v,e)->{
                if(closing)return true;
                MotionEvent raw=MotionEvent.obtain(e);raw.setLocation(e.getRawX(),e.getRawY());
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:box.animate().cancel();down[0]=e.getRawY()-box.getTranslationY();tracker[0]=VelocityTracker.obtain();tracker[0].addMovement(raw);break;
                    case MotionEvent.ACTION_MOVE:if(tracker[0]!=null)tracker[0].addMovement(raw);box.setTranslationY(Math.max(0,e.getRawY()-down[0]));break;
                    case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
                        float speed=0;if(tracker[0]!=null){tracker[0].computeCurrentVelocity(1000);speed=tracker[0].getYVelocity();tracker[0].recycle();tracker[0]=null;}
                        if(e.getActionMasked()==MotionEvent.ACTION_UP&&(box.getTranslationY()>box.getHeight()/4f||speed>dp(700)))cancel();
                        else if(activity.motionEnabled())spring(box,.8f,500,0).translationY(0).start();else box.setTranslationY(0);
                        break;
                }
                raw.recycle();return true;
            });
        }
    }
    final void dismissSheet(){
        Dialog d=activity.activeSheet;activity.activeSheet=null;if(d==null)return;
        // Dismiss listeners are posted; save pending edits now so a recreated activity reads them.
        if(d instanceof SheetDialog&&((SheetDialog)d).onClose!=null)((SheetDialog)d).onClose.run();
        if(d.isShowing())d.dismiss();
    }
    final Runnable dismissThen(Runnable r){return ()->{dismissSheet();r.run();};}
    /** Bottom sheet anchored above the navigation bar. Tall sheets get a fixed height so lists can scroll. */
    final Dialog sheet(String title,View content,boolean tall){
        dismissSheet();
        SheetDialog d=new SheetDialog();d.requestWindowFeature(Window.FEATURE_NO_TITLE);d.setTitle(title);
        LinearLayout box=vertical();box.setBackground(topRounded(card(),R_LG+4));box.setPadding(dp(20),dp(2),dp(20),dp(16));
        FrameLayout bar=new FrameLayout(activity);View handle=new View(activity);handle.setBackground(rounded(palette().stroke,2));
        FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(dp(36),dp(4),Gravity.TOP|Gravity.CENTER_HORIZONTAL);hp.topMargin=dp(8);bar.addView(handle,hp);
        bar.addView(iconButton(R.drawable.ic_close,Lang.t("Tutup"),secondary(),d::cancel),new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.END));box.addView(bar,lp(MATCH,48));
        boolean landscape=activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int height=tall?Math.round(activity.getResources().getDisplayMetrics().heightPixels*(landscape?.95f:.72f)):WRAP;
        box.addView(content,new LinearLayout.LayoutParams(MATCH,tall?0:WRAP,tall?1:0));
        d.setContentView(box);d.box=box;d.dragWith(bar);
        Window w=d.getWindow();
        if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setLayout(MATCH,height);w.setGravity(Gravity.BOTTOM);w.setDimAmount(.5f);
            w.setWindowAnimations(activity.motionEnabled()?R.style.DotSheetFade:0);float rate=activity.smoothRate();if(rate>0)activity.applyRefreshRate(w,rate);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
        d.setOnDismissListener(x->{activity.appIcons.releaseTileRequests(box);if(activity.activeSheet==d)activity.activeSheet=null;});
        activity.activeSheet=d;
        // Start on the first laid-out frame: the height is known and building the window cannot eat into the motion.
        if(activity.motionEnabled()){
            box.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){
                @Override public boolean onPreDraw(){
                    box.getViewTreeObserver().removeOnPreDrawListener(this);
                    box.setTranslationY(box.getHeight());
                    ViewPropertyAnimator in=box.animate().setStartDelay(0).translationY(0).setDuration(ms(320)).setInterpolator(new android.view.animation.PathInterpolator(.05f,.7f,.1f,1f)).withLayer();
                    activity.diagnostics.transition(TransitionStats.SHEET,in.getDuration(),d.getWindow());in.start();
                    return false;
                }
            });
        }
        d.show();return d;
    }
    final void sheetRow(LinearLayout body,int res,String label,Runnable action){
        LinearLayout row=horizontal();row.setPadding(dp(SPACE_XS),0,dp(SPACE_XS),0);row.addView(icon(res,secondary()),lp(22,22));
        TextView t=text(label,TEXT_ROW_TITLE,WHITE,false);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,WRAP,1);tp.leftMargin=dp(SPACE_L);row.addView(t,tp);
        row.setMinimumHeight(dp(52));row.setPadding(dp(SPACE_XS),dp(SPACE_S),dp(SPACE_XS),dp(SPACE_S));row.setContentDescription(label);press(row,R_SM,dismissThen(action));body.addView(row,lp(MATCH,WRAP));
    }
    final void quickAction(LinearLayout row,int res,String label,Runnable action){
        // 6 and 2 dp, off the step: the cells keep their height and the labels their width.
        LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER_HORIZONTAL);cell.setPadding(0,dp(6),0,dp(6));
        FrameLayout bubble=new FrameLayout(activity);bubble.setBackground(rounded(panel(),R_MD));bubble.addView(icon(res,primary()),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));cell.addView(bubble,lp(52,44));
        TextView t=text(label,TEXT_CAPTION,MUTE,false);t.setGravity(Gravity.CENTER);t.setMaxLines(2);t.setPadding(dp(2),dp(6),dp(2),0);cell.addView(t,lp(MATCH,WRAP));
        cell.setContentDescription(label);press(cell,R_MD,dismissThen(action));row.addView(cell,new LinearLayout.LayoutParams(0,WRAP,1));
    }
    final TextView text(String s,float size,int color,boolean bold){TextView v=new TextView(activity);v.setText(s);v.setTextSize(size);v.setTextColor(color==WHITE?primary():color==MUTE?secondary():color);v.setIncludeFontPadding(false);if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return v;}
    final void press(View v,Runnable click){press(v,R_MD,click);}
    final void press(View v,int radius,Runnable click){v.setClickable(true);v.setFocusable(true);v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x29FFFFFF),null,rounded(Color.WHITE,radius)));v.setOnClickListener(x->click.run());}
    final TextView pill(String s,int fg,int bg,Runnable click){
        // 18 dp sides, off the step: buttons keep their width.
        TextView v=text(s,TEXT_BUTTON,fg,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(18),dp(SPACE_M),dp(18),dp(SPACE_M));v.setBackground(rounded(bg,R_PILL));v.setMinHeight(dp(48));press(v,R_PILL,click);return v;
    }
    final void gap(LinearLayout l,int height){l.addView(new View(activity),lp(MATCH,height));}
    final void toast(String s){Toast.makeText(activity,s,Toast.LENGTH_SHORT).show();}
    /**
     * Puts the keyboard away through the focused text field; when focus already left it (a page switch, a rebuilt page)
     * while the keyboard still shows, through the window, so it cannot stay over the next screen. A dialog or sheet on top
     * has the window focus, and its keyboard is left alone.
     */
    final void hideKeyboard(){
        InputMethodManager imm=(InputMethodManager)activity.getSystemService(INPUT_METHOD_SERVICE);if(imm==null)return;
        View focus=activity.getCurrentFocus();
        if(focus!=null&&focus.onCheckIsTextEditor()){imm.hideSoftInputFromWindow(focus.getWindowToken(),0);return;}
        View host=activity.screenHost;
        if(host==null||android.os.Build.VERSION.SDK_INT<30||!host.hasWindowFocus())return;
        WindowInsets insets=host.getRootWindowInsets();
        if(insets==null||!insets.isVisible(WindowInsets.Type.ime()))return;
        if(!imm.hideSoftInputFromWindow(host.getWindowToken(),0)){WindowInsetsController controller=activity.getWindow().getInsetsController();if(controller!=null)controller.hide(WindowInsets.Type.ime());}
    }
    /** Hiasan Kosmik: planet folders, the glowing Dock edge, star marks, the constellation A–Z and the drawer lift-off. */
    final boolean cosmicDecor(){return activity.decor()==Decor.COSMIC;}
    /** Empty slots show a plus, or a small star with Kosmik decorations. The action is the same. */
    final ImageView emptySlotMark(){return cosmicDecor()?icon(R.drawable.ic_sparkle,accent()):icon(R.drawable.ic_plus,secondary());}
    final PlanetDrawable planet(boolean front,boolean ring){
        return new PlanetDrawable(DockLayout.opaqueBlend(accent(),panel(),55),DockLayout.opaqueBlend(accent(),surface(),12),ring?(accent()&0xFFFFFF)|0x99000000:0,front,Math.max(1,dp(1.2f)));
    }
    final int folderPlate(){return DockLayout.opaqueBlend(accent(),panel(),14);}
    final Switch toggle(String label,boolean checked,android.widget.CompoundButton.OnCheckedChangeListener listener){
        Switch sw=new Switch(activity);sw.setText(label);sw.setTextColor(primary());sw.setTextSize(TEXT_ROW_TITLE);sw.setMinHeight(dp(52));sw.setChecked(checked);sw.setSwitchPadding(dp(SPACE_M));
        int[][] states={new int[]{android.R.attr.state_checked},new int[]{}};
        sw.setThumbTintList(new ColorStateList(states,new int[]{accent(),secondary()}));
        sw.setTrackTintList(new ColorStateList(states,new int[]{DockLayout.opaqueBlend(accent(),card(),45),palette().stroke}));sw.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
        // The state above is set before the listener, so building or rebuilding a page never vibrates. A listener that refuses
        // the change sets the switch back from inside its own call; that nested change and the refused one stay silent.
        final boolean[] inside={false};
        sw.setOnCheckedChangeListener((b,on)->{
            if(inside[0]){listener.onCheckedChanged(b,on);return;}
            inside[0]=true;
            try{listener.onCheckedChanged(b,on);}finally{inside[0]=false;}
            // Feedback follows the new setting, so turning Getaran sentuh on is felt. A listener may have rebuilt the page.
            if(b.isChecked()==on)haptic(b.isAttachedToWindow()?b:activity.screenHost,on?Haptics.TOGGLE_ON:Haptics.TOGGLE_OFF);
        });
        return sw;
    }
    /**
     * Touch feedback for a Haptics event on v. Nothing when Getaran sentuh is off, v is null or the event has no constant on
     * this Android. Haptics.FLAGS skips the view's own flag, which longPress turns off, and keeps Android's touch-feedback
     * setting: FLAG_IGNORE_GLOBAL_SETTING is never passed.
     */
    final void haptic(View v,int event){
        if(v==null||!activity.haptics)return;
        int constant=Haptics.constant(event,android.os.Build.VERSION.SDK_INT);
        if(constant!=Haptics.NONE)v.performHapticFeedback(constant,Haptics.FLAGS);
    }
    /**
     * A Dot long press on v. The listener runs as setOnLongClickListener would run it, and a press it takes vibrates once,
     * through haptic(), so Getaran sentuh covers it; v's own haptic feedback is off, so View adds no LONG_PRESS of its own.
     */
    final void longPress(View v,View.OnLongClickListener listener){
        v.setHapticFeedbackEnabled(false);
        v.setOnLongClickListener(x->{boolean taken=listener.onLongClick(x);if(taken)longPressFeedback(x);return taken;});
    }
    /** The feedback of a taken long press: on v, or on screenHost when the press took v off the screen (a screen switch, a closed popup). */
    final void longPressFeedback(View v){haptic(v!=null&&v.isAttachedToWindow()?v:activity.screenHost,Haptics.LONG_PRESS);}
    /** A settings section: its title, then a card the rows go into. */
    final LinearLayout settingsCard(LinearLayout body,String section){
        if(section!=null&&!section.isEmpty()){TextView t=sectionTitle(section);t.setPadding(dp(SPACE_XS),0,0,0);body.addView(t);gap(body,SPACE_S);}
        LinearLayout group=vertical();group.setPadding(dp(SPACE_L),dp(SPACE_S),dp(SPACE_L),dp(SPACE_M));group.setBackground(rounded(card(),R_LG));body.addView(group,lp(MATCH,WRAP));gap(body,SPACE_XL);return group;
    }
    final void settingRow(LinearLayout container,String title,String subtitle,Runnable action){
        LinearLayout row=horizontal();row.setPadding(0,dp(SPACE_M),0,dp(SPACE_M));row.setMinimumHeight(dp(56));LinearLayout words=vertical();words.addView(text(title,TEXT_ROW_TITLE,WHITE,false));gap(words,SPACE_XS);TextView small=text(subtitle,TEXT_BODY,MUTE,false);small.setMaxLines(2);words.addView(small);LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,WRAP,1);wp.rightMargin=dp(SPACE_S);row.addView(words,wp);row.addView(icon(R.drawable.ic_chevron_right,secondary()),lp(20,20));row.setContentDescription(title+". "+subtitle);press(row,R_SM,action);container.addView(row,lp(MATCH,WRAP));
    }
    final SeekBar slider(String description,int max,int value,java.util.function.IntConsumer onMove,java.util.function.IntConsumer onDone){
        SeekBar bar=new SeekBar(activity);bar.setMax(max);bar.setProgress(value);bar.setContentDescription(description);bar.setMinimumHeight(dp(48));
        bar.setProgressTintList(ColorStateList.valueOf(accent()));bar.setThumbTintList(ColorStateList.valueOf(accent()));bar.setProgressBackgroundTintList(ColorStateList.valueOf(palette().stroke));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            boolean tracking;
            @Override public void onProgressChanged(SeekBar b,int progress,boolean fromUser){onMove.accept(progress);if(fromUser&&!tracking)onDone.accept(progress);}
            @Override public void onStartTrackingTouch(SeekBar b){tracking=true;}
            @Override public void onStopTrackingTouch(SeekBar b){tracking=false;onDone.accept(b.getProgress());}
        });
        return bar;
    }
}
