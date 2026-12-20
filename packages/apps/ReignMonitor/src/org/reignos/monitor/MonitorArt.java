package org.reignos.monitor;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Resolution-independent artwork. All measure values come from the latest snapshot. */
final class MonitorArt extends View {
    enum Mark {
        RAM, BATTERY, DISPLAY, REFRESH, NEXT, CLOSE, SHIELD, ENERGY, HOME,
        PRIVACY, NETWORK, VPN, HEAT, METER, BAR, TREND
    }
    private final Mark mark;
    private final int ink;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private Shader wash, line;
    private float progress = -1;
    private float[] measurements;
    private long[] times;

    MonitorArt(Context c, Mark mark, int ink) {
        super(c);
        this.mark = mark;
        this.ink = ink;
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStrokeJoin(Paint.Join.ROUND);
        // The adjacent labels already describe each reading to accessibility services.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setLevel(float value) {
        if (progress == value) return;
        progress = value;
        invalidate();
    }

    void setHistory(float[] fractions, long[] timestamps) {
        measurements = fractions;
        times = timestamps;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        if (w == 0 || h == 0) return;
        if (mark == Mark.METER) {
            line = new LinearGradient(0, 0, w, h, new int[]{0xffbbffec, ink, 0xff39a9e7},
                    null, Shader.TileMode.CLAMP);
        } else if (mark == Mark.TREND) {
            wash = new LinearGradient(0, 0, 0, h, 0x6068e2c2, 0x0068e2c2, Shader.TileMode.CLAMP);
        }
    }

