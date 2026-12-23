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
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.UserRepository;
import uz.javaprep.security.GoogleIdentity;
import uz.javaprep.security.GoogleTokenVerifier;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GoogleLoginTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private GoogleTokenVerifier verifier;

    private ResultActions google(String credential) throws Exception {
        return mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                .content("{\"credential\":\"%s\"}".formatted(credential)));
    }

    @Test
    void configIsPublicAndEmptyWhenNotConfigured() throws Exception {
        mvc.perform(get("/api/auth/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.googleClientId").doesNotExist());
    }

    @Test
    void newGoogleUserIsCreatedAndCanUseTokens() throws Exception {
        String sub = "sub-" + UUID.randomUUID();
        String email = "g-" + UUID.randomUUID() + "@gmail.com";
        when(verifier.verify("new-token")).thenReturn(new GoogleIdentity(sub, email.toUpperCase(), "Google User", null));

        String body = google("new-token")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.fullName").value("Google User"))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn().getResponse().getContentAsString();
        JsonNode tokens = objectMapper.readTree(body);

        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + tokens.get("accessToken").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        Long id = tokens.get("user").get("id").asLong();
        google("new-token").andExpect(status().isOk()).andExpect(jsonPath("$.user.id").value(id));
        assertThat(userRepository.findByGoogleSub(sub)).get().extracting(u -> u.getPasswordHash()).isNull();

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"whatever1\"}".formatted(email)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Google")));
    }

    @Test
    void existingEmailAccountIsLinked() throws Exception {
        String email = "link-" + UUID.randomUUID() + "@test.uz";
        String registered = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secret123\",\"fullName\":\"Old Name\"}".formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(registered).get("user").get("id").asLong();
        String sub = "sub-" + UUID.randomUUID();
        when(verifier.verify("link-token")).thenReturn(new GoogleIdentity(sub, email, "New Name", null));

        google("link-token")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(id))
                .andExpect(jsonPath("$.user.fullName").value("Old Name"));
        assertThat(userRepository.findByGoogleSub(sub)).get().extracting(u -> u.getId()).isEqualTo(id);

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secret123\"}".formatted(email)))
                .andExpect(status().isOk());

        when(verifier.verify("other-sub-token")).thenReturn(new GoogleIdentity("sub-" + UUID.randomUUID(), email, "Someone", null));
        google("other-sub-token").andExpect(status().isConflict());
    }

    @Test
    void invalidTokenAndBadRequestsAreRejected() throws Exception {
        when(verifier.verify("bad-token")).thenThrow(ApiException.unauthorized("Google tokeni yaroqsiz"));
        google("bad-token")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Google tokeni yaroqsiz"));

        when(verifier.verify("off-token")).thenThrow(ApiException.notFound("Google orqali kirish yoqilmagan"));
        google("off-token").andExpect(status().isNotFound());

        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON).content("{\"credential\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}
