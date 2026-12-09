package com.orbit.assistant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class OrbitLocalActionRouterTest {
    @Test public void bengaliDeviceInstructionsReachTheExistingLocalActionFallback() {
        assertTrue(OrbitLocalActionRouter.looksActionable("টর্চ জ্বালাও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("ভলিউমটা কমাও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("স্ক্রিনের আলো কমাও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("ব্লুটুথ চালু করো"));
    }

    @Test public void bengaliQuestionsDoNotReachTheActionModel() {
        assertFalse(OrbitLocalActionRouter.looksActionable("কেন ভলিউম কমে যাচ্ছে"));
        assertFalse(OrbitLocalActionRouter.looksActionable("কীভাবে টর্চ কাজ করে"));
        assertFalse(OrbitLocalActionRouter.looksActionable("ভলিউম কীভাবে কাজ করে"));
    }

    @Test public void ordinaryBengaliConversationDoesNotReachTheActionModel() {
        assertFalse(OrbitLocalActionRouter.looksActionable("আজ আবহাওয়া ভালো"));
        assertFalse(OrbitLocalActionRouter.looksActionable("আমাকে একটা গল্প বলো"));
    }
}
