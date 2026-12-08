package cn.dayline.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputFilter;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Shared visual vocabulary for the new panels and dialogs. */
final class AppUi {
    final Context context;final Palette theme;
    AppUi(Context context,Palette theme){this.context=context;this.theme=theme;}
    int dp(float value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
    LinearLayout column(){LinearLayout box=new LinearLayout(context);box.setOrientation(LinearLayout.VERTICAL);return box;}
    LinearLayout row(){LinearLayout box=new LinearLayout(context);box.setGravity(Gravity.CENTER_VERTICAL);return box;}
    GradientDrawable shape(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    TextView text(String value,float size,int color){TextView t=new TextView(context);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setLineSpacing(dp(3),1.08f);return t;}
    TextView title(String value,float size){TextView t=text(value,size,theme.text);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    void gap(LinearLayout box,int height){box.addView(new View(context),new LinearLayout.LayoutParams(1,dp(height)));}
    void add(LinearLayout box,View view,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);box.addView(view,p);}
    LinearLayout card(){LinearLayout c=column();c.setPadding(dp(18),dp(18),dp(18),dp(18));c.setBackground(shape(theme.card,22,theme.line));return c;}
    TextView button(String label,boolean primary,Runnable action){
        TextView t=text(label,14,primary?theme.onAccent():theme.accent);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));t.setPadding(dp(12),dp(10),dp(12),dp(10));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf((theme.accent&0xFFFFFF)|0x22000000),shape(primary?theme.accent:theme.soft,14,0),null));t.setOnClickListener(v->action.run());t.setFocusable(true);return t;
    }
    EditText field(String hint,String value,int max,boolean multiline){
        EditText input=new EditText(context);input.setTextSize(14);input.setTextColor(theme.text);input.setHintTextColor(theme.muted);input.setHint(hint);input.setContentDescription(hint);input.setText(value);input.setPadding(dp(13),dp(12),dp(13),dp(12));input.setBackground(shape(theme.card,13,theme.line));input.setSingleLine(!multiline);input.setGravity(Gravity.TOP);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});if(multiline)input.setMinLines(3);return input;
    }
    ScrollView scroll(View content){ScrollView view=new ScrollView(context);view.setFillViewport(true);view.addView(content);return view;}
    AlertDialog.Builder dialog(String title){return new AlertDialog.Builder(new ContextThemeWrapper(context,theme.dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert)).setTitle(title);}
    void style(AlertDialog dialog){
        if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(theme.card,24,0));
        for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL})if(dialog.getButton(which)!=null)dialog.getButton(which).setTextColor(theme.accent);
    }
}
