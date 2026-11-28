package dev.dukeline;

/** Projection of reference-image ground coordinates onto the current camera frame. */
final class Pose {
    static final Pose IDENTITY=new Pose(1,0,0);
    final float scale,dx,dy;
    Pose(float scale,float dx,float dy){this.scale=scale;this.dx=dx;this.dy=dy;}
    float x(float x){return scale*x+dx;}
    float y(float y){return scale*y+dy;}
    Pose inverse(){return new Pose(1/scale,-dx/scale,-dy/scale);}
    Pose after(Pose first){return new Pose(scale*first.scale,x(first.dx),y(first.dy));}
    Field apply(Field f){return new Field(x(f.cx),y(f.cy),scale*f.rx,scale*f.ry);}
    Field.Route apply(Field.Route r){
        return new Field.Route(x(r.startX),y(r.startY),x(r.endX),y(r.endY),x(r.targetX),y(r.targetY));
    }
}
