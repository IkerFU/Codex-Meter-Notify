package dev.bennett.codexmeter;

import android.content.Intent;
import dev.bennett.codexmeter.glass.GlassModel;
import dev.bennett.codexmeter.glass.GlassModel.Card;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Liquid Glass dashboard's content: the same cards, in the same order and with the same rules
 * as {@link MainActivity}'s One UI dashboard, as data for {@link dev.bennett.codexmeter.glass.CodexGlass}.
 */
final class GlassCards {
    private GlassCards() {}

    static GlassModel.Dashboard build(MainActivity activity, UsageProvider provider) {
        GlassModel.Dashboard d = new GlassModel.Dashboard();
        d.title = provider.displayName;
        GitHubRelease update = UpdatePreferences.availableUpdate(activity);
        if (update != null) {
            d.cards.add(update(activity, update));
        }
        boolean signedIn = SecureTokenStore.isSignedIn(activity, provider);
        if (!signedIn) {
            d.cards.add(signIn(activity, provider));
            return d;
        }
        UsageSnapshot snapshot = ProviderPreferences.loadSnapshot(activity, UsageProvider.CURSOR);
        long now = System.currentTimeMillis();
        if (snapshot != null) {
            d.subtitle = UsageFormat.updated(snapshot.fetchedAtMillis, now);
        }
        String error = ProviderPreferences.getLastError(activity, UsageProvider.CURSOR);
        if (error != null && !error.isEmpty()) {
            Card e = new Card(Card.Kind.ERROR);
            e.title = error;
            d.cards.add(e);
        }
        other(activity, UsageProvider.CURSOR, snapshot, now, d.cards);
        return d;
    }

    private static void other(MainActivity a, UsageProvider target, UsageSnapshot snapshot, long now,
            List<Card> out) {
        boolean anyUsage = false;
        if (snapshot != null) {
            Map<String, UsageLimit> limitsByKey = new LinkedHashMap<>();
            for (UsageLimit limit : snapshot.additionalLimits) {
                limitsByKey.put(DashboardSections.limitKey(limit), limit);
            }
            List<String> available = new ArrayList<>();
            List<String> sections = new ArrayList<>(DashboardSections.providerSections(snapshot, null));
            for (String key : sections) {
                if (DashboardSections.USAGE_HISTORY.equals(key)
                        && (snapshot.fetchedAtMillis <= 0L || (snapshot.fiveHour == null
                                && snapshot.weekly == null && snapshot.monthly == null))) {
                    continue;
                }
                if (ProviderPreferences.isDashboardSectionVisible(a, target, key)) {
                    available.add(key);
                }
            }
            anyUsage = snapshot.fiveHour != null || snapshot.weekly != null
                    || snapshot.monthly != null || !snapshot.additionalLimits.isEmpty()
                    || (snapshot.usageCredits != null && snapshot.usageCredits.shouldDisplay());
            for (String key : DashboardSections.resolveOrder(
                    ProviderPreferences.getDashboardOrder(a, target), available)) {
                if (DashboardSections.FIVE_HOUR.equals(key)) {
                    out.add(meter(a, target, MainActivity.cadenceLabel(snapshot.fiveHour), null,
                            snapshot, snapshot.fiveHour, now));
                } else if (DashboardSections.WEEKLY.equals(key)) {
                    out.add(meter(a, target, target == UsageProvider.CURSOR
                            ? "Included usage" : "Weekly", null, snapshot, snapshot.weekly, now));
                } else if (DashboardSections.MONTHLY.equals(key)) {
                    out.add(meter(a, target, target == UsageProvider.CURSOR
                            ? "Included usage" : "Monthly", null, snapshot, snapshot.monthly, now));
                } else if (DashboardSections.USAGE_HISTORY.equals(key)) {
                    out.add(history(a, target, snapshot));
                } else {
                    UsageLimit limit = limitsByKey.get(key);
                    if (limit == null) {
                        continue;
                    }
                    boolean cadence = target != UsageProvider.CURSOR;
                    if (limit.primary != null) {
                        out.add(meter(a, target, cadence ? MainActivity.limitTitle(limit) + " · "
                                + MainActivity.cadenceLabel(limit.primary)
                                : CursorSpendText.cardTitle(limit),
                                limit, snapshot, limit.primary, now));
                    }
                    if (limit.secondary != null) {
                        out.add(meter(a, target, cadence ? MainActivity.limitTitle(limit) + " · "
                                + MainActivity.cadenceLabel(limit.secondary)
                                : CursorSpendText.cardTitle(limit),
                                limit, snapshot, limit.secondary, now));
                    }
                }
            }
        }
        if (!anyUsage) {
            Card empty = new Card(Card.Kind.MESSAGE);
            empty.title = "Refresh to load your " + target.displayName + " usage.";
            out.add(empty);
        }
        if (snapshot != null && snapshot.usageCredits != null && snapshot.usageCredits.shouldDisplay()) {
            UsageCredits credits = snapshot.usageCredits;
            out.add(credits(credits.unlimited ? "Unlimited" : credits.balance,
                    "Credit balance on your " + target.vendorName + " account", "Balance"));
        }
    }

