package dev.bennett.codexmeter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * This app tracks Cursor / Grok Build (including Grok Bot weekly usage).
 */
public enum UsageProvider {
    CURSOR("cursor", "Cursor", "Cursor", "Cursor");

    public static final UsageProvider DEFAULT = CURSOR;

    /** Stable id used in preferences and intents. Never rename an existing id. */
    public final String id;
    /** Tab label and dashboard name. */
    public final String displayName;
    /** The account the user signs in with. */
    public final String accountName;
    /** The company that reports the usage data, used in empty-state copy. */
    public final String vendorName;

    UsageProvider(String id, String displayName, String accountName, String vendorName) {
        this.id = id;
        this.displayName = displayName;
        this.accountName = accountName;
        this.vendorName = vendorName;
    }

    /** Usage cards this provider usually reports, listed in Edit dashboard before any data. */
    public List<String> usualDashboardSections() {
        List<String> sections = new ArrayList<>();
        sections.add(DashboardSections.WEEKLY);
        return sections;
    }

    /** Resolves a saved id, falling back to {@link #DEFAULT} for unknown or missing values. */
    public static UsageProvider fromId(String id) {
        if (id != null) {
            String normalized = id.trim().toLowerCase(Locale.ROOT);
            if (CURSOR.id.equals(normalized)) {
                return CURSOR;
            }
        }
        return DEFAULT;
    }

    /**
     * Providers whose tabs are on. Unknown ids are skipped; when nothing valid is saved the
     * result is {@code fallback}.
     */
    public static List<UsageProvider> enabledFromIds(Collection<String> ids,
            List<UsageProvider> fallback) {
        List<UsageProvider> enabled = new ArrayList<>();
        if (ids != null) {
            for (String id : ids) {
                if (id != null && CURSOR.id.equals(id.trim().toLowerCase(Locale.ROOT))) {
                    enabled.add(CURSOR);
                    break;
                }
            }
        }
        return enabled.isEmpty() ? new ArrayList<>(fallback) : enabled;
    }

    /** Tabs for an install that never chose its providers. */
    public static List<UsageProvider> migrationDefault(Collection<UsageProvider> signedIn) {
        List<UsageProvider> result = new ArrayList<>();
        result.add(CURSOR);
        return result;
    }

    /** Cursor is the only tab; saved order is ignored. */
    public static List<UsageProvider> orderFromIds(Collection<String> ids) {
        List<UsageProvider> order = new ArrayList<>();
        order.add(CURSOR);
        return order;
    }

    /** The providers in {@code enabled}, arranged in {@code order}. */
    public static List<UsageProvider> inOrder(List<UsageProvider> enabled,
            List<UsageProvider> order) {
        List<UsageProvider> result = new ArrayList<>();
        if (enabled != null && enabled.contains(CURSOR)) {
            result.add(CURSOR);
        }
        return result;
    }

    /** {@code enabled} with Cursor switched on or off; the last tab can't be turned off. */
    public static List<UsageProvider> withEnabled(List<UsageProvider> enabled,
            UsageProvider provider, boolean on) {
        List<UsageProvider> result = new ArrayList<>();
        result.add(CURSOR);
        return result;
    }

    /** The selected tab if it is still on, otherwise Cursor. */
    public static UsageProvider visibleSelection(UsageProvider selected,
            List<UsageProvider> enabled) {
        return CURSOR;
    }

    public String signInLabel() {
        return "Sign in with " + accountName;
    }
}
