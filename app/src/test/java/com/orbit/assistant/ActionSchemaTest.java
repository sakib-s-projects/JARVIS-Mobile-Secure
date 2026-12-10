package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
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

        JSONObject unknownEnvelopeField = new JSONObject().put("type", "FLASHLIGHT")
                .put("params", new JSONObject().put("on", true))
                .put("executionMode", "skip-confirmation");
        JSONObject extraFieldReply = new JSONObject().put("text", "Plan")
                .put("actions", new JSONArray().put(valid).put(unknownEnvelopeField));
        assertTrue("unknown action-envelope fields must reject the complete plan",
                AssistantReply.fromJson(extraFieldReply).actions.isEmpty());

        JSONObject knownEnvelopeFields = new JSONObject().put("type", "SMS")
                .put("params", new JSONObject().put("number", "+8801712345678")
                        .put("body", "Meet at site"))
                .put("requiresConfirmation", false);
        JSONObject validEnvelopeReply = new JSONObject().put("text", "Plan")
                .put("actions", new JSONArray().put(knownEnvelopeFields));
        assertEquals("known envelope fields remain accepted and policy still forces confirmation",
                1, AssistantReply.fromJson(validEnvelopeReply).actions.size());
        assertTrue(AssistantReply.fromJson(validEnvelopeReply).actions.get(0).requiresConfirmation);
    }

    @Test public void sensitiveActionsAlwaysRequireConfirmationAndDirectExecutorCannotBypass() throws Exception {
        AssistantReply.Action sms = action("SMS",
                new JSONObject().put("number", "+8801712345678").put("body", "Meet at site"));
        AssistantReply.Action dial = action("DIAL",
                new JSONObject().put("number", "911"));
        AssistantReply.Action share = action("SHARE", new JSONObject().put("text", "private note"));
        AssistantReply.Action reminder = action("SET_REMINDER",
                new JSONObject().put("message", "Check site").put("triggerAtMillis", 1800000000000L));
        AssistantReply.Action copy = action("COPY", new JSONObject().put("text", "private note"));
        AssistantReply.Action calendar = action("ADD_CALENDAR_EVENTS",
                new JSONObject().put("events", new JSONArray().put(new JSONObject()
                        .put("title", "Site visit").put("date", "2027-01-15").put("allDay", true))));
        assertTrue(sms.requiresConfirmation);
        assertTrue("protected DIAL must require confirmation", dial.requiresConfirmation);
        assertTrue(EmergencyDialGuard.alwaysConfirms(dial.type, dial.params));
        assertTrue(share.requiresConfirmation);
        assertTrue("creating a local reminder changes persistent user data", reminder.requiresConfirmation);
        assertTrue("replacing clipboard contents changes user data", copy.requiresConfirmation);
        assertTrue(calendar.requiresConfirmation);

        DeviceActionExecutor.Result direct = DeviceActionExecutor.executeDetailed(
                RuntimeEnvironment.getApplication(), sms);
        assertEquals(DeviceActionExecutor.STATUS_CANCELLED, direct.status);
        assertFalse("a direct executor call must not open the SMS composer", direct.success);
        DeviceActionExecutor.Result calendarDirect = DeviceActionExecutor.executeDetailed(
                RuntimeEnvironment.getApplication(), calendar);
        assertEquals(DeviceActionExecutor.STATUS_CANCELLED, calendarDirect.status);
        assertFalse("a direct executor call must not write Calendar events", calendarDirect.success);

        AssistantReply.Action smsContact = action("SMS_CONTACT",
                new JSONObject().put("name", "Missing contact").put("body", "Do not send"));
        DeviceActionExecutor.Result smsContactDirect = DeviceActionExecutor.executeDetailed(
                RuntimeEnvironment.getApplication(), smsContact);
        DeviceActionExecutor.Result shareDirect = DeviceActionExecutor.executeDetailed(
                RuntimeEnvironment.getApplication(), share);
        DeviceActionExecutor.Result reminderDirect = DeviceActionExecutor.executeDetailed(
                RuntimeEnvironment.getApplication(), reminder);
        DeviceActionExecutor.Result copyDirect = DeviceActionExecutor.executeDetailed(
                RuntimeEnvironment.getApplication(), copy);
        assertEquals("SMS contact fallback cannot skip confirmation",
                DeviceActionExecutor.STATUS_CANCELLED, smsContactDirect.status);
        assertEquals("share fallback cannot skip confirmation",
                DeviceActionExecutor.STATUS_CANCELLED, shareDirect.status);
        assertEquals("direct reminder creation cannot skip confirmation",
                DeviceActionExecutor.STATUS_CANCELLED, reminderDirect.status);
        assertEquals("direct clipboard replacement cannot skip confirmation",
                DeviceActionExecutor.STATUS_CANCELLED, copyDirect.status);
        DeviceActionExecutor.Result protectedDialDirect = DeviceActionExecutor.executeDetailed(
                RuntimeEnvironment.getApplication(), dial);
        assertFalse("protected dial must not open a dialer without its number-bound grant",
                protectedDialDirect.success);
        assertNull("direct protected-action ingress must not start any external activity",
                Shadows.shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity());
    }


    @Test public void validatesEveryMainExecutorActionShapeAndRejectsRuntimeOnlyReminderFields() throws Exception {
        assertTrue(ActionSchema.isValid(action("OPEN_APP", new JSONObject().put("app", "Clock"))));
        assertTrue(ActionSchema.isValid(action("OPEN_INTERNET_PANEL", new JSONObject())));
        assertTrue(ActionSchema.isValid(action("OPEN_BLUETOOTH_SETTINGS", new JSONObject())));
        assertTrue(ActionSchema.isValid(action("SET_ALARM", new JSONObject().put("hour", 7).put("minute", 30))));
        assertTrue(ActionSchema.isValid(action("SET_REMINDER", new JSONObject()
                .put("message", "Site check").put("year", 2027).put("month", 2)
                .put("day", 28).put("hour", 9).put("minute", 15))));
        assertFalse("impossible calendar date", ActionSchema.isValid(action("SET_REMINDER", new JSONObject()
                .put("message", "Site check").put("year", 2027).put("month", 2)
                .put("day", 30).put("hour", 9).put("minute", 15))));
        assertFalse("partial date tuple", ActionSchema.isValid(action("SET_REMINDER", new JSONObject()
                .put("year", 2027).put("month", 2).put("hour", 9))));
        assertFalse("runtime reminder id is not provider input", ActionSchema.isValid(action("SET_REMINDER",
                new JSONObject().put("triggerAtMillis", 1800000000000L).put("reminderId", "internal"))));
        assertTrue("executor retry may retain its generated reminder id", ActionSchema.isValidForExecution(
                action("SET_REMINDER", new JSONObject().put("triggerAtMillis", 1800000000000L)
                        .put("reminderId", "internal"))));
        assertTrue(ActionSchema.isValid(action("CREATE_EVENT", new JSONObject()
                .put("beginMillis", 1800000000000L).put("endMillis", 1800003600000L))));
        assertFalse("event end must follow start", ActionSchema.isValid(action("CREATE_EVENT", new JSONObject()
                .put("beginMillis", 1800003600000L).put("endMillis", 1800000000000L))));
        assertTrue(ActionSchema.isValid(action("NAVIGATE", new JSONObject().put("query", "Dhaka airport"))));
        assertTrue(ActionSchema.isValid(action("DIAL_CONTACT", new JSONObject().put("name", "Site manager"))));
        assertTrue(ActionSchema.isValid(action("SMS_CONTACT", new JSONObject().put("name", "Site manager")
                .put("body", "Reached site"))));
        assertTrue(ActionSchema.isValid(action("SET_BRIGHTNESS", new JSONObject().put("percent", 45))));
        assertTrue(ActionSchema.isValid(action("SET_DND", new JSONObject().put("enabled", false))));
        assertTrue(ActionSchema.isValid(action("MEDIA_CONTROL", new JSONObject().put("command", "play"))));
        assertTrue(ActionSchema.isValid(action("SET_RINGER_MODE", new JSONObject().put("mode", "normal"))));
        assertTrue(ActionSchema.isValid(action("WEB_SEARCH", new JSONObject().put("query", "weather"))));
        assertTrue(ActionSchema.isValid(action("OPEN_URL", new JSONObject().put("url", "https://example.com"))));
        assertTrue(ActionSchema.isValid(action("SHARE", new JSONObject().put("text", "hello"))));
        assertTrue(ActionSchema.isValid(action("COPY", new JSONObject().put("text", "hello"))));
        assertFalse("executor type with noncanonical whitespace must reject",
                ActionSchema.isValid(action(" OPEN_SETTINGS ", new JSONObject())));
    }



    @Test public void confirmationGrantIsBoundToExactActionSnapshotAndIsOneShot() throws Exception {
        AssistantReply.Action approved = action("SMS",
                new JSONObject().put("number", "+8801712345678").put("body", "Approved"));
        ActionExecutionGrant grant = ActionExecutionGrant.issueAfterConfirmation(approved);
        assertTrue("the exact approved action may consume the grant once", grant.consumeFor(approved));
        assertFalse("the same grant cannot be replayed", grant.consumeFor(approved));

        AssistantReply.Action secondApproval = action("SMS",
                new JSONObject().put("number", "+8801712345678").put("body", "Approved"));
        ActionExecutionGrant snapshotGrant = ActionExecutionGrant.issueAfterConfirmation(secondApproval);
        AssistantReply.Action mutated = action("SMS",
                new JSONObject().put("number", "+8801712345678").put("body", "Changed after preview"));
        assertFalse("a grant cannot authorize params changed after preview", snapshotGrant.consumeFor(mutated));
        assertTrue("a mismatched attempt must not consume the exact original grant",
                snapshotGrant.consumeFor(secondApproval));
    }


    @Test public void everyMainActionRejectsUnknownParameterKeys() throws Exception {
        AssistantReply.Action[] validActions = {
                action("OPEN_SETTINGS", new JSONObject()),
                action("OPEN_INTERNET_PANEL", new JSONObject()),
                action("OPEN_BLUETOOTH_SETTINGS", new JSONObject()),
                action("OPEN_APP", new JSONObject().put("app", "Clock")),
                action("SET_TIMER", new JSONObject().put("seconds", 30)),
                action("SET_ALARM", new JSONObject().put("hour", 7).put("minute", 30)),
                action("SET_REMINDER", new JSONObject().put("triggerAtMillis", 1800000000000L)),
                action("CREATE_EVENT", new JSONObject().put("title", "Site visit")),
                action("ADD_CALENDAR_EVENTS", new JSONObject().put("events", new JSONArray()
                        .put(new JSONObject().put("title", "Site visit")
                                .put("date", "2027-02-28").put("allDay", true)))),
                action("NAVIGATE", new JSONObject().put("destination", "Dhaka")),
                action("DIAL", new JSONObject().put("number", "+8801712345678")),
                action("DIAL_CONTACT", new JSONObject().put("name", "Site manager")),
                action("SMS", new JSONObject().put("number", "+8801712345678")),
                action("SMS_CONTACT", new JSONObject().put("name", "Site manager")),
                action("SET_VOLUME", new JSONObject().put("percent", 50)),
                action("SET_BRIGHTNESS", new JSONObject().put("delta", -10)),
                action("SET_DND", new JSONObject().put("enabled", false)),
                action("MEDIA_CONTROL", new JSONObject().put("command", "PAUSE")),
                action("SET_RINGER_MODE", new JSONObject().put("mode", "normal")),
                action("WEB_SEARCH", new JSONObject().put("query", "weather")),
                action("OPEN_URL", new JSONObject().put("url", "https://example.com")),
                action("SHARE", new JSONObject().put("text", "site update")),
                action("COPY", new JSONObject().put("text", "site update")),
                action("FLASHLIGHT", new JSONObject().put("on", false))
        };
        for (AssistantReply.Action valid : validActions) {
            assertTrue("valid baseline rejected: " + valid.type, ActionSchema.isValid(valid));
            JSONObject withUnknown = new JSONObject(valid.params.toString())
                    .put("unexpected_parameter", "must reject");
            assertFalse("unknown parameter accepted for " + valid.type,
                    ActionSchema.isValid(action(valid.type, withUnknown)));
        }
    }

    @Test public void acceptsSupportedHumanReadableReminderDestinationLabels() throws Exception {
        assertTrue(ActionSchema.isValid(action("SET_REMINDER", new JSONObject()
                .put("triggerAtMillis", 1800000000000L).put("destination", "Samsung Reminder"))));
        assertTrue(ActionSchema.isValid(action("SET_REMINDER", new JSONObject()
                .put("triggerAtMillis", 1800000000000L).put("destination", "Orbit Reminders"))));
        assertFalse(ActionSchema.isValid(action("SET_REMINDER", new JSONObject()
                .put("triggerAtMillis", 1800000000000L).put("destination", "Unknown app"))));
    }


    @Test public void rejectsInvalidMainActionParametersAcrossExecutorRoutes() throws Exception {
        assertFalse(ActionSchema.isValid(action("OPEN_APP", new JSONObject().put("app", " "))));
        assertFalse(ActionSchema.isValid(action("SET_TIMER", new JSONObject().put("seconds", 0))));
        assertFalse(ActionSchema.isValid(action("SET_TIMER", new JSONObject().put("seconds", 604801))));
        assertFalse(ActionSchema.isValid(action("SET_ALARM", new JSONObject().put("hour", 8))));
        assertFalse(ActionSchema.isValid(action("NAVIGATE", new JSONObject().put("query", " "))));
        assertFalse(ActionSchema.isValid(action("DIAL", new JSONObject().put("number", "+8801")
                .put("unexpected", true))));
        assertFalse(ActionSchema.isValid(action("SMS_CONTACT", new JSONObject().put("name", " ")
                .put("body", "Hi"))));
        assertFalse(ActionSchema.isValid(action("SET_BRIGHTNESS", new JSONObject().put("delta", 101))));
        assertFalse(ActionSchema.isValid(action("SET_DND", new JSONObject().put("enabled", "false"))));
        assertFalse(ActionSchema.isValid(action("MEDIA_CONTROL", new JSONObject().put("command", 1))));
        assertFalse(ActionSchema.isValid(action("SET_RINGER_MODE", new JSONObject().put("mode", true))));
        assertFalse(ActionSchema.isValid(action("WEB_SEARCH", new JSONObject().put("query", " "))));
        assertFalse(ActionSchema.isValid(action("SHARE", new JSONObject().put("text", "x")
                .put("targetPackage", "com.example"))));
        assertFalse(ActionSchema.isValid(action("FLASHLIGHT", new JSONObject().put("on", 1))));
    }

    @Test public void calendarEventSchemaRejectsMalformedEventFieldsAndOversizedBatch() throws Exception {
        JSONObject validEvent = new JSONObject().put("title", "Site inspection")
                .put("date", "2027-02-28").put("allDay", true);
        assertTrue(ActionSchema.isValid(action("ADD_CALENDAR_EVENTS",
                new JSONObject().put("events", new JSONArray().put(validEvent)))));
        JSONObject badFlag = new JSONObject(validEvent.toString()).put("allDay", "true");
        assertFalse(ActionSchema.isValid(action("ADD_CALENDAR_EVENTS",
                new JSONObject().put("events", new JSONArray().put(badFlag)))));
        JSONObject badDuration = new JSONObject(validEvent.toString()).put("durationMinutes", 0);
        assertFalse(ActionSchema.isValid(action("ADD_CALENDAR_EVENTS",
                new JSONObject().put("events", new JSONArray().put(badDuration)))));
        assertFalse(ActionSchema.isValid(action("ADD_CALENDAR_EVENTS",
                new JSONObject().put("events", new JSONArray().put(new JSONObject()
                        .put("title", "Missing date"))))));
    }

    @Test public void knownMainExecutorTypesAreAllExplicitlySchemaCovered() {
        String[] executorTypes = {"OPEN_SETTINGS", "OPEN_APP", "SET_TIMER", "SET_ALARM",
                "SET_REMINDER", "CREATE_EVENT", "ADD_CALENDAR_EVENTS", "NAVIGATE", "DIAL",
                "DIAL_CONTACT", "SMS", "SMS_CONTACT", "SET_VOLUME", "SET_BRIGHTNESS",
                "SET_DND", "MEDIA_CONTROL", "SET_RINGER_MODE", "OPEN_INTERNET_PANEL",
                "OPEN_BLUETOOTH_SETTINGS", "WEB_SEARCH", "OPEN_URL", "SHARE", "COPY", "FLASHLIGHT"};
        for (String type : executorTypes) {
            assertTrue("missing explicit schema route: " + type, ActionSchema.isKnownType(type));
        }
    }

    @Test public void routineActionsStillUseTheirRestrictedCatalog() throws Exception {
        assertTrue(ActionSchema.isValid(action(RoutineActionCatalog.SET_VOLUME,
                new JSONObject().put("percent", 50))));
        assertFalse(ActionSchema.isValid(action(RoutineActionCatalog.SET_VOLUME,
                new JSONObject().put("percent", 50).put("unexpected", "field"))));
        assertFalse(ActionSchema.isValid(action(RoutineActionCatalog.IF_CONDITION,
                new JSONObject().put("mode", "arbitrary"))));
    }

    @Test public void executorFallbackParametersCannotBeMaskedByEmptyPreferredKeys() throws Exception {
        assertFalse("empty app must not mask package fallback", ActionSchema.isValid(action(
                "OPEN_APP", new JSONObject().put("app", "").put("package", "Clock"))));
        assertTrue(ActionSchema.isValid(action("OPEN_APP", new JSONObject().put("package", "Clock"))));
        assertFalse("empty query must not mask destination fallback", ActionSchema.isValid(action(
                "NAVIGATE", new JSONObject().put("query", "").put("destination", "Dhaka"))));
        assertTrue(ActionSchema.isValid(action("NAVIGATE", new JSONObject().put("destination", "Dhaka"))));
    }

    @Test public void closedExecutorVocabulariesAreValidatedAtSchemaBoundary() throws Exception {
        for (String command : new String[]{"PLAY", "RESUME", "PAUSE", "PLAY_PAUSE", "TOGGLE",
                "NEXT", "NEXT_TRACK", "SKIP", "PREVIOUS", "PREVIOUS_TRACK", "BACK"}) {
            assertTrue("supported media command: " + command, ActionSchema.isValid(action(
                    "MEDIA_CONTROL", new JSONObject().put("command", command))));
        }
        assertFalse("unknown media command", ActionSchema.isValid(action(
                "MEDIA_CONTROL", new JSONObject().put("command", "SEEK_30_SECONDS"))));
        for (String mode : new String[]{"normal", "ring", "ringer", "sound", "loud",
                "vibrate", "vibration", "silent", "mute", "muted", "off"}) {
            assertTrue("supported ringer mode: " + mode, ActionSchema.isValid(action(
                    "SET_RINGER_MODE", new JSONObject().put("mode", mode))));
        }
        assertFalse("unknown ringer mode", ActionSchema.isValid(action(
                "SET_RINGER_MODE", new JSONObject().put("mode", "airplane"))));
    }

    @Test public void reminderRepeatAndCalendarSourceUrlUseExecutorSupportedValues() throws Exception {
        JSONObject base = new JSONObject().put("message", "Site check")
                .put("triggerAtMillis", 1800000000000L);
        for (String repeat : new String[]{"", "none", "once", "daily", "weekly"}) {
            JSONObject p = new JSONObject(base.toString()).put("repeat", repeat);
            assertTrue("supported reminder repeat: " + repeat,
                    ActionSchema.isValid(action("SET_REMINDER", p)));
        }
        assertFalse("unsupported repeat must reject instead of failing after dispatch",
                ActionSchema.isValid(action("SET_REMINDER",
                        new JSONObject(base.toString()).put("repeat", "monthly"))));
        assertTrue("Samsung receives its own bounded recurrence vocabulary",
                ActionSchema.isValid(action("SET_REMINDER",
                        new JSONObject(base.toString()).put("destination", "samsung")
                                .put("repeat", "every 2 weeks"))));

        JSONObject safeEvent = new JSONObject().put("title", "Site inspection")
                .put("date", "2027-02-28").put("allDay", true)
                .put("sourceUrl", "https://example.com/event");
        assertTrue(ActionSchema.isValid(action("ADD_CALENDAR_EVENTS",
                new JSONObject().put("events", new JSONArray().put(safeEvent)))));
        JSONObject unsafeEvent = new JSONObject(safeEvent.toString()).put("sourceUrl", "http://example.com");
        assertFalse("non-HTTPS source links must not be silently discarded",
                ActionSchema.isValid(action("ADD_CALENDAR_EVENTS",
                        new JSONObject().put("events", new JSONArray().put(unsafeEvent)))));
    }


    @Test public void validatesExecutorParameterTypesRangesAndCrossFieldContracts() throws Exception {
        assertFalse(ActionSchema.isValid(action("OPEN_APP", new JSONObject().put("app", 7))));
        assertFalse(ActionSchema.isValid(action("SET_TIMER", new JSONObject().put("seconds", "30"))));
        assertFalse(ActionSchema.isValid(action("SET_ALARM", new JSONObject()
                .put("hour", 24).put("minute", 0))));
        assertFalse(ActionSchema.isValid(action("SET_REMINDER", new JSONObject()
                .put("triggerAtMillis", "1800000000000"))));
        assertFalse(ActionSchema.isValid(action("SET_REMINDER", new JSONObject()
                .put("year", 2027).put("month", 2).put("day", 28).put("hour", 9))));
        assertFalse(ActionSchema.isValid(action("CREATE_EVENT", new JSONObject()
                .put("title", "Site visit").put("beginMillis", "1800000000000"))));
        assertFalse(ActionSchema.isValid(action("ADD_CALENDAR_EVENTS", new JSONObject()
                .put("events", new JSONArray().put(new JSONObject().put("title", "Visit")
                        .put("date", "2027-02-28").put("timezone", "Not/AZone"))))));
        assertFalse(ActionSchema.isValid(action("NAVIGATE", new JSONObject().put("query", 12))));
        assertFalse(ActionSchema.isValid(action("DIAL", new JSONObject().put("number", 911))));
        assertFalse(ActionSchema.isValid(action("DIAL_CONTACT", new JSONObject().put("name", true))));
        assertFalse(ActionSchema.isValid(action("SMS", new JSONObject()
                .put("number", "+8801712345678").put("body", false))));
        assertFalse(ActionSchema.isValid(action("SMS_CONTACT", new JSONObject()
                .put("name", "Site manager").put("body", new JSONArray()))));
        assertFalse(ActionSchema.isValid(action("SET_VOLUME", new JSONObject()
                .put("percent", 50).put("delta", -5))));
        assertFalse(ActionSchema.isValid(action("SET_BRIGHTNESS", new JSONObject().put("delta", 1.5))));
        assertFalse(ActionSchema.isValid(action("SET_DND", new JSONObject().put("enabled", 1))));
        assertFalse(ActionSchema.isValid(action("MEDIA_CONTROL", new JSONObject().put("command", "SEEK"))));
        assertFalse(ActionSchema.isValid(action("SET_RINGER_MODE", new JSONObject().put("mode", "airplane"))));
        assertFalse(ActionSchema.isValid(action("WEB_SEARCH", new JSONObject().put("query", " "))));
        assertFalse(ActionSchema.isValid(action("OPEN_URL", new JSONObject().put("url", "javascript:alert(1)"))));
        assertFalse(ActionSchema.isValid(action("SHARE", new JSONObject().put("text", 10))));
        assertFalse(ActionSchema.isValid(action("COPY", new JSONObject().put("text", new JSONObject()))));
        assertFalse(ActionSchema.isValid(action("FLASHLIGHT", new JSONObject().put("on", "true"))));
    }

    @Test public void resolvedContactDialUsesExactNumberAndProtectedNumberConfirmation() throws Exception {
        AssistantReply.Action resolved = DeviceActionExecutor.resolvedContactDialAction("9-1-1");
        assertEquals("DIAL", resolved.type);
        assertEquals("9-1-1", resolved.params.optString("number"));
        assertTrue("a resolved protected contact number must become a protected DIAL",
                EmergencyDialGuard.isProtectedDialAction(resolved));
        assertTrue("resolved protected contact dial must require confirmation",
                resolved.requiresConfirmation);
        assertTrue("the confirmation preview must show the exact resolved number",
                ActionConfirmationPreview.describe(resolved).contains("number: 9-1-1"));

        AssistantReply.Action ordinary = DeviceActionExecutor.resolvedContactDialAction("+8801712345678");
        assertFalse("ordinary contact numbers do not need the emergency-number gate",
                ordinary.requiresConfirmation);
    }

    @Test public void mandatoryConfirmationClassificationCannotBeDisabledByIngressFlag() throws Exception {
        AssistantReply.Action[] protectedActions = {
                action("SMS", new JSONObject().put("number", "+8801712345678").put("body", "Confirm")),
                action("SMS_CONTACT", new JSONObject().put("name", "Site manager").put("body", "Confirm")),
                action("SHARE", new JSONObject().put("text", "private note")),
                action("SET_REMINDER", new JSONObject().put("message", "Check site")
                        .put("triggerAtMillis", 1800000000000L)),
                action("COPY", new JSONObject().put("text", "replace clipboard")),
                action("ADD_CALENDAR_EVENTS", new JSONObject().put("events", new JSONArray()
                        .put(new JSONObject().put("title", "Site visit")
                                .put("date", "2027-02-28").put("allDay", true)))),
                action("DIAL", new JSONObject().put("number", "9-1-1")),
                action("DIAL", new JSONObject().put("number", "988"))
        };
        for (AssistantReply.Action protectedAction : protectedActions) {
            assertTrue("confirmation must be mandatory for " + protectedAction.type
                    + " " + protectedAction.params, protectedAction.requiresConfirmation);
        }

        // CREATE_EVENT opens Android's event composer for the user to review/save; unlike
        // ADD_CALENDAR_EVENTS it does not write directly to the Calendar provider.
        assertFalse(action("CREATE_EVENT", new JSONObject().put("title", "Site visit"))
                .requiresConfirmation);
        assertTrue("COPY replaces existing clipboard data and must be previewed",
                action("COPY", new JSONObject().put("text", "ordinary text")).requiresConfirmation);
    }

}
