package uz.javaprep.tts;

import java.util.ArrayList;
import java.util.List;

public final class SpeechTextPreparer {

    private SpeechTextPreparer() {
    }

    public static String clean(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("(?s)```.*?```", " ")
                .replaceAll("`([^`]*)`", "$1")
                .replaceAll("\\*\\*|__|\\*|#+\\s*", "")
                .replaceAll("(?m)^\\s*[-•]\\s+", "")
                .replaceAll("[<>{}\\[\\]|]", " ")
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
    }

    public static List<String> chunks(String text, int maxLength) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String sentence : text.split("(?<=[.!?])\\s+|\\n+")) {
            String s = sentence.strip();
            if (s.isEmpty()) {
                continue;
            }
            while (s.length() > maxLength) {
                flush(result, current);
                int cut = s.lastIndexOf(' ', maxLength);
                cut = cut <= 0 ? maxLength : cut;
                result.add(s.substring(0, cut).strip());
                s = s.substring(cut).strip();
            }
            if (current.length() + s.length() + 1 > maxLength) {
                flush(result, current);
            }
            if (!current.isEmpty()) {
                current.append(' ');
            }
            current.append(s);
        }
        flush(result, current);
        return result;
    }

    private static void flush(List<String> result, StringBuilder current) {
        if (!current.isEmpty()) {
            result.add(current.toString());
            current.setLength(0);
        }
    }
}
