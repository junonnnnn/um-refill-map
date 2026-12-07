package com.example.umborrowbuddy.features.module3.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class StationIdParserTest {
    @Test
    public void acceptsCanonicalStationIdsAndTrimsWhitespace() {
        assertEquals("fsktm-001", StationIdParser.parse("fsktm-001"));
        assertEquals("fsktm-002", StationIdParser.parse("  fsktm-002\n"));
        assertEquals("KK12_lobby", StationIdParser.parse("KK12_lobby"));
    }

    @Test
    public void rejectsBlankPathLikeAndOversizedValues() {
        for (String raw : new String[]{null, "", "   ", "..", "-leading-dash",
                "refill_stations/fsktm-001", "https://example.com/station?id=1",
                "fsktm 001", "x".repeat(65)}) {
            assertNull(raw, StationIdParser.parse(raw));
        }
        assertEquals("x".repeat(64), StationIdParser.parse("x".repeat(64)));
    }
}
