package com.example.umborrowbuddy.features.module3.model;

import androidx.annotation.NonNull;

import java.util.HashMap;
import java.util.Map;

/**
 * The optional photo attached to a new issue report.
 *
 * <p>PROPOSED (2026-12-07) storage, because the project's Spark plan has no Cloud Storage:
 * the compressed JPEG is stored in Firestore at {@code maintenance_report_photos/{reportId}},
 * using the same ID as its report, and the report gets {@code hasPhoto: true}. Keeping the
 * bytes out of {@code maintenance_reports} keeps the Module 2 and Module 4 report lists small.
 * Both documents are written in one batch, and {@code firestore.rules} checks them together.</p>
 */
public final class ReportPhoto {
    public static final String COLLECTION = "maintenance_report_photos";
    public static final String CONTENT_TYPE_JPEG = "image/jpeg";

    /** Upper bound enforced by firestore.rules; Firestore documents are limited to 1 MiB. */
    public static final int MAX_BYTES = 700 * 1024;

    /** Longest edge of the stored photo, in pixels. */
    public static final int MAX_SIDE_PX = 1600;

    private ReportPhoto() { }

    /**
     * Firestore data for the photo document. {@code image} is normally a Firestore
     * {@code Blob} and {@code timestampValue} {@code FieldValue.serverTimestamp()}; both are
     * parameters so tests need no Firebase runtime.
     */
    @NonNull
    public static Map<String, Object> toFirestoreMap(@NonNull Object image, @NonNull String reporterUid,
                                                     @NonNull Object timestampValue) {
        Map<String, Object> data = new HashMap<>();
        data.put("image", image);
        data.put("contentType", CONTENT_TYPE_JPEG);
        data.put("reporterUid", reporterUid);
        data.put("createdAt", timestampValue);
        return data;
    }

    /**
     * BitmapFactory {@code inSampleSize}: the largest power of two that still decodes the
     * image with its longest side at least {@code maxSide}, so it can then be scaled down
     * smoothly without loading the full-resolution bitmap into memory.
     */
    public static int sampleSizeFor(int width, int height, int maxSide) {
        int longest = Math.max(width, height);
        int sample = 1;
        while (longest / (sample * 2) >= maxSide) {
            sample *= 2;
        }
        return sample;
    }

    /** Size that fits within {@code maxSide} on both edges, keeping the aspect ratio. */
    @NonNull
    public static int[] fitWithin(int width, int height, int maxSide) {
        int longest = Math.max(width, height);
        if (longest <= maxSide) {
            return new int[] {width, height};
        }
        double scale = (double) maxSide / longest;
        return new int[] {
                Math.max(1, (int) Math.round(width * scale)),
                Math.max(1, (int) Math.round(height * scale))
        };
    }
}
