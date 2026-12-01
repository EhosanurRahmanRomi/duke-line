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
    interface Listener { void update(Field.Drops markers); void failed(); }
    private final Handler thread;
    private final int width,height;
    private final int trackingInterval;
    private final Listener listener;
    private final SceneTracker.Memory memory;
    private final ImageReader reader;
    private SceneTracker tracker;
    private Mat gray,summary,previousSummary,difference;
    private Bitmap snapshot;
    private Pose snapshotPose;
    private int[] argb;
    private volatile boolean closed;
    private Pose pose;
    private Field referenceField,calibration;
    private Field.Drops referenceDrops;
    private float targetX,targetY,anchorX,anchorY;
    private boolean selected,anchored,recognized;
    private long processed,lastFit,lastCopy,lastTrack;
    private boolean published;
    private volatile Status status=Status.WAITING;
    private int frames,matchedFrames,featurePasses;
    private boolean everPublished;
    Status status(){return status;}
    TrackingSession(int width,int height,int trackingInterval,Handler thread,SceneTracker.Memory memory,Listener listener){
        this.width=width;this.height=height;this.thread=thread;this.memory=memory;this.listener=listener;
        this.trackingInterval=trackingInterval;
        reader=ImageReader.newInstance(width,height,android.graphics.PixelFormat.RGBA_8888,3);
        reader.setOnImageAvailableListener(this,thread);
    }
    android.view.Surface surface(){return reader.getSurface();}
    void calibrate(float lx,float ly,float rx,float ry){
        thread.post(()->{
            if(closed)return;
            calibration=Field.fromCorners(lx*width,ly*height,rx*width,ry*height);
            applyCalibration();
        });
    }
    private void applyCalibration(){
        if(calibration!=null && snapshotPose!=null){
            referenceField=snapshotPose.inverse().apply(calibration);
            calibration=null;
        }
    }
    void select(float relativeX,float relativeY){
        thread.post(()->{
            if(closed)return;
            selected=true;targetX=relativeX*width;targetY=relativeY*height;
            // Use the last image seen while the picker owned touches. The user may pan immediately afterward.
            if(snapshot!=null && pose!=null){anchorTarget(snapshotPose);solveDrops();publish();}
        });
    }
    private void anchorTarget(Pose atTap){
        if(anchored)return;
        Pose inverse=atTap.inverse();anchorX=inverse.x(targetX);anchorY=inverse.y(targetY);anchored=true;
    }
    @Override public void onImageAvailable(ImageReader source){
        if(closed)return;
        try(Image image=source.acquireLatestImage()){
            long now=SystemClock.elapsedRealtime();
            if(image==null || now-processed<(selected?trackingInterval:90))return;
            processed=now;frames++;
            if(tracker==null){
                tracker=new SceneTracker(width,height);gray=new Mat();
                summary=new Mat();previousSummary=new Mat();difference=new Mat();
            }
            Image.Plane plane=image.getPlanes()[0];
            ByteBuffer bytes=plane.getBuffer();
            Mat rgba=new Mat(height,width,CvType.CV_8UC4,bytes,plane.getRowStride());
            try{Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY);}finally{rgba.release();}
            if(cameraChanged(now)){pose=tracker.update(gray,now);lastTrack=now;featurePasses++;}
            if(pose==null){status=everPublished?Status.LOST:Status.NO_LANDMARKS;publish();return;}
            matchedFrames++;
            if(!recognized){referenceField=tracker.recognize(memory,now);recognized=true;}
            if(selected)anchorTarget(pose);
            boolean fit=referenceField==null && (lastFit==0 || now-lastFit>=680);
            boolean needImage=snapshot==null || fit || (now-lastCopy>=180 && (!selected || referenceDrops==null));
            if(needImage){copyImage(plane);snapshotPose=pose;lastCopy=now;}
            applyCalibration();
            if(fit && referenceField==null){
                lastFit=now;
                Field f=Planner.analyze(snapshot);
                if(f!=null)referenceField=pose.inverse().apply(f);
                else status=Status.FINDING_FIELD;
            }
            if(selected){solveDrops();publish();}
        }catch(RuntimeException|LinkageError e){
            if(!closed){Log.w("DukeLine","Vision session stopped",e);listener.failed();}
        }
    }
    private boolean cameraChanged(long now){
        Mat area=gray.submat(height/6,height*3/4,width/7,width*6/7);
        Imgproc.resize(area,summary,new Size(40,20),0,0,Imgproc.INTER_AREA);
        area.release();
        if(pose!=null && now-lastTrack<320 && !previousSummary.empty()){
            Core.absdiff(summary,previousSummary,difference);
            if(Core.mean(difference).val[0]<.75)return false;
        }
        summary.copyTo(previousSummary);
        return true;
    }
    private void copyImage(Image.Plane p){
        if(argb==null){argb=new int[width*height];snapshot=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);}
        ByteBuffer data=p.getBuffer().order(java.nio.ByteOrder.nativeOrder());
        java.nio.IntBuffer words=data.asIntBuffer();int stride=p.getRowStride()/4;
        for(int y=0;y<height;y++){words.position(y*stride);words.get(argb,y*width,width);}
        for(int i=0;i<argb.length;i++){int rgba=argb[i];argb[i]=(rgba&0xff00ff00)|((rgba&255)<<16)|((rgba>>16)&255);}
        snapshot.setPixels(argb,0,width,0,0,width,height);
    }
    private void solveDrops(){
        if(!anchored || referenceField==null || referenceDrops!=null || snapshotPose==null)return;
        Field current=snapshotPose.apply(referenceField);
        Field.Drops drops=Approach.drops(snapshot,current,snapshotPose.x(anchorX),snapshotPose.y(anchorY));
        if(drops!=null)referenceDrops=snapshotPose.inverse().apply(drops);
        else status=Status.OUTSIDE;
    }
    private void publish(){
        if(!selected)return;
        if(pose==null || referenceDrops==null){
            if(published){listener.update(null);published=false;}
        }else{
            status=Status.TRACKING;
            if(!everPublished)Log.i("DukeLine","Both drop positions available after "+frames+" analyzed frames");
            everPublished=true;listener.update(pose.apply(referenceDrops));published=true;
        }
    }
    @Override public void close(){
        closed=true;
        thread.post(()->{
            Log.i("DukeLine","Scan ended: frames="+frames+", feature passes="+featurePasses+
                ", matched="+matchedFrames+", markers="+everPublished+", status="+status);
            reader.setOnImageAvailableListener(null,null);reader.close();
            if(tracker!=null){tracker.remember(memory,referenceField,SystemClock.elapsedRealtime());tracker.close();}
            if(gray!=null){gray.release();summary.release();previousSummary.release();difference.release();}
            if(snapshot!=null)snapshot.recycle();argb=null;snapshot=null;
        });
    }
}
