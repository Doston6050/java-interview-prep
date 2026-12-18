package uz.javaprep.importer;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MarkdownQuestionParser {

    private static final Pattern SUMMARY = Pattern.compile("^\\s*<summary>(.*?)</summary>\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DETAILS_OPEN = Pattern.compile("^\\s*<details>\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DETAILS_CLOSE = Pattern.compile("^\\s*</details>\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEADING = Pattern.compile("^\\s*#{1,6}\\s+(.+?)\\s*#*\\s*$");
    private static final Pattern BULLET = Pattern.compile("^\\s*[*\\-+]\\s+(.+)$");
    private static final Pattern NUMBERED = Pattern.compile("^\\s*\\d+[.)]\\s+(.+)$");
    private static final Pattern LIST_ITEM = Pattern.compile("^\\s*<li>(.*?)(</li>)?\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FENCE = Pattern.compile("^\\s*```.*$");
    private static final Pattern TAG_LINE = Pattern.compile("^\\s*</?[a-zA-Z][^>]*>.*$");
    private static final Pattern LEADING_NUMBER = Pattern.compile("^\\d+(\\.\\d+)*\\.?\\s+");
    private static final Pattern FILE_NAME = Pattern.compile("^(\\d+)\\s*-?\\s*modul\\s*(.*?)\\.md$", Pattern.CASE_INSENSITIVE);
    private static final String DEFAULT_LESSON = "Umumiy savollar";

    public ParsedModule parseFile(String fileName, String content) {
        Matcher m = FILE_NAME.matcher(fileName.trim());
        int orderNo;
        String suffix;
        if (m.matches()) {
            orderNo = Integer.parseInt(m.group(1));
            suffix = m.group(2).trim();
        } else {
            orderNo = 0;
            suffix = fileName.replaceFirst("(?i)\\.md$", "").trim();
        }
        String title = orderNo + "-modul" + (suffix.isEmpty() ? "" : ": " + capitalize(suffix));
        String code = fileName.replaceFirst("(?i)\\.md$", "").trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return new ParsedModule(code, orderNo, title, fileName, parse(content));
    }

    public List<ParsedLesson> parse(String content) {
        List<Section> sections = new ArrayList<>();
        String outer = null;
        String inner = null;
        int depth = 0;
        int innerDepth = -1;
        Section current = null;
        boolean inCode = false;
        StringBuilder code = new StringBuilder();
        boolean lastWasQuestion = false;

        for (String raw : content.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)) {
            String line = raw.stripTrailing();

            if (FENCE.matcher(line).matches()) {
                if (inCode) {
                    code.append("```");
                    if (current != null && !current.questions.isEmpty()) {
                        int last = current.questions.size() - 1;
                        current.questions.set(last, current.questions.get(last) + "\n" + code);
                    }
                    code.setLength(0);
                    inCode = false;
                    lastWasQuestion = true;
                } else {
                    inCode = true;
                    code.append(line.strip()).append("\n");
                }
                continue;
            }
            if (inCode) {
                code.append(line).append("\n");
                continue;
            }

            if (line.isBlank()) {
                lastWasQuestion = false;
                continue;
            }

            if (DETAILS_OPEN.matcher(line).matches()) {
                depth++;
                lastWasQuestion = false;
                continue;
            }
            if (DETAILS_CLOSE.matcher(line).matches()) {
                if (innerDepth >= 0 && depth <= innerDepth) {
                    inner = null;
                    innerDepth = -1;
                    current = null;
                }
                depth = Math.max(0, depth - 1);
                lastWasQuestion = false;
                continue;
            }

            Matcher summary = SUMMARY.matcher(line);
            if (summary.matches()) {
                String text = clean(summary.group(1));
                if (depth <= 1 || outer == null) {
                    outer = text;
                    inner = null;
                    innerDepth = -1;
                } else {
                    inner = text;
                    innerDepth = depth;
                }
                current = new Section(title(outer, inner));
                sections.add(current);
                lastWasQuestion = false;
                continue;
            }

            Matcher heading = HEADING.matcher(line);
            if (heading.matches()) {
                String text = clean(heading.group(1));
                if (text.toLowerCase(Locale.ROOT).contains("lesson") || text.toLowerCase(Locale.ROOT).contains("dars")) {
                    outer = text;
                    inner = null;
                    innerDepth = -1;
                    current = new Section(text);
                    sections.add(current);
                }
                lastWasQuestion = false;
                continue;
            }

            String question = matchQuestion(line);
            if (question != null) {
                if (current == null) {
                    current = new Section(outer == null ? DEFAULT_LESSON : title(outer, inner));
                    sections.add(current);
                }
                if (!question.isBlank()) {
                    current.questions.add(question);
                    lastWasQuestion = true;
                }
                continue;
            }

            if (lastWasQuestion && current != null && !current.questions.isEmpty() && !TAG_LINE.matcher(line).matches()) {
                int last = current.questions.size() - 1;
                current.questions.set(last, current.questions.get(last) + " " + clean(line));
                continue;
            }
            lastWasQuestion = false;
        }

        List<ParsedLesson> result = new ArrayList<>();
        for (Section s : sections) {
            if (!s.questions.isEmpty()) {
                result.add(new ParsedLesson(s.title, List.copyOf(s.questions)));
            }
        }
        return result;
    }

    private String matchQuestion(String line) {
        Matcher li = LIST_ITEM.matcher(line);
        if (li.matches()) {
            return clean(li.group(1));
        }
        Matcher bullet = BULLET.matcher(line);
        if (bullet.matches()) {
            return clean(bullet.group(1));
        }
        Matcher numbered = NUMBERED.matcher(line);
        if (numbered.matches()) {
            return clean(numbered.group(1));
        }
        return null;
    }

    private String title(String outer, String inner) {
        if (inner == null) {
            return outer;
        }
        if (inner.toLowerCase(Locale.ROOT).contains("lesson")) {
            return inner;
        }
        String stripped = LEADING_NUMBER.matcher(inner).replaceFirst("");
        return outer + ": " + stripped;
    }

    private String clean(String text) {
        return text.replaceAll("</?(li|ul|ol|b|i|strong|em|p|br)\\s*/?>", "")
                .replaceAll("&nbsp;", " ")
                .replaceAll("&amp;", "&")
                .replaceAll("&lt;", "<")
                .replaceAll("&gt;", ">")
                .replaceAll("\\s+", " ")
                .strip();
    }

    private String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static final class Section {
        private final String title;
        private final List<String> questions = new ArrayList<>();

        private Section(String title) {
            this.title = title;
        }
    }
}
