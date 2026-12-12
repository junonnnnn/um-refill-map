package com.example.umborrowbuddy.features.module5.ai;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RefillAssistantRetryPolicyTest {

    @Test
    public void retriesWhenGeminiIsOverloaded() {
        assertTrue(RefillAssistantRetryPolicy.isTemporary("ServerException",
                "Gemini Developer API is overloaded. Please try again later."));
        assertTrue(RefillAssistantRetryPolicy.isTemporary("ServerException", "HTTP 503"));
        assertTrue(RefillAssistantRetryPolicy.isTemporary("QuotaExceededException", null));
    }

    @Test
    public void doesNotRetryPermanentErrors() {
        assertFalse(RefillAssistantRetryPolicy.isTemporary("ServerException",
                "App Check token is invalid."));
        assertFalse(RefillAssistantRetryPolicy.isTemporary("InvalidAPIKeyException", null));
        assertFalse(RefillAssistantRetryPolicy.isTemporary(null, null));
    }

    @Test
    public void backsOffLongerEachRetry() {
        assertEquals(2, RefillAssistantRetryPolicy.maxRetries());
        assertEquals(1_000L, RefillAssistantRetryPolicy.delayMs(0));
        assertEquals(3_000L, RefillAssistantRetryPolicy.delayMs(1));
        assertEquals(3_000L, RefillAssistantRetryPolicy.delayMs(5));
    }
}
