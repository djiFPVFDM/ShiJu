package cn.dayline.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small, offline daily quote widget. Database work never runs on the receiver thread. */
public final class QuoteWidget extends AppWidgetProvider {
    private static final String NEXT="cn.dayline.app.widget.NEXT",FAVORITE="cn.dayline.app.widget.FAVORITE";
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor();
    static void refresh(Context context){
        int[] ids=AppWidgetManager.getInstance(context).getAppWidgetIds(new ComponentName(context,QuoteWidget.class));
        if(ids.length>0)context.sendBroadcast(new Intent(context,QuoteWidget.class).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS,ids));
    }
    @Override public void onUpdate(Context context,AppWidgetManager manager,int[] ids){run(context,ids,-1,false,false);}
    @Override public void onReceive(Context context,Intent intent){
        String action=intent.getAction();
        if(NEXT.equals(action)||FAVORITE.equals(action)){int target=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);int[] ids=AppWidgetManager.getInstance(context).getAppWidgetIds(new ComponentName(context,QuoteWidget.class));boolean valid=false;for(int id:ids)if(id==target)valid=true;if(valid)run(context,ids,target,NEXT.equals(action),FAVORITE.equals(action));}
        else if(Intent.ACTION_DATE_CHANGED.equals(action)||Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action))refresh(context);
        else super.onReceive(context,intent);
    }
    private void run(Context context,int[] ids,int target,boolean next,boolean favorite){
        Context app=context.getApplicationContext();final PendingResult pending=goAsync();
        WORKER.execute(()->{try(QuoteRepository repo=new QuoteRepository(app)){
            SharedPreferences prefs=app.getSharedPreferences("shiju",Context.MODE_PRIVATE),cache=app.getSharedPreferences("shiju_widget",Context.MODE_PRIVATE);
            LibraryStore library=new LibraryStore(prefs);Palette theme=Palette.resolve(app,prefs);String day=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date());
            if(favorite){int quote=cache.getInt("quote_"+target,0);if(quote>0&&repo.byId(quote)!=null)library.toggle(quote);}
            for(int id:ids){Quote quote=day.equals(cache.getString("day_"+id,""))?repo.byId(cache.getInt("quote_"+id,0)):null;if(id==target&&next)quote=repo.random("all",quote==null?0:quote.id);if(quote==null)quote=repo.daily("all");if(quote==null)continue;cache.edit().putString("day_"+id,day).putInt("quote_"+id,quote.id).apply();draw(app,id,quote,theme,library.isFavorite(quote.id));}
        }catch(Exception ignored){for(int id:ids){RemoteViews view=new RemoteViews(app.getPackageName(),R.layout.quote_widget);view.setTextViewText(R.id.widget_text,"轻触打开拾句，准备离线词库");view.setOnClickPendingIntent(R.id.widget_body,open(app,id,0));AppWidgetManager.getInstance(app).updateAppWidget(id,view);}}finally{pending.finish();}});
    }
    private static void draw(Context context,int id,Quote quote,Palette theme,boolean favorite){
        RemoteViews view=new RemoteViews(context.getPackageName(),R.layout.quote_widget);
        Bitmap background=Bitmap.createBitmap(320,320,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(background);Paint paint=new Paint(3);paint.setColor(theme.card);canvas.drawRoundRect(0,0,320,320,26,26,paint);view.setImageViewBitmap(R.id.widget_background,background);
        view.setTextViewText(R.id.widget_text,quote.text);view.setTextViewTextSize(R.id.widget_text,android.util.TypedValue.COMPLEX_UNIT_SP,quote.text.length()>100?16:20);
        view.setTextViewText(R.id.widget_source,QuoteText.attribution(quote));view.setTextViewText(R.id.widget_favorite,favorite?"♥ 已收藏":"♡ 收藏");
        for(int field:new int[]{R.id.widget_brand,R.id.widget_next,R.id.widget_favorite})view.setTextColor(field,theme.accent);view.setTextColor(R.id.widget_text,theme.text);view.setTextColor(R.id.widget_source,theme.muted);
        view.setOnClickPendingIntent(R.id.widget_body,open(context,id,quote.id));view.setOnClickPendingIntent(R.id.widget_next,action(context,id,NEXT));view.setOnClickPendingIntent(R.id.widget_favorite,action(context,id,FAVORITE));AppWidgetManager.getInstance(context).updateAppWidget(id,view);
    }
    private static int flags(){return PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0);}
    private static PendingIntent open(Context context,int id,int quote){Intent intent=new Intent(context,MainActivity.class).setData(android.net.Uri.parse("shiju://widget/open/"+id)).putExtra("quote_id",quote).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);return PendingIntent.getActivity(context,id,intent,flags());}
    private static PendingIntent action(Context context,int id,String action){Intent intent=new Intent(context,QuoteWidget.class).setAction(action).setData(android.net.Uri.parse("shiju://widget/"+id+"/"+action)).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);return PendingIntent.getBroadcast(context,id,intent,flags());}
    @Override public void onDeleted(Context context,int[] ids){SharedPreferences.Editor edit=context.getSharedPreferences("shiju_widget",Context.MODE_PRIVATE).edit();for(int id:ids)edit.remove("quote_"+id).remove("day_"+id);edit.apply();}
}
