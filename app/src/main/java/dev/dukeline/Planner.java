package dev.dukeline;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.widget.*;

/** The in-app practice board shares the live planner's drop calculation. */
final class Planner extends FrameLayout {
    interface Host { void close(); void showDrops(Field.Drops drops); }
    Planner(Context c,Bitmap frame,Field field,Host host) {
        super(c);setBackgroundColor(Palette.INK);
        BoardView board=new BoardView(c);board.picture=frame;board.field=field;addView(board,new LayoutParams(-1,-1));
        TextView close=Palette.button(c,"Close practice",false,host::close);
        addView(close,new LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT));
        board.onTap=(x,y)->{
            Field.Drops positions=field.drops(x,y);
            if(positions!=null)host.showDrops(positions);
        };
    }
    static Field analyze(Bitmap frame){
        int width=Math.min(480,frame.getWidth());
        int height=Math.max(1,Math.round(frame.getHeight()*width/(float)frame.getWidth()));
        Bitmap sample=Bitmap.createScaledBitmap(frame,width,height,true);
        int[] pixels=new int[width*height];sample.getPixels(pixels,0,width,0,0,width,height);
        SideCorners.Fit corners=SideCorners.find(pixels,width,height);
        if(sample!=frame)sample.recycle();
        // The full field only corroborates the near-side observations. It also
        // covers terrain where buildings obscure one flank but the rim is visible.
        int checkWidth=Math.min(360,width),checkHeight=Math.max(1,Math.round(height*checkWidth/(float)width));
        Bitmap check=Bitmap.createScaledBitmap(frame,checkWidth,checkHeight,true);
        int[] checkPixels=new int[checkWidth*checkHeight];check.getPixels(checkPixels,0,checkWidth,0,0,checkWidth,checkHeight);
        if(check!=frame)check.recycle();
        Field fitted=FieldFinder.find(checkPixels,checkWidth,checkHeight);
        if(fitted!=null)fitted=resize(fitted,frame.getWidth()/(float)checkWidth,frame.getHeight()/(float)checkHeight);
        if(corners==null)return fitted;
        Field side=resize(corners.field,frame.getWidth()/(float)width,frame.getHeight()/(float)height);
        if(fitted==null){
            float x=side.cx/frame.getWidth(),y=side.cy/frame.getHeight();
            return corners.score>=.50f && x>=.41f && x<=.59f && y>=.30f && y<=.55f?side:null;
        }
        boolean agrees=Math.hypot(side.cx-fitted.cx,side.cy-fitted.cy)<=frame.getWidth()*.019f;
        if(agrees)return new Field(side.cx,side.cy,fitted.rx,fitted.ry);
        return fitted;
    }
    private static Field resize(Field f,float x,float y){return new Field(f.cx*x,f.cy*y,f.rx*x,f.ry*y);}
}
