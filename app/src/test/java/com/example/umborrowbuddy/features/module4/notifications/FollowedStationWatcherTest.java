package com.example.umborrowbuddy.features.module4.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.TimelineEntry;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class FollowedStationWatcherTest {

    @Test
    public void firstSnapshotOnlySetsTheBaseline() {
        assertNull(FollowedStationWatcher.newEntryToAnnounce(null, 2, reportWithNotes("Logged", "Checking")));
    }

    @Test
    public void unchangedTimelineIsNotAnnounced() {
        assertNull(FollowedStationWatcher.newEntryToAnnounce(2, 2, reportWithNotes("Logged", "Checking")));
    }

    @Test
    public void newEntryIsAnnounced() {
        TimelineEntry entry = FollowedStationWatcher.newEntryToAnnounce(
                2, 3, reportWithNotes("Logged", "Checking", "Replaced valve"));
        assertEquals("Replaced valve", entry.getNote());
    }

    @Test
    public void firstStaffUpdateOnAReportWithoutTimelineIsAnnounced() {
        // Module 4 stores its synthesized "Report logged" entry plus the new one (0 -> 2).
        TimelineEntry entry = FollowedStationWatcher.newEntryToAnnounce(
                0, 2, reportWithNotes("Report logged", "Checking"));
        assertEquals("Checking", entry.getNote());
    }

    private static MaintenanceReport reportWithNotes(String... notes) {
        Map<String, Object> data = new HashMap<>();
        data.put("stationId", "fsktm-001");
        data.put("status", "IN_PROGRESS");
        Object[] timeline = new Object[notes.length];
        for (int i = 0; i < notes.length; i++) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("status", "IN_PROGRESS");
            entry.put("note", notes[i]);
            timeline[i] = entry;
        }
        data.put("timeline", Arrays.asList(timeline));
        return MaintenanceReport.fromMap("rep-1", data);
    }
}
