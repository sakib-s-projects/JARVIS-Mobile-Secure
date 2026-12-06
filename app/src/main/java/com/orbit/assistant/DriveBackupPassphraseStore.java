package com.orbit.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Optional unattended-backup passphrase storage.
 *
 * <p>Nothing is saved until the user explicitly enables automatic backup. The passphrase is
 * encrypted with a non-exportable Android Keystore AES-GCM key; only ciphertext and IV are stored
 * in private preferences. Clearing the opt-in also deletes the key.
 */
public final class DriveBackupPassphraseStore {
    private static final String PREFS = "jarvis_drive_auto_backup";
    private static final String KEY_ALIAS = "jarvis_drive_backup_passphrase_aes_gcm_v1";
    private static final String VALUE = "encrypted_passphrase";
    private static final String IV = "passphrase_iv";

    private DriveBackupPassphraseStore() {}

    public static synchronized boolean save(Context context, char[] passphrase) {
        if (context == null || passphrase == null || passphrase.length < 12) return false;
        byte[] plain = null;
        ByteBuffer encoded = null;
        try {
            encoded = StandardCharsets.UTF_8.encode(CharBuffer.wrap(passphrase));
            plain = new byte[encoded.remaining()];
            encoded.get(plain);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            byte[] encrypted = cipher.doFinal(plain);
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            return prefs.edit()
                    .putString(VALUE, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .putString(IV, Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                    .commit();
        } catch (Exception e) {
            return false;
        } finally {
            if (plain != null) Arrays.fill(plain, (byte) 0);
            if (encoded != null && encoded.hasArray()) Arrays.fill(encoded.array(), (byte) 0);
        }
    }

    public static synchronized char[] load(Context context) {
        if (context == null) return null;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String encrypted = prefs.getString(VALUE, null);
        String iv = prefs.getString(IV, null);
        if (encrypted == null || iv == null) return null;
        byte[] plain = null;
        try {
            byte[] ciphertext = Base64.decode(encrypted, Base64.NO_WRAP);
            byte[] nonce = Base64.decode(iv, Base64.NO_WRAP);
            if (nonce.length != 12 || ciphertext.length < 16) throw new IllegalArgumentException("Invalid passphrase envelope");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, nonce));
            plain = cipher.doFinal(ciphertext);
            CharBuffer decoded = StandardCharsets.UTF_8.decode(ByteBuffer.wrap(plain));
            char[] result = new char[decoded.remaining()];
            decoded.get(result);
            if (decoded.hasArray()) Arrays.fill(decoded.array(), Character.MIN_VALUE);
            if (result.length < 12) {
                Arrays.fill(result, Character.MIN_VALUE);
                throw new IllegalArgumentException("Invalid stored passphrase");
            }
            return result;
        } catch (Exception e) {
            clear(context);
            return null;
        } finally {
            if (plain != null) Arrays.fill(plain, (byte) 0);
        }
    }

    public static synchronized boolean isEnabled(Context context) {
        if (context == null) return false;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.contains(VALUE) && prefs.contains(IV);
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
