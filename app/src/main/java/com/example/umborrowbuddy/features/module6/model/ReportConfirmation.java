package com.example.umborrowbuddy.features.module6.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.umborrowbuddy.shared.model.UserRole;

import java.util.HashMap;
import java.util.Map;

/**
 * "I'm seeing this too" on an open report: {@code report_confirmations/{reportId}_{uid}}.
 * The document ID makes it one per user per report; deleting it takes the confirmation back.
 * PROPOSED schema (Module 6), pending owner approval.
 */
public final class ReportConfirmation {
    public static final String COLLECTION = "report_confirmations";

    /** Why a user may or may not confirm a report; mirrors firestore.rules. */
    public enum Eligibility {
        ALLOWED,
        /** People don't confirm their own report. */
        OWN_REPORT,
        /** Staff and admins see the count but don't add to it. */
        NOT_A_REPORTER,
        /** Only OPEN and IN_PROGRESS reports take confirmations. */
        NOT_OPEN
    }

    private ReportConfirmation() {
    }

    @NonNull
    public static String documentId(@NonNull String reportId, @NonNull String uid) {
        return StationCheckIn.requireId(reportId, "reportId") + "_"
                + StationCheckIn.requireId(uid, "uid");
    }

    /** Exactly the fields firestore.rules accepts; {@code timestamp} is a server timestamp. */
    @NonNull
    public static Map<String, Object> toFirestoreMap(@NonNull String reportId,
                                                     @NonNull String stationId,
                                                     @NonNull String uid,
                                                     @NonNull Object timestamp) {
        Map<String, Object> data = new HashMap<>();
        data.put("reportId", StationCheckIn.requireId(reportId, "reportId"));
        data.put("stationId", StationCheckIn.requireId(stationId, "stationId"));
        data.put("uid", StationCheckIn.requireId(uid, "uid"));
        data.put("createdAt", timestamp);
        return data;
    }

    @NonNull
    public static Eligibility eligibility(@Nullable UserRole role, @NonNull CommunityReport report,
                                          @NonNull String uid) {
        if (!report.isOpen()) return Eligibility.NOT_OPEN;
        if (role != UserRole.REPORTER) return Eligibility.NOT_A_REPORTER;
        if (uid.equals(report.reporterUid)) return Eligibility.OWN_REPORT;
        return Eligibility.ALLOWED;
    }
}
