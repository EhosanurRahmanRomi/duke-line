package dev.dukeline;

/** The horizontal ground diagonal comes from the two opposing village corners. */
final class Field {
    final float cx,cy,rx,ry;
    Field(float cx,float cy,float rx,float ry){this.cx=cx;this.cy=cy;this.rx=rx;this.ry=ry;}
    static Field fromCorners(float leftX,float leftY,float rightX,float rightY){
        float rx=(rightX-leftX)*.5f;
        return new Field((leftX+rightX)*.5f,(leftY+rightY)*.5f,rx,rx*SideCorners.SLOPE);
    }
    static Field calibrated(float leftX,float leftY,float rightX,float rightY,int width){
        float span=rightX-leftX;
        if(span<width*.28f || Math.abs(leftY-rightY)>Math.max(5,span*.033f))return null;
        return fromCorners(leftX,leftY,rightX,rightY);
    }
    float distance(float x,float y){return Math.abs(x-cx)/rx+Math.abs(y-cy)/ry;}
    Drops drops(float x,float y){
        float r=distance(x,y);
        if(r>1.15f)return null;
        // A target at the center has no stable axis. Use 9 and 3 o'clock.
        float dx=rx,dy=0;
        if(r>.024f){dx=(x-cx)/r;dy=(y-cy)/r;}
        boolean positive=dx>0 || (dx==0 && dy>0);
        float entry=Math.max(1.035f,r+.025f);
        float first=positive?-1.035f:entry,second=positive?entry:-1.035f;
        return new Drops(cx+dx*first,cy+dy*first,cx+dx*second,cy+dy*second);
    }
    static final class Drops {
        final float firstX,firstY,secondX,secondY;
        Drops(float firstX,float firstY,float secondX,float secondY){
            this.firstX=firstX;this.firstY=firstY;this.secondX=secondX;this.secondY=secondY;
        }
    }
}
