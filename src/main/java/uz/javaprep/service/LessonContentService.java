package uz.javaprep.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.ai.ContentBlockValidator;
import uz.javaprep.ai.TopicExplainer;
import uz.javaprep.dto.AnimationStep;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.dto.LessonContentDto;
import uz.javaprep.entity.Lesson;
import uz.javaprep.entity.LessonContent;
import uz.javaprep.entity.Question;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.LessonContentRepository;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.repository.QuestionRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LessonContentService {

    private final LessonContentRepository contentRepository;
    private final LessonRepository lessonRepository;
    private final QuestionRepository questionRepository;
    private final TopicExplainer explainer;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public LessonContentDto get(Long lessonId) {
        return contentRepository.findByLessonId(lessonId).map(this::toDto)
                .orElseThrow(() -> ApiException.notFound("Bu lesson uchun tushuntirish hali tayyorlanmagan"));
    }

    @Transactional(readOnly = true)
    public Optional<LessonContent> find(Long lessonId) {
        return contentRepository.findByLessonId(lessonId);
    }

    public LessonContentDto generate(Long lessonId) {
        Lesson lesson = lessonRepository.findWithModule(lessonId).orElseThrow(() -> ApiException.notFound("Lesson topilmadi"));
        String moduleTitle = lesson.getModule().getTitle();
        List<String> questions = questionRepository.findAllByLessonIdOrderByOrderNoAsc(lessonId).stream().map(Question::getText).toList();
        TopicExplainer.Generated generated = explainer.explain(moduleTitle, lesson.getTitle(), questions);
        return save(lessonId, generated.blocks(), LessonContent.STATUS_GENERATED, generated.provider(), true, null);
    }

    @Transactional
    public LessonContentDto update(Long lessonId, List<ContentBlock> blocks) {
        List<ContentBlock> normalized;
        try {
            normalized = ContentBlockValidator.normalize(blocks);
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest(ex.getMessage());
        }
        return save(lessonId, normalized, LessonContent.STATUS_EDITED, null, true, null);
    }

    @Transactional
    public LessonContentDto save(Long lessonId, List<ContentBlock> blocks, String status, String provider) {
        return save(lessonId, blocks, status, provider, false, null);
    }

    @Transactional
    public LessonContentDto importBlocks(Long lessonId, List<ContentBlock> blocks, String sourceHash) {
        return save(lessonId, blocks, LessonContent.STATUS_IMPORTED, null, false, sourceHash);
    }

    @Transactional
    public LessonContentDto save(Long lessonId, List<ContentBlock> blocks, String status, String provider, boolean editedByAdmin,
                                 String sourceHash) {
        Lesson lesson = lessonRepository.findById(lessonId).orElseThrow(() -> ApiException.notFound("Lesson topilmadi"));
        LessonContent content = contentRepository.findByLessonId(lessonId).orElse(null);
        if (content == null) {
            content = new LessonContent();
            content.setLesson(lesson);
            content.setVersion(1);
        } else {
            content.setVersion(content.getVersion() + 1);
        }
        content.setBlocks(write(blocks));
        content.setStatus(status);
        content.setProvider(provider);
        content.setEditedByAdmin(editedByAdmin);
        content.setSourceHash(sourceHash);
        content.setContentHash(hash(speechText(blocks)));
        return toDto(contentRepository.saveAndFlush(content));
    }

    @Transactional(readOnly = true)
    public List<Long> lessonsWithoutContent() {
        return contentRepository.findLessonIdsWithoutContent();
    }

    public List<ContentBlock> blocks(LessonContent content) {
        try {
            return objectMapper.readValue(content.getBlocks(), new TypeReference<List<ContentBlock>>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String speechText(List<ContentBlock> blocks) {
        StringBuilder sb = new StringBuilder();
        for (ContentBlock b : blocks) {
            if (b.title() != null) {
                sb.append(b.title()).append(".\n");
            }
            switch (b.type()) {
                case TEXT -> sb.append(b.text()).append("\n\n");
                case CODE -> {
                    if (b.caption() != null) {
                        sb.append(b.caption()).append("\n\n");
                    }
                }
                case ANIMATION -> {
                    if (b.caption() != null) {
                        sb.append(b.caption()).append("\n");
                    }
                    for (AnimationStep step : b.steps()) {
                        sb.append(step.caption()).append("\n");
                    }
                    sb.append("\n");
                }
            }
        }
        return sb.toString().strip();
    }

    public String summary(LessonContent content, int maxChars) {
        String text = speechText(blocks(content).stream().filter(b -> b.type() == ContentBlock.BlockType.TEXT).toList());
        return text.length() > maxChars ? text.substring(0, maxChars) : text;
    }

    private LessonContentDto toDto(LessonContent c) {
        return new LessonContentDto(c.getLesson().getId(), blocks(c), c.getStatus(), c.getProvider(), c.getVersion(),
                c.getContentHash(), c.getUpdatedAt(), c.isEditedByAdmin());
    }

    private String write(List<ContentBlock> blocks) {
        try {
            return objectMapper.writeValueAsString(blocks);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
