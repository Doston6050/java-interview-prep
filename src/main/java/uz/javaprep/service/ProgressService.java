package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.dto.DailyActivityDto;
import uz.javaprep.dto.ModuleSummaryDto;
import uz.javaprep.dto.ProgressDto;
import uz.javaprep.dto.QuestionScoreDto;
import uz.javaprep.dto.StatsDto;
import uz.javaprep.repository.AnswerAttemptRepository;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.repository.QuestionRepository;
import uz.javaprep.repository.QuizResultRepository;
import uz.javaprep.repository.ReviewItemRepository;
import uz.javaprep.security.AuthUser;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ProgressService {

    private final ReviewItemRepository reviewRepository;
    private final QuizResultRepository quizRepository;
    private final AnswerAttemptRepository attemptRepository;
    private final QuestionRepository questionRepository;
    private final LessonRepository lessonRepository;
    private final ContentService contentService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<ProgressDto> modules(AuthUser user) {
        Map<Long, Object[]> rows = index(reviewRepository.moduleProgress(user.id()));
        List<ProgressDto> result = new ArrayList<>();
        for (ModuleSummaryDto m : contentService.listModules()) {
            result.add(progress(m.id(), m.orderNo(), m.title(), m.questionCount(), rows.get(m.id())));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<ProgressDto> lessons(AuthUser user, Long moduleId) {
        Map<Long, Object[]> rows = index(reviewRepository.lessonProgress(user.id(), moduleId));
        Map<Long, Long> totals = new HashMap<>();
        for (Object[] row : questionRepository.countGroupedByLessonForModule(moduleId)) {
            totals.put((Long) row[0], (Long) row[1]);
        }
        return lessonRepository.findAllByModuleIdOrderByOrderNoAsc(moduleId).stream()
                .map(l -> progress(l.getId(), l.getOrderNo(), l.getTitle(), totals.getOrDefault(l.getId(), 0L), rows.get(l.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<QuestionScoreDto> questionScores(AuthUser user, Long lessonId) {
        return reviewRepository.questionScores(user.id(), lessonId).stream()
                .map(r -> new QuestionScoreDto((Long) r[0], ((Number) r[1]).intValue()))
                .toList();
    }

    @Transactional(readOnly = true)
    public StatsDto stats(AuthUser user) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        List<DailyActivityDto> activity = new ArrayList<>();
        Map<LocalDate, DailyActivityDto> byDay = new HashMap<>();
        for (Object[] row : attemptRepository.dailyActivity(user.id(), clock.instant().minus(Duration.ofDays(30)))) {
            LocalDate d = ((Date) row[0]).toLocalDate();
            byDay.put(d, new DailyActivityDto(d, ((Number) row[1]).longValue(), round(toDouble(row[2]))));
        }
        for (int i = 13; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            activity.add(byDay.getOrDefault(d, new DailyActivityDto(d, 0, 0)));
        }
        long total = questionRepository.count();
        return new StatsDto(
                attemptRepository.countByUserId(user.id()),
                byDay.containsKey(today) ? byDay.get(today).attempts() : 0,
                reviewRepository.countByUserIdAndAttemptsGreaterThan(user.id(), 0),
                reviewRepository.countByUserIdAndBestScoreGreaterThanEqual(user.id(), 8),
                total,
                round(attemptRepository.averageScore(user.id())),
                streak(attemptRepository.activeDays(user.id()), today),
                reviewRepository.countByUserIdAndDueAtLessThanEqual(user.id(), clock.instant()),
                activity,
                quizRepository.countByUserId(user.id()),
                quizRepository.countPerfect(user.id()));
    }

    static int streak(List<Date> days, LocalDate today) {
        if (days.isEmpty()) {
            return 0;
        }
        LocalDate expected = days.get(0).toLocalDate();
        if (expected.isBefore(today.minusDays(1))) {
            return 0;
        }
        int streak = 0;
        for (Date day : days) {
            if (!day.toLocalDate().equals(expected)) {
                break;
            }
            streak++;
            expected = expected.minusDays(1);
        }
        return streak;
    }

    private ProgressDto progress(Long id, Integer orderNo, String title, long total, Object[] row) {
        long answered = row == null ? 0 : ((Number) row[1]).longValue();
        double avg = row == null ? 0 : round(toDouble(row[2]));
        long mastered = row == null || row[3] == null ? 0 : ((Number) row[3]).longValue();
        int percent = total == 0 ? 0 : (int) Math.round(mastered * 100.0 / total);
        return new ProgressDto(id, orderNo, title, total, answered, mastered, avg, percent);
    }

    private Map<Long, Object[]> index(List<Object[]> rows) {
        Map<Long, Object[]> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((Long) row[0], row);
        }
        return map;
    }

    private static double toDouble(Object o) {
        if (o == null) {
            return 0;
        }
        if (o instanceof BigDecimal bd) {
            return bd.doubleValue();
        }
        return ((Number) o).doubleValue();
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
