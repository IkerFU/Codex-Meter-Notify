package dev.bennett.codexmeter;

import java.util.ArrayList;
import java.util.List;

/** The three Cursor / Grok Build meters shown on the large home-screen widget. */
public final class CursorWidgetMeters {
    public static final String GROK_BOT = "cursor_grok_bot";
    public static final String GROK_MODELS = "cursor_auto";
    public static final String OTHER_MODELS = "cursor_api";

    private CursorWidgetMeters() {
    }

    public static String grokBotKey() {
        return "limit:" + GROK_BOT + ":primary";
    }

    public static String grokModelsKey() {
        return "limit:" + GROK_MODELS + ":primary";
    }

    public static String otherModelsKey() {
        return "limit:" + OTHER_MODELS + ":primary";
    }

    public static List<String> defaultVisible() {
        List<String> keys = new ArrayList<>();
        keys.add(grokBotKey());
        keys.add(grokModelsKey());
        keys.add(otherModelsKey());
        return keys;
    }

    public static UsageLimit find(UsageSnapshot snapshot, String id) {
        if (snapshot == null || id == null) return null;
        for (UsageLimit limit : snapshot.additionalLimits) {
            if (limit != null && id.equals(limit.id)) return limit;
        }
        return null;
    }

    public static int usedPercent(UsageSnapshot snapshot, String id) {
        UsageLimit limit = find(snapshot, id);
        return limit == null || limit.primary == null ? -1 : limit.primary.usedPercent;
    }
}
