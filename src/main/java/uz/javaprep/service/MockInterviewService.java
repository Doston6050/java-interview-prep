package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.dto.AttemptDto;
import uz.javaprep.dto.MockInterviewDto;
import uz.javaprep.dto.MockQuestionDto;
import uz.javaprep.entity.CourseModule;
import uz.javaprep.entity.MockInterview;
import uz.javaprep.entity.MockInterviewQuestion;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.CourseModuleRepository;
import uz.javaprep.repository.MockInterviewRepository;
import uz.javaprep.repository.QuestionRepository;
import uz.javaprep.repository.UserRepository;
import uz.javaprep.security.AuthUser;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class MockInterviewService {

    private final MockInterviewRepository repository;
    private final QuestionRepository questionRepository;
    private final CourseModuleRepository moduleRepository;
    private final UserRepository userRepository;
    private final AnswerService answerService;
    private final Clock clock;

    @Transactional
    public MockInterviewDto start(AuthUser user, Long moduleId, Integer requestedCount) {
        int count = requestedCount == null ? 5 : requestedCount;
        CourseModule module = null;
        List<Long> ids;
        if (moduleId != null) {
            module = moduleRepository.findById(moduleId).orElseThrow(() -> ApiException.notFound("Modul topilmadi"));
            ids = new ArrayList<>(questionRepository.findIdsByModuleId(moduleId));
        } else {
            ids = new ArrayList<>(questionRepository.findAllIds());
        }
        if (ids.isEmpty()) {
            throw ApiException.notFound("Savollar topilmadi");
        }
        Collections.shuffle(ids);
        List<Long> picked = ids.subList(0, Math.min(count, ids.size()));
        MockInterview interview = new MockInterview();
        interview.setUser(userRepository.getReferenceById(user.id()));
        interview.setModule(module);
        interview.setQuestionCount(picked.size());
        int order = 0;
        for (Long id : picked) {
            MockInterviewQuestion q = new MockInterviewQuestion();
            q.setInterview(interview);
            q.setQuestion(questionRepository.getReferenceById(id));
            q.setOrderNo(++order);
            interview.getQuestions().add(q);
        }
        return toDto(repository.saveAndFlush(interview));
    }

    @Transactional(readOnly = true)
    public MockInterviewDto get(AuthUser user, Long id) {
        return toDto(find(user, id));
    }

    @Transactional(readOnly = true)
    public List<MockInterviewDto> list(AuthUser user) {
        return repository.findTop20ByUserIdOrderByCreatedAtDesc(user.id()).stream().map(this::toDto).toList();
    }

    @Transactional
    public AttemptDto answer(AuthUser user, Long id, int orderNo, String answer) {
        MockInterview interview = find(user, id);
        if (!MockInterview.IN_PROGRESS.equals(interview.getStatus())) {
            throw ApiException.badRequest("Intervyu yakunlangan");
        }
        MockInterviewQuestion q = interview.getQuestions().stream().filter(x -> x.getOrderNo() == orderNo).findFirst()
                .orElseThrow(() -> ApiException.notFound("Savol topilmadi"));
        if (q.getAttemptId() != null) {
            throw ApiException.conflict("Bu savolga allaqachon javob berilgan");
        }
        AttemptDto attempt = answerService.answer(user, q.getQuestion().getId(), answer);
        q.setAttemptId(attempt.id());
        q.setScore(attempt.score());
        return attempt;
    }

    @Transactional
    public MockInterviewDto finish(AuthUser user, Long id) {
        MockInterview interview = find(user, id);
        if (MockInterview.IN_PROGRESS.equals(interview.getStatus())) {
            int sum = interview.getQuestions().stream().map(MockInterviewQuestion::getScore).filter(Objects::nonNull).mapToInt(Integer::intValue).sum();
            interview.setTotalScore((int) Math.round(sum * 10.0 / interview.getQuestionCount()));
            interview.setStatus(MockInterview.FINISHED);
            interview.setFinishedAt(clock.instant());
        }
        return toDto(interview);
    }

    private MockInterview find(AuthUser user, Long id) {
        return repository.findByIdAndUserId(id, user.id()).orElseThrow(() -> ApiException.notFound("Intervyu topilmadi"));
    }

    private MockInterviewDto toDto(MockInterview m) {
        List<MockQuestionDto> questions = m.getQuestions().stream()
                .map(q -> new MockQuestionDto(q.getOrderNo(), q.getQuestion().getId(), q.getQuestion().getText(),
                        q.getAttemptId() != null, q.getScore(), q.getAttemptId()))
                .toList();
        return new MockInterviewDto(m.getId(), m.getModule() == null ? null : m.getModule().getId(),
                m.getModule() == null ? null : m.getModule().getTitle(), m.getStatus(), m.getQuestionCount(), m.getTotalScore(),
                m.getCreatedAt(), m.getFinishedAt(), questions);
    }
}
