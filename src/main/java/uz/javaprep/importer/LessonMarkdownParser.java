package uz.javaprep.importer;

import uz.javaprep.dto.AnimationItem;
import uz.javaprep.dto.AnimationStep;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.dto.ContentBlock.BlockType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LessonMarkdownParser {

    private static final Pattern TOKEN = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"|(\\S+)");

    private LessonMarkdownParser() {
    }

    public record ParsedLessonContent(int module, int lesson, String title, List<ContentBlock> blocks) {
    }

    public static ParsedLessonContent parse(String source, String name) {
        String text = source.replace("\r\n", "\n").replace("\r", "\n");
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<String> lines = List.of(text.split("\n", -1));
        int i = 0;
        Map<String, String> meta = new LinkedHashMap<>();
        if (!lines.isEmpty() && lines.get(0).strip().equals("---")) {
            i = 1;
            while (i < lines.size() && !lines.get(i).strip().equals("---")) {
                String line = lines.get(i);
                int colon = line.indexOf(':');
                if (colon > 0) {
                    meta.put(line.substring(0, colon).strip(), line.substring(colon + 1).strip());
                }
                i++;
            }
            i++;
        }
        int module = number(meta.get("module"), name, "module");
        int lesson = number(meta.get("lesson"), name, "lesson");

        List<ContentBlock> blocks = new ArrayList<>();
        String pendingTitle = null;
        StringBuilder paragraph = new StringBuilder();
        while (i < lines.size()) {
            String line = lines.get(i);
            String stripped = line.strip();
            if (stripped.startsWith("## ")) {
                pendingTitle = flushText(blocks, pendingTitle, paragraph);
                pendingTitle = stripped.substring(3).strip();
                i++;
            } else if (stripped.startsWith("```")) {
                pendingTitle = flushText(blocks, pendingTitle, paragraph);
                String info = stripped.substring(3).strip();
                String language = info.isEmpty() ? "java" : info.split("\\s+", 2)[0];
                String codeTitle = info.contains(" ") ? info.substring(info.indexOf(' ') + 1).strip() : null;
                StringBuilder code = new StringBuilder();
                i++;
                while (i < lines.size() && !lines.get(i).strip().equals("```")) {
                    code.append(lines.get(i)).append('\n');
                    i++;
                }
                if (i >= lines.size()) {
                    throw new IllegalArgumentException(name + ": code bloki yopilmagan");
                }
                i++;
                String caption = null;
                if (i < lines.size() && lines.get(i).strip().startsWith("> ")) {
                    caption = lines.get(i).strip().substring(2).strip();
                    i++;
                }
                blocks.add(new ContentBlock(BlockType.CODE, codeTitle != null ? codeTitle : pendingTitle, null, language,
                        stripTrailing(code.toString()), caption, null));
                pendingTitle = null;
            } else if (calloutType(stripped) != null) {
                pendingTitle = flushText(blocks, pendingTitle, paragraph);
                BlockType type = calloutType(stripped);
                String marker = ":::" + type.name().toLowerCase();
                String calloutTitle = stripped.substring(marker.length()).strip();
                i++;
                StringBuilder body = new StringBuilder();
                while (i < lines.size() && !lines.get(i).strip().equals(":::")) {
                    body.append(lines.get(i)).append('\n');
                    i++;
                }
                if (i >= lines.size()) {
                    throw new IllegalArgumentException(name + ": " + marker + " bloki yopilmagan");
                }
                i++;
                blocks.add(new ContentBlock(type, calloutTitle.isEmpty() ? null : calloutTitle, body.toString().strip(),
                        null, null, null, null));
            } else if (stripped.startsWith(":::animation")) {
                pendingTitle = flushText(blocks, pendingTitle, paragraph);
                String animTitle = stripped.substring(":::animation".length()).strip();
                if (animTitle.isEmpty()) {
                    animTitle = pendingTitle;
                }
                pendingTitle = null;
                i++;
                String caption = null;
                List<AnimationStep> steps = new ArrayList<>();
                String stepCaption = null;
                List<AnimationItem> items = new ArrayList<>();
                while (i < lines.size() && !lines.get(i).strip().equals(":::")) {
                    String l = lines.get(i).strip();
                    if (l.startsWith("> ")) {
                        caption = l.substring(2).strip();
                    } else if (l.startsWith("step:")) {
                        if (stepCaption != null) {
                            steps.add(new AnimationStep(stepCaption, items));
                        }
                        stepCaption = l.substring(5).strip();
                        items = new ArrayList<>();
                    } else if (!l.isEmpty()) {
                        if (stepCaption == null) {
                            throw new IllegalArgumentException(name + ": animatsiya elementi step: dan oldin keldi: " + l);
                        }
                        items.add(item(l, name));
                    }
                    i++;
                }
                if (i >= lines.size()) {
                    throw new IllegalArgumentException(name + ": animatsiya bloki yopilmagan");
                }
                i++;
                if (stepCaption != null) {
                    steps.add(new AnimationStep(stepCaption, items));
                }
                blocks.add(new ContentBlock(BlockType.ANIMATION, animTitle, null, null, null, caption, steps));
            } else {
                paragraph.append(line).append('\n');
                i++;
            }
        }
        flushText(blocks, pendingTitle, paragraph);
        return new ParsedLessonContent(module, lesson, meta.get("title"), blocks);
    }

    private static BlockType calloutType(String line) {
        for (BlockType type : List.of(BlockType.ANALOGY, BlockType.MISTAKE, BlockType.INTERVIEW)) {
            String marker = ":::" + type.name().toLowerCase();
            if (line.equals(marker) || line.startsWith(marker + " ")) {
                return type;
            }
        }
        return null;
    }

    private static String flushText(List<ContentBlock> blocks, String title, StringBuilder paragraph) {
        String body = paragraph.toString().strip();
        paragraph.setLength(0);
        if (body.isEmpty()) {
            return title;
        }
        blocks.add(new ContentBlock(BlockType.TEXT, title, body, null, null, null, null));
        return null;
    }

    private static AnimationItem item(String line, String name) {
        List<String> t = tokens(line);
        String kind = t.get(0).toLowerCase();
        try {
            if (kind.equals("arrow")) {
                return new AnimationItem(t.get(1), kind, t.size() > 4 ? t.get(4) : null, null, null, null, null,
                        t.get(2), t.get(3), t.size() > 5 ? t.get(5) : null);
            }
            return new AnimationItem(t.get(1), kind, t.get(2), Double.valueOf(t.get(3)), Double.valueOf(t.get(4)),
                    Double.valueOf(t.get(5)), Double.valueOf(t.get(6)), null, null, t.size() > 7 ? t.get(7) : null);
        } catch (IndexOutOfBoundsException | NumberFormatException ex) {
            throw new IllegalArgumentException(name + ": animatsiya elementi noto'g'ri: " + line);
        }
    }

    private static List<String> tokens(String line) {
        List<String> result = new ArrayList<>();
        Matcher m = TOKEN.matcher(line);
        while (m.find()) {
            result.add(m.group(1) != null ? m.group(1).replace("\\\"", "\"") : m.group(2));
        }
        return result;
    }

    private static int number(String value, String name, String field) {
        try {
            return Integer.parseInt(value == null ? "" : value.strip());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(name + ": front matter '" + field + "' son bo'lishi kerak");
        }
    }

    private static String stripTrailing(String s) {
        return s.replaceAll("\\s+$", "");
    }
}
