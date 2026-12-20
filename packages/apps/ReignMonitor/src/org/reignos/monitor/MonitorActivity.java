package org.reignos.monitor;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Debug;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

import org.reignos.monitor.MonitorArt.Mark;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Foreground-only dashboard. The three tiles open details of the same captured sample. */
public final class MonitorActivity extends Activity {
    private static final int NIGHT = 0xff080c16, PANEL = 0xff171f31, TEXT = 0xfff6f9ff,
            SECONDARY = 0xffabb8cd, MINT = 0xff68e2c2, PEACH = 0xffffb380,
            BLUE = 0xff89beff, LILAC = 0xffb5a4ff, RED = 0xffff948b;
    private static final Locale PT = new Locale("pt", "BR");
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", 0);
    private static final int UNKNOWN = Integer.MIN_VALUE;
    private static final long INTERVAL_MS = 5000;
    private final DateFormat clock = DateFormat.getTimeInstance(DateFormat.MEDIUM, PT);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::refresh;
    private final ActivityManager.MemoryInfo ram = new ActivityManager.MemoryInfo();
    private final float[] history = new float[36];
    private final long[] elapsed = new long[history.length];
    private int samples;
    private boolean automatic, foreground, compact;
    private Dialog sheet;
    private TextView time, mode, available, total, ratio, low, charge, degrees, rate, peak, heat, saver;
    private View dot;
    private MonitorArt meter, batteryIcon, batteryBar, displayBar;
    private String thermal, charging, resolution;
    private int millivolts, microamps;
    private float batteryFraction;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private static String fmt(String pattern, Object... args) {
        return String.format(PT, pattern, args);
    }
    // SI gigabytes, as printed on device specifications. Do not substitute installed RAM
    // for the capacity the OS can actually address.
    private static String gb(long bytes) { return fmt("%.2f GB", bytes / 1e9); }

