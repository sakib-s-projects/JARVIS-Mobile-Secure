package com.orbit.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Locale;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Stores the verified Google account identity separately from Drive permission.
 *
 * <p>The ID token is never persisted. The account claims are decoded only for display/matching
 * after the Drive Worker has accepted the ID token and issued a JARVIS session. Drive OAuth still
 * receives a fresh, server-verified ID token and its own narrow Drive scope.
 */
public final class GoogleAccountStore {
    private static final String PREFS = "jarvis_google_account";
    private static final String KEY_ALIAS = "jarvis_google_account_aes_gcm_v1";
    private static final String VALUE = "identity_enc";
    private static final String IV = "identity_iv";

    private GoogleAccountStore() {}

    public static final class Identity {
        public final String subject;
        public final String email;
        Identity(String subject, String email) {
            this.subject = subject;
            this.email = email;
        }
    }

    /** Call only after the Worker has verified this ID token and issued a Drive session. */
    public static synchronized boolean saveVerifiedIdToken(Context context, String idToken) {
        Identity identity = decodeIdentity(idToken);
        if (context == null || identity == null) return false;
        try {
            JSONObject value = new JSONObject()
                    .put("sub", identity.subject)
                    .put("email", identity.email);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            byte[] encrypted = cipher.doFinal(value.toString().getBytes(StandardCharsets.UTF_8));
            SharedPreferences prefs = context.getApplicationContext()
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            return prefs.edit()
                    .putString(VALUE, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .putString(IV, Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                    .commit();
        } catch (Exception e) {
            return false;
        }
    }

    public static synchronized Identity load(Context context) {
        if (context == null) return null;
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String encrypted = prefs.getString(VALUE, "");
        String iv = prefs.getString(IV, "");
        if (encrypted.isEmpty() || iv.isEmpty()) return null;
        try {
            byte[] nonce = Base64.decode(iv, Base64.NO_WRAP);
            byte[] ciphertext = Base64.decode(encrypted, Base64.NO_WRAP);
            if (nonce.length != 12 || ciphertext.length < 16) throw new IllegalArgumentException();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, nonce));
            JSONObject value = new JSONObject(new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8));
            String sub = value.optString("sub", "");
            String email = value.optString("email", "");
            if (!sub.matches("[0-9]{5,30}") || !email.matches("(?i)[^\\s@]{1,64}@[^\\s@]{1,255}")) {
                throw new IllegalArgumentException();
            }
            return new Identity(sub, email);
        } catch (Exception e) {
            clear(context);
            return null;
        }
    }

    /** Compare a freshly returned token with the already connected account, without saving it. */
    public static boolean matchesIdToken(Context context, String idToken) {
        Identity saved = load(context);
        Identity fresh = decodeIdentity(idToken);
        return saved != null && fresh != null && saved.subject.equals(fresh.subject);
    }

    /** Claims are untrusted until the Worker accepts the token; callers must not treat this as auth. */
    static Identity decodeIdentity(String idToken) {
        if (idToken == null || idToken.length() > 16384) return null;
        String[] parts = idToken.split("\\.");
        if (parts.length != 3) return null;
        try {
            byte[] payload = Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            JSONObject claims = new JSONObject(new String(payload, StandardCharsets.UTF_8));
            String sub = claims.optString("sub", "");
            String email = claims.optString("email", "").trim();
            Object verified = claims.opt("email_verified");
            boolean emailVerified = Boolean.TRUE.equals(verified) || "true".equalsIgnoreCase(String.valueOf(verified));
            if (!sub.matches("[0-9]{5,30}") || !emailVerified ||
                    !email.matches("(?i)[^\\s@]{1,64}@[^\\s@]{1,255}")) return null;
            return new Identity(sub, email);
        } catch (Exception e) {
            return null;
        }
    }

    public static synchronized void clear(Context context) {
        if (context == null) return;
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();
        try {
            KeyStore store = KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            if (store.containsAlias(KEY_ALIAS)) store.deleteEntry(KEY_ALIAS);
        } catch (Exception ignored) { }
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) return (SecretKey) store.getKey(KEY_ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}
