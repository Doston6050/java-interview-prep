package uz.javaprep.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.ai.AnswerEvaluator;
import uz.javaprep.ai.EvaluationResult;
import uz.javaprep.dto.AttemptDto;
import uz.javaprep.entity.AnswerAttempt;
import uz.javaprep.entity.Question;
import uz.javaprep.entity.User;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.AnswerAttemptRepository;
import uz.javaprep.repository.QuestionRepository;
import uz.javaprep.repository.UserRepository;
import uz.javaprep.security.AuthUser;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AnswerService {

    private final AnswerEvaluator evaluator;
    private final AiQuotaService quotaService;
    private final AnswerAttemptRepository attemptRepository;
    private final QuestionRepository questionRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher events;

    @Transactional
    public AttemptDto answer(AuthUser authUser, Long questionId, String answer) {
        Question question = questionRepository.findById(questionId).orElseThrow(() -> ApiException.notFound("Savol topilmadi"));
        quotaService.ensureAvailable(authUser);
        String context = question.getLesson().getModule().getTitle() + " / " + question.getLesson().getTitle();
        EvaluationResult result = evaluator.evaluate(question.getText(), answer, context);
        quotaService.record(authUser);
        AnswerAttempt attempt = save(authUser, question, null, question.getText(), answer, result);
        events.publishEvent(new AnswerEvaluatedEvent(authUser.id(), question.getId(), attempt.getId(), result.score(), false));
        return toDto(attempt, result);
    }

    @Transactional
    public AttemptDto answerFollowUp(AuthUser authUser, Long attemptId, String answer) {
        AnswerAttempt parent = attemptRepository.findByIdAndUserId(attemptId, authUser.id())
                .orElseThrow(() -> ApiException.notFound("Urinish topilmadi"));
        if (parent.getFollowUp() == null || parent.getFollowUp().isBlank()) {
            throw ApiException.badRequest("Bu urinishda qo'shimcha savol yo'q");
        }
        quotaService.ensureAvailable(authUser);
        Question question = parent.getQuestion();
        String context = "Asosiy savol: " + parent.getAskedQuestion();
        EvaluationResult result = evaluator.evaluate(parent.getFollowUp(), answer, context);
        quotaService.record(authUser);
        AnswerAttempt attempt = save(authUser, question, parent, parent.getFollowUp(), answer, result);
        events.publishEvent(new AnswerEvaluatedEvent(authUser.id(), question.getId(), attempt.getId(), result.score(), true));
        return toDto(attempt, result);
    }

    @Transactional(readOnly = true)
    public List<AttemptDto> history(AuthUser authUser, Long questionId) {
        return attemptRepository.findTop20ByUserIdAndQuestionIdOrderByCreatedAtDesc(authUser.id(), questionId).stream()
                .map(a -> toDto(a, read(a.getResult())))
                .toList();
    }

    private AnswerAttempt save(AuthUser authUser, Question question, AnswerAttempt parent, String asked, String answer, EvaluationResult result) {
        User user = userRepository.getReferenceById(authUser.id());
        AnswerAttempt attempt = new AnswerAttempt();
        attempt.setUser(user);
        attempt.setQuestion(question);
        attempt.setParent(parent);
        attempt.setAskedQuestion(asked);
        attempt.setAnswer(answer);
        attempt.setScore(result.score());
        attempt.setVerdict(result.verdict());
        attempt.setResult(write(result));
        attempt.setFollowUp(result.followUp());
        attempt.setProvider(result.provider());
        attempt.setModel(result.model());
        return attemptRepository.save(attempt);
    }

    private AttemptDto toDto(AnswerAttempt a, EvaluationResult r) {
        return new AttemptDto(a.getId(), a.getQuestion().getId(), a.getParent() == null ? null : a.getParent().getId(),
                a.getAskedQuestion(), a.getAnswer(), r.score(), r.verdict(), r.correct(), r.missing(), r.wrong(),
                r.fullAnswer(), r.code(), r.followUp(), a.getProvider(), a.getModel(), a.getCreatedAt());
    }

    private String write(EvaluationResult result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private EvaluationResult read(String json) {
        try {
            return objectMapper.readValue(json, EvaluationResult.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
