package com.orbit.assistant;

import static org.junit.Assert.assertFalse;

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
}
