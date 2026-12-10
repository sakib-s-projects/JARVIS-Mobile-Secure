package com.orbit.assistant;

import android.content.Context;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Foundation for 0.6 chained actions.
 *
 * Orbit already produced arrays of actions, but each surface executed them in an ad hoc way.
 * This engine centralizes ordering, confirmation, per-step results, and stop/continue behavior
 * so future routines, widgets, and Quick Settings tiles can share the same execution path.
 */
public final class OrbitActionEngine {
    public interface ConfirmationHandler {
        void request(AssistantReply.Action action, Runnable onAllow, Runnable onCancel);
    }

    public interface Listener {
        void onStep(AssistantReply.Action action, DeviceActionExecutor.Result result, int index, int total);
        void onFinished(boolean completedAllSteps, int completedSteps, int totalSteps);
    }

    private OrbitActionEngine() {}

    public static void execute(Context context, List<AssistantReply.Action> actions,
                               ConfirmationHandler confirmationHandler, Listener listener) {
        if (actions == null || actions.isEmpty()) {
            if (listener != null) listener.onFinished(true, 0, 0);
            return;
        }

        // Freeze the submitted plan before any asynchronous confirmation or extension callback.
        // The caller may retain and mutate its List/JSONObject after this method returns; neither
        // branch geometry nor the action eventually executed may then drift from the submitted plan.
        List<AssistantReply.Action> executionPlan = new java.util.ArrayList<>(actions.size());
        try {
            for (AssistantReply.Action submitted : actions) {
                executionPlan.add(copyAction(submitted));
            }
        } catch (org.json.JSONException invalidSnapshot) {
            if (listener != null) listener.onFinished(false, 0, actions.size());
            return;
        }
        actions = java.util.Collections.unmodifiableList(executionPlan);
        // Validate the complete submitted batch before any step can run. A malformed or
        // unknown extra action rejects the whole proposal rather than allowing a valid prefix.
        for (int i = 0; i < actions.size(); i++) {
            AssistantReply.Action candidate = actions.get(i);
            if (candidate == null || !ActionSchema.isValidForExecution(candidate)) {
                if (listener != null) {
                    listener.onStep(candidate,
                            DeviceActionExecutor.Result.failed("Action plan rejected · unsupported or invalid action"),
                            i, actions.size());
                    listener.onFinished(false, 0, actions.size());
                }
                return;
            }
        }
        // Preflight only steps that can actually run. A confirmation requirement inside
        // an untaken IF/ELSE path must not block the selected path. If a condition cannot be
        // evaluated during preflight, treat both paths as potentially reachable (fail closed).
        if (confirmationHandler == null) {
            boolean[] skipped = RoutineBranch.skippedSteps(actions, (conditionIndex, condition) -> {
                RoutineConditionEvaluator.Result outcome =
                        RoutineConditionEvaluator.evaluate(context, condition);
                return outcome.evaluable ? outcome.matched : null;
            });
            for (int i = 0; i < actions.size(); i++) {
                AssistantReply.Action action = actions.get(i);
                if (!skipped[i] && action != null && action.requiresConfirmation) {
                    if (listener != null) {
                        listener.onStep(action,
                                DeviceActionExecutor.Result.cancelled(
                                        "Confirmation unavailable · action not run"),
                                i, actions.size());
                        listener.onFinished(false, 0, actions.size());
                    }
                    return;
                }
            }
        }
        // One run is one batch of recent changes, so a follow-up after a multi-action reply knows
        // that several things just changed and asks which one, rather than undoing whichever step
        // happened to run last.
        RecentActionContext.beginBatch();
        Listener batched = new Listener() {
            @Override public void onStep(AssistantReply.Action action, DeviceActionExecutor.Result result,
                                         int index, int total) {
                if (listener != null) listener.onStep(action, result, index, total);
            }

            @Override public void onFinished(boolean completedAllSteps, int completedSteps, int totalSteps) {
                RecentActionContext.endBatch();
                if (listener != null) listener.onFinished(completedAllSteps, completedSteps, totalSteps);
            }
        };
        // Branch geometry is a fixed property of the saved chain, so it is resolved once here and
        // then only read. Nothing about how a condition evaluates can move a branch boundary.
        runStep(context, actions, RoutineBranch.flow(actions), 0, confirmationHandler, batched);
    }

    /** Makes a detached action snapshot; null steps remain null for the normal step handler. */
    private static AssistantReply.Action copyAction(AssistantReply.Action action)
            throws org.json.JSONException {
        if (action == null) return null;
        org.json.JSONObject params = new org.json.JSONObject(action.params.toString());
        return new AssistantReply.Action(action.type, params, action.requiresConfirmation);
    }

