package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.dto.QuizCheckDto;
import uz.javaprep.dto.QuizDto;
import uz.javaprep.dto.QuizQuestionDto;
import uz.javaprep.dto.QuizResultDto;
import uz.javaprep.entity.Lesson;
import uz.javaprep.entity.QuizResult;
import uz.javaprep.exception.ApiException;
import uz.javaprep.importer.QuizMarkdownParser;
import uz.javaprep.importer.QuizMarkdownParser.Item;
import uz.javaprep.importer.QuizMarkdownParser.Quiz;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.repository.QuizResultRepository;
import uz.javaprep.repository.UserRepository;
import uz.javaprep.security.AuthUser;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class QuizService {

    private final LessonRepository lessonRepository;
    private final QuizResultRepository resultRepository;
    private final UserRepository userRepository;

    private volatile Map<String, Quiz> quizzes;

    public static Map<String, Quiz> loadAll() {
        Map<String, Quiz> result = new HashMap<>();
        try {
            for (Resource r : new PathMatchingResourcePatternResolver().getResources("classpath*:quizzes/*/*.md")) {
                try (InputStream in = r.getInputStream()) {
                    Quiz quiz = QuizMarkdownParser.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8), name(r));
                    if (result.put(quiz.module() + "." + quiz.lesson(), quiz) != null) {
                        throw new IllegalStateException("Takroriy mini-test: " + quiz.module() + "." + quiz.lesson());
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Map.copyOf(result);
    }

    private static String name(Resource r) {
        String path = String.valueOf(r.getDescription());
        int i = path.lastIndexOf("quizzes");
        return i >= 0 ? path.substring(i).replaceAll("[\\]]+$", "") : String.valueOf(r.getFilename());
    }

    private Map<String, Quiz> quizzes() {
        Map<String, Quiz> current = quizzes;
        if (current == null) {
            current = loadAll();
            quizzes = current;
        }
        return current;
    }

    public Set<String> availableKeys() {
        return quizzes().keySet();
    }

    private Lesson lesson(Long lessonId) {
        return lessonRepository.findWithModule(lessonId).orElseThrow(() -> ApiException.notFound("Lesson topilmadi"));
    }

    private Quiz quiz(Lesson lesson) {
        Quiz quiz = quizzes().get(lesson.getModule().getOrderNo() + "." + lesson.getOrderNo());
        if (quiz == null) {
            throw ApiException.notFound("Bu dars uchun mini-test hali tayyor emas");
        }
        return quiz;
    }

    @Transactional(readOnly = true)
    public QuizDto get(AuthUser user, Long lessonId) {
        Lesson lesson = lesson(lessonId);
        Quiz quiz = quiz(lesson);
        List<QuizQuestionDto> items = new ArrayList<>();
        for (int i = 0; i < quiz.items().size(); i++) {
            Item item = quiz.items().get(i);
            items.add(new QuizQuestionDto(i, item.question(), item.language(), item.code(), item.options(), item.answer(), item.explanation()));
        }
        QuizResult result = resultRepository.findByUserIdAndLessonId(user.id(), lessonId).orElse(null);
        return new QuizDto(lessonId, items.size(), result == null ? null : result.getBestScore(),
                result == null ? 0 : result.getAttempts(), items);
    }

    @Transactional
    public QuizResultDto submit(AuthUser user, Long lessonId, List<Integer> answers) {
        Lesson lesson = lesson(lessonId);
        Quiz quiz = quiz(lesson);
        if (answers.size() != quiz.items().size()) {
            throw ApiException.badRequest("Hamma savolga javob bering");
        }
        List<QuizCheckDto> checks = new ArrayList<>();
        int score = 0;
        for (int i = 0; i < quiz.items().size(); i++) {
            Item item = quiz.items().get(i);
            int chosen = answers.get(i);
            if (chosen < 0 || chosen >= item.options().size()) {
                throw ApiException.badRequest("Noto'g'ri variant: " + (i + 1) + "-savol");
            }
            boolean ok = chosen == item.answer();
            if (ok) {
                score++;
            }
            checks.add(new QuizCheckDto(i, chosen, item.answer(), ok, item.explanation()));
        }
        QuizResult result = resultRepository.findByUserIdAndLessonId(user.id(), lessonId).orElseGet(() -> {
            QuizResult r = new QuizResult();
            r.setUser(userRepository.getReferenceById(user.id()));
            r.setLesson(lesson);
            r.setBestScore(0);
            return r;
        });
        result.setTotal(quiz.items().size());
        result.setLastScore(score);
        result.setBestScore(Math.max(result.getBestScore() == null ? 0 : result.getBestScore(), score));
        result.setAttempts((result.getAttempts() == null ? 0 : result.getAttempts()) + 1);
        resultRepository.save(result);
        return new QuizResultDto(score, quiz.items().size(), result.getBestScore(), result.getAttempts(), checks);
    }
}
