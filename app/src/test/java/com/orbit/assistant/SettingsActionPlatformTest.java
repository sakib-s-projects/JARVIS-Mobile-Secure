package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.Settings;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The Settings router may open only its fixed public Android destinations. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class SettingsActionPlatformTest {

    @Test public void everyAllowlistedSettingsPageOpensItsAndroidDestination() throws Exception {
        assertPage("display", Settings.ACTION_DISPLAY_SETTINGS);
        assertPage("screen", Settings.ACTION_DISPLAY_SETTINGS);
        assertPage("sound", Settings.ACTION_SOUND_SETTINGS);
        assertPage("audio", Settings.ACTION_SOUND_SETTINGS);
        assertPage("apps", Settings.ACTION_APPLICATION_SETTINGS);
        assertPage("applications", Settings.ACTION_APPLICATION_SETTINGS);
        assertPage("app info", Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        assertPage("notifications", Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        assertPage("location", Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        assertPage("battery", Settings.ACTION_BATTERY_SAVER_SETTINGS);
        assertPage("battery saver", Settings.ACTION_BATTERY_SAVER_SETTINGS);
        assertPage("storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS);
        assertPage("date and time", Settings.ACTION_DATE_SETTINGS);
        assertPage("time", Settings.ACTION_DATE_SETTINGS);
        assertPage("security", Settings.ACTION_SECURITY_SETTINGS);
        assertPage("privacy", Settings.ACTION_PRIVACY_SETTINGS);
        assertPage("accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS);
        assertPage("language", Settings.ACTION_LOCALE_SETTINGS);
        assertPage("keyboard", Settings.ACTION_INPUT_METHOD_SETTINGS);
    }

    @Test public void appInfoAndNotificationPagesAreScopedToJarvis() throws Exception {
        Activity context = activity();
        Intent appInfo = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:" + context.getPackageName()));
        register(context, appInfo);
        DeviceActionExecutor.Result appInfoResult = execute(context, "app info");
        assertEquals(DeviceActionExecutor.STATUS_SUCCESS, appInfoResult.status);
        Intent launchedAppInfo = Shadows.shadowOf(context).getNextStartedActivity();
        assertNotNull(launchedAppInfo);
        assertEquals("package:" + context.getPackageName(), launchedAppInfo.getDataString());

        Activity notificationContext = activity();
        Intent notifications = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, notificationContext.getPackageName());
        register(notificationContext, notifications);
        DeviceActionExecutor.Result notificationResult = execute(notificationContext, "notifications");
        assertEquals(DeviceActionExecutor.STATUS_SUCCESS, notificationResult.status);
        Intent launchedNotifications = Shadows.shadowOf(notificationContext).getNextStartedActivity();
        assertNotNull(launchedNotifications);
        assertEquals(notificationContext.getPackageName(),
                launchedNotifications.getStringExtra(Settings.EXTRA_APP_PACKAGE));
    }

    @Test public void unsupportedSettingsPageFailsWithoutLaunchingAnything() throws Exception {
        Activity context = activity();
        DeviceActionExecutor.Result result = execute(context, "developer options");
        assertEquals(DeviceActionExecutor.STATUS_FAILED, result.status);
        assertTrue(result.message.contains("invalid parameters"));
        assertEquals(null, Shadows.shadowOf(context).getNextStartedActivity());
    }

    private static void assertPage(String page, String expectedAction) throws Exception {
        Activity context = activity();
        Intent expected = new Intent(expectedAction);
        if ("app info".equals(page)) {
            expected.setData(Uri.parse("package:" + context.getPackageName()));
        } else if ("notifications".equals(page)) {
            expected.putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
        }
        register(context, expected);

        DeviceActionExecutor.Result result = execute(context, page);
        assertEquals("page=" + page, DeviceActionExecutor.STATUS_SUCCESS, result.status);
        Intent launched = Shadows.shadowOf(context).getNextStartedActivity();
        assertNotNull("page=" + page, launched);
        assertEquals("page=" + page, expectedAction, launched.getAction());
    }

    private static DeviceActionExecutor.Result execute(Activity context, String page)
            throws Exception {
        return DeviceActionExecutor.executeDetailed(context,
                new AssistantReply.Action("OPEN_SETTINGS_PAGE",
                        new JSONObject().put("page", page), false));
    }

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).setup().get();
    }

    private static void register(Activity context, Intent expected) {
        ResolveInfo handler = new ResolveInfo();
        handler.activityInfo = new ActivityInfo();
        handler.activityInfo.packageName = context.getPackageName();
        handler.activityInfo.name = "PlatformSettingsHandler";
        Shadows.shadowOf(context.getPackageManager())
                .addResolveInfoForIntent(expected, handler);
    }
}
