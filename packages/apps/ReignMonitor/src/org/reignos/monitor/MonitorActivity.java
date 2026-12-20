package org.reignos.monitor;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Debug;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

/** Local, foreground-only readings from public Android APIs. */
public final class MonitorActivity extends Activity {
    private static final int INK = 0xff0d0f12, CARD = 0xff191d22, LIGHT = 0xfff4f6f7,
            MUTED = 0xffa4adb7, LIME = 0xffc6f887;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::refresh;
    private LinearLayout root;
    private ProgressBar capacity;
    private TextView memory, detail, charge, electrical, status, time, thermal, display;
    private Switch follow;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView label(LinearLayout parent, String text, int size, int color, int top) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setPadding(0, dp(top), 0, 0);
        v.setLineSpacing(dp(2), 1);
        parent.addView(v);
        return v;
    }
    private LinearLayout section(String title) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(24));
        bg.setColor(CARD);
        v.setBackground(bg);
        v.setPadding(dp(21), dp(18), dp(21), dp(21));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(14);
        root.addView(v, params);
        label(v, title, 13, LIME, 0).setLetterSpacing(0.1f);
        return v;
    }
    private void action(String title, String setting) {
        Intent intent = new Intent(setting);
        Button button = new Button(this);
        button.setText(title);
        button.setAllCaps(false);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setBackgroundResource(android.R.drawable.list_selector_background);
        button.setMinHeight(dp(52));
        button.setTextColor(LIGHT);
        button.setOnClickListener(view -> {
            try { startActivity(intent); }
            catch (android.content.ActivityNotFoundException | SecurityException e) {
                Toast.makeText(this, "Painel indisponível neste sistema", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(button);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(INK);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(26));
        scroll.addView(root);
        label(root, "REIGN OS    /    DIAGNÓSTICO", 12, LIME, 0).setLetterSpacing(0.12f);
        label(root, "Monitor", 36, LIGHT, 4).setTypeface(Typeface.create("sans-serif-medium", 0));
        time = label(root, "", 14, MUTED, 3);
        LinearLayout ram = section("MEMÓRIA DISPONÍVEL");
        memory = label(ram, "", 30, LIGHT, 6);
        capacity = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        capacity.setProgressTintList(android.content.res.ColorStateList.valueOf(LIME));
        capacity.setMax(1000);
        ram.addView(capacity, -1, dp(24));
        detail = label(ram, "", 14, MUTED, 0);
        LinearLayout battery = section("BATERIA");
        charge = label(battery, "", 24, LIGHT, 7);
        electrical = label(battery, "", 16, LIGHT, 6);
        status = label(battery, "", 14, MUTED, 7);
        LinearLayout gaming = section("JOGOS  /  SISTEMA");
        display = label(gaming, "", 21, LIGHT, 7);
        thermal = label(gaming, "", 16, LIGHT, 6);
        label(gaming, "A taxa da tela pode mudar conforme o aplicativo. Ela não mede os FPS do jogo.",
                14, MUTED, 7);
        follow = new Switch(this);
        follow.setText("Atualizar a cada 5 segundos");
        follow.setTextSize(16);
        follow.setTextColor(LIGHT);
        follow.setMinHeight(dp(64));
        follow.setOnCheckedChangeListener((v, b) -> refresh());
        root.addView(follow);
        Button read = new Button(this);
        read.setText("Atualizar agora");
        read.setAllCaps(false);
        read.setTextColor(INK);
        read.setBackgroundTintList(android.content.res.ColorStateList.valueOf(LIME));
        read.setOnClickListener(v -> refresh());
        root.addView(read);
        label(root, "CONFIGURAÇÕES DO ANDROID", 12, MUTED, 20).setLetterSpacing(0.08f);
        action("Tela e taxa de atualização", Settings.ACTION_DISPLAY_SETTINGS);
        action("Tela inicial", Settings.ACTION_HOME_SETTINGS);
        action("Economia de bateria", Settings.ACTION_BATTERY_SAVER_SETTINGS);
        action("Privacidade", Settings.ACTION_PRIVACY_SETTINGS);
        action("VPN", Settings.ACTION_VPN_SETTINGS);
        action("Redes e DNS privado", Settings.ACTION_WIRELESS_SETTINGS);
        setContentView(scroll);
    }

    @Override protected void onResume() { super.onResume(); refresh(); }
    @Override protected void onPause() { handler.removeCallbacks(tick); super.onPause(); }

    private void refresh() {
        handler.removeCallbacks(tick);
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        Locale locale = Locale.getDefault();
        memory.setText(String.format(locale, "%.2f de %.2f GiB", m.availMem / 1073741824d,
                m.totalMem / 1073741824d));
        capacity.setProgress(m.totalMem > 0 ? (int) (1000d * m.availMem / m.totalMem) : 0);
        detail.setText(String.format(locale, "%s  ·  PSS do Monitor %.1f MiB",
                m.lowMemory ? "Memória baixa" : "Acima do limite de alerta", Debug.getPss() / 1024d));
        // onResume can run before the root view is attached to the display.
        android.view.Display screen = Build.VERSION.SDK_INT >= 30
                ? getDisplay() : getWindowManager().getDefaultDisplay();
        float rate = screen == null ? 0 : screen.getRefreshRate();
        display.setText(rate > 0 && Float.isFinite(rate)
                ? String.format(locale, "Tela  ·  %.1f Hz", rate) : "Tela  ·  indisponível");
        PowerManager power = getSystemService(PowerManager.class);
        String state;
        switch (power.getCurrentThermalStatus()) {
            case PowerManager.THERMAL_STATUS_NONE: state = "sem restrição"; break;
            case PowerManager.THERMAL_STATUS_LIGHT: state = "leve"; break;
            case PowerManager.THERMAL_STATUS_MODERATE: state = "moderada"; break;
            case PowerManager.THERMAL_STATUS_SEVERE: state = "severa"; break;
            case PowerManager.THERMAL_STATUS_CRITICAL: state = "crítica"; break;
            case PowerManager.THERMAL_STATUS_EMERGENCY: state = "emergência"; break;
            case PowerManager.THERMAL_STATUS_SHUTDOWN: state = "desligamento"; break;
            default: state = "indisponível";
        }
        thermal.setText("Restrição térmica  ·  " + state + "\nEconomia de bateria  ·  "
                + (power.isPowerSaveMode() ? "ativa" : "inativa"));
        time.setText("Android " + Build.VERSION.RELEASE + "   ·   Leitura às "
                + DateFormat.getTimeInstance(DateFormat.MEDIUM).format(new Date()));
        Intent info = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        charge.setText("Dados indisponíveis");
        electrical.setText("");
        status.setText("");
        if (info != null && info.getBooleanExtra(BatteryManager.EXTRA_PRESENT, false)) {
            int level = info.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = info.getIntExtra(BatteryManager.EXTRA_SCALE, 0);
            int mv = info.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
            int temp = info.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
            int ua = getSystemService(BatteryManager.class)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            String pct = scale > 0 && level >= 0 && level <= scale ?
                    Math.round(100f * level / scale) + "%" : "—";
            String heat = temp == Integer.MIN_VALUE ? "—" : String.format(locale, "%.1f °C", temp / 10d);
            charge.setText(pct + "    ·    " + heat);
            String volts = mv > 0 ? String.format(locale, "%.2f V", mv / 1000d) : "— V";
            String amps = ua == Integer.MIN_VALUE ? "— mA" : String.format(locale, "%+.0f mA", ua / 1000d);
            String watts = mv > 0 && ua != Integer.MIN_VALUE ?
                    String.format(locale, "%+.2f W", mv * (double) ua / 1e9) : "— W";
            electrical.setText(volts + "   /   " + amps + "   /   " + watts);
            status.setText("Potência líquida estimada na bateria. O sinal positivo indica entrada de carga. "
                    + "A medição na tomada pode ser diferente.");
        }
        if (follow.isChecked()) handler.postDelayed(tick, 5000);
    }
}
