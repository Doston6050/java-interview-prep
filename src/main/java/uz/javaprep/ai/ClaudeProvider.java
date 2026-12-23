package uz.javaprep.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.core.http.StreamResponse;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.BadRequestException;
import com.anthropic.errors.InternalServerException;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.PaymentRequiredException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.helpers.BetaMessageAccumulator;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaCacheControlEphemeral;
import com.anthropic.models.beta.messages.BetaContentBlock;
import com.anthropic.models.beta.messages.BetaJsonOutputFormat;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaRawMessageStreamEvent;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaTextBlockParam;
import com.anthropic.models.beta.messages.BetaUsage;
import com.anthropic.models.beta.messages.MessageCreateParams;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
public class ClaudeProvider implements AiProvider {

    static final int MAX_ATTEMPTS = 2;

    private final ClaudeProperties properties;
    private final Duration defaultCooldown;
    private volatile AnthropicClient client;

    public ClaudeProvider(ClaudeProperties properties, Duration defaultCooldown) {
        this(properties, defaultCooldown, null);
    }

    ClaudeProvider(ClaudeProperties properties, Duration defaultCooldown, AnthropicClient client) {
        this.properties = properties;
        this.defaultCooldown = defaultCooldown;
        this.client = client;
    }

    @Override
    public String name() {
        return "claude";
    }

    @Override
    public boolean isConfigured() {
        return properties.hasKey();
    }

    @Override
    public AiResponse complete(AiRequest request) {
        if (!isConfigured()) {
            throw new AiProviderException(name(), "not configured");
        }
        MessageCreateParams params = buildParams(request);
        String lastProblem = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            BetaMessage message = send(params, request.task() == AiTask.LESSON);
            logUsage(request.task(), message);
            BetaStopReason stop = message.stopReason().orElse(null);
            if (BetaStopReason.REFUSAL.equals(stop)) {
                throw new AiProviderException(name(), "request refused");
            }
            if (BetaStopReason.MAX_TOKENS.equals(stop) || BetaStopReason.SCHEMA_ENFORCEMENT_FAILED.equals(stop)) {
                lastProblem = String.valueOf(stop);
                log.warn("Claude response discarded (attempt {}): {}", attempt, stop);
                continue;
            }
            String text = lastText(message);
            if (text == null || text.isBlank()) {
                lastProblem = "empty response";
                continue;
            }
            return new AiResponse(text, name(), properties.model());
        }
        throw new AiProviderException(name(), "no usable response: " + lastProblem);
    }

    MessageCreateParams buildParams(AiRequest request) {
        AiTask task = request.task() == null ? AiTask.EVALUATION : request.task();
        MessageCreateParams.Builder builder = MessageCreateParams.builder()
                .model(properties.model())
                .maxTokens(Math.max(request.maxTokens(), properties.maxTokensFor(task)));
        List<BetaTextBlockParam> system = new ArrayList<>();
        for (AiMessage m : request.messages()) {
            if (m.role() != AiRole.SYSTEM) {
                continue;
            }
            BetaTextBlockParam.Builder block = BetaTextBlockParam.builder().text(m.content());
            if (system.isEmpty()) {
                block.cacheControl(BetaCacheControlEphemeral.builder().build());
            }
            system.add(block.build());
        }
        if (!system.isEmpty()) {
            builder.systemOfBetaTextBlockParams(system);
        }
        for (AiMessage m : request.conversation()) {
            if (m.role() == AiRole.ASSISTANT) {
                builder.addAssistantMessage(m.content());
            } else {
                builder.addUserMessage(m.content());
            }
        }
        BetaOutputConfig.Builder output = BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.of(properties.effortFor(task)));
        if (request.schema() != null && !request.schema().isEmpty()) {
            BetaJsonOutputFormat.Schema.Builder schema = BetaJsonOutputFormat.Schema.builder();
            for (Map.Entry<String, Object> e : request.schema().entrySet()) {
                schema.putAdditionalProperty(e.getKey(), JsonValue.from(e.getValue()));
            }
            output.format(BetaJsonOutputFormat.builder().schema(schema.build()).build());
        }
        builder.outputConfig(output.build());
        if (properties.serverFallbacks()) {
            builder.addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01).fallbacksDefault();
        }
        return builder.build();
    }

    private BetaMessage send(MessageCreateParams params, boolean stream) {
        try {
            if (!stream) {
                return client().beta().messages().create(params);
            }
            BetaMessageAccumulator accumulator = BetaMessageAccumulator.create();
            try (StreamResponse<BetaRawMessageStreamEvent> response = client().beta().messages().createStreaming(params)) {
                response.stream().forEach(accumulator::accumulate);
            }
            return accumulator.message();
        } catch (RateLimitException ex) {
            throw new AiRateLimitException(name(), retryAfter(ex));
        } catch (AnthropicServiceException ex) {
            throw translate(ex);
        } catch (AnthropicIoException ex) {
            throw new AiProviderException(name(), "connection failed", ex);
        }
    }

    AiProviderException translate(AnthropicServiceException ex) {
        int status = ex.statusCode();
        String message = ex.apiMessage().orElse("");
        String text = "HTTP " + status + (message.isBlank() ? "" : " " + message);
        if (ex instanceof UnauthorizedException || ex instanceof PermissionDeniedException) {
            return new AiProviderException(name(), text, AiFailure.AUTH, null, ex);
        }
        if (ex instanceof PaymentRequiredException
                || (ex instanceof BadRequestException && message.toLowerCase(Locale.ROOT).contains("credit balance"))) {
            return new AiProviderException(name(), text, AiFailure.NO_CREDIT, null, ex);
        }
        if (ex instanceof OverloadedException || ex instanceof InternalServerException || status >= 500) {
            return new AiProviderException(name(), text, AiFailure.OVERLOADED, headerSeconds(ex), ex);
        }
        return new AiProviderException(name(), text, ex);
    }

    private Duration headerSeconds(AnthropicServiceException ex) {
        try {
            List<String> values = ex.headers().values("retry-after");
            if (!values.isEmpty()) {
                return Duration.ofSeconds(Math.max(1, (long) Double.parseDouble(values.get(0).strip())));
            }
        } catch (RuntimeException ignored) {
            return null;
        }
        return null;
    }

    private Duration retryAfter(RateLimitException ex) {
        Duration value = headerSeconds(ex);
        return value == null ? defaultCooldown : value;
    }

    private static String lastText(BetaMessage message) {
        String text = null;
        for (BetaContentBlock block : message.content()) {
            if (block.text().isPresent()) {
                text = block.text().get().text();
            }
        }
        return text;
    }

    private void logUsage(AiTask task, BetaMessage message) {
        BetaUsage usage = message.usage();
        log.info("Claude usage task={} model={} stop={} input={} output={} cacheWrite={} cacheRead={}",
                task, properties.model(), message.stopReason().map(String::valueOf).orElse("-"),
                usage.inputTokens(), usage.outputTokens(),
                usage.cacheCreationInputTokens().orElse(0L), usage.cacheReadInputTokens().orElse(0L));
    }

    private AnthropicClient client() {
        AnthropicClient current = client;
        if (current == null) {
            synchronized (this) {
                if (client == null) {
                    AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder()
                            .apiKey(properties.apiKey())
                            .timeout(properties.timeout())
                            .maxRetries(properties.maxRetries());
                    if (properties.baseUrl() != null) {
                        builder.baseUrl(properties.baseUrl());
                    }
                    client = builder.build();
                }
                current = client;
            }
        }
        return current;
    }
}
