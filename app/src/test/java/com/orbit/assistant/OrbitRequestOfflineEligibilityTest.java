package com.orbit.assistant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Ensures deterministic local requests are not held behind a cloud-network constraint. */
public final class OrbitRequestOfflineEligibilityTest {

    @Test public void bengaliFlashlightCommandIsEligibleWithoutNetworkEvenWithCloudProviderSelected() {
        RecentActionContext.clear();
        assertTrue("LocalCommandRouter must recognize the Bengali flashlight phrase",
                LocalCommandRouter.canHandle("টর্চ জ্বালাও"));
        assertTrue("Offline eligibility must include deterministic local commands",
                OrbitRequestManager.offlineEligible("টর্চ জ্বালাও", false, false));
    }

    @Test public void bengaliMultiActionDeviceCommandIsEligibleWithoutNetwork() {
        RecentActionContext.clear();
        assertTrue("LocalCommandRouter must recognize the Bengali multi-action phrase",
                LocalCommandRouter.canHandle("টর্চ জ্বালাও তারপর ভলিউম ৩০% করো"));
        assertTrue("Offline eligibility must include deterministic local commands",
                OrbitRequestManager.offlineEligible(
                        "টর্চ জ্বালাও তারপর ভলিউম ৩০% করো", false, false));
    }

    @Test public void unsupportedOrAmbiguousDeviceTextDoesNotBecomeOfflineEligibleByGuessing() {
        assertFalse(OrbitRequestManager.offlineEligible(
                "টর্চ জ্বালাও এবং অজানা কাজটি করো", false, false));
    }

    @Test public void offlineProviderRemainsEligible() {
        assertTrue(OrbitRequestManager.offlineEligible("Explain quantum physics", false, true));
    }

    @Test public void failedAutoRouteRemainsEligibleToReportItsLocalError() {
        assertTrue(OrbitRequestManager.offlineEligible("Explain quantum physics", true, false));
    }
}
