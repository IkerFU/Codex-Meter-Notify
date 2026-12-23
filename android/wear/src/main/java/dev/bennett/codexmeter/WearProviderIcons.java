package dev.bennett.codexmeter;

/** Cursor mark on the watch. */
final class WearProviderIcons {
    private WearProviderIcons() {
    }

    /** The mark for {@code providerId}, or the app's own glyph for an id this build lacks. */
    static int forId(String providerId) {
        if ("cursor".equals(providerId)) {
            return R.drawable.ic_provider_cursor;
        }
        return R.drawable.ic_notification;
    }
}
