package com.orbit.assistant;

import org.junit.Test;

import static org.junit.Assert.*;

public class CloudActionIntentRouterTest {

    @Test public void recognizesMixedEnglishBengaliDisplaySettingsCommand() {
        assertTrue(CloudActionIntentRouter.looksLikeActionRequest("Display Settings খোলো"));
        assertTrue(CloudActionIntentRouter.looksLikeActionRequest("ডিসপ্লে সেটিংস খুলে দাও"));
        assertTrue(CloudActionIntentRouter.looksLikeActionRequest("Please open display settings"));
    }

    @Test public void doesNotTreatExplanatoryQuestionAsAction() {
        assertFalse(CloudActionIntentRouter.looksLikeActionRequest("How do display settings work?"));
        assertFalse(CloudActionIntentRouter.looksLikeActionRequest("ডিসপ্লে সেটিংস কীভাবে কাজ করে?"));
    }

    @Test public void acceptsOnlySchemaValidDisplaySettingsProposal() {
        AssistantReply reply = CloudActionIntentRouter.parseResponse(
                "Display Settings খোলো",
                "{\"text\":\"ডিসপ্লে সেটিংস খুলতে প্রস্তুত।\",\"actions\":["
                        + "{\"type\":\"OPEN_SETTINGS_PAGE\",\"params\":{\"page\":\"display\"},"
                        + "\"requiresConfirmation\":false}]}");
        assertNotNull(reply);
        assertEquals(1, reply.actions.size());
        assertEquals("OPEN_SETTINGS_PAGE", reply.actions.get(0).type);
        assertEquals("display", reply.actions.get(0).params.optString("page"));
    }

    @Test public void doesNotConfuseOpeningBluetoothSettingsWithChangingBluetoothState() {
        assertNull(CloudActionIntentRouter.parseResponse(
                "Bluetooth Settings খোলো",
                "{\"text\":\"Bluetooth চালু করছি\",\"actions\":["
                        + "{\"type\":\"SET_BLUETOOTH\",\"params\":{\"enabled\":true}}]}"));
    }

    @Test public void acceptsExplicitBluetoothToggle() {
        AssistantReply reply = CloudActionIntentRouter.parseResponse(
                "Bluetooth চালু করো",
                "{\"text\":\"Bluetooth চালু করার প্রস্তুতি নিচ্ছি\",\"actions\":["
                        + "{\"type\":\"SET_BLUETOOTH\",\"params\":{\"enabled\":true}}]}");
        assertNotNull(reply);
        assertEquals("SET_BLUETOOTH", reply.actions.get(0).type);
    }

    @Test public void rejectsActionThatDoesNotMatchRequestedTarget() {
        assertNull(CloudActionIntentRouter.parseResponse(
                "Display Settings খোলো",
                "{\"text\":\"Opening flashlight\",\"actions\":["
                        + "{\"type\":\"FLASHLIGHT\",\"params\":{\"on\":true}}]}"));
    }

    @Test public void rejectsUnknownEnvelopeFieldsAndUnsupportedActions() {
        assertNull(CloudActionIntentRouter.parseResponse(
                "Display Settings খোলো",
                "{\"text\":\"Opening settings\",\"actions\":[],\"debug\":true}"));
        assertNull(CloudActionIntentRouter.parseResponse(
                "Display Settings খোলো",
                "{\"text\":\"Opening settings\",\"actions\":["
                        + "{\"type\":\"RUN_SHELL\",\"params\":{}}]}"));
    }

    @Test public void mandatorySmsConfirmationCannotBeDisabledByInterpreter() {
        AssistantReply reply = CloudActionIntentRouter.parseResponse(
                "01700000000 নম্বরে SMS পাঠাও",
                "{\"text\":\"SMS draft preview\",\"actions\":["
                        + "{\"type\":\"SMS\",\"params\":{\"number\":\"01700000000\","
                        + "\"body\":\"test\"},\"requiresConfirmation\":false}]}");
        assertNotNull(reply);
        assertEquals(1, reply.actions.size());
        assertTrue(reply.actions.get(0).requiresConfirmation);
    }
}
