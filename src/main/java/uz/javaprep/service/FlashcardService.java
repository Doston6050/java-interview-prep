package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.dto.FlashcardDto;
import uz.javaprep.entity.LessonContent;
import uz.javaprep.entity.Question;
import uz.javaprep.entity.ReviewItem;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.QuestionRepository;
import uz.javaprep.repository.ReviewItemRepository;
import uz.javaprep.security.AuthUser;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class FlashcardService {

    public static final int DUE_LIMIT = 50;

    private record Answers(int hash, Map<Integer, String> byOrder) {
    }

    private final QuestionRepository questionRepository;
    private final ReviewItemRepository reviewRepository;
    private final LessonContentService contentService;
    private final Top100Service top100Service;
    private final Clock clock;
    private final Map<Long, Answers> cache = new ConcurrentHashMap<>();

    @Transactional(readOnly = true)
    public List<FlashcardDto> deck(AuthUser user, String type, Long id) {
        List<Question> questions = switch (type == null ? "" : type) {
            case "top100" -> ordered(top100Service.cards().stream().map(Top100Service.Card::questionId).toList());
            case "due" -> ordered(reviewRepository.findDue(user.id(), clock.instant(), PageRequest.of(0, DUE_LIMIT)).stream()
                    .map(r -> r.getQuestion().getId()).toList());
            case "module" -> questionRepository.findWithLessonByModuleId(require(id));
            case "lesson" -> questionRepository.findWithLessonByLessonId(require(id));
            default -> throw ApiException.badRequest("Noma'lum to'plam: " + type);
        };
        Map<Long, ReviewItem> reviews = new HashMap<>();
        if (!questions.isEmpty()) {
            for (ReviewItem r : reviewRepository.findByUserIdAndQuestionIdIn(user.id(), questions.stream().map(Question::getId).toList())) {
                reviews.put(r.getQuestion().getId(), r);
            }
        }
        Map<Long, Map<Integer, String>> answers = new HashMap<>();
        List<FlashcardDto> result = new ArrayList<>();
        for (Question q : questions) {
            Map<Integer, String> lessonAnswers = answers.computeIfAbsent(q.getLesson().getId(), this::answers);
            ReviewItem r = reviews.get(q.getId());
            result.add(new FlashcardDto(q.getId(), q.getText(), lessonAnswers.get(q.getOrderNo()), q.getLesson().getId(),
                    q.getLesson().getTitle(), q.getLesson().getModule().getId(), q.getLesson().getModule().getTitle(),
                    r == null ? null : r.getIntervalDays(), r == null ? null : r.getDueAt()));
        }
        return result;
    }

    private Long require(Long id) {
        if (id == null) {
            throw ApiException.badRequest("id kerak");
        }
        return id;
    }

    private List<Question> ordered(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Question> byId = new LinkedHashMap<>();
        for (Question q : questionRepository.findWithLessonByIdIn(ids)) {
            byId.put(q.getId(), q);
        }
        return ids.stream().map(byId::get).filter(q -> q != null).toList();
    }

    private Map<Integer, String> answers(Long lessonId) {
        Optional<LessonContent> content = contentService.find(lessonId);
        if (content.isEmpty()) {
            return Map.of();
        }
        String raw = content.get().getBlocks();
        int hash = raw == null ? 0 : raw.hashCode();
        Answers cached = cache.get(lessonId);
        if (cached != null && cached.hash() == hash) {
            return cached.byOrder();
        }
        List<ContentBlock> blocks = contentService.blocks(content.get());
        List<Question> lessonQuestions = questionRepository.findAllByLessonIdOrderByOrderNoAsc(lessonId);
        Map<Integer, String> byOrder = new HashMap<>();
        for (int i = 0; i < lessonQuestions.size(); i++) {
            Question q = lessonQuestions.get(i);
            AnswerExtractor.Match m = AnswerExtractor.find(blocks, q.getText(), i, lessonQuestions.size());
            if (m != null) {
                byOrder.put(q.getOrderNo(), m.text());
            }
        }
        Map<Integer, String> frozen = Map.copyOf(byOrder);
        cache.put(lessonId, new Answers(hash, frozen));
        return frozen;
    }
}
