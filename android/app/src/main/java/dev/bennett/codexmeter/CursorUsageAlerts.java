package dev.bennett.codexmeter;

/**
 * Pure rules for Cursor / Grok Bot usage-threshold alerts. Evaluation and per-cycle
 * deduplication live here so the self-tests can cover them without Android.
 *
 * <p>A percent alert fires once when used usage reaches the configured threshold, then stays
 * quiet until the usage window's reset timestamp (the cycle key) changes. On-demand spend
 * alerts fire once when spend first exceeds $0 in a billing cycle.
 */
public final class CursorUsageAlerts {
    public static final int DEFAULT_THRESHOLD = 80;
    public static final int MIN_THRESHOLD = 1;
    public static final int MAX_THRESHOLD = 100;
    public static final String KIND_INCLUDED = "included";
    public static final String KIND_GROK_BOT = "grok_bot";
    public static final String KIND_GROK_MODELS = "grok_models";
    public static final String KIND_OTHER_MODELS = "other_models";
    public static final String KIND_ON_DEMAND = "on_demand";

    private CursorUsageAlerts() {
    }

    public static int normalizeThreshold(int value) {
        if (value < MIN_THRESHOLD || value > MAX_THRESHOLD) return DEFAULT_THRESHOLD;
        return value;
    }

    public static boolean percentReached(int usedPercent, int threshold) {
        return usedPercent >= normalizeThreshold(threshold);
    }

    public static boolean onDemandSpendDetected(double usedCents) {
        return usedCents > 0.0d && !Double.isNaN(usedCents) && !Double.isInfinite(usedCents);
    }

    /**
     * Stable cycle key for one usage window. Prefer the reset timestamp; fall back to the
     * period start so a reply with no reset still deduplicates within that period.
     */
    public static String cycleKey(long resetAtEpochSeconds, long periodStartEpochSeconds) {
        if (resetAtEpochSeconds > 0L) return "reset:" + resetAtEpochSeconds;
        if (periodStartEpochSeconds > 0L) return "start:" + periodStartEpochSeconds;
        return "unspecified";
    }

    public static String cycleKey(UsageWindow window) {
        if (window == null) return "unspecified";
        long start = 0L;
        if (window.resetAtEpochSeconds > 0L && window.windowSeconds > 0L) {
            start = window.resetAtEpochSeconds - window.windowSeconds;
        }
        return cycleKey(window.resetAtEpochSeconds, start);
    }

    /**
     * Whether an alert should fire for this cycle. {@code lastAlertedCycle} is the key stored
     * after the previous notification for the same kind.
     */
    public static boolean shouldAlert(boolean enabled, boolean conditionMet, String currentCycle,
            String lastAlertedCycle) {
        if (!enabled || !conditionMet) return false;
        if (currentCycle == null || currentCycle.isEmpty()) currentCycle = "unspecified";
        return lastAlertedCycle == null || lastAlertedCycle.isEmpty()
                || !currentCycle.equals(lastAlertedCycle);
    }

    /** Included Cursor usage window: weekly on current plans, monthly on legacy ones. */
    public static UsageWindow includedWindow(UsageSnapshot snapshot) {
        if (snapshot == null) return null;
        return snapshot.longWindow();
    }

    public static UsageWindow grokBotWindow(UsageSnapshot snapshot) {
        UsageLimit limit = CursorSandUsageParser.findLimit(snapshot);
        return limit == null ? null : limit.primary;
    }

    public static UsageWindow grokModelsWindow(UsageSnapshot snapshot) {
        return poolWindow(snapshot, CursorWidgetMeters.GROK_MODELS);
    }

    public static UsageWindow otherModelsWindow(UsageSnapshot snapshot) {
        return poolWindow(snapshot, CursorWidgetMeters.OTHER_MODELS);
    }

    private static UsageWindow poolWindow(UsageSnapshot snapshot, String id) {
        UsageLimit limit = CursorWidgetMeters.find(snapshot, id);
        return limit == null ? null : limit.primary;
    }

    /**
     * Whether a used-percent alert should fire for this refresh. Used by the notifier and by
     * self-tests that stand in for a real usage refresh without posting Android notifications.
     */
    public static boolean shouldFirePercentAlert(boolean enabled, UsageWindow window, int threshold,
            String lastAlertedCycle) {
        if (window == null) return false;
        return shouldAlert(enabled, percentReached(window.usedPercent, threshold),
                cycleKey(window), lastAlertedCycle);
    }

    public static UsageLimit onDemandLimit(UsageSnapshot snapshot) {
        if (snapshot == null) return null;
        String id = CursorUsageParser.LIMIT_ID_PREFIX + "on_demand";
        for (UsageLimit limit : snapshot.additionalLimits) {
            if (limit != null && id.equals(limit.id)) return limit;
        }
        return null;
    }
}
