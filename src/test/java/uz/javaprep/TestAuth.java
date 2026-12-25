package uz.javaprep;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

public final class TestAuth {

    private TestAuth() {
    }

    public static String registerUser(MockMvc mvc, ObjectMapper om) throws Exception {
        return registerUser(mvc, om, "u-" + UUID.randomUUID() + "@test.uz");
    }

    public static String registerUser(MockMvc mvc, ObjectMapper om, String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secret123\",\"fullName\":\"Test\"}".formatted(email)))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + om.readTree(body).get("accessToken").asText();
    }

    public static String loginAdmin(MockMvc mvc, ObjectMapper om) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@test.local\",\"password\":\"admin-test-pass\"}"))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + om.readTree(body).get("accessToken").asText();
    }
}
