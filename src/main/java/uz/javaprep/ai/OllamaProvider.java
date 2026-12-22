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

public class OllamaProvider implements AiProvider {

    private final RestClient restClient;
    private final AiProperties.Provider settings;
    private final Duration defaultCooldown;
    private final String model;

    public OllamaProvider(RestClient restClient, AiProperties.Provider settings, Duration defaultCooldown) {
        this.restClient = restClient;
        this.settings = settings;
        this.defaultCooldown = defaultCooldown;
        this.model = settings.modelOr("qwen2.5:7b");
    }

    @Override
    public String name() {
        return "ollama";
    }

    @Override
    public boolean isConfigured() {
        return settings.hasBaseUrl();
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
        body.put("stream", false);
        if (request.jsonOutput()) {
            body.put("format", "json");
        }
        body.put("options", Map.of("temperature", request.temperature(), "num_predict", request.maxTokens()));
        try {
            JsonNode response = restClient.post()
                    .uri(settings.baseUrlOr("") + "/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            String content = response == null ? null : response.path("message").path("content").asText(null);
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
