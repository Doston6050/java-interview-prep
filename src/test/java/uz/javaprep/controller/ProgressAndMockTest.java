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
import uz.javaprep.ai.AiResponse;
import uz.javaprep.ai.FallbackAiRouter;
import uz.javaprep.entity.Question;
import uz.javaprep.repository.QuestionRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProgressAndMockTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @Autowired
    private QuestionRepository questionRepository;

    @MockitoBean
    private FallbackAiRouter router;

    @Test
    void answersFeedProgressStatsAndReview() throws Exception {
        when(router.complete(any())).thenReturn(new AiResponse(AnswerControllerTest.EVALUATION.replace("\"score\": 6", "\"score\": 2"), "fake", "m"));
        String auth = TestAuth.registerUser(mvc, om);
        Question question = questionRepository.findAll().get(10);

        mvc.perform(post("/api/questions/" + question.getId() + "/answer").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"bilmayman\"}")).andExpect(status().isOk());

        mvc.perform(get("/api/stats/me").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(1))
                .andExpect(jsonPath("$.attemptsToday").value(1))
                .andExpect(jsonPath("$.answeredQuestions").value(1))
                .andExpect(jsonPath("$.masteredQuestions").value(0))
                .andExpect(jsonPath("$.streakDays").value(1))
                .andExpect(jsonPath("$.activity.length()").value(14));

        JsonNode modules = om.readTree(mvc.perform(get("/api/progress/modules").header("Authorization", auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(modules).hasSize(10);
        long answered = 0;
        for (JsonNode m : modules) {
            answered += m.get("answeredQuestions").asLong();
        }
        assertThat(answered).isEqualTo(1);

        mvc.perform(get("/api/review/due").header("Authorization", auth))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void mockInterviewFlow() throws Exception {
        when(router.complete(any())).thenReturn(new AiResponse(AnswerControllerTest.EVALUATION, "fake", "m"));
        String admin = TestAuth.loginAdmin(mvc, om);
        String stranger = TestAuth.registerUser(mvc, om);

        JsonNode modules = om.readTree(mvc.perform(get("/api/modules").header("Authorization", admin)).andReturn().getResponse().getContentAsString());
        long moduleId = modules.get(2).get("id").asLong();

        JsonNode interview = om.readTree(mvc.perform(post("/api/mock-interviews").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"moduleId\":" + moduleId + ",\"count\":3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.questions.length()").value(3))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andReturn().getResponse().getContentAsString());
        long id = interview.get("id").asLong();

        mvc.perform(get("/api/mock-interviews/" + id).header("Authorization", stranger)).andExpect(status().isNotFound());

        mvc.perform(post("/api/mock-interviews/" + id + "/questions/1/answer").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"javob\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/mock-interviews/" + id + "/questions/1/answer").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"yana\"}")).andExpect(status().isConflict());
        mvc.perform(post("/api/mock-interviews/" + id + "/questions/2/answer").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"javob\"}")).andExpect(status().isOk());

        mvc.perform(post("/api/mock-interviews/" + id + "/finish").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINISHED"))
                .andExpect(jsonPath("$.totalScore").value(40))
                .andExpect(jsonPath("$.questions[0].answered").value(true))
                .andExpect(jsonPath("$.questions[2].answered").value(false));

        mvc.perform(post("/api/mock-interviews/" + id + "/questions/3/answer").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"kech\"}")).andExpect(status().isBadRequest());

        mvc.perform(get("/api/mock-interviews").header("Authorization", admin))
                .andExpect(jsonPath("$[0].id").value(id));
    }
}
