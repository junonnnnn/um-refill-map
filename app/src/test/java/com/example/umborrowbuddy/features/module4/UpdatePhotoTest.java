package com.example.umborrowbuddy.features.module4;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.umborrowbuddy.features.module4.data.MaintenanceRepository;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;
import com.example.umborrowbuddy.features.module4.model.TimelineEntry;
import com.example.umborrowbuddy.features.module4.model.UpdatePhoto;

import org.junit.Test;

import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class UpdatePhotoTest {

    @Test
    public void toFirestoreMap_matchesTheFieldsFirestoreRulesExpect() {
        Object image = new byte[] {1, 2, 3};
        Object now = new Object();
        Map<String, Object> data = UpdatePhoto.toFirestoreMap(image, "rep-1", "staff-uid", now);

        assertEquals(5, data.size());
        assertEquals(image, data.get("image"));
        assertEquals("image/jpeg", data.get("contentType"));
        assertEquals("rep-1", data.get("reportId"));
        assertEquals("staff-uid", data.get("uploaderUid"));
        assertEquals(now, data.get("createdAt"));
    }

    @Test
    public void applyStatusUpdate_recordsTheStoredPhotoId() {
        MaintenanceReport report = MaintenanceReport.fromMap("rep-1", baseReport());

        MaintenanceReport updated = MaintenanceRepository.applyStatusUpdate(
                report, MaintenanceStatus.IN_PROGRESS, "Replaced filter", null, "photo123",
                "staff@um.edu.my", new Date(2_000L));

        TimelineEntry latest = updated.getTimeline().get(updated.getTimeline().size() - 1);
        assertTrue(latest.hasStoredPhoto());
        assertEquals("photo123", latest.getPhotoId());
        assertEquals("", latest.getPhotoUrl());
    }

    @Test
    public void fromMap_readsPhotoIdFromTimelineEntries() {
        Map<String, Object> withPhoto = new HashMap<>();
        withPhoto.put("status", "IN_PROGRESS");
        withPhoto.put("note", "Checked");
        withPhoto.put("photoUrl", "");
        withPhoto.put("photoId", "photo123");
        withPhoto.put("updatedBy", "Staff");

        Map<String, Object> legacy = new HashMap<>();
        legacy.put("status", "IN_PROGRESS");
        legacy.put("note", "Older update");
        legacy.put("photoUrl", "content://media/1");
        legacy.put("updatedBy", "Staff");

        Map<String, Object> data = baseReport();
        data.put("status", "IN_PROGRESS");
        data.put("timeline", Arrays.asList(legacy, withPhoto));
        MaintenanceReport report = MaintenanceReport.fromMap("rep-1", data);

        assertFalse(report.getTimeline().get(0).hasStoredPhoto());
        assertEquals("content://media/1", report.getTimeline().get(0).getPhotoUrl());
        assertEquals("photo123", report.getTimeline().get(1).getPhotoId());
    }

    private static Map<String, Object> baseReport() {
        Map<String, Object> data = new HashMap<>();
        data.put("stationId", "fsktm-001");
        data.put("status", "OPEN");
        return data;
    }
}
