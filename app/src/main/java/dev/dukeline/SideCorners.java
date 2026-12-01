package dev.dukeline;

/** Fits the ground chevrons at 9 and 3 o'clock. The top and bottom tips may be off-screen. */
final class SideCorners {
    static final float SLOPE=.75f;
    private static final float[] LINEAR=new float[256];
    private static final float[] ROOT=new float[4097];
    static{
        for(int i=0;i<LINEAR.length;i++){
            double v=i/255.0;LINEAR[i]=(float)(v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4));
        }
        for(int i=0;i<ROOT.length;i++){
            double v=i/4096.0;ROOT[i]=(float)(v>.008856?Math.cbrt(v):7.787*v+16.0/116);
        }
    }
    static final class Fit {
        final Field field;
        final float score;
        Fit(Field field,float score){this.field=field;this.score=score;}
    }
    static Fit find(int[] pixels,int w,int h){
        if(w<120 || h<70)return null;
        int n=w*h;
        float[][] lab=new float[3][n];float[] ground=new float[n];
        for(int i=0;i<n;i++){
            int c=pixels[i],r=c>>16&255,g=c>>8&255,b=c&255;
            float R=LINEAR[r],G=LINEAR[g],B=LINEAR[b];
            float x=root(.43395f*R+.37622f*G+.18983f*B);
            float y=root(.21267f*R+.71515f*G+.07218f*B);
            float z=root(.01776f*R+.10948f*G+.87276f*B);
            lab[0][i]=116*y-16;lab[1][i]=500*(x-y);lab[2][i]=200*(y-z);
            // Prefer flat ground colors close to an edge. The gradient also works on neutral scenery.
            ground[i]=(g>45 && g>r*.87f && g>b*1.36f) || (b>65 && b>r*1.09f && g>r*1.03f)?1f:0f;
        }
        for(int i=0;i<3;i++)lab[i]=blur(lab[i],w,h,2);
        ground=blur(ground,w,h,1);
        float[][] profiles=new float[2][n];
        int unit=Math.max(2,Math.round(w/160f));
        for(int direction=0;direction<2;direction++){
            int sign=direction==0?1:-1;
            float[] profile=profiles[direction];
            for(int y=4*unit;y<h-4*unit;y++)for(int x=3;x<w-3;x++){
                int i=y*w+x;
                float edge=0,noise=0;
                for(int k=1;k<=2;k++){
                    int d=sign*k*unit*w,inside=i+d,outside=i-d;
                    float tint=Math.abs(lab[1][inside]-lab[1][outside])+Math.abs(lab[2][inside]-lab[2][outside]);
                    float shade=Math.abs(lab[0][inside]-lab[0][outside]);
                    // Both sides of a terrain seam are often unobstructed near the corner.
                    // Averaging ground likelihood suppresses dark wall outlines.
                    edge+=Math.min(1,(shade*.88f+tint)/34f)*(.39f+.28f*ground[inside]+.33f*ground[outside]);
                    int j=sign*2*w, inner=i+sign*k*(unit+2)*w,outer=i-sign*k*(unit+2)*w;
                    if(inner+j>=0&&inner+j<n&&outer-j>=0&&outer-j<n)
                        noise+=Math.min(1,(contrast(lab,inner,inner+j)+contrast(lab,outer,outer-j))/67f);
                }
                profile[i]=Math.max(0,edge*.5f-noise*.11f);
            }
        }
        return pair(profiles,w,h);
    }
    private static float root(float v){return ROOT[Math.max(0,Math.min(4096,Math.round(v*4096)))];}
    private static float contrast(float[][] a,int u,int v){
        return Math.abs(a[0][u]-a[0][v])+Math.abs(a[1][u]-a[1][v])+Math.abs(a[2][u]-a[2][v]);
    }
    private static float[] blur(float[] src,int w,int h,int radius){
        float[] tmp=new float[src.length],out=new float[src.length];
        int[] weights=radius==2?new int[]{1,4,6,4,1}:new int[]{1,2,1};
        int divisor=radius==2?16:4;
        for(int y=0;y<h;y++)for(int x=radius;x<w-radius;x++){
            int i=y*w+x;float sum=0;
            for(int k=-radius;k<=radius;k++)sum+=weights[k+radius]*src[i+k];
            tmp[i]=sum/divisor;
        }
        for(int y=radius;y<h-radius;y++)for(int x=radius;x<w-radius;x++){
            int i=y*w+x;float sum=0;
            for(int k=-radius;k<=radius;k++)sum+=weights[k+radius]*tmp[i+k*w];
            out[i]=sum/divisor;
        }
        return out;
    }
    private static Fit pair(float[][] evidence,int w,int h){
        int xMin=Math.round(w*.018f),xMax=w-xMin;
        int yMin=Math.round(h*.20f),yMax=Math.round(h*.73f);
        int minSpan=Math.round(w*.50f),maxSpan=Math.round(w*.96f);
        float[] left=new float[w],right=new float[w];
        int[] offsets=new int[19],rise=new int[offsets.length];
        for(int i=0;i<offsets.length;i++){
            offsets[i]=Math.round(w*(.0125f+i*.00625f));rise[i]=Math.round(offsets[i]*SLOPE);
        }
        float best=0,runner=0;int bx=0,by=0,br=0,ry=0,rl=0,rr=0;
        float[] rowBest=new float[h];int[] rowLeft=new int[h],rowRight=new int[h];
        for(int y=yMin;y<yMax;y+=2){
            for(int x=xMin;x<xMax-minSpan;x+=2)left[x]=corner(evidence,w,h,x,y,1,offsets,rise);
            for(int x=xMin+minSpan;x<xMax;x+=2)right[x]=corner(evidence,w,h,x,y,-1,offsets,rise);
            for(int x=xMin;x<xMax-minSpan;x+=2){
                float a=left[x];
                if(a<.36f)continue;
                for(int end=x+minSpan;end<xMax && end-x<=maxSpan;end+=2){
                    float b=right[end];
                    if(b<.36f)continue;
                    float score=Math.min(a,b)*.66f+(a+b)*.17f+.048f*(end-x)/w;
                    if(score>rowBest[y]){rowBest[y]=score;rowLeft[y]=x;rowRight[y]=end;}
                }
            }
            if(rowBest[y]>best){best=rowBest[y];bx=rowLeft[y];br=rowRight[y];by=y;}
        }
        if(best<.50f)return null;
        for(int y=yMin;y<yMax;y+=2){
            if(Math.abs(y-by)<h*.06f && Math.abs(rowLeft[y]+rowRight[y]-bx-br)<w*.065f)continue;
            if(rowBest[y]>runner){runner=rowBest[y];ry=y;rl=rowLeft[y];rr=rowRight[y];}
        }
        if(best-runner<.018f && Math.hypot((rl+rr-bx-br)*.5,ry-by)>w*.029)return null;
        float refined=best;
        int fx=bx,fr=br,fy=by;
        for(int y=by-2;y<=by+2;y++)for(int x=bx-2;x<=bx+2;x++)for(int q=br-2;q<=br+2;q++){
            float a=corner(evidence,w,h,x,y,1,offsets,rise),b=corner(evidence,w,h,q,y,-1,offsets,rise);
            float score=Math.min(a,b)*.66f+(a+b)*.17f+.048f*(q-x)/w;
            if(score>refined){refined=score;fx=x;fr=q;fy=y;}
        }
        return new Fit(Field.fromCorners(fx,fy,fr,fy),refined);
    }
    private static float corner(float[][] e,int w,int h,int x,int y,int side,int[] offsets,int[] rise){
        float up=0,down=0;int nu=0,nd=0,nearUp=0,nearDown=0;
        for(int i=0;i<offsets.length;i++){
            int xx=x+side*offsets[i],u=y-rise[i],d=y+rise[i];
            if(xx<3||xx>=w-3)continue;
            if(u>h*.09f){float v=e[0][u*w+xx];up+=v;nu++;if(i<8&&v>.31f)nearUp++;}
            if(d<h*.84f){float v=e[1][d*w+xx];down+=v;nd++;if(i<8&&v>.31f)nearDown++;}
        }
        if(nu<10||nd<10||nearUp<3||nearDown<3)return 0;
        up/=nu;down/=nd;return .68f*Math.min(up,down)+.16f*(up+down);
    }
}
