package com.example.umborrowbuddy.features.module5.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.umborrowbuddy.features.module3.model.IssueReportDraft;

import java.util.Locale;

/**
 * Finds the suggested report description in an assistant reply.
 *
 * <p>During report help the model is asked to wrap its final suggestion in
 * {@link #OPEN_TAG}/{@link #CLOSE_TAG}. Only that text is offered for the Module 3 form;
 * questions, reminders and other chat text are never copied. Read-only: nothing here
 * submits or stores a report.</p>
 */
public final class RefillAssistantReportDraft {

    public static final String OPEN_TAG = "<draft>";
    public static final String CLOSE_TAG = "</draft>";

    /** Reply text with the draft markers removed, for display in the chat. */
    @NonNull public final String displayText;
    /** The suggested description, or null when the reply contains no usable draft. */
    @Nullable public final String description;

    private RefillAssistantReportDraft(@NonNull String displayText, @Nullable String description) {
        this.displayText = displayText;
        this.description = description;
    }

    public boolean hasDescription() {
        return description != null;
    }

    /**
     * Parses {@code reply}. The last complete marked block wins. A draft that is blank or
     * longer than Module 3 accepts ({@link IssueReportDraft#MAX_DESCRIPTION_LENGTH}) is not
     * offered.
     */
    @NonNull
    public static RefillAssistantReportDraft parse(@Nullable String reply) {
        String text = reply == null ? "" : reply;
        String lower = text.toLowerCase(Locale.ROOT);
        String description = null;
        int open = lower.lastIndexOf(OPEN_TAG);
        if (open >= 0) {
            int start = open + OPEN_TAG.length();
            int close = lower.indexOf(CLOSE_TAG, start);
            if (close >= 0) {
                String candidate = text.substring(start, close).trim();
                if (!candidate.isEmpty()
                        && candidate.length() <= IssueReportDraft.MAX_DESCRIPTION_LENGTH) {
                    description = candidate;
                }
            }
        }
        return new RefillAssistantReportDraft(stripTags(text), description);
    }

    @NonNull
    private static String stripTags(@NonNull String text) {
        // Removing a marker on its own line leaves extra blank lines; keep at most one.
        return text.replaceAll("(?i)</?draft>", "")
                .replaceAll("[ \\t]*\\n[ \\t]*\\n(?:[ \\t]*\\n)+", "\n\n")
                .trim();
    }
}
