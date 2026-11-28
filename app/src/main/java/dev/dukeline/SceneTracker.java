package dev.dukeline;

import org.opencv.core.*;
import org.opencv.features2d.BFMatcher;
import org.opencv.features2d.ORB;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;

/** Matches village landmarks. Screen-fixed controls are excluded from both sides of a match. */
final class SceneTracker implements AutoCloseable {
    private final ORB detector=ORB.create(640,1.19f,9,13,0,2,ORB.HARRIS_SCORE,25,12);
    private final BFMatcher matcher=BFMatcher.create(Core.NORM_HAMMING,true);
    private final Mat mask;
    private final int width,height;
    private final ArrayList<Keyframe> anchors=new ArrayList<>();
    /** Short-lived landmarks for automatically recognizing a previously seen camera view. */
    static final class Memory implements AutoCloseable {
        private final ArrayList<Keyframe> keys=new ArrayList<>();
        private final ArrayList<Field> fields=new ArrayList<>();
        private long saved;
        @Override public void close(){for(Keyframe k:keys)k.close();keys.clear();fields.clear();}
    }
    private int active;
    private long lastAnchor;
    private int frames;
    SceneTracker(int width,int height){
        this.width=width;this.height=height;
        mask=Mat.zeros(height,width,CvType.CV_8UC1);
        // The upper and lower HUD and the side buttons do not move with the village.
        Mat center=mask.submat((int)(height*.13),(int)(height*.79),(int)(width*.11),(int)(width*.89));
        center.setTo(Scalar.all(255));center.release();
    }
    private static final class Keyframe {
        final KeyPoint[] points;
        final Mat descriptors;
        Pose pose;
        Keyframe(KeyPoint[] points,Mat descriptors){this.points=points;this.descriptors=descriptors;}
        void close(){descriptors.release();}
    }
    private Keyframe extract(Mat gray){
        Mat descriptors=new Mat();MatOfKeyPoint points=new MatOfKeyPoint();
        detector.detectAndCompute(gray,mask,points,descriptors);
        Keyframe key=new Keyframe(points.toArray(),descriptors);points.release();return key;
    }
    Pose update(Mat gray,long now){
        Keyframe current=extract(gray);
        if(current.points.length<22){current.close();return null;}
        if(anchors.isEmpty()){
            current.pose=Pose.IDENTITY;anchors.add(current);lastAnchor=now;return current.pose;
        }
        // Keep the first view for absolute relocalization. Other views allow a long pan
        // or pinch to continue even when the original landmarks have left the screen.
        int first=(++frames%12==0)?0:active;
        int matched=first;
        Pose relative=match(anchors.get(first),current);
        if(relative==null){
            for(int i=anchors.size()-1;i>=0;i--){
                if(i==first)continue;
                relative=match(anchors.get(i),current);
                if(relative!=null){matched=i;break;}
            }
        }
        if(relative==null){current.close();return null;}
        active=matched;Pose pose=relative.after(anchors.get(matched).pose);
        float movement=(float)Math.hypot(relative.x(width*.5f)-width*.5f,relative.y(height*.5f)-height*.5f);
        if(now-lastAnchor>180 && (movement>width*.12f || relative.scale<.81f || relative.scale>1.24f)){
            if(anchors.size()==5)anchors.remove(1).close();
            current.pose=pose;anchors.add(current);active=anchors.size()-1;lastAnchor=now;
        }else current.close();
        return pose;
    }
    private Pose match(Keyframe ref,Keyframe next){
        return match(ref,next,false);
    }
    private Pose match(Keyframe ref,Keyframe next,boolean recognize){
        MatOfDMatch matches=new MatOfDMatch();matcher.match(ref.descriptors,next.descriptors,matches);
        DMatch[] pairs=matches.toArray();matches.release();
        Arrays.sort(pairs,Comparator.comparingDouble(m->m.distance));
        int n=0;
        while(n<pairs.length && n<160 && pairs[n].distance<56)n++;
        if(n<12)return null;
        double[] ax=new double[n],ay=new double[n],bx=new double[n],by=new double[n];
        for(int i=0;i<n;i++){
            Point a=ref.points[pairs[i].queryIdx].pt,b=next.points[pairs[i].trainIdx].pt;
            ax[i]=a.x;ay[i]=a.y;bx[i]=b.x;by[i]=b.y;
        }
        Random rand=new Random(3941);
        Pose best=null;int bestN=0;
        double tolerance=Math.max(2.4,width*.0045),limit=tolerance*tolerance;
        for(int k=0;k<100;k++){
            int i=rand.nextInt(n),j=rand.nextInt(n);
            double x=ax[j]-ax[i],y=ay[j]-ay[i],distance=x*x+y*y;
            if(distance<width*width*.0025)continue;
            double scale=(x*(bx[j]-bx[i])+y*(by[j]-by[i]))/distance;
            if(scale<.36 || scale>3.1)continue;
            Pose guess=new Pose((float)scale,(float)(bx[i]-scale*ax[i]),(float)(by[i]-scale*ay[i]));
            int count=0;
            for(int m=0;m<n;m++)if(error(guess,ax[m],ay[m],bx[m],by[m])<limit)count++;
            if(count>bestN){best=guess;bestN=count;}
            if(bestN>n*.91)break;
        }
        if(best==null || bestN<Math.max(recognize?24:11,n*(recognize?.40:.24)))return null;
        double sx=0,sy=0,tx=0,ty=0,spread=0,cross=0;
        double left=width,right=0,top=height,bottom=0;
        for(int i=0;i<n;i++)if(error(best,ax[i],ay[i],bx[i],by[i])<limit){
            sx+=ax[i];sy+=ay[i];tx+=bx[i];ty+=by[i];
            spread+=ax[i]*ax[i]+ay[i]*ay[i];cross+=ax[i]*bx[i]+ay[i]*by[i];
            left=Math.min(left,bx[i]);right=Math.max(right,bx[i]);top=Math.min(top,by[i]);bottom=Math.max(bottom,by[i]);
        }
        if(right-left<width*.16 || bottom-top<height*.14)return null;
        double scale=(cross-(sx*tx+sy*ty)/bestN)/(spread-(sx*sx+sy*sy)/bestN);
        return new Pose((float)scale,(float)((tx-scale*sx)/bestN),(float)((ty-scale*sy)/bestN));
    }
    private static double error(Pose p,double ax,double ay,double bx,double by){
        double x=p.scale*ax+p.dx-bx,y=p.scale*ay+p.dy-by;return x*x+y*y;
    }
    void remember(Memory m,Field reference,long now){
        if(anchors.isEmpty() || reference==null)return;
        m.close();m.saved=now;
        keep(m,anchors.get(0),reference);
        if(active!=0)keep(m,anchors.get(active),reference);
    }
    private void keep(Memory m,Keyframe k,Field reference){
        m.keys.add(new Keyframe(k.points,k.descriptors.clone()));m.fields.add(k.pose.apply(reference));
    }
    Field recognize(Memory m,long now){
        if(anchors.isEmpty() || now-m.saved>120000)return null;
        for(int i=m.keys.size()-1;i>=0;i--){
            Pose p=match(m.keys.get(i),anchors.get(0),true);
            if(p!=null)return p.apply(m.fields.get(i));
        }
        return null;
    }
    @Override public void close(){for(Keyframe k:anchors)k.close();anchors.clear();mask.release();detector.clear();matcher.clear();}
}
