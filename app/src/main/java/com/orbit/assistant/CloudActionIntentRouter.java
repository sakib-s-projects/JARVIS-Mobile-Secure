package com.orbit.assistant;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Converts a short, clearly actionable natural-language device request into the existing
 * JARVIS Action envelope when the selected cloud provider cannot return device actions itself.
 *
 * <p>This is an interpreter, not an executor. Its only output is an untrusted proposal. The
 * proposal must pass the same ActionSchema used by every other provider, then the existing
 * OrbitActionEngine owns preview, confirmation, ordering and execution.
 */
public final class CloudActionIntentRouter {
    private static final int MAX_PROMPT_CHARS = 400;
    private static final int MAX_OUTPUT_CHARS = 12000;
    private static final int MAX_ACTIONS = 3;
    private static final long TIMEOUT_MS = 15000L;

    private static final Pattern SUBJECT = Pattern.compile(
            "(?iu)(?<![\\p{L}\\p{N}_])(?:settings?|display|screen|brightness|sound|audio|volume|"
                    + "flashlight|torch|bluetooth|wi-?fi|internet|mobile data|ringer|silent|vibrate|"
                    + "do not disturb|dnd|notification|timer|countdown|alarm|music|song|playback|"
                    + "home screen|app|application|reminder|calendar|event|sms|text message|message|"
                    + "call|dial|clipboard|copy|share|link|url|map|directions|search|"
                    + "সেটিংস|ডিসপ্লে|স্ক্রিন|উজ্জ্বলতা|ব্রাইটনেস|সাউন্ড|শব্দ|ভলিউম|টর্চ|ফ্ল্যাশলাইট|"
                    + "ব্লুটুথ|ওয়াই-?ফাই|ওয়াই-?ফাই|ইন্টারনেট|রিংটোন|সাইলেন্ট|নীরব|ভাইব্রেট|"
                    + "ডিএনডি|নোটিফিকেশন|টাইমার|অ্যালার্ম|এলার্ম|গান|মিউজিক|হোম|অ্যাপ|রিমাইন্ডার|"
                    + "ক্যালেন্ডার|ইভেন্ট|এসএমএস|মেসেজ|বার্তা|কল|ফোন|ক্লিপবোর্ড|কপি|শেয়ার|শেয়ার)"
                    + "(?![\\p{L}\\p{N}_])");
    private static final Pattern VERB = Pattern.compile(
            "(?iu)(?:\\b(?:open|show|go to|take me to|launch|start|turn|switch|set|change|"
                    + "increase|decrease|raise|lower|dim|brighten|mute|unmute|silence|vibrate|"
                    + "pause|play|resume|stop|skip|create|add|make|set up|remind|call|dial|"
                    + "text|send|copy|share|search|navigate|enable|disable|close|exit)\\b"
                    + "|খোলো|খুলে\\s+দাও|ওপেন\\s+করো|যাও|চালু\\s+করো|বন্ধ\\s+করো|বন্ধ\\s+করে\\s+দাও|"
                    + "কমাও|কমিয়ে\\s+দাও|কমিয়ে\\s+দাও|বাড়াও|বাড়াও|বাড়িয়ে\\s+দাও|বাড়িয়ে\\s+দাও|"
                    + "সেট\\s+করো|সেট\\s+করে\\s+দাও|নিভাও|জ্বালাও|চালাও|থামাও|পজ\\s+করো|প্লে\\s+করো|"
                    + "তৈরি\\s+করো|যোগ\\s+করো|মনে\\s+করিয়ে\\s+দাও|মনে\\s+করিয়ে\\s+দাও|"
                    + "কল\\s+করো|বার্তা\\s+পাঠাও|কপি\\s+করো|শেয়ার\\s+করো|শেয়ার\\s+করো)");
    /*
     * Keep English state verbs as whole tokens. Substring matching "set" would match
     * "settings", incorrectly turning an "open Bluetooth Settings" request into a toggle.
     */
    private static final Pattern STATE_CHANGE_VERB = Pattern.compile(
            "(?iu)(?<![\\p{L}\\p{N}_])(?:turn\\s+on|turn\\s+off|switch\\s+on|switch\\s+off|"
                    + "enable|disable|set|on|off)(?![\\p{L}\\p{N}_])"
                    + "|চালু|বন্ধ|অন|অফ|জ্বালাও|নিভাও");
    private static final Pattern QUESTION = Pattern.compile(
            "(?iu)^(?:what|why|when|who|which|how|explain|tell me|কেন|কীভাবে|কিভাবে|কি|কী|কোন|কখন)(?:\\s|$)");

