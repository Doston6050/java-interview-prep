package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.ai.AiMessage;
import uz.javaprep.ai.AiRole;
import uz.javaprep.ai.TutorAgent;
import uz.javaprep.dto.TutorMessageDto;
import uz.javaprep.entity.Lesson;
import uz.javaprep.entity.Question;
import uz.javaprep.entity.TutorMessage;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.repository.QuestionRepository;
import uz.javaprep.repository.TutorMessageRepository;
import uz.javaprep.repository.UserRepository;
import uz.javaprep.security.AuthUser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TutorService {

    private static final int HISTORY = 10;

    private final TutorAgent agent;
    private final AiQuotaService quotaService;
    private final TutorMessageRepository messageRepository;
    private final LessonRepository lessonRepository;
    private final QuestionRepository questionRepository;
    private final UserRepository userRepository;
    private final LessonContentService contentService;

    @Transactional
    public List<TutorMessageDto> ask(AuthUser user, Long lessonId, Long questionId, String message) {
        Lesson lesson = lessonRepository.findById(lessonId).orElseThrow(() -> ApiException.notFound("Lesson topilmadi"));
        Question question = null;
        if (questionId != null) {
            question = questionRepository.findById(questionId)
                    .filter(q -> q.getLesson().getId().equals(lessonId))
                    .orElseThrow(() -> ApiException.badRequest("Savol shu lessonga tegishli emas"));
        }
        quotaService.ensureAvailable(user);
        List<TutorMessage> recent = new ArrayList<>(messageRepository.findByUserIdAndLessonIdOrderByCreatedAtDescIdDesc(
                user.id(), lessonId, PageRequest.of(0, HISTORY)));
        Collections.reverse(recent);
        List<AiMessage> history = recent.stream()
                .map(m -> new AiMessage(AiRole.valueOf(m.getRole()), m.getContent()))
                .toList();
        String summary = contentService.find(lessonId).map(c -> contentService.summary(c, 3000)).orElse("");
        String reply = agent.reply(lesson.getModule().getTitle() + " / " + lesson.getTitle(), summary,
                question == null ? null : question.getText(), history, message);
        quotaService.record(user);
        TutorMessage userMessage = save(user, lesson, question, AiRole.USER, message);
        TutorMessage assistantMessage = save(user, lesson, question, AiRole.ASSISTANT, reply);
        return List.of(toDto(userMessage), toDto(assistantMessage));
    }

    @Transactional(readOnly = true)
    public List<TutorMessageDto> history(AuthUser user, Long lessonId) {
        List<TutorMessage> list = new ArrayList<>(messageRepository.findByUserIdAndLessonIdOrderByCreatedAtDescIdDesc(
                user.id(), lessonId, PageRequest.of(0, 100)));
        Collections.reverse(list);
        return list.stream().map(this::toDto).toList();
    }

    @Transactional
    public void clear(AuthUser user, Long lessonId) {
        messageRepository.deleteByUserAndLesson(user.id(), lessonId);
    }

    private TutorMessage save(AuthUser user, Lesson lesson, Question question, AiRole role, String content) {
        TutorMessage m = new TutorMessage();
        m.setUser(userRepository.getReferenceById(user.id()));
        m.setLesson(lesson);
        m.setQuestion(question);
        m.setRole(role.name());
        m.setContent(content);
        return messageRepository.saveAndFlush(m);
    }

    private TutorMessageDto toDto(TutorMessage m) {
        return new TutorMessageDto(m.getId(), m.getRole(), m.getContent(), m.getQuestion() == null ? null : m.getQuestion().getId(), m.getCreatedAt());
    }
}
