package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** App launch and Home navigation must use Android's public launch surfaces only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class AppNavigationActionPlatformTest {

    @Test public void openAppLaunchesTheResolvedInstalledPackage() throws Exception {
        Activity context = activity();
        String packageName = "com.example.musicplayer";
        String activityName = packageName + ".MainActivity";
        PackageInfo installed = new PackageInfo();
        installed.packageName = packageName;
        installed.applicationInfo = new ApplicationInfo();
        installed.applicationInfo.packageName = packageName;
        ActivityInfo launcher = new ActivityInfo();
        launcher.packageName = packageName;
        launcher.name = activityName;
        launcher.applicationInfo = installed.applicationInfo;
        launcher.exported = true;
        installed.activities = new ActivityInfo[]{launcher};
        Shadows.shadowOf(context.getPackageManager()).installPackage(installed);

        Intent expectedLaunch = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(packageName, activityName);
        register(context, expectedLaunch);

        DeviceActionExecutor.Result result = DeviceActionExecutor.executeDetailed(context,
                new AssistantReply.Action("OPEN_APP",
                        new JSONObject().put("app", packageName), false));

        assertEquals(DeviceActionExecutor.STATUS_SUCCESS, result.status);
        Intent launched = Shadows.shadowOf(context).getNextStartedActivity();
        assertNotNull(launched);
        assertEquals(packageName, launched.getComponent().getPackageName());
        assertEquals(activityName, launched.getComponent().getClassName());
    }

    @Test public void missingAppDoesNotLaunchAnUnrelatedActivity() throws Exception {
        Activity context = activity();
        DeviceActionExecutor.Result result = DeviceActionExecutor.executeDetailed(context,
                new AssistantReply.Action("OPEN_APP",
                        new JSONObject().put("app", "com.example.notinstalled"), false));

        assertEquals(DeviceActionExecutor.STATUS_UNAVAILABLE, result.status);
        assertNull(Shadows.shadowOf(context).getNextStartedActivity());
    }

    @Test public void goHomeUsesTheSystemHomeIntentAndDoesNotClaimToCloseOtherApps()
            throws Exception {
        Activity context = activity();
        Intent expected = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        register(context, expected);

        DeviceActionExecutor.Result result = DeviceActionExecutor.executeDetailed(context,
                new AssistantReply.Action("GO_HOME", new JSONObject(), false));

        assertEquals(DeviceActionExecutor.STATUS_SUCCESS, result.status);
        assertTrue(result.message.toLowerCase(java.util.Locale.US).contains("previous app remains running"));
        Intent launched = Shadows.shadowOf(context).getNextStartedActivity();
        assertNotNull(launched);
        assertEquals(Intent.ACTION_MAIN, launched.getAction());
        assertTrue(launched.hasCategory(Intent.CATEGORY_HOME));
    }

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).setup().get();
    }

    private static void register(Activity context, Intent expected) {
        ResolveInfo handler = new ResolveInfo();
        handler.activityInfo = new ActivityInfo();
        handler.activityInfo.packageName = expected.getComponent() == null
                ? context.getPackageName() : expected.getComponent().getPackageName();
        handler.activityInfo.name = expected.getComponent() == null
                ? "PlatformLaunchHandler" : expected.getComponent().getClassName();
        handler.activityInfo.exported = true;
        handler.activityInfo.applicationInfo = context.getApplicationInfo();
        Shadows.shadowOf(context.getPackageManager()).addResolveInfoForIntent(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), handler);
        Shadows.shadowOf(context.getPackageManager()).addResolveInfoForIntent(expected, handler);
    }
}
