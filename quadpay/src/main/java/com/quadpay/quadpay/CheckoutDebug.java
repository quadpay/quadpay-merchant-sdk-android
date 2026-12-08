package com.quadpay.quadpay;

import android.util.Log;

import androidx.annotation.Nullable;

import org.json.JSONObject;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * Debug-build-only diagnostics for the v2 checkout flow. Logs structure, never payloads: URLs are
 * reduced to host+path and only a whitelist of non-sensitive values is printed.
 */
final class CheckoutDebug {
    private static final String TAG = "QuadPaySDK";
    private static final Set<String> SAFE_VALUE_KEYS = new HashSet<>(Arrays.asList(
            "type", "schemaVersion", "messageType", "checkoutId", "reason", "code",
            "provider", "brand", "last4", "expiryMonth", "expiryYear"));
    private static final int MAX_DEPTH = 5;
    /** Query parameters whose values are non-sensitive feature flags and may be logged. */
    private static final Set<String> SAFE_QUERY_VALUE_KEYS = new HashSet<>(Arrays.asList("newcdn"));

    private CheckoutDebug() {}

    static void d(String message) {
        if (!BuildConfig.DEBUG) {
            return;
        }
        try {
            Log.d(TAG, message);
        } catch (RuntimeException ignored) {
            // plain JVM unit tests
        }
    }

    /** Debug-gated {@code prefix + describeMessage(raw)}; release builds never parse the payload. */
    static void dMessage(String prefix, @Nullable String raw) {
        if (BuildConfig.DEBUG) {
            d(prefix + describeMessage(raw));
        }
    }

    /** scheme://host:port/path (token-like segments redacted) plus query parameter names only. */
    static String describeUrl(@Nullable String url) {
        if (url == null) {
            return "null";
        }
        try {
            URI u = new URI(url);
            return u.getScheme() + "://" + u.getHost() + (u.getPort() != -1 ? ":" + u.getPort() : "")
                    + redactPath(u.getPath()) + queryNames(u.getRawQuery());
        } catch (Exception e) {
            return "unparseable-url";
        }
    }

    /** Static asset file names (e.g. quadpay-checkout.min.js) are safe to show; tokens have no such extension. */
    private static boolean isStaticAssetName(String segment) {
        return segment.matches("[A-Za-z0-9_.\\-]{1,100}\\.(js|css|json|map|png|jpg|jpeg|gif|svg|webp|ico|woff2?|ttf|html)");
    }

    /** "?a,b,c": query parameter names only, never values. */
    private static String queryNames(@Nullable String rawQuery) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("?");
        for (String pair : rawQuery.split("&")) {
            if (sb.length() > 1) {
                sb.append(',');
            }
            int eq = pair.indexOf('=');
            String name = eq >= 0 ? pair.substring(0, eq) : pair;
            sb.append(name);
            if (eq >= 0 && SAFE_QUERY_VALUE_KEYS.contains(name)) {
                sb.append('=').append(pair.substring(eq + 1));
            }
        }
        return sb.toString();
    }

    /** Path segments of 20+ chars (tokens, JWTs, IDs) are replaced so credentials never reach logs. */
    private static String redactPath(@Nullable String path) {
        if (path == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String segment : path.split("/", -1)) {
            if (sb.length() > 0 || path.startsWith("/")) {
                sb.append('/');
            }
            sb.append(segment.length() >= 20 && !isStaticAssetName(segment) ? "<redacted>" : segment);
        }
        // split() yields a leading "" for absolute paths, which already produced the first '/'
        return sb.toString().replaceFirst("^//", "/");
    }

    /**
     * Structure of the message (nested objects included, e.g. message.schemaVersion,
     * virtual.payment.type). Values are printed only for whitelisted keys; everything else,
     * notably token, cvc, number and cardholder/customer fields, is {@code <redacted>}.
     */
    static String describeMessage(@Nullable String raw) {
        if (raw == null) {
            return "null";
        }
        if (raw.length() > CheckoutResultParser.MAX_MESSAGE_LENGTH) {
            return "len=" + raw.length() + " oversized";
        }
        try {
            return "len=" + raw.length() + " " + describeObject(new JSONObject(raw), 0);
        } catch (Exception e) {
            return "len=" + raw.length() + " not-a-json-object";
        }
    }

    private static String describeObject(JSONObject o, int depth) {
        StringBuilder sb = new StringBuilder("{");
        Iterator<String> keys = o.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object value = o.opt(key);
            if (sb.length() > 1) {
                sb.append(", ");
            }
            sb.append(key);
            if (value instanceof JSONObject) {
                if (depth < MAX_DEPTH) {
                    sb.append('=').append(describeObject((JSONObject) value, depth + 1));
                } else {
                    sb.append("=<object>");
                }
            } else if (value instanceof org.json.JSONArray) {
                sb.append("=<array>");
            } else if (SAFE_VALUE_KEYS.contains(key)) {
                sb.append('=').append(value);
            } else {
                sb.append("=<redacted>");
            }
        }
        return sb.append('}').toString();
    }
}
