package com.jarvis.smoke.litertlm;

import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import com.google.ai.edge.litertlm.Message;
import com.google.ai.edge.litertlm.MessageCallback;

/**
 * Compile-time probe only. It intentionally does not initialize an engine or load model weights.
 * Public method signatures are inspected reflectively to avoid assuming Kotlin default-argument
 * overloads are callable from Java.
 */
public final class LiteRtLmJavaApiProbe {
    private LiteRtLmJavaApiProbe() {}

    public static String describePublicApi() {
        Class<?>[] apiTypes = {
                Engine.class,
                EngineConfig.class,
                Conversation.class,
                Message.class,
                MessageCallback.class
        };

        StringBuilder report = new StringBuilder();
        for (Class<?> apiType : apiTypes) {
            report.append(apiType.getName()).append('\n');
            for (java.lang.reflect.Constructor<?> constructor : apiType.getConstructors()) {
                report.append("  ctor ").append(constructor.toGenericString()).append('\n');
            }
            for (java.lang.reflect.Method method : apiType.getMethods()) {
                if (method.getDeclaringClass() != Object.class) {
                    report.append("  method ").append(method.toGenericString()).append('\n');
                }
            }
        }
        return report.toString();
    }
}
