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

    @Test public void unsupportedDeviceChainIsEligibleOnlyForLocalRefusal() {
        RecentActionContext.clear();
        String phrase = "টর্চ জ্বালাও এবং অজানা কাজটি করো";
        assertTrue(LocalCommandRouter.isUnsupportedMultiAction(phrase));
        assertTrue(OrbitRequestManager.offlineEligible(phrase, false, false));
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

    @Test public void unsupportedDeviceChainNeverNeedsCloudConnectivity() {
        android.content.Context context =
                org.robolectric.RuntimeEnvironment.getApplication();
        RecentActionContext.clear();
        assertTrue(OrbitRequestManager.offlineEligible(context,
                "টর্চ জ্বালাও এবং অজানা কাজটি করো", false, false));
    }

    @Test public void bengaliCalculatorAndUnitConversionAreHandledOffline() {
        assertTrue("Bengali multiplication", CalculatorRouter.canHandle("২৫ × ১৬ কত?"));
        assertTrue("Bengali multiplication result", CalculatorRouter.answer("২৫ × ১৬ কত?").contains("400"));
        assertTrue("Bengali kilometre conversion", UnitConversionRouter.canHandle("৫ কিলোমিটার কত মিটার?"));
        assertTrue("Bengali kilometre conversion result",
                UnitConversionRouter.answer("৫ কিলোমিটার কত মিটার?").contains("5000"));
    }

    @Test public void mixedBengaliTodoAddAndListAreDistinctIntents() {
        android.content.Context context =
                org.robolectric.RuntimeEnvironment.getApplication();
        assertTrue(LocalReminderTodoRouter.canHandle("নতুন To-do যোগ করো: সাইটের মাপ যাচাই"));
        assertTrue(LocalReminderTodoRouter.canHandle("আমার To-do তালিকা দেখাও"));
        AssistantReply add = LocalReminderTodoRouter.tryHandle(context,
                "নতুন To-do যোগ করো: সাইটের মাপ যাচাই");
        assertTrue("Add should preview the extracted task title",
                add != null && add.text.contains("সাইটের মাপ যাচাই"));
        AssistantReply list = LocalReminderTodoRouter.tryHandle(context,
                "আমার To-do তালিকা দেখাও");
        assertTrue("List must not ask what task to add",
                list != null && !list.text.contains("What task should I add"));
    }

    @Test public void naturalBengaliScreenReadIsRecognizedLocally() {
        String phrase = "আমার স্ক্রিনে কী আছে পড়ো";
        assertTrue(AccessibilityCommandRouter.canHandle(phrase));
        assertTrue(OrbitRequestManager.offlineEligible(phrase, false, false));
    }

    @Test public void unsupportedDeviceMultiActionIsRefusedLocallyAndEligibleOffline() {
        String phrase = "টর্চ জ্বালাও এবং অজানা কাজটি করো";
        assertTrue(LocalCommandRouter.isUnsupportedMultiAction(phrase));
        assertTrue(OrbitRequestManager.offlineEligible(phrase, false, false));
        AssistantReply refusal = LocalCommandRouter.tryHandle(
                org.robolectric.RuntimeEnvironment.getApplication(), phrase);
        assertTrue(refusal != null && refusal.text.contains("No device actions were performed"));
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
