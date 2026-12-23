package dev.bennett.codexmeter;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import dev.bennett.codexmeter.glass.GlassModel;
import dev.oneuiproject.oneui.widget.RoundedLinearLayout;

/**
 * Cursor browser sign-in. The flow runs in {@link OAuthService} so it survives leaving the app.
 */
public final class SignInActivity extends AppCompatActivity implements GlassApp.Host {
    private GlassApp glass;

    @Override
    public GlassApp glass() {
        return glass;
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(DesignChrome.wrap(base));
    }

    public static final String EXTRA_PROVIDER = "provider";

    private final UsageProvider provider = UsageProvider.CURSOR;
    private LinearLayout content;
    private boolean dark;
    private boolean receiverRegistered;
    private boolean serviceStarted;
    private String status = "";
    private boolean statusIsError;
    private String lastOpenedUrl = "";

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent == null ? null : intent.getAction();
            if (AppConstants.ACTION_OAUTH_READY.equals(action)) {
                String url = intent.getStringExtra(AppConstants.EXTRA_AUTH_URL);
                if (url != null && !url.isEmpty()) {
                    status = "Finish signing in in your browser, then come back here.";
                    statusIsError = false;
                    render();
                    openUrl(url, true);
                }
            } else if (AppConstants.ACTION_OAUTH_RESULT.equals(action)) {
                boolean success = intent.getBooleanExtra(AppConstants.EXTRA_SUCCESS, false)
                        || SecureTokenStore.isSignedIn(SignInActivity.this, provider);
                serviceStarted = false;
                if (success) {
                    finishConnected();
                } else {
                    String message = intent.getStringExtra(AppConstants.EXTRA_MESSAGE);
                    showError(message == null || message.isEmpty()
                            ? "Sign-in did not complete. Try again." : message);
                }
            }
        }
    };

    public static void start(Activity from, UsageProvider provider) {
        Ui.startSecondaryActivity(from, new Intent(from, SignInActivity.class)
                .putExtra(EXTRA_PROVIDER, UsageProvider.CURSOR.id));
    }

    public static Intent intent(Context context, UsageProvider provider) {
        return new Intent(context, SignInActivity.class)
                .putExtra(EXTRA_PROVIDER, UsageProvider.CURSOR.id);
    }

    @Override
    protected void onCreate(Bundle state) {
        Ui.applySelectedTheme(this);
        super.onCreate(state);
        this.dark = Ui.isDark(this);
        if (AppPreferences.isLiquidGlassDesign(this)) {
            glass = new GlassApp(this, super::dispatchTouchEvent,
                    GlassScreens.PREFIX + "signin:" + provider.id);
        } else {
            this.content = Ui.installPage(this, provider.displayName, true).content;
            findViewById(R.id.dashboard_refresh).setEnabled(false);
        }
        if (ProviderPreferences.isSignInPending(this, provider)) {
            serviceStarted = true;
            status = "Resuming sign-in…";
        }
        if (glass != null) {
            glass.start(state);
        }
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (glass != null) {
            glass.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (glass != null) {
            glass.onPause();
        }
        super.onPause();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        if (glass != null) {
            glass.onConfigurationChanged(config);
        }
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        return glass != null ? glass.dispatchTouchEvent(ev) : super.dispatchTouchEvent(ev);
    }

    @Override
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter();
        filter.addAction(AppConstants.ACTION_OAUTH_READY);
        filter.addAction(AppConstants.ACTION_OAUTH_RESULT);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(receiver, filter, AppConstants.INTERNAL_PERMISSION, null,
                        Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(receiver, filter, AppConstants.INTERNAL_PERMISSION, null);
            }
            receiverRegistered = true;
        } catch (RuntimeException exception) {
            receiverRegistered = false;
        }
        if (SecureTokenStore.isSignedIn(this, provider)) {
            finishConnected();
            return;
        }
        if (serviceStarted) {
            startService(true);
        }
    }

    @Override
    protected void onStop() {
        if (receiverRegistered) {
            try {
                unregisterReceiver(receiver);
            } catch (RuntimeException ignored) {
            }
            receiverRegistered = false;
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (glass != null) {
            glass.onDestroy();
        }
        super.onDestroy();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void render() {
        if (glass != null) {
            glass.changed();
            return;
        }
        content.removeAllViews();
        addHero();
        addStatus();
        Button signIn = primary(serviceStarted ? "Continue in browser" : provider.signInLabel());
        signIn.setOnClickListener(view -> {
            if (serviceStarted && !lastOpenedUrl.isEmpty()) {
                openUrl(lastOpenedUrl, false);
            } else {
                startService(false);
            }
        });
        if (serviceStarted) {
            Button cancel = secondary("Cancel");
            cancel.setOnClickListener(view -> cancelService());
        }
        addPrivacy();
    }

    private void addHero() {
        RoundedLinearLayout hero = Ui.seslCard(this, dark);
        LinearLayout top = Ui.horizontal(this, Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_provider_cursor);
        icon.setColorFilter(Ui.mainText(dark));
        int pad = Ui.dp(this, 12);
        icon.setPadding(pad, pad, pad, pad);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        int accent = Ui.accent(this, dark);
        circle.setColor(Color.argb(dark ? 45 : 24, Color.red(accent), Color.green(accent),
                Color.blue(accent)));
        icon.setBackground(circle);
        top.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 54)));
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.text(this, "Connect " + provider.displayName, 22.0f,
                Ui.mainText(dark));
        title.setTypeface(Ui.mediumTypeface(this));
        labels.addView(title);
        labels.addView(Ui.text(this, ProviderCatalog.get(provider).meters, 14.0f,
                Ui.secondaryText(dark)));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        labelParams.setMargins(Ui.dp(this, 16), 0, 0, 0);
        top.addView(labels, labelParams);
        hero.addView(top);
        TextView body = Ui.text(this, "Sign in with the Cursor account you use in Cursor. "
                        + "The browser handles your password; Codex Meter never sees it.",
                15.0f, Ui.secondaryText(dark));
        body.setLineSpacing(0.0f, 1.15f);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(-1, -2);
        bodyParams.setMargins(0, Ui.dp(this, 14), 0, Ui.dp(this, 2));
        hero.addView(body, bodyParams);
        content.addView(hero);
    }

    private void addPrivacy() {
        Ui.addSpacer(content, 24);
        TextView note = Ui.text(this, "Sign-in details are encrypted with Android Keystore and "
                        + "only sent to Cursor. No Codex Meter server is involved.",
                12.0f, Ui.secondaryText(dark));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 12));
        content.addView(note, params);
    }

    private void addStatus() {
        if (status.isEmpty()) return;
        Ui.addSpacer(content, 16);
        TextView text = Ui.text(this, status, 14.0f,
                statusIsError ? Ui.danger(dark) : Ui.secondaryText(dark));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        content.addView(text, params);
    }

    private Button primary(String label) {
        Button button = Ui.nativePrimaryButton(this, label);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, Ui.dp(this, 60));
        params.setMargins(0, Ui.dp(this, 18), 0, 0);
        content.addView(button, params);
        return button;
    }

    private Button secondary(String label) {
        Button button = Ui.button(this, label, false, dark);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, Ui.dp(this, 54));
        params.setMargins(0, Ui.dp(this, 12), 0, 0);
        content.addView(button, params);
        return button;
    }

    GlassModel.Page glassPage() {
        GlassModel.Page page = new GlassModel.Page(GlassScreens.PREFIX + "signin:" + provider.id,
                provider.displayName);
        GlassModel.Section hero = GlassScreens.section(null);
        GlassModel.Row head = GlassScreens.row(GlassModel.Row.Kind.INFO, "hero",
                "Connect " + provider.displayName, ProviderCatalog.get(provider).meters);
        head.icon = "provider_" + provider.id;
        head.plainIcon = true;
        hero.rows.add(head);
        hero.rows.add(GlassScreens.text("how", "Sign in with the Cursor account you use in Cursor. "
                + "The browser handles your password; Codex Meter never sees it."));
        page.sections.add(hero);
        GlassModel.Section section = GlassScreens.section(null);
        if (!status.isEmpty()) {
            section.footer = statusIsError ? "Couldn’t connect. " + status : status;
        }
        GlassModel.Row signIn = GlassScreens.row(GlassModel.Row.Kind.BUTTON, "signin",
                serviceStarted ? "Continue in browser" : provider.signInLabel(), null);
        signIn.onPress = () -> {
            if (serviceStarted && !lastOpenedUrl.isEmpty()) {
                openUrl(lastOpenedUrl, false);
            } else {
                startService(false);
            }
        };
        section.rows.add(signIn);
        if (serviceStarted) {
            GlassModel.Row cancel = GlassScreens.row(GlassModel.Row.Kind.ACTION, "cancel",
                    "Cancel", null);
            cancel.onPress = this::cancelService;
            section.rows.add(cancel);
        }
        page.sections.add(section);
        GlassModel.Section privacy = GlassScreens.section(null);
        privacy.footer = "Sign-in details are encrypted with Android Keystore and only sent to "
                + "Cursor. No Codex Meter server is involved.";
        page.sections.add(privacy);
        return page;
    }

    private void startService(boolean resume) {
        try {
            startForegroundService(new Intent(this, OAuthService.class)
                    .setAction(OAuthService.ACTION_START)
                    .putExtra(OAuthService.EXTRA_PROVIDER, provider.id));
            serviceStarted = true;
            if (!resume) {
                status = "Opening Cursor sign-in…";
                statusIsError = false;
            }
            DiagnosticLog.info(this, "user", "sign_in_requested", "provider", provider.id);
        } catch (RuntimeException exception) {
            serviceStarted = false;
            showError("Could not start sign-in: " + exception.getClass().getSimpleName());
            return;
        }
        render();
    }

    private void cancelService() {
        try {
            startService(new Intent(this, OAuthService.class)
                    .setAction(OAuthService.ACTION_CANCEL_SILENT));
        } catch (RuntimeException ignored) {
        }
        AppPreferences.setOAuthPending(this, false, "");
        serviceStarted = false;
        lastOpenedUrl = "";
        status = "";
        render();
    }

    private void finishConnected() {
        ProviderPreferences.setEnabled(this, provider, true);
        AppPreferences.setOAuthPending(this, false, "");
        Toast.makeText(this, provider.displayName + " connected.", Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    private void showError(String message) {
        status = message;
        statusIsError = true;
        render();
    }

    private void openUrl(String url, boolean fromService) {
        if (url == null || url.isEmpty()) return;
        if (fromService && url.equals(lastOpenedUrl) && !hasWindowFocus()) return;
        lastOpenedUrl = url;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (RuntimeException exception) {
            showError("No browser is available to finish signing in.");
        }
    }
}
