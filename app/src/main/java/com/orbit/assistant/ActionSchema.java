package com.orbit.assistant;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.time.ZoneId;

/**
 * Shared structural boundary for the general Android action system.
 *
 * <p>This is intentionally broader than RoutineActionCatalog and LocalActionSchema:
 * those remain restricted product surfaces. This validator covers actions already
 * supported by the main executor and never grants a new capability.
 */
public final class ActionSchema {
    private ActionSchema() {}

    public static boolean isValid(AssistantReply.Action action) {
        if (action == null || action.type == null || action.params == null) return false;
        String type = action.type.trim().toUpperCase(Locale.US);
        JSONObject p = action.params;
        if (type.isEmpty() || !action.type.equals(type) || p.has("continueOnFailure")) return false;
        switch (type) {
            case "OPEN_SETTINGS":
            case "OPEN_INTERNET_PANEL":
            case "OPEN_BLUETOOTH_SETTINGS":
                return only(p);
            case "OPEN_SETTINGS_PAGE":
                return only(p, "page") && string(p, "page", 32)
                        && isSettingsPage(p.optString("page", ""));
            case "GO_HOME":
                return only(p);
            case "SET_BLUETOOTH":
                return only(p, "enabled") && p.has("enabled") && p.opt("enabled") instanceof Boolean;
            case "GO_HOME":
                return only(p);
            case "OPEN_APP":
                return only(p, "app", "package") && stringIfPresent(p, "app", 100)
                        && stringIfPresent(p, "package", 160)
                        && (p.has("app") ? nonEmpty(p, "app") : nonEmpty(p, "package"));
            case "SET_TIMER":
                return only(p, "seconds", "label") && integerIfPresent(p, "seconds", 1, 604800)
                        && stringIfPresent(p, "label", 80);
            case "SET_ALARM":
                return only(p, "hour", "minute", "label") && integer(p, "hour", 0, 23)
                        && integer(p, "minute", 0, 59) && stringIfPresent(p, "label", 80);
            case "SET_REMINDER":
                return only(p, "message", "label", "repeat", "triggerAtMillis",
                        "year", "month", "day", "hour", "minute", "destination")
                        && stringIfPresent(p, "message", 500) && stringIfPresent(p, "label", 500)
                        && stringIfPresent(p, "repeat", 20)
                        && (!p.has("repeat") || validReminderRepeat(p.optString("repeat"),
                        p.optString("destination", "")))
                        && (!p.has("destination") || validReminderDestination(p.optString("destination")))
                        && integerIfPresent(p, "triggerAtMillis", 1, Long.MAX_VALUE)
                        && integerIfPresent(p, "year", 2000, 9999)
                        && integerIfPresent(p, "month", 1, 12)
                        && integerIfPresent(p, "day", 1, 31)
                        && integerIfPresent(p, "hour", 0, 23)
                        && integerIfPresent(p, "minute", 0, 59)
                        && ((p.has("triggerAtMillis") && !p.has("year") && !p.has("month")
                        && !p.has("day") && !p.has("hour") && !p.has("minute"))
                        || (p.has("year") && p.has("month") && p.has("day")
                        && p.has("hour") && p.has("minute")
                        && validDate(p.optInt("year"), p.optInt("month"), p.optInt("day"),
                        p.optInt("hour"), p.optInt("minute"))));
            case "CREATE_EVENT":
                return only(p, "title", "description", "beginMillis", "endMillis")
                        && stringIfPresent(p, "title", 240) && stringIfPresent(p, "description", 1000)
                        && integerIfPresent(p, "beginMillis", 0, Long.MAX_VALUE)
                        && integerIfPresent(p, "endMillis", 0, Long.MAX_VALUE)
                        && (!p.has("endMillis") || (p.has("beginMillis")
                        && p.optLong("endMillis") > p.optLong("beginMillis")));
            case "ADD_CALENDAR_EVENTS":
                return only(p, "events") && p.opt("events") instanceof JSONArray
                        && validCalendarEvents(p.optJSONArray("events"))
                        && CalendarActionExecutor.parse(p, ZoneId.of("UTC")).error.isEmpty();
            case "NAVIGATE":
                return only(p, "query", "destination") && stringIfPresent(p, "query", 300)
                        && stringIfPresent(p, "destination", 300)
                        && (p.has("query") ? nonEmpty(p, "query") : nonEmpty(p, "destination"));
            case "DIAL":
                return only(p, "number") && string(p, "number", 40);
            case "DIAL_CONTACT":
                return only(p, "name") && string(p, "name", 100);
            case "SMS":
                return only(p, "number", "body") && string(p, "number", 40)
                        && stringIfPresent(p, "body", 4000);
            case "SMS_CONTACT":
                return only(p, "name", "body") && string(p, "name", 100)
                        && stringIfPresent(p, "body", 4000);
            case "SET_VOLUME":
            case "SET_BRIGHTNESS":
                return only(p, "percent", "delta")
                        && (integer(p, "percent", 0, 100) || integer(p, "delta", -100, 100))
                        && !(p.has("percent") && p.has("delta"));
            case "SET_DND":
                return only(p, "enabled") && p.has("enabled") && p.opt("enabled") instanceof Boolean;
            case "MEDIA_CONTROL":
                return only(p, "command") && string(p, "command", 32)
                        && validMediaCommand(p.optString("command", ""));
            case "SET_RINGER_MODE":
                return only(p, "mode") && string(p, "mode", 20)
                        && validRingerMode(p.optString("mode", ""));
            case "WEB_SEARCH":
                return only(p, "query") && string(p, "query", 500);
            case "OPEN_URL":
                return only(p, "url") && string(p, "url", 2048)
                        && RichAnswerUrlPolicy.isOpenableWebUrl(p.optString("url", ""));
            case "SHARE":
            case "COPY":
                return only(p, "text") && string(p, "text", 10000);
            case "FLASHLIGHT":
                return only(p, "on") && p.has("on") && p.opt("on") instanceof Boolean;
            case RoutineActionCatalog.IF_CONDITION:
                return RoutineActionCatalog.isValid(action);
            case RoutineActionCatalog.EXTENSION_ACTION:
                return RoutineActionCatalog.isValid(action);
            default:
                return false;
        }
    }

