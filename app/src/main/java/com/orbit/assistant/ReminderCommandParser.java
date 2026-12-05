package com.orbit.assistant;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Conservative parser for explicit Bengali/English chat reminder requests.
 *
 * <p>Only handles a request when it contains an unambiguous reminder verb, an explicit relative
 * date, and an explicit clock time. Ambiguous or incomplete language is left for the assistant
 * rather than silently scheduling something.
 */
public final class ReminderCommandParser {
    public static final class Parsed {
        public final String message;
        public final long triggerAt;

        Parsed(String message, long triggerAt) {
            this.message = message;
            this.triggerAt = triggerAt;
        }
    }

    private static final Pattern TIME = Pattern.compile(
            "(?:(সকাল|দুপুর|বিকাল|বিকেল|সন্ধ্যা|রাত|am|pm)\\s*)?" +
            "([0-9]{1,2})(?::([0-9]{2}))?\\s*(টা|টায়|টায়|am|pm)?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern BANGLA_DIGITS = Pattern.compile("[০-৯]");

    private ReminderCommandParser() {}

    public static Parsed parse(String raw, long nowMillis) {
        if (raw == null) return null;
        String text = normalizeDigits(raw).trim();
        String lower = text.toLowerCase(Locale.ROOT);
        boolean explicitReminder = lower.contains("মনে করিয়ে দাও")
                || lower.contains("মনে করিয়ে দাও")
                || lower.contains("রিমাইন্ডার")
                || lower.contains("remind me")
                || lower.contains("set a reminder");
        if (!explicitReminder) return null;

        String dayToken = null;
        if (lower.contains("আগামীকাল")) dayToken = "আগামীকাল";
        else if (lower.contains("কাল")) dayToken = "কাল";
        else if (lower.contains("আজ")) dayToken = "আজ";
        else if (lower.contains("tomorrow")) dayToken = "tomorrow";
        else if (lower.contains("today")) dayToken = "today";
        if (dayToken == null) return null;

        Matcher timeMatcher = TIME.matcher(text);
        Matcher selected = null;
        while (timeMatcher.find()) {
            String period = timeMatcher.group(1);
            String suffix = timeMatcher.group(4);
            String minuteText = timeMatcher.group(3);
            if (period != null || suffix != null || minuteText != null) {
                selected = timeMatcher;
                break;
            }
        }
        if (selected == null) return null;

        int hour = Integer.parseInt(selected.group(2));
        int minute = selected.group(3) == null ? 0 : Integer.parseInt(selected.group(3));
        String period = selected.group(1) == null ? "" : selected.group(1).toLowerCase(Locale.ROOT);
        String suffix = selected.group(4) == null ? "" : selected.group(4).toLowerCase(Locale.ROOT);
        if (hour > 23 || minute > 59) return null;
        if ("am".equals(period) || "am".equals(suffix)) {
            if (hour < 1 || hour > 12) return null;
            hour = hour == 12 ? 0 : hour;
        } else if ("pm".equals(period) || "pm".equals(suffix)) {
            if (hour < 1 || hour > 12) return null;
            hour = hour == 12 ? 12 : hour + 12;
        } else if (!period.isEmpty()) {
            if (hour < 1 || hour > 12) return null;
            if ("দুপুর".equals(period)) {
                if (hour < 5 && hour != 12) hour += 12;
            } else if ("বিকাল".equals(period) || "বিকেল".equals(period)
                    || "সন্ধ্যা".equals(period) || "রাত".equals(period)) {
                if (hour != 12) hour += 12;
            } else if ("সকাল".equals(period) && hour == 12) {
                hour = 0;
            }
        }

        Calendar trigger = Calendar.getInstance();
        trigger.setTimeInMillis(nowMillis);
        trigger.set(Calendar.SECOND, 0);
        trigger.set(Calendar.MILLISECOND, 0);
        if ("আগামীকাল".equals(dayToken) || "কাল".equals(dayToken)
                || "tomorrow".equals(dayToken)) {
            trigger.add(Calendar.DAY_OF_YEAR, 1);
        }
        trigger.set(Calendar.HOUR_OF_DAY, hour);
        trigger.set(Calendar.MINUTE, minute);
        if (trigger.getTimeInMillis() <= nowMillis + 500L) return null;

        String message = text;
        message = message.replaceAll("(?i)আগামীকাল|কাল|আজ|tomorrow|today", " ");
        message = message.substring(0, selected.start()) + " "
                + message.substring(selected.end());
        message = message.replaceAll("(?i)মনে\\s*করিয়ে\\s*দাও|মনে\\s*করিয়ে\\s*দাও|remind\\s+me|set\\s+a\\s+reminder|রিমাইন্ডার", " ");
        message = message.replaceAll("(?i)এর\\s*কথা|কথা\\s*মনে", " ");
        message = message.replaceAll("[,،.!?।:;\\-]+", " ").replaceAll("\\s+", " ").trim();
        if (message.isEmpty()) return null;
        return new Parsed(message, trigger.getTimeInMillis());
    }

    private static String normalizeDigits(String value) {
        Matcher matcher = BANGLA_DIGITS.matcher(value);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            int digit = matcher.group().charAt(0) - '০';
            matcher.appendReplacement(out, String.valueOf(digit));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}
