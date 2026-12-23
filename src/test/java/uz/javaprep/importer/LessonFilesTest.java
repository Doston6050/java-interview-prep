package uz.javaprep.importer;

import org.junit.jupiter.api.Test;
import uz.javaprep.ai.ContentBlockValidator;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.importer.LessonMarkdownParser.ParsedLessonContent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class LessonFilesTest {

    @Test
    void everyLessonFileIsValidAndMatchesALesson() throws IOException {
        Map<Integer, ParsedModule> modules = new HashMap<>();
        MarkdownQuestionParser questionParser = new MarkdownQuestionParser();
        try (Stream<Path> files = Files.list(Path.of("questions"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".md")).toList()) {
                ParsedModule m = questionParser.parseFile(p.getFileName().toString(), Files.readString(p, StandardCharsets.UTF_8));
                modules.put(m.orderNo(), m);
            }
        }
        Path dir = Path.of("lessons");
        if (!Files.isDirectory(dir)) {
            return;
        }
        List<Path> lessonFiles;
        try (Stream<Path> files = Files.walk(dir, 2)) {
            lessonFiles = files.filter(f -> f.toString().endsWith(".md") && !f.getFileName().toString().equalsIgnoreCase("README.md")).toList();
        }
        Set<String> seen = new HashSet<>();
        for (Path file : lessonFiles) {
            ParsedLessonContent parsed = LessonMarkdownParser.parse(Files.readString(file, StandardCharsets.UTF_8), file.toString());
            assertThat(seen.add(parsed.module() + "/" + parsed.lesson())).as("duplicate " + file).isTrue();
            ParsedModule module = modules.get(parsed.module());
            assertThat(module).as("module for " + file).isNotNull();
            assertThat(parsed.lesson()).as("lesson number in " + file).isBetween(1, module.lessons().size());
            List<ContentBlock> blocks = ContentBlockValidator.normalize(parsed.blocks());
            assertThat(blocks).as(file.toString()).isNotEmpty();
        }
    }
}
