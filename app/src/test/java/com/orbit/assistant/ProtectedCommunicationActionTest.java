package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.ClipboardManager;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.content.Context;
import android.content.Intent;
import android.content.ClipData;
import android.net.Uri;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** Protected COPY/SMS actions must have no side effect before explicit approval. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29)
public final class ProtectedCommunicationActionTest {
    private Context context;
    private ClipboardManager clipboard;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        assertNotNull(clipboard);
        clipboard.setPrimaryClip(ClipData.newPlainText("test", "pre-existing clipboard"));

        // Model an installed messaging app resolving the exact SMS draft intent.
        ActivityInfo messagingActivity = new ActivityInfo();
        messagingActivity.packageName = "com.example.messaging";
        messagingActivity.name = "SmsComposerActivity";
        messagingActivity.enabled = true;
        messagingActivity.exported = true;
        ResolveInfo messagingResolver = new ResolveInfo();
        messagingResolver.activityInfo = messagingActivity;
        Intent smsIntent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:+8801700000000"));
        Shadows.shadowOf(context.getPackageManager()).addResolveInfoForIntent(smsIntent, messagingResolver);
    }

    @Test public void cancellingCopyPreviewLeavesExistingClipboardUntouched() throws Exception {
        AssistantReply.Action copy = new AssistantReply.Action("COPY",
                new JSONObject().put("text", "must only copy after approval"), true);
        final Runnable[] cancel = {null};

        OrbitActionEngine.execute(context, java.util.Collections.singletonList(copy),
                (shown, onAllow, onCancel) -> cancel[0] = onCancel,
                new OrbitActionEngine.Listener() {
                    @Override public void onStep(AssistantReply.Action action,
                                                 DeviceActionExecutor.Result result,
                                                 int index, int total) {}
                    @Override public void onFinished(boolean all, int done, int total) {}
                });

        assertNotNull("the protected COPY action must show a preview", cancel[0]);
        assertEquals("pre-existing clipboard",
                clipboard.getPrimaryClip().getItemAt(0).coerceToText(context).toString());
        cancel[0].run();
        assertEquals("cancelling must not mutate the clipboard",
                "pre-existing clipboard",
                clipboard.getPrimaryClip().getItemAt(0).coerceToText(context).toString());
        assertNull("COPY must not launch another app", 
                Shadows.shadowOf((Application) context).getNextStartedActivity());
    }

    @Test public void smsOpensOnlyDraftComposerAfterApprovalAndNeverSends() throws Exception {
        AssistantReply.Action sms = new AssistantReply.Action("SMS",
                new JSONObject().put("number", "+8801700000000")
                        .put("body", "Draft only — do not send"), true);
        final Runnable[] approve = {null};
        final Runnable[] cancel = {null};

        OrbitActionEngine.execute(context, java.util.Collections.singletonList(sms),
                (shown, onAllow, onCancel) -> {
                    assertEquals("SMS", shown.type);
                    assertEquals("+8801700000000", shown.params.optString("number"));
                    assertEquals("Draft only — do not send", shown.params.optString("body"));
                    approve[0] = onAllow;
                    cancel[0] = onCancel;
                },
                new OrbitActionEngine.Listener() {
                    @Override public void onStep(AssistantReply.Action action,
                                                 DeviceActionExecutor.Result result,
                                                 int index, int total) {
                        assertTrue(result.success);
                    }
                    @Override public void onFinished(boolean all, int done, int total) {
                        assertTrue(all);
                        assertEquals(1, done);
                    }
                });

        assertNotNull("SMS must wait for an explicit decision", approve[0]);
        assertNotNull(cancel[0]);
        assertNull("no SMS composer may open before approval",
                Shadows.shadowOf((Application) context).getNextStartedActivity());

        approve[0].run();
        Intent launched = Shadows.shadowOf((Application) context).getNextStartedActivity();
        assertNotNull("approval should open the SMS composer", launched);
        assertEquals(Intent.ACTION_SENDTO, launched.getAction());
        Uri data = launched.getData();
        assertNotNull(data);
        assertEquals("smsto", data.getScheme());
        assertEquals("+8801700000000", Uri.decode(data.getSchemeSpecificPart()));
        assertEquals("Draft only — do not send", launched.getStringExtra("sms_body"));
        assertFalse("the action must not use a direct-send intent",
                Intent.ACTION_SEND.equals(launched.getAction()));
        assertFalse("the action must not use a generic broadcast/send path",
                Intent.ACTION_SENDTO.equals(launched.getAction()) == false);
    }
}
