package com.orbit.assistant.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** Terminal-state contract for streaming inference, independent of the native MediaPipe runtime. */
public final class LocalLlmEngineCompletionTest {

    private static final class RecordingCallback implements LocalLlmEngine.StreamCallback {
        final List<String> partials = new ArrayList<>();
        String answer;
        String error;

        @Override public void onPartial(String cumulativeText) { partials.add(cumulativeText); }
        @Override public void onDone(String fullText) { answer = fullText; }
        @Override public void onError(String message) { error = message; }
    }

    @Test public void timeoutNeverPublishesPartialTextAsACompletedAnswer() {
        LocalLlmEngine.GenerationCompletion completion = new LocalLlmEngine.GenerationCompletion();
        RecordingCallback callback = new RecordingCallback();

        completion.publishPartial(callback, "অসম্পূর্ণ");
        completion.finish(callback, "অসম্পূর্ণ", false, true);

        assertEquals("অসম্পূর্ণ", callback.partials.get(0));
        assertNull(callback.answer);
        assertEquals("Generation timed out", callback.error);
    }

    @Test public void userCancellationIsReportedAsErrorNotSuccessfulPartialAnswer() {
        LocalLlmEngine.GenerationCompletion completion = new LocalLlmEngine.GenerationCompletion();
        RecordingCallback callback = new RecordingCallback();

        completion.publishPartial(callback, "{\"action\":");
        completion.finish(callback, "{\"action\":", true, false);

        assertNull(callback.answer);
        assertEquals("Generation cancelled", callback.error);
    }

    @Test public void naturallyCompletedGenerationPublishesTheFullAnswer() {
        LocalLlmEngine.GenerationCompletion completion = new LocalLlmEngine.GenerationCompletion();
        RecordingCallback callback = new RecordingCallback();

        completion.publishPartial(callback, "পূর্ণ");
        completion.finish(callback, "পূর্ণ উত্তর", false, false);

        assertEquals("পূর্ণ উত্তর", callback.answer);
        assertNull(callback.error);
    }

    @Test public void terminalCallbackIsDeliveredOnlyOnce() {
        LocalLlmEngine.GenerationCompletion completion = new LocalLlmEngine.GenerationCompletion();
        RecordingCallback callback = new RecordingCallback();

        completion.finish(callback, "partial", false, true);
        completion.finish(callback, "late full answer", false, false);
        completion.fail(callback, "late native error");
        completion.publishPartial(callback, "late token");

        assertNull(callback.answer);
        assertEquals("Generation timed out", callback.error);
        assertEquals(0, callback.partials.size());
    }

    @Test public void nativeFailureAfterPartialOutputCannotBecomeSuccess() {
        LocalLlmEngine.GenerationCompletion completion = new LocalLlmEngine.GenerationCompletion();
        RecordingCallback callback = new RecordingCallback();

        completion.publishPartial(callback, "some tokens");
        completion.fail(callback, "native failure");

        assertNull(callback.answer);
        assertEquals("native failure", callback.error);
    }
}