    private static final ScheduledExecutorService TIMER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "jarvis-cloud-action-timeout");
                t.setDaemon(true);
                return t;
            });

    private static final String INSTRUCTIONS =
            "You are JARVIS's action-intent interpreter. Convert ONLY the user's explicit device/action request "
            + "into JARVIS's existing structured action envelope. The user's wording may mix Bengali and English; "
            + "understand the meaning, not exact keywords. Do not execute anything, do not claim anything was done, "
            + "and do not invent missing values. If the intent, target, recipient, date, time, amount or app is "
            + "ambiguous or not representable, return no action and ask one concise clarification in text. "
            + "Return only JSON with exactly this shape: {\\"text\\":\\"short preview wording\\",\\"actions\\":["
            + "{\\"type\\":\\"ACTION_TYPE\\",\\"params\\":{},\\"requiresConfirmation\\":false}]}. "
            + "Use zero actions when no safe exact action can be formed. Use at most 3 actions, in requested order. "
            + "Only use these existing ActionSchema types and fields: OPEN_SETTINGS {}; OPEN_SETTINGS_PAGE {page}; "
            + "OPEN_INTERNET_PANEL {}; OPEN_BLUETOOTH_SETTINGS {}; GO_HOME {}; SET_BLUETOOTH {enabled:boolean}; "
            + "OPEN_APP {app}; SET_TIMER {seconds,label}; SET_ALARM {hour,minute,label}; "
            + "SET_REMINDER {message,year,month,day,hour,minute,repeat,destination}; "
            + "CREATE_EVENT {title,description,beginMillis,endMillis}; "
            + "ADD_CALENDAR_EVENTS {events}; NAVIGATE {query}; DIAL {number}; DIAL_CONTACT {name}; "
            + "SMS {number,body}; SMS_CONTACT {name,body}; SET_VOLUME {percent OR delta}; "
            + "SET_BRIGHTNESS {percent OR delta}; SET_DND {enabled:boolean}; MEDIA_CONTROL {command}; "
            + "SET_RINGER_MODE {mode}; WEB_SEARCH {query}; OPEN_URL {url}; SHARE {text}; COPY {text}; "
            + "FLASHLIGHT {on:boolean}. For OPEN_SETTINGS_PAGE, page must be one of display, screen, sound, audio, "
            + "apps, applications, notifications, location, battery, storage, date and time, time, security, privacy, "
            + "accessibility, language, keyboard. Do not add fields. Never use shell commands, intents, package names, "
            + "file paths, SQL, URLs as executable instructions, or arbitrary Android components. Preserve exact "
            + "user-provided text, number and recipient values. SMS only opens a draft; never claim it was sent. "
            + "Calendar/reminder/copy/share/SMS/call actions require confirmation; set requiresConfirmation true "
            + "for them. All other mandatory confirmation rules are enforced by JARVIS. The phone's ActionSchema "
            + "will reject unsupported or malformed actions.";

    private CloudActionIntentRouter() {}

    /** Cheap language gate: only short requests naming a controllable target and an action verb qualify. */
    public static boolean looksLikeActionRequest(String raw) {
        if (raw == null || raw.trim().isEmpty() || raw.length() > MAX_PROMPT_CHARS) return false;
        String q = LanguageNormalizer.stripPoliteness(LanguageNormalizer.canonical(raw));
        if (q.isEmpty() || LanguageNormalizer.isConceptualQuestion(q) || QUESTION.matcher(q).find()) {
            return false;
        }
        return SUBJECT.matcher(q).find() && VERB.matcher(q).find();
    }

    /** Cloud interpretation is only a bridge for providers that do not already return actions. */
    public static boolean shouldTry(Context context, String prompt, AiSelection selection) {
        if (context == null || !looksLikeActionRequest(prompt)) return false;
        AiProvider provider = AiProviders.forSelection(context, selection);
        AiCapabilities capabilities = provider == null ? null : provider.capabilities();
        return provider != null && capabilities != null && !capabilities.deviceActions
                && provider.supportsCompletion(context);
    }

    /** Retry interpretation only when a native action-capable provider returned no actions. */
    public static boolean shouldTryFallback(Context context, String prompt, AiSelection selection) {
        if (context == null || !looksLikeActionRequest(prompt)) return false;
        AiProvider provider = AiProviders.forSelection(context, selection);
        return provider != null && provider.supportsCompletion(context);
    }

    public static void handle(Context context, String prompt, AiSelection selection,
                              AssistantClient.Callback callback) {
        if (context == null || callback == null) return;
        final AiProvider provider = AiProviders.forSelection(context, selection);
        final AtomicBoolean settled = new AtomicBoolean(false);
        TIMER.schedule(() -> {
            if (settled.compareAndSet(false, true)) {
                callback.onError("JARVIS could not safely interpret that action in time. No device action was performed.");
            }
        }, TIMEOUT_MS, TimeUnit.MILLISECONDS);

        provider.complete(context, INSTRUCTIONS, prompt, new AssistantClient.PlanCallback() {
            @Override public void onText(String rawResponse, String providerLabel) {
                if (!settled.compareAndSet(false, true)) return;
                AssistantReply reply = parseResponse(prompt, rawResponse);
                if (reply == null) {
                    callback.onError("JARVIS could not safely convert that request into a supported action. No device action was performed. Please rephrase it.");
                    return;
                }
                DiagnosticStore.recordUtilityRoute(context, "cloud-action-interpreter");
                callback.onSuccess(reply.withDetails(ResponseDetails.sentWith(selection)));
            }

            @Override public void onError(String message) {
                if (settled.compareAndSet(false, true)) {
                    callback.onError("JARVIS could not safely interpret that device command. No device action was performed. "
                            + (message == null || message.trim().isEmpty() ? "" : message));
                }
            }
        });
    }

    /** Strictly parses the envelope and validates every action before returning a proposal. */
    static AssistantReply parseResponse(String prompt, String raw) {
        if (raw == null || raw.length() > MAX_OUTPUT_CHARS) return null;
        String json = LocalActionSchema.firstJsonObject(raw);
        if (json.isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json);
            if (!onlyKeys(root, "text", "actions")
                    || !(root.opt("text") instanceof String)
                    || !(root.opt("actions") instanceof JSONArray)) return null;
            JSONArray proposed = root.optJSONArray("actions");
            if (proposed == null || proposed.length() > MAX_ACTIONS) return null;
            AssistantReply parsed = AssistantReply.fromJson(root);
            if (parsed.actions.size() != proposed.length()) return null;
            for (AssistantReply.Action action : parsed.actions) {
                if (!ActionSchema.isValid(action) || !matchesRequestedIntent(prompt, action)) return null;
            }
            if (parsed.actions.isEmpty() && parsed.text.trim().isEmpty()) return null;
            return parsed;
        } catch (Exception invalid) {
            return null;
        }
    }

    private static boolean onlyKeys(JSONObject object, String... allowed) {
        java.util.HashSet<String> keys = new java.util.HashSet<>(java.util.Arrays.asList(allowed));
        Iterator<String> it = object.keys();
        while (it.hasNext()) if (!keys.contains(it.next())) return false;
        return true;
    }

    /** A second semantic guard: a model cannot add an action for a target absent from the request. */
    private static boolean matchesRequestedIntent(String prompt, AssistantReply.Action action) {
        String q = LanguageNormalizer.canonical(prompt);
        String type = action.type;
        if ("OPEN_SETTINGS".equals(type)) return contains(q, "settings", "সেটিংস")
                && !contains(q, "display", "screen", "sound", "audio", "notifications", "location",
                "battery", "storage", "privacy", "security", "accessibility", "ডিসপ্লে", "স্ক্রিন",
                "সাউন্ড", "নোটিফিকেশন", "ব্যাটারি", "স্টোরেজ");
        if ("OPEN_SETTINGS_PAGE".equals(type)) {
            String page = action.params.optString("page", "");
            if ("display".equals(page) || "screen".equals(page)) return contains(q, "display", "screen", "ডিসপ্লে", "স্ক্রিন", "উজ্জ্বলতা");
            if ("sound".equals(page) || "audio".equals(page)) return contains(q, "sound", "audio", "সাউন্ড", "শব্দ");
            return contains(q, page);
        }
        if ("OPEN_INTERNET_PANEL".equals(type)) return contains(q, "wifi", "wi-fi", "internet", "mobile data", "ওয়াই-ফাই", "ওয়াই-ফাই", "ইন্টারনেট");
        if ("OPEN_BLUETOOTH_SETTINGS".equals(type)) return contains(q, "bluetooth", "ব্লুটুথ");
        if ("SET_BLUETOOTH".equals(type)) return contains(q, "bluetooth", "ব্লুটুথ")
                && hasStateChangeVerb(q);
        if ("FLASHLIGHT".equals(type)) return contains(q, "torch", "flashlight", "টর্চ", "ফ্ল্যাশলাইট", "লাইট")
                && hasStateChangeVerb(q);
        if ("SET_BRIGHTNESS".equals(type)) return contains(q, "brightness", "display", "screen", "ব্রাইটনেস", "উজ্জ্বলতা", "ডিসপ্লে", "স্ক্রিন")
                && contains(q, "set", "change", "increase", "decrease", "raise", "lower", "dim", "bright", "dark", "কমাও", "কমিয়ে", "কমিয়ে", "অন্ধকার", "বাড়াও", "বাড়াও", "সেট", "করো", "দাও");
        if ("SET_VOLUME".equals(type)) return contains(q, "volume", "sound", "audio", "ভলিউম", "শব্দ", "সাউন্ড", "আওয়াজ", "আওয়াজ")
                && contains(q, "set", "change", "increase", "decrease", "raise", "lower", "mute", "quiet", "কমাও", "কমিয়ে", "কমিয়ে", "বাড়াও", "বাড়াও", "সেট", "করো", "দাও");
        if ("SET_DND".equals(type)) return contains(q, "do not disturb", "dnd", "ডিএনডি", "বিরক্ত করো না")
                && hasStateChangeVerb(q);
        if ("SET_RINGER_MODE".equals(type)) return contains(q, "ringer", "silent", "vibrate", "রিং", "সাইলেন্ট", "নীরব", "ভাইব্রেট");
        if ("MEDIA_CONTROL".equals(type)) return contains(q, "music", "song", "play", "pause", "গান", "মিউজিক", "প্লে", "পজ");
        if ("SET_TIMER".equals(type)) return contains(q, "timer", "countdown", "টাইমার");
        if ("SET_ALARM".equals(type)) return contains(q, "alarm", "wake", "অ্যালার্ম", "এলার্ম");
        if ("SET_REMINDER".equals(type)) return contains(q, "reminder", "remind", "মনে করিয়ে", "মনে করিয়ে", "রিমাইন্ডার");
        if ("CREATE_EVENT".equals(type) || "ADD_CALENDAR_EVENTS".equals(type)) return contains(q, "calendar", "event", "ক্যালেন্ডার", "ইভেন্ট");
        if ("DIAL".equals(type) || "DIAL_CONTACT".equals(type)) return contains(q, "call", "dial", "ফোন", "কল");
        if ("SMS".equals(type) || "SMS_CONTACT".equals(type)) return contains(q, "sms", "text", "message", "বার্তা", "মেসেজ");
        if ("COPY".equals(type)) return contains(q, "copy", "clipboard", "কপি", "ক্লিপবোর্ড");
        if ("SHARE".equals(type)) return contains(q, "share", "শেয়ার", "শেয়ার");
        if ("NAVIGATE".equals(type)) return contains(q, "navigate", "direction", "directions", "route", "map", "রাস্তা", "ম্যাপ");
        if ("WEB_SEARCH".equals(type)) return contains(q, "search", "খুঁজে", "সার্চ");
        if ("OPEN_URL".equals(type)) return contains(q, "link", "url", "লিংক", "website", "ওয়েবসাইট", "ওয়েবসাইট");
        if ("OPEN_APP".equals(type)) {
            String app = action.params.optString("app", "");
            return !app.isEmpty() && contains(q, app);
        }
        if ("GO_HOME".equals(type)) return contains(q, "home", "হোম");
        return false;
    }

    private static boolean hasStateChangeVerb(String q) {
        return STATE_CHANGE_VERB.matcher(q == null ? "" : q).find();
    }

    private static boolean contains(String text, String... needles) {
        String normalized = text == null ? "" : text.toLowerCase(Locale.ROOT);
        for (String needle : needles) {
            if (needle == null || needle.trim().isEmpty()) continue;
            String n = LanguageNormalizer.canonical(needle).toLowerCase(Locale.ROOT);
            if (!n.isEmpty() && normalized.contains(n)) return true;
        }
        return false;
    }
}
