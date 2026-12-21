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
            maybeIncluded(context, snapshot);
            maybeGrokBot(context, snapshot);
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
                "Grok Bot, included usage, and on-demand spend alerts can appear on this phone.");
    }

    private static void maybeIncluded(Context context, UsageSnapshot snapshot) {
        UsageWindow window = CursorUsageAlerts.includedWindow(snapshot);
        if (window == null) return;
        int threshold = CursorAlertPreferences.includedThreshold(context);
        String cycle = CursorUsageAlerts.cycleKey(window);
        if (!CursorUsageAlerts.shouldAlert(CursorAlertPreferences.includedEnabled(context),
                CursorUsageAlerts.percentReached(window.usedPercent, threshold),
                cycle, CursorAlertPreferences.lastCycle(context, CursorUsageAlerts.KIND_INCLUDED))) {
            return;
        }
        String title = "Cursor usage at " + window.usedPercent + "%";
        String text = "Included Cursor usage reached " + window.usedPercent
                + "% (alert at " + threshold + "%).";
        if (post(context, NOTIFICATION_INCLUDED, title, text)) {
            CursorAlertPreferences.setLastCycle(context, CursorUsageAlerts.KIND_INCLUDED, cycle);
        }
    }

    private static void maybeGrokBot(Context context, UsageSnapshot snapshot) {
        UsageWindow window = CursorUsageAlerts.grokBotWindow(snapshot);
        if (window == null) return;
        int threshold = CursorAlertPreferences.grokThreshold(context);
        String cycle = CursorUsageAlerts.cycleKey(window);
        if (!CursorUsageAlerts.shouldAlert(CursorAlertPreferences.grokEnabled(context),
                CursorUsageAlerts.percentReached(window.usedPercent, threshold),
                cycle, CursorAlertPreferences.lastCycle(context, CursorUsageAlerts.KIND_GROK_BOT))) {
            return;
        }
        String title = "Grok Bot usage at " + window.usedPercent + "%";
        String text = "Grok Bot weekly usage reached " + window.usedPercent
                + "% (alert at " + threshold + "%).";
        if (post(context, NOTIFICATION_GROK_BOT, title, text)) {
            CursorAlertPreferences.setLastCycle(context, CursorUsageAlerts.KIND_GROK_BOT, cycle);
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
        String spent = CursorUsageParser.dollars(usedCents);
        String title = "Cursor on-demand spend";
        String text = "On-demand spend of " + spent + " was detected on this Cursor billing cycle.";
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
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShowWhen(true)
                .build();
        manager.notify(id, notification);
        return true;
    }

    private static void ensureChannel(NotificationManager manager) {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                "Cursor usage alerts", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Cursor included usage, Grok Bot weekly usage, and on-demand spend");
        channel.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        manager.createNotificationChannel(channel);
    }
}
