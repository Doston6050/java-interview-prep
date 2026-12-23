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
import org.springframework.test.web.servlet.ResultActions;
import uz.javaprep.TestcontainersConfiguration;
import uz.javaprep.security.GoogleIdentity;
import uz.javaprep.security.GoogleTokenVerifier;

import java.util.UUID;

import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProfileControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GoogleTokenVerifier verifier;

    private JsonNode register(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secret123\",\"fullName\":\"Profil User\"}".formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)));
    }

    @Test
    void meReturnsProfileAndNameCanBeEdited() throws Exception {
        String email = "p-" + UUID.randomUUID() + "@test.uz";
        String access = register(email).get("accessToken").asText();

        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Profil User"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.createdAt", notNullValue()))
                .andExpect(jsonPath("$.hasPassword").value(true))
                .andExpect(jsonPath("$.googleLinked").value(false));

        json(patch("/api/users/me"), access, "{\"fullName\":\"  Yangi Ism  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Yangi Ism"));
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + access))
                .andExpect(jsonPath("$.fullName").value("Yangi Ism"));

        json(patch("/api/users/me"), access, "{\"fullName\":\" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fullName", notNullValue()));
        json(patch("/api/users/me"), access, "{\"fullName\":\"%s\"}".formatted("x".repeat(101)))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/users/me").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Hacker\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordChangeChecksCurrentPasswordAndRevokesOtherSessions() throws Exception {
        String email = "pw-" + UUID.randomUUID() + "@test.uz";
        JsonNode first = register(email);
        String access = first.get("accessToken").asText();
        String otherDevice = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secret123\"}".formatted(email)))
                .andReturn().getResponse().getContentAsString();
        String otherRefresh = objectMapper.readTree(otherDevice).get("refreshToken").asText();

        json(post("/api/users/me/password"), access, "{\"currentPassword\":\"wrong-pass\",\"newPassword\":\"newSecret123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Joriy parol noto'g'ri"));
        json(post("/api/users/me/password"), access, "{\"newPassword\":\"newSecret123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Joriy parolni kiriting"));
        json(post("/api/users/me/password"), access, "{\"currentPassword\":\"secret123\",\"newPassword\":\"short\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.newPassword", notNullValue()));

        String changed = json(post("/api/users/me/password"), access, "{\"currentPassword\":\"secret123\",\"newPassword\":\"newSecret123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andReturn().getResponse().getContentAsString();
        String newRefresh = objectMapper.readTree(changed).get("refreshToken").asText();

        refresh(otherRefresh).andExpect(status().isUnauthorized());
        refresh(first.get("refreshToken").asText()).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secret123\"}".formatted(email)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"newSecret123\"}".formatted(email)))
                .andExpect(status().isOk());
        refresh(newRefresh).andExpect(status().isUnauthorized());
    }

    @Test
    void googleOnlyAccountCanSetPassword() throws Exception {
        String email = "gp-" + UUID.randomUUID() + "@gmail.com";
        String picture = "https://lh3.googleusercontent.com/a/test-picture";
        when(verifier.verify("gp-token")).thenReturn(new GoogleIdentity("sub-" + UUID.randomUUID(), email, "Google Odam", picture));
        String body = mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON).content("{\"credential\":\"gp-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.avatarUrl").value(picture))
                .andReturn().getResponse().getContentAsString();
        String access = objectMapper.readTree(body).get("accessToken").asText();

        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + access))
                .andExpect(jsonPath("$.hasPassword").value(false))
                .andExpect(jsonPath("$.googleLinked").value(true))
                .andExpect(jsonPath("$.avatarUrl").value(picture));

        String set = json(post("/api/users/me/password"), access, "{\"newPassword\":\"firstPass123\"}")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String newAccess = objectMapper.readTree(set).get("accessToken").asText();

        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + newAccess))
                .andExpect(jsonPath("$.hasPassword").value(true))
                .andExpect(jsonPath("$.googleLinked").value(true));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"firstPass123\"}".formatted(email)))
                .andExpect(status().isOk());
        json(post("/api/users/me/password"), newAccess, "{\"newPassword\":\"secondPass123\"}")
                .andExpect(status().isBadRequest());
    }
}
