package cn.dayline.app;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.EditText;
import android.widget.LinearLayout;

final class LibraryDialogs {
    private LibraryDialogs(){}
    interface Saved {void accept(Quote quote);}
    static void manage(MainActivity activity,Palette theme,SharedPreferences prefs,Quote quote,Runnable done){
        AppUi ui=new AppUi(activity,theme);LibraryStore store=new LibraryStore(prefs);
        String favorite=store.isFavorite(quote.id)?"取消收藏":"加入收藏";
        String[] options=quote.id<0?new String[]{"整理与感想",favorite,"编辑摘抄","删除这条摘抄"}:new String[]{"整理与感想",favorite};
        AlertDialog menu=ui.dialog(quote.id<0?"管理摘抄":"管理句子").setItems(options,(d,which)->{
            if(which==0)annotate(activity,theme,prefs,quote,done);
            else if(which==1){store.toggle(quote.id);done.run();}
            else if(which==2)custom(activity,theme,prefs,quote,q->done.run());
            else{AlertDialog confirm=ui.dialog("删除这条摘抄？").setMessage("句子、标签和感想会一同删除。").setNegativeButton("取消",null).setPositiveButton("删除",(a,b)->{store.deleteCustom(quote.id);done.run();}).create();confirm.show();ui.style(confirm);}
        }).setNegativeButton("取消",null).create();menu.show();ui.style(menu);
    }
    static void annotate(MainActivity activity,Palette theme,SharedPreferences prefs,Quote quote,Runnable done){
        AppUi ui=new AppUi(activity,theme);LibraryStore store=new LibraryStore(prefs);LinearLayout box=ui.column();box.setPadding(ui.dp(22),ui.dp(8),ui.dp(22),ui.dp(12));
        box.addView(ui.text(quote.text,16,theme.text));ui.gap(box,16);box.addView(ui.text("收藏夹",12,theme.muted));
        EditText folder=ui.field("例如：写作素材",store.folder(quote.id),40,false);ui.add(box,folder,6);
        if(!store.folders().isEmpty()){ui.add(box,ui.button("选择已有收藏夹",false,()->{String[] names=store.folders().toArray(new String[0]);AlertDialog chooser=ui.dialog("选择收藏夹").setItems(names,(d,w)->folder.setText(names[w])).setNegativeButton("取消",null).create();chooser.show();ui.style(chooser);}),8);}
        ui.add(box,ui.text("标签 · 用逗号分隔，最多 10 个",12,theme.muted),16);EditText tags=ui.field("例如：治愈，春天",store.tags(quote.id),220,false);ui.add(box,tags,6);
        ui.add(box,ui.text("为什么喜欢这句话",12,theme.muted),16);EditText note=ui.field("记下此刻的感受…",store.note(quote.id),4000,true);ui.add(box,note,6);
        AlertDialog dialog=ui.dialog("整理与感想").setView(ui.scroll(box)).setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        dialog.setOnShowListener(v->{ui.style(dialog);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{try{store.annotate(quote.id,folder.getText().toString(),tags.getText().toString(),note.getText().toString());if(!store.isFavorite(quote.id))store.toggle(quote.id);dialog.dismiss();done.run();}catch(Exception e){tags.setError(e.getMessage());}});});dialog.show();
    }
    static void custom(MainActivity activity,Palette theme,SharedPreferences prefs,Quote quote,Saved saved){
        AppUi ui=new AppUi(activity,theme);LinearLayout box=ui.column();box.setPadding(ui.dp(22),ui.dp(8),ui.dp(22),ui.dp(12));
        box.addView(ui.text("留住书页里的一句话，也留住自己的灵光。",12,theme.muted));
        EditText text=ui.field("句子内容（必填）",quote==null?"":quote.text,6000,true);ui.add(box,text,16);
        EditText author=ui.field("作者（选填）",quote==null?"":quote.author,200,false);ui.add(box,author,12);
        EditText source=ui.field("出处（选填）",quote==null?"":quote.source,300,false);ui.add(box,source,12);
        AlertDialog dialog=ui.dialog(quote==null?"写下自己的摘抄":"编辑摘抄").setView(ui.scroll(box)).setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        dialog.setOnShowListener(v->{ui.style(dialog);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{try{Quote q=new LibraryStore(prefs).saveCustom(quote,text.getText().toString(),author.getText().toString(),source.getText().toString());dialog.dismiss();saved.accept(q);}catch(Exception e){text.setError(e.getMessage());}});});dialog.show();
    }
}
