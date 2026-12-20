package org.reignos.launcher;

import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

final class AppAdapter extends BaseAdapter {
    private final HomeActivity home;
    private final Consumer<AppIndex.Entry> actions;
    private final ExecutorService icons = Executors.newSingleThreadExecutor();
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(1536 * 1024) {
        @Override protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getAllocationByteCount();
        }
    };
    private final int size;
    private List<AppIndex.Entry> entries = Collections.emptyList();
    private Map<String, ResolveInfo> records;
    private Set<String> pins;
    private boolean list;

    AppAdapter(HomeActivity home, Consumer<AppIndex.Entry> actions) {
        this.home = home;
        this.actions = actions;
        size = Math.min(192, Math.round(56 * home.getResources().getDisplayMetrics().density));
    }

    void submit(List<AppIndex.Entry> entries, Set<String> pins,
                Map<String, ResolveInfo> records, boolean list) {
        this.entries = entries;
        this.pins = pins;
        this.records = records;
        this.list = list;
        notifyDataSetChanged();
    }

    @Override public int getCount() { return entries.size(); }
    @Override public AppIndex.Entry getItem(int position) { return entries.get(position); }
    @Override public long getItemId(int position) { return position; }
    @Override public int getViewTypeCount() { return 2; }
    @Override public int getItemViewType(int position) { return list ? 1 : 0; }

    @Override public View getView(int position, View recycled, ViewGroup parent) {
        // A layout mode change can also rebind currently visible GridView children.
        if (recycled == null || (recycled.findViewById(R.id.more) != null) != list) {
            recycled = home.getLayoutInflater().inflate(
                    list ? R.layout.app_row : R.layout.app_tile, parent, false);
        }
        AppIndex.Entry entry = entries.get(position);
        // The list overflow button can consume GridView item clicks.
        // Bind the row itself every time its view is recycled.
        home.press(recycled);
        recycled.setOnClickListener(view -> home.launch(entry));
        recycled.setOnLongClickListener(view -> {
            actions.accept(entry);
            return true;
        });
        boolean pinned = pins.contains(entry.id);
        TextView name = recycled.findViewById(R.id.name);
        name.setText(entry.label);
        name.setTextColor(home.getColor(pinned ? R.color.accent : R.color.primary));
        name.setContentDescription(pinned ? home.getString(R.string.pinned, entry.label) : entry.label);
        if (list) {
            ImageButton more = recycled.findViewById(R.id.more);
            more.setContentDescription(home.getString(R.string.actions, entry.label));
            more.setOnClickListener(view -> actions.accept(entry));
        }
        loadIcon(recycled.findViewById(R.id.icon), entry.id, records.get(entry.id));
        return recycled;
    }

    void loadIcon(ImageView target, String id, ResolveInfo info) {
        Future<?> old = (Future<?>) target.getTag();
        if (old != null) old.cancel(false);
        target.setTag(null);
        boolean original = home.original();
        String key = id + "|" + info.activityInfo.applicationInfo.sourceDir + "|" + original;
        if (info.activityInfo.packageName.equals("com.android.calendar") ||
                info.activityInfo.packageName.equals("org.lineageos.etar")) {
            key += "|" + java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH);
        }
        final String token = key;
        Bitmap cached = cache.get(key);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }
        target.setImageResource(android.R.drawable.sym_def_app_icon);
        PackageManager pm = home.getPackageManager();
        Future<?> request = icons.submit(() -> {
            try {
                Drawable drawable = info.loadIcon(pm).mutate();
                Bitmap image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                Glyph.render(image, info.activityInfo.packageName, drawable, original);
                cache.put(token, image);
                home.runOnUiThread(() -> {
                    Future<?> active = (Future<?>) target.getTag();
                    if (!icons.isShutdown() && active != null && token.equals(target.getTag(R.id.icon))) {
                        target.setImageBitmap(image);
                    }
                });
            } catch (RuntimeException ignored) {
                // A removed app or broken third-party icon leaves the platform placeholder.
            }
        });
        target.setTag(R.id.icon, key);
        target.setTag(request);
    }

    void trim() { cache.evictAll(); }

    void close() {
        icons.shutdownNow();
        trim();
    }
}
