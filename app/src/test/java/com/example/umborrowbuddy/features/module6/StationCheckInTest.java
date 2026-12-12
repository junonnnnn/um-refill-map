package com.example.umborrowbuddy.features.module6;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import com.example.umborrowbuddy.features.module6.model.CheckInStatus;
import com.example.umborrowbuddy.features.module6.model.StationCheckIn;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class StationCheckInTest {

    @Test
    public void documentId_isStationThenUser_soEachUserHasOnePerStation() {
        assertEquals("fsktm-001_uid123", StationCheckIn.documentId("fsktm-001", "uid123"));
        assertEquals("fsktm-001_uid123", StationCheckIn.documentId(" fsktm-001 ", " uid123 "));
        assertThrows(IllegalArgumentException.class, () -> StationCheckIn.documentId("", "uid123"));
        assertThrows(IllegalArgumentException.class, () -> StationCheckIn.documentId("fsktm-001", " "));
    }

    @Test
    public void toFirestoreMap_writesExactlyTheFieldsTheRulesAccept() {
        Object serverTime = new Object();
        Map<String, Object> map = StationCheckIn.toFirestoreMap("fsktm-001", "uid123",
                CheckInStatus.NOT_WORKING, serverTime);
        assertEquals(4, map.size());
        assertEquals("fsktm-001", map.get("stationId"));
        assertEquals("uid123", map.get("uid"));
        assertEquals("NOT_WORKING", map.get("status"));
        assertEquals(serverTime, map.get("updatedAt"));
    }

    @Test
    public void fromMap_readsStoredCheckIn() {
        Date at = new Date(1_800_000_000_000L);
        Map<String, Object> data = new HashMap<>();
        data.put("stationId", "fsktm-002");
        data.put("uid", "uid9");
        data.put("status", "SLOW");
        data.put("updatedAt", new Timestamp(at));
        StationCheckIn checkIn = StationCheckIn.fromMap(data);
        assertEquals("fsktm-002", checkIn.stationId);
        assertEquals("uid9", checkIn.uid);
        assertEquals(CheckInStatus.SLOW, checkIn.status);
        assertEquals(at, checkIn.updatedAt);
    }

    @Test
    public void fromMap_skipsMalformedRecords() {
        assertNull(StationCheckIn.fromMap(null));
        Map<String, Object> data = new HashMap<>();
        data.put("stationId", "fsktm-002");
        data.put("uid", "uid9");
        data.put("status", "BROKEN");
        assertNull(StationCheckIn.fromMap(data));
        data.put("status", "WORKING");
        data.put("uid", "");
        assertNull(StationCheckIn.fromMap(data));
    }

    @Test
    public void statusRoundTripsThroughItsStoredName() {
        for (CheckInStatus status : CheckInStatus.values()) {
            assertEquals(status, CheckInStatus.fromStored(status.stored()));
        }
        assertNull(CheckInStatus.fromStored("working"));
        assertNull(CheckInStatus.fromStored(3));
    }
}
