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
        assertTrue(OrbitLocalActionRouter.looksActionable("লাইট বন্ধ করো"));
        assertTrue(OrbitLocalActionRouter.looksActionable("Bluetooth চালু করো"));
        assertTrue(OrbitLocalActionRouter.looksActionable("ভলিউম বাড়াও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("টাইমার সেট করো"));
        assertTrue(OrbitLocalActionRouter.looksActionable("ব্রাইটনেস কম করো"));
        assertTrue(OrbitLocalActionRouter.looksActionable("ভলিউম কমিয়ে দাও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("ওয়াইফাই চালু করে দাও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("Bluetooth অফ করে দাও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("আমাকে ১০ মিনিট দাও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("টর্চ on করো"));
        assertTrue(OrbitLocalActionRouter.looksActionable("volume কমাও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("Bluetooth off করে দাও"));
        assertTrue(OrbitLocalActionRouter.looksActionable("ব্রাইটনেস lower করো"));
        assertTrue(OrbitLocalActionRouter.looksActionable("screen dim করো"));
    }

    @Test public void bengaliQuestionsDoNotReachTheActionModel() {
        assertFalse(OrbitLocalActionRouter.looksActionable("কেন ভলিউম কমে যাচ্ছে"));
        assertFalse(OrbitLocalActionRouter.looksActionable("কীভাবে টর্চ কাজ করে"));
        assertFalse(OrbitLocalActionRouter.looksActionable("ভলিউম কীভাবে কাজ করে"));
    }

    @Test public void ordinaryBengaliConversationDoesNotReachTheActionModel() {
        assertFalse(OrbitLocalActionRouter.looksActionable("আজ আবহাওয়া ভালো"));
        assertFalse(OrbitLocalActionRouter.looksActionable("আমাকে একটা গল্প বলো"));
        assertFalse(OrbitLocalActionRouter.looksActionable("আজ আলো সুন্দর"));
        assertFalse(OrbitLocalActionRouter.looksActionable("আমার অ্যাপটা ভালো"));
        assertFalse(OrbitLocalActionRouter.looksActionable("অ্যাপ নিয়ে গল্প বলো"));
        assertFalse(OrbitLocalActionRouter.looksActionable("ভলিউম খুব কম"));
        assertFalse(OrbitLocalActionRouter.looksActionable("ব্লুটুথ ভালো কাজ করে"));
        assertFalse(OrbitLocalActionRouter.looksActionable("আমার লাইটটা সুন্দর"));
        assertFalse(OrbitLocalActionRouter.looksActionable("আজ ভলিউম কম"));
        assertFalse(OrbitLocalActionRouter.looksActionable("আজ ভলিউম down"));
        assertFalse(OrbitLocalActionRouter.looksActionable("Bluetooth off আছে"));
    }
}
