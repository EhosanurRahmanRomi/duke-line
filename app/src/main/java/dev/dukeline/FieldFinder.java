package dev.dukeline;

/** Fit four isometric ground edges from small color masks. Each side must contribute. */
final class FieldFinder {
    private final int w,h;
    private final int[] masks;
    private final boolean[] red;
    private Field best;
    private float bestScore;
    private FieldFinder(int[] pixels,int w,int h) {
        this.w=w;this.h=h;masks=new int[pixels.length];red=new boolean[pixels.length];
        for(int i=0;i<pixels.length;i++){
            int c=pixels[i],r=c>>16&255,g=c>>8&255,b=c&255;
            red[i]=r>80 && r>g*1.33f && r>b*1.85f;
            // Bit pairs describe inner ground and the outer grass band for different lighting.
            if(g>92 && r>g*.728f && r<g*.93f && b<g*.42f) masks[i]|=1;
            if(g>81 && r<g*.727f && r>g*.58f && b<g*.36f) masks[i]|=2;
            if(g>38 && r>g*.96f && r<g*1.29f && b<g*.81f && b>g*.38f) masks[i]|=4;
            if(g>38 && r>g*.64f && r<g*.905f && b<g*.77f && b>g*.41f) masks[i]|=8;
            if(g>65 && g>b*1.38f && g>r*.88f && r>b*1.16f) masks[i]|=16;else masks[i]|=32;
            if(g>60 && r>g*.737f && r<g*.91f && b>g*.40f && b<g*.62f)masks[i]|=64;
            if(g>52 && r>g*.59f && r<g*.735f && b>g*.375f && b<g*.55f)masks[i]|=128;
            // The forest scenery has a yellower and more textured border than its tiled grass.
            // Ratios keep both sides identifiable in bright and dim parts of the same field.
            if(g>67 && r>g*.56f && r<g*.79f && b>g*.233f && b<g*.415f)masks[i]|=256;
            if(g>57 && r>g*.69f && r<g*.93f && b>g*.10f && b<g*.238f)masks[i]|=512;
            // Night forest: muted brown field versus the surrounding blue-green verge.
            if(g>42 && r>g*.918f && r<g*1.25f && b>g*.43f && b<g*.75f)masks[i]|=1024;
            if(g>40 && r>g*.59f && r<g*.892f && b>g*.403f && b<g*.79f)masks[i]|=2048;
            // Cliff scenery: olive checker tiles meet a less blue, rough grass margin.
            if(g>70 && r>g*.89f && r<g*1.10f && b>g*.249f && b<g*.38f)masks[i]|=4096;
            if(g>55 && r>g*.93f && r<g*1.24f && b>g*.10f && b<g*.246f)masks[i]|=8192;
        }
    }
    static Field find(int[] pixels,int w,int h){
        if(w<64 || h<40)return null;
        FieldFinder f=new FieldFinder(pixels,w,h);
        for(int bit:new int[]{1,4,64,256,1024,4096,16}) {
            f.best=null;f.bestScore=0;f.fit(bit);
            if(bit==4 && f.best!=null && f.bestScore>=.54f){
                Field corroborated=f.borderFit(f.best);
                if(corroborated!=null)return corroborated;
            }
            float threshold=bit==16?.85f:(bit==4?.65f:(bit>=256?.72f:.70f));
            if(f.bestScore>=threshold)return f.best;
        }
        return null;
    }
    // A deployment outline can be irregular. Only use its long straight runs when
    // all four agree with the independently estimated field and form a square.
    private Field borderFit(Field seed){
        float a=seed.cy-.75f*seed.cx,b=seed.cy+.75f*seed.cx;
        float p=linePeak(.75f,a-seed.ry,seed),q=linePeak(.75f,a+seed.ry,seed);
        float s=linePeak(-.75f,b-seed.ry,seed),t=linePeak(-.75f,b+seed.ry,seed);
        if(!Float.isFinite(p+q+s+t))return null;
        if(Math.abs(q-p-(t-s))>seed.ry*.072f)return null;
        float ry=(q-p+t-s)/4;
        return new Field((s+t-p-q)/3,(p+q+s+t)/4,ry/.75f,ry);
    }
    private float linePeak(float slope,float expected,Field f){
        int margin=Math.max(3,Math.round(f.ry*.095f));
        int base=Math.round(expected)-margin;
        float max=0;int peak=-1;
        for(int i=0;i<=2*margin;i++){
            int d=base+i,seen=0,hit=0;
            for(int x=1;x<w-1;x++){
                int y=Math.round(slope*x+d);
                if(y<2||y>=h*.82f||Math.abs(x-f.cx)>f.rx*1.03f||Math.abs(y-f.cy)>f.ry)continue;
                seen++;
                if(red[y*w+x])hit++;
            }
            if(seen<Math.max(12,w/17))continue;
            float rate=hit/(float)seen;
            if(rate>max){max=rate;peak=d;}
        }
        return max>=.17f?peak:Float.NaN;
    }
    private void fit(int bit){
        int n=0,m=0;
        for(int v:masks){if((v&bit)!=0)n++;if((v&(bit<<1))!=0)m++;}
        if(n<w*h*.055 || m<w*h*.045)return;
        int step=Math.max(3,h/26);
        // The village's ground tiles project at about 3:4 in the landscape camera.
        for(int y=(int)(h*.20);y<h*.81;y+=step)
            for(int x=(int)(w*.21);x<w*.80;x+=step)
                for(int ry=(int)(h*.26);ry<h*1.06;ry+=step)
                    score(x,y,ry/.75f,ry,bit);
        if(best==null)return;
        Field seed=best;
        for(float y=seed.cy-step;y<=seed.cy+step;y+=1.25f)
            for(float x=seed.cx-step;x<=seed.cx+step;x+=1.25f)
                for(float ry=seed.ry-step;ry<=seed.ry+step;ry+=1.25f)
                    score(x,y,ry/.75f,ry,bit);
    }
    private void score(float cx,float cy,float rx,float ry,int bit){
        if(rx<w*.15 || rx>w*.67)return;
        float sum=0,min=1,edgeSum=0;
        for(int side=0;side<4;side++){
            int seen=0,inside=0,outside=0,edge=0;
            int xs=(side&1)==0?-1:1,ys=side<2?-1:1;
            for(int i=1;i<=24;i++){
                float t=i/25f,dx=xs*rx*t,dy=ys*ry*(1-t);
                int ix=Math.round(cx+.966f*dx),iy=Math.round(cy+.966f*dy);
                int ox=Math.round(cx+1.047f*dx),oy=Math.round(cy+1.047f*dy);
                if(ix<0||ix>=w||iy<0||iy>=h||ox<0||ox>=w||oy<0||oy>=h*.89f)continue;
                seen++;
                if((masks[iy*w+ix]&bit)!=0 || (bit>=256 && terrainSample(cx,cy,dx,dy,.934f,bit)))inside++;
                if((masks[oy*w+ox]&(bit<<1))!=0 || (bit>=256 && terrainSample(cx,cy,dx,dy,1.067f,bit<<1)))outside++;
                if(bit==4){
                    int xx=Math.round(cx+dx),yy=Math.round(cy+dy);
                    if(yy>0 && yy<h-1 && (red[yy*w+xx]||red[(yy-1)*w+xx]||red[(yy+1)*w+xx]))edge++;
                }
            }
            if(seen<6 || inside<seen*.24f || outside<seen*.25f)return;
            float support=(inside+outside)/(2f*seen);
            min=Math.min(min,support);sum+=support;
            edgeSum+=edge/(float)seen;
        }
        float score=.20f*sum+.20f*min;
        if(bit==4)score=.74f*score+.26f*edgeSum/4;
        if(score>bestScore){bestScore=score;best=new Field(cx,cy,rx,ry);}
    }
    private boolean terrainSample(float cx,float cy,float dx,float dy,float radius,int bit){
        int x=Math.round(cx+radius*dx),y=Math.round(cy+radius*dy);
        return x>=0 && x<w && y>=0 && y<h*.89f && (masks[y*w+x]&bit)!=0;
    }
}