    private static Card meter(MainActivity a, UsageProvider provider, String label,
            UsageLimit limit, UsageSnapshot snapshot, UsageWindow window, long now) {
        Card c = new Card(Card.Kind.METER);
        String reset = CursorSpendText.resetCountdown(window, snapshot.fetchedAtMillis, now);
        String detail = reset.isEmpty() ? null : CursorSpendText.singleReset(reset);
        long resetAt = window.effectiveResetAtMillis(snapshot.fetchedAtMillis);
        if (window.showsResetCountdown() && resetAt > 0L && resetAt <= now) {
            window = new UsageWindow(0, window.windowSeconds, 0L, 0L);
            detail = "Reset passed · refresh to update";
        }
        String mode = AppPreferences.getUsageDisplayMode(a);
        int percent = UsageDisplay.percent(window, mode);
        c.title = CursorSpendText.title(label);
        if (c.title == null || c.title.isEmpty()) {
            c.title = CursorSpendText.cardTitle(limit);
        }
        String spend = CursorSpendText.amountLine(label,
                limit == null ? "" : limit.meteredFeature, EurRateStore.cached(a));
        if (spend.isEmpty() && CursorSpendText.isOnDemand(limit)) {
            spend = CursorSpendText.amountLine(limit, EurRateStore.cached(a));
        }
        c.summary = spend.isEmpty() ? null : spend;
        c.value = percent + "% " + UsageDisplay.suffix(mode);
        c.remaining = percent / 100.0;
        boolean daily = window.windowSeconds >= 86_400L;
        c.icon = daily ? "calendar" : "clock";
        c.color = CursorSpendText.displayColor(percent, mode, Ui.isDark(a));
        c.detail = detail;
        UsagePace.Assessment pace = UsagePacePreferences.assess(a, provider, snapshot, window, now);
        String estimate = UsageFormat.estimatedRemaining(pace);
        c.fast = pace != null && pace.accelerated;
        String left = estimate.replace("Est. ", "");
        if (!spend.isEmpty()) {
            c.paceLabel = null;
            c.pace = null;
        } else if (c.fast) {
            c.paceLabel = "Running out early";
            c.pace = left.isEmpty() ? null : left + " left";
            if (c.pace == null) {
                c.summary = c.paceLabel + ".";
                c.paceLabel = null;
            }
        } else if (!left.isEmpty()) {
            c.paceLabel = "At this pace it lasts";
            c.pace = left;
        }
        return c;
    }

    private static Card spendControl(MainActivity a, UsageSnapshot snapshot, long now) {
        SpendControl control = snapshot.spendControl;
        Card c = new Card(Card.Kind.METER);
        c.title = "Monthly credit limit";
        int remaining = control.effectiveRemainingPercent();
        String mode = AppPreferences.getUsageDisplayMode(a);
        int shown = remaining < 0 ? remaining
                : (UsageDisplay.remainingMode(mode) ? remaining : Math.max(0, 100 - remaining));
        c.remaining = Math.max(0, shown) / 100.0;
        c.value = shown >= 0 ? shown + "% " + UsageDisplay.suffix(mode)
                : UsageFormat.spendControlUsage(a, control);
        c.icon = "creditcard";
        c.color = shown < 0 ? "#34c759" : CursorSpendText.displayColor(shown, mode, Ui.isDark(a));
        String footer = control.sourceLabel();
        if (control.showsResetCountdown()) {
            footer += " · " + UsageFormat.resetAt(a, control.effectiveResetAtMillis(snapshot.fetchedAtMillis),
                    WidgetOptions.RESET_BOTH, now);
        }
        c.detail = UsageFormat.spendControlPercentUsed(control);
        if (c.detail.isEmpty()) {
            c.detail = null;
        }
        c.summary = UsageFormat.spendControlRemaining(a, control) + "\n" + footer;
        c.fast = control.reached;
        return c;
    }

