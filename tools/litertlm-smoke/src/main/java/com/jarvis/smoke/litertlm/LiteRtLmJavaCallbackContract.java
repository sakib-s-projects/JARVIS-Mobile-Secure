package com.jarvis.smoke.litertlm;

import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import com.google.ai.edge.litertlm.Message;
import com.google.ai.edge.litertlm.MessageCallback;

/**
 * Compile-only contract for the Java callback route in LiteRT-LM 0.20.1.
 *
 * This method is deliberately never invoked by the smoke workflow. It proves that Java source
 * can type-check the Engine/Conversation lifecycle and callback signatures without initializing
 * native code, loading model weights, or running inference.
 */
final class LiteRtLmJavaCallbackContract {
    private LiteRtLmJavaCallbackContract() {}

    static void compileOnly(
            EngineConfig engineConfig,
            ConversationConfig conversationConfig,
            String prompt) {
        Engine engine = new Engine(engineConfig);
        Conversation conversation = null;
        try {
            conversation = engine.createConversation(conversationConfig);
            conversation.sendMessageAsync(prompt, new MessageCallback() {
                @Override
                public void onMessage(Message message) {
                    // Compile-time type check only; no output or side effects.
                }

                @Override
                public void onDone() {
                    // Compile-time callback contract only.
                }

                @Override
                public void onError(Throwable error) {
                    // Compile-time callback contract only.
                }
            });
            conversation.cancelProcess();
        } finally {
            if (conversation != null) {
                conversation.close();
            }
            engine.close();
        }
    }
}
