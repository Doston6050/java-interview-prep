package uz.javaprep.service;

import org.junit.jupiter.api.Test;
import uz.javaprep.entity.ReviewItem;

import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReviewAndStreakTest {

    private final Instant now = Instant.parse("2026-03-01T10:00:00Z");

    @Test
    void goodAnswersGrowTheInterval() {
        ReviewItem item = new ReviewItem();
        ReviewService.schedule(item, 9, now);
        assertThat(item.getIntervalDays()).isEqualTo(1);
        ReviewService.schedule(item, 10, now);
        assertThat(item.getIntervalDays()).isEqualTo(3);
        ReviewService.schedule(item, 10, now);
        assertThat(item.getIntervalDays()).isGreaterThan(6);
        assertThat(item.getDueAt()).isEqualTo(now.plusSeconds(86400L * item.getIntervalDays()));
        assertThat(item.getBestScore()).isEqualTo(10);
        assertThat(item.getAttempts()).isEqualTo(3);
    }

    @Test
    void badAnswerResetsRepetitionsButKeepsBestScore() {
        ReviewItem item = new ReviewItem();
        ReviewService.schedule(item, 10, now);
        ReviewService.schedule(item, 10, now);
        ReviewService.schedule(item, 2, now);
        assertThat(item.getRepetitions()).isZero();
        assertThat(item.getIntervalDays()).isEqualTo(1);
        assertThat(item.getLastScore()).isEqualTo(2);
        assertThat(item.getBestScore()).isEqualTo(10);
        assertThat(item.getEase()).isGreaterThanOrEqualTo(1.3);
    }

    @Test
    void streakCountsConsecutiveDaysEndingTodayOrYesterday() {
        LocalDate today = LocalDate.of(2026, 3, 10);
        assertThat(ProgressService.streak(List.of(), today)).isZero();
        assertThat(ProgressService.streak(List.of(d(today), d(today.minusDays(1)), d(today.minusDays(3))), today)).isEqualTo(2);
        assertThat(ProgressService.streak(List.of(d(today.minusDays(1)), d(today.minusDays(2))), today)).isEqualTo(2);
        assertThat(ProgressService.streak(List.of(d(today.minusDays(2))), today)).isZero();
    }

    private static Date d(LocalDate date) {
        return Date.valueOf(date);
    }
}