    private static CharSequence withUnit(String number, String suffix) {
        SpannableString s = new SpannableString(number + suffix);
        s.setSpan(new RelativeSizeSpan(.62f), number.length(), s.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private LinearLayout box(boolean horizontal) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        row.setBaselineAligned(false);
        if (horizontal) row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private static LinearLayout.LayoutParams flexible() {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
    }

    private void append(LinearLayout parent, View child, int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(margin);
        parent.addView(child, params);
    }

    private void space(LinearLayout row, int n) {
        row.addView(new android.widget.Space(this), dp(n), 1);
    }

    private TextView text(String value, int size, int color, boolean strong) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        if (strong) t.setTypeface(MEDIUM);
        if (size >= 23) t.setLetterSpacing(-.035f);
        return t;
    }

    private TextView label(LinearLayout parent, String value, int size, int color, int top) {
        TextView t = text(value, size, color, false);
        append(parent, t, top);
        return t;
    }

    private GradientDrawable shape(int radius, int... colors) {
        GradientDrawable g = new GradientDrawable();
        if (colors.length == 1) g.setColor(colors[0]);
        else {
            g.setOrientation(GradientDrawable.Orientation.TL_BR);
            g.setColors(colors);
        }
        g.setCornerRadius(dp(radius));
        return g;
    }

    private void button(View v, int radius, View.OnClickListener onClick, int... colors) {
        GradientDrawable bg = shape(radius, colors);
        if (colors[0] != Color.TRANSPARENT) bg.setStroke(1, 0x16ffffff);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22ffffff), bg,
                shape(radius, Color.WHITE)));
        v.setFocusable(true);
        v.setOnClickListener(onClick);
    }

    private MonitorArt icon(LinearLayout row, Mark mark, int size, int ink) {
        MonitorArt art = new MonitorArt(this, mark, ink);
        row.addView(art, dp(size), dp(size));
        return art;
    }

    private void circle(LinearLayout row, Mark mark, String description, View.OnClickListener action) {
        LinearLayout holder = box(true);
        holder.setGravity(Gravity.CENTER);
        holder.setContentDescription(description);
        row.addView(holder, dp(48), dp(48));
        button(holder, 24, action, PANEL);
        icon(holder, mark, 22, TEXT);
    }

    private LinearLayout heading(LinearLayout parent, String title, Mark glyph, int color) {
        LinearLayout row = box(true);
        append(parent, row, 0);
        MonitorArt art = icon(row, glyph, 20, color);
        if (glyph == Mark.BATTERY) batteryIcon = art;
        space(row, 7);
        row.addView(text(title, 15, TEXT, true), flexible());
        if (glyph != Mark.RAM) icon(row, Mark.NEXT, 14, SECONDARY);
        return row;
    }

    private void header(LinearLayout parent) {
        LinearLayout row = box(true);
        append(parent, row, 0);
        LinearLayout leading = box(false);
        row.addView(leading, flexible());
        TextView title = text("Monitor", 35, TEXT, true);
        title.setAccessibilityHeading(true);
        leading.addView(title);
        time = label(leading, "", 13, SECONDARY, 3);
        LinearLayout actions = compact ? box(true) : row;
        if (compact) append(parent, actions, 12);
        LinearLayout chip = box(true);
        chip.setMinimumHeight(dp(48));
        chip.setPadding(dp(14), 0, dp(14), 0);
        button(chip, 24, v -> {
            automatic = !automatic;
            getPreferences(MODE_PRIVATE).edit().putBoolean("auto", automatic).apply();
            selectMode();
            refresh();
        }, PANEL);
        actions.addView(chip, WRAP_CONTENT, WRAP_CONTENT);
        dot = new View(this);
        chip.addView(dot, dp(7), dp(7));
        space(chip, 7);
        mode = text("", 13, MINT, true);
        chip.addView(mode, WRAP_CONTENT, WRAP_CONTENT);
        space(actions, 8);
        circle(actions, Mark.REFRESH, "Atualizar agora", v -> {
            refresh();
            v.announceForAccessibility("Leitura atualizada");
        });
        selectMode();
    }

    private void selectMode() {
        int tint = automatic ? MINT : SECONDARY;
        mode.setText(automatic ? "Ao vivo" : "Manual");
        mode.setTextColor(tint);
        dot.setBackground(shape(4, tint));
        View chip = (View) mode.getParent();
        chip.setSelected(automatic);
        chip.setContentDescription(automatic ? "Pausar leitura automática a cada 5 segundos"
                : "Ativar leitura automática a cada 5 segundos");
    }

    private void memoryTile(LinearLayout parent) {
        LinearLayout card = box(true);
        button(card, 26, v -> memoryDetails(), 0xff183a40, 0xff15313c, 0xff142536);
        card.setPadding(dp(19), dp(16), dp(14), dp(16));
        append(parent, card, 21);
        LinearLayout column = box(false);
        card.addView(column, flexible());
        heading(column, "Memória RAM", Mark.RAM, MINT);
        available = text("", compact ? 31 : 38, TEXT, true);
        append(column, available, 12);
        total = label(column, "", 13, 0xffbfdbdb, 3);
        low = label(column, "Memória baixa", 13, RED, 5);
        low.setVisibility(View.GONE);
        FrameLayout dial = new FrameLayout(this);
        int diameter = dp(compact ? 87 : 111);
        card.addView(dial, diameter, diameter);
        meter = new MonitorArt(this, Mark.METER, MINT);
        dial.addView(meter, MATCH_PARENT, MATCH_PARENT);
        ratio = text("", 24, TEXT, true);
        ratio.setGravity(Gravity.CENTER);
        ratio.setMaxLines(1);
        ratio.setAutoSizeTextTypeUniformWithConfiguration(12, 24, 1, TypedValue.COMPLEX_UNIT_SP);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                Math.round(diameter * .61f), MATCH_PARENT, Gravity.CENTER);
        dial.addView(ratio, p);
    }

    private LinearLayout tile(LinearLayout parent, String title, Mark glyph, int tint,
                              View.OnClickListener action) {
        LinearLayout card = box(false);
        card.setPadding(dp(16), dp(17), dp(16), dp(17));
        button(card, 24, action, PANEL);
        if (compact) append(parent, card, 12);
        else parent.addView(card, flexible());
        heading(card, title, glyph, tint);
        return card;
    }

    private MonitorArt bar(LinearLayout card, int color) {
        MonitorArt bar = new MonitorArt(this, Mark.BAR, color);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, dp(5));
        params.topMargin = dp(15);
        card.addView(bar, params);
        return bar;
    }

    private void measurements(LinearLayout parent) {
        LinearLayout tiles = box(!compact);
        append(parent, tiles, compact ? 0 : 12);
        LinearLayout battery = tile(tiles, "Bateria", Mark.BATTERY, PEACH, v -> batteryDetails());
        charge = text("", 31, TEXT, true);
        append(battery, charge, 13);
        degrees = label(battery, "", 13, SECONDARY, 3);
        batteryBar = bar(battery, PEACH);
        if (!compact) space(tiles, 12);
        LinearLayout screen = tile(tiles, "Tela", Mark.DISPLAY, BLUE, v -> displayDetails());
        rate = text("", 31, TEXT, true);
        append(screen, rate, 13);
        peak = label(screen, "", 13, SECONDARY, 3);
        displayBar = bar(screen, BLUE);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "Painel indisponível neste sistema", Toast.LENGTH_SHORT).show();
        }
    }

    private void divider(LinearLayout parent, int start) {
        View line = new View(this);
        line.setBackgroundColor(0x16ffffff);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT, 1);
        p.setMarginStart(dp(start));
        p.setMarginEnd(dp(17));
        parent.addView(line, p);
    }

    private TextView row(LinearLayout parent, String title, Mark mark, int tint, Intent link) {
        if (parent.getChildCount() > 0) divider(parent, 62);
        LinearLayout r = box(true);
        r.setMinimumHeight(dp(60));
        r.setPadding(dp(15), dp(10), dp(15), dp(10));
        append(parent, r, 0);
        LinearLayout badge = box(true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(shape(11, 0x20000000 | (tint & 0xffffff)));
        r.addView(badge, dp(35), dp(35));
        icon(badge, mark, 21, tint);
        space(r, 12);
        LinearLayout copy = compact ? box(false) : r;
        if (compact) r.addView(copy, flexible());
        TextView caption = text(title, 15, TEXT, true);
        if (compact) copy.addView(caption);
        else copy.addView(caption, flexible());
        TextView detail = text("", 13, SECONDARY, false);
        copy.addView(detail, WRAP_CONTENT, WRAP_CONTENT);
        if (link != null) {
            space(r, 7);
            icon(r, Mark.NEXT, 16, SECONDARY);
            button(r, 16, v -> open(link), Color.TRANSPARENT);
            if (mark == Mark.SHIELD) r.setContentDescription(title);
        }
        return detail;
    }

    private LinearLayout section(LinearLayout parent, String title) {
        TextView h = text(title, 20, TEXT, true);
        h.setAccessibilityHeading(true);
        append(parent, h, 22);
        LinearLayout group = box(false);
        group.setBackground(shape(24, PANEL));
        group.setClipToOutline(true);
        append(parent, group, 11);
        return group;
    }

    private void settings(LinearLayout parent) {
        LinearLayout system = section(parent, "Sistema");
        row(system, "Root Manager", Mark.SHIELD, MINT,
                new Intent().setClassName(this, "org.reignos.monitor.RootActivity"));
        saver = row(system, "Economia de bateria", Mark.ENERGY, PEACH,
                new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS));
        heat = row(system, "Restrição térmica", Mark.HEAT, LILAC, null);
        LinearLayout shortcuts = section(parent, "Ajustes rápidos");
        row(shortcuts, "Tela inicial", Mark.HOME, BLUE, new Intent(Settings.ACTION_HOME_SETTINGS));
        row(shortcuts, "Tela e frequência", Mark.DISPLAY, LILAC,
                new Intent(Settings.ACTION_DISPLAY_SETTINGS));
        row(shortcuts, "Privacidade", Mark.PRIVACY, MINT, new Intent(Settings.ACTION_PRIVACY_SETTINGS));
        row(shortcuts, "VPN", Mark.VPN, PEACH, new Intent(Settings.ACTION_VPN_SETTINGS));
        row(shortcuts, "Redes e DNS privado", Mark.NETWORK, BLUE,
                new Intent(Settings.ACTION_WIRELESS_SETTINGS));
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        automatic = getPreferences(MODE_PRIVATE).getBoolean("auto", true);
        int width = getResources().getConfiguration().screenWidthDp;
        float scale = getResources().getConfiguration().fontScale;
        compact = width < 340 || width < 325 * scale || scale > 1.18f;
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(NIGHT);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOnApplyWindowInsetsListener((v, i) -> {
            v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(),
                    i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom());
            return i;
        });
        LinearLayout root = box(false);
        root.setPadding(dp(18), dp(14), dp(18), dp(30));
        ScrollView.LayoutParams lp = new ScrollView.LayoutParams(
                width > 600 ? dp(600) : MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
        scroll.addView(root, lp);
        header(root);
        memoryTile(root);
        measurements(root);
        settings(root);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        foreground = true;
        // Don't draw a line across periods in which no samples were collected.
        samples = 0;
        refresh();
    }

    @Override protected void onPause() {
        foreground = false;
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (sheet != null) sheet.dismiss();
        super.onDestroy();
    }

    private void refresh() {
        handler.removeCallbacks(tick);
        if (!foreground || sheet != null) return;
        time.setText("Android " + Build.VERSION.RELEASE + "   ·   " + clock.format(new Date()));
        readRam();
        readBattery();
        readDisplay();
        PowerManager power = getSystemService(PowerManager.class);
        int state = power.getCurrentThermalStatus();
        switch (state) {
            case PowerManager.THERMAL_STATUS_NONE: thermal = "Nenhuma"; break;
            case PowerManager.THERMAL_STATUS_LIGHT: thermal = "Leve"; break;
            case PowerManager.THERMAL_STATUS_MODERATE: thermal = "Moderada"; break;
            case PowerManager.THERMAL_STATUS_SEVERE: thermal = "Severa"; break;
            case PowerManager.THERMAL_STATUS_CRITICAL: thermal = "Crítica"; break;
            case PowerManager.THERMAL_STATUS_EMERGENCY: thermal = "Emergência"; break;
            case PowerManager.THERMAL_STATUS_SHUTDOWN: thermal = "Desligamento"; break;
            default: thermal = "Indisponível";
        }
        heat.setText(thermal);
        heat.setTextColor(state >= PowerManager.THERMAL_STATUS_SEVERE ? RED : SECONDARY);
        saver.setText(power.isPowerSaveMode() ? "Ativa" : "Inativa");
        if (automatic) handler.postDelayed(tick, INTERVAL_MS);
    }

    private boolean hasRam() {
        return ram.totalMem > 0 && ram.availMem >= 0 && ram.availMem <= ram.totalMem;
    }

    private void readRam() {
        getSystemService(ActivityManager.class).getMemoryInfo(ram);
        low.setVisibility(ram.lowMemory ? View.VISIBLE : View.GONE);
        if (!hasRam()) {
            available.setText("—");
            total.setText("Indisponível");
            ratio.setText("—");
            meter.setLevel(-1);
            samples = 0;
            return;
        }
        float part = (float)ram.availMem / ram.totalMem;
        available.setText(withUnit(fmt("%.2f", ram.availMem / 1e9), " GB"));
        total.setText("disponíveis de " + gb(ram.totalMem));
        meter.setLevel(part);
        ratio.setText(withUnit(Integer.toString(Math.round(part * 100)), "%"));
        long now = SystemClock.elapsedRealtime();
        if (samples != 0 && now - elapsed[samples - 1] < 1000) samples--;
        if (samples == history.length) {
            samples--;
            System.arraycopy(history, 1, history, 0, samples);
            System.arraycopy(elapsed, 1, elapsed, 0, samples);
        }
        elapsed[samples] = now;
        history[samples++] = part;
    }

    private void readBattery() {
        Intent info = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        boolean present = info != null && info.getBooleanExtra(BatteryManager.EXTRA_PRESENT, false);
        int level = present ? info.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) : -1;
        int scale = present ? info.getIntExtra(BatteryManager.EXTRA_SCALE, 0) : 0;
        int temp = present ? info.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, UNKNOWN) : UNKNOWN;
        millivolts = present ? info.getIntExtra(BatteryManager.EXTRA_VOLTAGE, UNKNOWN) : UNKNOWN;
        microamps = present ? getSystemService(BatteryManager.class)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) : UNKNOWN;
        float part = scale > 0 && level >= 0 && level <= scale ? (float)level / scale : -1;
        charge.setText(part < 0 ? "—" : withUnit(Integer.toString(Math.round(part * 100)), "%"));
        degrees.setText(temp == UNKNOWN ? "Sem temperatura" : fmt("%.1f °C", temp / 10d));
        batteryFraction = part;
        batteryBar.setLevel(part);
        batteryIcon.setLevel(part);
        int state = present ? info.getIntExtra(BatteryManager.EXTRA_STATUS, UNKNOWN) : UNKNOWN;
        switch (state) {
            case BatteryManager.BATTERY_STATUS_CHARGING: charging = "Carregando"; break;
            case BatteryManager.BATTERY_STATUS_DISCHARGING: charging = "Descarregando"; break;
            case BatteryManager.BATTERY_STATUS_FULL: charging = "Carga completa"; break;
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: charging = "Sem carregar"; break;
            default: charging = "Indisponível";
        }
    }

    private String hz(float value) {
        return Math.abs(value - Math.round(value)) < .05f
                ? Integer.toString(Math.round(value)) : fmt("%.1f", value);
    }

    private void readDisplay() {
        // The first reading may precede attachment of the activity's root view.
        Display screen = Build.VERSION.SDK_INT >= 30 ? getDisplay() : getWindowManager().getDefaultDisplay();
        float current = screen == null ? 0 : screen.getRefreshRate();
        float max = 0;
        resolution = "—";
        if (screen != null) {
            Display.Mode active = screen.getMode();
            resolution = active.getPhysicalWidth() + " × " + active.getPhysicalHeight();
            for (Display.Mode candidate : screen.getSupportedModes()) {
                if (candidate.getPhysicalWidth() == active.getPhysicalWidth()
                        && candidate.getPhysicalHeight() == active.getPhysicalHeight()
                        && Float.isFinite(candidate.getRefreshRate())) {
                    max = Math.max(max, candidate.getRefreshRate());
                }
            }
        }
        boolean known = current > 0 && Float.isFinite(current);
        rate.setText(known ? withUnit(hz(current), " Hz") : "—");
        peak.setText(max > 0 ? "Máx. " + hz(max) + " Hz" : "Máx. indisponível");
        displayBar.setLevel(known && max > 0 ? current / max : -1);
    }

    /** A paused snapshot is deliberate. Opening a detail never starts a second timer. */
    private LinearLayout detail(String title, Mark mark, int tint) {
        handler.removeCallbacks(tick);
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        sheet = dialog;
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(.6f);
        w.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(shape(28, PANEL));
        scroll.setClipToOutline(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = box(false);
        body.setPadding(dp(21), dp(17), dp(21), dp(28));
        scroll.addView(body);
        LinearLayout heading = box(true);
        append(body, heading, 0);
        MonitorArt art = icon(heading, mark, 24, tint);
        if (mark == Mark.BATTERY) art.setLevel(batteryFraction);
        space(heading, 10);
        TextView caption = text(title, 23, TEXT, true);
        caption.setAccessibilityHeading(true);
        heading.addView(caption, flexible());
        circle(heading, Mark.CLOSE, "Fechar", v -> dialog.dismiss());
        label(body, time.getText().toString(), 13, SECONDARY, 5);
        dialog.setContentView(scroll);
        dialog.setTitle(title);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(d -> {
            sheet = null;
            if (foreground && !isFinishing() && !isDestroyed()) refresh();
        });
        dialog.show();
        int width = getResources().getConfiguration().screenWidthDp;
        w.setLayout(dp(Math.min(540, Math.max(1, width - 20))), WindowManager.LayoutParams.WRAP_CONTENT);
        return body;
    }

    private void fact(LinearLayout parent, String name, CharSequence value) {
        LinearLayout line = box(!compact);
        append(parent, line, 17);
        TextView key = text(name, 15, SECONDARY, false);
        if (compact) line.addView(key);
        else line.addView(key, flexible());
        TextView txt = text("", 16, TEXT, true);
        txt.setText(value.toString());
        line.addView(txt, WRAP_CONTENT, WRAP_CONTENT);
    }

    private void note(LinearLayout parent, String value) {
        TextView t = label(parent, value, 14, SECONDARY, 20);
        t.setLineSpacing(dp(3), 1);
    }

    private void memoryDetails() {
        LinearLayout body = detail("Memória RAM", Mark.RAM, MINT);
        if (hasRam()) {
            fact(body, "Disponível", gb(ram.availMem));
            fact(body, "Total do sistema", gb(ram.totalMem));
            fact(body, "Em uso, estimativa", gb(ram.totalMem - ram.availMem));
            fact(body, "Limite de alerta", gb(ram.threshold));
        }
        // PSS can be expensive. Read it only on an explicit request for detail.
        long pss = Debug.getPss();
        fact(body, "Monitor · PSS agora", pss > 0 ? fmt("%.1f MB", pss * 1024d / 1e6) : "—");
        if (samples > 1) {
            long seconds = (elapsed[samples - 1] - elapsed[0]) / 1000;
            label(body, "RAM disponível  ·  " + seconds + " s  ·  " + samples + " leituras",
                    13, MINT, 20);
            MonitorArt plot = new MonitorArt(this, Mark.TREND, MINT);
            plot.setHistory(Arrays.copyOf(history, samples), Arrays.copyOf(elapsed, samples));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT, dp(76));
            p.topMargin = dp(6);
            body.addView(plot, p);
            plot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            plot.setContentDescription("Disponível no início " + Math.round(history[0] * 100)
                    + "% e no final " + Math.round(history[samples - 1] * 100) + "%");
        }
        note(body, "O Android estima a RAM disponível incluindo parte do cache recuperável. "
                + "A conta em uso inclui sistema e apps. O valor pode diferir de MemAvailable "
                + "do kernel. Cada GB equivale a um bilhão de bytes.");
    }

    private void batteryDetails() {
        LinearLayout body = detail("Bateria", Mark.BATTERY, PEACH);
        fact(body, "Nível", charge.getText());
        fact(body, "Estado", charging);
        fact(body, "Temperatura", degrees.getText());
        fact(body, "Tensão", millivolts > 0 ? fmt("%.2f V", millivolts / 1000d) : "—");
        fact(body, "Corrente", microamps != UNKNOWN ? fmt("%+.0f mA", microamps / 1000d) : "—");
        fact(body, "Potência líquida", millivolts > 0 && microamps != UNKNOWN
                ? fmt("%+.2f W", millivolts * (double) microamps / 1e9) : "—");
        note(body, "A potência é estimada na bateria e pode diferir da tomada. "
                + "Um valor positivo indica entrada de carga. O traço indica leitura indisponível.");
    }

    private void displayDetails() {
        LinearLayout body = detail("Tela", Mark.DISPLAY, BLUE);
        fact(body, "Frequência atual", rate.getText());
        fact(body, "Modos da tela", peak.getText());
        fact(body, "Resolução", resolution);
        fact(body, "Restrição térmica", thermal);
        note(body, "A frequência da tela pode variar por aplicativo. A barra compara a leitura "
                + "atual com o maior valor informado nesta resolução. Os Hz da tela não medem "
                + "os FPS de um jogo.");
    }
}
