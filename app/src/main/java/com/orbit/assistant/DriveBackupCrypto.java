package com.orbit.assistant;

import android.util.Base64;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Portable, client-side encryption for Google Drive backup envelopes.
 *
 * <p>The backup key is derived from a user-held passphrase, not a device-only Keystore key, so a
 * restore on a replacement phone is possible. The passphrase is never persisted or transmitted.
 * This class deliberately does not upload, restore, or modify app data.
 */
public final class DriveBackupCrypto {
    public static final String FORMAT = "jarvis-encrypted-backup";
    public static final int VERSION = 1;
    public static final String ALGORITHM = "AES-256-GCM";
    public static final String KDF = "PBKDF2-HMAC-SHA256";
    public static final int ITERATIONS = 310_000;
    // Base64 expands ciphertext by roughly 4/3; 18 MiB plaintext stays below the 25 MiB envelope cap.
    public static final int MAX_PLAINTEXT_BYTES = 18 * 1024 * 1024;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private DriveBackupCrypto() {}

    public static JSONObject encrypt(byte[] plaintext, char[] passphrase) throws Exception {
        if (plaintext == null || plaintext.length == 0) throw new IllegalArgumentException("Backup data is empty.");
        if (plaintext.length > MAX_PLAINTEXT_BYTES)
            throw new IllegalArgumentException("This Drive backup is too large for the secure 25 MiB upload limit. Use a local backup or reduce large attachments.");
        validatePassphrase(passphrase);
        byte[] salt = new byte[SALT_BYTES], iv = new byte[IV_BYTES];
        RANDOM.nextBytes(salt);
        RANDOM.nextBytes(iv);
        byte[] saltText = encode(salt), ivText = encode(iv);
        byte[] aad = aad(saltText, ivText);
        byte[] ciphertext = crypt(Cipher.ENCRYPT_MODE, plaintext, passphrase, salt, iv, aad);
        JSONObject envelope = new JSONObject();
        envelope.put("format", FORMAT);
        envelope.put("version", VERSION);
        envelope.put("algorithm", ALGORITHM);
        envelope.put("kdf", KDF);
        envelope.put("iterations", ITERATIONS);
        envelope.put("salt", new String(saltText, StandardCharsets.US_ASCII));
        envelope.put("iv", new String(ivText, StandardCharsets.US_ASCII));
        envelope.put("ciphertext", new String(encode(ciphertext), StandardCharsets.US_ASCII));
        Arrays.fill(ciphertext, (byte) 0);
        Arrays.fill(salt, (byte) 0);
        Arrays.fill(iv, (byte) 0);
        return envelope;
    }

    public static byte[] decrypt(JSONObject envelope, char[] passphrase) throws Exception {
        if (envelope == null || !FORMAT.equals(envelope.optString("format")) ||
                envelope.optInt("version", -1) != VERSION ||
                !ALGORITHM.equals(envelope.optString("algorithm")) ||
                !KDF.equals(envelope.optString("kdf")) ||
                envelope.optInt("iterations", -1) != ITERATIONS) {
            throw new IllegalArgumentException("This encrypted JARVIS backup format is not supported.");
        }
        validatePassphrase(passphrase);
        byte[] salt = decode(envelope.getString("salt"));
        byte[] iv = decode(envelope.getString("iv"));
        byte[] ciphertext = decode(envelope.getString("ciphertext"));
        if (salt.length != SALT_BYTES || iv.length != IV_BYTES || ciphertext.length < 16) {
            throw new IllegalArgumentException("The encrypted backup envelope is damaged.");
        }
        try {
            return crypt(Cipher.DECRYPT_MODE, ciphertext, passphrase, salt, iv,
                    aad(encode(salt), encode(iv)));
        } finally {
            Arrays.fill(salt, (byte) 0);
            Arrays.fill(iv, (byte) 0);
            Arrays.fill(ciphertext, (byte) 0);
        }
    }

    private static byte[] crypt(int mode, byte[] input, char[] passphrase,
                                byte[] salt, byte[] iv, byte[] aad) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(passphrase, salt, ITERATIONS, 256);
        byte[] keyBytes = null;
        try {
            keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(keyBytes, "AES"), new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(aad);
            return cipher.doFinal(input);
        } finally {
            spec.clearPassword();
            if (keyBytes != null) Arrays.fill(keyBytes, (byte) 0);
        }
    }

    private static byte[] aad(byte[] salt, byte[] iv) {
        String value = FORMAT + "|" + VERSION + "|" + ALGORITHM + "|" + KDF + "|" +
                ITERATIONS + "|" + new String(salt, StandardCharsets.US_ASCII) + "|" +
                new String(iv, StandardCharsets.US_ASCII);
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static void validatePassphrase(char[] passphrase) {
        if (passphrase == null || passphrase.length < 12)
            throw new IllegalArgumentException("Use a backup passphrase with at least 12 characters.");
    }

    private static byte[] encode(byte[] value) {
        return Base64.encode(value, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
    }

    private static byte[] decode(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_-]+"))
            throw new IllegalArgumentException("The encrypted backup contains invalid encoding.");
        return Base64.decode(value, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
    }
}