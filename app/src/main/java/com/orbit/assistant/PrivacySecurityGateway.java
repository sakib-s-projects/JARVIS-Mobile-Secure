package com.orbit.assistant;

import android.content.Context;

import java.util.Collections;
import java.util.List;
import java.util.ArrayList;

/**
 * Privacy boundary between Android-local context and remote AI providers.
 *
 * Local device actions and local screen reading do not pass through this class.
 * Cloud requests retain the user's prompt and chat history, but optional phone
 * context is denied by default. A screen capture is forwarded only when it was
 * explicitly attached by the user and screen context is enabled.
 */
final class PrivacySecurityGateway {
    private PrivacySecurityGateway() {}

    static AiRequest forCloud(Context context, AiRequest request) {
        if (request == null) return null;
        AiCapabilities capabilities = AiProviders.forSelection(context, request.selection).capabilities();
        if (capabilities.offline) return request;

        boolean userAttached = request.explicitAttachment;
        boolean allowScreen = userAttached && Prefs.screenContext(context);
        List<android.graphics.Bitmap> images = userAttached
                ? request.images : Collections.emptyList();
        List<AssistantClient.History> safeHistory = new ArrayList<>();
        for (AssistantClient.History entry : request.history) {
            if (entry != null) {
                // Preserve conversational text, but never replay old screen/image attachments
                // or their metadata into a later cloud request without fresh user action.
                safeHistory.add(new AssistantClient.History(entry.role, entry.content));
            }
        }

        return AiRequest.builder()
                .prompt(request.prompt)
                .screenText(allowScreen ? request.screenText : "")
                .images(images)
                .history(safeHistory)
                .selection(request.selection)
                .explicitAttachment(userAttached)
                // Phone notifications, vault memory and task records are private local data.
                // They are never implicitly copied into a cloud request.
                .notificationContext("")
                .memoryContext("")
                .trustedTaskContext("")
                // Kept chat context is an optional user-saved data source; require a future
                // explicit per-turn sharing control before it can cross the cloud boundary.
                .keptContext(KeptContext.Prepared.NONE)
                .cancelled(request.cancelled)
                .thinkingUpdates(request.thinkingUpdates)
                .build();
    }
}
