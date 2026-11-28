package dev.dukeline;

import android.graphics.Bitmap;

/** Look along the chosen ray for a coherent red no-deploy border. */
final class Approach {
    static Field.Route route(Bitmap b,Field f,float tx,float ty,boolean reverse) {
        Field.Route r=f.aim(tx,ty,reverse);
        if(r==null)return null;
        float dx=r.startX-f.cx,dy=r.startY-f.cy;
        int length=Math.max(1,(int)Math.hypot(dx,dy));
        int tile=Math.max(4,Math.round(f.rx/23));
        for(int k=(int)(length*1.05);k>length*.45;k--) {
            float t=k/(float)length;
            int x=Math.round(f.cx+dx*t),y=Math.round(f.cy+dy*t);
            if(x<tile || x>=b.getWidth()-tile || y<tile || y>b.getHeight()*.83f)continue;
            if(!red(b.getPixel(x,y)))continue;
            if(Math.max(support(b,x,y,tile,1),support(b,x,y,tile,-1))<6)continue;
            float pad=Math.min(.05f,tile*.68f/length);
            return new Field.Route(f.cx+dx*(t+pad),f.cy+dy*(t+pad),r.endX,r.endY,tx,ty);
        }
        return r;
    }
    private static boolean red(int c){
        int r=c>>16&255,g=c>>8&255,b=c&255;
        return r>90 && r>g*1.7f && r>b*2.4f && g<135;
    }
    private static int support(Bitmap b,int x,int y,int tile,int slope){
        int hits=0;
        for(int i=-4;i<=4;i++){
            int dx=i*tile/5,dy=Math.round(dx*.75f)*slope;
            if(red(b.getPixel(x+dx,y+dy)) || red(b.getPixel(x+dx,y+dy+1)) || red(b.getPixel(x+dx,y+dy-1)))hits++;
        }
        return hits;
    }
}
