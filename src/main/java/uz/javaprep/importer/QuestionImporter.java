package uz.javaprep.importer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.config.ImportProperties;
import uz.javaprep.entity.CourseModule;
import uz.javaprep.entity.Lesson;
import uz.javaprep.entity.Question;
import uz.javaprep.repository.CourseModuleRepository;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.repository.QuestionRepository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionImporter {

    private final MarkdownQuestionParser parser;
    private final ImportProperties properties;
    private final CourseModuleRepository moduleRepository;
    private final LessonRepository lessonRepository;
    private final QuestionRepository questionRepository;

    @Transactional
    public ImportReport importAll() {
        Path dir = Path.of(properties.dir());
        if (!Files.isDirectory(dir)) {
            log.warn("Questions directory not found: {}", dir.toAbsolutePath());
            return new ImportReport(0, 0, 0);
        }
        List<Path> files;
        try (Stream<Path> stream = Files.list(dir)) {
            files = stream.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".md"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        int modules = 0;
        int lessons = 0;
        int questions = 0;
        for (Path file : files) {
            ParsedModule parsed = parser.parseFile(file.getFileName().toString(), read(file));
            ImportReport r = save(parsed);
            modules += r.modules();
            lessons += r.lessons();
            questions += r.questions();
        }
        log.info("Imported {} modules, {} lessons, {} questions", modules, lessons, questions);
        return new ImportReport(modules, lessons, questions);
    }

    @Transactional
    public ImportReport save(ParsedModule parsed) {
        CourseModule module = moduleRepository.findByCode(parsed.code()).orElseGet(CourseModule::new);
        module.setCode(parsed.code());
        module.setOrderNo(parsed.orderNo());
        module.setTitle(parsed.title());
        module.setSourceFile(parsed.sourceFile());
        module = moduleRepository.save(module);

        int questionCount = 0;
        int lessonNo = 0;
        for (ParsedLesson parsedLesson : parsed.lessons()) {
            lessonNo++;
            Lesson lesson = lessonRepository.findByModuleIdAndOrderNo(module.getId(), lessonNo).orElseGet(Lesson::new);
            lesson.setModule(module);
            lesson.setOrderNo(lessonNo);
            lesson.setTitle(truncate(parsedLesson.title(), 500));
            lesson = lessonRepository.save(lesson);

            int questionNo = 0;
            for (String text : parsedLesson.questions()) {
                questionNo++;
                Question question = questionRepository.findByLessonIdAndOrderNo(lesson.getId(), questionNo).orElseGet(Question::new);
                question.setLesson(lesson);
                question.setOrderNo(questionNo);
                question.setText(text);
                questionRepository.save(question);
                questionCount++;
            }
        }
        return new ImportReport(1, parsed.lessons().size(), questionCount);
    }

    private String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
