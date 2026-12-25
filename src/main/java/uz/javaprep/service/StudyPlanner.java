package uz.javaprep.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class StudyPlanner {

    public static final int MINUTES_PER_LESSON = 15;

    private StudyPlanner() {
    }

    public static List<LocalDate> studyDays(LocalDate from, LocalDate toExclusive, Set<DayOfWeek> skip) {
        List<LocalDate> days = new ArrayList<>();
        for (LocalDate d = from; d.isBefore(toExclusive); d = d.plusDays(1)) {
            if (!skip.contains(d.getDayOfWeek())) {
                days.add(d);
            }
        }
        return days;
    }

    public static int reserveDays(int studyDays) {
        if (studyDays >= 14) {
            return 3;
        }
        if (studyDays >= 6) {
            return 2;
        }
        return studyDays >= 3 ? 1 : 0;
    }

    public static int capacity(int dailyMinutes) {
        return Math.max(1, dailyMinutes / MINUTES_PER_LESSON);
    }

    public static int perDay(int pending, int learningDaysLeft) {
        if (pending <= 0) {
            return 0;
        }
        if (learningDaysLeft <= 0) {
            return pending;
        }
        return (pending + learningDaysLeft - 1) / learningDaysLeft;
    }

    public static List<Long> order(Map<String, Long> lessonsByKey, Collection<String> first, Collection<String> second) {
        Set<Long> result = new LinkedHashSet<>();
        for (String key : first) {
            Long id = lessonsByKey.get(key);
            if (id != null) {
                result.add(id);
            }
        }
        for (String key : second) {
            Long id = lessonsByKey.get(key);
            if (id != null) {
                result.add(id);
            }
        }
        result.addAll(lessonsByKey.values());
        return List.copyOf(result);
    }

    public static List<Long> pick(List<Long> ordered, Set<Long> done, int learningDaysLeft) {
        List<Long> pending = ordered.stream().filter(id -> !done.contains(id)).toList();
        return pending.subList(0, Math.min(pending.size(), perDay(pending.size(), learningDaysLeft)));
    }
}
