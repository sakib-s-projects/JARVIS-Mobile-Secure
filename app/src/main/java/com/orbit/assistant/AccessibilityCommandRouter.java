package com.orbit.assistant;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Explicit chat bridge to the user-enabled JARVIS AccessibilityService.
 *
 * <p>Only direct, bounded commands are accepted. Screen content is returned locally and is never
 * forwarded to an AI provider. Typing and sensitive taps require a dedicated confirmation phrase.
 */
public final class AccessibilityCommandRouter {
    private static final String PREFS = "jarvis_accessibility_pending_v1";
    private static final String KEY = "pending";
    private static final long TTL_MS = 2L * 60L * 1000L;

    private AccessibilityCommandRouter() {}

    static final class TypeRequest {
        final int elementId;
        final String text;
        TypeRequest(int elementId, String text) { this.elementId = elementId; this.text = text; }
    }

    private static final class Pending {
        final String action;
        final int elementId;
        final String text;
        final long expiresAt;
        Pending(String action, int elementId, String text, long expiresAt) {
            this.action = action;
            this.elementId = elementId;
            this.text = text;
            this.expiresAt = expiresAt;
        }
    }

    public static AssistantReply tryHandle(Context context, String raw) {
        if (context == null || raw == null) return null;
        Context app = context.getApplicationContext();
        String text = raw.trim();
        if (text.isEmpty()) return null;

        Pending pending = readPending(app);
        if (pending != null && isConfirmScreenAction(text)) {
            clearPending(app);
            JarvisAccessibilityService service = JarvisAccessibilityService.getInstance();
            if (service == null) return new AssistantReply("JARVIS Screen Control is not enabled. No screen action was performed.");
            String result = service.performNodeAction(pending.elementId, pending.action,
                    pending.text, true);
            return new AssistantReply(result);
        }
        if (pending != null && isCancelScreenAction(text)) {
            clearPending(app);
            return new AssistantReply("Screen action cancelled. Nothing was typed or tapped.");
        }

        if (isReadScreen(text)) {
            JarvisAccessibilityService service = JarvisAccessibilityService.getInstance();
            if (service == null) return disabledReply();
            try {
                JarvisAccessibilityService.ScreenSnapshot snapshot = service.readScreen(120);
                String result = snapshot.text == null ? "" : snapshot.text;
                if (result.length() > 8000) result = result.substring(0, 8000) + "\\n(screen text shortened)";
                return new AssistantReply(result.isEmpty() ? "No readable screen content was found." : result);
            } catch (Exception e) {
                return new AssistantReply("I couldn't read the screen: " + safeMessage(e));
            }
        }

        Integer tapId = parseTapId(text);
        if (tapId != null) {
            JarvisAccessibilityService service = JarvisAccessibilityService.getInstance();
            if (service == null) return disabledReply();
            String result = service.performNodeAction(tapId, "tap", "", false);
            if (result.startsWith("This control may send")) {
                String label = service.labelOf(tapId);
                writePending(app, new Pending("tap", tapId, "", System.currentTimeMillis() + TTL_MS));
                return new AssistantReply("This screen control may perform a consequential action. Target: "
                        + (label.isEmpty() ? "element " + tapId : label)
                        + ". Reply exactly “Confirm screen action” to proceed, or “Cancel screen action”.");
            }
            return new AssistantReply(result);
        }

        TypeRequest type = parseTypeRequest(text);
        if (type != null) {
            JarvisAccessibilityService service = JarvisAccessibilityService.getInstance();
            if (service == null) return disabledReply();
            String label = service.labelOf(type.elementId);
            if (label.isEmpty()) return new AssistantReply("That field is not available. Read the screen again before typing.");
            writePending(app, new Pending("type", type.elementId, type.text,
                    System.currentTimeMillis() + TTL_MS));
            return new AssistantReply("Please review the exact text before JARVIS types it.\\n"
                    + "Field: " + label + "\\nText: “" + type.text
                    + "”\\nReply exactly “Confirm screen action” to type it, or “Cancel screen action”.");
        }

        Integer longPressId = parseLongPressId(text);
        if (longPressId != null) {
            JarvisAccessibilityService service = JarvisAccessibilityService.getInstance();
            if (service == null) return disabledReply();
            return new AssistantReply(service.performNodeAction(longPressId, "long_click", "", false));
        }

        String[] scroll = parseScroll(text);
        if (scroll != null) {
            JarvisAccessibilityService service = JarvisAccessibilityService.getInstance();
            if (service == null) return disabledReply();
            return new AssistantReply(service.performNodeAction(Integer.parseInt(scroll[0]),
                    "down".equals(scroll[1]) ? "scroll_forward" : "scroll_backward", "", false));
        }
        return null;
    }

    static boolean isReadScreen(String raw) {
        String s = raw.toLowerCase(Locale.ROOT).trim();
        return s.matches("(?:read|inspect|show me|look at) (?:the |this |current )?screen")
                || s.equals("what is on my screen") || s.equals("what's on my screen")
                || s.equals("স্ক্রিন পড়ে দেখাও") || s.equals("স্ক্রিনে কী আছে")
                || s.equals("পর্দায় কী আছে") || s.equals("এই স্ক্রিন পড়ো");
    }

