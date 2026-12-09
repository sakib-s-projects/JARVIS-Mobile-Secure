package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.RuntimeEnvironment;

/** Shared main-action schema regressions; restricted Local and Routine catalogs stay independent. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class ActionSchemaTest {
    private static AssistantReply.Action action(String type, JSONObject params) {
        return new AssistantReply.Action(type, params, false);
    }

    @Test public void acceptsRepresentativeExistingMainActions() throws Exception {
        assertTrue(ActionSchema.isValid(action("FLASHLIGHT", new JSONObject().put("on", true))));
        assertTrue(ActionSchema.isValid(action("SET_VOLUME", new JSONObject().put("percent", 35))));
        assertTrue(ActionSchema.isValid(action("SET_VOLUME", new JSONObject().put("delta", -10))));
        assertTrue(ActionSchema.isValid(action("SET_TIMER",
                new JSONObject().put("seconds", 90).put("label", "Tea"))));
        assertTrue(ActionSchema.isValid(action("OPEN_SETTINGS", new JSONObject())));
        assertTrue(ActionSchema.isValid(action("SMS",
                new JSONObject().put("number", "+8801712345678").put("body", "Hello"))));
        assertTrue(ActionSchema.isValid(action("DIAL",
                new JSONObject().put("number", "+8801712345678"))));
        assertTrue(ActionSchema.isValid(action("CREATE_EVENT",
                new JSONObject().put("title", "Site visit").put("beginMillis", 1800000000000L))));
        assertTrue(ActionSchema.isValid(action("SET_REMINDER",
                new JSONObject().put("message", "Check site").put("triggerAtMillis", 1800000000000L))));
    }

    @Test public void rejectsUnknownTypesAndEnginePolicyFields() throws Exception {
        assertFalse(ActionSchema.isValid(action("DELETE_ALL_DATA", new JSONObject())));
        assertFalse(ActionSchema.isValid(action("FLASHLIGHT",
                new JSONObject().put("on", true).put("continueOnFailure", true))));
        assertFalse(ActionSchema.isValid(action("SMS",
                new JSONObject().put("number", "123").put("body", "Hi")
                        .put("intent", "android.intent.action.CALL"))));
    }

    @Test public void rejectsWrongTypesAndOutOfRangeValues() throws Exception {
        assertFalse(ActionSchema.isValid(action("SET_VOLUME",
                new JSONObject().put("percent", "90"))));
        assertFalse(ActionSchema.isValid(action("SET_VOLUME",
                new JSONObject().put("percent", 90).put("delta", 5))));
        assertFalse(ActionSchema.isValid(action("SET_ALARM",
                new JSONObject().put("hour", 24).put("minute", 0))));
        assertFalse(ActionSchema.isValid(action("FLASHLIGHT",
                new JSONObject().put("on", "true"))));
        assertFalse(ActionSchema.isValid(action("OPEN_URL",
                new JSONObject().put("url", "javascript:alert(1)"))));
    }

    @Test public void providerJsonRejectsWholeBatchWhenAnyActionIsInvalid() throws Exception {
        JSONObject valid = new JSONObject().put("type", "FLASHLIGHT")
                .put("params", new JSONObject().put("on", true));
        JSONObject invalid = new JSONObject().put("type", "DELETE_ALL_DATA")
                .put("params", new JSONObject());
        JSONObject reply = new JSONObject().put("text", "Plan")
                .put("actions", new JSONArray().put(valid).put(invalid));
        assertTrue(AssistantReply.fromJson(reply).actions.isEmpty());
    }

    @Test public void providerJsonAcceptsFullyValidBatchAndRejectsMalformedEntry() throws Exception {
        JSONObject valid = new JSONObject().put("type", "FLASHLIGHT")
                .put("params", new JSONObject().put("on", true));
        JSONObject reply = new JSONObject().put("text", "Plan")
                .put("actions", new JSONArray().put(valid));
        assertTrue(AssistantReply.fromJson(reply).actions.size() == 1);

        JSONObject malformed = new JSONObject().put("text", "Plan")
                .put("actions", new JSONArray().put(valid).put("not-an-action"));
        assertTrue(AssistantReply.fromJson(malformed).actions.isEmpty());
    }

    @Test public void sensitiveActionsAlwaysRequireConfirmationAndDirectExecutorCannotBypass() throws Exception {
        AssistantReply.Action sms = action("SMS",
                new JSONObject().put("number", "+8801712345678").put("body", "Meet at site"));
        AssistantReply.Action dial = action("DIAL",
                new JSONObject().put("number", "+8801712345678"));
        AssistantReply.Action share = action("SHARE", new JSONObject().put("text", "private note"));
        AssistantReply.Action calendar = action("ADD_CALENDAR_EVENTS",
                new JSONObject().put("events", new JSONArray().put(new JSONObject()
                        .put("title", "Site visit").put("date", "2027-01-15").put("allDay", true))));
        assertTrue(sms.requiresConfirmation);
        assertFalse("DIAL is protected by its dedicated number-bound guard", dial.requiresConfirmation);
        assertTrue(EmergencyDialGuard.alwaysConfirms(dial.type, dial.params));
        assertTrue(share.requiresConfirmation);
        assertTrue(calendar.requiresConfirmation);

        DeviceActionExecutor.Result direct = DeviceActionExecutor.executeDetailed(
                RuntimeEnvironment.getApplication(), sms);
        assertEquals(DeviceActionExecutor.STATUS_CANCELLED, direct.status);
        assertFalse("a direct executor call must not open the SMS composer", direct.success);
        DeviceActionExecutor.Result calendarDirect = DeviceActionExecutor.executeDetailed(
                RuntimeEnvironment.getApplication(), calendar);
        assertEquals(DeviceActionExecutor.STATUS_CANCELLED, calendarDirect.status);
        assertFalse("a direct executor call must not write Calendar events", calendarDirect.success);
    }

    @Test public void routineActionsStillUseTheirRestrictedCatalog() throws Exception {
        assertTrue(ActionSchema.isValid(action(RoutineActionCatalog.SET_VOLUME,
                new JSONObject().put("percent", 50))));
        assertFalse(ActionSchema.isValid(action(RoutineActionCatalog.SET_VOLUME,
                new JSONObject().put("percent", 50).put("unexpected", "field"))));
        assertFalse(ActionSchema.isValid(action(RoutineActionCatalog.IF_CONDITION,
                new JSONObject().put("mode", "arbitrary"))));
    }
}