    private static void runStep(Context context, List<AssistantReply.Action> actions,
                                RoutineBranch.Flow flow, int index,
                                ConfirmationHandler confirmationHandler, Listener listener) {
        if (actions == null) {
            if (listener != null) listener.onFinished(true, 0, 0);
            return;
        }
        if (index >= actions.size()) {
            if (listener != null) listener.onFinished(true, actions.size(), actions.size());
            return;
        }

        AssistantReply.Action action = actions.get(index);
        if (action == null) {
            DeviceActionExecutor.Result skipped = DeviceActionExecutor.Result.failed("Empty action step").withContinuation(true);
            if (listener != null) listener.onStep(null, skipped, index, actions.size());
            advance(context, actions, flow, index, confirmationHandler, listener);
            return;
        }

        // Resolve contact names before showing the preview. The execution-only DIAL snapshot
        // exposes the exact number to the confirmation UI, while listeners/history retain the
        // original DIAL_CONTACT action and therefore do not persist the resolved phone number.
        AssistantReply.Action executionAction = action;
        if ("DIAL_CONTACT".equalsIgnoreCase(action.type)) {
            DeviceActionExecutor.ContactDialResolution resolution =
                    DeviceActionExecutor.resolveContactDial(context, action);
            if (resolution.failure != null || resolution.action == null) {
                DeviceActionExecutor.Result failure = resolution.failure == null
                        ? DeviceActionExecutor.Result.failed("Contact could not be resolved")
                        : resolution.failure;
                if (listener != null) {
                    listener.onStep(action, failure, index, actions.size());
                    listener.onFinished(false, index + 1, actions.size());
                }
                return;
            }
            executionAction = resolution.action;
        }
        final AssistantReply.Action actionToExecute = executionAction;

        // Conditions may change between preflight and execution. Re-check at the point
        // of use so a newly selected protected step still cannot run without approval UI.
        if (actionToExecute.requiresConfirmation && confirmationHandler == null) {
            if (listener != null) {
                listener.onStep(action,
                        DeviceActionExecutor.Result.cancelled(
                                "Confirmation unavailable · action not run"),
                        index, actions.size());
                listener.onFinished(false, index, actions.size());
            }
            return;
        }

        Runnable executeNow = () -> {
            if (RoutineConditionEvaluator.isCondition(action)) {
                RoutineConditionEvaluator.Result condition = RoutineConditionEvaluator.evaluate(context, action);
                if (!condition.evaluable) {
                    DeviceActionExecutor.Result failed = condition.permissionRequired
                            ? DeviceActionExecutor.Result.permission(condition.message)
                            : DeviceActionExecutor.Result.unavailable(condition.message);
                    if (listener != null) listener.onStep(action, failed, index, actions.size());
                    if (listener != null) listener.onFinished(false, index + 1, actions.size());
                    return;
                }
                RoutineBranch.Span span = RoutineBranch.spanAt(actions, index);
                boolean hasElse = span != null && span.hasElsePath();

                if (condition.matched) {
                    DeviceActionExecutor.Result met = DeviceActionExecutor.Result.success(
                            hasElse ? "Condition matched · running the IF path" : "Condition matched");
                    if (listener != null) listener.onStep(action, met, index, actions.size());
                    if (span != null && !span.hasTruePath() && hasElse) {
                        // Nothing on the IF path to run, so the ELSE path is stepped over here
                        // rather than being reached by falling through into it.
                        reportSkipped(listener, actions, span.elseStart, span.elseEnd,
                                "Skipped · IF path ran instead");
                        runStep(context, actions, flow, span.elseEnd, confirmationHandler, listener);
                        return;
                    }
                    runStep(context, actions, flow, index + 1, confirmationHandler, listener);
                    return;
                }

                int gated = RoutineBranch.trueSteps(action);
                DeviceActionExecutor.Result notMet = DeviceActionExecutor.Result.success(hasElse
                        ? condition.message + " · running the ELSE path"
                        : condition.message + " · skipped "
                                + Math.min(gated, Math.max(0, actions.size() - index - 1))
                                + (gated == 1 ? " step" : " steps"));
                if (listener != null) listener.onStep(action, notMet, index, actions.size());
                int skipEnd = span == null ? Math.min(actions.size(), index + 1 + gated) : span.trueEnd;
                reportSkipped(listener, actions, index + 1, skipEnd,
                        hasElse ? "Skipped · ELSE path ran instead" : "Skipped · condition not met");
                runStep(context, actions, flow, skipEnd, confirmationHandler, listener);
                return;
            }

            if (RoutineActionCatalog.EXTENSION_ACTION.equals(action.type)) {
                // Extension work is asynchronous. Accept only its first completion so a duplicate
                // or late callback cannot report the same step twice or advance the chain twice.
                OrbitExtensionActionExecutor.execute(context, action,
                        oneShotExtensionCompletion(result -> handleResult(context, actions, flow,
                                index, confirmationHandler, listener, action, result)));
                return;
            }
            ActionExecutionGrant approval =
                    ActionExecutionGrant.issueAfterConfirmation(actionToExecute);
            handleResult(context, actions, flow, index, confirmationHandler, listener, action,
                    DeviceActionExecutor.executeDetailed(context, actionToExecute, approval));
        };

        if (actionToExecute.requiresConfirmation && confirmationHandler != null) {
            // A UI callback may arrive late, be delivered twice, or race with dismissal.
            // Exactly one decision is allowed to settle this step; in particular, a stale
            // approval after cancellation must never execute the action.
            AtomicBoolean decisionMade = new AtomicBoolean(false);
            Runnable allowOnce = () -> {
                if (decisionMade.compareAndSet(false, true)) executeNow.run();
            };
            Runnable cancelOnce = () -> {
                if (!decisionMade.compareAndSet(false, true)) return;
                // Declining approval stops the complete chain. Continuing would allow later
                // actions from the same untrusted proposal to run after the user rejected it.
                DeviceActionExecutor.Result cancelled = DeviceActionExecutor.Result.cancelled("Cancelled");
                if (listener != null) {
                    listener.onStep(action, cancelled, index, actions.size());
                    listener.onFinished(false, index, actions.size());
                }
            };
            try {
                // The UI receives a detached preview object, never the executor's private snapshot.
                // A mutable JSONObject must not let a confirmation surface alter what approval runs.
                AssistantReply.Action previewAction = copyAction(actionToExecute);
                confirmationHandler.request(previewAction, allowOnce, cancelOnce);
            } catch (org.json.JSONException previewSnapshotFailure) {
                // If the display copy cannot be created, there is no trustworthy preview to approve.
                cancelOnce.run();
            } catch (RuntimeException confirmationFailure) {
                // A broken confirmation surface is never permission to execute.
                cancelOnce.run();
            }
        } else {
            executeNow.run();
        }
    }

