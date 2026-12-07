package com.example.umborrowbuddy.features.module3.model;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class ReportPhotoTest {
    private static final Object NOW = new Object();

    @Test
    public void writesExactlyTheFieldsTheRulesAllow() {
        Object image = new Object();
        Map<String, Object> data = ReportPhoto.toFirestoreMap(image, "uid-1", NOW);

        assertEquals(4, data.size());
        assertSame(image, data.get("image"));
        assertEquals("image/jpeg", data.get("contentType"));
        assertEquals("uid-1", data.get("reporterUid"));
        assertSame(NOW, data.get("createdAt"));
    }

    @Test
    public void sizeLimitLeavesRoomUnderTheFirestoreDocumentLimit() {
        // firestore.rules caps image bytes at 716800; Firestore documents max out at 1 MiB.
        assertEquals(716_800, ReportPhoto.MAX_BYTES);
        assertTrue(ReportPhoto.MAX_BYTES < 1024 * 1024);
    }

    @Test
    public void sampleSizeKeepsDecodedImageAtLeastTheTargetSize() {
        assertEquals(1, ReportPhoto.sampleSizeFor(1600, 1200, 1600));
        assertEquals(1, ReportPhoto.sampleSizeFor(3199, 2000, 1600));
        assertEquals(2, ReportPhoto.sampleSizeFor(3200, 2400, 1600));
        assertEquals(2, ReportPhoto.sampleSizeFor(3000, 4000, 1600));
        assertEquals(4, ReportPhoto.sampleSizeFor(8000, 6000, 1600));
        assertEquals(1, ReportPhoto.sampleSizeFor(640, 480, 1600));
    }

    @Test
    public void fitWithinKeepsAspectRatioAndNeverUpscales() {
        assertArrayEquals(new int[] {1600, 1200}, ReportPhoto.fitWithin(4000, 3000, 1600));
        assertArrayEquals(new int[] {1200, 1600}, ReportPhoto.fitWithin(3000, 4000, 1600));
        assertArrayEquals(new int[] {640, 480}, ReportPhoto.fitWithin(640, 480, 1600));
        assertArrayEquals(new int[] {1600, 1}, ReportPhoto.fitWithin(10000, 2, 1600));
    }
}
