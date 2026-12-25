package uz.javaprep.importer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class QuizMarkdownParser {

    public static final int ITEMS_PER_LESSON = 5;

    public record Item(String question, String language, String code, List<String> options, int answer, String explanation) {

        public boolean isOutput() {
            return code != null && "java".equals(language);
        }
    }

    public record Quiz(int module, int lesson, List<Item> items) {
    }

    private static final Pattern HEADER = Pattern.compile("^#\\s+(\\d+)\\.(\\d+)\\b.*$");
    private static final Pattern OPTION = Pattern.compile("^-\\s+\\[([ xX])]\\s+(.+)$");

    private QuizMarkdownParser() {
    }

    public static Quiz parse(String source, String name) {
        String[] lines = source.replace("\r\n", "\n").split("\n", -1);
        Integer module = null;
        Integer lesson = null;
        List<Item> items = new ArrayList<>();
        String question = null;
        StringBuilder code = null;
        String language = null;
        boolean inCode = false;
        List<String> options = new ArrayList<>();
        int answer = -1;
        StringBuilder explanation = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String where = name + ":" + (i + 1);
            if (inCode) {
                if (line.strip().equals("```")) {
                    inCode = false;
                } else {
                    code.append(line).append('\n');
                }
                continue;
            }
            Matcher header = HEADER.matcher(line);
            if (module == null && header.matches()) {
                module = Integer.parseInt(header.group(1));
                lesson = Integer.parseInt(header.group(2));
                continue;
            }
            if (line.startsWith("## ")) {
                if (question != null) {
                    items.add(item(question, language, code, options, answer, explanation, where));
                }
                question = line.substring(3).strip();
                code = null;
                language = null;
                options = new ArrayList<>();
                answer = -1;
                explanation = new StringBuilder();
                continue;
            }
            if (question == null) {
                if (!line.isBlank() && !header.matches()) {
                    throw new IllegalArgumentException(where + ": savoldan oldin matn bo'lmasligi kerak");
                }
                continue;
            }
            if (line.strip().startsWith("```")) {
                String lang = line.strip().substring(3).strip();
                if (!(lang.equals("java") || lang.equals("text") || lang.equals("sql")) || code != null || !options.isEmpty()) {
                    throw new IllegalArgumentException(where + ": faqat bitta ```java, ```sql yoki ```text bloki, variantlardan oldin");
                }
                code = new StringBuilder();
                language = lang;
                inCode = true;
                continue;
            }
            Matcher option = OPTION.matcher(line);
            if (option.matches()) {
                if (!option.group(1).isBlank()) {
                    if (answer >= 0) {
                        throw new IllegalArgumentException(where + ": bir nechta to'g'ri javob");
                    }
                    answer = options.size();
                }
                options.add(option.group(2).strip());
                continue;
            }
            if (line.startsWith(">")) {
                explanation.append(explanation.isEmpty() ? "" : "\n").append(line.substring(1).strip());
                continue;
            }
            if (!line.isBlank()) {
                throw new IllegalArgumentException(where + ": tushunarsiz qator: " + line);
            }
        }
        if (inCode) {
            throw new IllegalArgumentException(name + ": kod bloki yopilmagan");
        }
        if (question != null) {
            items.add(item(question, language, code, options, answer, explanation, name));
        }
        if (module == null) {
            throw new IllegalArgumentException(name + ": '# modul.dars' sarlavhasi yo'q");
        }
        if (items.size() != ITEMS_PER_LESSON) {
            throw new IllegalArgumentException(name + ": " + ITEMS_PER_LESSON + " ta savol bo'lishi kerak, " + items.size() + " ta bor");
        }
        return new Quiz(module, lesson, List.copyOf(items));
    }

    private static Item item(String question, String language, StringBuilder code, List<String> options, int answer, StringBuilder explanation, String where) {
        if (question.isBlank()) {
            throw new IllegalArgumentException(where + ": savol matni bo'sh");
        }
        if (options.size() < 2 || options.size() > 5) {
            throw new IllegalArgumentException(where + ": 2-5 ta variant kerak: " + question);
        }
        Set<String> unique = new HashSet<>(options);
        if (unique.size() != options.size()) {
            throw new IllegalArgumentException(where + ": variantlar takrorlangan: " + question);
        }
        if (answer < 0) {
            throw new IllegalArgumentException(where + ": to'g'ri javob belgilanmagan: " + question);
        }
        if (explanation.isEmpty()) {
            throw new IllegalArgumentException(where + ": izoh (>) yo'q: " + question);
        }
        String body = code == null ? null : code.toString().stripTrailing();
        if (body != null && body.isBlank()) {
            throw new IllegalArgumentException(where + ": kod bo'sh: " + question);
        }
        return new Item(question, body == null ? null : language, body, List.copyOf(options), answer, explanation.toString());
    }
}
