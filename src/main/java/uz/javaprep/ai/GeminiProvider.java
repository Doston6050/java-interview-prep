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

public class GeminiProvider implements AiProvider {

    private final RestClient restClient;
    private final AiProperties.Provider settings;
    private final Duration defaultCooldown;
    private final String baseUrl;
    private final String model;

    public GeminiProvider(RestClient restClient, AiProperties.Provider settings, Duration defaultCooldown) {
        this.restClient = restClient;
        this.settings = settings;
        this.defaultCooldown = defaultCooldown;
        this.baseUrl = settings.baseUrlOr("https://generativelanguage.googleapis.com/v1beta");
        this.model = settings.modelOr("gemini-2.5-flash");
    }

    @Override
    public String name() {
        return "gemini";
    }

    @Override
    public boolean isConfigured() {
        return settings.hasKey();
    }

    @Override
    public AiResponse complete(AiRequest request) {
        List<Map<String, Object>> contents = new ArrayList<>();
        for (AiMessage m : request.conversation()) {
            String role = m.role() == AiRole.ASSISTANT ? "model" : "user";
            contents.add(Map.of("role", role, "parts", List.of(Map.of("text", m.content()))));
        }
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("temperature", request.temperature());
        generationConfig.put("maxOutputTokens", request.maxTokens());
        if (request.jsonOutput()) {
            generationConfig.put("responseMimeType", "application/json");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        String system = request.systemText();
        if (!system.isBlank()) {
            body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", system))));
        }
        body.put("contents", contents);
        body.put("generationConfig", generationConfig);
        try {
            JsonNode response = restClient.post()
                    .uri(baseUrl + "/models/" + model + ":generateContent")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("x-goog-api-key", settings.apiKey())
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            StringBuilder text = new StringBuilder();
            if (response != null) {
                for (JsonNode part : response.path("candidates").path(0).path("content").path("parts")) {
                    if (!part.path("thought").asBoolean(false)) {
                        text.append(part.path("text").asText(""));
                    }
                }
            }
            if (text.isEmpty()) {
                throw new AiProviderException(name(), "empty response");
            }
            return new AiResponse(text.toString(), name(), model);
        } catch (RestClientResponseException ex) {
            throw HttpErrors.translate(name(), ex, defaultCooldown);
        } catch (ResourceAccessException ex) {
            throw new AiProviderException(name(), "connection failed", ex);
        }
    }
}
