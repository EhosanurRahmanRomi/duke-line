package dev.dukeline;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.Locale;

public final class SettingsActivity extends Activity {
    private static final int[] COLORS={GuidePreferences.DEFAULT_COLOR,0xff75e7ff,0xffffcf74,0xffff84b0,0xffffffff};
    private static final String[] COLOR_NAMES={"Lime","Cyan","Amber","Pink","White"};
    private SharedPreferences prefs;
    private BoardView preview;
    private LinearLayout swatches;
    private TextView colorValue;
    private int color;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        prefs=GuidePreferences.store(this);
        build();
    }
    @Override protected void onStart(){
        super.onStart();
        OverlayService.settingsVisible(true);
    }
    @Override protected void onStop(){
        OverlayService.settingsVisible(false);
        super.onStop();
    }
    private int dp(float value){return Palette.dp(this,value);}
    private LinearLayout column(){
        LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;
    }
    private void add(LinearLayout parent,View view,int top,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));
        lp.topMargin=dp(top);parent.addView(view,lp);
    }
    private void build(){
        GuidePreferences current=new GuidePreferences(prefs);color=current.color;
        LinearLayout root=column();root.setBackgroundColor(Palette.INK);
        root.setOnApplyWindowInsetsListener((v,in)->{
            v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),
                in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());return in;
        });
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16),0,dp(16),0);
        TextView back=Palette.button(this,"‹",false,this::finish);back.setContentDescription("Back");
        header.addView(back,new LinearLayout.LayoutParams(dp(44),dp(42)));
        TextView heading=Palette.text(this,"Guide settings",26,Palette.PAPER,true);
        LinearLayout.LayoutParams title=new LinearLayout.LayoutParams(-1,-2);title.leftMargin=dp(13);
        header.addView(heading,title);add(root,header,0,56);

        boolean wide=getResources().getConfiguration().screenWidthDp>getResources().getConfiguration().screenHeightDp;
        LinearLayout body=new LinearLayout(this);body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        preview=new BoardView(this);preview.picture=BoardView.practice();
        preview.route=new Field(480,248,308,220).aim(588,218,false);
        preview.setContentDescription("Preview of the line and drop marker");
        preview.setBackground(Palette.box(this,0xff182b26,Palette.BORDER,16));preview.setClipToOutline(true);
        LinearLayout previewCard=column();previewCard.setPadding(dp(16),0,dp(16),0);
        add(previewCard,Palette.text(this,"Live preview",14,Palette.MUTED,true),4,-2);
        add(previewCard,preview,7,wide?152:110);
        body.addView(previewCard,wide?new LinearLayout.LayoutParams(0,-2,.82f):new LinearLayout.LayoutParams(-1,-2));

        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        body.addView(scroll,wide?new LinearLayout.LayoutParams(0,-1,1.18f):new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout controls=column();controls.setPadding(dp(16),dp(wide?4:10),dp(16),dp(20));
        scroll.addView(controls);
        LinearLayout appearance=section(controls,"Appearance",0);
        colorValue=Palette.text(this,"",14,Palette.PAPER,true);add(appearance,colorValue,0,-2);
        swatches=new LinearLayout(this);add(appearance,swatches,7,44);refreshColors();
        slider(appearance,"Line width",GuidePreferences.WIDTH,5,45,current.width,
            value->String.format(Locale.US,"%.1f dp",value*.1));
        slider(appearance,"Drop marker diameter",GuidePreferences.MARKER,8,34,current.marker,value->value+" dp");
        slider(appearance,"Guide opacity",GuidePreferences.OPACITY,25,100,current.opacity,value->value+"%");
        Switch smooth=new Switch(this);smooth.setText("Smooth edges");smooth.setTextColor(Palette.PAPER);
        smooth.setTextSize(14);smooth.setChecked(current.smooth);
        smooth.setOnCheckedChangeListener((v,enabled)->{prefs.edit().putBoolean(GuidePreferences.SMOOTH,enabled).apply();refreshPreview();});
        add(appearance,smooth,6,46);
        LinearLayout gameplay=section(controls,"Gameplay",14);
        add(gameplay,Palette.text(this,"Tracking quality",14,Palette.PAPER,true),0,-2);
        qualityControls(gameplay,current);
        slider(gameplay,"Guide duration",GuidePreferences.DURATION,5,30,current.duration,value->value+" s");
        slider(gameplay,"Floating circle size",GuidePreferences.BUBBLE,36,68,current.bubble,value->value+" dp");
        add(controls,Palette.button(this,"Reset to defaults",false,()->{
            GuidePreferences.reset(prefs);build();
        }),14,44);
        setContentView(root);
    }
    private LinearLayout section(LinearLayout parent,String label,int top){
        LinearLayout section=column();
        int p=dp(13);section.setPadding(p,p,p,p);
        section.setBackground(Palette.box(this,Palette.PANEL,Palette.BORDER,17));
        add(parent,section,top,-2);
        add(section,Palette.text(this,label,19,Palette.PAPER,true),0,-2);
        View spacing=new View(this);add(section,spacing,0,12);
        return section;
    }
    private void refreshPreview(){
        preview.preferences=new GuidePreferences(prefs);
        preview.invalidate();
    }
    private void refreshColors(){
        swatches.removeAllViews();colorValue.setText(String.format(Locale.US,"Guide color  #%06X",color&0xffffff));
        for(int i=0;i<COLORS.length;i++){
            int value=COLORS[i];boolean selected=value==color;
            TextView swatch=Palette.text(this,selected?"✓":"",16,luminanceInk(value),true);
            swatch.setGravity(Gravity.CENTER);swatch.setSelected(selected);
            swatch.setContentDescription(COLOR_NAMES[i]+(selected?", selected":""));
            swatch.setBackground(Palette.box(this,value,selected?Palette.PAPER:0,8));
            swatch.setOnClickListener(v->setColor(value));
            swatch.setFocusable(true);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.rightMargin=dp(5);
            swatches.addView(swatch,lp);
        }
        TextView custom=Palette.button(this,"+",false,this::customColor);
        custom.setContentDescription("Custom color");
        swatches.addView(custom,new LinearLayout.LayoutParams(dp(43),-1));
    }
    private int luminanceInk(int rgb){return Color.luminance(rgb)>.36?Palette.INK:Palette.PAPER;}
    private void setColor(int rgb){
        color=rgb;prefs.edit().putInt(GuidePreferences.COLOR,rgb).apply();refreshColors();refreshPreview();
    }
    private void customColor(){
        LinearLayout holder=column();holder.setPadding(dp(20),dp(4),dp(20),0);
        EditText input=new EditText(this);input.setSingleLine();input.setHint("#RRGGBB");
        input.setContentDescription("Hex color");
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        input.setText(String.format(Locale.US,"#%06X",color&0xffffff));input.selectAll();
        holder.addView(input,new LinearLayout.LayoutParams(-1,-2));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Custom guide color")
            .setView(holder).setNegativeButton("Cancel",null).setPositiveButton("Apply",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button->{
            String rgb=input.getText().toString().trim().replaceFirst("^#","");
            if(!rgb.matches("[0-9a-fA-F]{6}")){input.setError("Enter six hex digits");return;}
            setColor(0xff000000|Integer.parseInt(rgb,16));dialog.dismiss();
        }));
        dialog.show();
    }
    private interface Format{String text(int value);}
    private void slider(LinearLayout parent,String label,String key,int min,int max,int initial,Format format){
        TextView title=Palette.text(this,label,14,Palette.PAPER,true);
        TextView value=Palette.text(this,format.text(initial),13,Palette.MINT,true);
        LinearLayout labels=new LinearLayout(this);labels.setGravity(Gravity.CENTER_VERTICAL);
        labels.addView(title,new LinearLayout.LayoutParams(0,-2,1));labels.addView(value);
        add(parent,labels,12,-2);
        SeekBar bar=new SeekBar(this);bar.setMax(max-min);bar.setProgress(initial-min);
        bar.setProgressTintList(ColorStateList.valueOf(Palette.MINT));bar.setThumbTintList(ColorStateList.valueOf(Palette.MINT));
        bar.setContentDescription(label+" "+format.text(initial));add(parent,bar,0,33);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onProgressChanged(SeekBar seek,int progress,boolean fromUser){
                if(!fromUser)return;
                int chosen=min+progress;String text=format.text(chosen);value.setText(text);
                seek.setContentDescription(label+" "+text);
                prefs.edit().putInt(key,chosen).apply();refreshPreview();
            }
            @Override public void onStartTrackingTouch(SeekBar seek){}
            @Override public void onStopTrackingTouch(SeekBar seek){}
        });
    }
    private void qualityControls(LinearLayout parent,GuidePreferences current){
        RadioGroup choices=new RadioGroup(this);choices.setOrientation(LinearLayout.HORIZONTAL);
        add(parent,choices,2,46);
        TextView detail=Palette.text(this,qualityDetail(current.quality),13,Palette.MUTED,false);
        add(parent,detail,0,-2);
        for(GuidePreferences.Quality quality:GuidePreferences.Quality.values()){
            RadioButton button=new RadioButton(this);button.setId(View.generateViewId());button.setText(quality.label);
            button.setButtonTintList(ColorStateList.valueOf(Palette.MINT));button.setTextColor(Palette.PAPER);
            button.setTypeface(Typeface.DEFAULT);button.setTextSize(13);button.setSingleLine();
            choices.addView(button,new RadioGroup.LayoutParams(0,-1,1));
            if(quality==current.quality)choices.check(button.getId());
            button.setOnClickListener(v->{
                prefs.edit().putInt(GuidePreferences.QUALITY,quality.ordinal()).apply();
                detail.setText(qualityDetail(quality));
            });
        }
    }
    private String qualityDetail(GuidePreferences.Quality quality){
        switch(quality){
            case ECONOMY:return "Lower capture resolution and fewer updates.";
            case HIGH:return "More image detail and faster updates. Uses more battery.";
            default:return "Middle setting for image detail and battery use.";
        }
    }
}
