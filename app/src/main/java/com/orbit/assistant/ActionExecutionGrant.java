package com.orbit.assistant;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One-shot authority to execute the exact action that a confirmation surface just approved.
 * The grant is created only by OrbitActionEngine after its allow callback wins.
 */
final class ActionExecutionGrant {
    private final String type;
    private final String params;
    private final AtomicBoolean consumed = new AtomicBoolean(false);

    private ActionExecutionGrant(AssistantReply.Action action) {
        this.type = action.type;
        this.params = action.params == null ? "" : action.params.toString();
    }

    static ActionExecutionGrant issueAfterConfirmation(AssistantReply.Action action) {
        if (action == null || !action.requiresConfirmation) return null;
        return new ActionExecutionGrant(action);
    }

    boolean consumeFor(AssistantReply.Action action) {
        if (action == null || !type.equals(action.type)
                || !params.equals(action.params == null ? "" : action.params.toString())) {
            return false;
        }
        return consumed.compareAndSet(false, true);
    }
}
