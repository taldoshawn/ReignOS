package org.reignos.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.Calendar;

/** Small, offline icon pack. All unspecified activities keep their actual package artwork. */
final class Glyph {
    final Canvas c;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    final Path mask = new Path();
    static final int WHITE = 0xffffffff, NIGHT = 0xff121932;
    private Glyph(Bitmap bitmap) {
        c = new Canvas(bitmap);
        c.scale(bitmap.getWidth()/100f,bitmap.getHeight()/100f);
        mask.moveTo(50,0); mask.cubicTo(92,0,100,8,100,50);
        mask.cubicTo(100,92,92,100,50,100); mask.cubicTo(8,100,0,92,0,50);
        mask.cubicTo(0,8,8,0,50,0); mask.close();
    }
    static void render(Bitmap b, String pkg, Drawable fallback, boolean original) {
        if (original) {
            fallback.setBounds(0,0,b.getWidth(),b.getHeight());
            fallback.draw(new Canvas(b));
            return;
        }
        Glyph g = new Glyph(b);
        int layer = g.c.save();
        g.c.clipPath(g.mask);
        if (!g.draw(pkg)) {
            g.base(0xfff4f6ff,0xffd8ddfa);
            int pad=fallback instanceof android.graphics.drawable.AdaptiveIconDrawable ? -15 : 12;
            fallback.setBounds(pad,pad,100-pad,100-pad);
            fallback.draw(g.c);
        }
        g.c.restoreToCount(layer);
        g.stroke(0x44ffffff,1.5f); g.c.drawPath(g.mask,g.p);
    }
    void fill(int color) { p.setShader(null); p.setColor(color); p.setStyle(Paint.Style.FILL); }
    void stroke(int color,float w) {
        fill(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w);
        p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND);
    }
    void base(int from, int to) {
        fill(WHITE);
        p.setShader(new LinearGradient(22,0,75,100,from,to,Shader.TileMode.CLAMP));
        c.drawRect(0,0,100,100,p);
    }
    void box(float l,float t,float r,float b,float radius,int color) {
        fill(color); c.drawRoundRect(l,t,r,b,radius,radius,p);
    }
    void disk(float x,float y,float r,int color) { fill(color); c.drawCircle(x,y,r,p); }
    void ring(float x,float y,float r,float w,int color) { stroke(color,w); c.drawCircle(x,y,r,p); }
    void line(float x,float y,float endX,float endY,float w,int color) {
        stroke(color,w); c.drawLine(x,y,endX,endY,p);
    }
    void shape(int color,float... path) {
        Path out=new Path(); out.moveTo(path[0],path[1]);
        for(int i=2;i<path.length;i+=2) out.lineTo(path[i],path[i+1]);
        out.close(); fill(color); c.drawPath(out,p);
    }
    private boolean draw(String pkg) {
        switch (pkg) {
        case "com.android.calendar":
        case "org.lineageos.etar":
            base(WHITE,0xffe5eafe); box(0,0,100,29,0,0xffff5460);
            for(int x=28;x<80;x+=44) {box(x-4,6,x+4,21,4,0x339e1a32);box(x-3,5,x+3,18,3,WHITE);}
            fill(0xff152044); p.setTextSize(52); p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.create("sans-serif-medium",0));
            c.drawText(String.valueOf(Calendar.getInstance().get(Calendar.DAY_OF_MONTH)),50,80,p);
            break;
        case "com.android.settings":
            base(0xffcdd8ea,0xff7c88a1);
            for(int i=0;i<12;i++){box(45,12,55,29,2,NIGHT);c.rotate(30,50,50);}
            ring(50,50,25,11,NIGHT); disk(50,50,16,0xffe8f0ff); disk(50,50,10,0xff434e69);
            break;
        case "com.android.deskclock":
            base(0xff303958,0xff0b0e1e); disk(50,50,42,WHITE);
            for(int i=0;i<12;i++){line(50,14,50,19,2.7f,NIGHT);c.rotate(30,50,50);}
            line(50,50,33,36,6,NIGHT); line(50,50,70,33,5,NIGHT);
            line(50,50,58,78,2.5f,0xffff563b); disk(50,50,4,0xffff563b); break;
        case "com.android.dialer":
        case "com.google.android.dialer":
            base(0xff52ec9c,0xff00ae66);
            c.rotate(-44,50,50);
            box(29,15,61,36,7,WHITE);box(29,64,61,85,7,WHITE);
            stroke(WHITE,14); c.drawArc(29,13,78,87,126,108,false,p); break;
        case "com.android.messaging":
        case "com.google.android.apps.messaging":
            base(0xff60d9ff,0xff0866f5);
            shape(WHITE,30,62,24,82,49,71);
            box(16,21,84,74,24,WHITE);
            for(int x=34;x<70;x+=16)disk(x,48,4,0xff4299ff);
            break;
        case "com.android.music":
        case "org.lineageos.eleven":
            base(0xffff8d71,0xffef1559);
            shape(WHITE,36,30,75,20,75,34,36,44);
            line(38,37,38,68,5,WHITE);line(73,32,73,60,5,WHITE);
            disk(30,70,11,WHITE);disk(65,62,11,WHITE);break;
        case "com.android.contacts":
            base(0xffffba56,0xffff5f47);
            disk(50,37,17,WHITE);box(20,58,80,80,13,WHITE);break;
        case "com.android.camera2":
        case "org.lineageos.aperture":
            base(0xfff3f5fd,0xff8799ad);
            box(12,28,88,78,11,NIGHT);box(29,20,64,36,6,NIGHT);
            disk(50,53,21,0xff59607f);disk(50,53,18,0xff080d22);disk(50,53,11,0xff253474);
            disk(45,48,4,0xff92dcff);disk(77,37,3,0xffffca62);break;
        case "com.android.documentsui":
        case "com.google.android.documentsui":
            base(0xff5bc9ff,0xff2450f9);
            box(14,24,49,57,7,0xffbedbff);box(14,31,86,68,6,0xffbedbff);
            box(19,37,81,59,4,0xff8aacff);box(13,42,87,75,8,WHITE);break;
        case "com.android.calculator2":
        case "com.android.calculator":
            base(0xff454d64,NIGHT);
            line(20,31,40,31,5,WHITE);line(30,21,30,41,5,WHITE);
            line(60,31,80,31,5,WHITE);
            line(22,61,38,77,5,WHITE);line(22,77,38,61,5,WHITE);
            disk(70,69,19,0xffff9747);
            line(62,65,78,65,4,WHITE);line(62,73,78,73,4,WHITE); break;
        case "com.android.gallery3d":
        case "org.lineageos.glimpse":
            base(0xff8c91ff,0xff7031d2);
            disk(65,33,11,0xffffdc65);
            shape(0xff83f5d7,8,77,39,34,68,77);
            shape(WHITE,34,77,67,49,91,77);
            break;
        case "com.android.quicksearchbox":
            base(0xffbb84ff,0xff5944e8);
            line(58,58,77,77,10,WHITE);ring(44,44,22,8,WHITE);break;
        case "org.chromium.webview_shell":
        case "org.lineageos.jelly":
        case "com.android.browser":
            base(0xff72e8ed,0xff0a6de8);ring(50,50,34,4,WHITE);
            stroke(WHITE,3);c.drawOval(35,16,65,84,p);
            line(18,42,82,42,3,WHITE);line(18,58,82,58,3,WHITE);break;
        case "org.reignos.monitor":
            base(0xff293f62,0xff09162c);ring(50,50,35,5,0x5565ffdb);
            stroke(0xff64ffdc,5);c.drawArc(15,15,85,85,105,238,false,p);
            Path pulse = new Path(); pulse.moveTo(24,53);pulse.lineTo(36,53);
            pulse.lineTo(45,32);pulse.lineTo(55,68);pulse.lineTo(64,48);pulse.lineTo(76,48);
            stroke(0xff7fffe1,5); c.drawPath(pulse,p); break;
        case "com.android.stk":
            base(0xff36e2be,0xff098a96);box(25,16,75,84,8,WHITE);
            box(33,36,67,73,5,0xffffcb53);line(50,36,50,73,3,WHITE);line(33,54,67,54,3,WHITE);break;
        default: return false;
        }
        return true;
    }
}
