package com.example.umborrowbuddy.features.module4;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.umborrowbuddy.features.module4.data.MaintenanceRepository;
import com.example.umborrowbuddy.features.module4.model.MaintenancePriority;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;

import org.junit.Test;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class MaintenanceReportTest {

    @Test
    public void fromString_handlesDefaultsAndReceivedAlias() {
        assertEquals(MaintenancePriority.URGENT, MaintenancePriority.fromString("urgent"));
        assertEquals(MaintenancePriority.MEDIUM, MaintenancePriority.fromString("unknown"));
        assertEquals(MaintenanceStatus.OPEN, MaintenanceStatus.fromString("RECEIVED"));
        assertEquals(MaintenanceStatus.IN_PROGRESS, MaintenanceStatus.OPEN.nextStaffStatus());
        assertEquals(MaintenanceStatus.RESOLVED, MaintenanceStatus.IN_PROGRESS.nextStaffStatus());
        assertNull(MaintenanceStatus.RESOLVED.nextStaffStatus());
    }

    @Test
    public void fromMap_readsHasPhotoOnlyWhenItIsTrue() {
        Map<String, Object> data = new HashMap<>();
        data.put("stationId", "fsktm-001");
        data.put("status", "OPEN");
        assertFalse(MaintenanceReport.fromMap("no-photo", data).hasPhoto());

        data.put("hasPhoto", "true");
        assertFalse(MaintenanceReport.fromMap("string-flag", data).hasPhoto());

        data.put("hasPhoto", true);
        assertTrue(MaintenanceReport.fromMap("with-photo", data).hasPhoto());
    }

    @Test
    public void staffUpdatesKeepTheReporterPhoto() {
        Map<String, Object> data = new HashMap<>();
        data.put("stationId", "fsktm-001");
        data.put("status", "OPEN");
        data.put("hasPhoto", true);
        MaintenanceReport report = MaintenanceReport.fromMap("rep-photo", data);

        MaintenanceReport updated = MaintenanceRepository.applyStatusUpdate(
                report, MaintenanceStatus.IN_PROGRESS, "Checking", null, "Staff", new Date(2_000L));

        assertTrue(updated.hasPhoto());
    }

    @Test
    public void fromMap_parsesFieldsAndBuildsFallbackTimeline() {
        Map<String, Object> data = new HashMap<>();
        data.put("stationId", "fsktm-l1");
        data.put("stationName", "FSKTM Level 1");
        data.put("category", "Leaking");
        data.put("description", "Water pooling on floor");
        data.put("priority", "URGENT");
        data.put("status", "IN_PROGRESS");
        data.put("createdAt", new Date(10_000L));

        MaintenanceReport report = MaintenanceReport.fromMap("rep-1", data);

        assertEquals("rep-1", report.getId());
        assertEquals("FSKTM Level 1", report.getStationName());
        assertEquals(MaintenancePriority.URGENT, report.getPriority());
        assertEquals(MaintenanceStatus.IN_PROGRESS, report.getStatus());
        assertEquals(1, report.getTimeline().size());
    }
}
