package com.example.umborrowbuddy.features.module5.model;

import com.example.umborrowbuddy.features.module3.model.IssueReportDraft;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class RefillAssistantReportDraftTest {

    @Test
    public void questionWithoutMarkersOffersNoDraft() {
        RefillAssistantReportDraft draft =
                RefillAssistantReportDraft.parse("What went wrong at the station?");

        assertFalse(draft.hasDescription());
        assertEquals("What went wrong at the station?", draft.displayText);
    }

    @Test
    public void extractsOnlyTheMarkedDescription() {
        RefillAssistantReportDraft draft = RefillAssistantReportDraft.parse(
                "Problem type: Leaking.\n<draft> Water is leaking from the tap base. </draft>\n"
                        + "Open the report form, review it and submit it yourself.");

        assertEquals("Water is leaking from the tap base.", draft.description);
        assertEquals("Problem type: Leaking.\n Water is leaking from the tap base. \n"
                + "Open the report form, review it and submit it yourself.", draft.displayText);
    }

    @Test
    public void markersOnTheirOwnLinesLeaveSingleBlankLines() {
        RefillAssistantReportDraft draft = RefillAssistantReportDraft.parse(
                "Problem type: Damaged or broken.\n\n<draft>\nThe push button is stuck.\n</draft>\n\n"
                        + "Open the report form.");

        assertEquals("The push button is stuck.", draft.description);
        assertEquals("Problem type: Damaged or broken.\n\nThe push button is stuck.\n\n"
                + "Open the report form.", draft.displayText);
    }

    @Test
    public void markersAreCaseInsensitiveAndLastBlockWins() {
        RefillAssistantReportDraft draft = RefillAssistantReportDraft.parse(
                "<DRAFT>first</DRAFT> then <Draft>second</Draft>");

        assertEquals("second", draft.description);
        assertEquals("first then second", draft.displayText);
    }

    @Test
    public void blankUnclosedOrNullDraftsAreNotOffered() {
        assertNull(RefillAssistantReportDraft.parse("<draft>   </draft>").description);
        assertNull(RefillAssistantReportDraft.parse("<draft>no end").description);
        assertNull(RefillAssistantReportDraft.parse(null).description);
        assertEquals("", RefillAssistantReportDraft.parse(null).displayText);
    }

    @Test
    public void draftLongerThanTheReportFormAcceptsIsNotOffered() {
        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i <= IssueReportDraft.MAX_DESCRIPTION_LENGTH; i++) tooLong.append('a');

        assertNull(RefillAssistantReportDraft.parse("<draft>" + tooLong + "</draft>").description);
        assertTrue(RefillAssistantReportDraft.parse(
                "<draft>" + tooLong.substring(1) + "</draft>").hasDescription());
    }
}