    private void drawTrend(Canvas c) {
        int n = measurements.length;
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        brush.setColor(0x25ffffff);
        brush.setStrokeWidth(d);
        for (int i = 1; i <= 4; i++) c.drawLine(0, h * i / 4, w, h * i / 4, brush);
        path.rewind();
        long window = Math.max(1, times[n - 1] - times[0]);
        for (int i = 0; i < n; i++) {
            float x = w * (times[i] - times[0]) / window;
            float y = 2*d + (h - 4*d) * (1 - measurements[i]);
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        brush.setColor(ink);
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(2 * d);
        c.drawPath(path, brush);
        path.lineTo(w, h);
        path.lineTo(0, h);
        path.close();
        brush.setStyle(Paint.Style.FILL);
        brush.setShader(wash);
        c.drawPath(path, brush);
        brush.setShader(null);
    }

    @Override protected void onDraw(Canvas c) {
        if (mark == Mark.TREND) {
            drawTrend(c);
            return;
        }
        if (mark == Mark.BAR) {
            float w = getWidth(), h = getHeight();
            brush.setColor(0x20ffffff);
            c.drawRoundRect(0, 0, w, h, h/2, h/2, brush);
            if (progress > 0) {
                brush.setColor(ink);
                c.drawRoundRect(0, 0, w * Math.min(1, progress), h, h/2, h/2, brush);
            }
            return;
        }
        if (mark == Mark.METER) {
            float center = getWidth() / 2f, weight = center * .18f;
            float r = center - weight;
            box.set(center-r, center-r, center+r, center+r);
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeWidth(weight);
            brush.setColor(0x265ccbb7);
            c.drawOval(box, brush);
            if (progress > 0) {
                brush.setColor(ink);
                brush.setShader(line);
                c.drawArc(box, -90, 360 * Math.min(1, progress), false, brush);
                brush.setShader(null);
                if (progress < 1) {
                    double angle = (progress - .25) * 2 * Math.PI;
                    brush.setColor(0xffe4fffa);
                    brush.setStyle(Paint.Style.FILL);
                    c.drawCircle(center + r*(float)Math.cos(angle),
                            center + r*(float)Math.sin(angle), weight*.27f, brush);
                }
            }
            return;
        }
        c.save();
        c.scale(getWidth()/24f, getHeight()/24f);
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(1.85f);
        brush.setColor(ink);
        path.rewind();
        switch (mark) {
            case RAM:
                c.drawRoundRect(5, 5, 19, 19, 3, 3, brush);
                c.drawRoundRect(9, 9, 15, 15, 1, 1, brush);
                for (int i = 8; i <= 16; i += 4) {
                    c.drawLine(i, 2.3f, i, 5, brush);
                    c.drawLine(i, 19, i, 21.7f, brush);
                    c.drawLine(2.3f, i, 5, i, brush);
                    c.drawLine(19, i, 21.7f, i, brush);
                }
                break;
            case BATTERY:
                c.drawRoundRect(1.5f, 6, 19, 18, 3, 3, brush);
                c.drawLine(22, 10.2f, 22, 13.8f, brush);
                if (progress > 0) {
                    brush.setStyle(Paint.Style.FILL);
                    c.drawRoundRect(4, 8.5f, 4 + 12.5f*progress, 15.5f, 1, 1, brush);
                }
                break;
            case DISPLAY:
                c.drawRoundRect(2, 4, 22, 18, 3, 3, brush);
                c.drawLine(9, 21, 15, 21, brush);
                path.moveTo(6, 12); path.lineTo(9, 12); path.lineTo(11, 8);
                path.lineTo(13, 14); path.lineTo(15, 10); path.lineTo(18, 10);
                break;
            case REFRESH:
                c.drawArc(3.7f, 3.7f, 20.3f, 20.3f, 0, 331, false, brush);
                path.moveTo(19.7f, 3.1f); path.lineTo(19.7f, 8.1f); path.lineTo(14.7f, 8.1f);
                break;
            case NEXT:
                path.moveTo(9, 5); path.lineTo(16, 12); path.lineTo(9, 19);
                brush.setStrokeWidth(2.5f);
                break;
            case CLOSE:
                c.drawLine(6, 6, 18, 18, brush); c.drawLine(18, 6, 6, 18, brush);
                break;
            case SHIELD:
                path.moveTo(12, 2); path.lineTo(20, 5.5f); path.lineTo(20, 10);
                path.quadTo(20, 18, 12, 22); path.quadTo(4, 18, 4, 10);
                path.lineTo(4, 5.5f); path.close();
                c.drawCircle(12, 10, 1.6f, brush);
                c.drawLine(12, 11.6f, 12, 14.7f, brush);
                break;
            case ENERGY:
                path.moveTo(13.7f, 2); path.lineTo(4.5f, 13.5f); path.lineTo(11, 13.5f);
                path.lineTo(10.3f, 22); path.lineTo(19.5f, 10.5f); path.lineTo(13, 10.5f);
                path.close();
                break;
            case HOME:
                path.moveTo(3, 10); path.lineTo(12, 3); path.lineTo(21, 10);
                path.lineTo(21, 20); path.lineTo(15, 20); path.lineTo(15, 14);
                path.lineTo(9, 14); path.lineTo(9, 20); path.lineTo(3, 20); path.close();
                break;
            case PRIVACY:
                c.drawRoundRect(4, 10, 20, 21, 3, 3, brush);
                c.drawArc(7, 2, 17, 12, 180, 180, false, brush);
                c.drawLine(7, 7, 7, 10, brush); c.drawLine(17, 7, 17, 10, brush);
                c.drawLine(12, 14, 12, 17, brush);
                break;
            case NETWORK:
                for (int r = 5; r <= 15; r += 5)
                    c.drawArc(12-r, 20-r, 12+r, 20+r, 228, 84, false, brush);
                c.drawPoint(12, 20, brush);
                break;
            case VPN:
                c.drawCircle(8, 9, 5.5f, brush);
                c.drawPoint(7, 8, brush);
                path.moveTo(12, 13); path.lineTo(20, 21); path.lineTo(22, 19);
                path.lineTo(19, 16); path.lineTo(20, 15);
                break;
            case HEAT:
                path.moveTo(9, 13);
                path.lineTo(9, 5); path.cubicTo(9, 1, 15, 1, 15, 5); path.lineTo(15, 13);
                path.arcTo(7, 12, 17, 22, -53, 286, false);
                c.drawLine(12, 10, 12, 17, brush);
                c.drawCircle(12, 17, 1.2f, brush);
                break;
            default: break;
        }
        if (!path.isEmpty()) c.drawPath(path, brush);
        c.restore();
    }
}
