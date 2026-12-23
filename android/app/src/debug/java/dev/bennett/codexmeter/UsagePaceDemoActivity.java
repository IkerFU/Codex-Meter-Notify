package dev.bennett.codexmeter;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/** Debug-only entry point that opens the dashboard with deterministic Cursor usage. */
public final class UsagePaceDemoActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String design = getIntent().getStringExtra("design");
        if (design != null && !design.isEmpty()) {
            AppPreferences.setDesign(this, design);
        }
        String theme = getIntent().getStringExtra("theme");
        if (theme != null && !theme.isEmpty()) {
            AppPreferences.setAppTheme(this, theme);
        }
        String settingsPage = getIntent().getStringExtra("open_settings_page");
        if (settingsPage != null && !settingsPage.isEmpty()) {
            startActivity(new Intent(this, SettingsActivity.class)
                    .putExtra("settings_page", settingsPage)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
            return;
        }
        String screen = getIntent().getStringExtra("open_activity");
        if (screen != null && !screen.isEmpty()) {
            try {
                startActivity(new Intent(this, Class.forName("dev.bennett.codexmeter." + screen))
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ClassNotFoundException missing) {
                android.util.Log.w("UsagePaceDemo", "No screen " + screen);
            }
            finish();
            return;
        }
        try {
            long now = System.currentTimeMillis();
            long weeklyReset = now + TimeUnit.DAYS.toMillis(6);
            UsageSnapshot snapshot = new UsageSnapshot("pro", true, false, null,
                    new UsageWindow(42, TimeUnit.DAYS.toSeconds(7), 0L, weeklyReset / 1000L),
                    Arrays.asList(new UsageLimit("cursor_grok_bot", "Grok Bot", "", true, false,
                            new UsageWindow(18, TimeUnit.DAYS.toSeconds(7), 0L,
                                    weeklyReset / 1000L), null)),
                    null, -1, now);
            SecureTokenStore.save(this, UsageProvider.CURSOR, new AuthTokens(
                    "debug-demo-access", "debug-demo-refresh", "", Long.MAX_VALUE,
                    "debug-demo-account", "demo@codexmeter.local"));
            ProviderPreferences.saveSnapshot(this, UsageProvider.CURSOR, snapshot);
            AppPreferences.setRefreshOnLaunch(this, false);
            AppPreferences.completeOnboarding(this);
            UsagePacePreferences.setEnabled(this, true);
            UsagePacePreferences.setSensitivity(this, UsagePace.BALANCED);
            boolean livePreview = getIntent().getBooleanExtra("start_live_preview", false);
            if (livePreview && !NowBarManager.startPreview(this)) {
                throw new IllegalStateException("Could not start live notification preview");
            }
            startActivity(new Intent(this,
                    livePreview ? SettingsActivity.class : MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not seed usage pace demo", exception);
        } finally {
            finish();
        }
    }
}
