package dev.bennett.codexmeter;

/**
 * Display helpers for this Cursor / Grok Build fork. The user chooses Used (% used)
 * or Remaining (% left). Bar fill and traffic-light colors follow that choice.
 */
public final class UsageDisplay {
    public static final String MODE_USED = "used";
    public static final String MODE_REMAINING = "remaining";
    public static final int WARN_USED = 70;
    public static final int CRITICAL_USED = 90;
    public static final int WARN_REMAINING = 30;
    public static final int CRITICAL_REMAINING = 10;

    private UsageDisplay() {
    }

    public static String normalize(String mode) {
        return MODE_REMAINING.equals(mode) ? MODE_REMAINING : MODE_USED;
    }

    public static boolean remainingMode(String mode) {
        return MODE_REMAINING.equals(normalize(mode));
    }

    public static int usedPercent(UsageWindow window) {
        return window == null ? 0 : window.usedPercent;
    }

    public static int remainingPercent(UsageWindow window) {
        return window == null ? 0 : window.remainingPercent();
    }

    /** Percent shown on cards and widgets for the chosen display mode. */
    public static int percent(UsageWindow window, String mode) {
        if (window == null) return 0;
        return remainingMode(mode) ? window.remainingPercent() : window.usedPercent;
    }

    public static String usedLabel(UsageWindow window) {
        return label(window, MODE_USED);
    }

    public static String label(UsageWindow window, String mode) {
        if (window == null) return "Unavailable";
        return remainingMode(mode)
                ? window.remainingPercent() + "% left"
                : window.usedPercent + "% used";
    }

    public static String suffix(String mode) {
        return remainingMode(mode) ? "left" : "used";
    }

    /** Calm below 70% used, amber from 70%, red from 90%. */
    public static int tone(int usedPercent) {
        if (usedPercent >= CRITICAL_USED) return 2;
        if (usedPercent >= WARN_USED) return 1;
        return 0;
    }

    /**
     * Remaining mode: green above 30% left, amber from 11% to 30%, red at 10% or below.
     */
    public static int toneRemaining(int remainingPercent) {
        if (remainingPercent <= CRITICAL_REMAINING) return 2;
        if (remainingPercent <= WARN_REMAINING) return 1;
        return 0;
    }

    /** Tone for the displayed window in the chosen mode. */
    public static int tone(UsageWindow window, String mode) {
        if (window == null) return 0;
        return remainingMode(mode)
                ? toneRemaining(window.remainingPercent())
                : tone(window.usedPercent);
    }

    public static int toneForDisplayed(int displayedPercent, String mode) {
        return remainingMode(mode) ? toneRemaining(displayedPercent) : tone(displayedPercent);
    }
}
