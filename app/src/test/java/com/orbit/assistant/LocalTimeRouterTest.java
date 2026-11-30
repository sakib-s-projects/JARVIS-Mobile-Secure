package com.orbit.assistant;

import org.junit.Test;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LocalTimeRouterTest {
    @Test public void banglaTimeQuestionsAreHandledLocally() {
        AssistantReply reply = LocalTimeRouter.tryHandle(null, "এখন কয়টা বাজে?");
        assertNotNull(reply);
        assertTrue(reply.text.startsWith("এখন সময় "));
    }

    @Test public void englishTimeQuestionsAreHandledLocally() {
        AssistantReply reply = LocalTimeRouter.tryHandle(null, "What time is it?");
        assertNotNull(reply);
        assertTrue(reply.text.startsWith("এখন সময় "));
    }

    @Test public void banglaAndEnglishDateQuestionsAreHandledLocally() {
        assertNotNull(LocalTimeRouter.tryHandle(null, "আজকের তারিখ কত?"));
        AssistantReply reply = LocalTimeRouter.tryHandle(null, "What is today's date?");
        assertNotNull(reply);
        assertTrue(reply.text.startsWith("আজ "));
    }

    @Test public void unrelatedQuestionsAreNotIntercepted() {
        assertNull(LocalTimeRouter.tryHandle(null, "আজ আবহাওয়া কেমন?"));
        assertNull(LocalTimeRouter.tryHandle(null, "Tell me about time management"));
        assertNull(LocalTimeRouter.tryHandle(null, ""));
    }
}
