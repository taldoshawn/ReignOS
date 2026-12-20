package org.reignos.monitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** Small, static vector illustrations. All geometry and shaders are built once. */
final class RootArt extends View {
    static final int SHIELD = 0, BACK = 1, NEXT = 2, APPS = 3, LOG = 4, KEY = 5, DEV = 6;
    private final int icon, color;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path facet = new Path();
    private Shader glow, shell, crystal;

    RootArt(Context context, int icon, int color) {
        super(context);
        this.icon = icon;
        this.color = color;
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        switch (icon) {
            case SHIELD:
                glow = new RadialGradient(0, 0, 74, 0x604afad3, 0x004afad3, Shader.TileMode.CLAMP);
                shell = new LinearGradient(-21, -36, 22, 33,
                        new int[]{0xffedfff9, 0xff5fe5bb, 0xff278bc4}, null, Shader.TileMode.CLAMP);
                crystal = new LinearGradient(-21, -36, 22, 33,
                        new int[]{0xff48c6ac, 0xff135d67, 0xff10314a}, null, Shader.TileMode.CLAMP);
                path.moveTo(0, -36);
                path.cubicTo(5, -36, 15, -30, 28, -26);
                path.quadTo(31, -25, 31, -21);
                path.cubicTo(31, 10, 27, 23, 0, 36);
                path.cubicTo(-27, 23, -31, 10, -31, -21);
                path.quadTo(-31, -25, -28, -26);
                path.cubicTo(-15, -30, -5, -36, 0, -36);
                path.close();
                facet.moveTo(0, -36);
                facet.lineTo(0, 36);
                facet.lineTo(-31, -24);
                facet.close();
                break;
            case BACK:
            case NEXT:
                path.moveTo(15, 5); path.lineTo(8, 12); path.lineTo(15, 19); break;
            case DEV:
                path.moveTo(7, 7); path.lineTo(2, 12); path.lineTo(7, 17);
                path.moveTo(17, 7); path.lineTo(22, 12); path.lineTo(17, 17);
                path.moveTo(14, 4); path.lineTo(10, 20); break;
            case LOG:
                path.moveTo(12, 7); path.lineTo(12, 12); path.lineTo(15, 14);
                path.moveTo(2, 5); path.lineTo(2, 10); path.lineTo(7, 10); break;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float unit = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(),
                getHeight() - getPaddingTop() - getPaddingBottom()) / (icon == SHIELD ? 112f : 24f);
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        canvas.scale(unit, unit);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.9f);
        paint.setColor(color);
        if (icon == SHIELD) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(glow);
            canvas.drawCircle(0, 0, 74, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(.8f);
            for (int i = 0; i < 3; i++) {
                paint.setColor(0x4973ffdb - i * 0x14000000);
                canvas.drawOval(-69 - 26*i, -26 - 8*i, 69 + 26*i, 26 + 8*i, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff88fae0);
            canvas.drawCircle(-69, 0, 2.1f, paint);
            canvas.drawCircle(82, -17, 1.6f, paint);
            canvas.drawCircle(56, 15, 2.3f, paint);
            paint.setShader(shell);
            canvas.drawPath(path, paint);
            canvas.scale(.91f, .91f);
            paint.setShader(crystal);
            canvas.drawPath(path, paint);
            paint.setShader(null);
            paint.setColor(0x2483ffe2);
            canvas.drawPath(facet, paint);
            paint.setColor(0xffd8ffef);
            canvas.drawCircle(0, -5, 7, paint);
            canvas.drawRoundRect(-3, -5, 3, 12, 3, 3, paint);
            return;
        }
        if (icon == NEXT) canvas.scale(-1, 1);
        canvas.translate(-12, -12);
        if (icon == APPS) {
            for (int x = 3; x <= 14; x += 11)
                for (int y = 3; y <= 14; y += 11)
                    canvas.drawRoundRect(x, y, x+7, y+7, 2, 2, paint);
        } else if (icon == KEY) {
            canvas.drawRoundRect(5, 10, 19, 21, 3, 3, paint);
            canvas.drawArc(8, 3, 16, 17, 180, 180, false, paint);
            canvas.drawLine(12, 14, 12, 16, paint);
        } else {
            if (icon == LOG) canvas.drawArc(3, 3, 21, 21, 198, 306, false, paint);
            canvas.drawPath(path, paint);
        }
    }
}
