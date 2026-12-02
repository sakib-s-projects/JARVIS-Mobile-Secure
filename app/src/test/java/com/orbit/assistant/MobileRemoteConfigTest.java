package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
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

    private JSONObject liveSignedFixture() throws Exception {
        return new JSONObject("{\"schemaVersion\":1,\"configVersion\":1,"
                + "\"issuedAt\":\"2026-11-29T16:24:41.586Z\","
                + "\"expiresAt\":\"2026-12-06T16:24:41.586Z\","
                + "\"minimumAppVersionCode\":0,\"channel\":\"stable\","
                + "\"config\":{\"featureFlags\":{\"maintenanceNoticeEnabled\":false,"
                + "\"remoteConfigStatusVisible\":false},\"routingPolicy\":{\"fallbackAllowed\":true}},"
                + "\"signature\":\"K5+FWjl0D2jDAsib4QkPqQHcra0f7EfMy3vnwQA3Z5bxTLhlH0RpFXgiqCcrBKrKBQj9kQWgK+x7Veo4MRolM3hD29k/bRP0wwZLu75BJkXFPNjVga4ORTPTrGPoyW+THf4IvmuccaFFheLc4Kb0zvJGSzgIOQRdH2FX5SmsvV/9/PlBKCdPZ+wSjbyzNTjn+mDua6l9tC35tjMsnryjbHFS20k3Ev1rco5Se6qi/9fu50kzDnGGpXETojcN4xo7UbUpNLII6trTAuHQJUE98ETOyLsmqpmdka2yb91lCGouxIzIqsBhUfc3OkoCLsu6kk78GV9MCaGo6jZkBFTcUw==\"}");
    }

    @Test public void acceptsLiveSignedWorkerEnvelope() throws Exception {
        JSONObject value = liveSignedFixture();
        long now = 1795970400000L;
        assertTrue(MobileRemoteConfig.verifyEnvelope(value, now));
        assertFalse(MobileRemoteConfig.readBooleanFromEnvelope(
                value, "maintenanceNoticeEnabled", true, now));
        assertFalse(MobileRemoteConfig.readBooleanFromEnvelope(
                value, "remoteConfigStatusVisible", true, now));
        assertTrue(MobileRemoteConfig.readBooleanFromEnvelope(
                value, "fallbackAllowed", false, now));
    }

    @Test public void publicGetterReadsOnlyTheVerifiedCachedEnvelope() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "jarvis_mobile_remote_config", android.content.Context.MODE_PRIVATE);
        prefs.edit().putString("verified_payload", liveSignedFixture().toString()).commit();

        assertFalse(MobileRemoteConfig.getBoolean(context, "maintenanceNoticeEnabled", true));
        assertFalse(MobileRemoteConfig.getBoolean(context, "remoteConfigStatusVisible", true));
        assertTrue(MobileRemoteConfig.getBoolean(context, "fallbackAllowed", false));
        assertTrue(MobileRemoteConfig.getBoolean(context, "unknownRemoteKey", true));
    }

    @Test public void statusSummaryReportsOnlyVerifiedConfigVersion() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "jarvis_mobile_remote_config", android.content.Context.MODE_PRIVATE);
        prefs.edit().putString("verified_payload", liveSignedFixture().toString()).commit();
        assertEquals("Signed remote configuration verified (v1)",
                MobileRemoteConfig.getStatusSummary(context));
        prefs.edit().clear().commit();
        assertEquals("Built-in defaults active", MobileRemoteConfig.getStatusSummary(context));
    }

    @Test public void rejectsTamperedLiveSignedEnvelope() throws Exception {
        JSONObject value = liveSignedFixture();
        value.getJSONObject("config").getJSONObject("routingPolicy").put("fallbackAllowed", false);
        assertFalse(MobileRemoteConfig.verifyEnvelope(value, 1795970400000L));
    }

    @Test public void rejectsUnsignedOrInvalidSignaturePayload() throws Exception {
        assertFalse(MobileRemoteConfig.verifyEnvelope(payload(), 1795910400000L));
    }

    @Test public void rejectsUnknownRemoteFieldsBeforeSignatureAcceptance() throws Exception {
        JSONObject value = payload();
        value.getJSONObject("config").getJSONObject("featureFlags").put("runCode", true);
        assertFalse(MobileRemoteConfig.verifyEnvelope(value, 1795910400000L));
    }

    @Test public void envelopeAllowlistRejectsUnknownFields() throws Exception {
        JSONObject value = payload().put("unexpected", true);
        assertFalse(MobileRemoteConfig.onlyKeys(value, "schemaVersion", "configVersion",
                "issuedAt", "expiresAt", "minimumAppVersionCode", "channel", "config", "signature"));
    }

    @Test public void configAllowlistRejectsUnknownTopLevelFields() throws Exception {
        JSONObject config = payload().getJSONObject("config").put("unexpectedPolicy", new JSONObject());
        assertFalse(MobileRemoteConfig.onlyKeys(config, "featureFlags", "routingPolicy"));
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

    @Test public void expiredCachedEnvelopeFallsBackToBuiltInDefaults() throws Exception {
        JSONObject expired = liveSignedFixture();
        expired.put("expiresAt", "2026-11-28T00:00:00.000Z");
        long now = 1795970400000L;
        assertFalse(MobileRemoteConfig.verifyEnvelope(expired, now));
        assertFalse(MobileRemoteConfig.readBooleanFromEnvelope(
                expired, "maintenanceNoticeEnabled", false, now));
        assertTrue(MobileRemoteConfig.readBooleanFromEnvelope(
                expired, "fallbackAllowed", true, now));
    }

    @Test public void corruptedCachedEnvelopeNeverEnablesRemoteFlags() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "jarvis_mobile_remote_config", android.content.Context.MODE_PRIVATE);
        JSONObject tampered = liveSignedFixture();
        tampered.getJSONObject("config").getJSONObject("featureFlags")
                .put("maintenanceNoticeEnabled", true);
        prefs.edit().putString("verified_payload", tampered.toString()).commit();

        assertFalse(MobileRemoteConfig.getBoolean(context, "maintenanceNoticeEnabled", false));
        assertTrue(MobileRemoteConfig.getBoolean(context, "fallbackAllowed", true));
        assertEquals("Built-in defaults active", MobileRemoteConfig.getStatusSummary(context));
    }

    @Test public void malformedCachedEnvelopeUsesDefaultsWithoutCrashing() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "jarvis_mobile_remote_config", android.content.Context.MODE_PRIVATE);
        prefs.edit().putString("verified_payload", "{not-json").commit();

        assertFalse(MobileRemoteConfig.getBoolean(context, "maintenanceNoticeEnabled", false));
        assertTrue(MobileRemoteConfig.getBoolean(context, "fallbackAllowed", true));
        assertEquals("Built-in defaults active", MobileRemoteConfig.getStatusSummary(context));
    }

    @Test public void rejectsWrongTypedAllowlistedValue() throws Exception {
        JSONObject value = payload();
        value.getJSONObject("config").getJSONObject("featureFlags")
                .put("maintenanceNoticeEnabled", "true");
        assertFalse(MobileRemoteConfig.verifyEnvelope(value, 1795910400000L));
    }

    @Test public void strictIntegerValidationRejectsStringsBooleansFractionsAndOverflow() throws Exception {
        for (Object invalid : new Object[] {"1", true, 1.5d, -1, 2147483648L}) {
            JSONObject value = new JSONObject().put("version", invalid);
            assertFalse("must reject " + invalid,
                    MobileRemoteConfig.isIntegerInRange(value, "version", 1, Integer.MAX_VALUE));
        }
        assertTrue(MobileRemoteConfig.isIntegerInRange(
                new JSONObject().put("version", 1), "version", 1, Integer.MAX_VALUE));
        assertTrue(MobileRemoteConfig.isIntegerInRange(
                new JSONObject().put("version", 1.0d), "version", 1, Integer.MAX_VALUE));
        assertFalse(MobileRemoteConfig.isIntegerInRange(
                new JSONObject().put("version", 1), "missing", 0, Integer.MAX_VALUE));
    }

    @Test public void rejectsNonIntegerOrOutOfRangeVersionFields() throws Exception {
        long now = 1795910400000L;

        JSONObject schemaString = payload().put("schemaVersion", "1");
        assertFalse(MobileRemoteConfig.verifyEnvelope(schemaString, now));
        JSONObject schemaDecimal = payload().put("schemaVersion", 1.0d);
        assertFalse(MobileRemoteConfig.verifyEnvelope(schemaDecimal, now));

        JSONObject configString = payload().put("configVersion", "1");
        assertFalse(MobileRemoteConfig.verifyEnvelope(configString, now));
        JSONObject configDecimal = payload().put("configVersion", 1.5d);
        assertFalse(MobileRemoteConfig.verifyEnvelope(configDecimal, now));
        JSONObject configZero = payload().put("configVersion", 0);
        assertFalse(MobileRemoteConfig.verifyEnvelope(configZero, now));
        JSONObject configNegative = payload().put("configVersion", -1);
        assertFalse(MobileRemoteConfig.verifyEnvelope(configNegative, now));

        JSONObject minimumString = payload().put("minimumAppVersionCode", "0");
        assertFalse(MobileRemoteConfig.verifyEnvelope(minimumString, now));
        JSONObject minimumDecimal = payload().put("minimumAppVersionCode", 0.5d);
        assertFalse(MobileRemoteConfig.verifyEnvelope(minimumDecimal, now));
        JSONObject minimumNegative = payload().put("minimumAppVersionCode", -1);
        assertFalse(MobileRemoteConfig.verifyEnvelope(minimumNegative, now));
    }

    @Test public void acceptsIntegralLongVersionFieldsWithinIntRange() throws Exception {
        JSONObject value = payload()
                .put("schemaVersion", Long.valueOf(1L))
                .put("configVersion", Long.valueOf(1L))
                .put("minimumAppVersionCode", Long.valueOf(0L));
        assertEquals(Integer.valueOf(1), MobileRemoteConfig.strictInt(value, "schemaVersion"));
        assertEquals(Integer.valueOf(1), MobileRemoteConfig.strictInt(value, "configVersion"));
        assertEquals(Integer.valueOf(0), MobileRemoteConfig.strictInt(value, "minimumAppVersionCode"));
        value.put("configVersion", Long.MAX_VALUE);
        assertEquals(null, MobileRemoteConfig.strictInt(value, "configVersion"));
    }


    @Test public void malformedCachedVersionDoesNotBlockVerifiedRefresh() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "jarvis_mobile_remote_config", android.content.Context.MODE_PRIVATE);
        prefs.edit().putString("verified_payload", new JSONObject()
                .put("configVersion", "2")
                .put("issuedAt", "2026-11-29T10:00:00.000Z").toString()).commit();
        JSONObject incoming = new JSONObject().put("configVersion", 1)
                .put("issuedAt", "2026-11-29T11:00:00.000Z");
        assertTrue(MobileRemoteConfig.isNotRollback(incoming, prefs));
    }

}
