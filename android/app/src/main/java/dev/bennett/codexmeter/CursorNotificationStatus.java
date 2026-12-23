package dev.bennett.codexmeter;

/**
 * Text for the Cursor / Grok Bot notification settings. Summaries must not contain a lone
 * {@code %} character: Samsung's ListPreference passes the summary through {@link String#format},
 * and {@code %} throws, which closes the Notifications page.
 */
public final class CursorNotificationStatus {
    private CursorNotificationStatus() {
    }

    public static String rootSummary(boolean includedEnabled, int includedThreshold,
            boolean grokEnabled, int grokThreshold, boolean onDemandEnabled) {
        if (!includedEnabled && !grokEnabled && !onDemandEnabled) {
            return "Cursor alerts off";
        }
        StringBuilder summary = new StringBuilder("On");
        if (includedEnabled) {
            summary.append(" · included ").append(includedThreshold);
        }
        if (grokEnabled) {
            summary.append(" · Grok Bot ").append(grokThreshold);
        }
        if (onDemandEnabled) {
            summary.append(" · on-demand");
        }
        return summary.toString();
    }

    public static String thresholdSummary(int percent) {
        return percent + " percent used";
    }
}
