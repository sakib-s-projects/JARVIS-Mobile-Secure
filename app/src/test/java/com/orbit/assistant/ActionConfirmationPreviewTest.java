package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;\nimport org.junit.runner.RunWith;\nimport org.robolectric.RobolectricTestRunner;\nimport org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)\n@Config(sdk = 29)\npublic final class ActionConfirmationPreviewTest {
    @Test public void showsEveryParameterIncludingMessageBodyAndTarget() throws Exception {
        AssistantReply.Action action = new AssistantReply.Action("SMS",
                new JSONObject().put("body", "Site update: pour complete")
                        .put("number", "+8801700000000"), true);

        String preview = ActionConfirmationPreview.describe(action);
        assertTrue(preview.contains("Action: SMS"));
        assertTrue(preview.contains("number: +8801700000000"));
        assertTrue(preview.contains("body: Site update: pour complete"));
    }

    @Test public void parameterOrderIsStableAndValuesAreNotClipped() throws Exception {
        String longValue = new String(new char[500]).replace('\0', 'x');
        AssistantReply.Action action = new AssistantReply.Action("SHARE",
                new JSONObject().put("z_last", "last").put("a_first", longValue), true);

        String preview = ActionConfirmationPreview.parameters(action);
        assertTrue(preview.indexOf("a first:") < preview.indexOf("z last:"));
        assertTrue(preview.contains(longValue));
    }

    @Test public void emptyParametersAreExplicit() throws Exception {
        AssistantReply.Action action = new AssistantReply.Action("OPEN_SETTINGS",
                new JSONObject(), true);
        assertEquals("No additional parameters.", ActionConfirmationPreview.parameters(action));
    }
}
