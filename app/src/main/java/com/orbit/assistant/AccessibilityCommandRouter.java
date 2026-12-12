package com.orbit.assistant;

import android.content.Context;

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
    private static volatile Pending pendingAction;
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

    /** Side-effect-free recognition for commands handled exclusively by AccessibilityService. */
    static boolean canHandle(String raw) {
        if (raw == null) return false;
        String text = raw.trim();
        Pending pending = pendingAction;
        boolean hasPending = pending != null && pending.expiresAt >= System.currentTimeMillis();
        return !text.isEmpty() && (isReadScreen(text) || parseTapId(text) != null
                || parseTypeRequest(text) != null || parseLongPressId(text) != null
                || parseScroll(text) != null
                || (hasPending && (isConfirmScreenAction(text) || isCancelScreenAction(text))));
    }

    public static AssistantReply tryHandle(Context context, String raw) {
        if (context == null || raw == null) return null;
        String text = raw.trim();
        if (text.isEmpty()) return null;

        Pending pending = readPending();
        if (pending != null && isConfirmScreenAction(text)) {
            clearPending();
            JarvisAccessibilityService service = JarvisAccessibilityService.getInstance();
            if (service == null) return new AssistantReply("JARVIS Screen Control is not enabled. No screen action was performed.");
            String result = service.performNodeAction(pending.elementId, pending.action,
                    pending.text, true);
            return new AssistantReply(result);
        }
        if (pending != null && isCancelScreenAction(text)) {
            clearPending();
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
                writePending(new Pending("tap", tapId, "", System.currentTimeMillis() + TTL_MS));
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
            writePending(new Pending("type", type.elementId, type.text,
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

    /** Turns the internal Accessibility tree into a concise, user-facing list. */
    static String formatScreenText(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<>();
        String currentWindow = "";
        for (String line : raw.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("-- ") && trimmed.endsWith(" --")) {
                int colon = trimmed.indexOf(':');
                int end = trimmed.lastIndexOf(" --");
                String type = colon > 0 ? trimmed.substring(3, colon).trim() : "অন্য";
                String pkg = colon > 0 ? trimmed.substring(colon + 1, end).trim() : "";
                currentWindow = friendlyWindow(type, pkg);
                continue;
            }
            if (trimmed.startsWith("(") || trimmed.isEmpty()) continue;
            Matcher item = Pattern.compile("^\\d+\\s+\\[(\\d+)]\\s+\\S+(.*)$").matcher(trimmed);
            if (!item.matches()) continue;
            int id;
            try { id = Integer.parseInt(item.group(1)); }
            catch (NumberFormatException ignored) { continue; }
            String tail = item.group(2);
            Matcher desc = Pattern.compile("desc=\\\"([^\\\"]*)\\\"").matcher(tail);
            Matcher text = Pattern.compile("\\\"([^\\\"]*)\\\"").matcher(tail);
            String label = "";
            if (text.find()) label = text.group(1).trim();
            if (desc.find() && (label.isEmpty() || desc.group(1).length() > label.length()))
                label = desc.group(1).trim();
            if (label.isEmpty()) continue;
            label = label.replaceAll("\\s+", " ");
            String key = label.toLowerCase(Locale.ROOT);
            if (!seen.add(key)) continue;
            if (out.length() > 0) out.append('\\n');
            if (!currentWindow.isEmpty()) out.append(currentWindow).append(": ");
            out.append("• ").append(label).append(" (আইটেম ").append(id).append(')');
            if (seen.size() >= 60) break;
        }
        return out.toString();
    }

    private static String friendlyWindow(String type, String packageName) {
        if ("com.android.systemui".equals(packageName)) return "Android সিস্টেম";
        if (packageName.contains("coloros")) return "ColorOS";
        if ("com.android.settings".equals(packageName)) return "ফোনের সেটিংস";
        if ("application".equalsIgnoreCase(type)) return "খোলা অ্যাপ";
        if ("system".equalsIgnoreCase(type)) return "সিস্টেম";
        return "অন্য উইন্ডো";
    }

    static boolean isReadScreen(String raw) {
        String s = raw.toLowerCase(Locale.ROOT).trim();
        return s.matches("(?:read|inspect|show me|look at) (?:the |this |current )?screen")
                || s.equals("what is on my screen") || s.equals("what's on my screen")
                || s.equals("স্ক্রিন পড়ে দেখাও") || s.equals("স্ক্রিনে কী আছে")
                || s.equals("পর্দায় কী আছে") || s.equals("এই স্ক্রিন পড়ো")
                || s.matches("(?:আমার\\s+)?স্ক্রিনে\\s+(?:কি|কী)\\s+আছে\\s+(?:পড়ো|পড়ো|পড়ে\\s+দেখাও|পড়ে\\s+দেখাও)")
                || s.matches("(?:আমার\\s+)?স্ক্রিনে\\s+(?:কি|কী)\\s+দেখাচ্ছে")
                || s.matches("এই\\s+স্ক্রিনে\\s+(?:কি|কী)\\s+আছে");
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

    private static Pending readPending() {
        Pending pending = pendingAction;
        if (pending != null && pending.expiresAt < System.currentTimeMillis()) {
            pendingAction = null;
            return null;
        }
        return pending;
    }

    private static void writePending(Pending pending) {
        pendingAction = pending;
    }

    private static void clearPending() {
        pendingAction = null;
    }
}
