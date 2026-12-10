package com.orbit.assistant;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public final class AssistantReply {
    /** How many cited pages one reply carries forward. Beyond this, a citation list is noise. */
    public static final int MAX_SOURCE_URLS = 6;

    public final String text;
    public final List<Action> actions;
    /** Human-readable snapshot of the memories supplied to the AI for this turn. */
    public final String memoryUsage;
    /** Optional local suggestion. Orbit never saves this without confirmation. */
    public final String suggestedMemoryText;
    public final String suggestedMemoryCategory;
    /**
     * The pages this answer's hosted web search actually consulted, in the order they appeared.
     *
     * <p>Structured provenance rather than text scraped back out of the answer. Orbit already
     * showed one source chip under a web answer by pulling a URL out of the reply's own prose,
     * which works for the one address the model chose to write down and knows nothing about the
     * rest. Rich Answers needs the real list: a picture is only worth showing when it belongs to a
     * page the answer genuinely used, and "genuinely used" is a fact the provider reports rather
     * than something a regular expression can infer.
     *
     * <p>Empty for every provider without hosted search, and empty for an answer that did not use
     * it. Empty alone cannot distinguish an ordinary model answer from missing upstream
     * provenance; strongly visual requests record that distinction in Rich Answers diagnostics.
     */
    public final List<String> sourceUrls;
    /**
     * The provider, model and strength this reply was produced with, or null when Orbit answered on
     * the phone without a model. Set by the provider that sent the request; never guessed.
     */
    public final ResponseDetails details;

    public AssistantReply(String text) {
        this(text, new ArrayList<>(), "", "", "");
    }

    public AssistantReply(String text, List<Action> actions) {
        this(text, actions, "", "", "");
    }

    public AssistantReply(String text, List<Action> actions, String memoryUsage,
                          String suggestedMemoryText, String suggestedMemoryCategory) {
        this(text, actions, memoryUsage, suggestedMemoryText, suggestedMemoryCategory, null);
    }

    public AssistantReply(String text, List<Action> actions, String memoryUsage,
                          String suggestedMemoryText, String suggestedMemoryCategory,
                          List<String> sourceUrls) {
        this(text, actions, memoryUsage, suggestedMemoryText, suggestedMemoryCategory, sourceUrls, null);
    }

    public AssistantReply(String text, List<Action> actions, String memoryUsage,
                          String suggestedMemoryText, String suggestedMemoryCategory,
                          List<String> sourceUrls, ResponseDetails details) {
        this.details = details;
        this.text = text == null ? "" : text;
        this.actions = actions == null ? new ArrayList<>() : actions;
        this.memoryUsage = memoryUsage == null ? "" : memoryUsage.trim();
        this.suggestedMemoryText = suggestedMemoryText == null ? "" : suggestedMemoryText.trim();
        this.suggestedMemoryCategory = suggestedMemoryCategory == null ? "" : suggestedMemoryCategory.trim();
        List<String> sources = new ArrayList<>();
        if (sourceUrls != null) {
            for (String url : sourceUrls) {
                if (sources.size() >= MAX_SOURCE_URLS) break;
                // Bounded and validated here rather than at each reader, so nothing downstream has
                // to defend itself against a scheme a provider put in a citation field.
                if (url == null || !RichAnswerUrlPolicy.isOpenableWebUrl(url.trim())) continue;
                String clean = url.trim();
                if (!sources.contains(clean)) sources.add(clean);
            }
        }
        this.sourceUrls = java.util.Collections.unmodifiableList(sources);
    }

    /** The same reply carrying the pages its search consulted. Text and actions are untouched. */
    public AssistantReply withSourceUrls(List<String> urls) {
        return new AssistantReply(text, actions, memoryUsage, suggestedMemoryText,
                suggestedMemoryCategory, urls, details);
    }

    /** Normalize display text without dropping provider provenance or memory metadata. */
    public AssistantReply withText(String value) {
        return new AssistantReply(value, actions, memoryUsage, suggestedMemoryText,
                suggestedMemoryCategory, sourceUrls, details);
    }

    /** The same reply, recording what produced it. */
    public AssistantReply withDetails(ResponseDetails value) {
        return new AssistantReply(text, actions, memoryUsage, suggestedMemoryText,
                suggestedMemoryCategory, sourceUrls, value);
    }

    public static AssistantReply fromJson(JSONObject obj) {
        String text = obj.optString("text", "");
        List<Action> actions = new ArrayList<>();
        JSONArray arr = obj.optJSONArray("actions");
        if (arr != null) {
            // A provider response is one proposed plan, not a collection of independent commands.
            // If any member is malformed or outside the shared schema, discard the entire plan so
            // a valid-looking prefix cannot execute after an invalid tail was silently skipped.
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null || !hasOnlyActionEnvelopeKeys(item)
                        || !(item.opt("type") instanceof String)
                        || !(item.opt("params") instanceof JSONObject)
                        || (item.has("requiresConfirmation")
                        && !(item.opt("requiresConfirmation") instanceof Boolean))) {
                    actions.clear();
                    break;
                }
                Action candidate = new Action(item.optString("type", ""),
                        item.optJSONObject("params"), item.optBoolean("requiresConfirmation", false));
                if (!ActionSchema.isValid(candidate)) {
                    actions.clear();
                    break;
                }
                actions.add(candidate);
            }
        }
        return new AssistantReply(text, actions);
    }

    /** Reject provider envelope fields that are not part of the public action contract. */
    private static boolean hasOnlyActionEnvelopeKeys(JSONObject item) {
        java.util.Iterator<String> keys = item.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (!"type".equals(key) && !"params".equals(key)
                    && !"requiresConfirmation".equals(key)) return false;
        }
        return true;
    }

    public static final class Action {
        public final String type;
        public final JSONObject params;
        public final boolean requiresConfirmation;
        public Action(String type, JSONObject params, boolean confirm) {
            this.type = type == null ? "" : type;
            this.params = params == null ? new JSONObject() : params;
            // Some actions are too consequential to let their confirmation be optional. A model
            // that forgets requiresConfirmation, a restored backup, or a hand-built action must
            // not be able to reach a calendar write unconfirmed, so the requirement is a property
            // of the action itself rather than something each execution path remembers to check.
            //
            // Local reminders and clipboard replacement mutate user data immediately, so they
            // require the same explicit preview even when a provider or restored Routine omits it.
            // A dial to a protected emergency or crisis number joins the gate for the same reason:
            // a model once returned a DIAL action alongside safety advice and opened the dialer.
            this.requiresConfirmation = confirm
                    || CalendarActionExecutor.alwaysConfirms(this.type)
                    || EmergencyDialGuard.alwaysConfirms(this.type, this.params)
                    || requiresExplicitActionPreview(this.type);
        }

        private static boolean requiresExplicitActionPreview(String type) {
            if (type == null) return false;
            switch (type.trim().toUpperCase(java.util.Locale.US)) {
                case "SET_REMINDER":
                case "SMS":
                case "SMS_CONTACT":
                case "SHARE":
                case "COPY":
                    return true;
                default:
                    return false;
            }
        }
    }
}
