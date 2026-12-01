package dev.dukeline;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

final class BoardView extends View {
    interface Tap { void at(float x,float y); }
    Bitmap picture;
    Field field;
    Field.Drops drops;
    GuidePreferences preferences;
    Tap onTap;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Matrix frameToView=new Matrix();
    private final Matrix inverse=new Matrix();
    BoardView(Context context) {super(context);preferences=GuidePreferences.read(context);setContentDescription("Village ground grid");}
    private void transform() {
        if(picture==null)return;
        frameToView.setRectToRect(new RectF(0,0,picture.getWidth(),picture.getHeight()),
            new RectF(0,0,getWidth(),getHeight()),Matrix.ScaleToFit.CENTER);
    }
    @Override protected void onDraw(Canvas c) {
        if(picture==null)return;
        transform(); c.save(); c.concat(frameToView);
        p.setStyle(Paint.Style.FILL);p.setColor(-1);
        c.drawBitmap(picture,null,new RectF(0,0,picture.getWidth(),picture.getHeight()),p);
        float u=picture.getWidth()/650f;
        if(field!=null && drops==null) {
            Field f=field; Path outline=new Path();
            outline.moveTo(f.cx-f.rx,f.cy);outline.lineTo(f.cx,f.cy-f.ry);
            outline.lineTo(f.cx+f.rx,f.cy);outline.lineTo(f.cx,f.cy+f.ry);outline.close();
            stroke(0xaa10201a,3.8f*u);c.drawPath(outline,p);
            stroke(Palette.AQUA,1.3f*u);c.drawPath(outline,p);
            stroke(Palette.AQUA,1.4f*u);
            c.drawLine(f.cx-5*u,f.cy,f.cx+5*u,f.cy,p);c.drawLine(f.cx,f.cy-5*u,f.cx,f.cy+5*u,p);
        }
        if(drops!=null) drawDrops(c);
        c.restore();
    }
    private void stroke(int color,float width) {
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setColor(color);p.setStrokeCap(Paint.Cap.ROUND);
    }
    private void drawDrops(Canvas c) {
        float scale=Math.min((float)getWidth()/picture.getWidth(),(float)getHeight()/picture.getHeight());
        if(scale<=0)return;
        float density=getResources().getDisplayMetrics().density/scale;
        GuideView.drawMarker(c,p,drops.firstX,drops.firstY,preferences,density,.78f);
        GuideView.drawMarker(c,p,drops.secondX,drops.secondY,preferences,density,.78f);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if(onTap==null || picture==null)return false;
        if(e.getAction()==MotionEvent.ACTION_UP) {
            performClick();transform();frameToView.invert(inverse);
            float[] pt={e.getX(),e.getY()};inverse.mapPoints(pt);
            if(pt[0]>=0 && pt[0]<picture.getWidth() && pt[1]>=0 && pt[1]<picture.getHeight()) onTap.at(pt[0],pt[1]);
        }
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
    static Bitmap practice() {
        Bitmap b=Bitmap.createBitmap(960,500,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);Paint q=new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(0xff182b26);
        for(int i=0;i<22;i++)for(int j=0;j<22;j++){
            float x=480+(i-j)*14,y=28+(i+j)*10;
            Path tile=new Path();tile.moveTo(x,y);tile.lineTo(x+14,y+10);tile.lineTo(x,y+20);tile.lineTo(x-14,y+10);tile.close();
            q.setColor(((i+j)&1)==0?0xff91ac59:0xff88a652);c.drawPath(tile,q);
        }
        for(int[] a:new int[][]{{6,7},{9,14},{14,6},{15,13},{10,10}}){
            float x=480+(a[0]-a[1])*14,y=28+(a[0]+a[1])*10;
            Path fort=new Path();fort.moveTo(x-21,y);fort.lineTo(x,y-15);fort.lineTo(x+21,y);fort.lineTo(x,y+15);fort.close();
            q.setColor(0xff31433b);c.drawPath(fort,q);c.save();c.translate(0,-7);
            q.setColor(0xffdfb777);c.drawPath(fort,q);c.restore();
        }
        return b;
    }
}
