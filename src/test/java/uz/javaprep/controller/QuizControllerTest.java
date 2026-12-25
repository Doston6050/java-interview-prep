package uz.javaprep.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import uz.javaprep.TestAuth;
import uz.javaprep.TestcontainersConfiguration;
import uz.javaprep.repository.LessonRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class QuizControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @Autowired
    private LessonRepository lessonRepository;

    private JsonNode submit(long lessonId, String auth, List<Integer> answers) throws Exception {
        String body = om.writeValueAsString(Map.of("answers", answers));
        return om.readTree(mvc.perform(post("/api/lessons/" + lessonId + "/quiz").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void quizIsServedGradedOnTheServerAndCountedInStats() throws Exception {
        String auth = TestAuth.registerUser(mvc, om);
        long lessonId = lessonRepository.findByModuleOrderAndLessonOrder(1, 1).orElseThrow().getId();

        JsonNode quiz = om.readTree(mvc.perform(get("/api/lessons/" + lessonId + "/quiz").header("Authorization", auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(quiz.get("total").asInt()).isEqualTo(5);
        assertThat(quiz.get("attempts").asInt()).isZero();
        assertThat(quiz.get("items")).hasSize(5);

        List<Integer> correct = new ArrayList<>();
        List<Integer> wrong = new ArrayList<>();
        for (JsonNode item : quiz.get("items")) {
            int answer = item.get("answer").asInt();
            correct.add(answer);
            wrong.add(answer == 0 ? 1 : 0);
        }

        JsonNode first = submit(lessonId, auth, wrong);
        assertThat(first.get("score").asInt()).isZero();
        assertThat(first.get("items").get(0).get("ok").asBoolean()).isFalse();

        JsonNode second = submit(lessonId, auth, correct);
        assertThat(second.get("score").asInt()).isEqualTo(5);
        assertThat(second.get("bestScore").asInt()).isEqualTo(5);
        assertThat(second.get("attempts").asInt()).isEqualTo(2);

        JsonNode third = submit(lessonId, auth, wrong);
        assertThat(third.get("bestScore").asInt()).isEqualTo(5);

        mvc.perform(get("/api/stats/me").header("Authorization", auth))
                .andExpect(jsonPath("$.quizzesTaken").value(1))
                .andExpect(jsonPath("$.quizzesPerfect").value(1));

        mvc.perform(post("/api/lessons/" + lessonId + "/quiz").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answers\":[]}"))
                .andExpect(status().isBadRequest());

        long noQuiz = lessonRepository.findByModuleOrderAndLessonOrder(1, 2).orElseThrow().getId();
        mvc.perform(get("/api/lessons/" + noQuiz + "/quiz").header("Authorization", auth))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/lessons/" + lessonId + "/quiz"))
                .andExpect(status().isUnauthorized());
    }
}
