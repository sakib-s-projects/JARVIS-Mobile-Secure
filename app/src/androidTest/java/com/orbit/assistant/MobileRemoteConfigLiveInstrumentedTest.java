package com.orbit.assistant;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@RunWith(AndroidJUnit4.class)
public final class MobileRemoteConfigLiveInstrumentedTest {
    @Test public void stagingEndpointReturnsConfigVerifiedByAndroidClient() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences prefs = context.getSharedPreferences(
                "jarvis_mobile_remote_config", Context.MODE_PRIVATE);
        assertTrue("Could not clear prior remote-config cache", prefs.edit().clear().commit());

        CountDownLatch verified = new CountDownLatch(1);
        MobileRemoteConfig.refresh(context, verified::countDown);

        assertTrue("Android client did not receive and verify the live staging response within 20 seconds",
                verified.await(20, TimeUnit.SECONDS));

        String cached = prefs.getString("verified_payload", null);
        assertNotNull("Verified envelope was not cached", cached);
        JSONObject envelope = new JSONObject(cached);
        assertTrue("Cached envelope no longer verifies",
                MobileRemoteConfig.verifyEnvelope(envelope, System.currentTimeMillis()));
        assertTrue("Status summary does not identify a verified config",
                MobileRemoteConfig.getStatusSummary(context)
                        .startsWith("Signed remote configuration verified (v"));
    }
}
