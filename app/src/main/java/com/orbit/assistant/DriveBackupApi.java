package com.orbit.assistant;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * HTTPS-only transport for the isolated JARVIS Drive Backup Worker.
 *
 * <p>Call from a background thread. Google ID tokens or opaque JARVIS session tokens are supplied by the caller and are never persisted
 * or logged here. Redirects are deliberately disabled so an Authorization header cannot be
 * forwarded to an untrusted host.
 */
public final class DriveBackupApi {
    public static final int MAX_ENVELOPE_BYTES = 25 * 1024 * 1024;
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 30_000;
    private final String baseUrl;

    public static final class ApiException extends IllegalStateException {
        public final int statusCode;
        public final String errorCode;
        ApiException(int statusCode, String errorCode) {
            super("Drive Backup request failed: " + errorCode);
            this.statusCode = statusCode;
            this.errorCode = errorCode;
        }
    }

    public static final class DriveStatus {
        public final boolean connected;
        public final long lastSyncedAt;
        public final long lastDriveBackupAt;

        DriveStatus(JSONObject value) {
            connected = value.optBoolean("connected", false);
            lastSyncedAt = value.optLong("lastSyncedAt", 0L);
            lastDriveBackupAt = value.optLong("lastDriveBackupAt", 0L);
        }
    }

    public DriveBackupApi(String baseUrl) {
        if (baseUrl == null) throw new IllegalArgumentException("A Drive Backup Worker URL is required.");
        String normalized = baseUrl.trim();
        try {
            URL parsed = new URL(normalized);
            if (!"https".equalsIgnoreCase(parsed.getProtocol()) || parsed.getHost().isEmpty() ||
                    parsed.getUserInfo() != null || parsed.getQuery() != null || parsed.getRef() != null ||
                    (parsed.getPath() != null && !parsed.getPath().isEmpty() && !"/".equals(parsed.getPath()))) {
                throw new IllegalArgumentException("Drive Backup must use a trusted HTTPS Worker URL.");
            }
            this.baseUrl = "https://" + parsed.getHost() + (parsed.getPort() == -1 ? "" : ":" + parsed.getPort());
        } catch (Exception e) {
            if (e instanceof IllegalArgumentException) throw (IllegalArgumentException) e;
            throw new IllegalArgumentException("Drive Backup Worker URL is invalid.", e);
        }
    }

    String baseUrlForTest() { return baseUrl; }

