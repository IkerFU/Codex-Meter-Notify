package dev.bennett.codexmeter;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

/** Cached USD→EUR rate from Frankfurter (ECB). Missing or stale rates stay NaN. */
public final class EurRateStore {
    static final String URL = "https://api.frankfurter.app/latest?from=USD&to=EUR";
    private static final String PREFS = "codex_meter_eur_rate_v1";
    private static final String KEY_RATE = "eur_per_usd";
    private static final long MAX_AGE_MILLIS = 12L * 60L * 60L * 1000L;

    private EurRateStore() {
    }

    public static double cached(Context context) {
        if (context == null) return Double.NaN;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long at = prefs.getLong(KEY_RATE + "_at", 0L);
        if (at <= 0L || System.currentTimeMillis() - at > MAX_AGE_MILLIS) return Double.NaN;
        float rate = prefs.getFloat(KEY_RATE, Float.NaN);
        return rate > 0f ? rate : Double.NaN;
    }

    /** Best-effort refresh. Never throws. */
    public static void refresh(Context context) {
        if (context == null) return;
        HttpsURLConnection connection = null;
        try {
            connection = (HttpsURLConnection) URI.create(URL).toURL().openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", AppConstants.userAgent());
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) return;
            InputStream input = connection.getInputStream();
            java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[1024];
            int read;
            while ((read = input.read(chunk)) >= 0) buffer.write(chunk, 0, read);
            input.close();
            double rate = CursorSpendText.eurPerUsd(
                    buffer.toString(StandardCharsets.UTF_8.name()));
            if (Double.isNaN(rate)) return;
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putFloat(KEY_RATE, (float) rate)
                    .putLong(KEY_RATE + "_at", System.currentTimeMillis())
                    .apply();
        } catch (Exception ignored) {
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
