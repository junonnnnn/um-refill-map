package com.example.umborrowbuddy;

import android.app.Application;

import com.example.umborrowbuddy.features.module5.ui.RefillAssistantFloatingButton;

/** App-wide setup. Registered in AndroidManifest.xml as the application class. */
public final class RefillMapApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Module 5: floating chatbot button on signed-in screens.
        RefillAssistantFloatingButton.install(this);
    }
}
