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
import uz.javaprep.ai.AiTask;
import uz.javaprep.ai.AiUnavailableException;
import uz.javaprep.ai.FallbackAiRouter;
import uz.javaprep.repository.QuestionRepository;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AnswerControllerTest {

    static final String EVALUATION = """
            {"score": 6, "verdict": "O'rtacha", "correct": ["a"], "missing": ["b"], "wrong": [],
             "fullAnswer": "To'liq javob", "code": "class A {}", "followUp": "Qo'shimcha savol?"}
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @Autowired
    private QuestionRepository questionRepository;

    @MockitoBean
    private FallbackAiRouter router;

    @Test
    void answerFollowUpHistoryAndDailyLimit() throws Exception {
        when(router.complete(any())).thenReturn(new AiResponse(EVALUATION, "claude", "claude-opus-5-6"), new AiResponse(EVALUATION, "gemini", "gemini-2.5-flash"));
        String auth = TestAuth.registerUser(mvc, om);
        long questionId = questionRepository.findAll().get(0).getId();

        JsonNode attempt = om.readTree(mvc.perform(post("/api/questions/" + questionId + "/answer").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"Mening javobim\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(6))
                .andExpect(jsonPath("$.followUp").value("Qo'shimcha savol?"))
                .andExpect(jsonPath("$.provider").value("claude"))
                .andExpect(jsonPath("$.model").value("claude-opus-5-6"))
                .andReturn().getResponse().getContentAsString());

        mvc.perform(post("/api/attempts/" + attempt.get("id").asLong() + "/follow-up").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"Follow-up javob\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentAttemptId").value(attempt.get("id").asLong()))
                .andExpect(jsonPath("$.askedQuestion").value("Qo'shimcha savol?"))
                .andExpect(jsonPath("$.provider").value("gemini"));
        verify(router, times(2)).complete(argThat(r -> r.task() == AiTask.EVALUATION && r.schema() != null));

        mvc.perform(get("/api/questions/" + questionId + "/attempts").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].missing[0]").value("b"))
                .andExpect(jsonPath("$[*].provider", org.hamcrest.Matchers.containsInAnyOrder("claude", "gemini")));

        mvc.perform(get("/api/ai/quota").header("Authorization", auth))
                .andExpect(jsonPath("$.used").value(2))
                .andExpect(jsonPath("$.remaining").value(1));

        mvc.perform(post("/api/questions/" + questionId + "/answer").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"3\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/questions/" + questionId + "/answer").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"4\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void otherUsersCannotUseMyAttemptAndFailedAiDoesNotCountQuota() throws Exception {
        when(router.complete(any())).thenReturn(new AiResponse(EVALUATION, "fake", "m"));
        String owner = TestAuth.registerUser(mvc, om);
        String other = TestAuth.registerUser(mvc, om);
        long questionId = questionRepository.findAll().get(1).getId();
        long attemptId = om.readTree(mvc.perform(post("/api/questions/" + questionId + "/answer").header("Authorization", owner)
                .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"x\"}")).andReturn().getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/attempts/" + attemptId + "/follow-up").header("Authorization", other)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"y\"}"))
                .andExpect(status().isNotFound());

        when(router.complete(any())).thenThrow(new AiUnavailableException("down"));
        mvc.perform(post("/api/questions/" + questionId + "/answer").header("Authorization", other)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"z\"}"))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/ai/quota").header("Authorization", other)).andExpect(jsonPath("$.used").value(0));

        mvc.perform(post("/api/questions/" + questionId + "/answer").header("Authorization", other)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}
