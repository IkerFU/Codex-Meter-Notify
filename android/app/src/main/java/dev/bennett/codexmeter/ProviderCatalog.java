package dev.bennett.codexmeter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Sign-in copy for Cursor. Pure Java so the self-tests can check it.
 */
public final class ProviderCatalog {
    /** How a provider's account gets connected on a phone. */
    public enum SignIn {
        BROWSER,
        LOOPBACK,
        DEVICE_CODE,
        CODE_PASTE,
        API_KEY
    }

    /** One provider's catalog entry. */
    public static final class Entry {
        public final UsageProvider provider;
        public final SignIn signIn;
        public final String meters;
        public final String signInSummary;
        public final String keyUrl;
        public final boolean acceptsApiKey;
        public final boolean inferred;

        Entry(UsageProvider provider, SignIn signIn, String meters, String signInSummary,
                String keyUrl, boolean acceptsApiKey, boolean inferred) {
            this.provider = provider;
            this.signIn = signIn;
            this.meters = meters;
            this.signInSummary = signInSummary;
            this.keyUrl = keyUrl == null ? "" : keyUrl;
            this.acceptsApiKey = acceptsApiKey;
            this.inferred = inferred;
        }

        public String pickerSummary() {
            return meters + " · " + signInSummary;
        }

        public boolean usesSignInScreen() {
            return signIn != SignIn.BROWSER;
        }
    }

    private static final Entry CURSOR = new Entry(UsageProvider.CURSOR, SignIn.BROWSER,
            "Included usage, Grok Bot weekly usage, and extra spend", "Cursor sign-in", "",
            false, false);

    private ProviderCatalog() {
    }

    public static Entry get(UsageProvider provider) {
        return CURSOR;
    }

    public static List<UsageProvider> recommendedOrder() {
        List<UsageProvider> order = new ArrayList<>();
        order.add(UsageProvider.CURSOR);
        return order;
    }

    public static List<UsageProvider> pickerProviders(Collection<UsageProvider> connected,
            String query) {
        List<UsageProvider> result = new ArrayList<>();
        if (connected != null && connected.contains(UsageProvider.CURSOR)) {
            return result;
        }
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty() || matches(UsageProvider.CURSOR, needle)) {
            result.add(UsageProvider.CURSOR);
        }
        return result;
    }

    static boolean matches(UsageProvider provider, String needle) {
        Entry entry = get(provider);
        String haystack = (provider.displayName + " " + provider.accountName + " "
                + provider.vendorName + " " + entry.meters + " " + entry.signInSummary)
                .toLowerCase(Locale.ROOT);
        return haystack.contains(needle);
    }
}
