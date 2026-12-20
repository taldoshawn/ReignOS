package org.reignos.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static android.widget.LinearLayout.LayoutParams;

/** Painel do Launcher. Os rádios e as definições globais continuam a cargo do Android. */
public final class ControlActivity extends Activity {
    private static final int WHITE = 0xfff6f8ff, SOFT = 0xffbccae1, PANEL = 0xff1b2338;
    private static final int MINT = 0xff68e2c2, BLUE = 0xff8bbcff, PEACH = 0xffffb188;
    private static final int ICE = 0xff8aeaff, LILAC = 0xffc2a6ff, PINK = 0xffff9fa9;
    private static final int MEDIA = AudioManager.STREAM_MUSIC;
    private static final String LIGHT = "lightStep";
    private final Locale pt = Locale.forLanguageTag("pt-BR");
    private AudioManager audio;
    private TextView soundValue, lightValue, powerTitle, powerDetail, memoryDetail;
    private SeekBar light, volume;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        audio = getSystemService(AudioManager.class);
        setVolumeControlStream(MEDIA);
        setTitle("Central de controle");
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setVerticalScrollBarEnabled(false);
        page.setBackground(gradient(0, 0xff233450, 0xff12182c, 0xff080c16));
        if (Build.VERSION.SDK_INT >= 30) {
            page.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }

