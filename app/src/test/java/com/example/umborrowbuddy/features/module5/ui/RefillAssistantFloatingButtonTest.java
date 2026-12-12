package com.example.umborrowbuddy.features.module5.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RefillAssistantFloatingButtonTest {

    @Test
    public void showsOnSignedInAppScreens() {
        assertTrue(RefillAssistantFloatingButton.isEligibleScreen(
                "com.example.umborrowbuddy.MainActivity"));
        assertTrue(RefillAssistantFloatingButton.isEligibleScreen(
                "com.example.umborrowbuddy.features.module1.auth.StaffDashboardActivity"));
        assertTrue(RefillAssistantFloatingButton.isEligibleScreen(
                "com.example.umborrowbuddy.features.module3.IssueReportActivity"));
        // Module 2's demo map; the button still only appears when signed in.
        assertTrue(RefillAssistantFloatingButton.isEligibleScreen(
                "com.example.umborrowbuddy.features.module2.StationDirectoryActivity"));
    }

    @Test
    public void hidesOnSignInScreens() {
        assertFalse(RefillAssistantFloatingButton.isEligibleScreen(
                "com.example.umborrowbuddy.features.module1.auth.LoginActivity"));
        assertFalse(RefillAssistantFloatingButton.isEligibleScreen(
                "com.example.umborrowbuddy.features.module1.auth.RegisterActivity"));
        assertFalse(RefillAssistantFloatingButton.isEligibleScreen(
                "com.example.umborrowbuddy.features.module1.auth.VerifyEmailActivity"));
        assertFalse(RefillAssistantFloatingButton.isEligibleScreen(
                "com.example.umborrowbuddy.features.module1.auth.ResetPasswordActivity"));
    }

    @Test
    public void sitsInTheCornerAboveTheNavigationBar() {
        // margin 42, nav bar 63, no "My location" button on screen.
        assertEquals(105, RefillAssistantFloatingButton.bottomMarginPx(42, 63, 2400, -1, 21));
    }

    @Test
    public void sitsJustAboveTheMyLocationButtonWhenShown() {
        // "My location" top at 2222 in a 2400 px screen: 178 px below its top, plus a 21 px gap.
        assertEquals(199, RefillAssistantFloatingButton.bottomMarginPx(42, 63, 2400, 2222, 21));
    }

    @Test
    public void neverDropsBelowTheCornerForALowAnchor() {
        assertEquals(105, RefillAssistantFloatingButton.bottomMarginPx(42, 63, 2400, 2390, 5));
        assertEquals(105, RefillAssistantFloatingButton.bottomMarginPx(42, 63, 2400, 2400, 21));
    }

    @Test
    public void ignoresScreensFromOtherLibraries() {
        assertFalse(RefillAssistantFloatingButton.isEligibleScreen(
                "com.google.android.gms.auth.api.signin.internal.SignInHubActivity"));
    }
}
