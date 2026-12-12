package com.example.umborrowbuddy.features.module5.ai;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.type.RequestOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * Gemini-backed multi-turn assistant.
 *
 * <p>When Gemini is temporarily overloaded it retries with backoff, then tries a lighter
 * backup model once. The conversation history is kept here, in memory only, so either model
 * continues the same conversation.</p>
 */
final class FirebaseRefillAssistant implements RefillAssistantClient {

    static final String PRIMARY_MODEL = "gemini-3.5-flash-lite";
    static final String BACKUP_MODEL = "gemini-4-hydrogen";
    private static final String LOG_TAG = "M5Assistant";

    private final GenerativeModelFutures primary;
    private final GenerativeModelFutures backup;
    private final Executor callbackExecutor;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Content> history = new ArrayList<>();

    FirebaseRefillAssistant(@NonNull Context context, @NonNull Executor callbackExecutor) {
        RefillAssistantAppCheck.ensureInstalled(context);
        this.callbackExecutor = Objects.requireNonNull(callbackExecutor, "callbackExecutor");
        primary = model(PRIMARY_MODEL);
        backup = model(BACKUP_MODEL);
    }

    @NonNull
    private static GenerativeModelFutures model(@NonNull String name) {
        Content systemInstruction = new Content.Builder()
                .addText(RefillAssistantPromptBuilder.systemInstruction())
                .build();
        GenerativeModel model = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                .generativeModel(name, null, null, null,
                        null, systemInstruction, new RequestOptions());
        return GenerativeModelFutures.from(model);
    }

    @Override
    public void sendMessage(@NonNull String stationContext, @NonNull String userMessage,
                     @NonNull Callback callback) {
        Content prompt = new Content.Builder()
                .setRole("user")
                .addText(RefillAssistantPromptBuilder.buildTurn(stationContext, userMessage))
                .build();
        attempt(prompt, primary, PRIMARY_MODEL, 0, callback);
    }

    private void attempt(@NonNull Content prompt, @NonNull GenerativeModelFutures model,
                         @NonNull String modelName, int retry, @NonNull Callback callback) {
        // A fresh chat seeded with the saved history, so a failed turn never pollutes it.
        Futures.addCallback(model.startChat(new ArrayList<>(history)).sendMessage(prompt),
                new FutureCallback<GenerateContentResponse>() {
            @Override
            public void onSuccess(GenerateContentResponse result) {
                String text = result.getText();
                if (text == null || text.trim().isEmpty()) {
                    Log.w(LOG_TAG, "Gemini returned an empty reply from " + modelName);
                    callback.onFailure(false);
                    return;
                }
                String reply = text.trim();
                history.add(prompt);
                history.add(new Content.Builder().setRole("model").addText(reply).build());
                callback.onReply(reply);
            }

            @Override
            public void onFailure(@NonNull Throwable error) {
                String name = error.getClass().getSimpleName();
                // Error type and message only; never log prompts, tokens or user details.
                Log.w(LOG_TAG, "Gemini request failed on " + modelName + ": " + name
                        + ": " + error.getMessage());
                if (!RefillAssistantRetryPolicy.isTemporary(name, error.getMessage())) {
                    callback.onFailure(false);
                } else if (retry < RefillAssistantRetryPolicy.maxRetries()
                        && !"QuotaExceededException".equals(name)) {
                    // A per-minute quota will not clear in seconds, so only retry overloads.
                    handler.postDelayed(() -> attempt(prompt, model, modelName, retry + 1,
                            callback), RefillAssistantRetryPolicy.delayMs(retry));
                } else if (model == primary) {
                    Log.i(LOG_TAG, "Primary model busy; trying backup " + BACKUP_MODEL);
                    attempt(prompt, backup, BACKUP_MODEL, RefillAssistantRetryPolicy.maxRetries(),
                            callback);
                } else {
                    callback.onFailure(true);
                }
            }
        }, callbackExecutor);
    }
}
