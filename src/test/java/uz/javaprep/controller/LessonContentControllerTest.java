package uz.javaprep.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uz.javaprep.TestAuth;
import uz.javaprep.TestcontainersConfiguration;
import uz.javaprep.ai.AiRequest;
import uz.javaprep.ai.AiResponse;
import uz.javaprep.ai.FallbackAiRouter;
import uz.javaprep.ai.TopicExplainerTest;
import uz.javaprep.repository.LessonRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LessonContentControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @Autowired
    private LessonRepository lessonRepository;

    @MockitoBean
    private FallbackAiRouter router;

    @Test
    void adminGeneratesAndEditsContentUsersReadIt() throws Exception {
        when(router.complete(any())).thenAnswer(inv -> {
            AiRequest r = inv.getArgument(0);
            return new AiResponse(r.jsonOutput() ? TopicExplainerTest.VALID : "Oddiy tushuntirish", "fake", "m");
        });
        long lessonId = lessonRepository.findAll().get(3).getId();
        String admin = TestAuth.loginAdmin(mvc, om);
        String user = TestAuth.registerUser(mvc, om);

        mvc.perform(get("/api/lessons/" + lessonId + "/content").header("Authorization", user)).andExpect(status().isNotFound());
        mvc.perform(post("/api/admin/lessons/" + lessonId + "/content/generate").header("Authorization", user)).andExpect(status().isForbidden());

        JsonNode generated = om.readTree(mvc.perform(post("/api/admin/lessons/" + lessonId + "/content/generate").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GENERATED"))
                .andExpect(jsonPath("$.blocks[2].type").value("ANIMATION"))
                .andReturn().getResponse().getContentAsString());

        mvc.perform(get("/api/lessons/" + lessonId + "/content").header("Authorization", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocks.length()").value(3))
                .andExpect(jsonPath("$.blocks[1].language").value("java"));

        mvc.perform(put("/api/admin/lessons/" + lessonId + "/content").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"blocks\":[{\"type\":\"CODE\",\"code\":\"x\"}]}"))
                .andExpect(status().isBadRequest());

        JsonNode edited = om.readTree(mvc.perform(put("/api/admin/lessons/" + lessonId + "/content").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"blocks\":[{\"type\":\"TEXT\",\"text\":\"Yangi matn\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EDITED"))
                .andExpect(jsonPath("$.version").value(2))
                .andReturn().getResponse().getContentAsString());
        assertThat(edited.get("contentHash").asText()).isNotEqualTo(generated.get("contentHash").asText());
    }

    @Test
    void tutorChatKeepsHistoryPerUserAndCanBeCleared() throws Exception {
        when(router.complete(any())).thenReturn(new AiResponse("Stack bu metod chaqiruvlari uchun xotira.", "fake", "m"));
        long lessonId = lessonRepository.findAll().get(5).getId();
        String user = TestAuth.registerUser(mvc, om);
        String other = TestAuth.registerUser(mvc, om);

        mvc.perform(post("/api/lessons/" + lessonId + "/tutor").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"Stack nima, tushunmadim\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].role").value("USER"))
                .andExpect(jsonPath("$[1].role").value("ASSISTANT"));

        mvc.perform(get("/api/lessons/" + lessonId + "/tutor").header("Authorization", user))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/lessons/" + lessonId + "/tutor").header("Authorization", other))
                .andExpect(jsonPath("$.length()").value(0));

        long foreignQuestion = lessonRepository.findAll().get(0).getId().equals(lessonId) ? -1 : 1;
        mvc.perform(post("/api/lessons/" + lessonId + "/tutor").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"x\",\"questionId\":" + foreignQuestion + "}"))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/lessons/" + lessonId + "/tutor").header("Authorization", user)).andExpect(status().isNoContent());
        mvc.perform(get("/api/lessons/" + lessonId + "/tutor").header("Authorization", user))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void generateMissingRunsInBackground() throws Exception {
        when(router.complete(any())).thenReturn(new AiResponse(TopicExplainerTest.VALID, "fake", "m"));
        String admin = TestAuth.loginAdmin(mvc, om);
        mvc.perform(post("/api/admin/content/generate-missing").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.running").value(true));
        JsonNode state = null;
        for (int i = 0; i < 300; i++) {
            state = om.readTree(mvc.perform(get("/api/admin/content/job").header("Authorization", admin))
                    .andReturn().getResponse().getContentAsString());
            if (!state.get("running").asBoolean()) {
                break;
            }
            Thread.sleep(200);
        }
        assertThat(state.get("running").asBoolean()).isFalse();
        assertThat(state.get("failed").asInt()).isZero();
        assertThat(state.get("done").asInt()).isEqualTo(state.get("total").asInt());
    }
}
