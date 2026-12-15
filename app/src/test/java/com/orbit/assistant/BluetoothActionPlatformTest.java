package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.content.Intent;
import android.bluetooth.BluetoothAdapter;
import android.provider.Settings;

import com.orbit.assistant.AssistantReply;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** Bluetooth changes are always handed to Android's system-owned UI on supported API levels. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29)
public final class BluetoothActionPlatformTest {

    @Test public void enablingBluetoothUsesAndroidConfirmationOnApi29() throws Exception {
        assertSystemHandoff(true, BluetoothAdapter.ACTION_REQUEST_ENABLE);
    }

    @Test @Config(sdk = 35) public void enablingBluetoothUsesAndroidConfirmationOnApi35() throws Exception {
        assertSystemHandoff(true, BluetoothAdapter.ACTION_REQUEST_ENABLE);
    }

    @Test public void disablingBluetoothUsesSettingsOnApi29() throws Exception {
        assertSystemHandoff(false, Settings.ACTION_BLUETOOTH_SETTINGS);
    }

    @Test @Config(sdk = 35) public void disablingBluetoothUsesSettingsOnApi35() throws Exception {
        assertSystemHandoff(false, Settings.ACTION_BLUETOOTH_SETTINGS);
    }

    private static void assertSystemHandoff(boolean enabled, String expectedAction) throws Exception {
        Activity context = Robolectric.buildActivity(Activity.class).setup().get();
        ResolveInfo handler = new ResolveInfo();
        handler.activityInfo = new ActivityInfo();
        handler.activityInfo.packageName = context.getPackageName();
        handler.activityInfo.name = "PlatformSettingsHandler";
        Shadows.shadowOf(context.getPackageManager()).addResolveInfoForIntent(
                new Intent(expectedAction), handler);
        AssistantReply.Action action = new AssistantReply.Action("SET_BLUETOOTH",
                new JSONObject().put("enabled", enabled), false);

        DeviceActionExecutor.Result result = DeviceActionExecutor.executeDetailed(context, action);
        Intent launched = Shadows.shadowOf(context).getNextStartedActivity();

        assertEquals(DeviceActionExecutor.STATUS_HANDED_OFF, result.status);
        assertTrue("a system handoff must not be reported as a completed Bluetooth state change",
                result.message.contains("Android") || result.message.contains("Bluetooth settings"));
        assertNotNull("JARVIS must launch the platform-owned control surface", launched);
        assertEquals(expectedAction, launched.getAction());
    }
}
