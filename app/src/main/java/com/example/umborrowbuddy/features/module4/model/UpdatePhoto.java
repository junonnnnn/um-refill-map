package com.example.umborrowbuddy.features.module4.model;

import androidx.annotation.NonNull;

import com.example.umborrowbuddy.features.module3.model.ReportPhoto;

import java.util.HashMap;
import java.util.Map;

public final class UpdatePhoto {
    public static final String COLLECTION = "maintenance_update_photos";

    private UpdatePhoto() { }
    
    @NonNull
    public static Map<String, Object> toFirestoreMap(@NonNull Object image, @NonNull String reportId,
                                                     @NonNull String uploaderUid,
                                                     @NonNull Object timestampValue) {
        Map<String, Object> data = new HashMap<>();
        data.put("image", image);
        data.put("contentType", ReportPhoto.CONTENT_TYPE_JPEG);
        data.put("reportId", reportId);
        data.put("uploaderUid", uploaderUid);
        data.put("createdAt", timestampValue);
        return data;
    }
}
