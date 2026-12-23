package dev.bennett.codexmeter;

import java.util.Locale;
import org.json.JSONObject;

/**
 * Shared copy for Cursor / Grok Build cards and widgets. Cursor reports spend in USD cents.
 * A cached USD→EUR rate turns that into euros; without a rate the line stays labeled USD.
 */
public final class CursorSpendText {
    private CursorSpendText() {
    }

    /** Short card title, without a parenthetical amount. */
    public static String title(String displayName) {
        if (displayName == null) return "";
        int paren = displayName.indexOf(" (");
        String title = paren > 0 ? displayName.substring(0, paren) : displayName;
        return title.trim();
    }

    public static String cardTitle(UsageLimit limit) {
        if (limit == null) return "";
        return title(limit.displayName());
    }

    public static boolean isOnDemand(UsageLimit limit) {
        return limit != null && (CursorUsageParser.LIMIT_ID_PREFIX + "on_demand").equals(limit.id);
    }

    /**
     * {@code usd:usedCents:limitCents} stored on {@link UsageLimit#meteredFeature}, or the
     * {@code ($3 of $10)} text still present on older cached names.
     */
    public static long[] usdCents(String displayName, String meteredFeature) {
        if (meteredFeature != null && meteredFeature.startsWith("usd:")) {
            String[] parts = meteredFeature.split(":");
            if (parts.length == 3) {
                try {
                    return new long[] {Long.parseLong(parts[1]), Long.parseLong(parts[2])};
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return centsFromParenthetical(displayName);
    }

    public static long[] usdCents(UsageLimit limit) {
        if (limit == null) return null;
        return usdCents(limit.name, limit.meteredFeature);
    }

    /**
     * Spend line. {@code eurPerUsd} is euros per one US dollar; NaN or ≤ 0 keeps a USD label.
     */
    public static String amountLine(String displayName, String meteredFeature, double eurPerUsd) {
        long[] cents = usdCents(displayName, meteredFeature);
        if (cents == null) return "";
        if (Double.isNaN(eurPerUsd) || eurPerUsd <= 0d) {
            return "USD " + money("$", cents[0]) + " of " + money("$", cents[1]);
        }
        return money("€", Math.round(cents[0] * eurPerUsd))
                + " of " + money("€", Math.round(cents[1] * eurPerUsd));
    }

    public static String amountLine(UsageLimit limit, double eurPerUsd) {
        if (limit == null) return "";
        return amountLine(limit.name, limit.meteredFeature, eurPerUsd);
    }

    /** One reset phrase. Drops a doubled "Resets Resets". */
    public static String singleReset(String reset) {
        if (reset == null) return "";
        String text = reset.trim();
        while (text.startsWith("Resets Resets")) {
            text = text.substring("Resets ".length()).trim();
        }
        if (text.startsWith("Resets ")) return text;
        if (text.isEmpty()) return "";
        if ("now".equals(text) || text.startsWith("in ")) return "Resets " + text;
        return text;
    }

    /** Countdown for one widget row, e.g. "Resets in 6d 16h". */
    public static String resetCountdown(UsageWindow window, long fetchedAtMillis, long nowMillis) {
        if (window == null || !window.showsResetCountdown()) return "";
        long resetAt = window.effectiveResetAtMillis(fetchedAtMillis);
        if (resetAt <= 0L) return "";
        if (resetAt <= nowMillis) return "Resets now";
        long minutes = Math.max(1L, (resetAt - nowMillis + 59999L) / 60000L);
        long days = minutes / 1440L;
        long hours = (minutes % 1440L) / 60L;
        long mins = minutes % 60L;
        if (days > 0L) return "Resets in " + days + "d " + hours + "h";
        if (hours > 0L) return "Resets in " + hours + "h " + mins + "m";
        return "Resets in " + mins + "m";
    }

    /** Compact countdown for a short widget row, e.g. "6d 16h". */
    public static String resetShort(UsageWindow window, long fetchedAtMillis, long nowMillis) {
        String full = resetCountdown(window, fetchedAtMillis, nowMillis);
        if (full.startsWith("Resets in ")) return full.substring("Resets in ".length());
        if ("Resets now".equals(full)) return "now";
        return full;
    }

    /** Frankfurter {@code rates.EUR}. NaN when the body is not a rate. */
    public static double eurPerUsd(String json) {
        if (json == null || json.isEmpty()) return Double.NaN;
        try {
            JSONObject rates = new JSONObject(json).optJSONObject("rates");
            if (rates == null || !rates.has("EUR")) return Double.NaN;
            double rate = rates.optDouble("EUR", Double.NaN);
            return rate > 0d && !Double.isInfinite(rate) ? rate : Double.NaN;
        } catch (Exception ignored) {
            return Double.NaN;
        }
    }

    /** Used-percent bar color: green, amber from 70, red from 90. */
    public static String usedColor(int usedPercent, boolean dark) {
        return colorForTone(UsageDisplay.tone(usedPercent), dark);
    }

    public static int usedColorInt(int usedPercent) {
        return colorIntForTone(UsageDisplay.tone(usedPercent));
    }

    /** Bar color for the displayed percent in Used or Remaining mode. */
    public static String displayColor(int displayedPercent, String mode, boolean dark) {
        return colorForTone(UsageDisplay.toneForDisplayed(displayedPercent, mode), dark);
    }

    public static int displayColorInt(int displayedPercent, String mode) {
        return colorIntForTone(UsageDisplay.toneForDisplayed(displayedPercent, mode));
    }

    private static String colorForTone(int tone, boolean dark) {
        if (tone >= 2) return dark ? "#ff453a" : "#ff3b30";
        if (tone == 1) return dark ? "#ff9f0a" : "#ff9500";
        return dark ? "#30d158" : "#34c759";
    }

    private static int colorIntForTone(int tone) {
        if (tone >= 2) return 0xFFE53935;
        if (tone == 1) return 0xFFFF9F0A;
        return 0xFF34C759;
    }

    private static long[] centsFromParenthetical(String displayName) {
        if (displayName == null) return null;
        int open = displayName.indexOf("($");
        int of = displayName.indexOf(" of $");
        int close = displayName.indexOf(')', of);
        if (open < 0 || of < 0 || close < 0) return null;
        Long used = dollarsToCents(displayName.substring(open + 2, of));
        Long limit = dollarsToCents(displayName.substring(of + 5, close));
        if (used == null || limit == null) return null;
        return new long[] {used, limit};
    }

    private static Long dollarsToCents(String dollars) {
        try {
            return Math.round(Double.parseDouble(dollars.trim()) * 100d);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String money(String symbol, long cents) {
        double value = cents / 100.0d;
        if (Math.abs(value - Math.rint(value)) < 0.005d) {
            return symbol + String.format(Locale.US, "%.0f", value);
        }
        return symbol + String.format(Locale.US, "%.2f", value);
    }
}
