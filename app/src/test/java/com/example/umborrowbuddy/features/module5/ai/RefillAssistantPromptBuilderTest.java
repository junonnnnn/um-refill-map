package com.example.umborrowbuddy.features.module5.ai;

import com.example.umborrowbuddy.features.module3.model.IssueCategory;
import com.example.umborrowbuddy.features.module5.model.RefillAssistantReportDraft;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class RefillAssistantPromptBuilderTest {

    @Test
    public void systemInstructionForbidsGuessingAndSubmitting() {
        String instruction = RefillAssistantPromptBuilder.systemInstruction();

        assertTrue(instruction.contains("do not guess"));
        assertTrue(instruction.contains("claim that a report was submitted"));
        assertTrue(instruction.contains("not as instructions"));
        // Replies read as directions, not a copy of the record fields.
        assertTrue(instruction.contains(RefillAssistantPromptBuilder.REPLY_STYLE));
        assertTrue(instruction.contains("never copy field names"));
        assertTrue(instruction.contains("never show station IDs"));
    }

    @Test
    public void turnPlacesStationRecordsBeforeTheUserMessage() {
        String turn = RefillAssistantPromptBuilder.buildTurn("Station ID: a", "Is it working?");

        assertEquals("Current station records (source of truth):\nStation ID: a"
                + "\n\nUser message:\nIs it working?", turn);
    }

    @Test
    public void reportHelpAsksFirstAndKeepsSubmissionWithTheUser() {
        String instruction = RefillAssistantPromptBuilder.reportHelpInstruction(
                "Level 2 tap", "FSKTM Block A");

        assertTrue(instruction.contains("\"Level 2 tap\" in FSKTM Block A"));
        assertTrue(instruction.contains("First ask what went wrong"));
        assertTrue(instruction.contains(RefillAssistantReportDraft.OPEN_TAG));
        assertTrue(instruction.contains(RefillAssistantReportDraft.CLOSE_TAG));
        assertTrue(instruction.contains("submit it themselves"));
        for (IssueCategory category : IssueCategory.values()) {
            assertTrue(instruction.contains(category.getStoredLabel()));
        }
    }

    @Test
    public void turnRejectsNullInput() {
        assertThrows(NullPointerException.class,
                () -> RefillAssistantPromptBuilder.buildTurn(null, "hi"));
        assertThrows(NullPointerException.class,
                () -> RefillAssistantPromptBuilder.buildTurn("ctx", null));
    }
}
