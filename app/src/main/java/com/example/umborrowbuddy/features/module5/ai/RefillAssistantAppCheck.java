package com.example.umborrowbuddy.features.module5.ai;

import android.content.Context;
import android.content.pm.ApplicationInfo;

import androidx.annotation.NonNull;

import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/**
 * Installs Firebase App Check once, before the assistant's first Firebase AI Logic request.
 *
 * <p>Kept inside Module 5 so the assistant needs no shared Application class. Debuggable
 * builds use the debug provider (its token must be registered in the Firebase console by
 * the Firebase owner); other builds use Play Integrity.</p>
 */
final class RefillAssistantAppCheck {

    private static boolean installed;

    private RefillAssistantAppCheck() {
    }

    static synchronized void ensureInstalled(@NonNull Context context) {
        if (installed) return;
        FirebaseAppCheck appCheck = FirebaseAppCheck.getInstance();
        boolean debuggable = (context.getApplicationInfo().flags
                & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        if (debuggable) {
            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance());
        } else {
            appCheck.installAppCheckProviderFactory(
                    PlayIntegrityAppCheckProviderFactory.getInstance());
        }
        installed = true;
    }
}
