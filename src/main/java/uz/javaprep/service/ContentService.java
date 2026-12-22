package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.dto.LessonDetailDto;
import uz.javaprep.dto.LessonSummaryDto;
import uz.javaprep.dto.ModuleDetailDto;
import uz.javaprep.dto.ModuleSummaryDto;
import uz.javaprep.dto.QuestionDetailDto;
import uz.javaprep.entity.CourseModule;
import uz.javaprep.entity.Lesson;
import uz.javaprep.entity.Question;
import uz.javaprep.exception.ApiException;
import uz.javaprep.mapper.ContentMapper;
import uz.javaprep.repository.CourseModuleRepository;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.repository.QuestionRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class ContentService {

    private final CourseModuleRepository moduleRepository;
    private final LessonRepository lessonRepository;
    private final QuestionRepository questionRepository;
    private final ContentMapper mapper;

    @Transactional(readOnly = true)
    public List<ModuleSummaryDto> listModules() {
        Map<Long, Long> lessons = toMap(lessonRepository.countGroupedByModule());
        Map<Long, Long> questions = toMap(questionRepository.countGroupedByModule());
        return moduleRepository.findAllByOrderByOrderNoAsc().stream()
                .map(m -> new ModuleSummaryDto(m.getId(), m.getOrderNo(), m.getTitle(),
                        lessons.getOrDefault(m.getId(), 0L), questions.getOrDefault(m.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public ModuleDetailDto getModule(Long id) {
        CourseModule module = moduleRepository.findById(id).orElseThrow(() -> ApiException.notFound("Modul topilmadi"));
        Map<Long, Long> counts = toMap(questionRepository.countGroupedByLessonForModule(id));
        List<LessonSummaryDto> lessons = lessonRepository.findAllByModuleIdOrderByOrderNoAsc(id).stream()
                .map(l -> new LessonSummaryDto(l.getId(), l.getOrderNo(), l.getTitle(), counts.getOrDefault(l.getId(), 0L)))
                .toList();
        return new ModuleDetailDto(module.getId(), module.getOrderNo(), module.getTitle(), lessons);
    }

    @Transactional(readOnly = true)
    public LessonDetailDto getLesson(Long id) {
        Lesson lesson = getLessonEntity(id);
        CourseModule module = lesson.getModule();
        List<Lesson> siblings = lessonRepository.findAllByModuleIdOrderByOrderNoAsc(module.getId());
        Long prev = null;
        Long next = null;
        for (int i = 0; i < siblings.size(); i++) {
            if (siblings.get(i).getId().equals(id)) {
                prev = i > 0 ? siblings.get(i - 1).getId() : null;
                next = i < siblings.size() - 1 ? siblings.get(i + 1).getId() : null;
                break;
            }
        }
        return new LessonDetailDto(lesson.getId(), lesson.getOrderNo(), lesson.getTitle(), module.getId(), module.getTitle(),
                prev, next, mapper.toDtos(questionRepository.findAllByLessonIdOrderByOrderNoAsc(id)));
    }

    @Transactional(readOnly = true)
    public QuestionDetailDto getQuestion(Long id) {
        return mapper.toDetail(getQuestionEntity(id));
    }

    @Transactional(readOnly = true)
    public QuestionDetailDto randomQuestion(Long moduleId) {
        List<Long> ids = moduleId == null ? questionRepository.findAllIds() : questionRepository.findIdsByModuleId(moduleId);
        if (ids.isEmpty()) {
            throw ApiException.notFound("Savollar topilmadi");
        }
        return getQuestion(ids.get(ThreadLocalRandom.current().nextInt(ids.size())));
    }

    @Transactional(readOnly = true)
    public Lesson getLessonEntity(Long id) {
        return lessonRepository.findById(id).orElseThrow(() -> ApiException.notFound("Lesson topilmadi"));
    }

    @Transactional(readOnly = true)
    public Question getQuestionEntity(Long id) {
        return questionRepository.findById(id).orElseThrow(() -> ApiException.notFound("Savol topilmadi"));
    }

    private Map<Long, Long> toMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((Long) row[0], (Long) row[1]);
        }
        return map;
    }
}
