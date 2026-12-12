package com.example.umborrowbuddy.features.module5.ai;

import androidx.annotation.Nullable;

import java.util.Locale;

/** Decides when a failed Gemini request is worth retrying, and how long to wait. */
final class RefillAssistantRetryPolicy {

    /** Waits before each retry on the same model, in milliseconds. */
    private static final long[] BACKOFF_MS = {1_000L, 3_000L};

    private RefillAssistantRetryPolicy() {
    }

    static int maxRetries() {
        return BACKOFF_MS.length;
    }

    /** Delay before retry number {@code attempt} (0-based). */
    static long delayMs(int attempt) {
        return BACKOFF_MS[Math.max(0, Math.min(attempt, BACKOFF_MS.length - 1))];
    }

    /**
     * True for temporary capacity problems (overloaded, 503/429, rate limits), which may succeed
     * on retry or on a lighter model. Other errors, such as App Check or bad requests, are not
     * retried.
     */
    static boolean isTemporary(@Nullable String exceptionName, @Nullable String message) {
        if ("QuotaExceededException".equals(exceptionName)) return true;
        String text = message == null ? "" : message.toLowerCase(Locale.ROOT);
        return text.contains("overloaded") || text.contains("503")
                || text.contains("unavailable") || text.contains("429")
                || text.contains("resource_exhausted") || text.contains("rate limit")
                || text.contains("try again later");
    }
}
