package dev.dukeline;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;

final class Palette {
    static final int INK=0xff101815, PANEL=0xff1a2923, BORDER=0xff3b5346, MINT=0xffb5ed85,
        PAPER=0xffeff4ea, MUTED=0xffadc0b4, AMBER=0xffffcb73, AQUA=0xff83e5db;
    static int dp(Context c,float n) { return Math.round(n*c.getResources().getDisplayMetrics().density); }
    static GradientDrawable box(Context c,int color,int border,int radius) {
        GradientDrawable b=new GradientDrawable();
        b.setColor(color); b.setCornerRadius(dp(c,radius)); if(border!=0)b.setStroke(dp(c,1),border); return b;
    }
    static TextView text(Context c,String label,float sp,int color,boolean bold) {
        TextView v=new TextView(c); v.setText(label); v.setTextSize(sp); v.setTextColor(color);
        v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        return v;
    }
    static TextView button(Context c,String label,boolean solid,Runnable action) {
        TextView v=text(c,label,14,solid?INK:PAPER,true); v.setGravity(Gravity.CENTER);
        int x=dp(c,14); v.setPadding(x,0,x,0); v.setMinHeight(dp(c,42)); v.setSingleLine();
        v.setBackground(box(c,solid?MINT:PANEL,solid?0:BORDER,12));
        v.setOnClickListener(w->action.run()); v.setFocusable(true); return v;
    }
}
