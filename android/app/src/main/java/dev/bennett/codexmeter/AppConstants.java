package dev.bennett.codexmeter;

import android.os.Build;

/* JADX INFO: loaded from: classes.dex */
public final class AppConstants {
    public static final String ACTION_OAUTH_READY = "dev.bennett.codexmeter.action.OAUTH_READY";
    public static final String ACTION_OAUTH_RESULT = "dev.bennett.codexmeter.action.OAUTH_RESULT";
    public static final String ACTION_INSTALL_STATUS = "dev.bennett.codexmeter.action.INSTALL_STATUS";
    public static final String ACTION_RELEASES_UPDATED = "dev.bennett.codexmeter.action.RELEASES_UPDATED";
    public static final String ACTION_REFRESH_WIDGET = "dev.bennett.codexmeter.action.REFRESH_WIDGET";
    public static final String ACTION_RESET_ALERT = "dev.bennett.codexmeter.action.RESET_ALERT";
    public static final String ACTION_RESET_CREDITS_UPDATED = "dev.bennett.codexmeter.action.RESET_CREDITS_UPDATED";
    public static final String ACTION_USAGE_UPDATED = "dev.bennett.codexmeter.action.USAGE_UPDATED";
    public static final String EXTRA_AUTH_URL = "auth_url";
    public static final String EXTRA_MESSAGE = "message";
    public static final String EXTRA_SUCCESS = "success";
    public static final String INTERNAL_PERMISSION = "dev.bennett.codexmeter.permission.INTERNAL";
    public static final int VERSION_CODE = 31;
    public static final String VERSION_NAME = "3.0.0";

    private AppConstants() {
    }

    public static String userAgent() {
        return "codex-meter-android/3.0.0 (Android " + (Build.VERSION.RELEASE == null ? "unknown" : Build.VERSION.RELEASE) + "; " + (Build.MODEL == null ? "Android" : Build.MODEL) + ")";
    }

    public static String updaterUserAgent() {
        return "codex-meter-android/" + VERSION_NAME + " updater";
    }
}
