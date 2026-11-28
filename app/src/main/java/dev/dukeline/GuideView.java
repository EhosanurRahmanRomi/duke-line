package dev.dukeline;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Coordinates follow the map, while the stroke and hollow marker keep their screen size. */
final class GuideView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] origin=new int[2];
    private final int displayW,displayH,frameW,frameH;
    private final GuidePreferences preferences;
    Field.Route route;
    private String message;
    private float tapX,tapY;
    private boolean showTap;
    private final android.graphics.RectF badge=new android.graphics.RectF();
    void acknowledge(float x,float y){tapX=x;tapY=y;showTap=true;invalidate();}
    void endAcknowledgement(){showTap=false;invalidate();}
    void setMessage(String next){message=next;invalidate();}
    GuideView(Context c,int sw,int sh,int fw,int fh,GuidePreferences preferences){
        super(c);displayW=sw;displayH=sh;frameW=fw;frameH=fh;
        this.preferences=preferences;
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas canvas){
        getLocationOnScreen(origin);
        Field.Route r=route;
        if(r==null){
            if(showTap){
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Palette.dp(getContext(),1.5f));
                paint.setColor(Palette.AMBER);canvas.drawCircle(tapX-origin[0],tapY-origin[1],Palette.dp(getContext(),8),paint);
            }
            if(message!=null)drawMessage(canvas);
            return;
        }
        float kx=(float)displayW/frameW,ky=(float)displayH/frameH;
        float x=r.startX*kx-origin[0],y=r.startY*ky-origin[1];
        float ex=r.endX*kx-origin[0],ey=r.endY*ky-origin[1];
        drawLine(canvas,paint,x,y,ex,ey,preferences,getResources().getDisplayMetrics().density,1f);
    }
    private void drawMessage(Canvas c){
        float padding=Palette.dp(getContext(),9),left=Palette.dp(getContext(),12),top=Palette.dp(getContext(),5);
        paint.setStyle(Paint.Style.FILL);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        paint.setTextSize(Palette.dp(getContext(),13));
        float baseline=top+padding-paint.ascent();
        badge.set(left,top,left+2*padding+paint.measureText(message),baseline+paint.descent()+padding);
        paint.setColor(0xe61c2a23);c.drawRoundRect(badge,padding,padding,paint);
        paint.setColor(Palette.PAPER);c.drawText(message,left+padding,baseline,paint);
    }
    static void drawLine(Canvas canvas,Paint paint,float x,float y,float ex,float ey,GuidePreferences preferences,float density,float windowAlpha){
        float width=preferences.width*.1f*density,radius=preferences.marker*.5f*density;
        float opacity=preferences.opacity*.01f*windowAlpha;
        int alpha=Math.round(255*opacity);
        boolean antialias=paint.isAntiAlias();
        paint.setAntiAlias(preferences.smooth);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(width+1.2f*density);paint.setColor(0xff18231a);paint.setAlpha(Math.round(155*opacity));canvas.drawLine(x,y,ex,ey,paint);
        paint.setStrokeWidth(width);paint.setColor(preferences.color);paint.setAlpha(alpha);canvas.drawLine(x,y,ex,ey,paint);
        paint.setStrokeWidth(2.4f*density);paint.setColor(0xff18231a);paint.setAlpha(Math.round(230*opacity));canvas.drawCircle(x,y,radius,paint);
        paint.setStrokeWidth(1.35f*density);paint.setColor(preferences.color);paint.setAlpha(alpha);canvas.drawCircle(x,y,radius,paint);
        paint.setAntiAlias(antialias);
        paint.setAlpha(255);
    }
}
