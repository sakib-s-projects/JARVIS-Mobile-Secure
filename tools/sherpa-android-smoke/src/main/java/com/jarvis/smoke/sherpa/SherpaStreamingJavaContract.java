package com.jarvis.smoke.sherpa;

import android.content.res.AssetManager;

import com.k2fsa.sherpa.onnx.FeatureConfig;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineRecognizer;
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig;

/**
 * Compile-only contract for Sherpa-ONNX 1.13.8 streaming ASR on Java/Android.
 *
 * This method is never invoked by CI. It does not initialize JNI, read model assets,
 * open the microphone, or perform inference.
 */
final class SherpaStreamingJavaContract {
    private SherpaStreamingJavaContract() {}

    static void compileOnly(AssetManager assets, float[] pcmSamples) {
        OnlineRecognizer recognizer = null;
        OnlineStream stream = null;
        try {
            FeatureConfig featureConfig = new FeatureConfig();
            OnlineTransducerModelConfig transducerConfig = new OnlineTransducerModelConfig();
            transducerConfig.setEncoder("encoder.onnx");
            transducerConfig.setDecoder("decoder.onnx");
            transducerConfig.setJoiner("joiner.onnx");

            OnlineModelConfig modelConfig = new OnlineModelConfig();
            modelConfig.setTransducer(transducerConfig);

            OnlineRecognizerConfig recognizerConfig = new OnlineRecognizerConfig();
            recognizerConfig.setFeatConfig(featureConfig);
            recognizerConfig.setModelConfig(modelConfig);

            recognizer = new OnlineRecognizer(assets, recognizerConfig);
            // Kotlin's default hotwords argument is not exposed as a Java no-arg overload.
            stream = recognizer.createStream("");
            stream.acceptWaveform(pcmSamples, 16000);

            while (recognizer.isReady(stream)) {
                recognizer.decode(stream);
            }

            recognizer.getResult(stream);
            if (recognizer.isEndpoint(stream)) {
                recognizer.reset(stream);
            }
        } finally {
            if (stream != null) {
                stream.release();
            }
            if (recognizer != null) {
                recognizer.release();
            }
        }
    }
}
