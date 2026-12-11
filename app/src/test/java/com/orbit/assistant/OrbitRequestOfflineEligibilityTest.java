package com.orbit.assistant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Ensures deterministic local requests are not held behind a cloud-network constraint. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29)
public final class OrbitRequestOfflineEligibilityTest {

    @Test public void bengaliFlashlightCommandIsEligibleWithoutNetworkEvenWithCloudProviderSelected() {
        RecentActionContext.clear();
        assertTrue("canonical input changed: [" + LanguageNormalizer.canonical("টর্চ জ্বালাও") + "]",
                LocalCommandRouter.canHandle("টর্চ জ্বালাও"));
        assertTrue("Offline eligibility must include deterministic local commands",
                OrbitRequestManager.offlineEligible("টর্চ জ্বালাও", false, false));
    }

    @Test public void bengaliMultiActionDeviceCommandIsEligibleWithoutNetwork() {
        RecentActionContext.clear();
        assertTrue("canonical multi-action input changed: [" +
                        LanguageNormalizer.canonical("টর্চ জ্বালাও তারপর ভলিউম ৩০% করো") + "]",
                LocalCommandRouter.canHandle("টর্চ জ্বালাও তারপর ভলিউম ৩০% করো"));
        assertTrue("Offline eligibility must include deterministic local commands",
                OrbitRequestManager.offlineEligible(
                        "টর্চ জ্বালাও তারপর ভলিউম ৩০% করো", false, false));
    }

    @Test public void unsupportedOrAmbiguousDeviceTextDoesNotBecomeOfflineEligibleByGuessing() {
        RecentActionContext.clear();
        assertFalse(OrbitRequestManager.offlineEligible(
                "টর্চ জ্বালাও এবং অজানা কাজটি করো", false, false));
    }

    @Test public void allDeterministicLocalRoutesAreEligibleWithCloudProviderSelected() {
        android.content.Context context =
                org.robolectric.RuntimeEnvironment.getApplication();
        RecentActionContext.clear();

        assertTrue("local clock", OrbitRequestManager.offlineEligible(
                context, "এখন কয়টা বাজে", false, false));
        assertTrue("reminder intent", OrbitRequestManager.offlineEligible(
                context, "আগামীকাল ৮টায় আমাকে সাইট মিটিং মনে করিয়ে দাও", false, false));
        assertTrue("todo intent", OrbitRequestManager.offlineEligible(
                context, "add task inspect foundation", false, false));
        assertTrue("routine command", OrbitRequestManager.offlineEligible(
                context, "run my morning routine", false, false));
        assertTrue("device status", OrbitRequestManager.offlineEligible(
                context, "Is my battery charging?", false, false));
        assertTrue("accessibility screen read", OrbitRequestManager.offlineEligible(
                context, "read screen", false, false));
        assertTrue("calculator", OrbitRequestManager.offlineEligible(
                context, "12 + 30", false, false));
        assertTrue("unit conversion", OrbitRequestManager.offlineEligible(
                context, "convert 5 km to m", false, false));
    }

    @Test public void pendingReminderConfirmationAndLocalNotificationReplyStayOffline() throws Exception {
        android.content.Context context =
                org.robolectric.RuntimeEnvironment.getApplication();
        String pending = new org.json.JSONObject()
                .put("type", "todo_add")
                .put("id", "")
                .put("title", "inspect foundation")
                .put("triggerAt", 0L)
                .put("expiresAt", System.currentTimeMillis() + 60_000L)
                .toString();
        context.getSharedPreferences("jarvis_local_task_confirmation_v1",
                android.content.Context.MODE_PRIVATE).edit().putString("pending", pending).commit();

        assertTrue("pending task confirmation",
                OrbitRequestManager.offlineEligible(context, "Confirm", false, false));
        assertTrue("notification query with local-only reply",
                NotificationQueryHelper.canAnswerLocally(context, "show my notifications"));
    }

    @Test public void unsupportedDeviceChainDoesNotBecomeOfflineEligibleThroughOtherRouters() {
        android.content.Context context =
                org.robolectric.RuntimeEnvironment.getApplication();
        RecentActionContext.clear();
        assertFalse(OrbitRequestManager.offlineEligible(context,
                "টর্চ জ্বালাও এবং অজানা কাজটি করো", false, false));
    }

    @Test public void offlineProviderRemainsEligible() {
        RecentActionContext.clear();
        assertTrue(OrbitRequestManager.offlineEligible("Explain quantum physics", false, true));
    }

    @Test public void failedAutoRouteRemainsEligibleToReportItsLocalError() {
        RecentActionContext.clear();
        assertTrue(OrbitRequestManager.offlineEligible("Explain quantum physics", true, false));
    }
}
