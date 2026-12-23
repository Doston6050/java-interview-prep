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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import uz.javaprep.TestcontainersConfiguration;
import uz.javaprep.entity.RefreshToken;
import uz.javaprep.repository.RefreshTokenRepository;
import uz.javaprep.security.AuthUser;
import uz.javaprep.security.JwtService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SessionIdleTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private JsonNode register() throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"idle-%s@test.uz\",\"password\":\"secret123\",\"fullName\":\"Idle User\"}".formatted(UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private ResultActions refresh(String token) throws Exception {
        return mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(token)));
    }

    private ResultActions activity(String access) throws Exception {
        return mvc.perform(post("/api/auth/activity").header("Authorization", "Bearer " + access));
    }

    private static String sha256(String raw) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }

    private void setLastActivity(String rawRefresh, Instant at) throws Exception {
        String hash = sha256(rawRefresh);
        transactionTemplate.executeWithoutResult(s -> {
            RefreshToken token = refreshTokenRepository.findByTokenHash(hash).orElseThrow();
            token.setLastActivityAt(at);
        });
    }

    private RefreshToken stored(String rawRefresh) throws Exception {
        return refreshTokenRepository.findByTokenHash(sha256(rawRefresh)).orElseThrow();
    }

    @Test
    void validationMessagesAreInUzbek() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"\",\"password\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").value("bo'sh bo'lmasligi kerak"));
    }

    @Test
    void configExposesIdleTimeout() throws Exception {
        mvc.perform(get("/api/auth/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idleTimeoutSeconds").value(1800));
    }

    @Test
    void refreshWithinWindowWorksAndKeepsSession() throws Exception {
        JsonNode tokens = register();
        String first = tokens.get("refreshToken").asText();
        String sessionId = stored(first).getSessionId();
        setLastActivity(first, Instant.now().minus(Duration.ofMinutes(20)));

        String body = refresh(first).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode next = objectMapper.readTree(body);
        RefreshToken rotated = stored(next.get("refreshToken").asText());
        assertThat(rotated.getSessionId()).isEqualTo(sessionId);
        assertThat(rotated.getLastActivityAt()).isAfter(Instant.now().minusSeconds(60));
        AuthUser user = jwtService.parseAccessToken(next.get("accessToken").asText()).orElseThrow();
        assertThat(user.sessionId()).isEqualTo(sessionId);
    }

    @Test
    void refreshIsRejectedAfterIdleTimeout() throws Exception {
        JsonNode tokens = register();
        String raw = tokens.get("refreshToken").asText();
        setLastActivity(raw, Instant.now().minus(Duration.ofMinutes(31)));

        refresh(raw)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(containsString("30 daqiqa harakat bo'lmagani uchun")));
        assertThat(stored(raw).isRevoked()).isTrue();
        activity(tokens.get("accessToken").asText()).andExpect(status().isUnauthorized());
    }

    @Test
    void activityExtendsSession() throws Exception {
        JsonNode tokens = register();
        String raw = tokens.get("refreshToken").asText();
        String access = tokens.get("accessToken").asText();
        setLastActivity(raw, Instant.now().minus(Duration.ofMinutes(25)));

        activity(access).andExpect(status().isNoContent());
        assertThat(stored(raw).getLastActivityAt()).isAfter(Instant.now().minusSeconds(60));

        refresh(raw).andExpect(status().isOk());
        mvc.perform(post("/api/auth/activity")).andExpect(status().isUnauthorized());
    }
}
