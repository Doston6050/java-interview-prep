package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.dto.FlashcardRating;
import uz.javaprep.dto.FlashcardRatingDto;
import uz.javaprep.dto.ReviewItemDto;
import uz.javaprep.exception.ApiException;
import uz.javaprep.entity.ReviewItem;
import uz.javaprep.repository.QuestionRepository;
import uz.javaprep.repository.ReviewItemRepository;
import uz.javaprep.repository.UserRepository;
import uz.javaprep.security.AuthUser;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewItemRepository repository;
    private final UserRepository userRepository;
    private final QuestionRepository questionRepository;
    private final Clock clock;

    @EventListener
    @Transactional
    public void onAnswer(AnswerEvaluatedEvent event) {
        if (event.followUp()) {
            return;
        }
        ReviewItem item = repository.findByUserIdAndQuestionId(event.userId(), event.questionId()).orElseGet(() -> {
            ReviewItem r = new ReviewItem();
            r.setUser(userRepository.getReferenceById(event.userId()));
            r.setQuestion(questionRepository.getReferenceById(event.questionId()));
            r.setBestScore(0);
            return r;
        });
        schedule(item, event.score(), clock.instant());
        repository.save(item);
    }

    static void schedule(ReviewItem item, int score, Instant now) {
        advance(item, Math.round(score / 2.0f), now);
        item.setLastScore(score);
        item.setBestScore(Math.max(item.getBestScore() == null ? 0 : item.getBestScore(), score));
        item.setAttempts((item.getAttempts() == null ? 0 : item.getAttempts()) + 1);
    }

    static void advance(ReviewItem item, int quality, Instant now) {
        int repetitions = item.getRepetitions() == null ? 0 : item.getRepetitions();
        int interval = item.getIntervalDays() == null ? 0 : item.getIntervalDays();
        double ease = item.getEase() == null ? 2.5 : item.getEase();
        if (quality < 3) {
            repetitions = 0;
            interval = 1;
        } else {
            repetitions++;
            if (repetitions == 1) {
                interval = 1;
            } else if (repetitions == 2) {
                interval = 3;
            } else {
                interval = (int) Math.round(interval * ease);
            }
        }
        ease = Math.max(1.3, ease + 0.1 - (5 - quality) * (0.08 + (5 - quality) * 0.02));
        item.setRepetitions(repetitions);
        item.setIntervalDays(interval);
        item.setEase(ease);
        item.setDueAt(now.plus(Duration.ofDays(interval)));
    }

    @Transactional
    public FlashcardRatingDto rate(AuthUser user, Long questionId, FlashcardRating rating) {
        if (!questionRepository.existsById(questionId)) {
            throw ApiException.notFound("Savol topilmadi");
        }
        ReviewItem item = repository.findByUserIdAndQuestionId(user.id(), questionId).orElseGet(() -> {
            ReviewItem r = new ReviewItem();
            r.setUser(userRepository.getReferenceById(user.id()));
            r.setQuestion(questionRepository.getReferenceById(questionId));
            r.setLastScore(0);
            r.setBestScore(0);
            r.setAttempts(0);
            return r;
        });
        advance(item, rating.quality(), clock.instant());
        repository.save(item);
        return new FlashcardRatingDto(questionId, item.getIntervalDays(), item.getDueAt());
    }

    @Transactional(readOnly = true)
    public List<ReviewItemDto> due(AuthUser user, int limit) {
        return repository.findDue(user.id(), clock.instant(), PageRequest.of(0, Math.max(1, Math.min(limit, 100)))).stream()
                .map(r -> new ReviewItemDto(r.getQuestion().getId(), r.getQuestion().getText(),
                        r.getQuestion().getLesson().getId(), r.getQuestion().getLesson().getTitle(),
                        r.getQuestion().getLesson().getModule().getId(), r.getQuestion().getLesson().getModule().getTitle(),
                        r.getLastScore(), r.getBestScore(), r.getAttempts(), r.getIntervalDays(), r.getDueAt()))
                .toList();
    }
}
