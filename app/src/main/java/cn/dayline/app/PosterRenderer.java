package cn.dayline.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

/** Code-drawn, attributed PNG artwork using the same app palette. */
final class PosterRenderer {
    static Bitmap render(Quote quote,Palette theme,boolean serif,boolean letter,boolean glow,Bitmap photo){
        int width=1080,pad=96,inner=width-pad*2;
        float size=quote.text.length()>1200?22:quote.text.length()>400?30:quote.text.length()>180?42:quote.text.length()>80?52:66;
        TextPaint text=new TextPaint(3);text.setColor(theme.text);text.setTextSize(size);text.setTypeface(Typeface.create(serif?"serif":"sans-serif",Typeface.NORMAL));
        StaticLayout body=new StaticLayout(quote.text,text,inner,letter?Layout.Alignment.ALIGN_NORMAL:Layout.Alignment.ALIGN_CENTER,1.35f,8,false);
        TextPaint source=new TextPaint(3);source.setColor(theme.muted);source.setTextSize(25);
        StaticLayout attribution=new StaticLayout(QuoteText.attribution(quote),source,inner,letter?Layout.Alignment.ALIGN_OPPOSITE:Layout.Alignment.ALIGN_CENTER,1.3f,0,false);
        int height=Math.max(1350,body.getHeight()+attribution.getHeight()+(letter?460:650));
        if(height>10000)throw new IllegalArgumentException("句子换行过多，请缩短后再制作海报");
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);canvas.drawColor(theme.bg);Paint p=new Paint(3);
        if(photo!=null&&!photo.isRecycled()){float scale=Math.max(width/(float)photo.getWidth(),height/(float)photo.getHeight());float w=photo.getWidth()*scale,h=photo.getHeight()*scale;canvas.drawBitmap(photo,null,new android.graphics.RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2),p);p.setColor(theme.bg);p.setAlpha(225);canvas.drawRect(0,0,width,height,p);p.setAlpha(255);}
        else if(glow){p.setShader(new RadialGradient(width*.85f,height*.12f,width*1.2f,theme.soft,theme.bg,Shader.TileMode.CLAMP));canvas.drawRect(0,0,width,height,p);p.setShader(null);}
        if(letter){p.setColor(theme.line);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);canvas.drawRoundRect(42,42,width-42,height-42,28,28,p);p.setStyle(Paint.Style.FILL);}
        p.setColor(theme.accent);p.setTextSize(34);p.setTypeface(Typeface.create("serif",Typeface.BOLD));
        if(letter){canvas.drawText("拾句",pad,132,p);p.setColor(theme.line);canvas.drawRect(pad,170,width-pad,172,p);}
        else{p.setTextAlign(Paint.Align.CENTER);canvas.drawText("拾句",width/2f,152,p);p.setTextSize(148);p.setAlpha(80);canvas.drawText("“",width/2f,350,p);p.setAlpha(255);p.setTextAlign(Paint.Align.LEFT);}
        float top=letter?240:Math.max(390,220+(height-460-body.getHeight()-attribution.getHeight())*.42f);
        canvas.save();canvas.translate(pad,top);body.draw(canvas);canvas.restore();
        canvas.save();canvas.translate(pad,top+body.getHeight()+48);attribution.draw(canvas);canvas.restore();
        p.setColor(theme.muted);p.setTextSize(22);p.setTypeface(Typeface.DEFAULT);if(!letter)p.setTextAlign(Paint.Align.CENTER);canvas.drawText("让一句话，陪你过今天。",letter?pad:width/2f,height-86,p);return bitmap;
    }
}
