package dev.dukeline;

import java.util.ArrayList;
import java.util.Comparator;

/** A scenery-independent fallback: four long diagonal terrain transitions with equal opposing spans. */
final class TerrainEdges {
    private static final float SLOPE=.75f;
    private final int w,h;
    private final int[] pixels;
    private TerrainEdges(int[] p,int w,int h){pixels=p;this.w=w;this.h=h;}
    static Field find(int[] p,int w,int h){return new TerrainEdges(p,w,h).fit();}
    private static final class Edge {
        final int intercept;final float weight;
        Edge(int intercept,float weight){this.intercept=intercept;this.weight=weight;}
    }
    private int delta(int a,int b){
        return Math.abs((a>>16&255)-(b>>16&255))+Math.abs((a>>8&255)-(b>>8&255))+Math.abs((a&255)-(b&255));
    }
    private ArrayList<Edge> peaks(float slope){
        ArrayList<Edge> all=new ArrayList<>();
        int offset=(int)Math.ceil(w*SLOPE);
        for(int d=-offset;d<h+offset;d++){
            int count=0,strong=0,run=0,longest=0;float score=0;
            for(int x=4;x<w-4;x+=2){
                int y=Math.round(slope*x+d);
                if(y<4 || y>=h*.83f || (y<h*.16f && (x<w*.17f || x>w*.79f))){run=0;continue;}
                count++;
                int above=pixels[(y-3)*w+x],below=pixels[(y+3)*w+x];
                int diff=delta(above,below);
                int noise=(delta(above,pixels[(y-3)*w+x-2])+delta(below,pixels[(y+3)*w+x+2]))/2;
                if(diff>22 && diff>1.4f*noise+8){strong++;run++;longest=Math.max(longest,run);score+=Math.min(2.5f,diff/(float)(noise+19));}
                else run=0;
            }
            if(count>=16 && strong>=13 && longest>=4)
                all.add(new Edge(d,score/(float)Math.sqrt(count)+Math.min(20,longest)*.32f));
        }
        all.sort(Comparator.comparingDouble(e->-e.weight));ArrayList<Edge> keep=new ArrayList<>();
        for(Edge e:all){
            boolean distinct=true;for(Edge old:keep)if(Math.abs(e.intercept-old.intercept)<5){distinct=false;break;}
            if(distinct){keep.add(e);if(keep.size()>=24)break;}
        }
        return keep;
    }
    private Field fit(){
        ArrayList<Edge> pos=peaks(SLOPE),neg=peaks(-SLOPE);Field best=null;
        double max=0;int halfMin=(int)Math.max(h*.23,w*.12*SLOPE);
        for(Edge a:pos)for(Edge b:pos){
            int span=b.intercept-a.intercept;if(span<2*halfMin || span>w*1.1f)continue;
            for(Edge c:neg)for(Edge d:neg){
                int other=d.intercept-c.intercept;if(Math.abs(other-span)>Math.max(3,span*.023))continue;
                float cx=(c.intercept+d.intercept-a.intercept-b.intercept)/(4*SLOPE);
                float cy=(a.intercept+b.intercept+c.intercept+d.intercept)/4f;
                if(cx<w*.14 || cx>w*.86 || cy<h*.10 || cy>h*.86)continue;
                float ry=(span+other)/4f;
                Field f=new Field(cx,cy,ry/SLOPE,ry);
                double quality=quality(f);
                if(quality>max){max=quality;best=f;}
            }
        }
        return max>=.69?best:null;
    }
    private double quality(Field f){
        float total=0,min=1;
        for(int side=0;side<4;side++){
            int seen=0,good=0,agreement=0;float[] lum=new float[32];
            for(int i=1;i<=31;i++){
                float t=i/32f,dx=((side&1)==0?-1:1)*f.rx*t,dy=(side<2?-1:1)*f.ry*(1-t);
                int x=Math.round(f.cx+dx),y=Math.round(f.cy+dy);
                if(x<4||x>=w-4||y<6||y>=h*.82f)continue;
                int sign=side<2?1:-1;
                int inside=pixels[(y+4*sign)*w+x],outside=pixels[(y-4*sign)*w+x];
                int noise=Math.min(delta(inside,pixels[(y+5*sign)*w+x+2]),delta(outside,pixels[(y-5*sign)*w+x+2]));
                if(delta(inside,outside)>1.6*noise+19)good++;
                lum[seen++]=(inside>>16&255)+(inside>>8&255)+(inside&255)-(outside>>16&255)-(outside>>8&255)-(outside&255);
            }
            if(seen<8)return 0;
            for(int i=0;i<seen;i++)if(lum[i]>0)agreement++;
            float polarity=Math.max(agreement,seen-agreement)/(float)seen;
            float part=(good/(float)seen)*polarity;
            if(part<.42f)return 0;
            total+=part;min=Math.min(min,part);
        }
        return .17f*total+.32f*min;
    }
}
