package dev.dukeline;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public final class MainActivity extends Activity {
    private static final int DRAW=41, CAPTURE=42;
    private boolean practice=false, waitingOverlay=false;
    private TextView state;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);waitingOverlay=b!=null && b.getBoolean("waitingOverlay");home();
        if("practice".equals(getIntent().getAction()))practice();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("waitingOverlay",waitingOverlay);}
    private int dp(float n){return Palette.dp(this,n);}
    private void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    private void line(LinearLayout col,View v,int margin,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));lp.topMargin=dp(margin);col.addView(v,lp);
    }
    private void home() {
        practice=false;
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(Palette.INK);
        LinearLayout outer=new LinearLayout(this);outer.setGravity(Gravity.CENTER);scroll.addView(outer);
        outer.setOnApplyWindowInsetsListener((v,in)->{v.setPadding(0,in.getSystemWindowInsetTop(),0,in.getSystemWindowInsetBottom());return in;});
        boolean wide=getResources().getConfiguration().screenWidthDp>getResources().getConfiguration().screenHeightDp;
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);pad(layout,wide?18:22,wide?10:22);
        int width=Math.min(getResources().getDisplayMetrics().widthPixels,dp(wide?900:530));
        outer.addView(layout,new LinearLayout.LayoutParams(width,-2));
        LinearLayout intro=new LinearLayout(this);intro.setOrientation(LinearLayout.VERTICAL);
        LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.VERTICAL);
        if(wide){
            layout.addView(intro,new LinearLayout.LayoutParams(0,-2,.95f));
            LinearLayout.LayoutParams side=new LinearLayout.LayoutParams(0,-2,1.05f);side.leftMargin=dp(24);layout.addView(actions,side);
        }else{layout.addView(intro,new LinearLayout.LayoutParams(-1,-2));layout.addView(actions,new LinearLayout.LayoutParams(-1,-2));}
        LinearLayout col=intro;
        TextView name=Palette.text(this,"Duke Line",36,Palette.PAPER,true);line(col,name,0,-2);
        line(col,Palette.text(this,"Dragon Duke  /  Rocket Backpack",15,Palette.MUTED,false),3,-2);
        BoardView hero=new BoardView(this);hero.picture=BoardView.practice();
        hero.field=new Field(480,248,308,220);hero.route=hero.field.aim(575,215,false);
        hero.setBackground(Palette.box(this,0xff182b26,Palette.BORDER,18));hero.setClipToOutline(true);
        line(col,hero,wide?10:20,wide?120:148);
        col=actions;
        line(col,Palette.text(this,"Plan a drop",22,Palette.PAPER,true),wide?0:20,-2);
        line(col,Palette.text(this,"Tap the circle, then your target’s ground tile. The small ring marks the suggested drop. You can pan, zoom and deploy while the guide follows the village.",15,Palette.MUTED,false),6,-2);
        state=Palette.text(this,"",14,Palette.AMBER,false);line(col,state,0,-2);state.setVisibility(View.GONE);
        line(col,Palette.button(this,OverlayService.running?"Return to game":"Enable floating circle",true,()->{
            if(OverlayService.running)openGame();else startSetup();
        }),8,49);
        line(col,Palette.button(this,"Try a practice target",false,this::practice),8,46);
        line(col,Palette.button(this,"Guide settings",false,()->startActivity(new Intent(this,SettingsActivity.class))),8,44);
        if(OverlayService.running)line(col,Palette.button(this,"Stop overlay",false,()->{
            stopService(new Intent(this,OverlayService.class));feedback("Overlay stopped.");getWindow().getDecorView().postDelayed(this::home,300);
        }),8,44);
        int duration=GuidePreferences.read(this).duration;
        line(col,Palette.text(this,"The guide clears after "+duration+" seconds. Start with the village in view. Activate the Backpack before the Duke moves.",13,Palette.MUTED,false),12,-2);
        setContentView(scroll);
    }
    private void feedback(String message){state.setText(message);state.setVisibility(View.VISIBLE);}
    private void startSetup(){
        if(!Settings.canDrawOverlays(this)){
            waitingOverlay=true;
            startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())),DRAW);
        } else consent();
    }
    private void consent(){
        MediaProjectionManager m=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
        Intent ask=Build.VERSION.SDK_INT>=34?m.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()):m.createScreenCaptureIntent();
        startActivityForResult(ask,CAPTURE);
    }
    @Override protected void onActivityResult(int request,int code,Intent data) {
        super.onActivityResult(request,code,data);
        if(request==DRAW && waitingOverlay){
            waitingOverlay=false;if(Settings.canDrawOverlays(this))consent();else feedback("Allow “Display over other apps” to show the circle.");
        } else if(request==CAPTURE){
            if(code!=RESULT_OK || data==null){feedback("Screen capture permission is needed for a live scan.");return;}
            Intent service=new Intent(this,OverlayService.class).putExtra("consent",data).putExtra("code",code);
            startForegroundService(service);openGame();
        }
    }
    private void openGame() {
        Intent clash=getPackageManager().getLaunchIntentForPackage("com.supercell.clashofclans");
        if(clash!=null)startActivity(clash);else moveTaskToBack(true);
    }
    private void practice(){
        practice=true;Bitmap pic=BoardView.practice();Field f=new Field(480,248,308,220);
        FrameLayout root=new FrameLayout(this);
        Planner plan=new Planner(this,pic,f,new Planner.Host(){
            public void close(){home();}
            public void showRoute(Field field,Field.Route route,boolean rev){
                BoardView view=new BoardView(MainActivity.this);view.picture=pic;view.field=field;view.route=route;
                root.removeAllViews();root.addView(view,new FrameLayout.LayoutParams(-1,-1));
                LinearLayout actions=new LinearLayout(MainActivity.this);actions.setGravity(Gravity.CENTER);
                view.postDelayed(()->{view.route=null;view.invalidate();},1000L*view.preferences.duration);
                actions.addView(Palette.button(MainActivity.this,"New target",true,()->practice()));
                actions.addView(Palette.button(MainActivity.this,"Close",false,()->home()));
                root.addView(actions,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM));
            }
        });
        root.addView(plan);root.setBackgroundColor(Palette.INK);
        root.setOnApplyWindowInsetsListener((v,in)->{v.setPadding(0,in.getSystemWindowInsetTop(),0,in.getSystemWindowInsetBottom());return in;});
        setContentView(root);
    }
    @Override public void onBackPressed(){if(practice)home();else super.onBackPressed();}
    @Override protected void onRestart(){super.onRestart();if(!practice && !waitingOverlay)home();}
}
