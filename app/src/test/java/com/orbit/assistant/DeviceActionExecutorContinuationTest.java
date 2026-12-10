package com.orbit.assistant;

import static org.junit.Assert.assertFalse;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Stop/continue behavior is engine policy and cannot be overridden by action JSON. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class DeviceActionExecutorContinuationTest {

    @Test public void cancelledExecutionStopsTheRemainingChain() {
        DeviceActionExecutor.Result cancelled =
                DeviceActionExecutor.Result.cancelled("User cancelled");
        assertFalse("a cancelled step must never authorize later actions",
                cancelled.shouldContinue);
    }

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
