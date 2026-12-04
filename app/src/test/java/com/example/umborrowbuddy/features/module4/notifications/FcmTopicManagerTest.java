package com.example.umborrowbuddy.features.module4.notifications;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FcmTopicManagerTest {

    @Test
    public void topicNames_sanitizeUnsupportedCharacters() {
        assertEquals("station_fsktm-block-a_l1", FcmTopicManager.stationTopic("fsktm-block-a/l1"));
        assertEquals("report_rep_123", FcmTopicManager.reportTopic("rep 123"));
        assertEquals("station_unknown", FcmTopicManager.stationTopic("   "));
    }
}
