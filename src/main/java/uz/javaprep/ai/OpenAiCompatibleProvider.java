package uz.javaprep.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public abstract class OpenAiCompatibleProvider implements AiProvider {

    private final RestClient restClient;
    private final AiProperties.Provider settings;
    private final Duration defaultCooldown;
    private final String baseUrl;
    private final String model;

    protected OpenAiCompatibleProvider(RestClient restClient, AiProperties.Provider settings, Duration defaultCooldown,
                                       String defaultBaseUrl, String defaultModel) {
        this.restClient = restClient;
        this.settings = settings;
        this.defaultCooldown = defaultCooldown;
        this.baseUrl = settings.baseUrlOr(defaultBaseUrl);
        this.model = settings.modelOr(defaultModel);
    }

    protected boolean supportsJsonMode() {
        return true;
    }

    protected Map<String, String> extraHeaders() {
        return Map.of();
    }

    @Override
    public boolean isConfigured() {
        return settings.hasKey();
    }

    @Override
    public AiResponse complete(AiRequest request) {
        List<Map<String, String>> messages = new ArrayList<>();
        for (AiMessage m : request.messages()) {
            messages.add(Map.of("role", m.role().name().toLowerCase(), "content", m.content()));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("temperature", request.temperature());
        body.put("max_tokens", request.maxTokens());
        if (request.jsonOutput() && supportsJsonMode()) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        try {
            JsonNode response = restClient.post()
                    .uri(baseUrl + "/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        h.setBearerAuth(settings.apiKey());
                        extraHeaders().forEach(h::set);
                    })
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            String content = response == null ? null : response.path("choices").path(0).path("message").path("content").asText(null);
            if (content == null || content.isBlank()) {
                throw new AiProviderException(name(), "empty response");
            }
            return new AiResponse(content, name(), model);
        } catch (RestClientResponseException ex) {
            throw HttpErrors.translate(name(), ex, defaultCooldown);
        } catch (ResourceAccessException ex) {
            throw new AiProviderException(name(), "connection failed", ex);
        }
    }
}
