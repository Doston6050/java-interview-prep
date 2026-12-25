package uz.javaprep.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StudyPlannerTest {

    @Test
    void studyDaysSkipChosenWeekdaysAndExcludeTheInterviewDay() {
        LocalDate monday = LocalDate.of(2027, 1, 4);
        List<LocalDate> days = StudyPlanner.studyDays(monday, monday.plusDays(7), Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
        assertThat(days).hasSize(5).allMatch(d -> d.getDayOfWeek().getValue() <= 5).doesNotContain(monday.plusDays(7));
        assertThat(StudyPlanner.studyDays(monday, monday, Set.of())).isEmpty();
    }

    @Test
    void reserveDaysGrowWithTheLengthOfThePlan() {
        assertThat(StudyPlanner.reserveDays(2)).isZero();
        assertThat(StudyPlanner.reserveDays(3)).isEqualTo(1);
        assertThat(StudyPlanner.reserveDays(6)).isEqualTo(2);
        assertThat(StudyPlanner.reserveDays(13)).isEqualTo(2);
        assertThat(StudyPlanner.reserveDays(14)).isEqualTo(3);
        assertThat(StudyPlanner.reserveDays(100)).isEqualTo(3);
    }

    @Test
    void paceAndCapacity() {
        assertThat(StudyPlanner.capacity(30)).isEqualTo(2);
        assertThat(StudyPlanner.capacity(60)).isEqualTo(4);
        assertThat(StudyPlanner.capacity(90)).isEqualTo(6);
        assertThat(StudyPlanner.perDay(187, 27)).isEqualTo(7);
        assertThat(StudyPlanner.perDay(10, 5)).isEqualTo(2);
        assertThat(StudyPlanner.perDay(0, 5)).isZero();
        assertThat(StudyPlanner.perDay(4, 0)).isEqualTo(4);
    }

    @Test
    void orderPutsTop100FirstThenFrequentLessonsThenTheRest() {
        Map<String, Long> lessons = new LinkedHashMap<>();
        lessons.put("1.1", 1L);
        lessons.put("1.2", 2L);
        lessons.put("2.1", 3L);
        lessons.put("2.2", 4L);
        lessons.put("3.1", 5L);
        List<Long> order = StudyPlanner.order(lessons, List.of("2.2", "9.9"), List.of("3.1", "2.2"));
        assertThat(order).containsExactly(4L, 5L, 1L, 2L, 3L);
    }

    @Test
    void missedLessonsRollOverAndThePlanRebalances() {
        List<Long> order = List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L);
        Set<Long> done = new HashSet<>();
        List<Long> day1 = StudyPlanner.pick(order, done, 5);
        assertThat(day1).containsExactly(1L, 2L);
        done.add(1L);
        List<Long> day2 = StudyPlanner.pick(order, done, 4);
        assertThat(day2).containsExactly(2L, 3L, 4L);
        done.addAll(day2);
        assertThat(StudyPlanner.pick(order, done, 3)).containsExactly(5L, 6L);
        done.addAll(order);
        assertThat(StudyPlanner.pick(order, done, 2)).isEmpty();
    }

    @Test
    void priorityFileListsOnlyLessonKeys() {
        List<String> keys = PlanService.loadPriorityKeys();
        assertThat(keys).hasSize(67).contains("2.3", "6.9", "3.26").allMatch(k -> k.matches("\\d+\\.\\d+"));
        assertThat(new HashSet<>(keys)).hasSize(keys.size());
    }
}
