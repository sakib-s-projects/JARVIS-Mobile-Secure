package com.orbit.assistant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Regression tests for untrusted fields that must not influence routine execution policy. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class RoutineActionCatalogSecurityTest {

    @Test public void routineRejectsContinueOnFailureOverride() throws Exception {
        JSONObject params = new JSONObject();
        params.put("percent", 40);
        params.put("continueOnFailure", true);

        AssistantReply.Action action =
                new AssistantReply.Action(RoutineActionCatalog.SET_VOLUME, params, false);

        assertFalse("routine schemas must reject engine-policy overrides",
                RoutineActionCatalog.isValid(action));
    }
    @Test public void routineRejectsCoercedOrFractionalNumericParameters() throws Exception {
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_VOLUME, new JSONObject().put("percent", "40"), false)));
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_VOLUME, new JSONObject().put("percent", 40.5), false)));
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_TIMER, new JSONObject().put("seconds", "60"), false)));
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_ALARM,
                new JSONObject().put("hour", 8.5).put("minute", 30), false)));
    }

    @Test public void routineAcceptsValidIntegerParameters() throws Exception {
        assertTrue(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_VOLUME, new JSONObject().put("percent", 40), false)));
        assertTrue(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_TIMER, new JSONObject().put("seconds", 60), false)));
        assertTrue(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_ALARM,
                new JSONObject().put("hour", 8).put("minute", 30), false)));
    }

    @Test public void routineRejectsUnknownConditionMode() throws Exception {
        JSONObject params = new JSONObject().put("mode", "arbitrary")
                .put("startMinute", 60).put("endMinute", 120).put("nextSteps", 1);
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.IF_CONDITION, params, false)));
    }

    @Test public void routineRejectsUnknownFieldsForEverySimpleAction() throws Exception {
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.FLASHLIGHT,
                new JSONObject().put("on", true).put("unexpected", "value"), false)));
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_DND,
                new JSONObject().put("enabled", true).put("continue", true), false)));
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.OPEN_SETTINGS,
                new JSONObject().put("page", "internet"), false)));
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.OPEN_APP,
                new JSONObject().put("app", 123), false)));
    }

    @Test public void routineRequiresTypedSimpleActionParameters() throws Exception {
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.FLASHLIGHT, new JSONObject().put("on", "true"), false)));
        assertFalse(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_DND, new JSONObject().put("enabled", 1), false)));
        assertTrue(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.FLASHLIGHT, new JSONObject().put("on", true), false)));
        assertTrue(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.SET_DND, new JSONObject().put("enabled", false), false)));
        assertTrue(RoutineActionCatalog.isValid(new AssistantReply.Action(
                RoutineActionCatalog.OPEN_SETTINGS, new JSONObject(), false)));
    }

}
