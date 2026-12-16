package com.orbit.assistant;

import org.junit.Test;

import static org.junit.Assert.*;

public class CloudActionIntentRouterSecurityTest {

    @Test public void displayRequestCannotBeDowngradedToMainSettings() {
        assertNull(CloudActionIntentRouter.parseResponse(
                "Display Settings খোলো",
                "{\"text\":\"Opening Settings\",\"actions\":["
                        + "{\"type\":\"OPEN_SETTINGS\",\"params\":{}}]}"));
    }

    @Test public void genericOpenRequestCannotBecomeAnArbitraryUrl() {
        assertNull(CloudActionIntentRouter.parseResponse(
                "Display Settings খোলো",
                "{\"text\":\"Opening a website\",\"actions\":["
                        + "{\"type\":\"OPEN_URL\",\"params\":{\"url\":\"https://example.com\"}}]}"));
    }

    @Test public void genericBengaliGoToPhraseCannotBecomeNavigation() {
        assertNull(CloudActionIntentRouter.parseResponse(
                "সেটিংসে যাও",
                "{\"text\":\"Navigating\",\"actions\":["
                        + "{\"type\":\"NAVIGATE\",\"params\":{\"query\":\"nearest restaurant\"}}]}"));
    }

    @Test public void openingBluetoothSettingsDoesNotCountAsToggleEvenWithPoliteVerb() {
        assertNull(CloudActionIntentRouter.parseResponse(
                "Bluetooth Settings খুলে দাও",
                "{\"text\":\"Turning Bluetooth on\",\"actions\":["
                        + "{\"type\":\"SET_BLUETOOTH\",\"params\":{\"enabled\":true}}]}"));
    }

    @Test public void bluetoothSettingsRequestCannotToggleBluetooth() {
        assertNull(CloudActionIntentRouter.parseResponse(
                "Bluetooth Settings খোলো",
                "{\"text\":\"Turning Bluetooth on\",\"actions\":["
                        + "{\"type\":\"SET_BLUETOOTH\",\"params\":{\"enabled\":true}}]}"));
    }

    @Test public void rejectsUnsupportedSettingsDestination() {
        assertNull(CloudActionIntentRouter.parseResponse(
                "Display Settings খোলো",
                "{\"text\":\"Opening developer options\",\"actions\":["
                        + "{\"type\":\"OPEN_SETTINGS_PAGE\",\"params\":{\"page\":\"developer options\"}}]}"));
    }
}
