package com.example.umborrowbuddy.features.module4.data;

import androidx.annotation.NonNull;

import com.example.umborrowbuddy.features.module4.model.MaintenancePriority;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
public final class MaintenanceQueueSorter {

    public enum QueueFilter {
        ALL_OPEN,
        URGENT_ONLY,
        OPEN,
        IN_PROGRESS,
        RESOLVED
    }

    private static final Comparator<MaintenanceReport> PRIORITY_THEN_AGE = (left, right) -> {
        int priorityCompare = Integer.compare(left.getPriority().getRank(), right.getPriority().getRank());
        if (priorityCompare != 0) {
            return priorityCompare;
        }
        Date leftDate = left.getCreatedAt();
        Date rightDate = right.getCreatedAt();
        if (leftDate == null && rightDate == null) {
            return left.getId().compareTo(right.getId());
        }
        if (leftDate == null) {
            return 1;
        }
        if (rightDate == null) {
            return -1;
        }
        int ageCompare = leftDate.compareTo(rightDate);
        if (ageCompare != 0) {
            return ageCompare;
        }
        return left.getId().compareTo(right.getId());
    };

    private MaintenanceQueueSorter() { }

    @NonNull
    public static List<MaintenanceReport> filterAndSort(
            @NonNull List<MaintenanceReport> reports,
            @NonNull QueueFilter filter) {
        List<MaintenanceReport> filtered = new ArrayList<>();
        for (MaintenanceReport report : reports) {
            if (matchesFilter(report, filter)) {
                filtered.add(report);
            }
        }
        Collections.sort(filtered, PRIORITY_THEN_AGE);
        return filtered;
    }

    private static boolean matchesFilter(
            @NonNull MaintenanceReport report,
            @NonNull QueueFilter filter) {
        MaintenanceStatus status = report.getStatus();
        switch (filter) {
            case URGENT_ONLY:
                return status.isQueueOpen() && report.getPriority() == MaintenancePriority.URGENT;
            case OPEN:
                return status == MaintenanceStatus.OPEN;
            case IN_PROGRESS:
                return status == MaintenanceStatus.IN_PROGRESS;
            case RESOLVED:
                return status == MaintenanceStatus.RESOLVED;
            default:
                return status.isQueueOpen();
        }
    }
}
