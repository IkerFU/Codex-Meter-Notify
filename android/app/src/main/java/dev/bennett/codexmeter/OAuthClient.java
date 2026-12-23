package dev.bennett.codexmeter;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Shared HTTP helpers used by Cursor usage and token refresh. */
public final class OAuthClient {
    private OAuthClient() {
    }

    static String readBody(HttpURLConnection httpURLConnection, int i) throws Exception {
        InputStream errorStream = (i < 200 || i >= 400) ? httpURLConnection.getErrorStream() : httpURLConnection.getInputStream();
        if (errorStream == null) {
            return "";
        }
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            try {
                byte[] bArr = new byte[8192];
                do {
                    int i2 = errorStream.read(bArr);
                    if (i2 != -1) {
                        byteArrayOutputStream.write(bArr, 0, i2);
                    } else {
                        String string = byteArrayOutputStream.toString(StandardCharsets.UTF_8.name());
                        byteArrayOutputStream.close();
                        if (errorStream != null) {
                            errorStream.close();
                            return string;
                        }
                        return string;
                    }
                } while (byteArrayOutputStream.size() <= 2097152);
                throw new Exception("Server response was unexpectedly large.");
            } finally {
            }
        } catch (Throwable th) {
            if (errorStream != null) {
                try {
                    errorStream.close();
                } catch (Throwable th2) {
                    th.addSuppressed(th2);
                }
            }
            throw th;
        }
    }

    static String readError(String body, String fallback) {
        try {
            JSONObject object = new JSONObject(body == null ? "" : body);
            String description = object.optString("error_description", "");
            if (!description.isEmpty()) return description;
            Object error = object.opt("error");
            if (error instanceof String && !((String) error).isEmpty()) return (String) error;
            if (error instanceof JSONObject) {
                String message = ((JSONObject) error).optString("message", "");
                if (!message.isEmpty()) return message;
            }
            String message = object.optString("message", "");
            if (!message.isEmpty()) return message;
        } catch (Exception ignored) {
            // Do not surface arbitrary HTML from a proxy or gateway.
        }
        return fallback;
    }
}
