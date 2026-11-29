package com.orbit.assistant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class MobileRemoteConfigTest {
    private JSONObject payload() throws Exception {
        JSONObject flags = new JSONObject()
                .put("maintenanceNoticeEnabled", false)
                .put("remoteConfigStatusVisible", false);
        JSONObject routing = new JSONObject().put("fallbackAllowed", true);
        JSONObject config = new JSONObject().put("featureFlags", flags).put("routingPolicy", routing);
        return new JSONObject()
                .put("schemaVersion", 1)
                .put("configVersion", 1)
                .put("issuedAt", "2026-11-29T00:00:00.000Z")
                .put("expiresAt", "2026-12-06T00:00:00.000Z")
                .put("minimumAppVersionCode", 0)
                .put("channel", "stable")
                .put("config", config)
                .put("signature", "AA==");
    }

    @Test public void rejectsUnsignedOrInvalidSignaturePayload() throws Exception {
        assertFalse(MobileRemoteConfig.verifyEnvelope(payload(), 1795910400000L));
    }

    @Test public void rejectsUnknownRemoteFieldsBeforeSignatureAcceptance() throws Exception {
        JSONObject value = payload();
        value.getJSONObject("config").getJSONObject("featureFlags").put("runCode", true);
        assertFalse(MobileRemoteConfig.verifyEnvelope(value, 1795910400000L));
    }

    @Test public void rejectsExpiredPayload() throws Exception {
        JSONObject value = payload();
        value.put("expiresAt", "2026-11-28T00:00:00.000Z");
        assertFalse(MobileRemoteConfig.verifyEnvelope(value, 1795910400000L));
    }

    @Test public void rejectsUnsupportedSchemaAndChannel() throws Exception {
        JSONObject schema = payload().put("schemaVersion", 2);
        assertFalse(MobileRemoteConfig.verifyEnvelope(schema, 1795910400000L));
        JSONObject channel = payload().put("channel", "production");
        assertFalse(MobileRemoteConfig.verifyEnvelope(channel, 1795910400000L));
    }

    @Test public void rejectsTamperedCachedEnvelopeAndUsesFallback() throws Exception {
        JSONObject value = payload();
        value.getJSONObject("config").getJSONObject("featureFlags")
                .put("maintenanceNoticeEnabled", true);
        assertFalse(MobileRemoteConfig.readBooleanFromEnvelope(
                value, "maintenanceNoticeEnabled", false, 1795910400000L));
        assertTrue(MobileRemoteConfig.readBooleanFromEnvelope(
                value, "fallbackAllowed", true, 1795910400000L));
    }

    @Test public void rejectsUnknownCachedSettingAndUsesFallback() throws Exception {
        assertTrue(MobileRemoteConfig.readBooleanFromEnvelope(
                payload(), "unrecognizedSetting", true, 1795910400000L));
    }

    @Test public void rejectsConfigVersionRollback() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "jarvis_mobile_remote_config", android.content.Context.MODE_PRIVATE);
        prefs.edit().putString("verified_payload", new JSONObject()
                .put("configVersion", 2)
                .put("issuedAt", "2026-11-29T10:00:00.000Z").toString()).commit();
        JSONObject older = new JSONObject().put("configVersion", 1)
                .put("issuedAt", "2026-11-29T11:00:00.000Z");
        assertFalse(MobileRemoteConfig.isNotRollback(older, prefs));
    }

    @Test public void rejectsOlderIssueTimeForSameConfigVersion() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "jarvis_mobile_remote_config", android.content.Context.MODE_PRIVATE);
        prefs.edit().putString("verified_payload", new JSONObject()
                .put("configVersion", 1)
                .put("issuedAt", "2026-11-29T12:00:00.000Z").toString()).commit();
        JSONObject replay = new JSONObject().put("configVersion", 1)
                .put("issuedAt", "2026-11-29T11:00:00.000Z");
        assertFalse(MobileRemoteConfig.isNotRollback(replay, prefs));
    }
}
