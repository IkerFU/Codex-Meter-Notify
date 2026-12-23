package dev.bennett.codexmeter;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Cursor browser sign-in. Tokens are stored on-device. */
public final class OAuthService extends Service {
    public static final String ACTION_START = "dev.bennett.codexmeter.oauth.START";
    public static final String ACTION_CANCEL = "dev.bennett.codexmeter.oauth.CANCEL";
    public static final String ACTION_CANCEL_SILENT = "dev.bennett.codexmeter.oauth.CANCEL_SILENT";
    public static final String EXTRA_PROVIDER = "provider";
    public static final String EXTRA_REAUTHENTICATE = "reauthenticate";
    public static final String ACTION_DEVICE_CODE = "dev.bennett.codexmeter.oauth.DEVICE_CODE";
    public static final String EXTRA_USER_CODE = "user_code";
    public static final String EXTRA_VERIFY_URL = "verify_url";
    private static final String CHANNEL_ID = "oauth_sign_in";
    private static final int NOTIFICATION_ID = 7301;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile boolean cancelled;
    private volatile UsageProvider provider = UsageProvider.CURSOR;

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        DiagnosticLog.info(this, "auth", "oauth_service_command",
                "action", action == null ? "" : action);
        if (ACTION_CANCEL.equals(action) || ACTION_CANCEL_SILENT.equals(action)) {
            cancelFlow("Sign-in cancelled.", ACTION_CANCEL.equals(action));
            return START_NOT_STICKY;
        }
        boolean reauthenticate = intent != null
                && intent.getBooleanExtra(EXTRA_REAUTHENTICATE, false);
        if (!reauthenticate && SecureTokenStore.isSignedIn(this, UsageProvider.CURSOR)) {
            if (!running.get()) {
                AppPreferences.setOAuthPending(this, false, "");
                broadcastResult(true, "Already signed in.");
                finishService();
            }
            return START_NOT_STICKY;
        }
        if (running.compareAndSet(false, true)) {
            cancelled = false;
            provider = UsageProvider.CURSOR;
            ProviderPreferences.setPendingSignIn(this, provider);
            startForegroundCompat(buildNotification("Preparing secure sign-in…", null));
            executor.execute(this::runCursorFlow);
        } else {
            String url = AppPreferences.getOAuthUrl(this);
            if (!url.isEmpty()) broadcastReady(url);
        }
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    /**
     * Cursor's login page needs no callback: the browser approves a PKCE challenge and the app
     * polls for the tokens, so no local server is opened.
     */
    private void runCursorFlow() {
        long started = android.os.SystemClock.elapsedRealtime();
        final UsageProvider flowProvider = UsageProvider.CURSOR;
        boolean credentialsCommitted = false;
        try {
            CursorApi.LoginRequest login = CursorApi.newLoginRequest();
            String authUrl = login.loginUrl();
            AppPreferences.setOAuthPending(this, true, authUrl);
            updateNotification("Complete sign-in in your browser", authUrl);
            broadcastReady(authUrl);
            AuthTokens tokens = CursorUsageApi.pollForTokens(this, login, () -> cancelled);
            updateNotification("Securing your Cursor session…", null);
            SecureTokenStore.save(this, flowProvider, tokens);
            credentialsCommitted = true;
            AppPreferences.setOAuthPending(this, false, "");
            broadcastResult(true, "Signed in successfully.");
            updateNotification("Loading Cursor usage…", null);
            try {
                CursorUsageApi.refreshAndCache(this);
            } catch (Exception refreshError) {
                // refreshAndCache already recorded the error on the Cursor tab.
            }
            RefreshScheduler.schedulePeriodic(this);
            safeWidgetUpdate();
            broadcastUsageUpdated();
            DiagnosticLog.info(this, "auth", "oauth_flow_succeeded", "provider", flowProvider.id,
                    "duration_ms", android.os.SystemClock.elapsedRealtime() - started);
        } catch (Exception exception) {
            DiagnosticLog.error(this, "auth", "oauth_flow_failed", exception,
                    "provider", flowProvider.id,
                    "credentials_committed", credentialsCommitted,
                    "duration_ms", android.os.SystemClock.elapsedRealtime() - started);
            AppPreferences.setOAuthPending(this, false, "");
            if (credentialsCommitted) {
                ProviderPreferences.setLastError(this, flowProvider, cleanMessage(exception));
                broadcastResult(true, "Signed in. Usage can be refreshed from the app.");
                safeWidgetUpdate();
            } else if (!cancelled) {
                broadcastResult(false, cleanMessage(exception));
            }
        }
        finishService();
    }

    private void cancelFlow(String message, boolean broadcast) {
        cancelled = true;
        AppPreferences.setOAuthPending(this, false, "");
        if (broadcast) {
            broadcastResult(false, message);
        }
        finishService();
    }

    private void finishService() {
        running.set(false);
        try {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } catch (RuntimeException ignored) {
            // The service may not have reached foreground state if startup was interrupted.
        }
        stopSelf();
    }

    private void safeWidgetUpdate() {
        try {
            WidgetRenderer.updateAll(this);
        } catch (RuntimeException exception) {
            AppPreferences.setLastError(this, "Widget update: " + cleanMessage(exception));
        }
    }

    private void broadcastReady(String authUrl) {
        Intent intent = new Intent(AppConstants.ACTION_OAUTH_READY)
                .setPackage(getPackageName())
                .putExtra(EXTRA_PROVIDER, provider.id)
                .putExtra(AppConstants.EXTRA_AUTH_URL, authUrl);
        sendBroadcast(intent, AppConstants.INTERNAL_PERMISSION);
    }

    private void broadcastResult(boolean success, String message) {
        Intent intent = new Intent(AppConstants.ACTION_OAUTH_RESULT)
                .setPackage(getPackageName())
                .putExtra(EXTRA_PROVIDER, provider.id)
                .putExtra(AppConstants.EXTRA_SUCCESS, success)
                .putExtra(AppConstants.EXTRA_MESSAGE, message);
        sendBroadcast(intent, AppConstants.INTERNAL_PERMISSION);
    }

    private void broadcastUsageUpdated() {
        sendBroadcast(new Intent(AppConstants.ACTION_USAGE_UPDATED).setPackage(getPackageName()),
                AppConstants.INTERNAL_PERMISSION);
    }

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, getString(R.string.oauth_channel_name), NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(getString(R.string.oauth_channel_description));
        channel.setShowBadge(false);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.createNotificationChannel(channel);
    }

    private Notification buildNotification(String text, String authUrl) {
        Intent openIntent;
        if (authUrl == null || authUrl.isEmpty()) {
            openIntent = new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        } else {
            openIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(authUrl));
        }
        PendingIntent open = PendingIntent.getActivity(this, 7302, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent cancelIntent = new Intent(this, OAuthService.class).setAction(ACTION_CANCEL);
        PendingIntent cancel = PendingIntent.getService(this, 7303, cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_oui_notification)
                .setContentTitle("Codex Meter sign-in")
                .setContentText(text)
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_oui_close), "Cancel", cancel).build())
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .build();
    }

    private void updateNotification(String text, String authUrl) {
        startForegroundCompat(buildNotification(text, authUrl));
    }

    private void startForegroundCompat(Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private static String cleanMessage(Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.trim().isEmpty()) return "Sign-in could not be completed.";
        return message.length() > 240 ? message.substring(0, 240) : message;
    }

    private static String cleanMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.trim().isEmpty()) return exception.getClass().getSimpleName();
        return message.length() > 200 ? message.substring(0, 200) : message;
    }
}
