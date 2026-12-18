package uz.javaprep.importer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownQuestionParserTest {

    private final MarkdownQuestionParser parser = new MarkdownQuestionParser();

    @Test
    void parsesDetailsSummaryWithBullets() {
        String md = """
                # Birinchi Modul
                <details>
                <summary>Lesson 1 (Introduction to Java)</summary>

                * JDK nima ?
                * JVM nima ?

                </details>
                <details>
                <summary>Lesson 2 (Data Types)</summary>

                * Token nima ?
                ```java
                int a = 1;
                ```
                </details>
                """;
        List<ParsedLesson> lessons = parser.parse(md);
        assertThat(lessons).hasSize(2);
        assertThat(lessons.get(0).title()).isEqualTo("Lesson 1 (Introduction to Java)");
        assertThat(lessons.get(0).questions()).containsExactly("JDK nima ?", "JVM nima ?");
        assertThat(lessons.get(1).questions().get(0)).startsWith("Token nima ?").contains("int a = 1;");
    }

    @Test
    void parsesNestedDetailsWithListItems() {
        String md = """
                <details>
                <summary>Lesson 1</summary>
                        <details>
                        <summary>1. Programming paradigms</summary>
                    <ul>
                        <li>OOP nima ?</li>
                        <li>Procedural Programming nima ?</li>
                    </ul>
                        </details>
                        <details>
                        <summary>2. OOP</summary>
                    <ul>
                        <li>Class nima ?</li>
                    </ul>
                        </details>
                </details>
                """;
        List<ParsedLesson> lessons = parser.parse(md);
        assertThat(lessons).extracting(ParsedLesson::title)
                .containsExactly("Lesson 1: Programming paradigms", "Lesson 1: OOP");
        assertThat(lessons.get(0).questions()).containsExactly("OOP nima ?", "Procedural Programming nima ?");
    }

    @Test
    void parsesHeadingsNumberedAndContinuationLines() {
        String md = """
                # Interview question
                ## Lesson 1
                1. **_HTML_** nima ?
                2. **_CSS_** nima ?
                ## Lesson 2
                * Exception ni qanday
                  qilib `handle` qilsa bo`ladi ?
                """;
        List<ParsedLesson> lessons = parser.parse(md);
        assertThat(lessons).hasSize(2);
        assertThat(lessons.get(0).questions()).containsExactly("**_HTML_** nima ?", "**_CSS_** nima ?");
        assertThat(lessons.get(1).questions()).containsExactly("Exception ni qanday qilib `handle` qilsa bo`ladi ?");
    }

    @Test
    void moduleMetadataFromFileName() {
        ParsedModule module = parser.parseFile("06-modul database.md", "# Lesson 1\n* SQL nima ?\n");
        assertThat(module.orderNo()).isEqualTo(6);
        assertThat(module.title()).isEqualTo("6-modul: Database");
        assertThat(module.code()).isEqualTo("06-modul-database");
        assertThat(module.lessons()).hasSize(1);
    }

    @Test
    void parsesAllRealQuestionFiles() throws IOException {
        Path dir = Path.of("questions");
        try (Stream<Path> files = Files.list(dir)) {
            List<Path> list = files.filter(p -> p.toString().endsWith(".md")).sorted().toList();
            assertThat(list).hasSize(10);
            for (Path file : list) {
                ParsedModule module = parser.parseFile(file.getFileName().toString(), Files.readString(file, StandardCharsets.UTF_8));
                assertThat(module.lessons()).as(file.toString()).isNotEmpty();
                assertThat(module.lessons()).allSatisfy(l -> {
                    assertThat(l.title()).isNotBlank();
                    assertThat(l.questions()).isNotEmpty().allSatisfy(q -> assertThat(q).isNotBlank());
                });
            }
        }
    }
}
