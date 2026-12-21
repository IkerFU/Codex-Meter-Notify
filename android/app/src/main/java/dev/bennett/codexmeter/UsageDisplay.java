package dev.bennett.codexmeter;

/**
 * Display helpers for this Cursor / Grok Build fork. Bars and labels use percent USED:
 * 0% means nothing consumed yet, 100% means the included quota is exhausted.
 */
public final class UsageDisplay {
    public static final int WARN_USED = 70;
    public static final int CRITICAL_USED = 90;

    private UsageDisplay() {
    }

    public static int usedPercent(UsageWindow window) {
        return window == null ? 0 : window.usedPercent;
    }

    public static String usedLabel(UsageWindow window) {
        return window == null ? "Unavailable" : window.usedPercent + "% used";
    }

    /** Calm below 70% used, amber from 70%, red from 90%. */
    public static int tone(int usedPercent) {
        if (usedPercent >= CRITICAL_USED) return 2;
        if (usedPercent >= WARN_USED) return 1;
        return 0;
    }
}