    /** True only for action types this schema deliberately covers. */
    public static boolean isKnownType(String rawType) {
        if (rawType == null) return false;
        switch (rawType.trim().toUpperCase(Locale.US)) {
            case "OPEN_SETTINGS": case "OPEN_INTERNET_PANEL": case "OPEN_BLUETOOTH_SETTINGS":
            case "OPEN_SETTINGS_PAGE":
            case "GO_HOME": case "SET_BLUETOOTH":
            case "OPEN_APP": case "SET_TIMER": case "SET_ALARM": case "SET_REMINDER":
            case "CREATE_EVENT": case "ADD_CALENDAR_EVENTS": case "NAVIGATE":
            case "DIAL": case "DIAL_CONTACT": case "SMS": case "SMS_CONTACT":
            case "SET_VOLUME": case "SET_BRIGHTNESS": case "SET_DND":
            case "MEDIA_CONTROL": case "SET_RINGER_MODE": case "WEB_SEARCH":
            case "OPEN_URL": case "SHARE": case "COPY": case "FLASHLIGHT":
            case RoutineActionCatalog.IF_CONDITION: case RoutineActionCatalog.EXTENSION_ACTION:
                return true;
            default: return false;
        }
    }

    private static boolean validCalendarEvents(JSONArray events) {
        if (events == null || events.length() == 0
                || events.length() > CalendarActionExecutor.MAX_EVENTS) return false;
        for (int i = 0; i < events.length(); i++) {
            JSONObject event = events.optJSONObject(i);
            if (event == null || !only(event, "title", "date", "timezone", "timeTba",
                    "allDay", "hour", "minute", "durationMinutes", "location",
                    "description", "sourceUrl")) return false;
            if (!string(event, "title", 240) || !string(event, "date", 32)
                    || !stringIfPresent(event, "timezone", 80)
                    || !stringIfPresent(event, "location", 1000)
                    || !stringIfPresent(event, "description", 1000)
                    || !stringIfPresent(event, "sourceUrl", 400)
                    || (event.has("sourceUrl") && !event.optString("sourceUrl", "").trim().isEmpty()
                    && !event.optString("sourceUrl", "").trim().startsWith("https://"))
                    || !integerIfPresent(event, "hour", 0, 23)
                    || !integerIfPresent(event, "minute", 0, 59)
                    || (event.has("minute") && !event.has("hour"))
                    || !integerIfPresent(event, "durationMinutes", 1, 1440)
                    || (event.has("timeTba") && !(event.opt("timeTba") instanceof Boolean))
                    || (event.has("allDay") && !(event.opt("allDay") instanceof Boolean))) return false;
        }
        return true;
    }

