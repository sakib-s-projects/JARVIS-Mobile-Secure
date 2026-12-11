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

    @Test public void offlineProviderRemainsEligible() {
        RecentActionContext.clear();
        assertTrue(OrbitRequestManager.offlineEligible("Explain quantum physics", false, true));
    }

    @Test public void failedAutoRouteRemainsEligibleToReportItsLocalError() {
        RecentActionContext.clear();
        assertTrue(OrbitRequestManager.offlineEligible("Explain quantum physics", true, false));
    }
}
