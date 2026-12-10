package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Regression coverage for chain cancellation and asynchronous extension lifecycle edges. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class OrbitActionEngineTest {

    @Test public void decliningAProtectedActionStopsEveryLaterStep() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        List<AssistantReply.Action> actions = Arrays.asList(
                new AssistantReply.Action("SMS",
                        new JSONObject().put("number", "+8801712345678")
                                .put("body", "Approved message"), false),
                new AssistantReply.Action("OPEN_SETTINGS", new JSONObject(), false));
        List<DeviceActionExecutor.Result> results = new ArrayList<>();
        AtomicInteger finishedCalls = new AtomicInteger();
        final boolean[] completedAll = {true};
        final int[] completed = {-1};
        final int[] total = {-1};

        OrbitActionEngine.execute(context, actions,
                (action, onAllow, onCancel) -> onCancel.run(),
                new OrbitActionEngine.Listener() {
                    @Override public void onStep(AssistantReply.Action action,
                                                 DeviceActionExecutor.Result result,
                                                 int index, int count) {
                        results.add(result);
                    }

                    @Override public void onFinished(boolean all, int done, int count) {
                        finishedCalls.incrementAndGet();
                        completedAll[0] = all;
                        completed[0] = done;
                        total[0] = count;
                    }
                });

        assertEquals("only the declined step is reported", 1, results.size());
        assertEquals(DeviceActionExecutor.STATUS_CANCELLED, results.get(0).status);
        assertFalse(results.get(0).success);
        assertEquals(1, finishedCalls.get());
        assertFalse(completedAll[0]);
        assertEquals(0, completed[0]);
        assertEquals(2, total[0]);
        assertNull("the later Settings action must not run",
                Shadows.shadowOf((Application) context).getNextStartedActivity());
    }

    @Test public void extensionCompletionAcceptsOnlyItsFirstResult() {
        AtomicInteger calls = new AtomicInteger();
        OrbitExtensionActionExecutor.Completion guarded =
                OrbitActionEngine.oneShotExtensionCompletion(result -> calls.incrementAndGet());

        guarded.finish(DeviceActionExecutor.Result.success("first"));
        guarded.finish(DeviceActionExecutor.Result.failed("duplicate"));
        guarded.finish(DeviceActionExecutor.Result.success("late"));

        assertEquals(1, calls.get());
    }

    @Test public void extensionExecutorCompletionAcceptsOnlyFirstTerminalEvent() {
        AtomicInteger calls = new AtomicInteger();
        OrbitExtensionActionExecutor.Completion guarded =
                OrbitExtensionActionExecutor.oneShotCompletion(result -> calls.incrementAndGet());
        guarded.finish(DeviceActionExecutor.Result.cancelled("timed out"));
        guarded.finish(DeviceActionExecutor.Result.success("late network response"));
        guarded.finish(DeviceActionExecutor.Result.failed("duplicate callback"));
        assertEquals("timeout/cancel must win over any late result", 1, calls.get());
    }

    @Test public void extensionTimeoutDisconnectsActiveAndLateAttachedConnections() throws Exception {
        OrbitExtensionActionExecutor.NetworkCancellation cancellation =
                new OrbitExtensionActionExecutor.NetworkCancellation();
        TrackingConnection active = new TrackingConnection();
        cancellation.attach(active);
        cancellation.cancel();
        assertTrue(cancellation.isCancelled());
        assertTrue("an active HTTPS connection must be disconnected on timeout", active.disconnected);

        TrackingConnection attachedAfterTimeout = new TrackingConnection();
        cancellation.attach(attachedAfterTimeout);
        assertTrue("queued work attaching after timeout must be disconnected immediately",
                attachedAfterTimeout.disconnected);
    }

    private static final class TrackingConnection extends HttpURLConnection {
        boolean disconnected;
        TrackingConnection() throws Exception { super(new URL("https://example.com")); }
        @Override public void disconnect() { disconnected = true; }
        @Override public boolean usingProxy() { return false; }
        @Override public void connect() throws IOException {}
    }

    @Test public void extensionHardDeadlineWinsOverLateNetworkCompletion() {
        AtomicInteger calls = new AtomicInteger();
        final DeviceActionExecutor.Result[] delivered = {null};
        OrbitExtensionActionExecutor.Completion bounded =
                OrbitExtensionActionExecutor.completionWithTimeout(result -> {
                    calls.incrementAndGet();
                    delivered[0] = result;
                }, 25L);

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(26L, TimeUnit.MILLISECONDS);
        bounded.finish(DeviceActionExecutor.Result.success("late response"));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("the deadline must settle the operation once", 1, calls.get());
        assertEquals(DeviceActionExecutor.STATUS_FAILED, delivered[0].status);
        assertEquals("Extension action timed out.", delivered[0].message);
    }

    @Test public void earlyExtensionCompletionCancelsItsDeadline() {
        AtomicInteger calls = new AtomicInteger();
        final DeviceActionExecutor.Result[] delivered = {null};
        OrbitExtensionActionExecutor.Completion bounded =
                OrbitExtensionActionExecutor.completionWithTimeout(result -> {
                    calls.incrementAndGet();
                    delivered[0] = result;
                }, 25L);

        bounded.finish(DeviceActionExecutor.Result.success("completed"));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(30L, TimeUnit.MILLISECONDS);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("a completed request must not later time out", 1, calls.get());
        assertEquals(DeviceActionExecutor.STATUS_SUCCESS, delivered[0].status);
    }

    @Test public void destroyedActivityCannotLaunchAnExtensionUrlLater() {
        try (ActivityController<Activity> controller =
                     Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            controller.destroy();
            assertFalse("a destroyed Activity must not receive a delayed extension launch",
                    OrbitExtensionActionExecutor.canLaunchFrom(activity));
        }
    }

    @Test public void completedActivityCannotLaunchAnExtensionUrlLater() {
        try (ActivityController<Activity> controller =
                     Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.finish();

            assertFalse(OrbitExtensionActionExecutor.canLaunchFrom(activity));
            assertTrue("application context remains valid for a reviewed URL",
                    OrbitExtensionActionExecutor.canLaunchFrom(
                            RuntimeEnvironment.getApplication()));
        }
    }

    @Test public void failedStepStopsLaterActionsAndReportsPartialCompletion() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        List<AssistantReply.Action> actions = Arrays.asList(
                new AssistantReply.Action("COPY",
                        new JSONObject().put("text", "first-step-completed"), false),
                new AssistantReply.Action("OPEN_APP",
                        new JSONObject().put("app", "com.example.jarvis.missing.package"), false),
                new AssistantReply.Action("COPY",
                        new JSONObject().put("text", "must-not-run"), false));
        List<DeviceActionExecutor.Result> results = new ArrayList<>();
        AtomicInteger finishedCalls = new AtomicInteger();
        final boolean[] completedAll = {true};
        final int[] completed = {-1};
        final int[] total = {-1};

        OrbitActionEngine.execute(context, actions,
                (action, onAllow, onCancel) -> onAllow.run(), new OrbitActionEngine.Listener() {
            @Override public void onStep(AssistantReply.Action action,
                                         DeviceActionExecutor.Result result,
                                         int index, int count) {
                results.add(result);
            }

            @Override public void onFinished(boolean all, int done, int count) {
                finishedCalls.incrementAndGet();
                completedAll[0] = all;
                completed[0] = done;
                total[0] = count;
            }
        });

        assertEquals("the successful prefix and first failure are reported, but not the tail",
                2, results.size());
        assertTrue(results.get(0).success);
        assertFalse(results.get(1).success);
        assertEquals(1, finishedCalls.get());
        assertFalse(completedAll[0]);
        assertEquals(2, completed[0]);
        assertEquals(3, total[0]);
        android.content.ClipboardManager clipboard =
                (android.content.ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        assertTrue("the first COPY action must complete before the failed app launch",
                clipboard != null && clipboard.getPrimaryClip() != null);
        assertEquals("the final COPY action must not overwrite the clipboard after failure",
                "first-step-completed",
                clipboard.getPrimaryClip().getItemAt(0).coerceToText(context).toString());
    }

    @Test public void invalidTailRejectsWholePlanBeforeValidPrefixRuns() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        List<AssistantReply.Action> actions = Arrays.asList(
                new AssistantReply.Action("COPY", new JSONObject().put("text", "must-not-run"), false),
                new AssistantReply.Action("UNKNOWN_ACTION", new JSONObject(), false));
        AtomicInteger stepCalls = new AtomicInteger();
        AtomicInteger finishedCalls = new AtomicInteger();
        final boolean[] completedAll = {true};

        OrbitActionEngine.execute(context, actions, null, new OrbitActionEngine.Listener() {
            @Override public void onStep(AssistantReply.Action action,
                                         DeviceActionExecutor.Result result, int index, int total) {
                stepCalls.incrementAndGet();
                assertEquals(1, index);
                assertFalse(result.success);
            }

            @Override public void onFinished(boolean all, int done, int total) {
                finishedCalls.incrementAndGet();
                completedAll[0] = all;
                assertEquals(0, done);
                assertEquals(2, total);
            }
        });

        assertEquals(1, stepCalls.get());
        assertEquals(1, finishedCalls.get());
        assertFalse(completedAll[0]);
        android.content.ClipboardManager clipboard =
                (android.content.ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        assertTrue("the valid prefix must not execute when a later step is invalid",
                clipboard == null || clipboard.getPrimaryClip() == null);
    }

    @Test public void approvedActionUsesFrozenSnapshotAndOnlyOneDecision() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        JSONObject originalParams = new JSONObject().put("text", "Original clipboard text");
        AssistantReply.Action original = new AssistantReply.Action("COPY", originalParams, true);
        final AssistantReply.Action[] preview = {null};
        final Runnable[] allow = {null};
        final Runnable[] cancel = {null};
        AtomicInteger finishedCalls = new AtomicInteger();

        OrbitActionEngine.execute(context, Arrays.asList(original),
                (shown, onAllow, onCancel) -> {
                    preview[0] = shown;
                    allow[0] = onAllow;
                    cancel[0] = onCancel;
                }, new OrbitActionEngine.Listener() {
                    @Override public void onStep(AssistantReply.Action action,
                                                 DeviceActionExecutor.Result result,
                                                 int index, int total) {}

                    @Override public void onFinished(boolean all, int done, int total) {
                        finishedCalls.incrementAndGet();
                        assertTrue(all);
                        assertEquals(1, done);
                    }
                });

        assertTrue(preview[0] != null && allow[0] != null && cancel[0] != null);
        originalParams.put("text", "Mutated after submission");
        preview[0].params.put("text", "Mutated in preview");

        allow[0].run();
        cancel[0].run();
        allow[0].run();

        assertEquals("the approved decision settles the chain once", 1, finishedCalls.get());
        android.content.ClipboardManager clipboard =
                (android.content.ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        assertTrue("the approved action must write to the clipboard",
                clipboard != null && clipboard.getPrimaryClip() != null);
        assertEquals("execution must use the frozen pre-preview value",
                "Original clipboard text",
                clipboard.getPrimaryClip().getItemAt(0).coerceToText(context).toString());
    }

}
