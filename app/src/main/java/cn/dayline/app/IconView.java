package cn.dayline.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

final class IconView extends View {
    private final String kind;
    private int color;
    private boolean filled;
    private final Paint p=new Paint(3);
    IconView(Context c, String kind, int color) { super(c); this.kind=kind; this.color=color; }
    void setColor(int c) { color=c; invalidate(); }
    void setFilled(boolean f) { filled=f; invalidate(); }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        c.save(); float s=Math.min(getWidth(),getHeight())/24f;
        c.translate((getWidth()-24*s)/2,(getHeight()-24*s)/2); c.scale(s,s);
        p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.65f);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        Path q=new Path();
        switch(kind) {
            case "search": c.drawCircle(10,10,6,p);c.drawLine(14.5f,14.5f,21,21,p);break;
            case "edit": q.moveTo(4,20);q.lineTo(5,14);q.lineTo(16,3);q.lineTo(21,8);q.lineTo(10,19);q.close();c.drawPath(q,p);c.drawLine(13,6,18,11,p);break;
            case "image": c.drawRoundRect(3,3,21,21,3,3,p);c.drawCircle(8,8,1.5f,p);q.moveTo(4,18);q.lineTo(10,12);q.lineTo(14,16);q.lineTo(18,11);q.lineTo(21,14);c.drawPath(q,p);break;
            case "backup": c.drawRoundRect(4,4,20,21,2,2,p);c.drawLine(8,4,8,10,p);c.drawLine(8,10,16,10,p);c.drawLine(16,10,16,4,p);c.drawRoundRect(8,15,16,21,1,1,p);break;
            case "widget": c.drawRoundRect(3,3,21,21,3,3,p);c.drawLine(3,9,21,9,p);c.drawLine(12,9,12,21,p);break;
            case "book":
                q.moveTo(12,5);q.cubicTo(9,3,5,3,2.5f,4.5f);q.lineTo(2.5f,19);q.cubicTo(6,17.5f,9,18,12,20);
                q.cubicTo(15,18,18,17.5f,21.5f,19);q.lineTo(21.5f,4.5f);q.cubicTo(19,3,15,3,12,5);q.lineTo(12,20);c.drawPath(q,p);break;
            case "heart":
                q.moveTo(12,20); q.cubicTo(9,17,3,13.5f,3,8.5f); q.cubicTo(3,3,9,2,12,6);
                q.cubicTo(15,2,21,3,21,8.5f); q.cubicTo(21,13.5f,15,17,12,20);
                if(filled) p.setStyle(Paint.Style.FILL); c.drawPath(q,p); break;
            case "refresh":
                q.moveTo(19,8); q.cubicTo(16,2,7,3,4,9); c.drawPath(q,p);
                q.reset(); q.moveTo(19,3); q.lineTo(19,8); q.lineTo(14,8); c.drawPath(q,p);
                q.reset(); q.moveTo(5,16); q.cubicTo(8,22,17,21,20,15); c.drawPath(q,p);
                q.reset(); q.moveTo(5,21); q.lineTo(5,16); q.lineTo(10,16); c.drawPath(q,p); break;
            case "copy":
                c.drawRoundRect(8,7,20,21,2,2,p); q.moveTo(15,3); q.lineTo(5,3); q.quadTo(3,3,3,5); q.lineTo(3,16); c.drawPath(q,p); break;
            case "share":
                c.drawLine(8,10,16,6,p); c.drawLine(8,14,16,18,p);
                c.drawCircle(5,12,3,p); c.drawCircle(19,5,3,p); c.drawCircle(19,19,3,p); break;
            case "quote":
                p.setStyle(Paint.Style.FILL); q.moveTo(3,5); q.lineTo(10,5); q.lineTo(10,12);
                q.quadTo(10,18,4,20); q.lineTo(3,17); q.quadTo(7,15,7,12); q.lineTo(3,12); q.close();
                q.moveTo(14,5); q.lineTo(21,5); q.lineTo(21,12); q.quadTo(21,18,15,20);
                q.lineTo(14,17); q.quadTo(18,15,18,12); q.lineTo(14,12); q.close(); c.drawPath(q,p); break;
            case "tune":
                c.drawLine(4,6,20,6,p); c.drawLine(4,12,20,12,p); c.drawLine(4,18,20,18,p);
                p.setStyle(Paint.Style.FILL); c.drawCircle(9,6,2.7f,p); c.drawCircle(16,12,2.7f,p); c.drawCircle(8,18,2.7f,p); break;
            case "back":
                q.moveTo(14,5); q.lineTo(7,12); q.lineTo(14,19); c.drawPath(q,p); c.drawLine(7,12,21,12,p); break;
            case "check": q.moveTo(5,12); q.lineTo(10,17); q.lineTo(20,6); c.drawPath(q,p); break;
            case "info": c.drawCircle(12,12,9,p); c.drawLine(12,11,12,17,p); c.drawPoint(12,7,p); break;
            default: c.drawCircle(12,12,8,p);
        }
        c.restore();
    }
}
