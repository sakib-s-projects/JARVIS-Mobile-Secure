package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;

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

    /**
     * Register a real PackageManager activity plus its manifest-style intent filter.
     * ShadowPackageManager's addResolveInfoForIntent() is deprecated and only adds an
     * exact-intent resolution entry; it does not model a package's launcher manifest.
     */
    private static void register(Activity context, Intent expected) {
        ComponentName component = expected.getComponent() == null
                ? new ComponentName(context.getPackageName(), "PlatformLaunchHandler")
                : expected.getComponent();

        ActivityInfo activity = new ActivityInfo();
        activity.packageName = component.getPackageName();
        activity.name = component.getClassName();
        activity.exported = true;
        activity.applicationInfo = new ApplicationInfo();
        activity.applicationInfo.packageName = component.getPackageName();

        Shadows.shadowOf(context.getPackageManager()).addOrUpdateActivity(activity);

        IntentFilter filter = new IntentFilter(expected.getAction());
        if (expected.getCategories() != null) {
            for (String category : expected.getCategories()) {
                filter.addCategory(category);
            }
        }
        // Intent.resolveActivity() performs default-only resolution. Model the system
        // HOME handler's DEFAULT eligibility as well as its HOME category so the
        // Robolectric PackageManager behaves like Android's installed launcher registry.
        if (Intent.ACTION_MAIN.equals(expected.getAction())
                && expected.hasCategory(Intent.CATEGORY_HOME)) {
            filter.addCategory(Intent.CATEGORY_DEFAULT);
        }
        Shadows.shadowOf(context.getPackageManager())
                .addIntentFilterForActivity(component, filter);
    }
}
