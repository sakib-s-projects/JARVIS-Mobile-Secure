package com.orbit.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Stores only an encrypted JARVIS Drive session token, protected by Android Keystore. */
public final class DriveSessionStore {
    private static final String PREFS = "jarvis_drive_session";
    private static final String KEY_ALIAS = "jarvis_drive_session_aes_gcm_v1";
    private static final String VALUE = "encrypted_session";
    private static final String IV = "session_iv";

    private DriveSessionStore() {}

    public static synchronized boolean save(Context context, String token) {
        if (context == null || token == null || !token.matches("[A-Za-z0-9_-]{43}")) return false;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            byte[] plaintext = token.getBytes(StandardCharsets.UTF_8);
            try {
                byte[] encrypted = cipher.doFinal(plaintext);
                SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                return prefs.edit()
                        .putString(VALUE, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                        .putString(IV, Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                        .commit();
            } finally {
                Arrays.fill(plaintext, (byte) 0);
            }
        } catch (Exception e) {
            return false;
        }
    }

    public static synchronized String load(Context context) {
        if (context == null) return null;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String encrypted = prefs.getString(VALUE, null);
        String iv = prefs.getString(IV, null);
        if (encrypted == null || iv == null) return null;
        byte[] plaintext = null;
        try {
            byte[] ciphertext = Base64.decode(encrypted, Base64.NO_WRAP);
            byte[] nonce = Base64.decode(iv, Base64.NO_WRAP);
            if (nonce.length != 12 || ciphertext.length < 16) throw new IllegalArgumentException("Invalid session envelope");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, nonce));
            plaintext = cipher.doFinal(ciphertext);
            String token = new String(plaintext, StandardCharsets.UTF_8);
            if (token.matches("[A-Za-z0-9_-]{43}")) return token;
            clear(context);
            return null;
        } catch (Exception e) {
            clear(context);
            return null;
        } finally {
            if (plaintext != null) Arrays.fill(plaintext, (byte) 0);
        }
    }

    public static synchronized void clear(Context context) {
        if (context == null) return;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit();
        try {
            KeyStore store = KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            if (store.containsAlias(KEY_ALIAS)) store.deleteEntry(KEY_ALIAS);
        } catch (Exception ignored) { }
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) {
            return (SecretKey) store.getKey(KEY_ALIAS, null);
        }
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
