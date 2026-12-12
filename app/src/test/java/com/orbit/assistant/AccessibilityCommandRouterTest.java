package com.orbit.assistant;

import static org.junit.Assert.*;
import org.junit.Test;

public final class AccessibilityCommandRouterTest {
    @Test public void recognizesScreenReadCommandsInBothLanguages() {
        assertTrue(AccessibilityCommandRouter.isReadScreen("read this screen"));
        assertTrue(AccessibilityCommandRouter.isReadScreen("স্ক্রিনে কী আছে"));
    }

    @Test public void screenReadFormatterHidesAccessibilityImplementationDetails() {
        String raw = "-- System window: com.android.systemui --\\n"
                + "0 [1] TextView \\"9:31\\" desc=\\"9:31 Status Bar Item\\" @(76,44)\\n"
                + "0 [2] ImageView desc=\\"Internal storage is running out\\" @(159,44)\\n"
                + "0 [3] ImageView desc=\\"Internal storage is running out\\" @(159,44)\\n";
        String result = AccessibilityCommandRouter.formatScreenText(raw);
        assertTrue(result.contains("Android সিস্টেম"));
        assertTrue(result.contains("9:31 Status Bar Item"));
        assertTrue(result.contains("Internal storage is running out"));
        assertFalse(result.contains("TextView"));
        assertFalse(result.contains("ImageView"));
        assertFalse(result.contains("@(76,44)"));
        assertFalse(result.contains("Internal storage is running out\\n"));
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
        assertNull(AccessibilityCommandRouter.parseTypeRequest("type text into field 0"));
    }

    @Test public void parsesScrollDirections() {
        assertArrayEquals(new String[]{"5", "down"},
                AccessibilityCommandRouter.parseScroll("scroll element 5 down"));
        assertNull(AccessibilityCommandRouter.parseScroll("scroll element 5 sideways"));
    }
}
