package com.example.umborrowbuddy.features.module6;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.umborrowbuddy.features.module6.model.CheckInStatus;
import com.example.umborrowbuddy.features.module6.model.CheckInSummary;
import com.example.umborrowbuddy.features.module6.model.StationCheckIn;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class CheckInSummaryTest {

    private static final Date NOW = new Date(1_800_000_000_000L);

    private static StationCheckIn at(String uid, CheckInStatus status, long ageMs) {
        return new StationCheckIn("fsktm-001", uid, status, new Date(NOW.getTime() - ageMs));
    }

    @Test
    public void countsOnlyTheLast24Hours() {
        List<StationCheckIn> checkIns = Arrays.asList(
                at("a", CheckInStatus.WORKING, TimeUnit.MINUTES.toMillis(5)),
                at("b", CheckInStatus.WORKING, TimeUnit.HOURS.toMillis(23)),
                at("c", CheckInStatus.SLOW, TimeUnit.HOURS.toMillis(2)),
                at("d", CheckInStatus.NOT_WORKING, TimeUnit.HOURS.toMillis(25)));
        CheckInSummary summary = CheckInSummary.of(checkIns, NOW);
        assertEquals(2, summary.count(CheckInStatus.WORKING));
        assertEquals(1, summary.count(CheckInStatus.SLOW));
        assertEquals(0, summary.count(CheckInStatus.NOT_WORKING));
        assertEquals(0, summary.count(CheckInStatus.DIRTY));
        assertEquals(3, summary.total());
    }

    @Test
    public void skipsPendingAndFarFutureTimestamps() {
        List<StationCheckIn> checkIns = Arrays.asList(
                new StationCheckIn("fsktm-001", "a", CheckInStatus.DIRTY, null),
                at("b", CheckInStatus.DIRTY, -TimeUnit.HOURS.toMillis(1)),
                at("c", CheckInStatus.DIRTY, -TimeUnit.SECONDS.toMillis(30)));
        CheckInSummary summary = CheckInSummary.of(checkIns, NOW);
        assertEquals(1, summary.total());
    }

    @Test
    public void emptyWhenNobodyCheckedIn() {
        assertTrue(CheckInSummary.of(Collections.emptyList(), NOW).isEmpty());
    }

    @Test
    public void findsTheUsersOwnCheckIn() {
        List<StationCheckIn> checkIns = Arrays.asList(
                at("a", CheckInStatus.WORKING, 0), at("me", CheckInStatus.SLOW, 0));
        assertEquals(CheckInStatus.SLOW, CheckInSummary.mine(checkIns, "me").status);
        assertNull(CheckInSummary.mine(checkIns, "someone-else"));
    }
}
