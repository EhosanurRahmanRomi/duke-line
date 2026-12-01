package dev.dukeline;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.hardware.display.*;
import android.hardware.input.InputManager;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.provider.Settings;
import android.util.*;
import android.view.*;
import android.widget.*;
import org.opencv.core.Core;

public final class OverlayService extends Service {
    static volatile boolean running;
    private static OverlayService active;
    private boolean hidingControls;
    private GuidePreferences scanPreferences;
    private final Handler main=new Handler(Looper.getMainLooper());
    private HandlerThread visionThread;
    private Handler vision;
    private TrackingSession session;
    private final SceneTracker.Memory memory=new SceneTracker.Memory();
    private boolean picking,dying;
    private long deadline;
    private Runnable expiry;
    private Runnable statusCheck;
    private int frameW,frameH;
    private WindowManager wm;
    private MediaProjection projection;
    private VirtualDisplay display;
    private int ticket,screenW,screenH,bx,by;
    private View bubble,menu,layer;
    private FrameLayout pendingGuard;
    private float earlyX=Float.NaN,earlyY;
    private int cornerStep;
    private float leftX,leftY;
    private TextView pickHint;
    private static final int WRAP=WindowManager.LayoutParams.WRAP_CONTENT,FULL=WindowManager.LayoutParams.MATCH_PARENT;
    private static final int BASE=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){super.onCreate();active=this;wm=(WindowManager)getSystemService(WINDOW_SERVICE);bx=dp(10);by=dp(75);
        visionThread=new HandlerThread("Duke Line vision");visionThread.start();vision=new Handler(visionThread.getLooper());}
    static void settingsVisible(boolean visible){
        OverlayService service=active;
        if(service==null)return;
        service.hidingControls=visible;
        if(visible){
            service.dropGuard();service.remove(service.bubble);service.bubble=null;
            service.remove(service.menu);service.menu=null;
        }else if(running && service.session==null)service.showBubble();
    }
    private int dp(float n){return Palette.dp(this,n);}
    private void say(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null || "stop".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        if(running)return START_NOT_STICKY;
        try {
            NotificationManager mgr=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            mgr.createNotificationChannel(new NotificationChannel("overlay","Floating circle",NotificationManager.IMPORTANCE_LOW));
            PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,OverlayService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n=new Notification.Builder(this,"overlay").setSmallIcon(R.drawable.mark).setContentTitle("Duke Line is ready")
                .setContentText("Tap the circle to scan a village.").setOngoing(true).addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build();
            if(Build.VERSION.SDK_INT>=29)startForeground(1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(1,n);
            MediaProjectionManager pm=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
            Intent consent=intent.getParcelableExtra("consent");
            projection=pm.getMediaProjection(intent.getIntExtra("code",0),consent);
            if(projection==null || !Settings.canDrawOverlays(this))throw new IllegalStateException();
            projection.registerCallback(new MediaProjection.Callback(){
                @Override public void onStop(){if(!dying)stopSelf();}
            },main);
            System.loadLibrary("opencv_java4");Core.setNumThreads(2);
            dimensions();running=true;showBubble();
        }catch(RuntimeException|LinkageError e){Log.e("DukeLine","Could not start overlay",e);say("Open Duke Line to allow the overlay and screen capture.");stopSelf();}
        return START_NOT_STICKY;
    }
    private void dimensions(){
        DisplayMetrics m=new DisplayMetrics();wm.getDefaultDisplay().getRealMetrics(m);screenW=m.widthPixels;screenH=m.heightPixels;
    }
    private WindowManager.LayoutParams params(int w,int h,int flags) {
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(w,h,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,BASE|flags,PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.LEFT;
        if(Build.VERSION.SDK_INT>=28)lp.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        if(Build.VERSION.SDK_INT>=30)lp.setFitInsetsTypes(0);
        return lp;
    }
    private void remove(View v){if(v!=null && v.isAttachedToWindow())wm.removeViewImmediate(v);}
    private void showBubble(){
        remove(bubble);remove(menu);menu=null;
        if(hidingControls){bubble=null;return;}
        ImageView dot=new ImageView(this);dot.setImageResource(R.drawable.mark);
        dot.setContentDescription("Choose a target");dot.setElevation(dp(3));
        int size=dp(GuidePreferences.read(this).bubble);bx=Math.max(0,Math.min(bx,screenW-size));by=Math.max(0,Math.min(by,screenH-size));
        WindowManager.LayoutParams lp=params(size,size,0);lp.x=bx;lp.y=by;
        dot.setOnClickListener(v->scan());
        dot.setOnLongClickListener(v->{showMenu();return true;});
        dot.setOnTouchListener(new View.OnTouchListener(){
            float x,y;int ox,oy;boolean dragged,held;
            Runnable hold=()->{held=true;dropGuard();dot.performLongClick();};
            public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        x=e.getRawX();y=e.getRawY();ox=bx;oy=by;dragged=false;held=false;
                        if(screenW>screenH && pendingGuard==null)pendingGuard=newGuard();
                        main.postDelayed(hold,440);return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx=e.getRawX()-x,dy=e.getRawY()-y;
                        if(!held && (dragged || Math.hypot(dx,dy)>dp(6))){
                            dragged=true;dropGuard();main.removeCallbacks(hold);bx=Math.max(0,Math.min(screenW-size,ox+(int)dx));
                            by=Math.max(0,Math.min(screenH-size,oy+(int)dy));lp.x=bx;lp.y=by;if(dot.isAttachedToWindow())wm.updateViewLayout(dot,lp);
                        }return true;
                    case MotionEvent.ACTION_UP: main.removeCallbacks(hold);if(!held&&!dragged)dot.performClick();return true;
                    case MotionEvent.ACTION_CANCEL: main.removeCallbacks(hold);dropGuard();return true;
                }
                return false;
            }
        });
        bubble=dot;wm.addView(dot,lp);
    }
    private void showMenu(){
        remove(menu);remove(bubble);bubble=null;
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);row.setBackground(Palette.box(this,Palette.INK,Palette.BORDER,12));
        row.addView(Palette.button(this,"Start",true,this::scan));
        row.addView(Palette.button(this,"Set corners",false,()->scan(true)));
        row.addView(Palette.button(this,"Settings",false,()->startActivity(
            new Intent(this,SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))));
        row.addView(Palette.button(this,"Stop",false,this::stopSelf));
        row.addView(Palette.button(this,"×",false,this::showBubble));row.measure(0,0);
        WindowManager.LayoutParams lp=params(WRAP,WRAP,0);lp.x=Math.max(0,Math.min(bx,screenW-row.getMeasuredWidth()));
        lp.y=Math.max(0,Math.min(by,screenH-row.getMeasuredHeight()));menu=row;wm.addView(row,lp);
    }
    private void dropGuard(){remove(pendingGuard);pendingGuard=null;}
    private FrameLayout newGuard(){
        FrameLayout guard=new FrameLayout(this);
        earlyX=Float.NaN;
        guard.setOnTouchListener((v,e)->{
            if(e.getActionMasked()==MotionEvent.ACTION_UP){
                if(picking)accept(e.getRawX(),e.getRawY());
                else{earlyX=e.getRawX();earlyY=e.getRawY();}
            }
            return true;
        });
        wm.addView(guard,params(FULL,FULL,WindowManager.LayoutParams.FLAG_FULLSCREEN));return guard;
    }
    private void scan(){scan(false);}
    private void scan(boolean calibrate){
        if(session!=null)return;
        dimensions();
        if(screenW<=screenH){dropGuard();say("Open the village in landscape.");showBubble();return;}
        FrameLayout guard=pendingGuard!=null?pendingGuard:newGuard();pendingGuard=null;
        remove(bubble);bubble=null;remove(menu);menu=null;layer=guard;
        picking=true;cornerStep=calibrate?1:0;int id=++ticket;
        LinearLayout hint=new LinearLayout(this);hint.setGravity(Gravity.CENTER_VERTICAL);
        hint.setPadding(dp(8),0,0,0);hint.setBackground(Palette.box(this,0xdc14241b,0,12));
        pickHint=Palette.text(this,calibrate?"Tap the 9 o’clock ground corner":"Tap your target",13,Palette.PAPER,true);
        hint.addView(pickHint);
        TextView close=Palette.button(this,"×",false,this::idle);close.setContentDescription("Cancel target selection");hint.addView(close);
        FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(WRAP,WRAP,Gravity.TOP|Gravity.LEFT);hp.leftMargin=dp(12);hp.topMargin=dp(4);
        guard.addView(hint,hp);
        scanPreferences=GuidePreferences.read(this);
        frameW=Math.min(screenW,scanPreferences.quality.frameWidth);frameH=Math.max(1,Math.round(screenH*frameW/(float)screenW));
        try{
            session=new TrackingSession(frameW,frameH,scanPreferences.quality.intervalMs,vision,memory,new TrackingSession.Listener(){
                public void update(Field.Drops drops){
                    main.post(()->{
                        if(id!=ticket || !(layer instanceof GuideView) || SystemClock.uptimeMillis()>=deadline)return;
                        GuideView v=(GuideView)layer;v.drops=drops;v.invalidate();
                    });
                }
                public void failed(){main.post(()->{if(ticket==id){say("Screen capture stopped. Open Duke Line to try again.");idle();}});}
            });
            int density=getResources().getDisplayMetrics().densityDpi;
            if(display==null)display=projection.createVirtualDisplay("Duke Line village",frameW,frameH,density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,session.surface(),null,main);
            else{display.resize(frameW,frameH,density);display.setSurface(session.surface());}
            if(!Float.isNaN(earlyX))accept(earlyX,earlyY);
        }catch(RuntimeException e){Log.w("DukeLine","Capture failed",e);say("Open Duke Line to renew screen capture.");stopSelf();}
    }
    private void accept(float rawX,float rawY){
        if(!picking || session==null)return;
        if(cornerStep==1){
            leftX=rawX;leftY=rawY;cornerStep=2;pickHint.setText("Tap the 3 o’clock ground corner");return;
        }
        if(cornerStep==2){
            Field known=Field.calibrated(leftX,leftY,rawX,rawY,screenW);
            if(known==null){cornerStep=1;pickHint.setText("Corners must align. Tap 9 o’clock again");return;}
            session.calibrate(leftX/screenW,leftY/screenH,rawX/screenW,rawY/screenH);
            cornerStep=0;pickHint.setText("Tap your target");return;
        }
        picking=false;
        long selectedAt=SystemClock.uptimeMillis();deadline=selectedAt+1000L*scanPreferences.duration;
        remove(layer);
        GuideView guide=new GuideView(this,screenW,screenH,frameW,frameH,scanPreferences);layer=guide;
        WindowManager.LayoutParams lp=params(FULL,FULL,WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_FULLSCREEN);
        lp.alpha=.78f;
        if(Build.VERSION.SDK_INT>=31)lp.alpha=Math.min(lp.alpha,getSystemService(InputManager.class).getMaximumObscuringOpacityForTouch());
        wm.addView(guide,lp);
        guide.acknowledge(rawX,rawY);
        session.select(rawX/screenW,rawY/screenH);
        int id=ticket;
        main.postDelayed(()->{if(ticket==id)guide.endAcknowledgement();},500);
        statusCheck=new Runnable(){public void run(){
            if(ticket!=id || session==null)return;
            String message=null;
            if(guide.drops==null)switch(session.status()){
                case WAITING: message="Waiting for a screen image";break;
                case OUTSIDE: message="Target outside the detected village";break;
                case NO_LANDMARKS: message="Show the village to locate your target";break;
                case LOST: message="Finding the village again…";break;
                default: message="Show both corners, or hold the circle to set them";break;
            }
            guide.setMessage(message);main.postDelayed(this,500);
        }};
        main.postDelayed(statusCheck,900);
        expiry=()->{if(id==ticket){idle();Log.i("DukeLine","Guide cleared after "+(SystemClock.uptimeMillis()-selectedAt)+" ms");}};
        main.postAtTime(expiry,deadline);
        Log.i("DukeLine","Target accepted; touch-through active");
    }
    private void endSession(){
        ++ticket;picking=false;cornerStep=0;pickHint=null;
        if(expiry!=null){main.removeCallbacks(expiry);expiry=null;}
        if(statusCheck!=null){main.removeCallbacks(statusCheck);statusCheck=null;}
        if(display!=null)try{display.setSurface(null);}catch(RuntimeException ignored){}
        if(session!=null){session.close();session=null;}
        dropGuard();remove(layer);layer=null;
    }
    private void idle(){endSession();if(!dying)showBubble();}
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);if(!running || dying)return;
        int w=screenW,h=screenH;dimensions();if(w!=screenW || h!=screenH)idle();
    }
    @Override public void onDestroy(){
        dying=true;running=false;if(active==this)active=null;main.removeCallbacksAndMessages(null);endSession();
        if(display!=null)display.release();if(projection!=null)projection.stop();
        remove(menu);remove(bubble);vision.post(memory::close);visionThread.quitSafely();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
}
