package cn.dayline.app;

import android.content.SharedPreferences;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One uncluttered library panel for favorites, personal excerpts, history and corpus search. */
final class LibraryView extends LinearLayout {
    private final MainActivity activity;private final AppUi ui;private final LibraryStore store;private final SharedPreferences prefs;private final QuoteRepository repo;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();private final Handler main=new Handler(Looper.getMainLooper());
    private final LinearLayout rows,filters;private final TextView status;private final boolean searchMode;
    private String mode="favorites",query="",category="all",folder="";private int limit=50,generation;private boolean disposed;
    private final Runnable reload=()->load();
    LibraryView(MainActivity activity,Palette theme,SharedPreferences prefs,QuoteRepository repo,boolean searchMode){
        super(activity);this.activity=activity;this.ui=new AppUi(activity,theme);this.store=new LibraryStore(prefs);this.prefs=prefs;this.repo=repo;this.searchMode=searchMode;setOrientation(VERTICAL);
        LinearLayout box=ui.column();box.setPadding(0,ui.dp(9),0,ui.dp(18));ScrollView scroll=ui.scroll(box);scroll.setVerticalScrollBarEnabled(false);addView(scroll,new LayoutParams(-1,-1));
        LinearLayout title=ui.row();title.addView(ui.title(searchMode?"寻找一句话":"我的收藏",23),new LayoutParams(0,-2,1));title.addView(ui.button(searchMode?"返回":"写摘抄",false,()->{if(searchMode)activity.showHome();else LibraryDialogs.custom(activity,theme,prefs,null,q->load());}));box.addView(title);
        ui.add(box,ui.text(searchMode?"搜索全部离线词库，也找找自己的摘抄。":"把喜欢的句子，留给以后的自己。",12,theme.muted),6);
        EditText input=ui.field(searchMode?"搜索句子、作者或出处":"搜索内容、标签、笔记或出处","",200,false);ui.add(box,input,16);
        filters=ui.column();ui.add(box,filters,12);
        status=ui.text("正在整理句子…",11,theme.muted);ui.add(box,status,10);rows=ui.column();ui.add(box,rows,12);
        input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void afterTextChanged(Editable e){}public void onTextChanged(CharSequence s,int st,int before,int count){query=s.toString();limit=50;generation++;main.removeCallbacks(reload);main.postDelayed(reload,250);}});
        drawFilters();load();
    }
    @Override protected void onDetachedFromWindow(){disposed=true;main.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDetachedFromWindow();}
    private interface Choice {void accept(String key);}
    private void chips(LinearLayout host,String[] labels,String[] keys,String selected,Choice choose){
        HorizontalScrollView horizontal=new HorizontalScrollView(getContext());horizontal.setHorizontalScrollBarEnabled(false);LinearLayout line=ui.row();
        for(int i=0;i<labels.length;i++){String key=keys[i];boolean active=key.equals(selected);TextView chip=ui.button(labels[i],active,()->choose.accept(key));chip.setTextSize(12);chip.setSelected(active);LayoutParams p=new LayoutParams(-2,ui.dp(44));p.rightMargin=ui.dp(7);line.addView(chip,p);}horizontal.addView(line);host.addView(horizontal);
    }
    private void drawFilters(){filters.removeAllViews();
        if(searchMode){chips(filters,new String[]{"全部","诗词","文学","哲学","原创","动画","漫画","游戏","影视","网络","音乐","趣味","其他","自摘"},new String[]{"all","i","d","k","e","a","b","c","h","f","j","l","g","personal"},category,key->{category=key;limit=50;drawFilters();load();});return;}
        chips(filters,new String[]{"收藏","我的摘抄","最近浏览"},new String[]{"favorites","custom","recent"},mode,key->{mode=key;folder="";limit=50;drawFilters();load();});
        if(mode.equals("favorites")&&!store.folders().isEmpty()){List<String> keys=new ArrayList<>();keys.add("");keys.addAll(store.folders());List<String> names=new ArrayList<>(keys);names.set(0,"全部收藏夹");ui.gap(filters,8);chips(filters,names.toArray(new String[0]),keys.toArray(new String[0]),folder,key->{folder=key;limit=50;drawFilters();load();});}
    }
    private void load(){
        if(disposed)return;if(repo==null){status.setText("词库正在准备中，请稍候…");return;}
        final int ticket=++generation;final String needle=query.trim().toLowerCase(Locale.ROOT),selectedMode=mode,cat=category,selectedFolder=folder;final int pageLimit=limit;status.setText("正在寻找…");
        if(!searchMode&&!mode.equals("recent"))drawFilters();
        worker.execute(()->{try{List<Quote> found=new ArrayList<>();
            if(searchMode){for(Quote q:store.customQuotes())if((cat.equals("all")||cat.equals("personal"))&&store.searchable(q).contains(needle))found.add(q);if(!cat.equals("personal"))found.addAll(repo.search(needle,cat,pageLimit+1));}
            else{List<Quote> source=new ArrayList<>();if(selectedMode.equals("custom"))source.addAll(store.customQuotes());
                else if(selectedMode.equals("recent")){List<Integer> ids=store.recent();Set<String> strings=new HashSet<>();for(int id:ids)strings.add(String.valueOf(id));Map<Integer,Quote> byId=new HashMap<>();for(Quote q:repo.favorites(strings))byId.put(q.id,q);for(Quote q:store.customQuotes())byId.put(q.id,q);for(int id:ids)if(byId.containsKey(id))source.add(byId.get(id));}
                else{Set<String> ids=store.favorites();for(Quote q:store.customQuotes())if(ids.contains(String.valueOf(q.id)))source.add(q);source.addAll(repo.favorites(ids));}
                for(Quote q:source)if((selectedFolder.isEmpty()||selectedFolder.equals(store.folder(q.id)))&&store.searchable(q).contains(needle))found.add(q);}
            main.post(()->{if(disposed||ticket!=generation)return;drawRows(found,pageLimit);});
        }catch(Exception e){main.post(()->{if(!disposed&&ticket==generation)status.setText("暂时无法读取，请稍后重试");});}});
    }
    private void drawRows(List<Quote> found,int pageLimit){
        rows.removeAllViews();boolean more=found.size()>pageLimit;status.setText(found.isEmpty()?"没有找到符合条件的句子":"已找到 "+(more?"至少 ":"")+found.size()+" 句 · 点击查看，长按整理");
        if(found.isEmpty()){LinearLayout empty=ui.card();empty.addView(ui.title(query.isEmpty()?"留一点心动在这里":"换个词，再找找",17));ui.add(empty,ui.text(query.isEmpty()?"可以收藏一句话，或写下自己的摘抄。":"试试句子中的短语、作者或出处。",13,ui.theme.muted),12);rows.addView(empty);return;}
        for(int i=0;i<Math.min(pageLimit,found.size());i++){Quote q=found.get(i);LinearLayout card=ui.card();card.addView(ui.text(q.text,17,ui.theme.text));ui.add(card,ui.text(QuoteText.attribution(q),11,ui.theme.muted),12);String detail=store.folder(q.id)+(store.tags(q.id).isEmpty()?"":" · "+store.tags(q.id));if(!detail.trim().isEmpty())ui.add(card,ui.text(detail,11,ui.theme.accent),10);if(!store.note(q.id).isEmpty()){TextView note=ui.text(store.note(q.id),12,ui.theme.muted);note.setMaxLines(2);note.setEllipsize(android.text.TextUtils.TruncateAt.END);ui.add(card,note,8);}
            card.setOnClickListener(v->activity.openQuote(q));card.setOnLongClickListener(v->{LibraryDialogs.manage(activity,ui.theme,prefs,q,()->{drawFilters();load();});return true;});card.setFocusable(true);card.setContentDescription(q.text+"，点击查看，长按整理");rows.addView(card);ui.gap(rows,12);}
        if(more)rows.addView(ui.button("再显示 50 句",false,()->{limit+=50;load();}));
    }
}
