package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.dto.PlanDto;
import uz.javaprep.dto.PlanRequest;
import uz.javaprep.dto.PlanTaskDto;
import uz.javaprep.entity.Lesson;
import uz.javaprep.entity.MockInterview;
import uz.javaprep.entity.StudyPlan;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.repository.MockInterviewRepository;
import uz.javaprep.repository.QuizResultRepository;
import uz.javaprep.repository.ReviewItemRepository;
import uz.javaprep.repository.StudyPlanRepository;
import uz.javaprep.repository.UserRepository;
import uz.javaprep.security.AuthUser;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlanService {

    public static final int TOP100_GOAL = 5;
    public static final int MAX_DAYS_AHEAD = 365;

    public record LessonRef(Long id, int moduleNo, int lessonNo, String title) {
    }

    private record Catalog(List<Long> order, Map<Long, LessonRef> lessons) {
    }

    private final StudyPlanRepository planRepository;
    private final UserRepository userRepository;
    private final LessonRepository lessonRepository;
    private final QuizResultRepository quizRepository;
    private final ReviewItemRepository reviewRepository;
    private final MockInterviewRepository mockRepository;
    private final Top100Service top100Service;
    private final Clock clock;

    @Value("${app.plan.zone:Asia/Tashkent}")
    private String zoneName;

    private volatile Catalog catalog;

    public static List<String> priorityKeys(String markdown) {
        List<String> keys = new ArrayList<>();
        for (String raw : markdown.split("\\R")) {
            String line = raw.strip();
            if (line.matches("\\d+\\.\\d+")) {
                keys.add(line);
            }
        }
        return keys;
    }

    public static List<String> loadPriorityKeys() {
        try (InputStream in = new ClassPathResource("curation/plan-priority.md").getInputStream()) {
            return priorityKeys(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Transactional
    public PlanDto get(AuthUser user) {
        return planRepository.findByUserId(user.id()).map(this::view).orElseGet(() -> PlanDto.inactive(today()));
    }

    @Transactional
    public PlanDto save(AuthUser user, PlanRequest request) {
        LocalDate today = today();
        int minutes = request.dailyMinutes();
        if (minutes != 30 && minutes != 60 && minutes != 90) {
            throw ApiException.badRequest("Kunlik vaqt 30, 60 yoki 90 daqiqa bo'lishi kerak");
        }
        LocalDate interview = request.interviewDate();
        if (!interview.isAfter(today)) {
            throw ApiException.badRequest("Intervyu sanasi bugundan keyin bo'lishi kerak");
        }
        if (interview.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw ApiException.badRequest("Intervyu sanasi bir yildan uzoq bo'lmasin");
        }
        Set<DayOfWeek> skip = EnumSet.noneOf(DayOfWeek.class);
        if (request.skipDays() != null) {
            skip.addAll(request.skipDays());
        }
        if (skip.size() == DayOfWeek.values().length) {
            throw ApiException.badRequest("Haftada kamida bitta o'qish kunini qoldiring");
        }
        if (StudyPlanner.studyDays(today, interview, skip).isEmpty()) {
            throw ApiException.badRequest("Intervyugacha o'qish kuni qolmadi: dam olish kunlarini kamaytiring");
        }
        StudyPlan plan = planRepository.findByUserId(user.id()).orElseGet(() -> {
            StudyPlan created = new StudyPlan();
            created.setUser(userRepository.getReferenceById(user.id()));
            created.setStartDate(today);
            return created;
        });
        if (plan.getStartDate().isAfter(today)) {
            plan.setStartDate(today);
        }
        plan.setInterviewDate(interview);
        plan.setDailyMinutes(minutes);
        plan.setSkipDays(skip.stream().map(DayOfWeek::name).collect(Collectors.joining(",")));
        plan.setDayDate(null);
        plan.setDayLessons("");
        plan.setCarried(0);
        return view(planRepository.save(plan));
    }

    @Transactional
    public void delete(AuthUser user) {
        planRepository.deleteByUserId(user.id());
    }

    private PlanDto view(StudyPlan plan) {
        Long userId = plan.getUser().getId();
        LocalDate today = today();
        LocalDate interview = plan.getInterviewDate();
        Set<DayOfWeek> skip = parseSkip(plan.getSkipDays());
        Catalog cat = catalog();
        Set<Long> done = new HashSet<>(quizRepository.findLessonIdsByUserId(userId));
        int total = cat.order().size();
        int doneCount = (int) cat.order().stream().filter(done::contains).count();
        int pending = total - doneCount;

        List<LocalDate> all = StudyPlanner.studyDays(plan.getStartDate(), interview, skip);
        int reserve = StudyPlanner.reserveDays(all.size());
        Set<LocalDate> reserveDates = new HashSet<>(all.subList(all.size() - reserve, all.size()));
        List<LocalDate> remaining = StudyPlanner.studyDays(today, interview, skip);
        int learningLeft = (int) remaining.stream().filter(d -> !reserveDates.contains(d)).count();
        int perDay = StudyPlanner.perDay(pending, learningLeft);
        int capacity = StudyPlanner.capacity(plan.getDailyMinutes());

        String kind;
        List<PlanTaskDto> tasks = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (!today.isBefore(interview)) {
            kind = today.equals(interview) ? "INTERVIEW" : "FINISHED";
        } else if (skip.contains(today.getDayOfWeek())) {
            kind = "REST";
        } else if (reserveDates.contains(today)) {
            kind = "REVIEW";
            tasks.addAll(reviewTasks(userId, today));
        } else {
            kind = "STUDY";
            roll(plan, today, cat.order(), done, learningLeft);
            for (Long id : ids(plan.getDayLessons())) {
                LessonRef l = cat.lessons().get(id);
                if (l != null) {
                    tasks.add(new PlanTaskDto("LESSON", l.id(), l.moduleNo(), l.lessonNo(), l.title(), done.contains(id),
                            done.contains(id) ? 1 : 0, 1));
                }
            }
            if (plan.getCarried() > 0) {
                warnings.add("Oldingi o'qish kunidan " + plan.getCarried() + " ta dars qoldi — ular bugungi rejaga qo'shildi.");
            }
        }
        if (pending > 0 && perDay > capacity && learningLeft > 0) {
            warnings.add("Sur'at sekin: intervyugacha ulgurish uchun kuniga " + perDay + " ta dars kerak, " + plan.getDailyMinutes()
                    + " daqiqa esa taxminan " + capacity + " ta darsga yetadi. Kunlik vaqtni oshiring.");
        }
        if (pending > 0 && learningLeft == 0 && !"FINISHED".equals(kind)) {
            warnings.add(pending + " ta dars o'qilmay qoldi — endi Top 100 savollarga e'tibor bering.");
        }

        long daysLeft = Math.max(0, ChronoUnit.DAYS.between(today, interview));
        long span = Math.max(1, ChronoUnit.DAYS.between(plan.getStartDate(), interview));
        long passed = Math.min(span, Math.max(0, ChronoUnit.DAYS.between(plan.getStartDate(), today)));
        return new PlanDto(true, interview, plan.getDailyMinutes(), List.copyOf(skip), today, kind, daysLeft, remaining.size(),
                total, doneCount, total == 0 ? 0 : doneCount * 100 / total, (int) (passed * 100 / span), perDay, capacity,
                warnings, tasks);
    }

    private void roll(StudyPlan plan, LocalDate today, List<Long> order, Set<Long> done, int learningLeft) {
        if (today.equals(plan.getDayDate())) {
            return;
        }
        int carried = plan.getDayDate() == null ? 0 : (int) ids(plan.getDayLessons()).stream().filter(id -> !done.contains(id)).count();
        List<Long> todays = StudyPlanner.pick(order, done, learningLeft);
        plan.setDayDate(today);
        plan.setDayLessons(todays.stream().map(String::valueOf).collect(Collectors.joining(",")));
        plan.setCarried(carried);
    }

    private List<PlanTaskDto> reviewTasks(Long userId, LocalDate today) {
        Instant from = today.atStartOfDay(zone()).toInstant();
        List<Long> questionIds = top100Service.cards().stream().map(Top100Service.Card::questionId).toList();
        int reviewed = questionIds.isEmpty() ? 0 : (int) Math.min(TOP100_GOAL, reviewRepository.countTouchedSince(userId, questionIds, from));
        int mocks = (int) Math.min(1, mockRepository.countByUserIdAndStatusAndFinishedAtGreaterThanEqual(userId, MockInterview.FINISHED, from));
        return List.of(
                new PlanTaskDto("TOP100", null, null, null, "Top 100 dan kamida " + TOP100_GOAL + " ta savolga javob bering",
                        reviewed >= TOP100_GOAL, reviewed, TOP100_GOAL),
                new PlanTaskDto("MOCK", null, null, null, "Mock intervyuni oxirigacha topshiring", mocks >= 1, mocks, 1));
    }

    private Catalog catalog() {
        Catalog current = catalog;
        if (current != null) {
            return current;
        }
        Map<String, Long> byKey = new LinkedHashMap<>();
        Map<Long, LessonRef> lessons = new LinkedHashMap<>();
        for (Lesson l : lessonRepository.findAllOrdered()) {
            int moduleNo = l.getModule().getOrderNo();
            byKey.put(moduleNo + "." + l.getOrderNo(), l.getId());
            lessons.put(l.getId(), new LessonRef(l.getId(), moduleNo, l.getOrderNo(), l.getTitle()));
        }
        Set<String> top = new LinkedHashSet<>();
        for (Top100Service.Entry e : Top100Service.load()) {
            top.add(e.module() + "." + e.lesson());
        }
        Catalog built = new Catalog(StudyPlanner.order(byKey, top, loadPriorityKeys()), lessons);
        if (!lessons.isEmpty()) {
            catalog = built;
        }
        return built;
    }

    private static Set<DayOfWeek> parseSkip(String value) {
        Set<DayOfWeek> skip = EnumSet.noneOf(DayOfWeek.class);
        if (value != null && !value.isBlank()) {
            Arrays.stream(value.split(",")).map(String::strip).filter(s -> !s.isEmpty()).map(DayOfWeek::valueOf).forEach(skip::add);
        }
        return skip;
    }

    private static List<Long> ids(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(",")).map(String::strip).filter(s -> !s.isEmpty()).map(Long::valueOf).toList();
    }

    private ZoneId zone() {
        return ZoneId.of(zoneName);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(zone()));
    }
}