    /** Starts Drive consent using the already verified Google ID token or its JARVIS session. */
    public String beginGoogleDriveConsent(String googleIdentityOrSessionToken) throws Exception {
        requireToken(googleIdentityOrSessionToken);
        HttpURLConnection connection = open("/oauth/google/start", "GET", googleIdentityOrSessionToken);
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_MOVED_TEMP &&
                    status != 302 &&
                    status != HttpURLConnection.HTTP_SEE_OTHER) {
                throw apiError(connection, status);
            }
            String location = connection.getHeaderField("Location");
            URL target = new URL(location == null ? "" : location);
            if (!"https".equalsIgnoreCase(target.getProtocol()) ||
                    !"accounts.google.com".equalsIgnoreCase(target.getHost())) {
                throw new SecurityException("The Drive consent destination was not a trusted Google page.");
            }
            return target.toString();
        } finally {
            connection.disconnect();
        }
    }

    /** Exchanges a freshly verified Google ID token for a revocable JARVIS session token. */
    public String createDriveSession(String googleIdToken) throws Exception {
        JSONObject response = requestJson("/v1/session", "POST", googleIdToken, new byte[0]);
        String token = response.optString("sessionToken", "");
        if (!token.matches("[A-Za-z0-9_-]{43}") || response.optLong("expiresAt", 0L) <= System.currentTimeMillis()) {
            throw new IllegalStateException("The Drive Backup service returned an invalid session.");
        }
        return token;
    }

    public void renewSession(String sessionToken) throws Exception {
        JSONObject response = requestJson("/v1/session/renew", "POST", sessionToken, new byte[0]);
        if (!"renewed".equals(response.optString("status"))) {
            throw new IllegalStateException("The JARVIS Drive session could not be renewed.");
        }
    }

    public void revokeSession(String sessionToken) throws Exception {
        JSONObject response = requestJson("/v1/session", "DELETE", sessionToken, null);
        if (!"revoked".equals(response.optString("status"))) {
            throw new IllegalStateException("The JARVIS Drive session could not be revoked.");
        }
    }

    /** Revokes the Google Drive grant on the server and invalidates all JARVIS Drive sessions. */
    public boolean disconnectDrive(String sessionToken) throws Exception {
        JSONObject response = requestJson("/v1/drive/disconnect", "POST", sessionToken, new byte[0]);
        if (!"disconnected".equals(response.optString("status"))) {
            throw new IllegalStateException("Google Drive could not be disconnected securely.");
        }
        return response.optBoolean("pendingObjectCleanup", false);
    }

    public DriveStatus getStatus(String googleIdToken) throws Exception {
        JSONObject response = requestJson("/v1/drive/status", "GET", googleIdToken, null);
        return new DriveStatus(response);
    }

    public void uploadEncryptedBackup(String googleIdToken, JSONObject envelope) throws Exception {
        validateEnvelope(envelope);
        byte[] bytes = envelope.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_ENVELOPE_BYTES) throw new IllegalArgumentException("The encrypted backup is larger than 25 MiB.");
        JSONObject response = requestJson("/v1/backup", "PUT", googleIdToken, bytes);
        if (!"backup_uploaded_to_google_drive".equals(response.optString("status"))) {
            throw new IllegalStateException("The Drive Backup service did not confirm the encrypted upload.");
        }
    }

    public JSONObject downloadEncryptedBackup(String googleIdToken) throws Exception {
        HttpURLConnection connection = open("/v1/backup", "GET", googleIdToken);
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) throw apiError(connection, status);
            byte[] bytes = readLimited(connection.getInputStream(), MAX_ENVELOPE_BYTES);
            JSONObject envelope = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            validateEnvelope(envelope);
            return envelope;
        } finally {
            connection.disconnect();
        }
    }

    private JSONObject requestJson(String path, String method, String token, byte[] body) throws Exception {
        HttpURLConnection connection = open(path, method, token);
        try {
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setFixedLengthStreamingMode(body.length);
                try (OutputStream output = connection.getOutputStream()) { output.write(body); }
            }
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw apiError(connection, status);
            byte[] response = readLimited(connection.getInputStream(), 64 * 1024);
            return new JSONObject(new String(response, StandardCharsets.UTF_8));
        } finally {
            connection.disconnect();
        }
    }

    private HttpURLConnection open(String path, String method, String token) throws Exception {
        requireToken(token);
        HttpURLConnection connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setRequestMethod(method);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setRequestProperty("Cache-Control", "no-store");
        return connection;
    }

    private static Exception apiError(HttpURLConnection connection, int status) {
        String code = "HTTP_" + status;
        try {
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            if (stream != null) {
                byte[] bytes = readLimited(stream, 8 * 1024);
                code = new JSONObject(new String(bytes, StandardCharsets.UTF_8)).optString("error", code);
            }
        } catch (Exception ignored) { }
        return new ApiException(status, code);
    }

    static void validateEnvelope(JSONObject envelope) {
        if (envelope == null ||
                !DriveBackupCrypto.FORMAT.equals(envelope.optString("format")) ||
                envelope.optInt("version", -1) != DriveBackupCrypto.VERSION ||
                !DriveBackupCrypto.ALGORITHM.equals(envelope.optString("algorithm")) ||
                !DriveBackupCrypto.KDF.equals(envelope.optString("kdf")) ||
                envelope.optInt("iterations", -1) != DriveBackupCrypto.ITERATIONS) {
            throw new IllegalArgumentException("Only a supported client-encrypted JARVIS backup can be sent to Drive.");
        }
        String salt = envelope.optString("salt", "");
        String iv = envelope.optString("iv", "");
        String ciphertext = envelope.optString("ciphertext", "");
        if (!salt.matches("[A-Za-z0-9_-]{22}") || !iv.matches("[A-Za-z0-9_-]{16}") ||
                !ciphertext.matches("[A-Za-z0-9_-]+") || ciphertext.length() < 22) {
            throw new IllegalArgumentException("The encrypted backup envelope is incomplete or damaged.");
        }
    }

    private static void requireToken(String token) {
        if (token == null || token.trim().isEmpty() || token.length() > 16_384 ||
                token.indexOf('\r') >= 0 || token.indexOf('\n') >= 0) {
            throw new IllegalArgumentException("A valid Google sign-in or JARVIS session token is required.");
        }
    }

    private static byte[] readLimited(InputStream input, int limit) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0, count;
            while ((count = in.read(buffer)) != -1) {
                total += count;
                if (total > limit) throw new IllegalStateException("The Drive Backup response exceeded its size limit.");
                out.write(buffer, 0, count);
            }
            return out.toByteArray();
        }
    }
}
