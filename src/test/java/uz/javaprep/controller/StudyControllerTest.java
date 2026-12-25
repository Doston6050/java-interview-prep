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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StudyControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    private JsonNode json(String url, String auth) throws Exception {
        return om.readTree(mvc.perform(get(url).header("Authorization", auth)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    void top100AndFlashcardsFeedTheReviewScheduleWithoutCountingAsAnswers() throws Exception {
        String auth = TestAuth.registerUser(mvc, om);

        JsonNode top = json("/api/top100", auth);
        assertThat(top).hasSize(100);
        assertThat(top.get(0).get("rank").asInt()).isEqualTo(1);
        assertThat(top.get(0).get("attempts").asInt()).isZero();
        assertThat(top.get(0).get("bestScore").isNull()).isTrue();

        JsonNode deck = json("/api/flashcards?deck=top100", auth);
        assertThat(deck).hasSize(100);
        assertThat(deck.get(0).get("questionId").asLong()).isEqualTo(top.get(0).get("questionId").asLong());
        long first = deck.get(0).get("questionId").asLong();
        long second = deck.get(1).get("questionId").asLong();

        mvc.perform(post("/api/flashcards/" + first + "/rate").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"GOOD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intervalDays").value(1));
        mvc.perform(post("/api/flashcards/" + second + "/rate").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"AGAIN\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/flashcards/" + first + "/rate").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"GOOD\"}"))
                .andExpect(jsonPath("$.intervalDays").value(3));
        mvc.perform(post("/api/flashcards/" + first + "/rate").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"MAYBE\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/flashcards/999999999/rate").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":\"GOOD\"}"))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/stats/me").header("Authorization", auth))
                .andExpect(jsonPath("$.answeredQuestions").value(0))
                .andExpect(jsonPath("$.totalAttempts").value(0));
        assertThat(json("/api/top100", auth).get(0).get("attempts").asInt()).isZero();

        JsonNode rated = json("/api/flashcards?deck=top100", auth);
        assertThat(rated.get(0).get("intervalDays").asInt()).isEqualTo(3);

        long lessonId = deck.get(0).get("lessonId").asLong();
        JsonNode lessonDeck = json("/api/flashcards?deck=lesson&id=" + lessonId, auth);
        assertThat(lessonDeck.size()).isGreaterThan(0);
        for (JsonNode card : lessonDeck) {
            assertThat(card.get("lessonId").asLong()).isEqualTo(lessonId);
        }
        long moduleId = deck.get(0).get("moduleId").asLong();
        assertThat(json("/api/flashcards?deck=module&id=" + moduleId, auth).size()).isGreaterThanOrEqualTo(lessonDeck.size());
        assertThat(json("/api/flashcards?deck=due", auth)).isEmpty();

        mvc.perform(get("/api/flashcards?deck=nope").header("Authorization", auth)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/flashcards?deck=lesson").header("Authorization", auth)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/top100")).andExpect(status().isUnauthorized());
    }
}
