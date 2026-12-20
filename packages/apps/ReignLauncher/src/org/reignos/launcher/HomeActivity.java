package org.reignos.launcher;

import android.app.Activity;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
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
    private Horizon horizon;
    private LinearLayout dock;
    private final List<ImageView> slots = new ArrayList<>();
    private float density;
    private static final String OCEAN="ocean", ORIGINAL="original", DOCK="dock", MINIMAL="minimal", REDUCE="reduce";
    private float downX, downY;
    private boolean fromHeader;
    private int dp(float value) { return Math.round(value * density); }
    boolean original() { return prefs.getBoolean(ORIGINAL,false); }
    private boolean reduced() { return prefs.getBoolean(REDUCE,false) || !android.animation.ValueAnimator.areAnimatorsEnabled(); }
    void press(View tile) {
        tile.setOnTouchListener((v,event) -> {
            if (!reduced()) {
                if (event.getActionMasked()==MotionEvent.ACTION_DOWN) v.animate().scaleX(.91f).scaleY(.91f).setDuration(88);
                if (event.getActionMasked()==MotionEvent.ACTION_UP || event.getActionMasked()==MotionEvent.ACTION_CANCEL)
                    v.animate().scaleX(1).scaleY(1).setDuration(145);
            }
            return false;
        });
    }
    private void wallpaper() {
        horizon = new Horizon(prefs.getBoolean(OCEAN,false));
        findViewById(R.id.home).setBackground(horizon);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked()==MotionEvent.ACTION_DOWN) {
            downX=event.getX(); downY=event.getY();
            fromHeader=downY<findViewById(R.id.brand_row).getBottom()+dp(24);
        }
        if (fromHeader && event.getActionMasked()==MotionEvent.ACTION_UP && !search.hasFocus()
                && event.getY()-downY > dp(72) && Math.abs(event.getX()-downX)<dp(64)) {
            MotionEvent cancel=MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL); super.dispatchTouchEvent(cancel); cancel.recycle();
            start(new Intent(this,ControlActivity.class)); return true;
        }
        return super.dispatchTouchEvent(event);
    }
    private void setupBar() {
        density = getResources().getDisplayMetrics().density;
        wallpaper();
        dock = findViewById(R.id.dock);
        dock.setBackground(Horizon.glass(dp(33),true));
        for(int i=0;i<4;i++) {
            ImageView icon=new ImageView(this);
            icon.setPadding(dp(2),dp(2),dp(2),dp(2));
            dock.addView(icon,new LinearLayout.LayoutParams(0,dp(60),1));
            slots.add(icon);
            press(icon);
        }
        for(int id:new int[]{R.id.settings,R.id.mode,R.id.control,R.id.search_bar,R.id.games}) {
            View button=findViewById(id);
            button.setBackground(Horizon.glass(dp(26),false));
            if (id!=R.id.search_bar) press(button);
        }
        ImageButton control=findViewById(R.id.control);
        control.setImageDrawable(Horizon.tool(density,false));
        control.setOnClickListener(v -> start(new Intent(this,ControlActivity.class)));
        TextView games=findViewById(R.id.games);
        games.setCompoundDrawablesRelativeWithIntrinsicBounds(Horizon.tool(density,true),null,null,null);
        findViewById(R.id.clock_block).setOnLongClickListener(v -> { preferences();return true; });
    }
    private void placeDock(List<AppIndex.Entry> items) {
        dock.setVisibility(items.isEmpty()?View.GONE:View.VISIBLE);
        for(int i=0;i<slots.size();i++) {
            ImageView button=slots.get(i);
            button.setVisibility(i<items.size()?View.VISIBLE:View.GONE);
            if (i>=items.size()) continue;
            AppIndex.Entry app=items.get(i);
            button.setContentDescription(app.label);
            button.setOnClickListener(v -> launch(app));
            button.setOnLongClickListener(v -> { actions(app); return true; });
            adapter.loadIcon(button,app.id,records.get(app.id));
        }
    }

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
        setupBar();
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
        search.setOnFocusChangeListener((view, focused) -> showMatches());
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
        boolean typing = search.hasFocus() || search.length() > 0;
        boolean detailed = typing || gamesOnly || isList;
        boolean minimal = prefs.getBoolean(MINIMAL,false);
        boolean show = room && !detailed && !minimal && prefs.getBoolean(CLOCK,true);
        View top=findViewById(R.id.brand_row);
        top.setVisibility(typing ? View.GONE : View.VISIBLE);
        ViewGroup.LayoutParams lp=top.getLayoutParams();
        int desired=dp(show ? Math.min(293,(int)(config.screenHeightDp*.305f)) : 58);
        if (lp.height != desired) { lp.height=desired;top.setLayoutParams(lp); }
        findViewById(R.id.clock_block).setVisibility(show?View.VISIBLE:View.GONE);
        findViewById(R.id.heading_row).setVisibility(detailed && (room || !typing)?View.VISIBLE:View.GONE);
        findViewById(R.id.games).setVisibility(typing?View.GONE:View.VISIBLE);
        horizon.shade(detailed||minimal);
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
        updateClock();
        String query = search.getText().toString();
        findViewById(R.id.clear).setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
        TextView games = findViewById(R.id.games);
        games.setText(gamesOnly ? R.string.all : R.string.games);
        search.setHint(gamesOnly ? R.string.search_games : (search.hasFocus() ? R.string.search : R.string.short_search));
        heading.setText(gamesOnly ? R.string.games :
                (query.trim().isEmpty() ? R.string.apps : R.string.results));
        if (loaded) empty.setText(gamesOnly && query.trim().isEmpty() ?
                R.string.no_games : R.string.no_results);
        List<AppIndex.Entry> items = index.find(query, pins, gamesOnly, overrides);
        count.setText(Integer.toString(items.size()));
        Configuration config=getResources().getConfiguration();
        boolean showDock=!isList && !gamesOnly && !search.hasFocus() && query.isEmpty()
                && !prefs.getBoolean(MINIMAL,false) && prefs.getBoolean(DOCK,true)
                && config.screenHeightDp >= 540 && config.screenWidthDp >= 300;
        List<AppIndex.Entry> selected = showDock?HomeLayout.dock(items,pins):Collections.emptyList();
        placeDock(selected);
        if (!selected.isEmpty()) {
            items = new ArrayList<>(items);
            items.removeAll(selected);
        }
        adapter.submit(items,pins,records,isList);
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
        gamesOnly=false;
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

    private void finishPanel() {
        android.view.Window window = dialog.getWindow();
        if (window == null) return;
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(28));
        background.setColor(0xff171e32);
        window.setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(background,dp(14)));
        window.setGravity(android.view.Gravity.BOTTOM);
        window.setLayout(Math.min(dp(520),getResources().getDisplayMetrics().widthPixels),
                android.view.WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private void preferences() {
        String[] keys = {CLOCK, COMPACT, DOCK, OCEAN, ORIGINAL, MINIMAL, REDUCE};
        CharSequence[] labels = {getString(R.string.clock), getString(R.string.compact),
                getString(R.string.dock),getString(R.string.ocean),getString(R.string.original),
                getString(R.string.minimal),getString(R.string.reduce)};
        boolean[] choices = new boolean[keys.length];
        for(int i=0;i<keys.length;i++) choices[i]=prefs.getBoolean(keys[i],i==0||i==2);
        dialog = new AlertDialog.Builder(this).setTitle(R.string.theme)
                .setMultiChoiceItems(labels, choices, (d, i, enabled) -> {
                    prefs.edit().putBoolean(keys[i], enabled).apply();
                    if (OCEAN.equals(keys[i])) wallpaper();
                    if (ORIGINAL.equals(keys[i])) adapter.trim();
                    arrange();
                })
                .setNeutralButton(R.string.choose_home, (d, i) -> start(new Intent(Settings.ACTION_HOME_SETTINGS)))
                .setPositiveButton(android.R.string.ok, null).show();
        finishPanel();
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
        finishPanel();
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
