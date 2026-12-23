package uz.javaprep.importer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import uz.javaprep.TestcontainersConfiguration;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.dto.LessonContentDto;
import uz.javaprep.entity.Lesson;
import uz.javaprep.entity.LessonContent;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.service.LessonContentService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class LessonContentImporterTest {

    private static final Path DIR;

    static {
        try {
            DIR = Files.createTempDirectory("jip-lessons");
            Files.createDirectories(DIR.resolve("05"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void lessonsDir(DynamicPropertyRegistry registry) {
        registry.add("app.import.lessons-dir", DIR::toString);
    }

    @Autowired
    private LessonContentImporter importer;

    @Autowired
    private LessonContentService contentService;

    @Autowired
    private LessonRepository lessonRepository;

    private static void write(String name, String text) throws IOException {
        Files.writeString(DIR.resolve("05").resolve(name), text, StandardCharsets.UTF_8);
    }

    private static String lesson(int lesson, String body) {
        return "---\nmodule: 5\nlesson: " + lesson + "\ntitle: Test\n---\n## Sarlavha\n" + body + "\n";
    }

    @Test
    void importsOnceKeepsAdminEditsAndCanBeForced() throws IOException {
        Lesson target = lessonRepository.findByModuleOrderAndLessonOrder(5, 2).orElseThrow();
        write("02.md", lesson(2, "Birinchi versiya"));
        write("03.md", "---\nmodule: 5\nlesson: 3\n---\n```java\nint a;\n");

        LessonContentImporter.Report first = importer.importAll();
        assertThat(first.imported()).isEqualTo(1);
        assertThat(first.failed()).isEqualTo(1);
        LessonContentDto imported = contentService.get(target.getId());
        assertThat(imported.status()).isEqualTo(LessonContent.STATUS_IMPORTED);
        assertThat(imported.editedByAdmin()).isFalse();
        assertThat(imported.blocks().get(0).text()).isEqualTo("Birinchi versiya");

        assertThat(importer.importAll().unchanged()).isEqualTo(1);
        assertThat(contentService.get(target.getId()).version()).isEqualTo(imported.version());

        write("02.md", lesson(2, "Ikkinchi versiya"));
        assertThat(importer.importAll().imported()).isEqualTo(1);
        assertThat(contentService.get(target.getId()).blocks().get(0).text()).isEqualTo("Ikkinchi versiya");

        contentService.update(target.getId(), List.of(new ContentBlock(ContentBlock.BlockType.TEXT, null, "Admin matni", null, null, null, null)));
        write("02.md", lesson(2, "Uchinchi versiya"));
        LessonContentImporter.Report afterEdit = importer.importAll();
        assertThat(afterEdit.skippedEdited()).isEqualTo(1);
        LessonContentDto edited = contentService.get(target.getId());
        assertThat(edited.editedByAdmin()).isTrue();
        assertThat(edited.blocks().get(0).text()).isEqualTo("Admin matni");

        LessonContentDto forced = importer.importOne(target.getId());
        assertThat(forced.editedByAdmin()).isFalse();
        assertThat(forced.blocks().get(0).text()).isEqualTo("Uchinchi versiya");

        Lesson withoutFile = lessonRepository.findByModuleOrderAndLessonOrder(5, 4).orElseThrow();
        assertThatThrownBy(() -> importer.importOne(withoutFile.getId())).isInstanceOf(ApiException.class);
    }
}
