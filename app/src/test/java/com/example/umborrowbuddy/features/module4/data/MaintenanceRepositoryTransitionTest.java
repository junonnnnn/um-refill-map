package com.example.umborrowbuddy.features.module4.data;

import static org.junit.Assert.assertEquals;

import com.example.umborrowbuddy.features.module4.model.MaintenancePriority;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;
import com.example.umborrowbuddy.features.module4.model.TimelineEntry;

import org.junit.Test;

import java.util.Collections;
import java.util.Date;

public class MaintenanceRepositoryTransitionTest {

    @Test
    public void applyStatusUpdate_supportsMultipleInProgressNotesThenResolved() {
        MaintenanceReport initial = new MaintenanceReport(
                "rep-1",
                "fsktm-l1",
                "FSKTM Level 1",
                "Leaking",
                "Water pooling",
                MaintenancePriority.URGENT,
                MaintenanceStatus.OPEN,
                "uid-1",
                new Date(1000L),
                Collections.singletonList(new TimelineEntry(
                        MaintenanceStatus.OPEN, "Reported", null, null, new Date(1000L)))
        );

        MaintenanceReport progress1 = MaintenanceRepository.applyStatusUpdate(
                initial, MaintenanceStatus.IN_PROGRESS, "Shut off main valve", null, "staff@um.edu.my", new Date(2000L));
        assertEquals(MaintenanceStatus.IN_PROGRESS, progress1.getStatus());
        assertEquals(2, progress1.getTimeline().size());

        MaintenanceReport progress2 = MaintenanceRepository.applyStatusUpdate(
                progress1, MaintenanceStatus.IN_PROGRESS, "Waiting for replacement seal", null, "staff@um.edu.my", new Date(2500L));
        assertEquals(MaintenanceStatus.IN_PROGRESS, progress2.getStatus());
        assertEquals(3, progress2.getTimeline().size());
        assertEquals("Waiting for replacement seal", progress2.getTimeline().get(2).getNote());

        MaintenanceReport resolved = MaintenanceRepository.applyStatusUpdate(
                progress2, MaintenanceStatus.RESOLVED, "Replaced seal and tested", "content://photo/1", "staff@um.edu.my", new Date(3000L));
        assertEquals(MaintenanceStatus.RESOLVED, resolved.getStatus());
        assertEquals(4, resolved.getTimeline().size());
        assertEquals("content://photo/1", resolved.getTimeline().get(3).getPhotoUrl());
    }

    @Test(expected = IllegalStateException.class)
    public void applyStatusUpdate_throwsWhenAlreadyResolved() {
        MaintenanceReport resolved = new MaintenanceReport(
                "rep-2",
                "fsktm-l1",
                "FSKTM Level 1",
                "Dirty",
                "Cleaned",
                MaintenancePriority.LOW,
                MaintenanceStatus.RESOLVED,
                "uid-1",
                new Date(1000L),
                Collections.emptyList()
        );

        MaintenanceRepository.applyStatusUpdate(
                resolved, MaintenanceStatus.IN_PROGRESS, "Extra", null, "staff", new Date(2000L));
    }
}