    static Integer parseTapId(String raw) {
        Matcher m = Pattern.compile("^(?:tap|click|press)\\s+(?:(?:the )?(?:element|item|button)\\s*)?#?(\\d+)$",
                Pattern.CASE_INSENSITIVE).matcher(raw.trim());
        if (m.matches()) return safeId(m.group(1));
        Matcher bn = Pattern.compile("^(?:এলিমেন্ট|আইটেম)\\s*([0-9০-৯]+)\\s*(?:এ\\s*)?(?:ট্যাপ|চাপ দাও)$").matcher(raw.trim());
        return bn.matches() ? safeId(normalizeDigits(bn.group(1))) : null;
    }

    static TypeRequest parseTypeRequest(String raw) {
        Matcher m = Pattern.compile("^(?:type|enter|write)\\s+[“\"]?(.+?)[”\"]?\\s+(?:into|in)\\s+(?:field|element)\\s*#?(\\d+)$",
                Pattern.CASE_INSENSITIVE).matcher(raw.trim());
        if (m.matches()) {
            String value = m.group(1).trim();
            Integer id = safeId(m.group(2));
            if (value.length() > 2000 || id == null) return null;
            return new TypeRequest(id, value);
        }
        Matcher bn = Pattern.compile("^ফিল্ড\\s*([0-9০-৯]+)\\s*এ\\s*(.+?)\\s*(?:লিখে দাও|টাইপ করো)$").matcher(raw.trim());
        if (bn.matches()) {
            String value = bn.group(2).trim();
            Integer id = safeId(normalizeDigits(bn.group(1)));
            if (value.length() > 2000 || id == null) return null;
            return new TypeRequest(id, value);
        }
        return null;
    }

    static Integer parseLongPressId(String raw) {
        Matcher m = Pattern.compile("^(?:long press|long click)\\s+(?:element\\s*)?#?(\\d+)$",
                Pattern.CASE_INSENSITIVE).matcher(raw.trim());
        return m.matches() ? safeId(m.group(1)) : null;
    }

    static String[] parseScroll(String raw) {
        Matcher m = Pattern.compile("^scroll\\s+(?:element\\s*)?#?(\\d+)\\s+(up|down)$",
                Pattern.CASE_INSENSITIVE).matcher(raw.trim());
        if (!m.matches()) return null;
        Integer id = safeId(m.group(1));
        if (id == null) return null;
        return new String[]{String.valueOf(id), m.group(2).toLowerCase(Locale.ROOT)};
    }

    private static Integer safeId(String raw) {
        try {
            int id = Integer.parseInt(raw);
            return id > 0 && id <= 300 ? id : null;
        } catch (Exception ignored) { return null; }
    }

    private static String normalizeDigits(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            out.append(ch >= '০' && ch <= '৯' ? (char) ('0' + (ch - '০')) : ch);
        }
        return out.toString();
    }

    private static boolean isConfirmScreenAction(String raw) {
        String s = raw.toLowerCase(Locale.ROOT).trim().replaceAll("[.!?।]+$", "");
        return "confirm screen action".equals(s) || "স্ক্রিনের কাজ নিশ্চিত করো".equals(s);
    }

    private static boolean isCancelScreenAction(String raw) {
        String s = raw.toLowerCase(Locale.ROOT).trim().replaceAll("[.!?।]+$", "");
        return "cancel screen action".equals(s) || "স্ক্রিনের কাজ বাতিল করো".equals(s);
    }

    private static AssistantReply disabledReply() {
        return new AssistantReply("JARVIS Screen Control is not enabled. Turn it on in Android Settings → Accessibility → JARVIS Screen Control. It will remain inactive until you enable it.");
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null || message.trim().isEmpty() ? "the screen is locked or unavailable" : message;
    }

    private static Pending readPending(Context c) {
        String raw = prefs(c).getString(KEY, "");
        if (raw == null || raw.isEmpty()) return null;
        try {
            org.json.JSONObject o = new org.json.JSONObject(raw);
            Pending p = new Pending(o.optString("action"), o.optInt("elementId"),
                    o.optString("text"), o.optLong("expiresAt"));
            if (p.expiresAt < System.currentTimeMillis()) { clearPending(c); return null; }
            return p;
        } catch (Exception ignored) { clearPending(c); return null; }
    }

    private static void writePending(Context c, Pending p) {
        try {
            String raw = new org.json.JSONObject().put("action", p.action)
                    .put("elementId", p.elementId).put("text", p.text)
                    .put("expiresAt", p.expiresAt).toString();
            prefs(c).edit().putString(KEY, raw).commit();
        } catch (Exception ignored) { clearPending(c); }
    }

    private static void clearPending(Context c) {
        prefs(c).edit().remove(KEY).commit();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
