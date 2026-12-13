package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class PrivacySecurityGatewayTest {
    private Context context;
    private Bitmap image;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        Prefs.get(context).edit().clear().commit();
        image = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
    }

    private AiRequest request(boolean explicitAttachment) {
        AssistantClient.History oldTurn = new AssistantClient.History(
                "user", "আগের কথোপকথন", true, "/private/local/photo.jpg",
                "image", "Private photo", "PRIVATE_OLD_ATTACHMENT_TEXT");
        return AiRequest.builder()
                .prompt("এই ছবিটি বর্ণনা করো")
                .screenText("PRIVATE_CURRENT_SCREEN_TEXT")
                .screenshot(image)
                .history(Collections.singletonList(oldTurn))
                .selection(AiSelection.of(Prefs.PROVIDER_GEMINI,
                        OrbitModelCatalog.GEMINI_38_FLASH, null))
                .explicitAttachment(explicitAttachment)
                .notificationContext("PRIVATE_NOTIFICATION")
                .memoryContext("PRIVATE_MEMORY")
                .trustedTaskContext("PRIVATE_TASK")
                .keptContext(new KeptContext.Prepared(
                        "PRIVATE_KEPT_CONTEXT", Collections.emptySet(), Collections.emptyList()))
                .build();
    }

    @Test public void implicitPhoneContextAndImagesNeverCrossCloudBoundary() {
        Prefs.get(context).edit().putBoolean(Prefs.SCREEN_CONTEXT, true).commit();

        AiRequest safe = PrivacySecurityGateway.forCloud(context, request(false));

        assertEquals("এই ছবিটি বর্ণনা করো", safe.prompt);
        assertEquals("", safe.screenText);
        assertTrue(safe.images.isEmpty());
        assertEquals("", safe.notificationContext);
        assertEquals("", safe.memoryContext);
        assertEquals("", safe.trustedTaskContext);
        assertTrue(safe.keptContext.isEmpty());
        assertEquals(1, safe.history.size());
        assertEquals("আগের কথোপকথন", safe.history.get(0).content);
        assertFalse(safe.history.get(0).screenAttached);
        assertEquals("", safe.history.get(0).attachmentPath);
        assertEquals("", safe.history.get(0).attachmentText);
    }

    @Test public void explicitAttachmentAndScreenSettingAllowCurrentScreenAndImage() {
        Prefs.get(context).edit().putBoolean(Prefs.SCREEN_CONTEXT, true).commit();

        AiRequest safe = PrivacySecurityGateway.forCloud(context, request(true));

        assertEquals("PRIVATE_CURRENT_SCREEN_TEXT", safe.screenText);
        assertEquals(1, safe.images.size());
        assertSame(image, safe.images.get(0));
        assertEquals("", safe.notificationContext);
        assertEquals("", safe.memoryContext);
        assertEquals("", safe.trustedTaskContext);
        assertTrue(safe.keptContext.isEmpty());
    }

    @Test public void explicitImageDoesNotOverrideDisabledScreenContextSetting() {
        Prefs.get(context).edit().putBoolean(Prefs.SCREEN_CONTEXT, false).commit();

        AiRequest safe = PrivacySecurityGateway.forCloud(context, request(true));

        assertEquals("", safe.screenText);
        assertEquals(1, safe.images.size());
        assertSame(image, safe.images.get(0));
    }
}
