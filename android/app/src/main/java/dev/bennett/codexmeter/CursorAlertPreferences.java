package dev.bennett.codexmeter;

import android.content.Context;
import android.content.SharedPreferences;

/** User settings and last-alerted cycle keys for Cursor / Grok Bot usage notifications. */
public final class CursorAlertPreferences {
    private static final String PREFS = "codex_meter_cursor_alerts_v1";
    private static final String KEY_INCLUDED_ENABLED = "included_enabled";
    private static final String KEY_INCLUDED_THRESHOLD = "included_threshold";
    private static final String KEY_GROK_ENABLED = "grok_enabled";
    private static final String KEY_GROK_THRESHOLD = "grok_threshold";
    private static final String KEY_GROK_MODELS_ENABLED = "grok_models_enabled";
    private static final String KEY_GROK_MODELS_THRESHOLD = "grok_models_threshold";
    private static final String KEY_OTHER_MODELS_ENABLED = "other_models_enabled";
    private static final String KEY_OTHER_MODELS_THRESHOLD = "other_models_threshold";
    private static final String KEY_ON_DEMAND_ENABLED = "on_demand_enabled";
    private static final String KEY_INCLUDED_CYCLE = "included_cycle";
    private static final String KEY_GROK_CYCLE = "grok_cycle";
    private static final String KEY_GROK_MODELS_CYCLE = "grok_models_cycle";
    private static final String KEY_OTHER_MODELS_CYCLE = "other_models_cycle";
    private static final String KEY_ON_DEMAND_CYCLE = "on_demand_cycle";
    private static final String KEY_ON_DEMAND_CENTS = "on_demand_cents";

    private CursorAlertPreferences() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean includedEnabled(Context context) {
        return prefs(context).getBoolean(KEY_INCLUDED_ENABLED, false);
    }

    public static void setIncludedEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_INCLUDED_ENABLED, enabled).apply();
    }

    public static int includedThreshold(Context context) {
        return CursorUsageAlerts.normalizeThreshold(
                prefs(context).getInt(KEY_INCLUDED_THRESHOLD, CursorUsageAlerts.DEFAULT_THRESHOLD));
    }

    public static void setIncludedThreshold(Context context, int threshold) {
        prefs(context).edit().putInt(KEY_INCLUDED_THRESHOLD,
                CursorUsageAlerts.normalizeThreshold(threshold)).apply();
    }

    public static boolean grokEnabled(Context context) {
        return prefs(context).getBoolean(KEY_GROK_ENABLED, false);
    }

    public static void setGrokEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_GROK_ENABLED, enabled).apply();
    }

    public static int grokThreshold(Context context) {
        return CursorUsageAlerts.normalizeThreshold(
                prefs(context).getInt(KEY_GROK_THRESHOLD, CursorUsageAlerts.DEFAULT_THRESHOLD));
    }

    public static void setGrokThreshold(Context context, int threshold) {
        prefs(context).edit().putInt(KEY_GROK_THRESHOLD,
                CursorUsageAlerts.normalizeThreshold(threshold)).apply();
    }

    public static boolean grokModelsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_GROK_MODELS_ENABLED, false);
    }

    public static void setGrokModelsEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_GROK_MODELS_ENABLED, enabled).apply();
    }

    public static int grokModelsThreshold(Context context) {
        return CursorUsageAlerts.normalizeThreshold(
                prefs(context).getInt(KEY_GROK_MODELS_THRESHOLD, CursorUsageAlerts.DEFAULT_THRESHOLD));
    }

    public static void setGrokModelsThreshold(Context context, int threshold) {
        prefs(context).edit().putInt(KEY_GROK_MODELS_THRESHOLD,
                CursorUsageAlerts.normalizeThreshold(threshold)).apply();
    }

    public static boolean otherModelsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_OTHER_MODELS_ENABLED, false);
    }

    public static void setOtherModelsEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_OTHER_MODELS_ENABLED, enabled).apply();
    }

    public static int otherModelsThreshold(Context context) {
        return CursorUsageAlerts.normalizeThreshold(prefs(context).getInt(
                KEY_OTHER_MODELS_THRESHOLD, CursorUsageAlerts.DEFAULT_THRESHOLD));
    }

    public static void setOtherModelsThreshold(Context context, int threshold) {
        prefs(context).edit().putInt(KEY_OTHER_MODELS_THRESHOLD,
                CursorUsageAlerts.normalizeThreshold(threshold)).apply();
    }

    public static boolean onDemandEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ON_DEMAND_ENABLED, false);
    }

    public static void setOnDemandEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ON_DEMAND_ENABLED, enabled).apply();
    }

    public static boolean anyEnabled(Context context) {
        return includedEnabled(context) || grokEnabled(context) || grokModelsEnabled(context)
                || otherModelsEnabled(context) || onDemandEnabled(context);
    }

    static String lastCycle(Context context, String kind) {
        return prefs(context).getString(cyclePref(kind), "");
    }

    static void setLastCycle(Context context, String kind, String cycle) {
        prefs(context).edit().putString(cyclePref(kind), cycle == null ? "" : cycle).apply();
    }

    public static void setOnDemandUsedCents(Context context, double cents) {
        prefs(context).edit().putLong(KEY_ON_DEMAND_CENTS,
                Double.isNaN(cents) ? 0L : Math.round(Math.max(0.0d, cents))).apply();
    }

    public static double onDemandUsedCents(Context context) {
        return prefs(context).getLong(KEY_ON_DEMAND_CENTS, 0L);
    }

    private static String cyclePref(String kind) {
        if (CursorUsageAlerts.KIND_GROK_BOT.equals(kind)) return KEY_GROK_CYCLE;
        if (CursorUsageAlerts.KIND_GROK_MODELS.equals(kind)) return KEY_GROK_MODELS_CYCLE;
        if (CursorUsageAlerts.KIND_OTHER_MODELS.equals(kind)) return KEY_OTHER_MODELS_CYCLE;
        if (CursorUsageAlerts.KIND_ON_DEMAND.equals(kind)) return KEY_ON_DEMAND_CYCLE;
        return KEY_INCLUDED_CYCLE;
    }
}
