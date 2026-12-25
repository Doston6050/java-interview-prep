package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.dto.Top100ItemDto;
import uz.javaprep.entity.Lesson;
import uz.javaprep.entity.ReviewItem;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.repository.QuestionRepository;
import uz.javaprep.repository.ReviewItemRepository;
import uz.javaprep.security.AuthUser;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class Top100Service {

    public record Entry(String topic, int module, int lesson, int question) {

        public String key() {
            return module + "." + lesson + "." + question;
        }
    }

    public record Card(String key, String topic, Long questionId, String text, Long lessonId, String lessonTitle, Long moduleId,
                       String moduleTitle) {
    }

    private static final Pattern KEY = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)$");

    private final LessonRepository lessonRepository;
    private final QuestionRepository questionRepository;
    private final ReviewItemRepository reviewRepository;

    private volatile List<Card> cards;

    public static List<Entry> parse(String markdown) {
        List<Entry> result = new ArrayList<>();
        String topic = null;
        for (String raw : markdown.split("\\R")) {
            String line = raw.strip();
            if (line.startsWith("## ")) {
                topic = line.substring(3).strip();
                continue;
            }
            Matcher m = KEY.matcher(line);
            if (m.matches()) {
                if (topic == null) {
                    throw new IllegalStateException("Top 100 faylida mavzusiz kalit: " + line);
                }
                result.add(new Entry(topic, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))));
            }
        }
        return result;
    }

    public static List<Entry> load() {
        try (InputStream in = new ClassPathResource("curation/top100.md").getInputStream()) {
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Transactional(readOnly = true)
    public List<Card> cards() {
        List<Card> current = cards;
        if (current != null) {
            return current;
        }
        List<Card> resolved = new ArrayList<>();
        Map<String, Optional<Lesson>> lessons = new HashMap<>();
        for (Entry e : load()) {
            Optional<Lesson> lesson = lessons.computeIfAbsent(e.module() + "." + e.lesson(),
                    k -> lessonRepository.findByModuleOrderAndLessonOrder(e.module(), e.lesson()));
            if (lesson.isEmpty()) {
                log.warn("Top 100: lesson topilmadi {}", e.key());
                continue;
            }
            Lesson l = lesson.get();
            questionRepository.findByLessonIdAndOrderNo(l.getId(), e.question()).ifPresentOrElse(
                    q -> resolved.add(new Card(e.key(), e.topic(), q.getId(), q.getText(), l.getId(), l.getTitle(),
                            l.getModule().getId(), l.getModule().getTitle())),
                    () -> log.warn("Top 100: savol topilmadi {}", e.key()));
        }
        List<Card> result = List.copyOf(resolved);
        if (!result.isEmpty()) {
            cards = result;
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Top100ItemDto> list(AuthUser user) {
        List<Card> all = cards();
        Map<Long, ReviewItem> reviews = new HashMap<>();
        for (ReviewItem r : reviewRepository.findByUserIdAndQuestionIdIn(user.id(), all.stream().map(Card::questionId).toList())) {
            reviews.put(r.getQuestion().getId(), r);
        }
        List<Top100ItemDto> result = new ArrayList<>();
        int rank = 1;
        for (Card c : all) {
            ReviewItem r = reviews.get(c.questionId());
            int attempts = r == null || r.getAttempts() == null ? 0 : r.getAttempts();
            result.add(new Top100ItemDto(rank++, c.key(), c.topic(), c.questionId(), c.text(), c.lessonId(), c.lessonTitle(),
                    c.moduleId(), c.moduleTitle(), attempts > 0 ? r.getBestScore() : null, attempts));
        }
        return result;
    }
}
