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
    public void sitsInTheCornerExceptAboveTheMapsLocationButton() {
        assertEquals(0, RefillAssistantFloatingButton.bottomClearanceDp(
                "com.example.umborrowbuddy.features.module1.auth.StaffDashboardActivity"));
        assertEquals(0, RefillAssistantFloatingButton.bottomClearanceDp(
                "com.example.umborrowbuddy.features.module3.IssueReportActivity"));
        assertEquals(88, RefillAssistantFloatingButton.bottomClearanceDp(
                "com.example.umborrowbuddy.MainActivity"));
        assertEquals(88, RefillAssistantFloatingButton.bottomClearanceDp(
                "com.example.umborrowbuddy.features.module2.StationDirectoryActivity"));
    }

    @Test
    public void ignoresScreensFromOtherLibraries() {
        assertFalse(RefillAssistantFloatingButton.isEligibleScreen(
                "com.google.android.gms.auth.api.signin.internal.SignInHubActivity"));
    }
}
