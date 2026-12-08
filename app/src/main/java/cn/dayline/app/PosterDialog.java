package cn.dayline.app;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class PosterDialog {
    private final MainActivity activity;private final AppUi ui;private final Quote quote;private final Bitmap photo;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();private final Handler main=new Handler(Looper.getMainLooper());
    private final ImageView preview;private final AlertDialog dialog;private boolean serif,letter,busy;private volatile boolean closed;private int background=1;private volatile int generation;private Bitmap result;
    PosterDialog(MainActivity activity,Palette theme,Quote quote,boolean serif,Bitmap photo){
        this.activity=activity;this.ui=new AppUi(activity,theme);this.quote=quote;this.serif=serif;this.photo=photo;
        LinearLayout box=ui.column();box.setPadding(ui.dp(20),ui.dp(8),ui.dp(20),ui.dp(8));
        preview=new ImageView(activity);preview.setContentDescription("句子海报预览，保留作者和出处");preview.setScaleType(ImageView.ScaleType.FIT_CENTER);box.addView(preview,new LinearLayout.LayoutParams(-1,ui.dp(290)));
        ui.add(box,ui.text("作者与出处随图片保留。背景图片取自你已选择的相册背景。",11,theme.muted),10);
        LinearLayout controls=ui.row();controls.addView(ui.button("换排版",false,()->{letter=!letter;render();}),new LinearLayout.LayoutParams(0,-2,1));controls.addView(ui.button("换字体",false,()->{this.serif=!this.serif;render();}),new LinearLayout.LayoutParams(0,-2,1));controls.addView(ui.button("换背景",false,()->{background=(background+1)%(photo==null?2:3);render();}),new LinearLayout.LayoutParams(0,-2,1));ui.add(box,controls,12);
        dialog=ui.dialog("把这一句，寄给远方").setView(ui.scroll(box)).setNegativeButton("关闭",null).setNeutralButton("分享图片",null).setPositiveButton("保存 PNG",null).create();
        dialog.setOnShowListener(v->{ui.style(dialog);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{if(result!=null&&!busy)activity.savePoster(result);});dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(b->share());});
        dialog.setOnDismissListener(v->{closed=true;generation++;main.removeCallbacksAndMessages(null);worker.shutdown();});dialog.show();render();
    }
    private void render(){
        if(closed)return;busy=true;final int ticket=++generation;final boolean font=serif,layout=letter;final int bg=background;enable(false);
        worker.execute(()->{if(closed||ticket!=generation)return;try{Bitmap bitmap=PosterRenderer.render(quote,ui.theme,font,layout,bg==1,bg==2?photo:null);main.post(()->{if(closed||ticket!=generation){bitmap.recycle();return;}result=bitmap;preview.setImageBitmap(bitmap);busy=false;enable(true);});}
            catch(Exception|OutOfMemoryError e){main.post(()->{if(!closed&&ticket==generation){busy=false;enable(false);toast(e instanceof IllegalArgumentException?e.getMessage():"海报未能生成，请关闭后重试");}});}});
    }
    private void enable(boolean value){if(dialog.getButton(AlertDialog.BUTTON_POSITIVE)!=null){dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(value);dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(value);}}
    void close(){dialog.dismiss();}
    private void share(){
        if(result==null||busy||closed)return;Bitmap bitmap=result;busy=true;enable(false);
        worker.execute(()->{try{File directory=new File(activity.getCacheDir(),"posters");if(!directory.isDirectory()&&!directory.mkdirs())throw new java.io.IOException();
            File[] old=directory.listFiles();if(old!=null)for(File file:old)if(file.getName().startsWith("poster-")&&System.currentTimeMillis()-file.lastModified()>7*86400000L)file.delete();
            File file=new File(directory,"poster-"+UUID.randomUUID()+".png");try(FileOutputStream out=new FileOutputStream(file)){if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new java.io.IOException();}
            Uri uri=Uri.parse("content://cn.dayline.app.posters/"+file.getName());main.post(()->{if(closed)return;busy=false;enable(true);Intent send=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);send.setClipData(ClipData.newRawUri("拾句海报",uri));try{activity.startActivity(Intent.createChooser(send,"分享句子海报"));}catch(Exception e){toast("设备未提供图片分享应用");}});
        }catch(Exception e){main.post(()->{if(!closed){busy=false;enable(true);toast("图片分享失败，请尝试保存 PNG");}});}});
    }
    private void toast(String message){Toast.makeText(activity,message,Toast.LENGTH_SHORT).show();}
}
