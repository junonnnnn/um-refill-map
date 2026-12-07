package com.example.umborrowbuddy.features.module5.data;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RefillAssistantStationRecordsTest {

    private static Map<String, Object> station(String name, String status) {
        Map<String, Object> data = new HashMap<>();
        data.put("name", name);
        data.put("building", "FSKTM Block A");
        data.put("floor", "Ground");
        data.put("landmark", "Beside the lift");
        data.put("status", status);
        return data;
    }

    @Test
    public void formatsRequiredAndOptionalFieldsOfValidStations() {
        Map<String, Object> data = station(" Lobby tap ", "AVAILABLE");
        data.put("faculty", "FSKTM");
        data.put("waterTypes", Arrays.asList("COLD", "BOGUS", "HOT", "COLD"));

        String context = RefillAssistantStationRecords.formatContext(
                Collections.singletonList(new RefillAssistantStationRecords.Record("fsktm-001", data)));

        assertEquals("Station ID: fsktm-001; name: Lobby tap; building: FSKTM Block A; "
                + "floor: Ground; landmark: Beside the lift; status: working; "
                + "faculty: FSKTM; water types: COLD, HOT", context);
    }

    @Test
    public void skipsMalformedRecordsInsteadOfGuessing() {
        Map<String, Object> missingLandmark = station("A", "AVAILABLE");
        missingLandmark.remove("landmark");
        List<RefillAssistantStationRecords.Record> records = Arrays.asList(
                new RefillAssistantStationRecords.Record("a", missingLandmark),
                new RefillAssistantStationRecords.Record("b", station("B", "BROKEN")),
                new RefillAssistantStationRecords.Record(" ", station("C", "AVAILABLE")),
                new RefillAssistantStationRecords.Record("d", station("D", "available")));

        assertEquals(RefillAssistantStationRecords.NO_VALID_RECORDS,
                RefillAssistantStationRecords.formatContext(records));
        assertTrue(RefillAssistantStationRecords.stationOptions(records).isEmpty());
    }

    @Test
    public void describesStatusCodesInPlainWords() {
        assertEquals("working", RefillAssistantStationRecords.statusWords("AVAILABLE"));
        assertEquals("problem reported, may still work",
                RefillAssistantStationRecords.statusWords("REPORTED"));
        assertEquals("out of service", RefillAssistantStationRecords.statusWords("OUT_OF_SERVICE"));
        assertEquals("unknown", RefillAssistantStationRecords.statusWords("UNKNOWN"));
    }

    @Test
    public void acceptsOnlyApprovedStatuses() {
        assertTrue(RefillAssistantStationRecords.validStatus("AVAILABLE"));
        assertTrue(RefillAssistantStationRecords.validStatus("REPORTED"));
        assertTrue(RefillAssistantStationRecords.validStatus("OUT_OF_SERVICE"));
        assertTrue(RefillAssistantStationRecords.validStatus("UNKNOWN"));
        assertFalse(RefillAssistantStationRecords.validStatus("WORKING"));
        assertFalse(RefillAssistantStationRecords.validStatus(""));
    }

    @Test
    public void sortsStationOptionsByNameThenId() {
        List<RefillAssistantStationRecords.StationOption> options =
                RefillAssistantStationRecords.stationOptions(Arrays.asList(
                        new RefillAssistantStationRecords.Record("z-2", station("beta", "UNKNOWN")),
                        new RefillAssistantStationRecords.Record("z-1", station("Beta", "UNKNOWN")),
                        new RefillAssistantStationRecords.Record("a-9", station("Alpha", "REPORTED"))));

        assertEquals("a-9", options.get(0).id);
        assertEquals("z-1", options.get(1).id);
        assertEquals("z-2", options.get(2).id);
        assertEquals("Alpha · FSKTM Block A", options.get(0).toString());
    }

    @Test
    public void ignoresNonListWaterTypes() {
        assertEquals("", RefillAssistantStationRecords.waterTypes("COLD"));
        assertEquals("", RefillAssistantStationRecords.waterTypes(null));
    }
}
