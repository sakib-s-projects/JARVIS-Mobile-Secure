package com.orbit.assistant;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29)
public final class DriveBackupCryptoTest {
    private static final char[] PASSPHRASE = "site-backup-secret-2026".toCharArray();

    @Test public void encryptedEnvelopeRoundTripsAcrossPortableFormat() throws Exception {
        byte[] original = "{\"reminders\":[{\"title\":\"Site inspection\"}]}".getBytes(StandardCharsets.UTF_8);
        JSONObject envelope = DriveBackupCrypto.encrypt(original, PASSPHRASE);
        assertEquals(DriveBackupCrypto.FORMAT, envelope.getString("format"));
        assertEquals(DriveBackupCrypto.ALGORITHM, envelope.getString("algorithm"));
        assertEquals(DriveBackupCrypto.KDF, envelope.getString("kdf"));
        assertFalse("plaintext must never be included", envelope.toString().contains("Site inspection"));
        assertArrayEquals(original, DriveBackupCrypto.decrypt(envelope, PASSPHRASE));
    }

    @Test public void wrongPassphraseFailsAuthenticationWithoutPlaintext() throws Exception {
        JSONObject envelope = DriveBackupCrypto.encrypt("private site data".getBytes(StandardCharsets.UTF_8), PASSPHRASE);
        try {
            DriveBackupCrypto.decrypt(envelope, "a-different-passphrase".toCharArray());
            fail("wrong passphrase must fail GCM authentication");
        } catch (javax.crypto.AEADBadTagException expected) {
            // Expected: authenticated decryption must never return unauthenticated plaintext.
        }
    }

    @Test public void rejectsPlaintextLargerThanDriveEnvelopeBudgetBeforeEncryption() throws Exception {
        byte[] tooLarge = new byte[DriveBackupCrypto.MAX_PLAINTEXT_BYTES + 1];
        try {
            DriveBackupCrypto.encrypt(tooLarge, "long-enough-passphrase".toCharArray());
            fail("Oversized Drive backup must be rejected before encryption");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("25 MiB"));
        }
    }

    @Test public void modifiedCiphertextIsRejected() throws Exception {
        JSONObject envelope = DriveBackupCrypto.encrypt("backup".getBytes(StandardCharsets.UTF_8), PASSPHRASE);
        String ciphertext = envelope.getString("ciphertext");
        char replacement = ciphertext.charAt(0) == 'A' ? 'B' : 'A';
        envelope.put("ciphertext", replacement + ciphertext.substring(1));
        try {
            DriveBackupCrypto.decrypt(envelope, PASSPHRASE);
            fail("modified ciphertext must fail authentication");
        } catch (javax.crypto.AEADBadTagException expected) {
            // Expected.
        }
    }

    @Test public void rejectsShortPassphraseAndUnknownIterations() throws Exception {
        try {
            DriveBackupCrypto.encrypt(new byte[]{1}, "short".toCharArray());
            fail("short passphrase must be refused");
        } catch (IllegalArgumentException expected) {
            // Expected.
        }
        JSONObject envelope = DriveBackupCrypto.encrypt(new byte[]{1, 2, 3}, PASSPHRASE);
        envelope.put("iterations", DriveBackupCrypto.ITERATIONS - 1);
        try {
            DriveBackupCrypto.decrypt(envelope, PASSPHRASE);
            fail("unknown KDF work factor must be refused");
        } catch (IllegalArgumentException expected) {
            // Expected.
        }
    }
}