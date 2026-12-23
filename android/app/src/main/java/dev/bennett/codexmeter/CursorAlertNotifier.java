package dev.bennett.codexmeter;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

/** Posts Cursor / Grok Bot usage-threshold notifications after a successful refresh. */
public final class CursorAlertNotifier {
    private static final String CHANNEL_ID = "cursor_usage_alerts";
    private static final int NOTIFICATION_INCLUDED = 74701;
    private static final int NOTIFICATION_GROK_BOT = 74702;
    private static final int NOTIFICATION_ON_DEMAND = 74703;
    private static final int NOTIFICATION_GROK_MODELS = 74704;
    private static final int NOTIFICATION_OTHER_MODELS = 74705;

    private CursorAlertNotifier() {
    }

    /**
     * Evaluates the cached Cursor snapshot against the user's alert settings. Never throws, so a
     * notification failure cannot undo a successful usage refresh.
     */
    public static void onCursorUsageUpdated(Context context, UsageSnapshot snapshot,
            double onDemandUsedCents) {
        if (context == null || snapshot == null) return;
        try {
            CursorAlertPreferences.setOnDemandUsedCents(context, onDemandUsedCents);
            maybePercent(context, snapshot, CursorUsageAlerts.includedWindow(snapshot),
                    CursorAlertPreferences.includedEnabled(context),
                    CursorAlertPreferences.includedThreshold(context),
                    CursorUsageAlerts.KIND_INCLUDED, NOTIFICATION_INCLUDED,
                    "Included usage", "Included Cursor usage");
            maybePercent(context, snapshot, CursorUsageAlerts.grokBotWindow(snapshot),
                    CursorAlertPreferences.grokEnabled(context),
                    CursorAlertPreferences.grokThreshold(context),
                    CursorUsageAlerts.KIND_GROK_BOT, NOTIFICATION_GROK_BOT,
                    "Grok Bot", "Grok Bot weekly usage");
            maybePercent(context, snapshot, CursorUsageAlerts.grokModelsWindow(snapshot),
                    CursorAlertPreferences.grokModelsEnabled(context),
                    CursorAlertPreferences.grokModelsThreshold(context),
                    CursorUsageAlerts.KIND_GROK_MODELS, NOTIFICATION_GROK_MODELS,
                    "Grok Models", "Grok Models usage");
            maybePercent(context, snapshot, CursorUsageAlerts.otherModelsWindow(snapshot),
                    CursorAlertPreferences.otherModelsEnabled(context),
                    CursorAlertPreferences.otherModelsThreshold(context),
                    CursorUsageAlerts.KIND_OTHER_MODELS, NOTIFICATION_OTHER_MODELS,
                    "Other Models", "Other Models usage");
            maybeOnDemand(context, snapshot, onDemandUsedCents);
        } catch (RuntimeException exception) {
            DiagnosticLog.warn(context, "notification", "cursor_alert_failed",
                    "error", exception.getClass().getSimpleName());
        }
    }

    /** Re-check the cached Cursor snapshot, for example right after the user enables alerts. */
    public static void evaluateCached(Context context) {
        if (context == null) return;
        UsageSnapshot snapshot = ProviderPreferences.loadSnapshot(context, UsageProvider.CURSOR);
        if (snapshot == null) return;
        onCursorUsageUpdated(context, snapshot, CursorAlertPreferences.onDemandUsedCents(context));
    }

    public static boolean sendTestNotification(Context context) {
        if (context == null) return false;
        return post(context, 74700, "Cursor usage alerts are working",
                "Grok Bot, Grok Models, Other Models, included usage, and on-demand alerts can appear on this phone.");
    }

    private static void maybePercent(Context context, UsageSnapshot snapshot, UsageWindow window,
            boolean enabled, int threshold, String kind, int notificationId, String shortName,
            String longName) {
        if (window == null) return;
        String cycle = CursorUsageAlerts.cycleKey(window);
        if (!CursorUsageAlerts.shouldFirePercentAlert(enabled, window, threshold,
                CursorAlertPreferences.lastCycle(context, kind))) {
            return;
        }
        String title = shortName + " at " + window.usedPercent + "% used";
        String text = longName + " reached " + window.usedPercent
                + " percent (alert at " + threshold + " percent).";
        if (post(context, notificationId, title, text)) {
            CursorAlertPreferences.setLastCycle(context, kind, cycle);
        }
    }

    private static void maybeOnDemand(Context context, UsageSnapshot snapshot, double usedCents) {
        UsageWindow cycleWindow = CursorUsageAlerts.includedWindow(snapshot);
        UsageLimit onDemand = CursorUsageAlerts.onDemandLimit(snapshot);
        if (cycleWindow == null && onDemand != null) cycleWindow = onDemand.primary;
        String cycle = CursorUsageAlerts.cycleKey(cycleWindow);
        if (!CursorUsageAlerts.shouldAlert(CursorAlertPreferences.onDemandEnabled(context),
                CursorUsageAlerts.onDemandSpendDetected(usedCents),
                cycle, CursorAlertPreferences.lastCycle(context,
                        CursorUsageAlerts.KIND_ON_DEMAND))) {
            return;
        }
        String spent = CursorSpendText.amountLine(
                onDemand == null ? "" : onDemand.name,
                onDemand == null ? "" : onDemand.meteredFeature,
                EurRateStore.cached(context));
        if (spent.isEmpty()) {
            spent = CursorUsageParser.dollars(usedCents);
        }
        String title = "On-demand spend";
        String text = "On-demand spend of " + spent + " was detected on this billing cycle.";
        if (post(context, NOTIFICATION_ON_DEMAND, title, text)) {
            CursorAlertPreferences.setLastCycle(context, CursorUsageAlerts.KIND_ON_DEMAND, cycle);
        }
    }

    private static boolean post(Context context, int id, String title, String text) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return false;
        ensureChannel(manager);
        if (!manager.areNotificationsEnabled()
                || (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED)) {
            return false;
        }
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL_ID);
        if (channel != null && channel.getImportance() == NotificationManager.IMPORTANCE_NONE) {
            return false;
        }
        PendingIntent contentIntent = PendingIntent.getActivity(context, id,
                new Intent(context, MainActivity.class)
                        .putExtra(MainActivity.EXTRA_PROVIDER, UsageProvider.CURSOR.id)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShowWhen(true)
                .setDefaults(Notification.DEFAULT_ALL)
                .build();
        manager.notify(id, notification);
        return true;
    }

    private static void ensureChannel(NotificationManager manager) {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                "Cursor usage alerts", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(
                "Grok Bot, Grok Models, Other Models, included usage, and on-demand spend");
        channel.enableVibration(true);
        channel.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        manager.createNotificationChannel(channel);
    }
}
