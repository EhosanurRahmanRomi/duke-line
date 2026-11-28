package dev.dukeline;

import android.graphics.Bitmap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import java.nio.ByteBuffer;

/** All image and landmark processing runs on the capture thread. The UI owns the deadline. */
final class TrackingSession implements AutoCloseable,ImageReader.OnImageAvailableListener {
    enum Status { WAITING, NO_LANDMARKS, FINDING_FIELD, OUTSIDE, TRACKING, LOST }
    interface Listener { void update(Field.Route route); void failed(); }
    private final Handler thread;
    private final int width,height;
    private final int trackingInterval;
    private final Listener listener;
    private final SceneTracker.Memory memory;
    private final ImageReader reader;
    private SceneTracker tracker;
    private Mat gray;
    private Bitmap snapshot;
    private int[] argb;
    private volatile boolean closed;
    private Pose pose;
    private Field referenceField;
    private Field.Route referenceRoute;
    private float targetX,targetY,anchorX,anchorY;
    private boolean selected,anchored,recognized;
    private long processed,lastFit;
    private boolean published;
    private volatile Status status=Status.WAITING;
    private int frames,matchedFrames;
    private boolean everPublished;
    Status status(){return status;}
    TrackingSession(int width,int height,int trackingInterval,Handler thread,SceneTracker.Memory memory,Listener listener){
        this.width=width;this.height=height;this.thread=thread;this.memory=memory;this.listener=listener;
        this.trackingInterval=trackingInterval;
        reader=ImageReader.newInstance(width,height,android.graphics.PixelFormat.RGBA_8888,3);
        reader.setOnImageAvailableListener(this,thread);
    }
    android.view.Surface surface(){return reader.getSurface();}
    void select(float relativeX,float relativeY){
        thread.post(()->{
            if(closed)return;
            selected=true;targetX=relativeX*width;targetY=relativeY*height;
            // Use the last image seen while the picker owned touches. The user may pan immediately afterward.
            if(snapshot!=null && pose!=null){anchorTarget();solveRoute();publish();}
        });
    }
    private void anchorTarget(){
        if(anchored)return;
        Pose inverse=pose.inverse();anchorX=inverse.x(targetX);anchorY=inverse.y(targetY);anchored=true;
    }
    @Override public void onImageAvailable(ImageReader source){
        if(closed)return;
        try(Image image=source.acquireLatestImage()){
            long now=SystemClock.elapsedRealtime();
            if(image==null || now-processed<(selected?trackingInterval:90))return;
            processed=now;frames++;
            if(tracker==null){tracker=new SceneTracker(width,height);gray=new Mat();}
            Image.Plane plane=image.getPlanes()[0];
            ByteBuffer bytes=plane.getBuffer();
            Mat rgba=new Mat(height,width,CvType.CV_8UC4,bytes,plane.getRowStride());
            try{Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY);}finally{rgba.release();}
            pose=tracker.update(gray,now);
            if(pose==null){status=everPublished?Status.LOST:Status.NO_LANDMARKS;publish();return;}
            matchedFrames++;
            if(!recognized){referenceField=tracker.recognize(memory,now);recognized=true;}
            if(selected)anchorTarget();
            boolean fit=referenceField==null && (lastFit==0 || now-lastFit>=450);
            boolean needImage=fit || !selected || referenceRoute==null;
            if(needImage)copyImage(plane);
            if(fit){
                lastFit=now;
                Field f=Planner.analyze(snapshot);
                if(f!=null)referenceField=pose.inverse().apply(f);
                else status=Status.FINDING_FIELD;
            }
            if(selected){solveRoute();publish();}
        }catch(RuntimeException|LinkageError e){
            if(!closed){Log.w("DukeLine","Vision session stopped",e);listener.failed();}
        }
    }
    private void copyImage(Image.Plane p){
        if(argb==null){argb=new int[width*height];snapshot=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);}
        ByteBuffer data=p.getBuffer().order(java.nio.ByteOrder.nativeOrder());
        java.nio.IntBuffer words=data.asIntBuffer();int stride=p.getRowStride()/4;
        for(int y=0;y<height;y++){words.position(y*stride);words.get(argb,y*width,width);}
        for(int i=0;i<argb.length;i++){int rgba=argb[i];argb[i]=(rgba&0xff00ff00)|((rgba&255)<<16)|((rgba>>16)&255);}
        snapshot.setPixels(argb,0,width,0,0,width,height);
    }
    private void solveRoute(){
        if(!anchored || referenceField==null || referenceRoute!=null)return;
        Field current=pose.apply(referenceField);
        float x=pose.x(anchorX),y=pose.y(anchorY);
        Field.Route r=Planner.choose(snapshot,current,x,y);
        if(r!=null)referenceRoute=pose.inverse().apply(r);
        else{status=Status.OUTSIDE;referenceField=null;}
    }
    private void publish(){
        if(!selected)return;
        if(pose==null || referenceRoute==null){
            if(published){listener.update(null);published=false;}
        }else{
            status=Status.TRACKING;
            if(!everPublished)Log.i("DukeLine","Route available after "+frames+" analyzed frames");
            everPublished=true;listener.update(pose.apply(referenceRoute));published=true;
        }
    }
    @Override public void close(){
        closed=true;
        thread.post(()->{
            Log.i("DukeLine","Scan ended: frames="+frames+", matched="+matchedFrames+", route="+everPublished+", status="+status);
            reader.setOnImageAvailableListener(null,null);reader.close();
            if(tracker!=null){tracker.remember(memory,referenceField,SystemClock.elapsedRealtime());tracker.close();}
            if(gray!=null)gray.release();
            if(snapshot!=null)snapshot.recycle();argb=null;snapshot=null;
        });
    }
}
