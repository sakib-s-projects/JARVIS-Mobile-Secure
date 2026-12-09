package com.orbit.assistant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class ActionExecutionGrantTest {
    @Test public void grantIsOneShotAndBoundToExactActionParameters() throws Exception {
        AssistantReply.Action approved = new AssistantReply.Action("SMS",
                new JSONObject().put("number", "+8801712345678").put("body", "Approved"), false);
        ActionExecutionGrant grant = ActionExecutionGrant.issueAfterConfirmation(approved);
        assertNotNull(grant);

        AssistantReply.Action altered = new AssistantReply.Action("SMS",
                new JSONObject().put("number", "+8801712345678").put("body", "Changed"), false);
        assertFalse(grant.consumeFor(altered));
        assertTrue(grant.consumeFor(approved));
        assertFalse("the same approval must never be spent twice", grant.consumeFor(approved));
    }

    @Test public void grantCannotBeIssuedForAnUnprotectedAction() throws Exception {
        AssistantReply.Action flashlight = new AssistantReply.Action("FLASHLIGHT",
                new JSONObject().put("on", true), false);
        assertFalse(flashlight.requiresConfirmation);
        assertTrue(ActionExecutionGrant.issueAfterConfirmation(flashlight) == null);
    }
}