    /**
     * Moves past the step at {@code index}.
     *
     * <p>Every ordinary continuation goes through here, including an empty step, so finishing the last step of an IF path always steps over the
     * ELSE path. Declining confirmation is not an ordinary continuation: it stops the entire
     * chain before this method is called.
     */
    private static void advance(Context context, List<AssistantReply.Action> actions,
                                RoutineBranch.Flow flow, int index,
                                ConfirmationHandler confirmationHandler, Listener listener) {
        int next = flow == null ? index + 1 : flow.nextAfter(index);
        if (flow != null) {
            reportSkipped(listener, actions, flow.skipFromAfter(index), flow.skipToAfter(index),
                    "Skipped · IF path ran instead");
        }
        runStep(context, actions, flow, next, confirmationHandler, listener);
    }

    /** Reports a range of steps the run stepped over, so nothing skipped can look like it ran. */
    private static void reportSkipped(Listener listener, List<AssistantReply.Action> actions,
                                      int from, int to, String message) {
        if (listener == null || actions == null) return;
        for (int i = Math.max(0, from); i < Math.min(actions.size(), to); i++) {
            listener.onStep(actions.get(i), DeviceActionExecutor.Result.success(message),
                    i, actions.size());
        }
    }

    /** Returns an engine-boundary completion that accepts only the first extension result. */
    static OrbitExtensionActionExecutor.Completion oneShotExtensionCompletion(
            OrbitExtensionActionExecutor.Completion delegate) {
        AtomicBoolean delivered = new AtomicBoolean(false);
        return result -> {
            if (delivered.compareAndSet(false, true) && delegate != null) {
                delegate.finish(result);
            }
        };
    }

    private static void handleResult(Context context, List<AssistantReply.Action> actions,
                                     RoutineBranch.Flow flow, int index,
                                     ConfirmationHandler confirmationHandler,
                                     Listener listener, AssistantReply.Action action,
                                     DeviceActionExecutor.Result result) {
        DeviceActionExecutor.Result safeResult = result == null
                ? DeviceActionExecutor.Result.failed("Action did not finish") : result;
        if (listener != null) listener.onStep(action, safeResult, index, actions.size());
        if (DeviceActionExecutor.STATUS_HANDED_OFF.equals(safeResult.status)
                && index + 1 < actions.size()) {
            // Another app is now in front waiting for the user, and a later step that opens its
            // own screen would bury it (two Samsung reminders would leave only the second to
            // save). The rest is shown as not run rather than run out of sight or dropped silently.
            if (listener != null) {
                for (int i = index + 1; i < actions.size(); i++) {
                    listener.onStep(actions.get(i), DeviceActionExecutor.Result.cancelled(
                            "Not run · finish in the app Orbit opened, then ask again"),
                            i, actions.size());
                }
                listener.onFinished(false, index + 1, actions.size());
            }
            return;
        }
        if (safeResult.shouldContinue) {
            advance(context, actions, flow, index, confirmationHandler, listener);
        } else if (listener != null) {
            listener.onFinished(false, index + 1, actions.size());
        }
    }
}
