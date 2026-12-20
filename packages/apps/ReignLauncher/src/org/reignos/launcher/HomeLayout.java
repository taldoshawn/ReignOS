package org.reignos.launcher;

final class HomeLayout {
    private HomeLayout() {}

    static boolean clockFits(int heightDp, float fontScale) {
        return heightDp >= Math.max(540, 450 * fontScale);
    }

    static int columns(int widthDp, float fontScale, boolean list, boolean compact) {
        if (list) return 1;
        int cell = compact ? 67 : 82;
        float scale = Math.max(1f, fontScale);
        // Both grid edges reserve 12dp. Keep icons readable at small font scales.
        int available = Math.max(0, widthDp - 24);
        return Math.max(1, Math.min(9, (int) (available / (cell * scale))));
    }

    // Prefer explicit favorites. Never lose an activity when the matching package has multiple entries.
    static java.util.List<AppIndex.Entry> dock(java.util.List<AppIndex.Entry> all, java.util.Set<String> pins) {
        java.util.List<AppIndex.Entry> result = new java.util.ArrayList<>();
        if (all.size() < 5) return result;
        for (AppIndex.Entry app : all) {
            if (pins.contains(app.id)) result.add(app);
            if (result.size() == 4) return result;
        }
        for (String pkg : new String[]{"com.android.dialer","com.google.android.dialer",
                "com.android.messaging","com.google.android.apps.messaging","org.lineageos.jelly",
                "com.android.browser","org.chromium.webview_shell","org.lineageos.aperture",
                "com.android.camera2","com.android.contacts","com.android.documentsui","com.android.settings"}) {
            for (AppIndex.Entry app : all) {
                if (pkg.equals(app.packageName) && !result.contains(app)) {
                    result.add(app);
                    if (result.size() == 4) return result;
                    break;
                }
            }
        }
        return result;
    }
}
