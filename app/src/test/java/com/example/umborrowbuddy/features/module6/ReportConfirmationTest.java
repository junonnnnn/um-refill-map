package com.example.umborrowbuddy.features.module6;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.umborrowbuddy.features.module6.model.CommunityReport;
import com.example.umborrowbuddy.features.module6.model.ReportConfirmation;
import com.example.umborrowbuddy.features.module6.model.ReportConfirmation.Eligibility;
import com.example.umborrowbuddy.shared.model.UserRole;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class ReportConfirmationTest {

    private static CommunityReport report(String status, String reporterUid) {
        return new CommunityReport("rep1", "fsktm-001", "Leaking", "Water pooling", status,
                reporterUid, null);
    }

    @Test
    public void documentId_isReportThenUser_soEachUserConfirmsOnce() {
        assertEquals("rep1_uid123", ReportConfirmation.documentId("rep1", "uid123"));
    }

    @Test
    public void toFirestoreMap_writesExactlyTheFieldsTheRulesAccept() {
        Object serverTime = new Object();
        Map<String, Object> map = ReportConfirmation.toFirestoreMap("rep1", "fsktm-001", "uid123", serverTime);
        assertEquals(4, map.size());
        assertEquals("rep1", map.get("reportId"));
        assertEquals("fsktm-001", map.get("stationId"));
        assertEquals("uid123", map.get("uid"));
        assertEquals(serverTime, map.get("createdAt"));
    }

    @Test
    public void eligibility_mirrorsTheRules() {
        assertEquals(Eligibility.ALLOWED,
                ReportConfirmation.eligibility(UserRole.REPORTER, report("OPEN", "other"), "me"));
        assertEquals(Eligibility.ALLOWED,
                ReportConfirmation.eligibility(UserRole.REPORTER, report("IN_PROGRESS", "other"), "me"));
        assertEquals(Eligibility.OWN_REPORT,
                ReportConfirmation.eligibility(UserRole.REPORTER, report("OPEN", "me"), "me"));
        assertEquals(Eligibility.NOT_A_REPORTER,
                ReportConfirmation.eligibility(UserRole.MAINTENANCE_STAFF, report("OPEN", "other"), "me"));
        assertEquals(Eligibility.NOT_A_REPORTER,
                ReportConfirmation.eligibility(UserRole.ADMIN, report("OPEN", "other"), "me"));
        assertEquals(Eligibility.NOT_A_REPORTER,
                ReportConfirmation.eligibility(null, report("OPEN", "other"), "me"));
        assertEquals(Eligibility.NOT_OPEN,
                ReportConfirmation.eligibility(UserRole.REPORTER, report("RESOLVED", "other"), "me"));
    }

    @Test
    public void communityReport_readsOpenReportsAndSkipsMalformedOnes() {
        Map<String, Object> data = new HashMap<>();
        data.put("stationId", "fsktm-001");
        data.put("description", " Water pooling ");
        data.put("status", "OPEN");
        data.put("category", "Leaking");
        data.put("reporterUid", "uid7");
        data.put("createdAt", new Timestamp(new Date(1_800_000_000_000L)));
        CommunityReport report = CommunityReport.fromMap("rep1", data);
        assertEquals("Water pooling", report.description);
        assertEquals("uid7", report.reporterUid);
        assertTrue(report.isOpen());

        data.put("status", "RESOLVED");
        assertFalse(CommunityReport.fromMap("rep1", data).isOpen());

        data.remove("description");
        assertNull(CommunityReport.fromMap("rep1", data));
        assertNull(CommunityReport.fromMap("rep1", null));
    }
}
