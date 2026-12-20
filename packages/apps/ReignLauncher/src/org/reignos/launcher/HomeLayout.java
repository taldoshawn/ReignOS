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
}
