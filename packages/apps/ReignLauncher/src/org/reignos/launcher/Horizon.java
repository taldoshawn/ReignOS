package org.reignos.launcher;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;


/** Resolution independent wallpaper. Build the paths once, not on scroll or clock ticks. */
final class Horizon extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final boolean ocean;
    private final Picture art = new Picture();
    private boolean dim;

    private void ribbon(Canvas c, Path shape, float x1, float y1, float x2, float y2,
                        int... colors) {
        paint.setShader(new LinearGradient(x1,y1,x2,y2,palette(colors),null,Shader.TileMode.CLAMP));
        c.drawPath(shape,paint);
    }

    Horizon(boolean ocean) {
        this.ocean = ocean;
        Canvas c = art.beginRecording(420,900);
        ribbon(c,sky(),0,0,350,610,0xff101a47,0xff424498,0xff99599c,0xff191648);
        // Two folds meet just above the app shelf. No backdrop blur or image buffers.
        paint.setShader(new RadialGradient(354,255,270,palette(new int[]{
                0xffffdca8,0xfff99c84,0x77f76c93,0x00c6559d}),null,Shader.TileMode.CLAMP));
        c.drawRect(0,0,420,620,paint);
        ribbon(c,fold(52,128,245,199,109,263,false),45,127,-16,317,
                0xff644ab2,0xffc971b4,0xffff9a8c,0xffffdd9b);
        ribbon(c,fold(74,128,259,237,112,267,false),115,125,27,348,
                0xff413098,0xffa845a3,0xfff66e8c,0xffffca8b);
        ribbon(c,fold(111,119,257,273,147,275,false),100,162,33,341,
                0xff773aa8,0xffe45891,0xffff997a,0xffffcf94);
        ribbon(c,fold(182,124,274,271,159,308,false),140,188,145,351,
                0xffff9e92,0xffdc4185,0xff7a368f,0xff351168);
        ribbon(c,fold(46,337,302,135,158,329,true),219,191,286,378,
                0xffffe6b5,0xffff986c,0xfffa5377,0xffb03a90,0xff572997);
        ribbon(c,fold(118,345,282,129,177,365,true),211,208,266,358,
                0xffffc286,0xffff7768,0xffe14383,0xff8f3494,0xff341068);
        ribbon(c,fold(175,326,284,164,209,378,true),157,218,224,442,
                0xffffa292,0xffdd3982,0xff6b2a88,0xff250e52,0xff140e3d);
        ribbon(c,fold(255,68,398,247,242,443,false),168,291,125,521,
                0xffbe65d1,0xff6034b3,0xff20126a,0xff120c43);
        ribbon(c,fold(274,100,390,253,273,457,false),130,282,69,537,
                0xff8545c7,0xff37249e,0xff150d62,0xff100b39);
        ribbon(c,fold(344,316,552,80,372,645,true),148,429,243,730,
                0xff7d7cf5,0xff394ac6,0xff172171,0xff080e32,0xff080f28);
        ribbon(c,fold(367,306,562,127,397,680,true),146,444,217,691,
                0xff607bee,0xff263bb0,0xff111c6b,0xff080d30);
        ribbon(c,fold(538,94,703,315,534,793,false),65,558,11,776,
                0xff20347e,0xff14195d,0xff0a1039,0xff080d27);
        ribbon(c,sky(),0,0,0,900,0x22081236,0x00040928,0x5a050923,0x33030e26,0x7004091c);
        art.endRecording();
        paint.setShader(null);
    }
    private int[] palette(int[] colors) {
        if (ocean) for (int i=0; i<colors.length; i++) {
            int r=Color.red(colors[i]), g=Color.green(colors[i]), b=Color.blue(colors[i]);
            colors[i]=Color.argb(Color.alpha(colors[i]), (g+2*b)/9, (6*r+4*g)/10,
                    Math.min(255,8+(4*r+7*b)/10));
        }
        return colors;
    }
    private static Path fold(float left, float a, float b, float d, float e, float right, boolean flip) {
        float start=flip?420:0, end=420-start;
        Path path=new Path();
        path.moveTo(start,left);
        path.cubicTo(a,b,d,e,end,right);
        path.lineTo(end,900);
        path.lineTo(start,900);
        path.close();
        return path;
    }
    private static Path sky() {
        Path path=new Path();
        path.addRect(0,0,420,900,Path.Direction.CW);
        return path;
    }
    void shade(boolean value) {
        if (dim != value) { dim = value; invalidateSelf(); }
    }
    @Override public void draw(Canvas c) {
        int restore = c.save();
        Rect b = getBounds();
        c.translate(b.left,b.top);
        c.scale(b.width()/420f,b.height()/900f);
        c.drawPicture(art);
        c.restoreToCount(restore);
        if (dim) c.drawColor(0xb9080c18);
    }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }

    static Drawable glass(float radius, boolean strong) {
        GradientDrawable p = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                strong ? new int[]{0x564c6792,0x53465b89} : new int[]{0x42a2abc6,0x32344175});
        p.setCornerRadius(radius);
        p.setStroke(1,0x50ffffff);
        return new RippleDrawable(ColorStateList.valueOf(0x35ffffff),p,null);
    }

    static Drawable tool(float dp, boolean game) {
        int size = Math.round(22*dp);
        Bitmap b = Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        canvas.scale(size/24f,size/24f);
        Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        ink.setColor(Color.WHITE);
        ink.setStrokeWidth(1.8f); ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND); ink.setStrokeJoin(Paint.Join.ROUND);
        if (game) {
            Path pad=new Path();
            pad.moveTo(7,5); pad.lineTo(17,5); pad.quadTo(20,5,21,10);
            pad.lineTo(22,17); pad.quadTo(21,21,18,19); pad.lineTo(15,16);
            pad.lineTo(9,16); pad.lineTo(6,19); pad.quadTo(2,21,2,17);
            pad.lineTo(3,10); pad.quadTo(4,5,7,5); pad.close();
            canvas.drawPath(pad,ink);
            canvas.drawLine(6,10.5f,10,10.5f,ink); canvas.drawLine(8,8.5f,8,12.5f,ink);
            canvas.drawPoint(15,11.5f,ink); canvas.drawPoint(17.5f,9,ink);
        } else {
            canvas.drawRoundRect(2.5f,3.5f,21.5f,11.5f,4,4,ink);
            canvas.drawRoundRect(3,14,21,21,3.5f,3.5f,ink);
        }
        if (!game) { ink.setStyle(Paint.Style.FILL); canvas.drawCircle(7,7.5f,2.2f,ink);canvas.drawCircle(17,17.5f,2.1f,ink); }
        return new BitmapDrawable(android.content.res.Resources.getSystem(),b);
    }
}
