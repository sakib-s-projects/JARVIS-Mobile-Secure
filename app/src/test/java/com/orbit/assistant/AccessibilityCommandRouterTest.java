package com.orbit.assistant;

import static org.junit.Assert.*;
import org.junit.Test;

public final class AccessibilityCommandRouterTest {
    @Test public void recognizesScreenReadCommandsInBothLanguages() {
        assertTrue(AccessibilityCommandRouter.isReadScreen("read this screen"));
        assertTrue(AccessibilityCommandRouter.isReadScreen("স্ক্রিনে কী আছে"));
    }

    @Test public void parsesTapAndLongPressElementIds() {
        assertEquals(Integer.valueOf(12), AccessibilityCommandRouter.parseTapId("tap element 12"));
        assertEquals(Integer.valueOf(3), AccessibilityCommandRouter.parseTapId("এলিমেন্ট ৩ এ ট্যাপ"));
        assertEquals(Integer.valueOf(7), AccessibilityCommandRouter.parseLongPressId("long press element 7"));
        assertNull(AccessibilityCommandRouter.parseTapId("tap element 0"));
    }

    @Test public void typingParserPreservesExactRequestedText() {
        AccessibilityCommandRouter.TypeRequest request =
                AccessibilityCommandRouter.parseTypeRequest("type \"Prepare the site report\" into field 4");
        assertNotNull(request);
        assertEquals(4, request.elementId);
        assertEquals("Prepare the site report", request.text);
        assertNull(AccessibilityCommandRouter.parseTypeRequest("type password into field 4"));
    }

    @Test public void parsesScrollDirections() {
        assertArrayEquals(new String[]{"5", "down"},
                AccessibilityCommandRouter.parseScroll("scroll element 5 down"));
        assertNull(AccessibilityCommandRouter.parseScroll("scroll element 5 sideways"));
    }
}
