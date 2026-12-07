package com.example.umborrowbuddy.features.module5.ai;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Turns a model reply into plain chat text. The model is asked not to use Markdown, but
 * any bold, heading, bullet or code markers that slip through are removed here so the chat
 * never shows raw symbols such as {@code **}.
 */
public final class RefillAssistantReplyFormatter {

    private static final Pattern STRONG = Pattern.compile("(\\*\\*|__)(.+?)\\1");
    private static final Pattern EMPHASIS =
            Pattern.compile("(?<![\\w*])\\*(?![\\s*])([^*\\n]+?)(?<!\\s)\\*(?![\\w*])");
    private static final Pattern HEADING = Pattern.compile("(?m)^[ \\t]*#{1,6}[ \\t]+");
    private static final Pattern BULLET = Pattern.compile("(?m)^([ \\t]*)[*+-][ \\t]+");
    private static final Pattern CODE = Pattern.compile("`([^`\\n]*)`");
    private static final Pattern EXTRA_BLANK_LINES = Pattern.compile("\\n{3,}");
    /** Runs of spaces inside a line, such as "building  are"; leading indentation is kept. */
    private static final Pattern EXTRA_SPACES = Pattern.compile("(?<=\\S)[ \\t]{2,}");

    private RefillAssistantReplyFormatter() {
    }

    @NonNull
    public static String toPlainText(@Nullable String reply) {
        if (reply == null) return "";
        String text = reply.replace("\r\n", "\n");
        text = STRONG.matcher(text).replaceAll("$2");
        text = HEADING.matcher(text).replaceAll("");
        text = BULLET.matcher(text).replaceAll("$1• ");
        text = EMPHASIS.matcher(text).replaceAll("$1");
        text = CODE.matcher(text).replaceAll("$1");
        text = EXTRA_BLANK_LINES.matcher(text).replaceAll("\n\n");
        text = EXTRA_SPACES.matcher(text).replaceAll(" ");
        return text.trim();
    }
}