    /**
     * Routine execution may add a private, frozen condition result after the persisted routine
     * has passed RoutineActionCatalog validation. These runtime-only fields are never accepted
     * by isValid(), which remains the untrusted-ingress schema.
     */
    public static boolean isValidForExecution(AssistantReply.Action action) {
        if (action == null) return false;
        if ("SET_REMINDER".equalsIgnoreCase(action.type) && action.params != null
                && action.params.has("reminderId")) {
            try {
                JSONObject persisted = new JSONObject(action.params.toString());
                persisted.remove("reminderId");
                AssistantReply.Action clean = new AssistantReply.Action(
                        action.type, persisted, action.requiresConfirmation);
                return isValid(clean) && string(action.params, "reminderId", 160);
            } catch (Exception invalid) {
                return false;
            }
        }
        if (!RoutineConditionEvaluator.isCondition(action)) return isValid(action);
        JSONObject p = action.params;
        if (p == null || !p.has("_orbitLockedMatch") || !p.has("_orbitLockedMessage")) {
            return isValid(action);
        }
        try {
            if (!(p.opt("_orbitLockedMatch") instanceof Boolean)
                    || !(p.opt("_orbitLockedMessage") instanceof String)
                    || p.optString("_orbitLockedMessage").length() > 200) return false;
            JSONObject persisted = new JSONObject(p.toString());
            persisted.remove("_orbitLockedMatch");
            persisted.remove("_orbitLockedMessage");
            return RoutineActionCatalog.isValid(
                    new AssistantReply.Action(action.type, persisted, action.requiresConfirmation));
        } catch (Exception invalid) {
            return false;
        }
    }

    private static boolean validReminderRepeat(String value, String destination) {
        if (value == null) return false;
        String normalized = value.trim().toLowerCase(Locale.US);
        if (normalized.isEmpty() || "none".equals(normalized) || "once".equals(normalized)
                || ReminderStore.isSupportedRepeat(normalized)) return true;
        // Samsung owns its own recurrence vocabulary. Preserve an explicit, bounded repeat
        // instruction for Samsung handoff; Orbit's local scheduler remains daily/weekly only.
        return destination != null && destination.trim().toLowerCase(Locale.US).contains("samsung");
    }

    private static boolean isSettingsPage(String value) {
        if (value == null) return false;
        switch (value.trim().toLowerCase(Locale.US)) {
            case "display": case "screen": case "sound": case "audio": case "apps":
            case "applications": case "app info": case "notifications": case "location":
            case "battery": case "battery saver": case "storage": case "date and time":
            case "time": case "security": case "privacy": case "accessibility":
            case "language": case "keyboard":
                return true;
            default: return false;
        }
    }

    private static boolean validMediaCommand(String value) {
        if (value == null) return false;
        switch (value.trim().toUpperCase(Locale.US)) {
            case "PLAY": case "RESUME": case "PAUSE": case "PLAY_PAUSE": case "TOGGLE":
            case "NEXT": case "NEXT_TRACK": case "SKIP": case "PREVIOUS":
            case "PREVIOUS_TRACK": case "BACK":
                return true;
            default: return false;
        }
    }

    private static boolean validRingerMode(String value) {
        if (value == null) return false;
        switch (value.trim().toLowerCase(Locale.US)) {
            case "normal": case "ring": case "ringer": case "sound": case "loud":
            case "vibrate": case "vibration": case "silent": case "mute": case "muted": case "off":
                return true;
            default: return false;
        }
    }

    private static boolean validReminderDestination(String value) {
        if (value == null || value.trim().isEmpty() || value.length() > 80) return false;
        String normalized = value.trim().toLowerCase(Locale.US);
        // Preserve ReminderDestination.forAction(): explicit human-readable labels are valid.
        return normalized.contains("samsung") || normalized.contains("orbit");
    }

    private static boolean validDate(int year, int month, int day, int hour, int minute) {
        try {
            Calendar c = Calendar.getInstance();
            c.setLenient(false);
            c.clear();
            c.set(year, month - 1, day, hour, minute, 0);
            c.set(Calendar.MILLISECOND, 0);
            c.getTimeInMillis();
            return true;
        } catch (Exception invalid) {
            return false;
        }
    }

    private static boolean only(JSONObject p, String... allowed) {
        Set<String> keys = new HashSet<>(Arrays.asList(allowed));
        Iterator<String> it = p.keys();
        while (it.hasNext()) if (!keys.contains(it.next())) return false;
        return true;
    }

    private static boolean nonEmpty(JSONObject p, String key) {
        return p.has(key) && p.opt(key) instanceof String
                && !p.optString(key, "").trim().isEmpty();
    }

    private static boolean string(JSONObject p, String key, int max) {
        return nonEmpty(p, key) && p.optString(key).length() <= max;
    }

    private static boolean stringIfPresent(JSONObject p, String key, int max) {
        return !p.has(key) || (p.opt(key) instanceof String
                && p.optString(key).length() <= max);
    }

    private static boolean integer(JSONObject p, String key, long min, long max) {
        return p.has(key) && isInteger(p.opt(key), min, max);
    }

    private static boolean integerIfPresent(JSONObject p, String key, long min, long max) {
        return !p.has(key) || isInteger(p.opt(key), min, max);
    }

    private static boolean isInteger(Object value, long min, long max) {
        if (!(value instanceof Number)) return false;
        double n = ((Number) value).doubleValue();
        return !Double.isNaN(n) && !Double.isInfinite(n) && n == Math.rint(n)
                && n >= min && n <= max;
    }
}