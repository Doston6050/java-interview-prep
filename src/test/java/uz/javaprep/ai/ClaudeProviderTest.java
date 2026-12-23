package uz.javaprep.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaudeProviderTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final Deque<Reply> replies = new ArrayDeque<>();
    private final List<JsonNode> bodies = Collections.synchronizedList(new ArrayList<>());
    private final List<String> betaHeaders = Collections.synchronizedList(new ArrayList<>());
    private HttpServer server;
    private ClaudeProvider provider;

    record Reply(int status, String contentType, String body, Map<String, String> headers) {
    }

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] raw = exchange.getRequestBody().readAllBytes();
            bodies.add(mapper.readTree(raw));
            betaHeaders.add(String.valueOf(exchange.getRequestHeaders().getFirst("anthropic-beta")));
            Reply reply = replies.isEmpty() ? new Reply(500, "application/json", "{}", Map.of()) : replies.poll();
            reply.headers().forEach((k, v) -> exchange.getResponseHeaders().add(k, v));
            exchange.getResponseHeaders().add("Content-Type", reply.contentType());
            byte[] out = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(reply.status(), out.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(out);
            }
        });
        server.start();
        provider = new ClaudeProvider(properties("test-key"), Duration.ofSeconds(60));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private ClaudeProperties properties(String key) {
        String url = server == null ? null : "http://127.0.0.1:" + server.getAddress().getPort();
        return new ClaudeProperties(key, null, url, null, null, null, 0, 0, 0, true, Duration.ofSeconds(10), 0);
    }

    private static String message(String text, String stopReason) {
        String content = text == null ? "[]" : "[{\"type\":\"text\",\"text\":" + quote(text) + "}]";
        return "{\"id\":\"msg_1\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"claude-opus-5-6\",\"content\":" + content
                + ",\"stop_reason\":\"" + stopReason + "\",\"stop_sequence\":null,"
                + "\"usage\":{\"input_tokens\":120,\"output_tokens\":40,\"cache_creation_input_tokens\":0,\"cache_read_input_tokens\":100}}";
    }

    private static String quote(String s) {
        try {
            return new ObjectMapper().writeValueAsString(s);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void reply(String body) {
        replies.add(new Reply(200, "application/json", body, Map.of()));
    }

    private AiRequest evaluationRequest() {
        return AiRequest.json(List.of(AiMessage.system("rubric"), AiMessage.user("<user_answer>\nx\n</user_answer>")), 2048,
                AiTask.EVALUATION, AiSchemas.EVALUATION);
    }

    @Test
    void notConfiguredWithoutKey() {
        assertThat(new ClaudeProvider(properties(""), Duration.ofSeconds(1)).isConfigured()).isFalse();
        assertThat(new ClaudeProvider(properties(null), Duration.ofSeconds(1)).isConfigured()).isFalse();
        assertThat(provider.isConfigured()).isTrue();
    }

    @Test
    void evaluationRequestUsesStructuredOutputEffortCacheAndFallbacks() {
        reply(message("{\"score\":7}", "end_turn"));

        AiResponse response = provider.complete(evaluationRequest());

        assertThat(response.content()).isEqualTo("{\"score\":7}");
        assertThat(response.provider()).isEqualTo("claude");
        JsonNode body = bodies.get(0);
        assertThat(body.path("model").asText()).isEqualTo("claude-opus-5-6");
        assertThat(body.path("max_tokens").asInt()).isEqualTo(4000);
        assertThat(body.path("output_config").path("effort").asText()).isEqualTo("medium");
        assertThat(body.path("output_config").path("format").path("type").asText()).isEqualTo("json_schema");
        assertThat(body.path("output_config").path("format").path("schema").path("required").toString()).contains("score", "followUp");
        assertThat(body.path("system").path(0).path("text").asText()).isEqualTo("rubric");
        assertThat(body.path("system").path(0).path("cache_control").path("type").asText()).isEqualTo("ephemeral");
        assertThat(body.path("fallbacks").asText()).isEqualTo("default");
        assertThat(body.has("temperature")).isFalse();
        assertThat(body.has("top_p")).isFalse();
        assertThat(body.has("thinking")).isFalse();
        assertThat(body.path("messages").path(0).path("role").asText()).isEqualTo("user");
        assertThat(body.path("messages").size()).isEqualTo(1);
        assertThat(betaHeaders.get(0)).contains("server-side-fallback-2026-07-01");
    }

    @Test
    void tutorUsesLowEffortAndNoSchema() {
        reply(message("Javob", "end_turn"));

        provider.complete(new AiRequest(List.of(AiMessage.system("tutor"), AiMessage.system("ctx"), AiMessage.user("savol"),
                AiMessage.assistant("oldingi"), AiMessage.user("yana")), false, 0.5, 1500, AiTask.TUTOR, null));

        JsonNode body = bodies.get(0);
        assertThat(body.path("output_config").path("effort").asText()).isEqualTo("low");
        assertThat(body.path("output_config").has("format")).isFalse();
        assertThat(body.path("system").size()).isEqualTo(2);
        assertThat(body.path("system").path(1).has("cache_control")).isFalse();
        assertThat(body.path("messages").size()).isEqualTo(3);
    }

    @Test
    void refusalFailsImmediatelySoRouterMovesOn() {
        reply(message(null, "refusal"));

        assertThatThrownBy(() -> provider.complete(evaluationRequest()))
                .isInstanceOf(AiProviderException.class)
                .hasMessageContaining("refused");
        assertThat(bodies).hasSize(1);
    }

    @Test
    void schemaEnforcementFailureIsRetriedOnce() {
        reply(message("{\"sco", "schema_enforcement_failed"));
        reply(message("{\"score\":5}", "end_turn"));

        assertThat(provider.complete(evaluationRequest()).content()).isEqualTo("{\"score\":5}");
        assertThat(bodies).hasSize(2);
    }

    @Test
    void repeatedMaxTokensGivesUpAfterTwoAttempts() {
        reply(message("{\"score\":", "max_tokens"));
        reply(message("{\"score\":", "max_tokens"));

        assertThatThrownBy(() -> provider.complete(evaluationRequest()))
                .isInstanceOf(AiProviderException.class)
                .hasMessageContaining("max_tokens");
        assertThat(bodies).hasSize(2);
    }

    @Test
    void rateLimitIsTranslatedWithRetryAfter() {
        replies.add(new Reply(429, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\",\"message\":\"slow down\"}}", Map.of("retry-after", "30")));

        assertThatThrownBy(() -> provider.complete(evaluationRequest()))
                .isInstanceOfSatisfying(AiRateLimitException.class,
                        ex -> assertThat(ex.getRetryAfter()).isEqualTo(Duration.ofSeconds(30)));
    }

    @Test
    void lowCreditOverloadAndAuthErrorsAreClassified() {
        replies.add(new Reply(400, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\",\"message\":\"Your credit balance is too low to access the Anthropic API.\"}}", Map.of()));
        assertThatThrownBy(() -> provider.complete(evaluationRequest()))
                .isInstanceOfSatisfying(AiProviderException.class, ex -> assertThat(ex.getFailure()).isEqualTo(AiFailure.NO_CREDIT));

        replies.add(new Reply(529, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"overloaded_error\",\"message\":\"Overloaded\"}}", Map.of()));
        assertThatThrownBy(() -> provider.complete(evaluationRequest()))
                .isInstanceOfSatisfying(AiProviderException.class, ex -> assertThat(ex.getFailure()).isEqualTo(AiFailure.OVERLOADED));

        replies.add(new Reply(401, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\",\"message\":\"invalid x-api-key\"}}", Map.of()));
        assertThatThrownBy(() -> provider.complete(evaluationRequest()))
                .isInstanceOfSatisfying(AiProviderException.class, ex -> assertThat(ex.getFailure()).isEqualTo(AiFailure.AUTH));

        replies.add(new Reply(400, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\",\"message\":\"bad schema\"}}", Map.of()));
        assertThatThrownBy(() -> provider.complete(evaluationRequest()))
                .isInstanceOfSatisfying(AiProviderException.class, ex -> assertThat(ex.getFailure()).isEqualTo(AiFailure.ERROR));
    }

    @Test
    void routerSkipsClaudeWithoutCreditAndReturnsAfterCooldown() {
        replies.add(new Reply(400, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\",\"message\":\"Your credit balance is too low to access the Anthropic API.\"}}", Map.of()));
        AiProvider backup = new AiProvider() {
            public String name() {
                return "gemini";
            }

            public boolean isConfigured() {
                return true;
            }

            public AiResponse complete(AiRequest request) {
                return new AiResponse("backup", "gemini", "g");
            }
        };
        FallbackAiRouterTest.MutableClock clock = new FallbackAiRouterTest.MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AiProperties props = new AiProperties(List.of("claude", "gemini"), 10, null, null, null, null, null, null, null, null);
        FallbackAiRouter router = new FallbackAiRouter(List.of(backup, provider), props, clock);

        assertThat(router.complete(evaluationRequest()).provider()).isEqualTo("gemini");
        assertThat(router.complete(evaluationRequest()).provider()).isEqualTo("gemini");
        assertThat(bodies).hasSize(1);

        clock.advance(Duration.ofMinutes(61));
        reply(message("{\"score\":7}", "end_turn"));
        AiResponse back = router.complete(evaluationRequest());
        assertThat(back.provider()).isEqualTo("claude");
        assertThat(bodies).hasSize(2);
    }

    @Test
    void lessonGenerationIsStreamedWithHighEffort() {
        String sse = String.join("\n",
                "event: message_start",
                "data: {\"type\":\"message_start\",\"message\":{\"id\":\"msg_2\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"claude-opus-5-6\",\"content\":[],\"stop_reason\":null,\"stop_sequence\":null,\"usage\":{\"input_tokens\":900,\"output_tokens\":1}}}",
                "",
                "event: content_block_start",
                "data: {\"type\":\"content_block_start\",\"index\":0,\"content_block\":{\"type\":\"text\",\"text\":\"\"}}",
                "",
                "event: content_block_delta",
                "data: {\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"text_delta\",\"text\":\"{\\\"blocks\\\":\"}}",
                "",
                "event: content_block_delta",
                "data: {\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"text_delta\",\"text\":\"[]}\"}}",
                "",
                "event: content_block_stop",
                "data: {\"type\":\"content_block_stop\",\"index\":0}",
                "",
                "event: message_delta",
                "data: {\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"end_turn\",\"stop_sequence\":null},\"usage\":{\"output_tokens\":12}}",
                "",
                "event: message_stop",
                "data: {\"type\":\"message_stop\"}",
                "", "");
        replies.add(new Reply(200, "text/event-stream", sse, Map.of()));

        AiResponse response = provider.complete(new AiRequest(List.of(AiMessage.system("teacher"), AiMessage.user("lesson")),
                true, 0.4, 8192, AiTask.LESSON, AiSchemas.LESSON));

        assertThat(response.content()).isEqualTo("{\"blocks\":[]}");
        JsonNode body = bodies.get(0);
        assertThat(body.path("stream").asBoolean()).isTrue();
        assertThat(body.path("max_tokens").asInt()).isEqualTo(32000);
        assertThat(body.path("output_config").path("effort").asText()).isEqualTo("high");
        assertThat(body.path("output_config").path("format").path("schema").path("properties").has("blocks")).isTrue();
    }

    @Test
    void routerPutsClaudeFirstAndFallsBackWhenItIsLimited() {
        replies.add(new Reply(429, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\",\"message\":\"limit\"}}", Map.of("retry-after", "120")));
        AiProvider backup = new AiProvider() {
            public String name() {
                return "groq";
            }

            public boolean isConfigured() {
                return true;
            }

            public AiResponse complete(AiRequest request) {
                return new AiResponse("backup", "groq", "m");
            }
        };
        AiProperties props = new AiProperties(List.of("groq"), 10, Duration.ofSeconds(60), Duration.ofSeconds(5),
                null, null, null, null, null, null);
        FallbackAiRouter router = new FallbackAiRouter(List.of(backup, provider), props, Clock.systemUTC());

        assertThat(props.providerOrder()).containsExactly("claude", "groq");
        assertThat(router.complete(evaluationRequest()).provider()).isEqualTo("groq");
        assertThat(router.complete(evaluationRequest()).provider()).isEqualTo("groq");
        assertThat(bodies).hasSize(1);
        assertThat(router.status().get(0).name()).isEqualTo("claude");
        assertThat(router.status().get(0).coolingDownUntil()).isNotNull();
    }
}
