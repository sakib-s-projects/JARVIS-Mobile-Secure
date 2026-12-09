package com.orbit.assistant;

import static org.junit.Assert.assertFalse;

import org.json.JSONObject;
import org.junit.Test;

/** Stop/continue behavior is engine policy and cannot be overridden by action JSON. */
public final class DeviceActionExecutorContinuationTest {

    @Test public void untrustedContinueOnFailureParameterCannotOverrideFailure() throws Exception {
        JSONObject params = new JSONObject();
        params.put("continueOnFailure", true);
        AssistantReply.Action unsupported =
                new AssistantReply.Action("UNSUPPORTED_UNTRUSTED_ACTION", params, false);

        DeviceActionExecutor.Result result =
                DeviceActionExecutor.executeDetailed(null, unsupported);

        assertFalse("untrusted action params must not advance the chain after failure",
                result.shouldContinue);
    }
}
