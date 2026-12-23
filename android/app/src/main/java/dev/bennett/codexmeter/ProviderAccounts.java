package dev.bennett.codexmeter;

import android.content.Context;

/** Cursor account details and sign-out. */
public final class ProviderAccounts {
    private ProviderAccounts() {
    }

    public static boolean isSignedIn(Context context, UsageProvider provider) {
        return SecureTokenStore.isSignedIn(context, provider);
    }

    public static String email(Context context, UsageProvider provider) {
        String saved = ProviderPreferences.getEmail(context, provider);
        if (!saved.isEmpty()) return saved;
        AuthTokens tokens = SecureTokenStore.load(context, provider);
        return tokens == null ? "" : tokens.email;
    }

    public static String plan(Context context, UsageProvider provider) {
        UsageSnapshot snapshot = ProviderPreferences.loadSnapshot(context, provider);
        if (snapshot == null || snapshot.planType == null) return "";
        return snapshot.planType;
    }

    public static String summary(Context context, UsageProvider provider) {
        if (!isSignedIn(context, provider)) {
            return ProviderPreferences.isSignInPending(context, provider)
                    ? "Sign-in in progress" : "Not signed in";
        }
        String email = email(context, provider);
        String plan = plan(context, provider);
        String who = email.isEmpty() ? "Signed in" : email;
        return plan.isEmpty() ? who : who + " · " + plan;
    }

    static String identifier(Context context, UsageProvider provider) {
        return "Signed in";
    }

    public static String connectedSummary(Context context) {
        return isSignedIn(context, UsageProvider.CURSOR) ? "Cursor" : "None connected";
    }

    public static void signOut(Context context, UsageProvider provider) {
        Context app = context.getApplicationContext();
        DiagnosticLog.info(app, "user", "sign_out_confirmed", "provider", provider.id);
        SecureTokenStore.clear(app, provider);
        ProviderPreferences.clearProvider(app, provider);
        AppPreferences.setOAuthPending(app, false, "");
        RefreshScheduler.schedulePeriodic(app);
        WidgetRenderer.updateAll(app);
    }
}
