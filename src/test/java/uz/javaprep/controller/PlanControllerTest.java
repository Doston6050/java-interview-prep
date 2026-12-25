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
import org.springframework.test.web.servlet.ResultMatcher;
import uz.javaprep.TestAuth;
import uz.javaprep.TestcontainersConfiguration;
import uz.javaprep.entity.StudyPlan;
import uz.javaprep.repository.LessonRepository;
import uz.javaprep.repository.StudyPlanRepository;
import uz.javaprep.repository.UserRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PlanControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @Autowired
    private StudyPlanRepository planRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LessonRepository lessonRepository;

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Tashkent"));
    }

    private JsonNode plan(String auth) throws Exception {
        return om.readTree(mvc.perform(get("/api/plan").header("Authorization", auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode save(String auth, Object body, ResultMatcher expected) throws Exception {
        return om.readTree(mvc.perform(put("/api/plan").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body)))
                .andExpect(expected).andReturn().getResponse().getContentAsString());
    }

    private void passQuiz(String auth, long lessonId) throws Exception {
        JsonNode quiz = om.readTree(mvc.perform(get("/api/lessons/" + lessonId + "/quiz").header("Authorization", auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        List<Integer> answers = new ArrayList<>();
        quiz.get("items").forEach(i -> answers.add(i.get("answer").asInt()));
        mvc.perform(post("/api/lessons/" + lessonId + "/quiz").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(Map.of("answers", answers))))
                .andExpect(status().isOk());
    }

    private StudyPlan stored(String email) {
        Long userId = userRepository.findByEmailIgnoreCase(email).orElseThrow().getId();
        return planRepository.findByUserId(userId).orElseThrow();
    }

    @Test
    void planIsBuiltTicksLessonsAndValidatesInput() throws Exception {
        String auth = TestAuth.registerUser(mvc, om);
        assertThat(plan(auth).get("active").asBoolean()).isFalse();

        LocalDate interview = today().plusDays(30);
        save(auth, Map.of("interviewDate", interview.toString(), "dailyMinutes", 45), status().isBadRequest());
        save(auth, Map.of("interviewDate", today().toString(), "dailyMinutes", 60), status().isBadRequest());
        save(auth, Map.of("interviewDate", today().plusDays(400).toString(), "dailyMinutes", 60), status().isBadRequest());
        save(auth, Map.of("interviewDate", interview.toString(), "dailyMinutes", 60,
                "skipDays", List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")), status().isBadRequest());
        save(auth, Map.of("dailyMinutes", 60), status().isBadRequest());

        JsonNode created = save(auth, Map.of("interviewDate", interview.toString(), "dailyMinutes", 60, "skipDays", List.of()), status().isOk());
        assertThat(created.get("active").asBoolean()).isTrue();
        assertThat(created.get("kind").asText()).isEqualTo("STUDY");
        assertThat(created.get("daysLeft").asLong()).isEqualTo(30);
        assertThat(created.get("totalLessons").asInt()).isEqualTo(lessonRepository.count());
        assertThat(created.get("doneLessons").asInt()).isZero();
        assertThat(created.get("capacity").asInt()).isEqualTo(4);
        int perDay = created.get("perDay").asInt();
        assertThat(perDay).isEqualTo((int) Math.ceil(lessonRepository.count() / 27.0));
        assertThat(created.get("warnings").toString()).contains("Sur'at sekin");
        JsonNode tasks = created.get("tasks");
        assertThat(tasks).hasSize(perDay);
        assertThat(tasks.get(0).get("type").asText()).isEqualTo("LESSON");
        assertThat(tasks.get(0).get("moduleNo").asInt()).isEqualTo(1);
        assertThat(tasks.get(0).get("lessonNo").asInt()).isEqualTo(1);
        assertThat(tasks.get(0).get("done").asBoolean()).isFalse();

        long first = tasks.get(0).get("lessonId").asLong();
        passQuiz(auth, first);
        JsonNode after = plan(auth);
        assertThat(after.get("tasks")).hasSize(perDay);
        assertThat(after.get("tasks").get(0).get("done").asBoolean()).isTrue();
        assertThat(after.get("doneLessons").asInt()).isEqualTo(1);
        assertThat(after.get("tasks").get(1).get("lessonId").asLong()).isEqualTo(tasks.get(1).get("lessonId").asLong());

        JsonNode relaxed = save(auth, Map.of("interviewDate", today().plusDays(120).toString(), "dailyMinutes", 90), status().isOk());
        assertThat(relaxed.get("dailyMinutes").asInt()).isEqualTo(90);
        assertThat(relaxed.get("warnings").toString()).doesNotContain("Sur'at sekin");
        assertThat(relaxed.get("tasks").findValuesAsText("lessonId")).doesNotContain(String.valueOf(first));

        mvc.perform(delete("/api/plan").header("Authorization", auth)).andExpect(status().isNoContent());
        assertThat(plan(auth).get("active").asBoolean()).isFalse();
        mvc.perform(get("/api/plan")).andExpect(status().isUnauthorized());
    }

    @Test
    void missedLessonsRollOverAndLastDaysAreForReview() throws Exception {
        String email = "plan" + System.nanoTime() + "@test.local";
        String auth = TestAuth.registerUser(mvc, om, email);
        JsonNode created = save(auth, Map.of("interviewDate", today().plusDays(20).toString(), "dailyMinutes", 30), status().isOk());
        JsonNode tasks = created.get("tasks");
        long a = tasks.get(0).get("lessonId").asLong();
        long b = tasks.get(1).get("lessonId").asLong();
        passQuiz(auth, a);

        StudyPlan plan = stored(email);
        plan.setDayDate(today().minusDays(1));
        plan.setDayLessons(a + "," + b);
        planRepository.save(plan);
        JsonNode next = plan(auth);
        assertThat(next.get("kind").asText()).isEqualTo("STUDY");
        assertThat(next.get("warnings").toString()).contains("1 ta dars qoldi");
        assertThat(next.get("tasks").get(0).get("lessonId").asLong()).isEqualTo(b);
        assertThat(next.get("tasks").findValuesAsText("lessonId")).doesNotContain(String.valueOf(a));

        plan = stored(email);
        plan.setStartDate(today().minusDays(20));
        plan.setInterviewDate(today().plusDays(2));
        planRepository.save(plan);
        JsonNode review = plan(auth);
        assertThat(review.get("kind").asText()).isEqualTo("REVIEW");
        assertThat(review.get("tasks").findValuesAsText("type")).containsExactly("TOP100", "MOCK");
        assertThat(review.get("tasks").get(0).get("done").asBoolean()).isFalse();
        assertThat(review.get("warnings").toString()).contains("o'qilmay qoldi");
        assertThat(review.get("timePercent").asInt()).isBetween(85, 100);

        String weekday = today().getDayOfWeek().name();
        JsonNode rest = save(auth, Map.of("interviewDate", today().plusDays(10).toString(), "dailyMinutes", 60, "skipDays", List.of(weekday)), status().isOk());
        assertThat(rest.get("kind").asText()).isEqualTo("REST");
        assertThat(rest.get("tasks")).isEmpty();
    }
}
