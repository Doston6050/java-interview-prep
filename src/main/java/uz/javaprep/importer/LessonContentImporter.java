package uz.javaprep.importer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import uz.javaprep.ai.ContentBlockValidator;
import uz.javaprep.config.ImportProperties;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.dto.LessonContentDto;
import uz.javaprep.entity.Lesson;
import uz.javaprep.entity.LessonContent;
import uz.javaprep.exception.ApiException;
import uz.javaprep.importer.LessonMarkdownParser.ParsedLessonContent;
import uz.javaprep.repository.LessonContentRepository;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.service.LessonContentService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class LessonContentImporter {

    private final ImportProperties properties;
    private final LessonRepository lessonRepository;
    private final LessonContentRepository contentRepository;
    private final LessonContentService contentService;
    private final ObjectMapper objectMapper;

    public record Report(int files, int imported, int unchanged, int skippedEdited, int failed) {
    }

    record Source(Path path, ParsedLessonContent parsed, List<ContentBlock> blocks, String hash) {
    }

    public Report importAll() {
        Path dir = Path.of(properties.lessonsDir());
        if (!Files.isDirectory(dir)) {
            log.warn("Lessons directory not found: {}", dir.toAbsolutePath());
            return new Report(0, 0, 0, 0, 0);
        }
        int files = 0;
        int imported = 0;
        int unchanged = 0;
        int skipped = 0;
        int failed = 0;
        for (Path path : files(dir)) {
            files++;
            try {
                Source source = load(path);
                Optional<Lesson> lesson = lessonRepository.findByModuleOrderAndLessonOrder(source.parsed().module(), source.parsed().lesson());
                if (lesson.isEmpty()) {
                    log.warn("Lesson file {} does not match any lesson", path);
                    failed++;
                    continue;
                }
                LessonContent existing = contentRepository.findByLessonId(lesson.get().getId()).orElse(null);
                if (existing != null && existing.isEditedByAdmin()) {
                    skipped++;
                } else if (existing != null && source.hash().equals(existing.getSourceHash())) {
                    unchanged++;
                } else {
                    contentService.importBlocks(lesson.get().getId(), source.blocks(), source.hash());
                    imported++;
                }
            } catch (RuntimeException ex) {
                failed++;
                log.error("Lesson file {} could not be imported: {}", path, ex.getMessage());
            }
        }
        log.info("Lesson content files: {}, imported {}, unchanged {}, kept admin edits {}, failed {}", files, imported, unchanged, skipped, failed);
        return new Report(files, imported, unchanged, skipped, failed);
    }

    public LessonContentDto importOne(Long lessonId) {
        Lesson lesson = lessonRepository.findWithModule(lessonId).orElseThrow(() -> ApiException.notFound("Lesson topilmadi"));
        Path dir = Path.of(properties.lessonsDir());
        if (Files.isDirectory(dir)) {
            for (Path path : files(dir)) {
                Source source;
                try {
                    source = load(path);
                } catch (RuntimeException ex) {
                    continue;
                }
                if (source.parsed().module() == lesson.getModule().getOrderNo() && source.parsed().lesson() == lesson.getOrderNo()) {
                    return contentService.importBlocks(lessonId, source.blocks(), source.hash());
                }
            }
        }
        throw ApiException.notFound("Bu lesson uchun tushuntirish fayli topilmadi");
    }

    Source load(Path path) {
        String raw;
        try {
            raw = Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ParsedLessonContent parsed = LessonMarkdownParser.parse(raw, path.getFileName().toString());
        List<ContentBlock> blocks = ContentBlockValidator.normalize(parsed.blocks());
        return new Source(path, parsed, blocks, hash(blocks));
    }

    private List<Path> files(Path dir) {
        try (Stream<Path> stream = Files.walk(dir, 2)) {
            return stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".md"))
                    .filter(p -> !p.getFileName().toString().equalsIgnoreCase("README.md"))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String hash(List<ContentBlock> blocks) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(blocks);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json));
        } catch (JsonProcessingException | NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
