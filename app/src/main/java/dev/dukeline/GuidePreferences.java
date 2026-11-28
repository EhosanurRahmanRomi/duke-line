package dev.dukeline;

import android.content.Context;
import android.content.SharedPreferences;

final class GuidePreferences {
    static final String COLOR="guide_color",WIDTH="line_width",MARKER="marker_size",OPACITY="opacity",
        QUALITY="quality",SMOOTH="smooth_edges",DURATION="duration",BUBBLE="bubble_size";
    static final int DEFAULT_COLOR=0xffd7ff91,DEFAULT_WIDTH=10,DEFAULT_MARKER=10,DEFAULT_OPACITY=100,
        DEFAULT_DURATION=15,DEFAULT_BUBBLE=43;
    enum Quality {
        ECONOMY("Economy",560,66),
        BALANCED("Balanced",704,43),
        HIGH("High",960,36);
        final String label;
        final int frameWidth,intervalMs;
        Quality(String label,int frameWidth,int intervalMs){
            this.label=label;this.frameWidth=frameWidth;this.intervalMs=intervalMs;
        }
    }
    final int color,width,marker,opacity,duration,bubble;
    final boolean smooth;
    final Quality quality;
    static SharedPreferences store(Context context){return context.getSharedPreferences("guide_settings",Context.MODE_PRIVATE);}
    static GuidePreferences read(Context context){return new GuidePreferences(store(context));}
    GuidePreferences(SharedPreferences prefs){
        color=0xff000000|prefs.getInt(COLOR,DEFAULT_COLOR);
        width=read(prefs,WIDTH,DEFAULT_WIDTH,5,45);
        marker=read(prefs,MARKER,DEFAULT_MARKER,8,34);
        opacity=read(prefs,OPACITY,DEFAULT_OPACITY,25,100);
        duration=read(prefs,DURATION,DEFAULT_DURATION,5,30);
        bubble=read(prefs,BUBBLE,DEFAULT_BUBBLE,36,68);
        smooth=prefs.getBoolean(SMOOTH,true);
        quality=Quality.values()[read(prefs,QUALITY,Quality.BALANCED.ordinal(),0,Quality.values().length-1)];
    }
    private static int read(SharedPreferences prefs,String key,int fallback,int min,int max){
        return Math.max(min,Math.min(max,prefs.getInt(key,fallback)));
    }
    static void reset(SharedPreferences prefs){
        prefs.edit().remove(COLOR).remove(WIDTH).remove(MARKER).remove(OPACITY).remove(DURATION)
            .remove(BUBBLE).remove(SMOOTH).remove(QUALITY).apply();
    }
}
