package com.example.umborrowbuddy.features.module3.model;

import com.example.umborrowbuddy.features.module4.model.MaintenancePriority;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

public class IssueReportDraftTest {
    private static final Object NOW = new Object();

    @Test
    public void writesTheApprovedReportFieldsWithOpenStatus() {
        IssueReportDraft draft = IssueReportDraft.create(" fsktm-001 ", "FSKTM Block A",
                IssueCategory.LEAK, "  Water pooling under the tap  ", "uid-123");

        Map<String, Object> data = draft.toFirestoreMap(NOW);

        assertEquals("fsktm-001", data.get("stationId"));
        assertEquals("FSKTM Block A", data.get("stationName"));
        assertEquals("Leaking", data.get("category"));
        assertEquals("Water pooling under the tap", data.get("description"));
        assertEquals("OPEN", data.get("status"));
        assertEquals("uid-123", data.get("reporterUid"));
        assertSame(NOW, data.get("createdAt"));
        assertSame(NOW, data.get("updatedAt"));
    }

    @Test
    public void marksReportsWithAPhotoAndLeavesOthersUnchanged() {
        IssueReportDraft draft = IssueReportDraft.create("fsktm-001", "A", IssueCategory.LEAK,
                "Leaking", "uid-1");

        Map<String, Object> withPhoto = draft.toFirestoreMap(NOW, true);
        assertEquals(9, withPhoto.size());
        assertEquals(Boolean.TRUE, withPhoto.get("hasPhoto"));

        Map<String, Object> withoutPhoto = draft.toFirestoreMap(NOW, false);
        assertEquals(draft.toFirestoreMap(NOW), withoutPhoto);
        assertFalse(withoutPhoto.containsKey("hasPhoto"));
    }

    @Test
    public void storesNoEmailOrOtherPersonalProfileFields() {
        Map<String, Object> data = IssueReportDraft.create("fsktm-001", "A", IssueCategory.OTHER,
                "Broken", "uid-1").toFirestoreMap(NOW);
        assertEquals(8, data.size());
        assertFalse(data.containsKey("userEmail"));
        assertFalse(data.containsKey("email"));
        assertFalse(data.containsKey("displayName"));
    }

    @Test
    public void rejectsInvalidStationCategoryDescriptionAndReporter() {
        assertThrows(IllegalArgumentException.class, () -> IssueReportDraft.create(
                "bad/id", "A", IssueCategory.LEAK, "x", "uid"));
        assertThrows(IllegalArgumentException.class, () -> IssueReportDraft.create(
                "fsktm-001", "A", null, "x", "uid"));
        assertThrows(IllegalArgumentException.class, () -> IssueReportDraft.create(
                "fsktm-001", "A", IssueCategory.LEAK, "   ", "uid"));
        assertThrows(IllegalArgumentException.class, () -> IssueReportDraft.create(
                "fsktm-001", "A", IssueCategory.LEAK, "x", " "));
        assertThrows(IllegalArgumentException.class, () -> IssueReportDraft.create(
                "fsktm-001", "A", IssueCategory.LEAK, "x", null));
    }

    @Test
    public void limitsDescriptionLengthAfterTrimming() {
        String max = "a".repeat(IssueReportDraft.MAX_DESCRIPTION_LENGTH);
        assertNull(IssueReportDraft.checkDescription("  " + max + "  "));
        assertEquals(IssueReportDraft.DescriptionProblem.TOO_LONG,
                IssueReportDraft.checkDescription(max + "a"));
        assertEquals(IssueReportDraft.DescriptionProblem.MISSING, IssueReportDraft.checkDescription(null));
        assertEquals(IssueReportDraft.DescriptionProblem.MISSING, IssueReportDraft.checkDescription(" \n "));
    }

    @Test
    public void fallsBackToStationIdWhenNameIsMissingOrBlank() {
        assertEquals("fsktm-003", IssueReportDraft.stationNameOrId(null, "fsktm-003"));
        assertEquals("fsktm-003", IssueReportDraft.stationNameOrId("  ", "fsktm-003"));
        assertEquals("fsktm-003", IssueReportDraft.stationNameOrId(42L, "fsktm-003"));
        assertEquals("Library", IssueReportDraft.stationNameOrId(" Library ", "fsktm-003"));
        assertEquals("fsktm-003", IssueReportDraft.create("fsktm-003", null, IssueCategory.OTHER,
                "x", "uid").getStationName());
    }

    @Test
    public void module4ReadsTheWrittenReportAsAReceivedReport() {
        Map<String, Object> data = IssueReportDraft.create("fsktm-002", "FSKTM Level 2",
                IssueCategory.NO_WATER, "Tap is dry", "uid-9").toFirestoreMap(new Timestamp(1234, 0));

        MaintenanceReport report = MaintenanceReport.fromMap("report-1", data);

        assertEquals("fsktm-002", report.getStationId());
        assertEquals("FSKTM Level 2", report.getStationName());
        assertEquals("No water", report.getCategory());
        assertEquals("Tap is dry", report.getDescription());
        assertEquals(MaintenanceStatus.OPEN, report.getStatus());
        assertEquals(MaintenancePriority.MEDIUM, report.getPriority());
        assertEquals("uid-9", report.getReporterUid());
        assertEquals(1234000L, report.getCreatedAt().getTime());
    }
}
