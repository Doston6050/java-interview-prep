package uz.javaprep.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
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
class ContentControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @Test
    void browseModulesLessonsAndQuestions() throws Exception {
        String auth = TestAuth.registerUser(mvc, om);

        JsonNode modules = om.readTree(mvc.perform(get("/api/modules").header("Authorization", auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(modules).hasSize(10);
        assertThat(modules.get(0).get("orderNo").asInt()).isEqualTo(1);
        assertThat(modules.get(0).get("questionCount").asLong()).isPositive();

        long moduleId = modules.get(0).get("id").asLong();
        JsonNode module = om.readTree(mvc.perform(get("/api/modules/" + moduleId).header("Authorization", auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(module.get("lessons").size()).isPositive();

        long lessonId = module.get("lessons").get(0).get("id").asLong();
        JsonNode lesson = om.readTree(mvc.perform(get("/api/lessons/" + lessonId).header("Authorization", auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(lesson.get("prevLessonId").isNull()).isTrue();
        assertThat(lesson.get("nextLessonId").isNull()).isFalse();
        assertThat(lesson.get("questions").size()).isPositive();

        long questionId = lesson.get("questions").get(0).get("id").asLong();
        mvc.perform(get("/api/questions/" + questionId).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(lessonId))
                .andExpect(jsonPath("$.moduleId").value(moduleId));

        mvc.perform(get("/api/questions/random").param("moduleId", String.valueOf(moduleId)).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moduleId").value(moduleId));

        mvc.perform(get("/api/lessons/999999").header("Authorization", auth)).andExpect(status().isNotFound());
        mvc.perform(get("/api/modules")).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAdminCanReimport() throws Exception {
        String user = TestAuth.registerUser(mvc, om);
        mvc.perform(post("/api/admin/import").header("Authorization", user)).andExpect(status().isForbidden());

        String admin = TestAuth.loginAdmin(mvc, om);
        mvc.perform(post("/api/admin/import").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modules").value(10));
    }
}
