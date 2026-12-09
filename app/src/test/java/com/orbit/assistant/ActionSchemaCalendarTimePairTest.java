package com.orbit.assistant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Regression coverage for Calendar time fields that the parser must not silently discard. */
// Robolectric supplies the Android-compatible org.json implementation used by these local JVM tests.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class ActionSchemaCalendarTimePairTest {
    private AssistantReply.Action calendar(JSONObject event) throws Exception {
        return new AssistantReply.Action("ADD_CALENDAR_EVENTS",
                new JSONObject().put("events", new JSONArray().put(event)), false);
    }

    @Test public void minuteWithoutHourIsRejectedInsteadOfBecomingAllDay() throws Exception {
        JSONObject event = new JSONObject().put("title", "Site inspection")
                .put("date", "2027-02-28").put("minute", 30);
        assertFalse(ActionSchema.isValid(calendar(event)));
    }

    @Test public void explicitAllDayAndCompleteTimedEventsRemainValid() throws Exception {
        JSONObject allDay = new JSONObject().put("title", "Site inspection")
                .put("date", "2027-02-28").put("allDay", true);
        JSONObject timed = new JSONObject().put("title", "Site inspection")
                .put("date", "2027-02-28").put("hour", 9).put("minute", 30);
        assertTrue(ActionSchema.isValid(calendar(allDay)));
        assertTrue(ActionSchema.isValid(calendar(timed)));
    }
}
