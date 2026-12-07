package com.example.umborrowbuddy.features.module5.ai;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RefillAssistantReplyFormatterTest {

    @Test
    public void removesBoldMarkersFromTheEmulatorReply() {
        assertEquals("1. Block B Entrance (Station ID: fsktm-001) – Block B, Ground floor",
                RefillAssistantReplyFormatter.toPlainText(
                        "1. **Block B Entrance** (Station ID: fsktm-001) – Block B, Ground floor"));
    }

    @Test
    public void convertsHeadingsBulletsEmphasisAndCode() {
        assertEquals("Working stations\n• Block A\n  • Level 2\n• Block B is fine fsktm-002",
                RefillAssistantReplyFormatter.toPlainText(
                        "## Working stations\n* Block A\n  - Level 2\n+ Block B is *fine* `fsktm-002`"));
    }

    @Test
    public void leavesPlainTextAndArithmeticAlone() {
        assertEquals("Floors 2 * 3 and snake_case_name stay.",
                RefillAssistantReplyFormatter.toPlainText("Floors 2 * 3 and snake_case_name stay."));
    }

    @Test
    public void keepsDraftMarkersAndCollapsesBlankLines() {
        assertEquals("Leaking.\n\n<draft>Water drips from the tap.</draft>",
                RefillAssistantReplyFormatter.toPlainText(
                        "**Leaking.**\r\n\n\n\n<draft>Water drips from the tap.</draft>\n"));
    }

    @Test
    public void collapsesDoubleSpacesInsideALine() {
        assertEquals("Which building are you in?",
                RefillAssistantReplyFormatter.toPlainText("Which building  are you in?"));
    }

    @Test
    public void nullBecomesEmpty() {
        assertEquals("", RefillAssistantReplyFormatter.toPlainText(null));
    }
}
