package dev.bennett.codexmeter;

import org.json.JSONObject;

/**
 * Maps Cursor's {@code DashboardService/GetSandUsageStatus} response onto a Grok Bot weekly
 * {@link UsageLimit}. Cursor's protocol calls the product "Sand"; the dashboard names it Grok Bot.
 *
 * <p>Connect JSON omits proto3 zeros, and {@code usagePercent} has explicit presence: a missing
 * percent is unset, not unused quota. Accounts with no personal meter report
 * {@code includedLimitZero}, {@code usesPooledEnterpriseAllowance}, or
 * {@code hasNonZeroIncludedLimit: false}. Those replies produce no card so Cursor usage keeps
 * working on its own.
 *
 * <p>Observed JSON fields include {@code usagePercent}, {@code currentPeriodStart},
 * {@code nextResetTimestampUtc}, {@code hasAvailableUsage}, and {@code onDemandSettings.enabled}.
 */
public final class CursorSandUsageParser {
    public static final String LIMIT_ID = CursorUsageParser.LIMIT_ID_PREFIX + "grok_bot";
    public static final String LIMIT_NAME = "Grok Bot";
    public static final long DEFAULT_WEEK_SECONDS = 7L * 24L * 60L * 60L;
    static final long MIN_WEEK_SECONDS = 6L * 24L * 60L * 60L;
    static final long MAX_WEEK_SECONDS = 8L * 24L * 60L * 60L;

    private CursorSandUsageParser() {
    }

    /** Parsed Grok Bot weekly meter, or {@code null} when the account has no personal allowance. */
    public static UsageLimit parseLimit(String body) {
        Status status = parse(body);
        return status == null ? null : status.toLimit();
    }

    /**
     * Reads the Connect JSON body. Returns {@code null} when the payload is empty, unreadable,
     * or describes an account with no personal Grok Bot meter.
     */
    public static Status parse(String body) {
        if (body == null || body.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(body);
            if (root.optBoolean("includedLimitZero", false)) return null;
            if (root.optBoolean("usesPooledEnterpriseAllowance", false)) return null;
            if (root.has("hasNonZeroIncludedLimit") && !root.isNull("hasNonZeroIncludedLimit")
                    && !root.optBoolean("hasNonZeroIncludedLimit", true)) {
                return null;
            }
            boolean hasPercent = root.has("usagePercent") && !root.isNull("usagePercent");
            double percent = CursorUsageParser.number(root, "usagePercent");
            long start = timestampMillis(root.opt("currentPeriodStart"));
            long reset = timestampMillis(root.opt("nextResetTimestampUtc"));
            if (!hasPercent || Double.isNaN(percent)) {
                // Explicit-presence percent: omitted means unset unless the plan says a meter exists.
                if (!(root.has("hasNonZeroIncludedLimit")
                        && root.optBoolean("hasNonZeroIncludedLimit", false))) {
                    return null;
                }
                percent = 0;
            }
            boolean hasAvailable = !root.has("hasAvailableUsage")
                    || root.isNull("hasAvailableUsage")
                    || root.optBoolean("hasAvailableUsage", true);
            JSONObject onDemand = root.optJSONObject("onDemandSettings");
            boolean onDemandEnabled = onDemand != null && onDemand.optBoolean("enabled", false);
            String planLabel = root.optString("grokPlanLabel", "");
            if (planLabel.isEmpty()) planLabel = root.optString("cursorPlanName", "");
            return new Status(percent, start, reset, hasAvailable, onDemandEnabled, planLabel);
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Finds a previously cached Grok Bot limit on a Cursor snapshot. */
    public static UsageLimit findLimit(UsageSnapshot snapshot) {
        if (snapshot == null) return null;
        for (UsageLimit limit : snapshot.additionalLimits) {
            if (limit != null && LIMIT_ID.equals(limit.id)) return limit;
        }
        return null;
    }

    /**
     * Epoch millis from a protobuf Timestamp JSON value: RFC 3339, epoch millis, or epoch
     * seconds. Zero when missing.
     */
    static long timestampMillis(Object value) {
        long parsed = CursorUsageParser.epochMillis(value);
        if (parsed > 0L && parsed < 1_000_000_000_000L) {
            return parsed * 1000L;
        }
        return parsed;
    }

    public static final class Status {
        public final double usagePercent;
        public final long periodStartMillis;
        public final long nextResetMillis;
        public final boolean hasAvailableUsage;
        public final boolean onDemandEnabled;
        public final String planLabel;

        Status(double usagePercent, long periodStartMillis, long nextResetMillis,
                boolean hasAvailableUsage, boolean onDemandEnabled, String planLabel) {
            this.usagePercent = usagePercent;
            this.periodStartMillis = periodStartMillis;
            this.nextResetMillis = nextResetMillis;
            this.hasAvailableUsage = hasAvailableUsage;
            this.onDemandEnabled = onDemandEnabled;
            this.planLabel = planLabel == null ? "" : planLabel;
        }

        public UsageLimit toLimit() {
            long cycleSeconds = DEFAULT_WEEK_SECONDS;
            if (periodStartMillis > 0L && nextResetMillis > periodStartMillis) {
                long span = (nextResetMillis - periodStartMillis) / 1000L;
                if (span >= MIN_WEEK_SECONDS && span <= MAX_WEEK_SECONDS) {
                    cycleSeconds = span;
                }
            }
            long resetSeconds = nextResetMillis > 0L ? nextResetMillis / 1000L : 0L;
            int used = roundPercent(usagePercent);
            UsageWindow window = new UsageWindow(used, cycleSeconds, 0L, resetSeconds);
            boolean reached = used >= 100 || !hasAvailableUsage;
            return new UsageLimit(LIMIT_ID, LIMIT_NAME, "", !reached, reached, window, null);
        }
    }

    /** Any usage shows at least 1% so a light week never reads as untouched. */
    static int roundPercent(double percent) {
        if (Double.isNaN(percent) || percent <= 0) return 0;
        return (int) Math.max(1L, Math.min(100L, Math.round(percent)));
    }
}
