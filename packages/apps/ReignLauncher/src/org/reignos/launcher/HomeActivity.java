package org.reignos.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class HomeActivity extends Activity {
    private static final String LIST = "list", PINS = "pins", COMPACT = "compact", CLOCK = "clock";
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            scheduleReload();
        }
    };
    private final Runnable reload = this::loadApps;
    private int generation;
    private SharedPreferences prefs;
    private static final String GAMES = "games", OVERRIDES = "game_overrides";
    private Set<String> pins, overrides;
    private boolean gamesOnly;
    private boolean loaded;
    private Map<String, ResolveInfo> records = Collections.emptyMap();
    private AppIndex index = new AppIndex(Collections.emptyList(), Locale.getDefault());
    private AppAdapter adapter;
    private GridView grid;
    private EditText search;
    private ImageButton mode;
    private TextView heading, count, empty;
    private AlertDialog dialog;
    private boolean isList;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        setContentView(R.layout.home);
        View root = findViewById(R.id.home);
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((view, window) -> {
                Insets space = window.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(space.left, space.top, space.right, space.bottom);
                return window;
            });
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        }
        prefs = getSharedPreferences("home", MODE_PRIVATE);
        pins = new HashSet<>(prefs.getStringSet(PINS, Collections.emptySet()));
        overrides = new HashSet<>(prefs.getStringSet(OVERRIDES, Collections.emptySet()));
        gamesOnly = state != null && state.getBoolean(GAMES);
        isList = prefs.getBoolean(LIST, false);
        grid = findViewById(R.id.apps);
        search = findViewById(R.id.search);
        mode = findViewById(R.id.mode);
        heading = findViewById(R.id.heading);
        count = findViewById(R.id.count);
        empty = findViewById(R.id.empty);
        adapter = new AppAdapter(this, this::actions);
        grid.setEmptyView(empty);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) -> launch(adapter.getItem(position)));
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            actions(adapter.getItem(position));
            return true;
        });
        findViewById(R.id.games).setOnClickListener(view -> toggleGames());
        mode.setOnClickListener(view -> {
            isList = !isList;
            prefs.edit().putBoolean(LIST, isList).apply();
            arrange();
        });
        findViewById(R.id.settings).setOnClickListener(view -> preferences());
        findViewById(R.id.clear).setOnClickListener(view -> resetSearch());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                showMatches();
                grid.setSelection(0);
            }
        });
        search.setOnFocusChangeListener((view, focused) -> updateClock());
        search.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            if (adapter.getCount() > 0 && !search.getText().toString().trim().isEmpty()) {
                launch(adapter.getItem(0));
            }
            return true;
        });
        arrange();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean(GAMES, gamesOnly);
        super.onSaveInstanceState(state);
    }

    private void toggleGames() {
        gamesOnly = !gamesOnly;
        resetSearch();
        showMatches();
        grid.setSelection(0);
    }

    private void updateClock() {
        Configuration config = getResources().getConfiguration();
        boolean room = HomeLayout.clockFits(config.screenHeightDp, config.fontScale);
        boolean collapsed = !room && search.hasFocus();
        findViewById(R.id.brand_row).setVisibility(collapsed ? View.GONE : View.VISIBLE);
        findViewById(R.id.heading_row).setVisibility(collapsed ? View.GONE : View.VISIBLE);
        boolean show = room && prefs.getBoolean(CLOCK, true) && !search.hasFocus();
        findViewById(R.id.clock_block).setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void arrange() {
        updateClock();
        Configuration config = getResources().getConfiguration();
        grid.setNumColumns(HomeLayout.columns(config.screenWidthDp, config.fontScale,
                isList, prefs.getBoolean(COMPACT, false)));
        mode.setImageResource(isList ? R.drawable.ic_grid : R.drawable.ic_list);
        mode.setContentDescription(getString(isList ? R.string.grid : R.string.list));
        showMatches();
    }

    private void showMatches() {
        String query = search.getText().toString();
        findViewById(R.id.clear).setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
        TextView games = findViewById(R.id.games);
        games.setText(gamesOnly ? R.string.all : R.string.games);
        search.setHint(gamesOnly ? R.string.search_games : R.string.search);
        heading.setText(gamesOnly ? R.string.games :
                (query.trim().isEmpty() ? R.string.apps : R.string.results));
        if (loaded) empty.setText(gamesOnly && query.trim().isEmpty() ?
                R.string.no_games : R.string.no_results);
        adapter.submit(index.find(query, pins, gamesOnly, overrides), pins, records, isList);
        count.setText(Integer.toString(adapter.getCount()));
    }

    private void resetSearch() {
        search.setText("");
        search.clearFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (dialog != null) dialog.dismiss();
        resetSearch();
        grid.setSelection(0);
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        goBack();
    }

    private void goBack() {
        if (search.hasFocus() || search.length() != 0) {
            resetSearch();
        } else if (gamesOnly) {
            toggleGames();
        } else if (getIntent().hasCategory(Intent.CATEGORY_HOME)) {
            grid.smoothScrollToPosition(0);
        } else {
            finish();
        }
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(changes, filter, RECEIVER_NOT_EXPORTED);
        else registerReceiver(changes, filter);
        scheduleReload();
    }

    private void scheduleReload() {
        ++generation;
        grid.removeCallbacks(reload);
        grid.postDelayed(reload, records.isEmpty() ? 0 : 150);
    }

    @Override protected void onStop() {
        unregisterReceiver(changes);
        ++generation;
        grid.removeCallbacks(reload);
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        loader.shutdownNow();
        adapter.close();
        super.onDestroy();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (adapter != null) adapter.trim();
    }

    @SuppressWarnings("deprecation")
    private void loadApps() {
        int request = generation;
        loaded = false;
        empty.setText(R.string.loading);
        empty.setClickable(false);
        loader.execute(() -> {
            try {
                PackageManager pm = getPackageManager();
                Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                Map<String, ResolveInfo> fresh = new HashMap<>();
                List<AppIndex.Entry> entries = new ArrayList<>();
                for (ResolveInfo result : pm.queryIntentActivities(intent, 0)) {
                    if (result.activityInfo == null || !result.activityInfo.exported) continue;
                    String pkg = result.activityInfo.packageName;
                    if (pkg.equals(getPackageName())) continue;
                    String id = new ComponentName(pkg, result.activityInfo.name).flattenToString();
                    if (fresh.put(id, result) != null) continue;
                    CharSequence loaded = result.loadLabel(pm);
                    String label = loaded == null ? pkg : loaded.toString().trim();
                    ApplicationInfo app = result.activityInfo.applicationInfo;
                    boolean game = app.category == ApplicationInfo.CATEGORY_GAME
                            || (app.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
                    entries.add(new AppIndex.Entry(id, pkg, label.isEmpty() ? pkg : label, game));
                }
                AppIndex built = new AppIndex(entries, Locale.getDefault());
                runOnUiThread(() -> {
                    if (request != generation) return;
                    records = fresh;
                    index = built;
                    loaded = true;
                    showMatches();
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (request != generation) return;
                    empty.setText(R.string.failed);
                    empty.setOnClickListener(view -> scheduleReload());
                    if (!records.isEmpty()) unavailable();
                });
            }
        });
    }

    private void preferences() {
        String[] keys = {CLOCK, COMPACT};
        CharSequence[] labels = {getString(R.string.clock), getString(R.string.compact)};
        boolean[] choices = {prefs.getBoolean(CLOCK, true), prefs.getBoolean(COMPACT, false)};
        dialog = new AlertDialog.Builder(this).setTitle(R.string.settings)
                .setMultiChoiceItems(labels, choices, (d, i, enabled) -> {
                    prefs.edit().putBoolean(keys[i], enabled).apply();
                    arrange();
                })
                .setNeutralButton(R.string.choose_home, (d, i) -> start(new Intent(Settings.ACTION_HOME_SETTINGS)))
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private void actions(AppIndex.Entry entry) {
        ResolveInfo info = records.get(entry.id);
        if (info == null) { unavailable(); return; }
        boolean pinned = pins.contains(entry.id);
        List<CharSequence> labels = new ArrayList<>();
        labels.add(getString(R.string.open));
        labels.add(getString(pinned ? R.string.unpin : R.string.pin));
        labels.add(getString(R.string.info));
        labels.add(getString(entry.inLibrary(overrides) ? R.string.remove_game : R.string.add_game));
        int flags = info.activityInfo.applicationInfo.flags;
        if ((flags & ApplicationInfo.FLAG_SYSTEM) == 0) labels.add(getString(R.string.uninstall));
        Uri uri = Uri.fromParts("package", entry.packageName, null);
        dialog = new AlertDialog.Builder(this).setTitle(entry.label)
                .setItems(labels.toArray(new CharSequence[0]), (d, i) -> {
                    switch (i) {
                        case 0: launch(entry); break;
                        case 1:
                            if (pinned) pins.remove(entry.id);
                            else pins.add(entry.id);
                            prefs.edit().putStringSet(PINS, new HashSet<>(pins)).apply();
                            showMatches();
                            grid.setSelection(0);
                            break;
                        case 2: start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)); break;
                        case 3:
                            if (!overrides.remove(entry.id)) overrides.add(entry.id);
                            prefs.edit().putStringSet(OVERRIDES, new HashSet<>(overrides)).apply();
                            showMatches();
                            break;
                        case 4: start(new Intent(Intent.ACTION_DELETE, uri)); break;
                        default: throw new AssertionError(i);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    void launch(AppIndex.Entry entry) {
        resetSearch();
        start(Intent.makeMainActivity(ComponentName.unflattenFromString(entry.id))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    private void start(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException | IllegalArgumentException unavailable) {
            unavailable();
            scheduleReload();
        }
    }

    private void unavailable() {
        Toast.makeText(this, R.string.unavailable, Toast.LENGTH_SHORT).show();
    }
}
