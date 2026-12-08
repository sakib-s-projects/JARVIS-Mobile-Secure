package com.orbit.assistant;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fetches a narrowly allowlisted, signed remote configuration.
 *
 * <p>This channel can change only values already understood by this APK. It cannot install code,
 * grant permissions, change updater trust, or enable paid AI providers. A failed fetch leaves the
 * last verified configuration untouched; an expired cache falls back to built-in defaults.
 */
public final class MobileRemoteConfig {
    private static final String ENDPOINT =
            "https://feature-mobile-remote-config-previ-jarvis-ai-connection-staging.sakib468932.workers.dev/api/mobile/config";
    private static final String PUBLIC_KEY_B64 = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAr/OPdlLXH7aQYPFedNl3WV69+zmGaECyrKNlxzy59iWz2WfeoTU6ODr017idX6bpZRCQOsN3mV+SJ1L1VRtlczOeCwVwebVF65BFdd6YWu2u/gZ0FitjYiLKotE3/bMN5DsDevax9BkNbuW8jSZmCFoaXb88LTsc4SuoljHA8/4fWsyrrnFxj4PxBVcFGEK7t6mraIRJP+SCZEicSeZk+BmP1JZqWX6sqR92jzm0AHr/iS2rQcgp1bUUpn2uFJkSsrUaasA8fex1IeRwybtge1kwzikj9hLAoYwyak0l2YP+att4z7j+hTg3uC/arhQ5S8O1p8sS2hyZwQZVj+5omwIDAQAB";
    private static final String PREFS = "jarvis_mobile_remote_config";
    private static final String KEY_PAYLOAD = "verified_payload";
    private static final String KEY_LAST_CHECK = "last_check_ms";
    private static final long REFRESH_INTERVAL_MS = 6L * 60L * 60L * 1000L;
    private static final long MAX_VALIDITY_MS = 8L * 24L * 60L * 60L * 1000L;
    private static final int MAX_RESPONSE_BYTES = 16 * 1024;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private MobileRemoteConfig() {}

    public static void refresh(Context context) {
        refresh(context, null);
    }

