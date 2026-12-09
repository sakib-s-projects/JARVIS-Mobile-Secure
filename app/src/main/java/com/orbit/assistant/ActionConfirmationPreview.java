package com.orbit.assistant;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Plain-text preview of the exact parameters an action will receive.
 *
 * <p>Confirmation is not meaningful if it names only an action type while hiding its target,
 * message body, URL, or other parameters. This formatter is display-only: it never changes the
 * action object and never decides whether an action is allowed.
 */
public final class ActionConfirmationPreview {
    private ActionConfirmationPreview() {}

    /** Returns every supplied parameter in stable key order, without silently clipping values. */
    public static String parameters(AssistantReply.Action action) {
        if (action == null) return "Action details unavailable.";
        JSONObject params = action.params;
        if (params == null || params.length() == 0) return "No additional parameters.";

        List<String> keys = new ArrayList<>();
        JSONArray names = params.names();
        if (names != null) {
            for (int i = 0; i < names.length(); i++) {
                String key = names.optString(i, "");
                if (!key.isEmpty()) keys.add(key);
            }
        }
        Collections.sort(keys);

        StringBuilder out = new StringBuilder();
        for (String key : keys) {
            if (out.length() > 0) out.append('\n');
            Object value = params.opt(key);
            out.append(key.replace('_', ' ')).append(": ");
            if (value == null || value == JSONObject.NULL) {
                out.append("null");
            } else if (value instanceof JSONObject || value instanceof JSONArray) {
                out.append(value.toString());
            } else {
                out.append(String.valueOf(value));
            }
        }
        return out.toString();
    }

    /** Complete dialog message for surfaces that do not render a separate action title. */
    public static String describe(AssistantReply.Action action) {
        if (action == null) return "Action details unavailable.";
        return "Action: " + action.type + "\n" + parameters(action);
    }
}
