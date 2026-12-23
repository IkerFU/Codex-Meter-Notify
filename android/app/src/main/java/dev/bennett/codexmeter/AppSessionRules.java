package dev.bennett.codexmeter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which apps show the live monitor while they are open, and what to do when the app in front
 * changes. Pure Java so the self-tests can check it; {@link AppSessionService} feeds it.
 */
public final class AppSessionRules {
    /** An official app that is matched to Cursor out of the box. */
    public static final class KnownApp {
        public final String packageName;
        public final String label;
        public final UsageProvider provider;

        KnownApp(String packageName, String label, UsageProvider provider) {
            this.packageName = packageName;
            this.label = label;
            this.provider = provider;
        }
    }

    public enum Action {
        NONE,
        STAY,
        ENTER,
        LEAVE
    }

    public static final class Decision {
        public final Action action;
        public final UsageProvider provider;

        Decision(Action action, UsageProvider provider) {
            this.action = action;
            this.provider = provider;
        }
    }

    private static final KnownApp[] KNOWN = {
            new KnownApp("com.cursor", "Cursor", UsageProvider.CURSOR),
    };

    private AppSessionRules() {
    }

    public static List<KnownApp> knownApps(UsageProvider provider) {
        List<KnownApp> apps = new ArrayList<>();
        for (KnownApp app : KNOWN) {
            if (app.provider == provider) apps.add(app);
        }
        return apps;
    }

    public static KnownApp known(String packageName) {
        if (packageName == null) return null;
        for (KnownApp app : KNOWN) {
            if (app.packageName.equals(packageName)) return app;
        }
        return null;
    }

    public static Map<String, UsageProvider> resolve(Map<String, String> added,
            Collection<String> off) {
        Map<String, UsageProvider> mapping = new LinkedHashMap<>();
        for (KnownApp app : KNOWN) mapping.put(app.packageName, app.provider);
        if (added != null) {
            for (Map.Entry<String, String> entry : added.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isEmpty()) continue;
                mapping.put(entry.getKey(), UsageProvider.fromId(entry.getValue()));
            }
        }
        if (off != null) {
            for (String packageName : off) mapping.remove(packageName);
        }
        return Collections.unmodifiableMap(mapping);
    }

    public static Decision decide(String packageName, boolean isAppWindow,
            Map<String, UsageProvider> mapping, String currentPackage) {
        if (packageName == null) return new Decision(Action.NONE, null);
        UsageProvider provider = mapping == null ? null : mapping.get(packageName);
        if (provider == null && !isAppWindow) return new Decision(Action.NONE, null);
        if (provider != null) {
            return packageName.equals(currentPackage)
                    ? new Decision(Action.STAY, null)
                    : new Decision(Action.ENTER, provider);
        }
        return currentPackage == null
                ? new Decision(Action.NONE, null)
                : new Decision(Action.LEAVE, null);
    }
}
