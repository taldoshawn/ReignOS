package org.reignos.monitor;

import android.app.Activity;
import android.app.Dialog;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.UserManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.reignos.monitor.RootArt.*;

/**
 * Readiness and local rules only. No service, elevated process or implicit operations
 * from intents. Settings can open this screen, but cannot submit or approve a rule.
 */
public final class RootActivity extends Activity {
    private static final int BG = 0xff080c16, PANEL = 0xff171f31, WHITE = 0xfff4f8ff,
            SOFT = 0xffabb8cd, MINT = 0xff68e2c2, BLUE = 0xff8dbaff, LILAC = 0xffc3abff;
    private static final int AUTH = 491;
    private static final String SETTINGS = "com.android.settings";
    private KeyguardManager keyguard;
    private SharedPreferences store;
    private Dialog sheet;
    private RootPolicy.Change pending;
    private int load;

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    private void tap(View v, int color, int radius, View.OnClickListener onClick) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x307fc5ff),
                box(color, radius), box(WHITE, radius)));
        v.setFilterTouchesWhenObscured(true);
        v.setFocusable(true);
        v.setOnClickListener(onClick);
    }

    private LinearLayout column() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    private LinearLayout row() {
        LinearLayout v = new LinearLayout(this);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    private void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(top);
        parent.addView(child, lp);
    }

    private TextView text(String content, int size, int color, boolean medium) {
        TextView v = new TextView(this);
        v.setText(content);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        if (medium) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }

    private void section(LinearLayout parent, String title) {
        TextView label = text(title, 18, WHITE, true);
        label.setAccessibilityHeading(true);
        label.setPadding(dp(2), 0, 0, dp(10));
        add(parent, label, 22);
    }

    private LinearLayout group(LinearLayout parent) {
        LinearLayout v = column();
        v.setBackground(box(PANEL, 24));
        add(parent, v, 0);
        return v;
    }

    private void option(LinearLayout parent, int icon, int accent, String label, String value,
            View.OnClickListener listener) {
        if (parent.getChildCount() > 0) {
            View divider = new View(this);
            divider.setBackgroundColor(0x19ffffff);
            LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, 1);
            line.setMargins(dp(64), 0, dp(16), 0);
            parent.addView(divider, line);
        }
        LinearLayout v = row();
        v.setPadding(dp(15), dp(12), dp(13), dp(12));
        v.setMinimumHeight(dp(66));
        RootArt glyph = new RootArt(this, icon, accent);
        glyph.setBackground(box(0x22000000 | (accent & 0xffffff), 12));
        glyph.setPadding(dp(7), dp(7), dp(7), dp(7));
        v.addView(glyph, dp(36), dp(36));
        TextView title = text(label, 16, WHITE, true);
        title.setPadding(dp(12), 0, dp(8), 0);
        v.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView status = text(value, 13, SOFT, false);
        status.setMaxWidth(dp(90));
        status.setGravity(Gravity.END);
        status.setPadding(0, 0, dp(5), 0);
        v.addView(status);
        v.addView(new RootArt(this, NEXT, SOFT), dp(16), dp(16));
        tap(v, 0, 24, listener);
        add(parent, v, 0);
    }

    @Override protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        keyguard = getSystemService(KeyguardManager.class);
        store = getSharedPreferences("root_rules_v1", MODE_PRIVATE);
    }

    private boolean owner() {
        UserManager manager = getSystemService(UserManager.class);
        return manager != null && manager.isSystemUser();
    }

    private boolean developer() {
        try {
            UserManager users = getSystemService(UserManager.class);
            return users != null && !users.hasUserRestriction(UserManager.DISALLOW_DEBUGGING_FEATURES)
                    && Settings.Global.getInt(getContentResolver(),
                    Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
        } catch (SecurityException e) {
            return false;
        }
    }

    private boolean secure() {
        return keyguard != null && keyguard.isDeviceSecure();
    }

    private RootPolicy read() {
        return new RootPolicy(store.getStringSet("blocked", new HashSet<>()),
                store.getString("history", ""));
    }

    @Override protected void onResume() {
        super.onResume();
        if (!owner()) {
            notice("Disponível apenas para o usuário principal.");
            finish();
            return;
        }
        render();
    }

    @Override protected void onStop() {
        dismiss();
        super.onStop();
    }

    private void render() {
        ScrollView page = new ScrollView(this);
        page.setBackgroundColor(BG);
        page.setOnApplyWindowInsetsListener((v, bars) -> {
            v.setPadding(bars.getSystemWindowInsetLeft(), bars.getSystemWindowInsetTop(),
                    bars.getSystemWindowInsetRight(), bars.getSystemWindowInsetBottom());
            return bars;
        });
        LinearLayout root = column();
        root.setPadding(dp(20), dp(12), dp(20), dp(26));
        page.addView(root);
        LinearLayout top = row();
        RootArt back = new RootArt(this, BACK, WHITE);
        back.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        back.setContentDescription("Voltar");
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        tap(back, PANEL, 24, v -> finish());
        top.addView(back, dp(48), dp(48));
        TextView title = text("Reign Root", 29, WHITE, true);
        title.setLetterSpacing(-.035f);
        title.setAccessibilityHeading(true);
        title.setPadding(dp(14), 0, 0, 0);
        top.addView(title);
        add(root, top, 0);

        LinearLayout hero = column();
        GradientDrawable surface = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff13343f, 0xff132736, 0xff131d30});
        surface.setCornerRadius(dp(28));
        surface.setStroke(1, 0x4068e2c2);
        hero.setBackground(surface);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(16), dp(4), dp(16), dp(22));
        hero.addView(new RootArt(this, SHIELD, MINT), -1, dp(112));
        TextView state = text("Acesso desativado", 24, WHITE, true);
        state.setGravity(Gravity.CENTER);
        state.setLetterSpacing(-.03f);
        hero.addView(state);
        TextView summary = text("Esta versão não concede root. As regras ficam salvas apenas no Reign.", 14, SOFT, false);
        summary.setGravity(Gravity.CENTER);
        summary.setLineSpacing(dp(2), 1);
        add(hero, summary, 8);
        add(root, hero, 18);

        RootPolicy rules = read();
        section(root, "Gerenciamento");
        LinearLayout manager = group(root);
        int count = rules.blocked().size();
        option(manager, APPS, BLUE, "Regras por app",
                count == 0 ? "Padrão" : count == 1 ? "1 bloqueio" : count + " bloqueios",
                v -> apps());
        int logs = rules.history().size();
        option(manager, LOG, LILAC, "Histórico local",
                logs == 0 ? "Vazio" : Integer.toString(logs), v -> history());

        section(root, "Dispositivo");
        LinearLayout device = group(root);
        boolean dev = developer();
        option(device, DEV, MINT, "Opções do desenvolvedor", dev ? "Ativas" : "Inativas",
                v -> settings(dev ? Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
                        : Settings.ACTION_DEVICE_INFO_SETTINGS));
        option(device, KEY, BLUE, "Bloqueio de tela", secure() ? "Ativo" : "Ausente",
                v -> settings(Settings.ACTION_SECURITY_SETTINGS));
        TextView foot = text("Alterar uma regra exige o modo desenvolvedor e a confirmação da identidade pelo Android.", 13, SOFT, false);
        foot.setLineSpacing(dp(2), 1);
        add(root, foot, 16);
        setContentView(page);
    }

    private void dismiss() {
        load++;
        if (sheet != null) sheet.dismiss();
        sheet = null;
    }

    private LinearLayout sheet(String title, String subtitle) {
        dismiss();
        sheet = new Dialog(this, android.R.style.Theme_Material_Dialog_NoActionBar);
        LinearLayout body = column();
        body.setPadding(dp(20), dp(22), dp(20), dp(22));
        TextView head = text(title, 22, WHITE, true);
        head.setAccessibilityHeading(true);
        head.setMaxLines(3);
        body.addView(head);
        add(body, text(subtitle, 14, SOFT, false), 9);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        sheet.setContentView(scroll);
        Window window = sheet.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.setBackgroundDrawable(box(PANEL, 24));
        window.setDimAmount(.65f);
        sheet.setCanceledOnTouchOutside(true);
        sheet.show();
        window.setLayout(Math.min(dp(460), getResources().getDisplayMetrics().widthPixels - dp(28)), -2);
        return body;
    }

    private void button(LinearLayout parent, String label, int color, View.OnClickListener action) {
        TextView v = text(label, 15, color, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(10), dp(8), dp(10), dp(8));
        v.setMinHeight(dp(50));
        tap(v, (color & 0xffffff) | 0x1e000000, 16, action);
        add(parent, v, 12);
    }

    private void history() {
        List<String> events = read().history();
        LinearLayout body = sheet("Histórico local", events.isEmpty()
                ? "Você ainda não alterou nenhuma regra."
                : "Últimas " + RootPolicy.LIMIT + " alterações desta instalação. O horário usa o relógio do aparelho.");
        DateFormat date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        for (String event : events) {
            String[] fields = event.split(" ");
            String action = fields[1].equals("+") ? "Bloqueio adicionado" : "Regra removida";
            add(body, text(action, 15, WHITE, true), 18);
            add(body, text(fields[2] + "\n" + date.format(new Date(Long.parseLong(fields[0]))),
                    13, SOFT, false), 4);
        }
        button(body, "Fechar", MINT, v -> dismiss());
    }

    private void apps() {
        LinearLayout body = sheet("Regras por app",
                "Todos os pedidos são negados por padrão. Toque em um pacote para conferir os acessos solicitados e revisar a regra local.");
        TextView progress = text("Consultando apps…", 14, MINT, false);
        add(body, progress, 16);
        int ticket = load;
        Set<String> blocked = read().blocked();
        // PackageManager calls stay out of onResume and off the rendering thread.
        new Thread(() -> {
            Map<String, String> names = new HashMap<>();
            for (String pkg : blocked) names.put(pkg, pkg);
            PackageManager pm = getPackageManager();
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            try {
                for (ResolveInfo item : pm.queryIntentActivities(query, 0)) {
                    String pkg = item.activityInfo.packageName;
                    if (!pkg.equals(getPackageName()))
                        names.put(pkg, item.loadLabel(pm).toString().replace('\n', ' '));
                }
            } catch (SecurityException e) {
                runOnUiThread(() -> { if (ticket == load) progress.setText("Consulta indisponível."); });
                return;
            }
            List<String> packages = new ArrayList<>(names.keySet());
            packages.sort((a, b) -> blocked.contains(a) == blocked.contains(b)
                    ? names.get(a).compareToIgnoreCase(names.get(b)) : blocked.contains(a) ? -1 : 1);
            runOnUiThread(() -> {
                if (ticket != load || sheet == null || !sheet.isShowing()) return;
                progress.setText(packages.size() + " pacotes visíveis ou com regra");
                page(body, names, packages, blocked, 0);
            });
        }, "ReignAppReview").start();
    }

    private void page(LinearLayout body, Map<String, String> names, List<String> packages,
            Set<String> blocked, int start) {
        while (body.getChildCount() > 3) body.removeViewAt(3);
        for (int i = start; i < Math.min(packages.size(), start + 10); ++i) {
            String pkg = packages.get(i);
            boolean locked = blocked.contains(pkg);
            String label = names.get(pkg);
            TextView entry = text(label, 16, WHITE, true);
            entry.setSingleLine(true);
            LinearLayout card = column();
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            card.addView(entry);
            add(card, text(pkg, 12, SOFT, false), 3);
            if (locked) add(card, text("Bloqueio local", 12, MINT, true), 4);
            tap(card, 0x55080c16, 14, v -> detail(pkg, locked));
            add(body, card, 8);
        }
        if (start + 10 < packages.size())
            button(body, "Próximos apps", MINT, v -> page(body, names, packages, blocked, start + 10));
        if (start > 0)
            button(body, "Anteriores", BLUE, v -> page(body, names, packages, blocked, start - 10));
        button(body, "Fechar", WHITE, v -> dismiss());
        body.post(() -> {
            if (body.getParent() instanceof ScrollView)
                ((ScrollView) body.getParent()).scrollTo(0, 0);
        });
    }

    private void detail(String pkg, boolean locked) {
        LinearLayout body = sheet("Regra local", pkg);
        add(body, text(locked ? "Bloqueio explícito" : "Negado por padrão", 17, MINT, true), 16);
        add(body, text("A regra vale para o nome do pacote neste perfil. Não altera o kernel, o KernelSU nem as permissões do Android.", 14, SOFT, false), 8);
        try {
            PackageInfo info = getPackageManager().getPackageInfo(pkg, PackageManager.GET_PERMISSIONS);
            String[] permissions = info.requestedPermissions;
            int granted = 0;
            if (info.requestedPermissionsFlags != null)
                for (int flag : info.requestedPermissionsFlags)
                    if ((flag & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) granted++;
            add(body, text("Permissões declaradas no Android", 15, WHITE, true), 16);
            add(body, text(granted + " de " + (permissions == null ? 0 : permissions.length)
                    + " com concessão registrada", 14, SOFT, false), 4);
            button(body, "Ver no Android", BLUE, v -> open(new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))));
        } catch (PackageManager.NameNotFoundException | SecurityException error) {
            add(body, text("Pacote ausente ou não visível.", 14, SOFT, false), 12);
            if (!locked) {
                button(body, "Voltar", WHITE, v -> apps());
                return;
            }
        }
        button(body, locked ? "Remover bloqueio" : "Adicionar bloqueio local", MINT,
                v -> authenticate(pkg, !locked));
        button(body, "Voltar", WHITE, v -> apps());
    }

    private void settings(String action) { open(new Intent(action)); }

    private void open(Intent intent) {
        try {
            startActivity(intent.setPackage(SETTINGS));
        } catch (SecurityException | ActivityNotFoundException e) {
            notice("Painel indisponível neste sistema.");
        }
    }

    @SuppressWarnings("deprecation")
    private void authenticate(String pkg, boolean block) {
        if (pending != null || !developer() || !owner() || !secure()) {
            notice("Ative o modo desenvolvedor e configure o bloqueio de tela para editar.");
            return;
        }
        try {
            // Public API 29+. Only a system credential activity may handle this request.
            Intent intent = keyguard.createConfirmDeviceCredentialIntent("Reign Root",
                    (block ? "Adicionar bloqueio local para " : "Remover bloqueio local de ") + pkg);
            if (intent == null || !SETTINGS.equals(intent.getPackage()))
                throw new SecurityException();
            ResolveInfo handler = getPackageManager().resolveActivity(intent, PackageManager.MATCH_SYSTEM_ONLY);
            if (handler == null || !SETTINGS.equals(handler.activityInfo.packageName))
                throw new SecurityException();
            dismiss();
            pending = new RootPolicy.Change(pkg, block, SystemClock.elapsedRealtime());
            startActivityForResult(intent, AUTH);
        } catch (ActivityNotFoundException | SecurityException e) {
            pending = null;
            notice("Não foi possível confirmar a identidade pelo Android.");
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != AUTH) return;
        RootPolicy.Change change = pending;
        pending = null;
        RootPolicy policy = read();
        if (!policy.apply(change, result == RESULT_OK, owner() && developer(),
                secure() && !keyguard.isDeviceLocked(), SystemClock.elapsedRealtime(),
                System.currentTimeMillis())) {
            notice("Nenhuma regra foi alterada.");
            return;
        }
        store.edit().putStringSet("blocked", new HashSet<>(policy.blocked()))
                .putString("history", String.join("\n", policy.history())).apply();
        notice(change.block ? "Bloqueio local adicionado." : "Regra removida. Acesso segue negado.");
    }

    private void notice(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