    private static Card credits(String value, String summary, String title) {
        Card c = new Card(Card.Kind.BALANCE);
        c.title = title;
        c.value = value;
        c.summary = summary;
        c.icon = "creditcard";
        c.color = "#34c759";
        return c;
    }

    /** The current window's samples as bars: how much of the window was used over time. */
    private static Card history(MainActivity a, UsageProvider target, UsageSnapshot snapshot) {
        Card c = new Card(Card.Kind.HISTORY);
        c.title = "Usage history";
        String kind = snapshot.weekly != null ? UsageHistory.WEEKLY
                : snapshot.fiveHour != null ? UsageHistory.FIVE_HOUR : UsageHistory.MONTHLY;
        String label = UsageHistory.WEEKLY.equals(kind) ? "weekly"
                : UsageHistory.FIVE_HOUR.equals(kind) ? "5-hour" : "monthly";
        List<UsageSample> samples = ProviderPreferences.loadUsageHistory(a, target, kind)
                .currentWindowSamples();
        int n = Math.min(24, samples.size());
        double[] bars = new double[Math.max(1, n)];
        for (int i = 0; i < n; i++) {
            int index = samples.size() <= 24 ? i : (int) Math.round(i * (samples.size() - 1) / 23.0);
            bars[i] = Math.max(0.02, Math.min(1, samples.get(index).usedPercent / 100.0));
        }
        c.bars = bars;
        c.startLabel = n > 0 ? "Window start" : "";
        c.endLabel = n > 0 ? "Now" : "";
        c.value = label.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + label.substring(1);
        c.color = "#007aff";
        GlassApp glass = GlassApp.of(a);
        if (glass != null) {
            c.onPress = () -> glass.openPage(GlassScreens.PREFIX + "history:" + target.id, null);
        }
        c.summary = n > 0
                ? "How much of the " + label + " window was used, from its start until now."
                : "Charts appear once " + target.vendorName + " has reported a few refreshes.";
        return c;
    }

    private static Card update(MainActivity a, GitHubRelease release) {
        boolean returnToStable = UpdateChannel.isReturnToStable(release,
                UpdatePreferences.installedVersion(a));
        Card c = new Card(Card.Kind.UPDATE);
        c.title = returnToStable ? "Return to Codex Meter " + release.version
                : "Codex Meter " + release.version + " is ready";
        c.summary = returnToStable
                ? "You are back on the stable channel. The stable APK installs in place over this alpha build after checksum verification."
                : release.prerelease
                        ? "A signed alpha release is available. The APK will be checksum-verified before Android asks you to approve installation."
                        : "A signed GitHub release is available. The APK will be checksum-verified before Android asks you to approve installation.";
        c.button = "Review update";
        c.onPress = () -> a.startActivity(new Intent(a, UpdateActivity.class)
                .putExtra(UpdateActivity.EXTRA_VERSION, release.version));
        return c;
    }

    private static Card signIn(MainActivity a, UsageProvider target) {
        Card c = new Card(Card.Kind.SIGN_IN);
        c.title = target.displayName;
        c.icon = "provider_" + target.id;
        c.color = "#1c1c1e";
        c.summary = "See your Cursor usage and when it refreshes, plus Grok Bot weekly usage "
                + "and any extra spend on top of your plan. Sign in with the Cursor account you "
                + "use in Cursor. Your tokens stay encrypted on this device.";
        c.button = ProviderPreferences.isSignInPending(a, target) ? "Continue sign-in"
                : target.signInLabel();
        c.onPress = () -> a.startOrContinueSignIn(target);
        return c;
    }
}
