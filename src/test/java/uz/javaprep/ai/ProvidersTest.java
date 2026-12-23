package uz.javaprep.ai;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ProvidersTest {

    private final AiRequest request = AiRequest.json(List.of(AiMessage.system("sys"), AiMessage.user("hello")), 100);

    @Test
    void groqSendsOpenAiFormatAndParsesContent() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GroqProvider provider = new GroqProvider(builder.build(), new AiProperties.Provider("test-key", null, null), Duration.ofSeconds(60));

        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-key"))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.response_format.type").value("json_object"))
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"content\":\"{}\"}}]}", MediaType.APPLICATION_JSON));

        AiResponse response = provider.complete(request);
        assertThat(response.content()).isEqualTo("{}");
        assertThat(response.provider()).isEqualTo("groq");
        server.verify();
    }

    @Test
    void rateLimitIsTranslatedWithRetryAfter() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenRouterProvider provider = new OpenRouterProvider(builder.build(), new AiProperties.Provider("k", null, null), Duration.ofSeconds(60));
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.RETRY_AFTER, "17");
        server.expect(requestTo("https://openrouter.ai/api/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).headers(headers));

        assertThatThrownBy(() -> provider.complete(request))
                .isInstanceOfSatisfying(AiRateLimitException.class, e -> assertThat(e.getRetryAfter()).isEqualTo(Duration.ofSeconds(17)));
    }

    @Test
    void freeProviderErrorsAreClassified() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GroqProvider provider = new GroqProvider(builder.build(), new AiProperties.Provider("k", null, null), Duration.ofSeconds(60));
        String url = "https://api.groq.com/openai/v1/chat/completions";
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("{\"error\":\"invalid key\"}"));
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.PAYMENT_REQUIRED).body("{}"));
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("{}"));
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.BAD_REQUEST).body("{\"error\":\"bad\"}"));

        assertThatThrownBy(() -> provider.complete(request))
                .isInstanceOfSatisfying(AiProviderException.class, e -> assertThat(e.getFailure()).isEqualTo(AiFailure.AUTH));
        assertThatThrownBy(() -> provider.complete(request))
                .isInstanceOfSatisfying(AiProviderException.class, e -> assertThat(e.getFailure()).isEqualTo(AiFailure.NO_CREDIT));
        assertThatThrownBy(() -> provider.complete(request))
                .isInstanceOfSatisfying(AiProviderException.class, e -> assertThat(e.getFailure()).isEqualTo(AiFailure.OVERLOADED));
        assertThatThrownBy(() -> provider.complete(request))
                .isInstanceOfSatisfying(AiProviderException.class, e -> assertThat(e.getFailure()).isEqualTo(AiFailure.ERROR));
        server.verify();
    }

    @Test
    void geminiUsesSystemInstructionAndReadsRetryDelay() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiProvider provider = new GeminiProvider(builder.build(), new AiProperties.Provider("g-key", "gemini-x", null), Duration.ofSeconds(60));

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-x:generateContent"))
                .andExpect(header("x-goog-api-key", "g-key"))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value("sys"))
                .andExpect(jsonPath("$.contents[0].role").value("user"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andRespond(withSuccess("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"a\\\":1}\"}]}}]}", MediaType.APPLICATION_JSON));
        assertThat(provider.complete(request).content()).isEqualTo("{\"a\":1}");

        server.reset();
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-x:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"details\":[{\"retryDelay\":\"42s\"}]}}"));
        assertThatThrownBy(() -> provider.complete(request))
                .isInstanceOfSatisfying(AiRateLimitException.class, e -> assertThat(e.getRetryAfter()).isEqualTo(Duration.ofSeconds(42)));
    }

    @Test
    void providersWithoutKeysAreNotConfigured() {
        RestClient client = RestClient.create();
        assertThat(new GeminiProvider(client, new AiProperties.Provider(null, null, null), Duration.ofSeconds(1)).isConfigured()).isFalse();
        assertThat(new GroqProvider(client, new AiProperties.Provider("", null, null), Duration.ofSeconds(1)).isConfigured()).isFalse();
        assertThat(new OllamaProvider(client, new AiProperties.Provider(null, null, null), Duration.ofSeconds(1)).isConfigured()).isFalse();
        assertThat(new OllamaProvider(client, new AiProperties.Provider(null, null, "http://localhost:11434"), Duration.ofSeconds(1)).isConfigured()).isTrue();
    }
}
