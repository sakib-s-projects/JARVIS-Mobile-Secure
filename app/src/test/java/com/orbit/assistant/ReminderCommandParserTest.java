package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Calendar;
import java.util.TimeZone;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class ReminderCommandParserTest {
    private long fixedNow() {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2026, Calendar.DECEMBER, 5, 10, 0, 0);
        return c.getTimeInMillis();
    }

    @Test public void parsesBengaliTomorrowMorningAndTaskText() {
        ReminderCommandParser.Parsed parsed = ReminderCommandParser.parse(
                "আগামীকাল সকাল ৮টায় সাইট ভিজিটের কথা মনে করিয়ে দাও", fixedNow());
        assertNotNull(parsed);
        assertEquals("সাইট ভিজিট", parsed.message);
        Calendar actual = Calendar.getInstance();
        actual.setTimeInMillis(parsed.triggerAt);
        assertEquals(6, actual.get(Calendar.DAY_OF_MONTH));
        assertEquals(8, actual.get(Calendar.HOUR_OF_DAY));
        assertEquals(0, actual.get(Calendar.MINUTE));
    }

    @Test public void parsesBengaliDigitsAndAfternoon() {
        ReminderCommandParser.Parsed parsed = ReminderCommandParser.parse(
                "আগামীকাল বিকাল ৩:৩০টায় মিটিং মনে করিয়ে দাও", fixedNow());
        assertNotNull(parsed);
        Calendar actual = Calendar.getInstance();
        actual.setTimeInMillis(parsed.triggerAt);
        assertEquals(15, actual.get(Calendar.HOUR_OF_DAY));
        assertEquals(30, actual.get(Calendar.MINUTE));
    }

    @Test public void parsesEnglishTomorrowAtEightPm() {
        ReminderCommandParser.Parsed parsed = ReminderCommandParser.parse(
                "Remind me to call the supplier tomorrow at 8 PM", fixedNow());
        assertNotNull(parsed);
        Calendar actual = Calendar.getInstance();
        actual.setTimeInMillis(parsed.triggerAt);
        assertEquals(20, actual.get(Calendar.HOUR_OF_DAY));
        assertTrue(parsed.message.toLowerCase().contains("call the supplier"));
    }

    @Test public void incompleteOrAmbiguousRequestsAreNotScheduled() {
        assertNull(ReminderCommandParser.parse("আগামীকাল সাইট ভিজিটের কথা মনে করিয়ে দাও", fixedNow()));
        assertNull(ReminderCommandParser.parse("সকাল ৮টায় সাইট ভিজিট মনে করিয়ে দাও", fixedNow()));
        assertNull(ReminderCommandParser.parse("আগামীকাল সাইট ভিজিট", fixedNow()));
        assertNull(ReminderCommandParser.parse("Remind me tomorrow at 8 AM", fixedNow()));
    }

    @Test public void pastTimeTodayIsRejected() {
        assertNull(ReminderCommandParser.parse("আজ সকাল ৮টায় রিপোর্ট জমা মনে করিয়ে দাও", fixedNow()));
    }
}
