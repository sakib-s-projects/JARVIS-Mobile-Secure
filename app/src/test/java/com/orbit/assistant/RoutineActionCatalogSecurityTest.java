package com.orbit.assistant;

import static org.junit.Assert.assertFalse;

import org.json.JSONObject;
import org.junit.Test;

/** Regression tests for untrusted fields that must not influence routine execution policy. */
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
}
