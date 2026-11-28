package cn.dayline.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

final class SceneView extends View {
    private Palette theme=Palette.ALL[0];
    private String mode="glow";
    private Bitmap image;
    private int shade=40;
    private final Paint paint=new Paint(3);
    SceneView(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
    void configure(Palette t,String m,Bitmap b,int a) { theme=t;mode=m;image=b;shade=a;invalidate(); }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c); c.drawColor(theme.bg);
        if("image".equals(mode) && image!=null && !image.isRecycled()) {
            float scale=Math.max(getWidth()/(float)image.getWidth(),getHeight()/(float)image.getHeight());
            float w=image.getWidth()*scale,h=image.getHeight()*scale;
            paint.setShader(null);paint.setAlpha(255);
            c.drawBitmap(image,null,new RectF((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2),paint);
            paint.setColor(theme.bg);paint.setAlpha(Math.round(shade*2.55f));c.drawRect(0,0,getWidth(),getHeight(),paint);paint.setAlpha(255);
        } else if("glow".equals(mode)) {
            paint.setShader(new LinearGradient(0,0,getWidth(),getHeight(),new int[]{theme.bg,theme.soft,theme.bg},new float[]{0,.48f,1},Shader.TileMode.CLAMP));
            paint.setAlpha(theme.dark?90:115);c.drawRect(0,0,getWidth(),getHeight(),paint);paint.setShader(null);paint.setAlpha(255);
            paint.setColor(theme.accent); paint.setAlpha(theme.dark?15:10); c.drawCircle(getWidth()*.92f,getHeight()*.19f,getWidth()*.64f,paint);
            c.drawCircle(getWidth()*.05f,getHeight()*.8f,getWidth()*.55f,paint);paint.setAlpha(255);
        }
    }
}
