package cn.dayline.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int PICK_IMAGE=401, EXPORT_FAVORITES=402, EXPORT_BACKUP=403, IMPORT_BACKUP=404, EXPORT_POSTER=405;
    private static final String[] KEYS={"all","i","d","k","e","a","b","c","h","f","j","l","g"};
    private static final String[] NAMES={"全部","诗词","文学","哲学","原创","动画","漫画","游戏","影视","网络","音乐","趣味","其他"};
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ArrayDeque<Integer> history=new ArrayDeque<>();
    private final java.util.Map<String,Integer> counts=new java.util.HashMap<>();
    private SharedPreferences prefs;
    private LibraryStore library;
    private String pendingPoster="";
    private PosterDialog activePoster;
    private final Runnable widgetRefresh=()->QuoteWidget.refresh(this);
    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener=(preferences,key)->{
        if(key==null||key.equals("favorites")||key.equals("theme")||key.equals("system_theme")||key.startsWith("custom_")){main.removeCallbacks(widgetRefresh);main.postDelayed(widgetRefresh,150);}
    };
    private QuoteRepository repository;
    private Quote current;
    private Palette theme;
    private FrameLayout root;
    private LinearLayout content,screen;
    private SceneView scene;
    private Bitmap photo;
    private TextView quoteText,sourceText,categoryText,refreshText,statusText,favoriteLabel,dateText,quoteNote;
    private IconView favoriteIcon;
    private String category="all",page="home",activeDay="";
    private int request=0,imageRequest=0;
    private boolean dead=false,loading=false,ready=false;
    private String error="";
    private final Runnable midnightCheck=new Runnable() {
        @Override public void run() { if(dead) return; checkDate(); main.postDelayed(this,30000); }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("shiju",MODE_PRIVATE);
        library=new LibraryStore(prefs);prefs.registerOnSharedPreferenceChangeListener(preferenceListener);
        category=prefs.getString("category","all");
        if(!validCategory(category)) category="all";
        if(state!=null){page=state.getString("page","home");pendingPoster=state.getString("pendingPoster","");}
        if(!"home".equals(page) && !"english".equals(page) && !"favorites".equals(page) && !"appearance".equals(page)&&!"search".equals(page)) page="home";
        final int restoredId=state!=null&&"home".equals(page)?state.getInt("current_id",0):0;
        activeDay=dayKey();
        render();
        loadPhoto(false);
        worker.execute(() -> {
            try {
                QuoteRepository repo=new QuoteRepository(getApplicationContext());
                java.util.Map<String,Integer> map=new java.util.HashMap<>();
                for(String k:KEYS) map.put(k,repo.count(k));
                int initialId=getIntent().getIntExtra("quote_id",restoredId);Quote requested=initialId<0?library.customById(initialId):repo.byId(initialId);getIntent().removeExtra("quote_id");
                main.post(() -> { if(dead) {workerClose(repo);return;} repository=repo;counts.putAll(map);ready=true;if(requested!=null)openQuote(requested);else{render();loadQuote(false,false);} });
            } catch(Exception e) {
                main.post(() -> {if(dead)return;error="词库未能打开，请重新启动应用。";ready=false;render();});
            }
        });
        main.postDelayed(midnightCheck,30000);
    }

    private void workerClose(QuoteRepository r) { try {r.close();}catch(Exception ignored){} }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("page",page);b.putString("pendingPoster",pendingPoster);b.putInt("current_id",current==null?0:current.id); }
    @Override protected void onResume() {super.onResume();if(prefs!=null){checkDate();updateQuoteViews();if(ready&&"favorites".equals(page))render();}}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);int id=intent.getIntExtra("quote_id",0);if(ready&&id>0){intent.removeExtra("quote_id");worker.execute(()->{Quote q=repository.byId(id);main.post(()->{if(!dead&&q!=null)openQuote(q);});});}}
    private void checkDate() {
        if(!activeDay.equals(dayKey())) {activeDay=dayKey();history.clear();if(dateText!=null)dateText.setText(dateLabel());if("english".equals(page))render();if(ready)loadQuote(false,false);}
    }
    @Override protected void onDestroy() {
        dead=true; main.removeCallbacksAndMessages(null);if(activePoster!=null)activePoster.close();if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener);
        if(repository!=null) {QuoteRepository old=repository;worker.execute(() -> workerClose(old));}
        worker.shutdown();super.onDestroy();
    }
    private String dayKey(){return new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date());}
    private String dateLabel(){return new SimpleDateFormat("M 月 d 日 · EEEE",Locale.CHINA).format(new Date());}
    private boolean validCategory(String k){for(String s:KEYS)if(s.equals(k))return true;return false;}
    private String categoryName(String k){if("personal".equals(k))return "我的摘抄";for(int i=0;i<KEYS.length;i++)if(KEYS[i].equals(k))return NAMES[i];return "其他";}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private String number(int n){return NumberFormat.getIntegerInstance(Locale.CHINA).format(n);}
    private Palette chosenTheme(){
        return Palette.resolve(this,prefs);
    }
    private void render() {
        if(dead)return;
        theme=chosenTheme();
        root=new FrameLayout(this);
        scene=new SceneView(this);root.addView(scene,new FrameLayout.LayoutParams(-1,-1));
        configureScene();
        content=column();
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(getResources().getConfiguration().screenWidthDp>=680?dp(680):-1,-1,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        root.addView(content,cp);
        root.setOnApplyWindowInsetsListener((v,insets) -> {
            int left=insets.getSystemWindowInsetLeft(),right=insets.getSystemWindowInsetRight();
            content.setPadding(dp(22)+left,insets.getSystemWindowInsetTop()+dp(5),dp(22)+right,insets.getSystemWindowInsetBottom());
            return insets;
        });
        int flags=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if(!theme.dark && Build.VERSION.SDK_INT>=23)flags|=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if(!theme.dark && Build.VERSION.SDK_INT>=26)flags|=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
        getWindow().setStatusBarColor(Color.TRANSPARENT);getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT<23)getWindow().setStatusBarColor(0xFF34303E);
        if(Build.VERSION.SDK_INT<26)getWindow().setNavigationBarColor(0xFF34303E);
        if(Build.VERSION.SDK_INT>=29){getWindow().setNavigationBarContrastEnforced(false);getWindow().setStatusBarContrastEnforced(false);}
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        addHeader();
        screen=column();content.addView(screen,new LinearLayout.LayoutParams(-1,0,1));
        if("english".equals(page)) screen.addView(new EnglishStudyView(this,theme,prefs),new LinearLayout.LayoutParams(-1,-1));
        else if("favorites".equals(page)) buildFavorites();
        else if("search".equals(page))screen.addView(new LibraryView(this,theme,prefs,repository,true),new LinearLayout.LayoutParams(-1,-1));
        else if("appearance".equals(page)) buildAppearance();
        else buildHome();
        addBottom();setContentView(root);root.requestApplyInsets();
    }
    private void configureScene(){if(scene!=null)scene.configure(theme,prefs.getString("background","glow"),photo,prefs.getInt("shade",40));}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String s,float size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(true);return t;
    }
    private TextView title(String s,float size){TextView t=text(s,size,theme.text);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private TextView centeredLabel(String s,float size,int color){
        TextView t=text(s,size,color);t.setGravity(Gravity.CENTER);t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);t.setIncludeFontPadding(false);t.setSingleLine(true);return t;
    }
    private GradientDrawable shape(int fill,float radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private void clickable(View v,int fill,float radius,Runnable r){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(theme.dark?0x22FFFFFF:0x147863A6),shape(fill,radius,0),null));
        v.setClickable(true);v.setFocusable(true);v.setOnClickListener(w -> r.run());
    }
    private void gap(LinearLayout l,int h){l.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private void marginAdd(LinearLayout l,View v,int h,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,h<0?h:dp(h));p.topMargin=dp(top);l.addView(v,p);}
    private LinearLayout card(){LinearLayout c=column();c.setPadding(dp(20),dp(20),dp(20),dp(20));c.setBackground(shape(theme.card,25,theme.line));return c;}
    private LinearLayout action(String icon,String label,int color,Runnable run){
        LinearLayout b=row();b.setGravity(Gravity.CENTER);b.setMinimumHeight(dp(48));b.setPadding(dp(8),dp(4),dp(8),dp(4));
        IconView iv=new IconView(this,icon,color);b.addView(iv,new LinearLayout.LayoutParams(dp(19),dp(19)));
        if(label!=null && !label.isEmpty()){TextView t=centeredLabel(label,13,color);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.leftMargin=dp(7);b.addView(t,p);}
        b.setContentDescription(label);clickable(b,Color.TRANSPARENT,14,run);return b;
    }
    private LinearLayout filledButton(String label,String icon,Runnable run){
        LinearLayout b=row();b.setGravity(Gravity.CENTER);b.setMinimumHeight(dp(56));
        int onAccent=theme.onAccent();
        if(icon!=null)b.addView(new IconView(this,icon,onAccent),new LinearLayout.LayoutParams(dp(21),dp(21)));
        TextView t=text(label,16,onAccent);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.leftMargin=dp(10);b.addView(t,p);
        clickable(b,theme.accent,18,run);b.setContentDescription(label);return b;
    }
    private void addHeader(){
        LinearLayout h=row();h.setPadding(0,dp(10),0,dp(14));
        FrameLayout mark=new FrameLayout(this);mark.setBackground(shape(theme.accent,13,0));
        IconView q=new IconView(this,"quote",theme.onAccent());FrameLayout.LayoutParams qi=new FrameLayout.LayoutParams(dp(23),dp(23),Gravity.CENTER);mark.addView(q,qi);
        h.addView(mark,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout titles=column();LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1);tp.leftMargin=dp(12);h.addView(titles,tp);
        TextView brand=title("拾句",24);brand.setLetterSpacing(.09f);titles.addView(brand);
        TextView tag=text("让一句话，陪你过今天",11,theme.muted);titles.addView(tag);
        LinearLayout info=action("info","关于",theme.muted,this::showAbout);h.addView(info,new LinearLayout.LayoutParams(dp(76),dp(48)));
        content.addView(h,new LinearLayout.LayoutParams(-1,-2));
    }
    private void addBottom(){
        LinearLayout bottom=row();bottom.setBaselineAligned(false);bottom.setPadding(dp(7),dp(7),dp(7),dp(7));bottom.setBackground(shape(theme.card,25,theme.line));
        String[] ids={"home","english","favorites","appearance"},labels={"一言","英语","收藏","外观"},icons={"quote","book","heart","tune"};
        for(int i=0;i<ids.length;i++){
            final String target=ids[i];boolean selected=page.equals(target)||("search".equals(page)&&i==0);
            LinearLayout tab=column();tab.setGravity(Gravity.CENTER);tab.setMinimumHeight(dp(55));
            IconView iv=new IconView(this,icons[i],selected?theme.accent:theme.muted);iv.setFilled(selected && i==2);LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(22),dp(22));iconParams.gravity=Gravity.CENTER_HORIZONTAL;tab.addView(iv,iconParams);
            TextView label=centeredLabel(labels[i],11,selected?theme.accent:theme.muted);LinearLayout.LayoutParams labelParams=new LinearLayout.LayoutParams(-1,-2);labelParams.topMargin=dp(4);tab.addView(label,labelParams);
            clickable(tab,selected?theme.soft:Color.TRANSPARENT,17,() -> navigate(target));tab.setContentDescription(labels[i]);tab.setSelected(selected);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(58),1);if(i>0)p.leftMargin=dp(8);bottom.addView(tab,p);
        }
        LinearLayout.LayoutParams navp=new LinearLayout.LayoutParams(-1,-2);navp.topMargin=dp(8);navp.bottomMargin=dp(8);content.addView(bottom,navp);
    }
    private void navigate(String target){
        if(page.equals(target))return;
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
        page=target;render();
    }
    void showHome(){navigate("home");}
    void openQuote(Quote quote){
        if(dead)return;++request;loading=false;current=quote;category="all";history.clear();library.remember(quote.id);prefs.edit().putString("category",category).apply();page="home";render();
    }
    private ScrollView scroller(LinearLayout host){
        ScrollView s=new ScrollView(this);s.setFillViewport(true);s.setClipToPadding(false);s.setVerticalScrollBarEnabled(false);
        host.addView(s,new LinearLayout.LayoutParams(-1,-1));return s;
    }
    private void buildHome(){
        ScrollView scroll=scroller(screen);LinearLayout box=column();box.setPadding(0,dp(9),0,dp(12));scroll.addView(box,new ScrollView.LayoutParams(-1,-1));
        LinearLayout dateRow=row();TextView heading=title("今日一言",23);dateRow.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        dateText=text(dateLabel(),11,theme.muted);dateRow.addView(dateText);box.addView(dateRow);
        gap(box,17);
        HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);hs.setClipToPadding(false);
        LinearLayout chips=row();
        for(int i=0;i<KEYS.length;i++){
            final String key=KEYS[i];boolean selected=key.equals(category);
            TextView chip=text(NAMES[i],12,selected?theme.onAccent():theme.muted);chip.setGravity(Gravity.CENTER);chip.setPadding(dp(15),0,dp(15),0);
            clickable(chip,selected?theme.accent:theme.card,18,() -> {if(category.equals(key))return;category=key;prefs.edit().putString("category",key).apply();history.clear();current=null;render();loadQuote(false,false);});
            chip.setSelected(selected);chip.setContentDescription(NAMES[i]+"分类");LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(36));p.rightMargin=dp(8);chips.addView(chip,p);
            if(selected)chip.post(() -> hs.smoothScrollTo(Math.max(0,chip.getLeft()-dp(20)),0));
        }
        hs.addView(chips);box.addView(hs,new LinearLayout.LayoutParams(-1,dp(38)));gap(box,20);
        LinearLayout quoteCard=card();quoteCard.setPadding(dp(25),dp(22),dp(25),dp(14));quoteCard.setMinimumHeight(dp(310));
        LinearLayout.LayoutParams qc=new LinearLayout.LayoutParams(-1,0,1);box.addView(quoteCard,qc);
        LinearLayout meta=row();IconView qi=new IconView(this,"quote",theme.accent);meta.addView(qi,new LinearLayout.LayoutParams(dp(29),dp(29)));
        categoryText=text("",10,theme.accent);categoryText.setLetterSpacing(.12f);categoryText.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);meta.addView(categoryText,new LinearLayout.LayoutParams(0,-2,1));quoteCard.addView(meta);gap(quoteCard,19);
        LinearLayout quoteArea=column();quoteArea.setGravity(Gravity.CENTER_VERTICAL);quoteCard.addView(quoteArea,new LinearLayout.LayoutParams(-1,0,1));
        quoteText=text("正在打开一整座句子图书馆…",prefs.getInt("font_size",26),theme.text);
        quoteText.setLineSpacing(dp(9),1.12f);quoteText.setTextIsSelectable(true);
        if(prefs.getBoolean("serif",true))quoteText.setTypeface(Typeface.create("serif",Typeface.NORMAL));
        quoteArea.addView(quoteText,new LinearLayout.LayoutParams(-1,-2));gap(quoteArea,20);
        sourceText=text("",12,theme.muted);sourceText.setGravity(Gravity.RIGHT);sourceText.setLineSpacing(dp(4),1.1f);quoteArea.addView(sourceText,new LinearLayout.LayoutParams(-1,-2));
        quoteNote=text("",12,theme.muted);quoteNote.setMaxLines(3);quoteNote.setEllipsize(android.text.TextUtils.TruncateAt.END);quoteNote.setPadding(0,dp(14),0,0);quoteNote.setOnClickListener(v->editCurrentNote());quoteArea.addView(quoteNote,new LinearLayout.LayoutParams(-1,-2));gap(quoteCard,22);
        View divider=new View(this);divider.setBackgroundColor(theme.line);quoteCard.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));gap(quoteCard,6);
        LinearLayout actions=row();
        LinearLayout fav=action("heart","收藏",theme.muted,this::toggleFavorite);
        favoriteIcon=(IconView)fav.getChildAt(0);favoriteLabel=(TextView)fav.getChildAt(1);
        actions.addView(fav,new LinearLayout.LayoutParams(0,dp(48),1));
        actions.addView(action("copy","复制",theme.muted,this::copyCurrent),new LinearLayout.LayoutParams(0,dp(48),1));
        actions.addView(action("share","分享",theme.muted,this::shareCurrent),new LinearLayout.LayoutParams(0,dp(48),1));quoteCard.addView(actions);
        gap(box,16);
        LinearLayout refreshRow=row();
        LinearLayout previous=action("back","",theme.accent,this::previousQuote);previous.setContentDescription("上一句");previous.setBackground(shape(theme.card,18,theme.line));
        refreshRow.addView(previous,new LinearLayout.LayoutParams(dp(56),dp(56)));
        LinearLayout refresh=filledButton("换一句","refresh",() -> loadQuote(true,false));refreshText=(TextView)refresh.getChildAt(1);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,dp(56),1);rp.leftMargin=dp(10);refreshRow.addView(refresh,rp);box.addView(refreshRow);
        gap(box,10);statusText=text("",10,theme.muted);statusText.setGravity(Gravity.CENTER);statusText.setPadding(0,dp(3),0,dp(3));box.addView(statusText);
        TextView reset=text("回到今日推荐",11,theme.accent);reset.setGravity(Gravity.CENTER);reset.setMinimumHeight(dp(38));clickable(reset,Color.TRANSPARENT,12,() -> loadQuote(false,true));box.addView(reset);
        LinearLayout tools=row();tools.addView(action("search","找句子",theme.accent,()->navigate("search")),new LinearLayout.LayoutParams(0,dp(48),1));tools.addView(action("edit","写感想",theme.accent,this::editCurrentNote),new LinearLayout.LayoutParams(0,dp(48),1));tools.addView(action("image","做海报",theme.accent,this::showPoster),new LinearLayout.LayoutParams(0,dp(48),1));box.addView(tools);
        updateQuoteViews();
    }
    private void updateQuoteViews(){
        if(!"home".equals(page)||quoteText==null)return;
        if(current!=null){
            quoteText.setText(current.text);
            float base=prefs.getInt("font_size",26);if(current.text.length()>80)base=Math.max(18,base-4);else if(current.text.length()>48)base=Math.max(20,base-2);
            quoteText.setTextSize(base);sourceText.setText(attribution(current));
            String note=library.note(current.id);quoteNote.setText(note.isEmpty()?"":"此刻的感想 · "+note);quoteNote.setVisibility(note.isEmpty()?View.GONE:View.VISIBLE);
            categoryText.setText(categoryName(current.category)+"  /  DAILY WORDS");
            boolean saved=isFavorite(current.id);favoriteIcon.setFilled(saved);favoriteIcon.setColor(saved?theme.accent:theme.muted);favoriteLabel.setText(saved?"已收藏":"收藏");favoriteLabel.setTextColor(saved?theme.accent:theme.muted);
        }else {quoteText.setText(error.isEmpty()?"正在打开一整座句子图书馆…":error);sourceText.setText("");quoteNote.setVisibility(View.GONE);categoryText.setText("DAILY WORDS");}
        if(refreshText!=null)refreshText.setText(loading?"正在拾句…":"换一句");
        int n=counts.containsKey(category)?counts.get(category):0;
        statusText.setText(ready?"本地词库 "+number(counts.get("all"))+" 句  ·  "+categoryName(category)+" "+number(n)+" 句":"首次打开，正在准备离线词库");
    }
    private String attribution(Quote q){
        return QuoteText.attribution(q);
    }
    private void loadQuote(boolean random,boolean forceDaily){
        if(!ready||repository==null){if(!error.isEmpty())toast(error);return;}if(loading)return;
        loading=true;updateQuoteViews();final int token=++request;final String cat=category;final String requestedDay=dayKey();final int old=current==null?-1:current.id;
        final int cached=(!random&&!forceDaily&&dayKey().equals(prefs.getString("day_"+cat,"")))?prefs.getInt("quote_"+cat,-1):-1;
        worker.execute(() -> {
            try {
                Quote q;
                if(random)q=repository.random(cat,old);
                else if(cached>0){q=repository.byId(cached);if(q==null||(!"all".equals(cat)&&!cat.equals(q.category)))q=repository.daily(cat);}
                else q=repository.daily(cat);
                final Quote chosen=q;
                main.post(() -> {if(dead||token!=request)return;loading=false;if(!cat.equals(category)){loadQuote(false,false);return;}
                    if(!requestedDay.equals(dayKey())){history.clear();checkDate();loadQuote(false,true);return;}
                    if(chosen==null){toast("这个分类暂时没有句子");updateQuoteViews();return;}
                    if(current!=null&&current.id!=chosen.id){history.push(current.id);if(history.size()>80)history.removeLast();}
                    current=chosen;library.remember(chosen.id);activeDay=dayKey();prefs.edit().putString("day_"+cat,activeDay).putInt("quote_"+cat,chosen.id).apply();
                    if("home".equals(page))updateQuoteViews();
                });
            }catch(Exception e){main.post(() -> {if(dead||token!=request)return;loading=false;toast("读取失败，请再试一次");updateQuoteViews();});}
        });
    }
    private void previousQuote(){
        if(!ready||loading)return;if(history.isEmpty()){toast("还没有上一句，先换一句吧");return;}
        int id=history.pop();loading=true;updateQuoteViews();final int token=++request;final String cat=category;final String requestedDay=dayKey();
        worker.execute(() -> {try{Quote q=id<0?library.customById(id):repository.byId(id);main.post(() -> {if(dead||token!=request)return;loading=false;if(!cat.equals(category)){loadQuote(false,false);return;}if(!requestedDay.equals(dayKey())){history.clear();checkDate();loadQuote(false,true);return;}if(q!=null){current=q;library.remember(q.id);if(q.id>0)prefs.edit().putString("day_"+cat,dayKey()).putInt("quote_"+cat,q.id).apply();}updateQuoteViews();});}catch(Exception e){main.post(() -> {if(dead)return;loading=false;updateQuoteViews();toast("读取失败，请重试");});}});
    }
    private Set<String> savedIds(){return library.favorites();}
    private boolean isFavorite(int id){return library.isFavorite(id);}
    private void toggleFavorite(){
        if(current==null)return;boolean add=library.toggle(current.id);updateQuoteViews();toast(add?"已收藏，喜欢的话随时再看":"已取消收藏");
    }
    private String quoteShare(Quote q){return q.text+"\n\n"+attribution(q)+"\n\n来自「拾句」";}
    private void copyCurrent(){if(current==null)return;((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("拾句",quoteShare(current)));if(Build.VERSION.SDK_INT<33)toast("句子已复制");}
    private void shareCurrent(){if(current==null)return;AppUi ui=new AppUi(this,theme);AlertDialog d=ui.dialog("分享这一句").setItems(new String[]{"分享文字","制作句子海报"},(dialog,which)->{if(which==1)showPoster();else{Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,quoteShare(current));try{startActivity(Intent.createChooser(i,"分享这一句"));}catch(Exception e){toast("设备未提供分享应用");}}}).setNegativeButton("取消",null).create();d.show();ui.style(d);}
    private void showPoster(){if(current!=null){if(activePoster!=null)activePoster.close();activePoster=new PosterDialog(this,theme,current,prefs.getBoolean("serif",true),photo);}}
    private void editCurrentNote(){if(current!=null)LibraryDialogs.annotate(this,theme,prefs,current,this::updateQuoteViews);}
    private void buildFavorites(){
        screen.addView(new LibraryView(this,theme,prefs,repository,false),new LinearLayout.LayoutParams(-1,-1));
    }
    private void buildAppearance(){
        ScrollView scroll=scroller(screen);LinearLayout box=column();box.setPadding(0,dp(9),0,dp(18));scroll.addView(box);
        box.addView(title("喜欢的样子",23));marginAdd(box,text("配色、背景、文字，都由你决定。",12,theme.muted),-2,5);gap(box,22);
        sectionLabel(box,"主题配色");
        LinearLayout themes=row();themes.setBaselineAligned(false);
        for(int i=0;i<Palette.ALL.length;i++){
            final int index=i;Palette p=Palette.ALL[i];LinearLayout option=column();option.setGravity(Gravity.CENTER);option.setPadding(0,dp(8),0,dp(8));
            FrameLayout swatch=new FrameLayout(this);swatch.setBackground(shape(p.accent,18,0));boolean selected=prefs.getInt("theme",0)==i;
            if(selected){IconView check=new IconView(this,"check",p.dark?p.bg:Color.WHITE);swatch.addView(check,new FrameLayout.LayoutParams(dp(21),dp(21),Gravity.CENTER));}
            LinearLayout.LayoutParams swatchParams=new LinearLayout.LayoutParams(dp(37),dp(37));swatchParams.gravity=Gravity.CENTER_HORIZONTAL;option.addView(swatch,swatchParams);gap(option,8);option.addView(centeredLabel(p.name,11,selected?theme.accent:theme.muted),new LinearLayout.LayoutParams(-1,-2));
            clickable(option,selected?theme.soft:Color.TRANSPARENT,15,() -> {prefs.edit().putInt("theme",index).putBoolean("system_theme",false).apply();render();});option.setContentDescription(p.name+"主题");option.setSelected(selected);
            LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(0,-2,1);if(i>0)op.leftMargin=dp(5);themes.addView(option,op);
        }
        box.addView(themes);gap(box,8);
        box.addView(action("tune","自定义主色和底色",theme.accent,this::editCustomTheme));gap(box,6);
        LinearLayout follow=row();TextView followLabel=text("随系统切换深色",14,theme.text);follow.addView(followLabel,new LinearLayout.LayoutParams(0,-2,1));Switch sys=new Switch(this);sys.setContentDescription("随系统切换深色");sys.setChecked(prefs.getBoolean("system_theme",false));tintSwitch(sys);sys.setOnCheckedChangeListener((b,checked) -> {prefs.edit().putBoolean("system_theme",checked).apply();render();});follow.addView(sys);box.addView(follow,new LinearLayout.LayoutParams(-1,dp(50)));
        gap(box,18);sectionLabel(box,"背景");
        LinearLayout modes=row();String[] values={"solid","glow","image"},labels={"纯色","柔光","相册图片"};
        for(int i=0;i<values.length;i++){
            final String value=values[i];boolean selected=value.equals(prefs.getString("background","glow"));
            TextView b=text(labels[i],13,selected?theme.accent:theme.muted);b.setGravity(Gravity.CENTER);b.setMinimumHeight(dp(46));
            clickable(b,selected?theme.soft:theme.card,13,() -> {if("image".equals(value)){pickImage();}else{imageRequest++;prefs.edit().putString("background",value).apply();render();}});
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(46),1);if(i>0)p.leftMargin=dp(8);modes.addView(b,p);
        }
        box.addView(modes);gap(box,8);TextView photoHelp=text("通过系统相册选择图片，无需申请相册权限。",11,theme.muted);photoHelp.setLineSpacing(dp(3),1);box.addView(photoHelp);
        if("image".equals(prefs.getString("background","glow"))){
            gap(box,14);TextView shade=text("背景遮罩 · "+prefs.getInt("shade",40)+"%",12,theme.muted);box.addView(shade);
            SeekBar sb=new SeekBar(this);sb.setMax(90);sb.setProgress(prefs.getInt("shade",40));sb.setContentDescription("背景遮罩强度");tintSeek(sb);box.addView(sb,new LinearLayout.LayoutParams(-1,dp(42)));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){if(user){prefs.edit().putInt("shade",p).apply();shade.setText("背景遮罩 · "+p+"%");configureScene();}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
            box.addView(action("back","移除图片背景",theme.muted,() -> {imageRequest++;releaseImagePermission(prefs.getString("image_uri",""));prefs.edit().remove("image_uri").putString("background","glow").apply();photo=null;render();}));
        }
        gap(box,22);sectionLabel(box,"阅读文字");
        LinearLayout fontRow=row();fontRow.addView(text("衬线字体",14,theme.text),new LinearLayout.LayoutParams(0,-2,1));Switch serif=new Switch(this);serif.setContentDescription("使用衬线字体");serif.setChecked(prefs.getBoolean("serif",true));tintSwitch(serif);fontRow.addView(serif);box.addView(fontRow,new LinearLayout.LayoutParams(-1,dp(44)));
        TextView size=text("字号 · "+prefs.getInt("font_size",26)+" sp",12,theme.muted);marginAdd(box,size,-2,10);
        TextView sample=text("慢慢来，好风景在路上。",prefs.getInt("font_size",26),theme.text);sample.setPadding(dp(16),dp(16),dp(16),dp(16));sample.setBackground(shape(theme.card,14,theme.line));sample.setTypeface(Typeface.create(prefs.getBoolean("serif",true)?"serif":"sans-serif",0));
        serif.setOnCheckedChangeListener((b,v) -> {prefs.edit().putBoolean("serif",v).apply();sample.setTypeface(Typeface.create(v?"serif":"sans-serif",0));});
        SeekBar fs=new SeekBar(this);fs.setMax(16);fs.setProgress(prefs.getInt("font_size",26)-20);fs.setContentDescription("句子字号20到36sp");tintSeek(fs);box.addView(fs,new LinearLayout.LayoutParams(-1,dp(44)));box.addView(sample);
        fs.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){if(user){prefs.edit().putInt("font_size",p+20).apply();size.setText("字号 · "+(p+20)+" sp");sample.setTextSize(p+20);}}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        gap(box,22);sectionLabel(box,"桌面的一句话");box.addView(action("widget","添加桌面小组件",theme.accent,this::addWidget));
        TextView widgetTip=text("跟随拾句配色，支持换句和收藏。也可以在桌面长按空白处，找到「拾句」。",11,theme.muted);widgetTip.setLineSpacing(dp(3),1);box.addView(widgetTip);
        gap(box,22);sectionLabel(box,"本地与备份");box.addView(action("backup","备份、恢复与导出",theme.accent,this::backupMenu));
        TextView privacy=text("句子、摘抄、感想和学习进度留在本机。换手机前请导出 JSON 备份；图片背景原图需自行保管。英语朗读只使用已安装的离线语音。",12,theme.muted);privacy.setLineSpacing(dp(5),1.1f);box.addView(privacy);gap(box,16);
        box.addView(action("refresh","恢复默认外观",theme.muted,() -> dialog().setTitle("恢复默认外观？").setMessage("配色、背景和字号将恢复初始设置。收藏会保留。").setNegativeButton("取消",null).setPositiveButton("恢复",(d,w) -> {imageRequest++;releaseImagePermission(prefs.getString("image_uri",""));prefs.edit().remove("theme").remove("system_theme").remove("background").remove("image_uri").remove("shade").remove("font_size").remove("serif").apply();photo=null;render();}).show()));
    }
    private void editCustomTheme(){
        LinearLayout body=column();body.setPadding(dp(22),dp(8),dp(22),dp(12));
        TextView help=text("挑选配色，或输入你喜欢的颜色代码。会自动调整主色明暗，让文字保持清晰。",12,theme.muted);help.setLineSpacing(dp(4),1.05f);body.addView(help);gap(body,15);
        body.addView(text("主色",13,theme.text));
        EditText accent=colorInput(prefs.getInt("custom_accent",0xFF7863A6));body.addView(accent,new LinearLayout.LayoutParams(-1,dp(46)));
        colorSwatches(body,accent,new String[]{"#7863A6","#347D69","#AD6A48","#5078AD","#B75678","#C49E42"});gap(body,15);
        body.addView(text("底色",13,theme.text));
        EditText bg=colorInput(prefs.getInt("custom_bg",0xFFF7F5F0));body.addView(bg,new LinearLayout.LayoutParams(-1,dp(46)));
        colorSwatches(body,bg,new String[]{"#F7F5F0","#F0F5F1","#F3F0F8","#FBF1E9","#EAF2FA","#191C24"});gap(body,18);
        TextView preview=text("把日子过成喜欢的样子。",18,theme.text);preview.setGravity(Gravity.CENTER);preview.setPadding(dp(15),dp(23),dp(15),dp(23));body.addView(preview);
        Runnable update=() -> {try{Palette p=Palette.custom(parseColor(bg),parseColor(accent));preview.setBackground(shape(p.bg,14,p.line));preview.setTextColor(p.accent);}catch(Exception ignored){}};
        TextWatcher watcher=new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){update.run();}public void afterTextChanged(Editable e){}};
        accent.addTextChangedListener(watcher);bg.addTextChangedListener(watcher);update.run();
        ScrollView scroll=new ScrollView(this);scroll.addView(body);
        AlertDialog d=dialog().setTitle("自定义主题").setView(scroll).setNegativeButton("取消",null).setPositiveButton("应用",null).create();
        d.setOnShowListener(v -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            try{int a=parseColor(accent),base=parseColor(bg);prefs.edit().putInt("custom_accent",a).putInt("custom_bg",base).putInt("theme",Palette.ALL.length).putBoolean("system_theme",false).apply();d.dismiss();render();toast("已应用自定义主题");}
            catch(IllegalArgumentException e){if(!bg.getText().toString().trim().matches("#?[0-9a-fA-F]{6}"))bg.setError("请输入六位颜色，例如 #F7F5F0");if(!accent.getText().toString().trim().matches("#?[0-9a-fA-F]{6}"))accent.setError("请输入六位颜色，例如 #7863A6");}
        }));d.show();
    }
    private EditText colorInput(int color){EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(15);e.setTextColor(theme.text);e.setPadding(dp(12),0,dp(12),0);e.setBackground(shape(theme.card,11,theme.line));e.setText(String.format(Locale.ROOT,"#%06X",color&0xFFFFFF));return e;}
    private int parseColor(EditText e){String s=e.getText().toString().trim();if(!s.matches("#?[0-9a-fA-F]{6}"))throw new IllegalArgumentException("color");return Color.parseColor(s.startsWith("#")?s:"#"+s);}
    private void colorSwatches(LinearLayout body,EditText input,String[] colors){
        LinearLayout swatches=row();for(String hex:colors){FrameLayout hit=new FrameLayout(this);View dot=new View(this);dot.setBackground(shape(Color.parseColor(hex),14,theme.line));hit.addView(dot,new FrameLayout.LayoutParams(dp(27),dp(27),Gravity.CENTER));hit.setContentDescription("颜色 "+hex);clickable(hit,Color.TRANSPARENT,12,() -> input.setText(hex));swatches.addView(hit,new LinearLayout.LayoutParams(0,dp(48),1));}body.addView(swatches);
    }
    private void releaseImagePermission(String raw){
        if(raw==null||raw.isEmpty())return;
        try{getContentResolver().releasePersistableUriPermission(Uri.parse(raw),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
    }
    private void sectionLabel(LinearLayout l,String label){TextView t=title(label,14);l.addView(t);gap(l,12);}
    private void tintSwitch(Switch s){if(Build.VERSION.SDK_INT>=23){s.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{theme.accent,theme.muted}));s.setTrackTintList(ColorStateList.valueOf(theme.soft));}}
    private void tintSeek(SeekBar s){s.setProgressTintList(ColorStateList.valueOf(theme.accent));s.setThumbTintList(ColorStateList.valueOf(theme.accent));s.setProgressBackgroundTintList(ColorStateList.valueOf(theme.line));}
    private void pickImage(){try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,PICK_IMAGE);}catch(Exception e){toast("设备未提供文件选择器");}}
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(code==PICK_IMAGE){
            String previous=prefs.getString("image_uri","");
            try{getContentResolver().takePersistableUriPermission(uri,data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}
            if(!previous.equals(uri.toString()))releaseImagePermission(previous);
            prefs.edit().putString("image_uri",uri.toString()).putString("background","image").apply();loadPhoto(true);
        } else if(code==EXPORT_FAVORITES)saveFavorites(uri);
        else if(code==EXPORT_BACKUP)writeBackup(uri);
        else if(code==IMPORT_BACKUP)readBackup(uri);
        else if(code==EXPORT_POSTER)writePoster(uri);
    }
    private void loadPhoto(boolean notify){
        String raw=prefs.getString("image_uri","");if(raw.isEmpty())return;
        final int ticket=++imageRequest;
        worker.execute(() -> {
            try{
                Uri uri=Uri.parse(raw);BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
                try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
                if(o.outWidth<=0||o.outHeight<=0)throw new java.io.IOException("Unsupported image");
                o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>2048 || ((long)o.outWidth*o.outHeight)/(o.inSampleSize*(long)o.inSampleSize)>2500000)o.inSampleSize*=2;
                o.inJustDecodeBounds=false;o.inPreferredConfig=Bitmap.Config.RGB_565;
                Bitmap b;try(InputStream in=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}if(b==null)throw new java.io.IOException("Empty image");
                final Bitmap image=ImageOrientation.correct(this,uri,b);
                main.post(() -> {if(dead||ticket!=imageRequest)return;photo=image;if(notify){render();toast("已设置图片背景");}else configureScene();});
            }catch(Exception|OutOfMemoryError e){main.post(() -> {if(dead||ticket!=imageRequest)return;photo=null;prefs.edit().putString("background","glow").remove("image_uri").apply();if(notify)toast("这张图片无法读取，请试试其他图片");else toast("背景图片已不可用，已恢复柔光背景");render();});}
        });
    }
    private void exportFavorites(){
        if(savedIds().isEmpty()){toast("先收藏一些喜欢的句子吧");return;}
        try{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/plain");i.putExtra(Intent.EXTRA_TITLE,"拾句收藏-"+dayKey()+".txt");startActivityForResult(i,EXPORT_FAVORITES);}catch(Exception e){toast("设备未提供文件保存功能");}
    }
    private void saveFavorites(Uri uri){
        if(!ready){toast("词库正在准备中，请稍后再试");return;}
        Set<String> ids=savedIds();worker.execute(() -> {try{
            List<Quote> qs=new ArrayList<>();for(Quote q:library.customQuotes())if(ids.contains(String.valueOf(q.id)))qs.add(q);qs.addAll(repository.favorites(ids));StringBuilder out=new StringBuilder("拾句 · 我的收藏\n导出日期："+dayKey()+"\n共 "+qs.size()+" 句\n\n");
            for(Quote q:qs){out.append(q.text).append("\n").append(attribution(q));String folder=library.folder(q.id),tags=library.tags(q.id),note=library.note(q.id);if(!folder.isEmpty())out.append("\n收藏夹：").append(folder);if(!tags.isEmpty())out.append("\n标签：").append(tags);if(!note.isEmpty())out.append("\n感想：").append(note);out.append("\n\n");}
            try(java.io.OutputStream stream=getContentResolver().openOutputStream(uri,"wt")){if(stream==null)throw new java.io.IOException("No output");stream.write(out.toString().getBytes("UTF-8"));}
            main.post(() -> {if(!dead)toast("收藏已导出");});
        }catch(Exception e){main.post(() -> {if(!dead)toast("导出失败，请换一个保存位置");});}});
    }
    private void backupMenu(){
        AppUi ui=new AppUi(this,theme);
        AlertDialog chooser=ui.dialog("备份与导出").setItems(new String[]{"导出完整 JSON 备份","从 JSON 备份恢复","导出收藏文本"},(d,which)->{
            if(which==0)createDocument(EXPORT_BACKUP,"application/json","拾句备份-"+dayKey()+".json");
            else if(which==1){try{Intent open=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");startActivityForResult(open,IMPORT_BACKUP);}catch(Exception e){toast("设备未提供文件选择器");}}
            else exportFavorites();
        }).setNegativeButton("取消",null).create();chooser.show();ui.style(chooser);
    }
    private void createDocument(int code,String mime,String name){
        try{Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(intent,code);}catch(Exception e){toast("设备未提供文件保存功能");}
    }
    private void writeBackup(Uri uri){
        worker.execute(()->{try{byte[] bytes=BackupCodec.export(prefs);try(java.io.OutputStream output=getContentResolver().openOutputStream(uri,"wt")){if(output==null)throw new java.io.IOException("无法打开保存位置");output.write(bytes);}main.post(()->{if(!dead)toast("完整备份已保存");});}
            catch(Exception e){main.post(()->{if(!dead)toast("备份失败："+safeMessage(e));});}});
    }
    private void readBackup(Uri uri){
        worker.execute(()->{try(InputStream input=getContentResolver().openInputStream(uri)){BackupCodec.Plan plan=BackupCodec.read(input);main.post(()->{if(dead)return;AppUi ui=new AppUi(this,theme);
                AlertDialog confirm=ui.dialog("恢复这份备份？").setMessage("包含 "+plan.favorites.length()+" 条收藏、"+plan.customCount()+" 条个人摘抄和 "+plan.review.length()+" 项复习记录。\n\n收藏与摘抄会合并去重，已有笔记优先保留。外观设置和备份中已有的答题记录会恢复为备份中的状态。图片背景原图需要重新选择。")
                    .setNegativeButton("取消",null).setPositiveButton("合并并恢复",(d,w)->restoreBackup(plan)).create();confirm.show();ui.style(confirm);});
            }catch(Exception e){main.post(()->{if(!dead)toast("无法恢复："+safeMessage(e));});}});
    }
    private void restoreBackup(BackupCodec.Plan plan){
        worker.execute(()->{try{plan.restore(prefs);main.post(()->{if(dead)return;category=prefs.getString("category","all");current=null;history.clear();++request;loading=false;page="favorites";render();loadQuote(false,true);QuoteWidget.refresh(this);toast("备份已合并恢复");});}
            catch(Exception e){main.post(()->{if(!dead)toast("恢复失败："+safeMessage(e));});}});
    }
    private String safeMessage(Exception e){String message=e.getMessage();return message==null||message.length()>120?"请检查文件或存储空间后重试":message;}
    void savePoster(Bitmap bitmap){
        String filename="poster-"+java.util.UUID.randomUUID()+".png";java.io.File directory=new java.io.File(getCacheDir(),"posters");
        worker.execute(()->{try{if(!directory.isDirectory()&&!directory.mkdirs())throw new java.io.IOException();java.io.File file=new java.io.File(directory,filename);
                try(java.io.OutputStream output=new java.io.FileOutputStream(file)){if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,output))throw new java.io.IOException();}
                main.post(()->{if(dead)return;pendingPoster=filename;createDocument(EXPORT_POSTER,"image/png","拾句海报-"+dayKey()+".png");});
            }catch(Exception e){main.post(()->{if(!dead)toast("海报未能保存，请检查存储空间");});}});
    }
    private void writePoster(Uri uri){
        String filename=pendingPoster;pendingPoster="";
        if(!filename.matches("poster-[a-f0-9-]{36}\\.png")){toast("海报已失效，请重新生成");return;}
        worker.execute(()->{try(InputStream input=new java.io.FileInputStream(new java.io.File(new java.io.File(getCacheDir(),"posters"),filename));java.io.OutputStream output=getContentResolver().openOutputStream(uri,"wt")){
                if(output==null)throw new java.io.IOException();byte[] buffer=new byte[8192];int count;while((count=input.read(buffer))!=-1)output.write(buffer,0,count);main.post(()->{if(!dead)toast("海报已保存");});
            }catch(Exception e){main.post(()->{if(!dead)toast("保存失败，请重新制作海报");});}});
    }
    private void addWidget(){
        if(Build.VERSION.SDK_INT>=26){android.appwidget.AppWidgetManager manager=getSystemService(android.appwidget.AppWidgetManager.class);
            if(manager!=null&&manager.isRequestPinAppWidgetSupported()){manager.requestPinAppWidget(new android.content.ComponentName(this,QuoteWidget.class),null,null);return;}}
        toast("在桌面长按空白处，选择小组件，再找到「拾句」");
    }
    private void showAbout(){
        String total=ready?number(counts.get("all")):"大量";
        dialog().setTitle("拾句 1.2.0")
            .setMessage("让一句话，陪你过今天。\n\n作者：汐狸\n\n"+total+" 句本地词库 · 12 个分类\n每日推荐 · 每日英语 · 句型阅读\n\n英语内容为固定离线题库，答案附有原文证据和解析。\n\n词库：Hitokoto 一言开源社区。\n本应用与词库依 GNU AGPL v3 开源；各句子的原著作权属于相应权利人，作者与出处按上游记录展示。\n\n完整源码、重建说明与许可随交付项目提供。应用不连接网络，也不收集个人信息。")
            .setPositiveButton("知道了",null).setNeutralButton("开源许可",(d,w) -> showLicense()).show();
    }
    private void showLicense(){
        worker.execute(() -> {String content;try(InputStream in=getAssets().open("LICENSE.txt")){java.io.ByteArrayOutputStream b=new java.io.ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)b.write(buf,0,n);content=b.toString("UTF-8");}catch(Exception e){content="GNU Affero General Public License version 3. 完整许可参见交付源码的 LICENSE 文件。";}
            final String result=content;main.post(() -> {if(dead)return;ScrollView s=new ScrollView(this);TextView t=text(result,12,theme.text);t.setPadding(dp(20),dp(12),dp(20),dp(12));t.setTextIsSelectable(true);s.addView(t);dialog().setTitle("GNU AGPL v3").setView(s).setPositiveButton("关闭",null).show();});});
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private AlertDialog.Builder dialog(){return new AlertDialog.Builder(new ContextThemeWrapper(this,theme.dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert));}
    @Override public void onBackPressed(){if(!"home".equals(page)){navigate("home");return;}super.onBackPressed();}
}
