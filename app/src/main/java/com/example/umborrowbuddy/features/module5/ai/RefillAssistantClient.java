package com.example.umborrowbuddy.features.module5.ai;

import android.content.Context;

import androidx.annotation.NonNull;

import java.util.concurrent.Executor;

/** A multi-turn Gemini chat used by the assistant sheet. History stays in memory only. */
public interface RefillAssistantClient {

    interface Callback {
        void onReply(@NonNull String text);
        /** @param busy true when the AI service was overloaded, false for other failures. */
        void onFailure(boolean busy);
    }

    void sendMessage(@NonNull String stationContext, @NonNull String userMessage,
                     @NonNull Callback callback);

    /** Uses Firebase AI Logic, which keeps the Gemini key on Google's servers, not in the app. */
    @NonNull
    static RefillAssistantClient create(@NonNull Context context,
                                        @NonNull Executor callbackExecutor) {
        return new FirebaseRefillAssistant(context, callbackExecutor);
    }
}
