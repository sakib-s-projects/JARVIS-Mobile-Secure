package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public final class DriveBackupApiTest {
    private JSONObject validEnvelope() throws Exception {
        return new JSONObject()
                .put("format", DriveBackupCrypto.FORMAT)
                .put("version", DriveBackupCrypto.VERSION)
                .put("algorithm", DriveBackupCrypto.ALGORITHM)
                .put("kdf", DriveBackupCrypto.KDF)
                .put("iterations", DriveBackupCrypto.ITERATIONS)
                .put("salt", "MDEyMzQ1Njc4OWFiY2RlZg")
                .put("iv", "MDEyMzQ1Njc4OWFi")
                .put("ciphertext", "MDEyMzQ1Njc4OWFiY2RlZg");
    }

    @Test public void rejectsNonHttpsAndUrlWithPathOrCredentials() {
        for (String url : new String[]{"http://example.com", "https://user@example.com",
                "https://example.com/path", "https://example.com?token=secret"}) {
            try {
                new DriveBackupApi(url);
                fail("Unsafe endpoint accepted: " + url);
            } catch (IllegalArgumentException expected) { }
        }
    }

    @Test public void normalizesTrustedHttpsWorkerOrigin() {
        DriveBackupApi api = new DriveBackupApi("https://backup.example.workers.dev/");
        assertEquals("https://backup.example.workers.dev", api.baseUrlForTest());
    }

    @Test public void rejectsPlaintextAndMalformedEncryptedEnvelope() throws Exception {
        try {
            DriveBackupApi.validateEnvelope(new JSONObject().put("format", "jarvis-assistant-backup"));
            fail("Plaintext backup must never be accepted by Drive transport");
        } catch (IllegalArgumentException expected) { }
        JSONObject bad = validEnvelope().put("iv", "short");
        try {
            DriveBackupApi.validateEnvelope(bad);
            fail("Malformed envelope must be refused");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void acceptsOnlyCompleteEncryptedEnvelope() throws Exception {
        DriveBackupApi.validateEnvelope(validEnvelope());
    }
}
