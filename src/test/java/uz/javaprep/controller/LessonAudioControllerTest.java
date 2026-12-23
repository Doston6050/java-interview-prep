package uz.javaprep.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uz.javaprep.TestAuth;
import uz.javaprep.TestcontainersConfiguration;
import uz.javaprep.dto.ContentBlock;
import uz.javaprep.entity.LessonContent;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.service.LessonContentService;
import uz.javaprep.tts.TtsProvider;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LessonAudioControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private LessonContentService contentService;

    @MockitoBean
    private TtsProvider ttsProvider;

    @Test
    void audioIsGeneratedOnceAndRegeneratedWhenContentChanges() throws Exception {
        when(ttsProvider.isConfigured()).thenReturn(true);
        when(ttsProvider.name()).thenReturn("fake");
        when(ttsProvider.synthesize(anyString(), anyString())).thenReturn(new byte[]{9, 8, 7});
        long lessonId = lessonRepository.findAll().get(7).getId();
        String auth = TestAuth.registerUser(mvc, om);

        mvc.perform(get("/api/lessons/" + lessonId + "/audio").header("Authorization", auth)).andExpect(status().isNotFound());

        contentService.save(lessonId, List.of(
                new ContentBlock(ContentBlock.BlockType.TEXT, null, "Birinchi **matn**", null, null, null, null),
                new ContentBlock(ContentBlock.BlockType.CODE, null, null, "java", "SECRET_CODE();", "Kod izohi", null)),
                LessonContent.STATUS_EDITED, null);

        mvc.perform(get("/api/lessons/" + lessonId + "/audio/status").header("Authorization", auth))
                .andExpect(jsonPath("$.ready").value(false))
                .andExpect(jsonPath("$.canGenerate").value(true));

        mvc.perform(get("/api/lessons/" + lessonId + "/audio").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(content().contentType("audio/mpeg"))
                .andExpect(content().bytes(new byte[]{9, 8, 7}));
        mvc.perform(get("/api/lessons/" + lessonId + "/audio").header("Authorization", auth)).andExpect(status().isOk());
        verify(ttsProvider, times(1)).synthesize(argThat(t -> t.contains("Birinchi matn") && !t.contains("Kod izohi") && !t.contains("SECRET_CODE")), eq("zamira"));

        mvc.perform(get("/api/lessons/" + lessonId + "/audio/status").header("Authorization", auth))
                .andExpect(jsonPath("$.ready").value(true));

        contentService.save(lessonId, List.of(new ContentBlock(ContentBlock.BlockType.TEXT, null, "Yangilangan matn", null, null, null, null)),
                LessonContent.STATUS_EDITED, null);
        mvc.perform(get("/api/lessons/" + lessonId + "/audio").header("Authorization", auth)).andExpect(status().isOk());
        verify(ttsProvider, times(2)).synthesize(anyString(), eq("zamira"));

        mvc.perform(get("/api/lessons/" + lessonId + "/audio").param("voice", "robot").header("Authorization", auth))
                .andExpect(status().isBadRequest());
    }
}
