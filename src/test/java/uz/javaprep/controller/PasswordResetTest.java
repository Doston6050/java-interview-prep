package uz.javaprep.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import uz.javaprep.TestcontainersConfiguration;
import uz.javaprep.entity.PasswordResetToken;
import uz.javaprep.repository.PasswordResetTokenRepository;
import uz.javaprep.service.PasswordResetMailer;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PasswordResetTest {

    private static final String GENERIC = "Agar bu email ro'yxatdan o'tgan bo'lsa, parolni tiklash havolasi yuborildi";
    private static final AtomicInteger IP = new AtomicInteger(1);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @MockitoBean
    private PasswordResetMailer mailer;

    private static String newIp() {
        return "10.20.0." + IP.getAndIncrement();
    }

    private JsonNode register(String email) throws Exception {
        return objectMapper.readTree(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secret123\",\"fullName\":\"Reset User\"}".formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private ResultActions forgot(String email, String ip) throws Exception {
        return mvc.perform(post("/api/auth/password/forgot").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\"}".formatted(email))
                .with(r -> {
                    r.setRemoteAddr(ip);
                    return r;
                }));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return mvc.perform(post("/api/auth/password/reset").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(token, password)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }

    private String requestToken(String email) throws Exception {
        clearInvocations(mailer);
        forgot(email, newIp()).andExpect(status().isOk()).andExpect(jsonPath("$.message").value(GENERIC));
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mailer).send(eq(email), eq("Reset User"), link.capture());
        assertThat(link.getValue()).startsWith("http://localhost:8080/#/reset-password?token=");
        return URLDecoder.decode(link.getValue().substring(link.getValue().indexOf("token=") + 6), StandardCharsets.UTF_8);
    }

    private static String sha256(String raw) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void unknownEmailGetsSameResponseAndNoMail() throws Exception {
        clearInvocations(mailer);
        forgot("nobody-" + UUID.randomUUID() + "@test.uz", newIp())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(GENERIC));
        verify(mailer, never()).send(anyString(), anyString(), anyString());

        forgot("not-an-email", newIp()).andExpect(status().isBadRequest());
    }

    @Test
    void tokenResetsPasswordOnceAndRevokesSessions() throws Exception {
        String email = "reset-" + UUID.randomUUID() + "@test.uz";
        String refresh = register(email).get("refreshToken").asText();
        String token = requestToken(email);

        PasswordResetToken stored = tokenRepository.findByTokenHash(sha256(token)).orElseThrow();
        assertThat(stored.isUsed()).isFalse();
        assertThat(stored.getTokenHash()).isNotEqualTo(token);

        reset(token, "short").andExpect(status().isBadRequest());
        reset(token, "brandNew123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Parol yangilandi. Endi yangi parol bilan kiring"));

        login(email, "secret123").andExpect(status().isUnauthorized());
        login(email, "brandNew123").andExpect(status().isOk());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(refresh)))
                .andExpect(status().isUnauthorized());

        reset(token, "another123")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Bu havola allaqachon ishlatilgan. Kerak bo'lsa, yangisini so'rang"));
    }

    @Test
    void newRequestInvalidatesOldTokenAndExpiredOrInvalidAreRejected() throws Exception {
        String email = "exp-" + UUID.randomUUID() + "@test.uz";
        register(email);
        String first = requestToken(email);
        String second = requestToken(email);

        reset(first, "brandNew123").andExpect(status().isBadRequest());

        PasswordResetToken stored = tokenRepository.findByTokenHash(sha256(second)).orElseThrow();
        stored.setExpiresAt(Instant.now().minusSeconds(60));
        tokenRepository.save(stored);
        reset(second, "brandNew123")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Havola muddati tugagan. Parolni tiklashni qaytadan so'rang"));

        reset("totally-invalid-token", "brandNew123")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Havola yaroqsiz. Parolni tiklashni qaytadan so'rang"));
        login(email, "secret123").andExpect(status().isOk());
    }

    @Test
    void requestsAreRateLimitedPerEmailAndPerIp() throws Exception {
        String email = "rl-" + UUID.randomUUID() + "@test.uz";
        register(email);
        clearInvocations(mailer);
        for (int i = 0; i < 4; i++) {
            forgot(email, newIp()).andExpect(status().isOk()).andExpect(jsonPath("$.message").value(GENERIC));
        }
        verify(mailer, times(3)).send(eq(email), anyString(), anyString());

        String ip = newIp();
        for (int i = 0; i < 10; i++) {
            forgot("ip-" + i + "-" + UUID.randomUUID() + "@test.uz", ip).andExpect(status().isOk());
        }
        forgot("ip-last-" + UUID.randomUUID() + "@test.uz", ip).andExpect(status().isTooManyRequests());
    }
}