    /** Optional UI callback after a newly fetched, verified envelope is safely cached. */
    public static void refresh(Context context, Runnable onVerifiedUpdate) {
        Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> refreshNow(app, onVerifiedUpdate));
    }

    private static void refreshNow(Context context, Runnable onVerifiedUpdate) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (now - prefs.getLong(KEY_LAST_CHECK, 0L) < REFRESH_INTERVAL_MS) return;
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Cache-Control", "no-cache");
            int status = connection.getResponseCode();
            if (status != 200) return;
            byte[] bytes;
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[2048];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (output.size() + read > MAX_RESPONSE_BYTES) return;
                    output.write(buffer, 0, read);
                }
                bytes = output.toByteArray();
            }
            JSONObject envelope = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            if (!verifyEnvelope(envelope, now) || !isNotRollback(envelope, prefs)) return;
            // Keep the signed envelope intact so cached values can be re-verified before use.
            boolean saved = prefs.edit().putString(KEY_PAYLOAD, envelope.toString())
                    .putLong(KEY_LAST_CHECK, now).commit();
            if (saved && onVerifiedUpdate != null) onVerifiedUpdate.run();
        } catch (Exception ignored) {
            // Keep last-known-good config and do not block app startup.
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    static boolean verifyEnvelope(JSONObject envelope, long nowMillis) {
        try {
            Integer schemaVersion = strictInt(envelope, "schemaVersion");
            Integer configVersion = strictInt(envelope, "configVersion");
            Integer minimumAppVersionCode = strictInt(envelope, "minimumAppVersionCode");
            if (!onlyKeys(envelope, "schemaVersion", "configVersion", "issuedAt", "expiresAt",
                    "minimumAppVersionCode", "channel", "config", "signature")
                    || schemaVersion == null || schemaVersion != 1
                    || configVersion == null || configVersion < 1
                    || minimumAppVersionCode == null || minimumAppVersionCode < 0
                    || minimumAppVersionCode > BuildConfig.VERSION_CODE
                    || !"stable".equals(envelope.getString("channel"))) return false;
            long issued = Instant.parse(envelope.getString("issuedAt")).toEpochMilli();
            long expires = Instant.parse(envelope.getString("expiresAt")).toEpochMilli();
            if (issued > nowMillis + 5 * 60_000L || expires <= nowMillis
                    || expires <= issued || expires - issued > MAX_VALIDITY_MS) return false;
            JSONObject config = envelope.getJSONObject("config");
            if (!onlyKeys(config, "featureFlags", "routingPolicy")) return false;
            JSONObject flags = config.getJSONObject("featureFlags");
            JSONObject routing = config.getJSONObject("routingPolicy");
            if (!onlyKeys(flags, "maintenanceNoticeEnabled", "remoteConfigStatusVisible")
                    || !onlyKeys(routing, "fallbackAllowed")) return false;
            if (!isBoolean(flags, "maintenanceNoticeEnabled")
                    || !isBoolean(flags, "remoteConfigStatusVisible")
                    || !isBoolean(routing, "fallbackAllowed")) return false;

            String signatureB64 = envelope.getString("signature");
            byte[] signatureBytes = Base64.getDecoder().decode(signatureB64);
            byte[] keyBytes = Base64.getDecoder().decode(PUBLIC_KEY_B64);
            PublicKey publicKey = KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(keyBytes));
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(publicKey);
            verifier.update(canonicalPayload(envelope).getBytes(StandardCharsets.UTF_8));
            return verifier.verify(signatureBytes);
        } catch (Exception ignored) {
            return false;
        }
    }

    /** A non-sensitive, display-only summary of the currently trusted config source. */
    public static String getStatusSummary(Context context) {
        return getStatusSummary(context, System.currentTimeMillis());
    }

    /** Time-injected variant keeps expiry-bound signature tests deterministic. */
    static String getStatusSummary(Context context, long nowMillis) {
        try {
            String cached = context.getApplicationContext()
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PAYLOAD, null);
            if (cached == null) return "Built-in defaults active";
            JSONObject envelope = new JSONObject(cached);
            if (!verifyEnvelope(envelope, nowMillis))
                return "Built-in defaults active";
            Integer version = strictInt(envelope, "configVersion");
            if (version == null || version < 1) return "Built-in defaults active";
            return "Signed remote configuration verified (v" + version + ")";
        } catch (Exception ignored) {
            return "Built-in defaults active";
        }
    }

    public static boolean getBoolean(Context context, String key, boolean fallback) {
        return getBoolean(context, key, fallback, System.currentTimeMillis());
    }

    /** Time-injected variant keeps expiry-bound signature tests deterministic. */
    static boolean getBoolean(Context context, String key, boolean fallback, long nowMillis) {
        if (!("maintenanceNoticeEnabled".equals(key)
                || "remoteConfigStatusVisible".equals(key)
                || "fallbackAllowed".equals(key))) return fallback;
        try {
            String cached = context.getApplicationContext()
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PAYLOAD, null);
            if (cached == null) return fallback;
            return readBooleanFromEnvelope(new JSONObject(cached), key, fallback, nowMillis);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    static boolean isNotRollback(JSONObject incoming, SharedPreferences prefs) {
        try {
            String cached = prefs.getString(KEY_PAYLOAD, null);
            if (cached == null) return true;
            JSONObject previous = new JSONObject(cached);
            Integer incomingVersion = strictInt(incoming, "configVersion");
            Integer previousVersion = strictInt(previous, "configVersion");
            if (incomingVersion == null || incomingVersion < 1) return false;
            // A malformed/legacy cached version is not a rollback anchor; allow a verified
            // incoming envelope to replace it so a bad cache cannot permanently block refresh.
            if (previousVersion == null || previousVersion < 1) return true;
            if (incomingVersion < previousVersion) return false;
            if (incomingVersion > previousVersion) return true;
            long incomingIssued = Instant.parse(incoming.getString("issuedAt")).toEpochMilli();
            long previousIssued = Instant.parse(previous.getString("issuedAt")).toEpochMilli();
            return incomingIssued >= previousIssued;
        } catch (Exception ignored) {
            return true;
        }
    }

    static boolean readBooleanFromEnvelope(JSONObject envelope, String key, boolean fallback, long nowMillis) {
        if (!("maintenanceNoticeEnabled".equals(key)
                || "remoteConfigStatusVisible".equals(key)
                || "fallbackAllowed".equals(key))) return fallback;
        if (!verifyEnvelope(envelope, nowMillis)) return fallback;
        try {
            JSONObject config = envelope.getJSONObject("config");
            if ("fallbackAllowed".equals(key))
                return config.getJSONObject("routingPolicy").getBoolean(key);
            return config.getJSONObject("featureFlags").getBoolean(key);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    static boolean onlyKeys(JSONObject object, String... allowed) {
        List<String> keys = new ArrayList<>();
        for (String key : allowed) keys.add(key);
        Iterator<String> iterator = object.keys();
        while (iterator.hasNext()) if (!keys.contains(iterator.next())) return false;
        return true;
    }

    /** Accept only JSON integer tokens in the signed schema, never strings or decimals. */
    static Integer strictInt(JSONObject object, String key) {
        Object value = object.opt(key);
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof Long) {
            long number = (Long) value;
            if (number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE) return (int) number;
        }
        return null;
    }

    private static boolean isBoolean(JSONObject object, String key) {
        return object.has(key) && object.opt(key) instanceof Boolean;
    }

    private static String canonicalPayload(JSONObject envelope) throws JSONException {
        JSONObject payload = new JSONObject();
        Iterator<String> keys = envelope.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (!"signature".equals(key)) payload.put(key, envelope.get(key));
        }
        return canonical(payload);
    }

    private static String canonical(Object value) throws JSONException {
        if (value == JSONObject.NULL || value == null) return "null";
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            List<String> keys = new ArrayList<>();
            Iterator<String> iterator = object.keys();
            while (iterator.hasNext()) keys.add(iterator.next());
            Collections.sort(keys);
            StringBuilder out = new StringBuilder("{");
            for (int i = 0; i < keys.size(); i++) {
                if (i > 0) out.append(',');
                String key = keys.get(i);
                out.append(JSONObject.quote(key)).append(':').append(canonical(object.get(key)));
            }
            return out.append('}').toString();
        }
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            StringBuilder out = new StringBuilder("[");
            for (int i = 0; i < array.length(); i++) {
                if (i > 0) out.append(',');
                out.append(canonical(array.get(i)));
            }
            return out.append(']').toString();
        }
        if (value instanceof String) return JSONObject.quote((String) value);
        return String.valueOf(value);
    }
}
