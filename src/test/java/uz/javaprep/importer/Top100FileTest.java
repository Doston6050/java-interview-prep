package uz.javaprep.importer;

import org.junit.jupiter.api.Test;
import uz.javaprep.ai.ContentBlockValidator;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.service.AnswerExtractor;
import uz.javaprep.service.Top100Service;
import uz.javaprep.service.Top100Service.Entry;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class Top100FileTest {

    @Test
    void hasOneHundredUniqueQuestionsThatExistAndHaveShortAnswers() throws IOException {
        List<Entry> entries = Top100Service.load();
        assertThat(entries).hasSize(100);
        assertThat(entries.stream().map(Entry::key).collect(Collectors.toSet())).hasSize(100);
        assertThat(entries.stream().map(Entry::topic).collect(Collectors.toSet()).size()).isGreaterThanOrEqualTo(10);

        Map<Integer, ParsedModule> modules = new HashMap<>();
        try (Stream<Path> files = Files.list(Path.of("questions"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".md")).toList()) {
                ParsedModule m = new MarkdownQuestionParser().parseFile(p.getFileName().toString(), Files.readString(p, StandardCharsets.UTF_8));
                modules.put(m.orderNo(), m);
            }
        }
        Set<String> needed = new HashSet<>();
        for (Entry e : entries) {
            ParsedModule m = modules.get(e.module());
            assertThat(m).as(e.key()).isNotNull();
            assertThat(e.lesson()).as(e.key()).isBetween(1, m.lessons().size());
            assertThat(e.question()).as(e.key()).isBetween(1, m.lessons().get(e.lesson() - 1).questions().size());
            needed.add(e.module() + "/" + e.lesson());
        }

        Map<String, List<ContentBlock>> lessons = new HashMap<>();
        try (Stream<Path> files = Files.walk(Path.of("lessons"), 2)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".md") && !f.getFileName().toString().equalsIgnoreCase("README.md")).toList()) {
                LessonMarkdownParser.ParsedLessonContent parsed = LessonMarkdownParser.parse(Files.readString(file, StandardCharsets.UTF_8), file.toString());
                lessons.put(parsed.module() + "/" + parsed.lesson(), ContentBlockValidator.normalize(parsed.blocks()));
            }
        }
        for (Entry e : entries) {
            List<String> questions = modules.get(e.module()).lessons().get(e.lesson() - 1).questions();
            List<ContentBlock> blocks = lessons.get(e.module() + "/" + e.lesson());
            assertThat(blocks).as("lesson file for " + e.key()).isNotNull();
            AnswerExtractor.Match match = AnswerExtractor.find(blocks, questions.get(e.question() - 1), e.question() - 1, questions.size());
            assertThat(match).as("short answer for " + e.key()).isNotNull();
            assertThat(match.text()).isNotBlank();
            if (e.key().equals("1.1.7")) {
                assertThat(match.text()).contains("Java Development Kit");
            }
        }
    }
}
