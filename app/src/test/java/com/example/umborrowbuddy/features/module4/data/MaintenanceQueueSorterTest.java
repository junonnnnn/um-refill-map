package com.example.umborrowbuddy.features.module4.data;

import static org.junit.Assert.assertEquals;

import com.example.umborrowbuddy.features.module4.data.MaintenanceQueueSorter.QueueFilter;
import com.example.umborrowbuddy.features.module4.model.MaintenancePriority;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

public class MaintenanceQueueSorterTest {

    @Test
    public void filterAndSort_ordersByPriorityThenOldestAgeFirst() {
        MaintenanceReport mediumOld = report("r1", MaintenancePriority.MEDIUM, MaintenanceStatus.OPEN, 1000L);
        MaintenanceReport urgentNew = report("r2", MaintenancePriority.URGENT, MaintenanceStatus.OPEN, 5000L);
        MaintenanceReport urgentOld = report("r3", MaintenancePriority.URGENT, MaintenanceStatus.IN_PROGRESS, 2000L);
        MaintenanceReport resolvedUrgent = report("r4", MaintenancePriority.URGENT, MaintenanceStatus.RESOLVED, 500L);

        List<MaintenanceReport> sorted = MaintenanceQueueSorter.filterAndSort(
                Arrays.asList(mediumOld, urgentNew, urgentOld, resolvedUrgent),
                QueueFilter.ALL_OPEN
        );

        assertEquals(3, sorted.size());
        assertEquals("r3", sorted.get(0).getId());
        assertEquals("r2", sorted.get(1).getId());
        assertEquals("r1", sorted.get(2).getId());
    }

    @Test
    public void filterAndSort_filtersResolvedSeparately() {
        MaintenanceReport openReport = report("r1", MaintenancePriority.HIGH, MaintenanceStatus.OPEN, 1000L);
        MaintenanceReport resolvedReport = report("r2", MaintenancePriority.LOW, MaintenanceStatus.RESOLVED, 2000L);

        List<MaintenanceReport> resolved = MaintenanceQueueSorter.filterAndSort(
                Arrays.asList(openReport, resolvedReport),
                QueueFilter.RESOLVED
        );

        assertEquals(1, resolved.size());
        assertEquals("r2", resolved.get(0).getId());
    }

    private static MaintenanceReport report(
            String id,
            MaintenancePriority priority,
            MaintenanceStatus status,
            long createdAtMs) {
        return new MaintenanceReport(
                id,
                "station-1",
                "Station 1",
                "Leaking",
                "Test issue",
                priority,
                status,
                "uid-1",
                new Date(createdAtMs),
                Collections.emptyList()
        );
    }
}
