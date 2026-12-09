package com.jarvis.smoke.sherpa;

/**
 * Compile-time class presence probe only. This never constructs a recognizer,
 * loads native libraries, opens the microphone, or loads model weights.
 */
public final class SherpaApiProbe {
    private static final String[] API_TYPES = {
            "com.k2fsa.sherpa.onnx.OnlineRecognizer",
            "com.k2fsa.sherpa.onnx.OnlineRecognizerConfig",
            "com.k2fsa.sherpa.onnx.OnlineModelConfig",
            "com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig",
            "com.k2fsa.sherpa.onnx.OnlineStream",
            "com.k2fsa.sherpa.onnx.FeatureConfig",
            "com.k2fsa.sherpa.onnx.EndpointConfig",
            "com.k2fsa.sherpa.onnx.EndpointRule"
    };

    private SherpaApiProbe() {}

    public static String[] requiredApiTypes() {
        return API_TYPES.clone();
    }
}
