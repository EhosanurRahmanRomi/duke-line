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
    Field.Drops apply(Field.Drops drops){
        return new Field.Drops(x(drops.firstX),y(drops.firstY),x(drops.secondX),y(drops.secondY));
    }
}
