package dev.dukeline;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.widget.*;

/** The in-app practice board shares the live planner's field and entry calculation. */
final class Planner extends FrameLayout {
    interface Host { void close(); void showRoute(Field f,Field.Route route,boolean reverse); }
    Planner(Context c,Bitmap frame,Field field,Host host) {
        super(c);setBackgroundColor(Palette.INK);
        BoardView board=new BoardView(c);board.picture=frame;board.field=field;addView(board,new LayoutParams(-1,-1));
        TextView close=Palette.button(c,"Close practice",false,host::close);
        addView(close,new LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT));
        board.onTap=(x,y)->{
            Field.Route r=choose(frame,field,x,y);
            if(r!=null)host.showRoute(field,r,false);
        };
    }
    private static boolean visible(float x,float y,int w,int h){
        return x>=w*.025f && x<=w*.975f && y>=h*.10f && y<=h*.82f;
    }
    static Field.Route choose(Bitmap frame,Field field,float x,float y){
        Field.Route first=Approach.route(frame,field,x,y,false);
        if(first==null)return null;
        int w=frame.getWidth(),h=frame.getHeight();
        if(visible(first.startX,first.startY,w,h))return first;
        Field.Route other=Approach.route(frame,field,x,y,true);
        return visible(other.startX,other.startY,w,h)?other:first;
    }
    static Field analyze(Bitmap b){
        int w=Math.min(360,b.getWidth()),h=Math.max(1,Math.round(b.getHeight()*w/(float)b.getWidth()));
        Bitmap small=Bitmap.createScaledBitmap(b,w,h,true);
        int[] pixels=new int[w*h];small.getPixels(pixels,0,w,0,0,w,h);
        if(small!=b)small.recycle();
        Field f=FieldFinder.find(pixels,w,h);
        if(f==null)f=TerrainEdges.find(pixels,w,h);
        return f==null?null:new Field(f.cx*b.getWidth()/w,f.cy*b.getHeight()/h,f.rx*b.getWidth()/w,f.ry*b.getHeight()/h);
    }
}
