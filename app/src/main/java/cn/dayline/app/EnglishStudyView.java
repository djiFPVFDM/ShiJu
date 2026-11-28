package cn.dayline.app;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Self-contained English screen. All answer keys come from the validated fixed asset. */
public final class EnglishStudyView extends LinearLayout {
    private final Palette theme;
    private final SharedPreferences prefs;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService loader=Executors.newSingleThreadExecutor();
    private final Random random=new Random();
    private EnglishCorpus corpus;
    private ScrollView scroll;
    private Dialog filterDialog;
    private String order,tense,clause,mode,displayDay;
    private EnglishCorpus.Lesson lesson;
    private EnglishCorpus.Passage passage;
    private boolean disposed,loading;
    private final Runnable dayCheck=new Runnable(){@Override public void run(){if(disposed)return;if(!day().equals(displayDay)&&corpus!=null){displayDay=day();selectLesson(false,true);selectPassage(false,true);draw(false);}main.postDelayed(this,30000);}};

    public EnglishStudyView(Context context,Palette theme,SharedPreferences prefs){
        super(context);this.theme=theme;this.prefs=prefs;setOrientation(VERTICAL);
        order=EnglishCorpus.cleanFilter(prefs.getString("english_order","all"),EnglishCorpus.ORDER_KEYS);
        tense=EnglishCorpus.cleanFilter(prefs.getString("english_tense","all"),EnglishCorpus.TENSE_KEYS);
        clause=EnglishCorpus.cleanFilter(prefs.getString("english_clause","all"),EnglishCorpus.CLAUSE_KEYS);
        mode="reading".equals(prefs.getString("english_mode","daily"))?"reading":"daily";
        displayDay=day();load();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();main.removeCallbacks(dayCheck);main.post(dayCheck);}
    @Override protected void onDetachedFromWindow(){disposed=true;main.removeCallbacksAndMessages(null);loader.shutdownNow();if(filterDialog!=null)filterDialog.dismiss();super.onDetachedFromWindow();}
    private void load(){
        if(loading||disposed)return;loading=true;removeAllViews();
        TextView t=text("正在准备英语学习内容…",14,theme.muted);t.setPadding(0,dp(30),0,0);addView(t);
        loader.execute(() -> {
            try{EnglishCorpus result=EnglishCorpus.load(getContext().getApplicationContext());main.post(() -> {if(disposed)return;loading=false;corpus=result;selectLesson(false,false);selectPassage(false,false);draw(false);});}
            catch(Exception e){main.post(() -> {if(disposed)return;loading=false;showError();});}
        });
    }
    private void showError(){
        removeAllViews();LinearLayout box=card();box.addView(heading("英语内容暂不可用",19));gap(box,12);
        TextView message=text("英语题库未能完整读取或校验，已暂停展示与判分。请重试，或重新安装完整安装包。",13,theme.muted);message.setLineSpacing(dp(5),1.1f);box.addView(message);gap(box,18);box.addView(button("重新读取",false,this::load));addView(box,new LayoutParams(-1,-2));
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private String day(){return new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date());}
    private String filterKey(){return order+"_"+tense+"_"+clause;}
    private String lessonKey(){return "english_lesson_v1_"+filterKey();}
    private String passageKey(){return "english_reading_v1";}
    private List<EnglishCorpus.Lesson> matching(){
        List<EnglishCorpus.Lesson> rows=new ArrayList<>();if(corpus==null)return rows;
        for(EnglishCorpus.Lesson l:corpus.lessons)if(EnglishSelection.matches(l.order,order)&&EnglishSelection.matches(l.tense,tense)&&EnglishSelection.matches(l.clause,clause))rows.add(l);return rows;
    }
    private void selectLesson(boolean refresh,boolean daily){
        List<EnglishCorpus.Lesson> rows=matching();if(rows.isEmpty()){lesson=null;return;}
        String key=lessonKey(),today=day();int index=-1;
        if(!refresh&&!daily&&today.equals(prefs.getString(key+"_date",""))){String id=prefs.getString(key+"_id","");for(int i=0;i<rows.size();i++)if(rows.get(i).id.equals(id)){index=i;break;}}
        if(refresh){int old=-1;if(lesson!=null)for(int i=0;i<rows.size();i++)if(rows.get(i).id.equals(lesson.id)){old=i;break;}index=EnglishSelection.randomIndex(random,rows.size(),old);}
        if(index<0)index=EnglishSelection.dailyIndex(today,filterKey(),rows.size());lesson=rows.get(index);
        prefs.edit().putString(key+"_date",today).putString(key+"_id",lesson.id).apply();
    }
    private void selectPassage(boolean refresh,boolean daily){
        List<EnglishCorpus.Passage> rows=corpus.reading;String key=passageKey(),today=day();int index=-1;
        if(!refresh&&!daily&&today.equals(prefs.getString(key+"_date",""))){String id=prefs.getString(key+"_id","");for(int i=0;i<rows.size();i++)if(rows.get(i).id.equals(id)){index=i;break;}}
        if(refresh){int old=-1;if(passage!=null)for(int i=0;i<rows.size();i++)if(rows.get(i).id.equals(passage.id)){old=i;break;}index=EnglishSelection.randomIndex(random,rows.size(),old);}
        if(index<0)index=EnglishSelection.dailyIndex(today,"reading",rows.size());passage=rows.get(index);
        prefs.edit().putString(key+"_date",today).putString(key+"_id",passage.id).apply();
    }
    private void draw(boolean preservePosition){
        if(disposed||corpus==null)return;int oldY=preservePosition&&scroll!=null?scroll.getScrollY():0;
        removeAllViews();scroll=new ScrollView(getContext());scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);addView(scroll,new LayoutParams(-1,-1));
        LinearLayout body=column();body.setPadding(0,dp(9),0,dp(18));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        body.addView(heading("每天一点英语",23));TextView intro=text("读懂一句话，也看懂它的结构。",12,theme.muted);add(body,intro,6);gap(body,16);
        LinearLayout tabs=row();tabs.setPadding(dp(4),dp(4),dp(4),dp(4));tabs.setBackground(shape(theme.soft,17));
        TextView daily=modeTab("每日英语",!"reading".equals(mode),() -> changeMode("daily"));TextView reading=modeTab("句型阅读","reading".equals(mode),() -> changeMode("reading"));
        tabs.addView(daily,new LayoutParams(0,dp(44),1));LayoutParams rp=new LayoutParams(0,dp(44),1);rp.leftMargin=dp(4);tabs.addView(reading,rp);body.addView(tabs);gap(body,17);
        if("reading".equals(mode))drawReading(body);else drawDaily(body);
        if(preservePosition&&oldY>0)scroll.post(() -> {if(!disposed&&scroll!=null)scroll.scrollTo(0,oldY);});
    }
    private void changeMode(String next){if(mode.equals(next))return;mode=next;prefs.edit().putString("english_mode",mode).apply();draw(false);}
    private void drawDaily(LinearLayout body){
        LinearLayout filters=card();filters.setPadding(dp(14),dp(12),dp(14),dp(12));
        filterRow(filters,"主句语序",order,EnglishCorpus.ORDER_KEYS,EnglishCorpus.ORDER_LABELS,"order");
        filterRow(filters,"主句时态",tense,EnglishCorpus.TENSE_KEYS,EnglishCorpus.TENSE_LABELS,"tense");
        filterRow(filters,"从句类型",clause,EnglishCorpus.CLAUSE_KEYS,EnglishCorpus.CLAUSE_LABELS,"clause");body.addView(filters);gap(body,9);
        TextView scope=text("三个条件同时筛选。时态与语序标签指主句；从句的时态见解析。",10,theme.muted);scope.setLineSpacing(dp(3),1.1f);body.addView(scope);gap(body,16);
        List<EnglishCorpus.Lesson> rows=matching();
        if(lesson==null){LinearLayout empty=card();empty.addView(heading("这个组合暂时没有例句",17));gap(empty,12);empty.addView(text("试着将一项设为「全部」，或清除筛选。",12,theme.muted));gap(empty,18);empty.addView(button("清除筛选",true,() -> {order=tense=clause="all";saveFilters();selectLesson(false,false);draw(false);}));body.addView(empty);return;}
        LinearLayout card=card();TextView meta=text("DAILY ENGLISH  ·  "+displayDay+"  ·  "+rows.size()+" 句可选",10,theme.accent);meta.setLetterSpacing(.04f);card.addView(meta);gap(card,18);
        TextView english=text(lesson.text,Math.min(30,prefs.getInt("font_size",26)),theme.text);english.setTypeface(Typeface.create("serif",Typeface.NORMAL));english.setLineSpacing(dp(7),1.12f);english.setTextIsSelectable(true);card.addView(english);gap(card,16);
        TextView tags=text(label(lesson.order,EnglishCorpus.ORDER_KEYS,EnglishCorpus.ORDER_LABELS)+" · "+label(lesson.tense,EnglishCorpus.TENSE_KEYS,EnglishCorpus.TENSE_LABELS)+" · "+label(lesson.clause,EnglishCorpus.CLAUSE_KEYS,EnglishCorpus.CLAUSE_LABELS),10,theme.muted);tags.setLineSpacing(dp(3),1.05f);card.addView(tags);gap(card,15);
        final String revealKey="english_reveal_"+lesson.id;boolean reveal=prefs.getBoolean(revealKey,false);
        card.addView(button(reveal?"收起译文与句型":"查看译文与句型",false,() -> {prefs.edit().putBoolean(revealKey,!prefs.getBoolean(revealKey,false)).apply();draw(true);}));
        if(reveal){gap(card,18);card.addView(heading("中文译文",12));add(card,prose(lesson.translation,15),7);gap(card,17);card.addView(heading("句型结构",12));add(card,prose(lesson.pattern,14),7);gap(card,17);card.addView(heading("语法说明",12));add(card,prose(lesson.explanation,13),7);}
        body.addView(card);gap(body,14);body.addView(button("换一句英语",true,() -> {selectLesson(true,false);draw(false);}));gap(body,8);
        LinearLayout actions=row();actions.addView(button("回到今日推荐",false,() -> {selectLesson(false,true);draw(false);}),new LayoutParams(0,dp(45),1));LayoutParams ap=new LayoutParams(0,dp(45),1);ap.leftMargin=dp(9);actions.addView(button("复制英文",false,this::copyLesson),ap);body.addView(actions);gap(body,10);
        TextView count=text("固定例句库 "+corpus.lessons.size()+" 句 · 完全离线",10,theme.muted);count.setGravity(Gravity.CENTER);body.addView(count);
    }
    private void filterRow(LinearLayout host,String caption,String selected,String[] keys,String[] names,String type){
        LinearLayout r=row();TextView label=text(caption,12,theme.muted);r.addView(label,new LayoutParams(dp(82),-2));
        TextView choose=text(label(selected,keys,names)+"  ▾",13,theme.text);choose.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);choose.setPadding(dp(6),0,dp(5),0);choose.setMinHeight(dp(45));click(choose,Color.TRANSPARENT,12,() -> chooseFilter(caption,keys,names,type));choose.setContentDescription(caption+"："+label(selected,keys,names));r.addView(choose,new LayoutParams(0,-2,1));host.addView(r,new LayoutParams(-1,-2));
    }
    private void chooseFilter(String title,String[] keys,String[] names,String type){
        String current="order".equals(type)?order:"tense".equals(type)?tense:clause;int chosen=0;for(int i=0;i<keys.length;i++)if(keys[i].equals(current))chosen=i;
        if(filterDialog!=null)filterDialog.dismiss();
        final Dialog picker=new Dialog(getContext());filterDialog=picker;picker.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout content=column();content.setPadding(dp(20),dp(21),dp(20),dp(14));content.setBackground(cardShape(24));
        content.addView(heading(title,19));gap(content,16);
        ScrollView options=new ScrollView(getContext());options.setVerticalScrollBarEnabled(false);
        LinearLayout list=column();options.addView(list,new ScrollView.LayoutParams(-1,-2));
        for(int i=0;i<names.length;i++){
            final int index=i;boolean selected=i==chosen;
            LinearLayout option=row();option.setMinimumHeight(dp(54));option.setPadding(dp(14),dp(10),dp(12),dp(10));
            TextView name=text(names[i],15,selected?theme.accent:theme.text);name.setGravity(Gravity.CENTER_VERTICAL);if(selected)name.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
            option.addView(name,new LayoutParams(0,-2,1));
            TextView check=text(selected?"✓":"",18,theme.accent);center(check);option.addView(check,new LayoutParams(dp(28),dp(30)));
            click(option,selected?theme.soft:Color.TRANSPARENT,13,() -> {if("order".equals(type))order=keys[index];else if("tense".equals(type))tense=keys[index];else clause=keys[index];saveFilters();selectLesson(false,false);picker.dismiss();draw(false);});
            option.setSelected(selected);option.setContentDescription(names[i]+(selected?"，已选择":""));
            list.addView(option,new LayoutParams(-1,-2));if(i<names.length-1)gap(list,4);
        }
        int screenHeight=getResources().getDisplayMetrics().heightPixels;
        int available=Math.max(dp(54),Math.min((int)(screenHeight*.58f),screenHeight-dp(200)));
        content.addView(options,new LayoutParams(-1,Math.min(names.length*dp(58),available)));gap(content,10);
        TextView cancel=button("取消",false,picker::dismiss);LayoutParams cancelParams=new LayoutParams(dp(84),dp(46));cancelParams.gravity=Gravity.END;content.addView(cancel,cancelParams);
        picker.setContentView(content);picker.setCanceledOnTouchOutside(true);picker.setOnDismissListener(d -> {if(filterDialog==picker)filterDialog=null;});
        Window window=picker.getWindow();if(window!=null){window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams attributes=window.getAttributes();attributes.dimAmount=theme.dark?.5f:.28f;window.setAttributes(attributes);}
        picker.show();if(window!=null)window.setLayout(Math.min(dp(420),getResources().getDisplayMetrics().widthPixels-dp(40)),WindowManager.LayoutParams.WRAP_CONTENT);
        final int selectedRow=chosen;options.post(() -> options.smoothScrollTo(0,Math.max(0,selectedRow*dp(58)-available/2+dp(29))));
    }
    private void saveFilters(){prefs.edit().putString("english_order",order).putString("english_tense",tense).putString("english_clause",clause).apply();}
    private void copyLesson(){if(lesson==null)return;ClipboardManager clipboard=(ClipboardManager)getContext().getSystemService(Context.CLIPBOARD_SERVICE);clipboard.setPrimaryClip(ClipData.newPlainText("每日英语",lesson.text));if(Build.VERSION.SDK_INT<33)toast("英文句子已复制");}
    private void drawReading(LinearLayout body){
        if(passage==null)return;
        TextView note=text("阅读题库独立选篇，不受每日英语筛选影响。先选择，再提交；答案附原文证据。",11,theme.muted);note.setLineSpacing(dp(4),1.1f);body.addView(note);gap(body,15);
        LinearLayout card=card();TextView meta=text("READING  ·  "+displayDay,10,theme.accent);meta.setLetterSpacing(.06f);card.addView(meta);gap(card,10);card.addView(heading(passage.title,19));gap(card,15);
        TextView passageText=prose(passage.text,18);passageText.setTypeface(Typeface.create("serif",Typeface.NORMAL));passageText.setTextIsSelectable(true);card.addView(passageText);body.addView(card);gap(body,16);
        int submittedCount=0,correctCount=0;
        for(EnglishCorpus.Question q:passage.questions){int s=selection(q);if(submitted(q)){submittedCount++;if(EnglishSelection.isCorrect(s,q.answerIndex,q.options.size()))correctCount++;}}
        TextView progress=text("已提交 "+submittedCount+" / "+passage.questions.size()+" 题"+(submittedCount>0?" · 答对 "+correctCount+" 题":""),11,theme.muted);body.addView(progress);gap(body,12);
        for(int i=0;i<passage.questions.size();i++){questionCard(body,passage.questions.get(i),i+1);gap(body,13);}
        boolean complete=submittedCount==passage.questions.size();
        if(complete){
            LinearLayout translated=card();translated.addView(heading("本篇已完成 · "+correctCount+" / "+passage.questions.size()+" 题正确",15));gap(translated,12);
            String key="english_read_translation_"+passage.id;boolean shown=prefs.getBoolean(key,false);
            translated.addView(button(shown?"收起全文译文":"查看全文译文",false,() -> {prefs.edit().putBoolean(key,!prefs.getBoolean(key,false)).apply();draw(true);}));
            if(shown){gap(translated,13);translated.addView(prose(passage.translation,14));}
            gap(translated,10);translated.addView(button("重新练习本篇",false,() -> {SharedPreferences.Editor editor=prefs.edit();for(EnglishCorpus.Question q:passage.questions){String k=answerKey(q);editor.remove(k+"_selected").remove(k+"_submitted");}editor.remove(key).apply();draw(false);}));body.addView(translated);gap(body,15);
        }else{TextView hint=text("完成本篇全部题目后，可展开全文译文。",10,theme.muted);body.addView(hint);gap(body,14);}
        body.addView(button("换一篇阅读",true,() -> {selectPassage(true,false);draw(false);}));gap(body,7);body.addView(button("回到今日阅读",false,() -> {selectPassage(false,true);draw(false);}));gap(body,9);
        TextView total=text("固定阅读库 "+corpus.reading.size()+" 篇 · 进度仅保存在本机",10,theme.muted);total.setGravity(Gravity.CENTER);body.addView(total);
    }
    private void questionCard(LinearLayout body,EnglishCorpus.Question q,int ordinal){
        LinearLayout card=card();card.addView(heading(ordinal+". "+q.prompt,16));gap(card,13);
        int selected=selection(q);boolean submitted=submitted(q);
        for(int i=0;i<q.options.size();i++){
            final int index=i;boolean chosen=selected==i;boolean correct=submitted&&i==q.answerIndex;
            String marker=String.valueOf((char)('A'+i))+". ";
            if(correct)marker="✓ "+marker;else if(submitted&&chosen)marker="× "+marker;
            TextView option=text(marker+q.options.get(i),14,chosen||correct?theme.accent:theme.text);option.setLineSpacing(dp(3),1.05f);option.setGravity(Gravity.CENTER_VERTICAL);option.setMinHeight(dp(48));option.setPadding(dp(13),dp(10),dp(13),dp(10));
            if(!submitted){click(option,chosen?theme.soft:Color.TRANSPARENT,12,() -> {prefs.edit().putInt(answerKey(q)+"_selected",index).apply();draw(true);});}
            else{option.setBackground(shape(chosen||correct?theme.soft:Color.TRANSPARENT,12));option.setFocusable(true);}
            option.setContentDescription(marker+q.options.get(i)+(chosen?"，已选择":"")+(correct?"，正确答案":""));option.setSelected(chosen);card.addView(option,new LayoutParams(-1,-2));gap(card,4);
        }
        gap(card,9);
        if(submitted){
            boolean correct=EnglishSelection.isCorrect(selected,q.answerIndex,q.options.size());
            TextView result=heading(correct?"回答正确":"本题答错 · 正确答案 "+(char)('A'+q.answerIndex),14);result.setTextColor(theme.accent);card.addView(result);gap(card,10);
            card.addView(prose("正确答案："+(char)('A'+q.answerIndex)+". "+q.options.get(q.answerIndex),13));gap(card,10);
            card.addView(heading("原文证据",11));add(card,prose(q.evidence,14),6);gap(card,10);card.addView(heading("答案解析",11));add(card,prose(q.explanation,13),6);
        }else{
            TextView submit=button("提交本题",selected>=0,() -> {int value=selection(q);if(value<0){toast("请先选择一个选项");return;}if(!EnglishSelection.validAnswer(value,q.answerIndex,q.options.size())){toast("题目校验失败，未进行判分");return;}prefs.edit().putBoolean(answerKey(q)+"_submitted",true).apply();draw(true);});
            if(selected<0){submit.setAlpha(.65f);submit.setContentDescription("提交本题，请先选择一个选项");}card.addView(submit);
        }
        body.addView(card);
    }
    private String answerKey(EnglishCorpus.Question q){return "english_answer_v"+corpus.version+"_"+passage.id+"_"+q.id;}
    private int selection(EnglishCorpus.Question q){int selected=prefs.getInt(answerKey(q)+"_selected",-1);return selected>=0&&selected<q.options.size()?selected:-1;}
    private boolean submitted(EnglishCorpus.Question q){return selection(q)>=0&&prefs.getBoolean(answerKey(q)+"_submitted",false);}
    private TextView prose(String value,float size){TextView t=text(value,size,theme.text);t.setLineSpacing(dp(6),1.1f);return t;}
    private TextView text(String value,float size,int color){TextView t=new TextView(getContext());t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(true);return t;}
    private TextView heading(String value,float size){TextView t=text(value,size,theme.text);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private LinearLayout column(){LinearLayout box=new LinearLayout(getContext());box.setOrientation(VERTICAL);return box;}
    private LinearLayout row(){LinearLayout box=new LinearLayout(getContext());box.setOrientation(HORIZONTAL);box.setGravity(Gravity.CENTER_VERTICAL);return box;}
    private LinearLayout card(){LinearLayout box=column();box.setPadding(dp(19),dp(19),dp(19),dp(19));box.setBackground(cardShape(21));return box;}
    private void gap(LinearLayout host,int value){host.addView(new View(getContext()),new LayoutParams(1,dp(value)));}
    private void add(LinearLayout host,View child,int top){LayoutParams p=new LayoutParams(-1,-2);p.topMargin=dp(top);host.addView(child,p);}
    private GradientDrawable shape(int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private GradientDrawable cardShape(float radius){GradientDrawable d=shape(theme.card,radius);d.setStroke(dp(1),theme.line);return d;}
    private void click(View view,int fill,float radius,Runnable action){int ripple=(theme.accent&0x00FFFFFF)|(theme.dark?0x33000000:0x1F000000);view.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),shape(fill,radius),null));view.setClickable(true);view.setFocusable(true);view.setOnClickListener(v -> action.run());}
    private void center(TextView view){view.setGravity(Gravity.CENTER);view.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);view.setIncludeFontPadding(false);}
    private TextView modeTab(String value,boolean selected,Runnable action){TextView t=text(value,14,selected?theme.accent:theme.muted);center(t);t.setTypeface(Typeface.DEFAULT,selected?Typeface.BOLD:Typeface.NORMAL);t.setPadding(dp(8),dp(8),dp(8),dp(8));click(t,selected?theme.card:Color.TRANSPARENT,13,action);t.setSelected(selected);t.setContentDescription(value+(selected?"，已选择":""));return t;}
    private TextView button(String value,boolean primary,Runnable action){TextView t=text(value,14,primary?theme.onAccent():theme.accent);center(t);t.setPadding(dp(12),dp(10),dp(12),dp(10));t.setMinHeight(dp(46));click(t,primary?theme.accent:theme.soft,14,action);return t;}
    private String label(String key,String[] keys,String[] labels){return EnglishCorpus.label(key,keys,labels);}
    private void toast(String message){Toast.makeText(getContext(),message,Toast.LENGTH_SHORT).show();}
}