        int width = getResources().getConfiguration().screenWidthDp;
        int side = dp(Math.max(width < 360 ? 12 : 18, (width - 540) / 2));
        LinearLayout content = column();
        content.setPadding(side, dp(10), side, dp(24));
        page.addView(content, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout header = row();
        TextView heading = label("Central de controle", width < 360 ? 22 : 26, WHITE, true);
        heading.setAccessibilityHeading(true);
        heading.setLetterSpacing(-0.035f);
        header.addView(heading, flex(0));
        View close = icon(Mark.CLOSE, WHITE, 48, 13);
        close.setContentDescription("Fechar central de controle");
        action(close, 24, this::finish, 0x282b4267, 0x60394b6a);
        header.addView(close);
        content.addView(header);

        LinearLayout radios = row();
        radios.addView(tile(Mark.WIFI, MINT, 0xff174944, "Internet", "Wi-Fi e dados",
                () -> settings(Settings.Panel.ACTION_INTERNET_CONNECTIVITY,
                        Settings.ACTION_WIFI_SETTINGS)), flex(0));
        radios.addView(tile(Mark.BLUETOOTH, BLUE, 0xff263f74, "Bluetooth", "Dispositivos",
                () -> settings(Settings.ACTION_BLUETOOTH_SETTINGS)), flex(12));
        add(content, radios, 16);

        LinearLayout controls = column();
        controls.setBackground(gradient(26, PANEL, 0xff161e31));
        controls.setPadding(dp(16), dp(8), dp(16), dp(3));
        lightValue = label("", 14, PEACH, true);
        soundValue = label("", 14, ICE, true);
        light = control(controls, Mark.SUN, PEACH, "Brilho da central", lightValue,
                () -> settings(Settings.ACTION_DISPLAY_SETTINGS));
        light.setMax(20);
        light.setContentDescription("Brilho desta tela. No mínimo, usar o brilho do sistema.");
        int step = state == null ? 0 : state.getInt(LIGHT, 0);
        light.setProgress(step);
        changeLight(light.getProgress());
        light.setOnSeekBarChangeListener(new Adjust() {
            @Override public void apply(int position) { changeLight(position); }
        });
        View line = new View(this);
        line.setBackgroundColor(0x19ffffff);
        controls.addView(line, MATCH_PARENT, dp(1));
        volume = control(controls, Mark.VOLUME, ICE, "Volume de mídia", soundValue,
                () -> settings(Settings.Panel.ACTION_VOLUME, Settings.ACTION_SOUND_SETTINGS));
        volume.setOnSeekBarChangeListener(new Adjust() {
            @Override public void apply(int position) {
                try {
                    audio.setStreamVolume(MEDIA, position, 0);
                } catch (SecurityException | IllegalArgumentException denied) {
                    notice("O Android restringiu o volume. Confira o painel de som.");
                }
                // O sistema pode impor um teto para fones de ouvido.
                readVolume();
            }
        });
        add(content, controls, 12);

        LinearLayout devices = row();
        powerTitle = label("Energia", 17, WHITE, true);
        powerDetail = label("", 13, SOFT, false);
        memoryDetail = label("", 13, SOFT, false);
        devices.addView(tile(Mark.BATTERY, MINT, PANEL, powerTitle, powerDetail,
                () -> settings(Settings.ACTION_BATTERY_SAVER_SETTINGS)), flex(0));
        devices.addView(tile(Mark.PULSE, LILAC, PANEL, label("Monitor", 17, WHITE, true),
                memoryDetail, () -> open(new Intent().setClassName("org.reignos.monitor",
                "org.reignos.monitor.MonitorActivity"), "Reign Monitor indisponível")), flex(12));
        add(content, devices, 12);

        LinearLayout privacy = row();
        privacy.setBackground(gradient(26, PANEL, 0xff151e30));
        privacy.addView(shortcut(Mark.SHIELD, PINK, "Privacidade",
                Settings.ACTION_PRIVACY_SETTINGS), flex(0));
        privacy.addView(shortcut(Mark.LOCK, LILAC, "VPN",
                Settings.ACTION_VPN_SETTINGS), flex(0));
        privacy.addView(shortcut(Mark.GLOBE, BLUE, "Rede e DNS",
                Settings.ACTION_WIRELESS_SETTINGS), flex(0));
        add(content, privacy, 12);
        setContentView(page);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt(LIGHT, light.getProgress());
        super.onSaveInstanceState(out);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused || volume == null) return;
        readVolume();
        BatteryManager battery = getSystemService(BatteryManager.class);
        int percent = battery == null ? -1 : battery.getIntProperty(
                BatteryManager.BATTERY_PROPERTY_CAPACITY);
        powerTitle.setText(percent >= 0 && percent <= 100 ? "Bateria  " + percent + "%" : "Bateria");
        PowerManager power = getSystemService(PowerManager.class);
        powerDetail.setText(power == null ? "Economia de energia"
                : power.isPowerSaveMode() ? "Economia ativa" : "Economia inativa");
        ActivityManager am = getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        if (am != null) am.getMemoryInfo(info);
        memoryDetail.setText(info.totalMem > 0 ? String.format(pt, "%.2f GB disponíveis",
                info.availMem / 1e9) : "Diagnóstico");
    }

    @Override public boolean dispatchKeyEvent(KeyEvent key) {
        boolean result = super.dispatchKeyEvent(key);
        if (key.getAction() == KeyEvent.ACTION_UP && (key.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP
                || key.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN
                || key.getKeyCode() == KeyEvent.KEYCODE_VOLUME_MUTE)) {
            volume.post(this::readVolume);
        }
        return result;
    }

    private void readVolume() {
        if (audio == null || audio.isVolumeFixed()) {
            volume.setEnabled(false);
            soundValue.setText(audio == null ? "—" : "Fixo");
            return;
        }
        int max = audio.getStreamMaxVolume(MEDIA);
        int value = audio.getStreamVolume(MEDIA);
        volume.setMax(max);
        volume.setMin(audio.getStreamMinVolume(MEDIA));
        volume.setProgress(value);
        volume.setEnabled(max > volume.getMin());
        soundValue.setText(max > 0 ? Math.round(100f * value / max) + "%" : "—");
        if (Build.VERSION.SDK_INT >= 30) volume.setStateDescription(soundValue.getText());
    }

    /** Zero entrega a decisão ao sistema, 1–20 afetam só esta janela. */
    private void changeLight(int step) {
        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.screenBrightness = step == 0 ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                : step / 20f;
        getWindow().setAttributes(params);
        lightValue.setText(step == 0 ? "Sistema" : (step * 5) + "%");
        if (Build.VERSION.SDK_INT >= 30) light.setStateDescription(lightValue.getText());
    }

    private void settings(String... actions) {
        for (String action : actions) {
            try {
                startActivity(new Intent(action).setPackage("com.android.settings"));
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // Algumas edições Android não incluem todos os painéis.
            }
        }
        notice("Ajuste indisponível neste dispositivo");
    }

    private void open(Intent intent, String error) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException ignored) {
            notice(error);
        }
    }

    private void notice(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    private LinearLayout tile(Mark mark, int accent, int bg, String title, String detail, Runnable run) {
        return tile(mark, accent, bg, label(title, 17, WHITE, true), label(detail, 13, SOFT, false), run);
    }

    private LinearLayout tile(Mark mark, int accent, int bg, TextView title, TextView detail,
                              Runnable run) {
        LinearLayout card = column();
        card.setPadding(dp(15), dp(13), dp(15), dp(15));
        LinearLayout top = row();
        top.addView(icon(mark, accent, 36, 5));
        // The gap distributes width only. A generic WRAP_CONTENT view can
        // consume the full ScrollView height on the weighted measure pass.
        top.addView(new android.widget.Space(this), new LayoutParams(0, 0, 1f));
        top.addView(icon(Mark.ARROW, SOFT, 22, 2));
        card.addView(top, MATCH_PARENT, dp(36));
        add(card, title, 9);
        add(card, detail, 3);
        action(card, 26, run, bg, bg == PANEL ? 0xff161e31 : 0xff17243d);
        return card;
    }

    private View shortcut(Mark mark, int color, String title, String intent) {
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(2), dp(15), dp(2), dp(15));
        tile.addView(icon(mark, color, 36, 5));
        TextView name = label(title, 13, WHITE, true);
        name.setGravity(Gravity.CENTER);
        add(tile, name, 7);
        action(tile, 24, () -> settings(intent), Color.TRANSPARENT);
        return tile;
    }

    private SeekBar control(LinearLayout parent, Mark mark, int color, String title, TextView value,
                            Runnable run) {
        LinearLayout line = row();
        line.setMinimumHeight(dp(48));
        line.addView(icon(mark, color, 28, 2));
        line.addView(label(title, 15, WHITE, true), flex(10));
        line.addView(value);
        line.addView(icon(Mark.NEXT, SOFT, 16, 0));
        action(line, 14, run, Color.TRANSPARENT);
        line.setContentDescription(mark == Mark.SUN ? "Abrir configurações da tela"
                : "Abrir painel de som");
        parent.addView(line);
        SeekBar bar = new Strip(color);
        bar.setContentDescription(title);
        parent.addView(bar, MATCH_PARENT, dp(48));
        return bar;
    }

    private abstract static class Adjust implements SeekBar.OnSeekBarChangeListener {
        abstract void apply(int position);
        @Override public void onProgressChanged(SeekBar v, int value, boolean user) {
            v.invalidate();
            if (user) apply(value);
        }
        @Override public void onStartTrackingTouch(SeekBar bar) {}
        @Override public void onStopTrackingTouch(SeekBar bar) {}
    }

    private final class Strip extends SeekBar {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int tint;
        Strip(int tint) {
            super(ControlActivity.this);
            this.tint = tint;
            setThumb(null);
            setProgressDrawable(null);
            setBackground(null);
            setFilterTouchesWhenObscured(true);
            setPadding(dp(12), 0, dp(12), 0);
        }
        @Override protected void onDraw(Canvas canvas) {
            float edge = getPaddingLeft(), end = getWidth() - getPaddingRight();
            float part = (getProgress() - getMin()) / (float) Math.max(1, getMax() - getMin());
            if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) part = 1f - part;
            float x = edge + (end - edge) * part, y = getHeight() * 0.46f;
            float r = dp(5);
            pen.setColor(0xff34415a);
            canvas.drawRoundRect(0, y - r, getWidth(), y + r, r, r, pen);
            pen.setColor(isEnabled() ? tint : SOFT);
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            canvas.drawRoundRect(rtl ? x : 0, y - r, rtl ? getWidth() : x, y + r, r, r, pen);
            pen.setColor(WHITE);
            canvas.drawCircle(x, y, dp(isPressed() || isFocused() ? 12 : 10), pen);
        }
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBaselineAligned(false);
        return row;
    }

    private LinearLayout column() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        return col;
    }

    private LayoutParams flex(int gap) {
        LayoutParams p = new LayoutParams(0, WRAP_CONTENT, 1f);
        p.setMarginStart(dp(gap));
        return p;
    }

    private void add(LinearLayout container, View child, int top) {
        LayoutParams lp = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = dp(top);
        container.addView(child, lp);
    }

    private TextView label(String s, int size, int color, boolean medium) {
        TextView v = new TextView(this);
        v.setIncludeFontPadding(false);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        v.setText(s);
        return v;
    }

    private GradientDrawable gradient(int radius, int... colors) {
        GradientDrawable fill = new GradientDrawable();
        if (colors.length > 1) {
            fill.setOrientation(GradientDrawable.Orientation.TL_BR);
            fill.setColors(colors);
        } else {
            fill.setColor(colors[0]);
        }
        fill.setCornerRadius(dp(radius));
        return fill;
    }

    private void action(View view, int radius, Runnable run, int... colors) {
        view.setOnClickListener(tap -> run.run());
        view.setFocusable(true);
        GradientDrawable surface = gradient(radius, colors);
        if (colors[0] != Color.TRANSPARENT) surface.setStroke(dp(1), 0x11ffffff);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x36ffffff), surface,
                gradient(radius, WHITE)));
    }

    private int dp(float units) { return Math.round(units * getResources().getDisplayMetrics().density); }

    private enum Mark { WIFI, BLUETOOTH, SUN, VOLUME, BATTERY, PULSE, SHIELD, LOCK, GLOBE,
        CLOSE, ARROW, NEXT }

    private View icon(Mark mark, int color, int size, int padding) {
        View glyph = new Glyph(mark, color);
        glyph.setLayoutParams(new LayoutParams(dp(size), dp(size)));
        glyph.setPadding(dp(padding), dp(padding), dp(padding), dp(padding));
        return glyph;
    }

    private final class Glyph extends View {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path line = new Path();
        Glyph(Mark mark, int color) {
            super(ControlActivity.this);
            ink.setStyle(Paint.Style.STROKE);
            ink.setColor(color);
            ink.setStrokeCap(Paint.Cap.ROUND);
            ink.setStrokeJoin(Paint.Join.ROUND);
            ink.setStrokeWidth(1.85f);
            switch (mark) {
                case BLUETOOTH:
                    line.moveTo(6, 6); line.lineTo(17, 16.5f); line.lineTo(11.5f, 22);
                    line.lineTo(11.5f, 2); line.lineTo(17, 7.5f); line.lineTo(6, 18);
                    break;
                case SUN:
                    line.addCircle(12, 12, 4, Path.Direction.CW);
                    for (int deg = 0; deg < 360; deg += 45) {
                        float a = (float) Math.cos(Math.toRadians(deg));
                        float b = (float) Math.sin(Math.toRadians(deg));
                        line.moveTo(12 + 7 * a, 12 + 7 * b);
                        line.lineTo(12 + 10 * a, 12 + 10 * b);
                    }
                    break;
                case VOLUME:
                    line.moveTo(3, 9); line.lineTo(7, 9); line.lineTo(12, 5);
                    line.lineTo(12, 19); line.lineTo(7, 15); line.lineTo(3, 15); line.close();
                    line.addArc(9, 7, 18, 17, -45, 90);
                    line.addArc(3, 2, 22, 22, -45, 90);
                    break;
                case WIFI:
                    for (int n = 0; n < 3; n++) {
                        float r = 4.5f + 4.5f * n;
                        line.addArc(12 - r, 19 - r, 12 + r, 19 + r, 224, 92);
                    }
                    line.addCircle(12, 19, 0.45f, Path.Direction.CW);
                    break;
                case PULSE:
                    line.moveTo(2, 13); line.lineTo(7, 13); line.lineTo(10, 4);
                    line.lineTo(14, 20); line.lineTo(17, 11); line.lineTo(22, 11);
                    break;
                case BATTERY:
                    line.addRoundRect(2, 6, 20, 18, 3, 3, Path.Direction.CW);
                    line.moveTo(23, 10); line.lineTo(23, 14);
                    line.moveTo(12, 9); line.lineTo(9, 12); line.lineTo(13, 12); line.lineTo(10, 15);
                    break;
                case SHIELD:
                    line.moveTo(12, 2); line.lineTo(21, 6); line.quadTo(21, 18, 12, 22);
                    line.quadTo(3, 18, 3, 6); line.close();
                    line.moveTo(8, 12); line.lineTo(11, 15); line.lineTo(16, 9);
                    break;
                case LOCK:
                    line.addRoundRect(4, 10, 20, 21, 3, 3, Path.Direction.CW);
                    line.moveTo(7, 10); line.lineTo(7, 7); line.cubicTo(7, 1, 17, 1, 17, 7);
                    line.lineTo(17, 10); line.moveTo(12, 15); line.lineTo(12, 17);
                    break;
                case GLOBE:
                    line.addCircle(12, 12, 10, Path.Direction.CW);
                    line.addOval(8, 2, 16, 22, Path.Direction.CW);
                    line.moveTo(2, 12); line.lineTo(22, 12);
                    break;
                case CLOSE:
                    line.moveTo(5, 5); line.lineTo(19, 19);
                    line.moveTo(5, 19); line.lineTo(19, 5);
                    break;
                case ARROW:
                    line.moveTo(6, 18); line.lineTo(18, 6); line.lineTo(6, 6);
                    line.moveTo(18, 6); line.lineTo(18, 18);
                    break;
                case NEXT:
                    line.moveTo(9, 6); line.lineTo(15, 12); line.lineTo(9, 18);
                    break;
            }
        }

        @Override protected void onDraw(Canvas c) {
            float scale = (getWidth() - getPaddingLeft() - getPaddingRight()) / 24f;
            c.translate(getPaddingLeft(), getPaddingTop());
            c.scale(scale, scale);
            c.drawPath(line, ink);
        }
    }
}
