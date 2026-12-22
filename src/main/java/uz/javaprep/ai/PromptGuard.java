package uz.javaprep.ai;

import java.util.regex.Pattern;

public final class PromptGuard {

    private static final Pattern TAGS = Pattern.compile("(?i)</?\\s*(user_answer|user_message|question|lesson|context)\\s*>");

    private PromptGuard() {
    }

    public static String wrap(String tag, String text, int maxLength) {
        String value = text == null ? "" : text;
        if (value.length() > maxLength) {
            value = value.substring(0, maxLength);
        }
        value = TAGS.matcher(value).replaceAll("[tag]");
        return "<" + tag + ">\n" + value + "\n</" + tag + ">";
    }
}
