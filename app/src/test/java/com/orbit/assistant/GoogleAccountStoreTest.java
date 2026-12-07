package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotNull;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@RunWith(RobolectricTestRunner.class)
public final class GoogleAccountStoreTest {
    private static String token(JSONObject claims) throws Exception {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(claims.toString().getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + ".signature";
    }

    @Test public void acceptsVerifiedGoogleIdentityClaimsForPostServerVerificationStorage() throws Exception {
        GoogleAccountStore.Identity identity = GoogleAccountStore.decodeIdentity(
                token(new JSONObject()
                        .put("sub", "108123456789012345678")
                        .put("email", "jarvis.user@example.com")
                        .put("email_verified", true)));
        assertNotNull(identity);
        assertEquals("108123456789012345678", identity.subject);
        assertEquals("jarvis.user@example.com", identity.email);
    }

    @Test public void rejectsUnverifiedEmailAndInvalidSubject() throws Exception {
        assertNull(GoogleAccountStore.decodeIdentity(token(new JSONObject()
                .put("sub", "108123456789012345678")
                .put("email", "jarvis.user@example.com")
                .put("email_verified", false))));
        assertNull(GoogleAccountStore.decodeIdentity(token(new JSONObject()
                .put("sub", "not-a-google-subject")
                .put("email", "jarvis.user@example.com")
                .put("email_verified", true))));
    }

    @Test public void rejectsMissingEmailMalformedJwtAndOversizedToken() throws Exception {
        assertNull(GoogleAccountStore.decodeIdentity(token(new JSONObject()
                .put("sub", "108123456789012345678")
                .put("email_verified", true))));
        assertNull(GoogleAccountStore.decodeIdentity("not-a-jwt"));
        assertNull(GoogleAccountStore.decodeIdentity("x".repeat(16385)));
    }
}
