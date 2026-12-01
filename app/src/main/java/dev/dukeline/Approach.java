package dev.dukeline;

import android.graphics.Bitmap;

/** Locate each deployment boundary independently on the two rays through the target. */
final class Approach {
    static Field.Drops drops(Bitmap image,Field field,float tx,float ty){
        Field.Drops fallback=field.drops(tx,ty);
        if(fallback==null)return null;
        float a=boundary(image,field,fallback.firstX,fallback.firstY,tx,ty);
        float b=boundary(image,field,fallback.secondX,fallback.secondY,tx,ty);
        return new Field.Drops(field.cx+(fallback.firstX-field.cx)*a,field.cy+(fallback.firstY-field.cy)*a,
            field.cx+(fallback.secondX-field.cx)*b,field.cy+(fallback.secondY-field.cy)*b);
    }
    private static float boundary(Bitmap image,Field field,float endX,float endY,float targetX,float targetY){
        float dx=endX-field.cx,dy=endY-field.cy;
        float distance=(float)Math.hypot(dx,dy);
        if(distance<5)return 1;
        // The deployment edge can be stepped around buildings. Favor the outermost sustained line.
        float tile=Math.max(3,field.rx/23);
        int along=Math.max(2,Math.round(tile*.24f));
        int pad=Math.max(3,along*4+2);
        float targetDistance=(dx*(targetX-field.cx)+dy*(targetY-field.cy))/distance;
        float minimum=Math.max(distance*.62f,targetDistance);
        for(int step=Math.round(distance*1.18f);step>=minimum;step--){
            int x=Math.round(field.cx+step*dx/distance),y=Math.round(field.cy+step*dy/distance);
            if(x<pad||x>=image.getWidth()-pad||y<pad||y>=image.getHeight()*.84f)continue;
            if(!redAt(image,x,y))continue;
            int a=support(image,x,y,along,1),b=support(image,x,y,along,-1);
            if(Math.max(a,b)<6)continue;
            return (step+tile*.55f)/distance;
        }
        return 1;
    }
    private static boolean redAt(Bitmap b,int x,int y){
        return red(b.getPixel(x,y)) || red(b.getPixel(x,y-1)) || red(b.getPixel(x,y+1));
    }
    private static boolean red(int c){
        int r=c>>16&255,g=c>>8&255,b=c&255;
        return r>=88 && r-g>=33 && r-b>=28 && r>=1.42f*g && g<148;
    }
    private static int support(Bitmap b,int x,int y,int along,int slope){
        int hits=0,offsetHits=0;
        for(int i=-4;i<=4;i++){
            int dx=i*along,dy=slope*Math.round(dx*SideCorners.SLOPE);
            if(redAt(b,x+dx,y+dy))hits++;
            if(red(b.getPixel(x+dx,y+dy+3)) || red(b.getPixel(x+dx,y+dy-3)))offsetHits++;
        }
        // Reject solid red buildings, spell effects and menu buttons.
        return offsetHits>5?0:hits;
    }
}
