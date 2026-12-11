package com.orbit.assistant.local;

import android.content.Context;

import com.google.mediapipe.tasks.genai.llminference.LlmInference;
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession;

import java.io.File;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Orbit Local's inference runtime: a thin, defensive wrapper around Google's MediaPipe/LiteRT
 * LLM Inference API.
 *
 * <p>This class, and the native libraries behind it, are the entire reason the optional component
 * exists. They used to live inside every Orbit installation whether or not local AI was ever
 * enabled; now they ship only to people who chose to install Orbit Local.
 *
 * <p>A loaded model is expensive (seconds to load, roughly its size in memory), so one engine per
 * model is kept and reused across turns. Since v0.7.8.0 Beta 1 there can be two — the conversational
 * model and the much smaller action model — held independently, because swapping a 1.6 GB model out
 * and back every time somebody says "turn the flashlight off" would make the feature useless. Each
 * has its own engine, its own cancellation flag, and its own {@link #unload(ComponentModelSpec.Slot)},
 * so removing one model frees exactly its own memory.
 *
 * <p>Requests still run one at a time across both models. Local generation saturates the device,
 * and Orbit never issues concurrent turns for one conversation anyway.
 */
final class LocalLlmEngine {

    interface StreamCallback {
        /** Cumulative text so far, matching how Orbit's delta pipeline expects partials. */
        void onPartial(String cumulativeText);
        void onDone(String fullText);
        void onError(String message);
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "orbit-local-llm");
        t.setPriority(Thread.NORM_PRIORITY);
        return t;
    });

    private static final Object LOCK = new Object();
    private static final Map<ComponentModelSpec.Slot, LlmInference> ENGINES =
            new EnumMap<>(ComponentModelSpec.Slot.class);
    private static final Map<ComponentModelSpec.Slot, String> LOADED_PATHS =
            new EnumMap<>(ComponentModelSpec.Slot.class);
    /** Set by a cancel request from Orbit; polled between tokens. One flag per model. */
    private static final Map<ComponentModelSpec.Slot, AtomicBoolean> CANCEL =
            new EnumMap<>(ComponentModelSpec.Slot.class);

    private LocalLlmEngine() {}

    static boolean isLoaded() {
        synchronized (LOCK) { return !ENGINES.isEmpty(); }
    }

    static boolean isLoaded(ComponentModelSpec.Slot slot) {
        synchronized (LOCK) { return ENGINES.get(slot) != null; }
    }

    private static AtomicBoolean cancelFlag(ComponentModelSpec.Slot slot) {
        synchronized (LOCK) {
            AtomicBoolean flag = CANCEL.get(slot);
            if (flag == null) {
                flag = new AtomicBoolean(false);
                CANCEL.put(slot, flag);
            }
            return flag;
        }
    }

    /** Asks every generation in progress to stop. */
    static void requestCancel() {
        for (ComponentModelSpec.Slot slot : ComponentModelSpec.Slot.values()) requestCancel(slot);
    }

    /** Asks the generation in progress for one model, if any, to stop. */
    static void requestCancel(ComponentModelSpec.Slot slot) {
        cancelFlag(slot).set(true);
    }

    /**
     * Runs one streaming generation on the conversational model.
     *
     * <p>Kept as the plain two-argument form the chat path has always called.
     */
    static void generate(Context context, String fullPrompt, StreamCallback callback) {
        generate(context, ComponentModelSpec.CHAT, fullPrompt, callback);
    }

    /**
     * Runs one streaming generation on the named model.
     *
     * <p>The callback is invoked on the engine thread. A completed generation calls onDone;
     * explicit cancellation and the hard deadline call onError, never onDone with partial text.
     */
    static void generate(Context context, ComponentModelSpec spec, String fullPrompt,
                         StreamCallback callback) {
        AtomicBoolean cancelRequested = cancelFlag(spec.slot);
        cancelRequested.set(false);
        EXEC.execute(() -> {
            LlmInferenceSession session = null;
            GenerationCompletion completion = new GenerationCompletion();
            try {
                LlmInference llm = ensureLoaded(context, spec);
                session = LlmInferenceSession.createFromOptions(llm,
                        LlmInferenceSession.LlmInferenceSessionOptions.builder()
                                .setTopK(spec.slot == ComponentModelSpec.Slot.ACTION ? 1 : 40)
                                .setTopP(spec.slot == ComponentModelSpec.Slot.ACTION ? 1.0f : 0.95f)
                                // The action model is asked for one small JSON object. Sampling it
                                // creatively would only make a strict validator reject more of it,
                                // so it runs as close to greedy as the runtime allows.
                                .setTemperature(spec.slot == ComponentModelSpec.Slot.ACTION ? 0.0f : 0.6f)
                                .build());
                session.addQueryChunk(fullPrompt);

                StringBuilder text = new StringBuilder();
                AtomicBoolean cancelSent = new AtomicBoolean(false);
                final LlmInferenceSession activeSession = session;
                final Object doneSignal = new Object();

                activeSession.generateResponseAsync((partial, done) -> {
                    if (partial != null && !partial.isEmpty()) {
                        text.append(partial);
                        completion.publishPartial(callback, text.toString());
                    }
                    if (cancelRequested.get() && cancelSent.compareAndSet(false, true)) {
                        try { activeSession.cancelGenerateResponseAsync(); } catch (Throwable ignored) {}
                    }
                    if (done) {
                        synchronized (doneSignal) {
                            completion.markNativeDone();
                            doneSignal.notifyAll();
                        }
                    }
                });

                long deadline = System.currentTimeMillis() + 10 * 60_000L;
                long cancellationDeadline = Long.MAX_VALUE;
                synchronized (doneSignal) {
                    while (!completion.isNativeDone()
                            && System.currentTimeMillis() < deadline
                            && System.currentTimeMillis() < cancellationDeadline) {
                        doneSignal.wait(1000L);
                        if (!completion.isNativeDone() && cancelRequested.get()) {
                            if (cancellationDeadline == Long.MAX_VALUE) {
                                cancellationDeadline = System.currentTimeMillis() + 5_000L;
                            }
                            if (cancelSent.compareAndSet(false, true)) {
                                try { activeSession.cancelGenerateResponseAsync(); } catch (Throwable ignored) {}
                            }
                        }
                    }
                }

                boolean cancelled = cancelRequested.get();
                boolean timedOut = !completion.isNativeDone() && !cancelled;
                if (!completion.isNativeDone() && cancelSent.compareAndSet(false, true)) {
                    try { activeSession.cancelGenerateResponseAsync(); } catch (Throwable ignored) {}
                }
                completion.finish(callback, text.toString(), cancelled, timedOut);
            } catch (Throwable t) {
                // OutOfMemory and native failures both land here. Every engine is dropped rather
                // than only this one: running out of memory is a statement about the process, and
                // the next attempt should start from an empty one.
                unload();
                String message = t.getMessage();
                completion.fail(callback, message == null || message.trim().isEmpty()
                        ? t.getClass().getSimpleName() : message);
            } finally {
                cancelRequested.set(false);
                if (session != null) {
                    try { session.close(); } catch (Throwable ignored) {}
                }
            }
        });
    }

    /**
     * Serializes streaming and terminal callbacks. A deadline or user cancellation is a failure,
     * not a successful answer containing whatever tokens happened to arrive before it.
     */
    static final class GenerationCompletion {
        private volatile boolean nativeDone;
        private boolean terminal;

        void markNativeDone() { nativeDone = true; }
        boolean isNativeDone() { return nativeDone; }

        synchronized void publishPartial(StreamCallback callback, String text) {
            if (!terminal) callback.onPartial(text);
        }

        synchronized void finish(StreamCallback callback, String text,
                                 boolean cancelled, boolean timedOut) {
            if (terminal) return;
            terminal = true;
            if (timedOut) {
                callback.onError("Generation timed out");
            } else if (cancelled) {
                callback.onError("Generation cancelled");
            } else {
                callback.onDone(text);
            }
        }

        synchronized void fail(StreamCallback callback, String message) {
            if (terminal) return;
            terminal = true;
            callback.onError(message == null || message.trim().isEmpty()
                    ? "Generation failed" : message);
        }

        synchronized boolean isTerminal() { return terminal; }
    }

    private static LlmInference ensureLoaded(Context context, ComponentModelSpec spec) {
        synchronized (LOCK) {
            // The inference executor is single-threaded, so no other generation can be using
            // the other slot while this model is loaded. Keep at most one native model resident:
            // the 1.6 GB chat model and 547 MB action model must never coexist in RAM.
            for (ComponentModelSpec.Slot other : ComponentModelSpec.Slot.values()) {
                if (other == spec.slot) continue;
                LlmInference previous = ENGINES.remove(other);
                LOADED_PATHS.remove(other);
                if (previous != null) {
                    try { previous.close(); } catch (Throwable ignored) {}
                }
            }

            File model = ComponentModelStore.modelFile(context, spec);
            String path = model.getAbsolutePath();
            LlmInference existing = ENGINES.get(spec.slot);
            if (existing != null && path.equals(LOADED_PATHS.get(spec.slot))) return existing;
            if (existing != null) {
                try { existing.close(); } catch (Throwable ignored) {}
                ENGINES.remove(spec.slot);
                LOADED_PATHS.remove(spec.slot);
            }
            LlmInference.LlmInferenceOptions options = LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(path)
                    .setMaxTokens(spec.maxTokens)
                    .build();
            LlmInference engine =
                    LlmInference.createFromOptions(context.getApplicationContext(), options);
            ENGINES.put(spec.slot, engine);
            LOADED_PATHS.put(spec.slot, path);
            return engine;
        }
    }

    /** Frees every loaded model. Safe to call at any time. */
    static void unload() {
        for (ComponentModelSpec.Slot slot : ComponentModelSpec.Slot.values()) unload(slot);
    }

    /** Frees one loaded model, e.g. before deleting its file. Safe to call at any time. */
    static void unload(ComponentModelSpec.Slot slot) {
        synchronized (LOCK) {
            LlmInference engine = ENGINES.remove(slot);
            LOADED_PATHS.remove(slot);
            if (engine != null) {
                try { engine.close(); } catch (Throwable ignored) {}
            }
        }
    }
}
